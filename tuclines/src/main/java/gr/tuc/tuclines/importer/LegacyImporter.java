package gr.tuc.tuclines.importer;

import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.external.mock.AgencyCodes;
import gr.tuc.tuclines.model.Agency;
import gr.tuc.tuclines.model.AgencyWallet;
import gr.tuc.tuclines.model.BillingInfo;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.FareTable;
import gr.tuc.tuclines.model.Port;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingInventory;
import gr.tuc.tuclines.model.SailingTemplate;
import gr.tuc.tuclines.model.SeasonFare;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.SeatUnit;
import gr.tuc.tuclines.model.VehicleType;
import gr.tuc.tuclines.model.Vessel;
import gr.tuc.tuclines.service.AdminService;
import gr.tuc.tuclines.service.PasswordHasher;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.MonthDay;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Εισαγωγή των δεδομένων του παλιού προγράμματος (Προδιαγραφή 8): μετατρέπει τα αρχεία TUCRES v2.3 στα
 * αντικείμενα του μοντέλου και τα αποθηκεύει μέσω των DAO — άρα στο ίδιο JSON με όλα τα υπόλοιπα.
 * Το παλιό σύστημα δεν είναι πάντα συνεπές: κάθε εγγραφή ελέγχεται και ό,τι δεν στέκει καταγράφεται
 * στην {@link ImportReport}· μια άκυρη εγγραφή παραλείπεται χωρίς να σταματήσει η εισαγωγή.
 */
public class LegacyImporter {
    /** Αρχικός κωδικός των πελατών που εισάγονται (δεν υπάρχει κωδικός πρόσβασης στο παλιό πρόγραμμα). */
    public static final String IMPORTED_PASSWORD = "tuc2026";

    private final AppContext ctx;
    private final ImportReport report = new ImportReport();
    private final Map<String, Vessel> vessels = new LinkedHashMap<>();
    private final Map<String, Line> lines = new LinkedHashMap<>();
    private final Map<String, Season> seasons = new LinkedHashMap<>();
    private final Map<String, Map<String, FareTable>> fares = new LinkedHashMap<>();   // γραμμή → εποχή → ναύλοι

    private record Line(String code, String a, String b, int minutes, String usualVessel) { }
    private record Season(String name, MonthDay from, MonthDay to) { }

    public LegacyImporter(AppContext ctx) { this.ctx = ctx; }

    /** Εισάγει όλα τα αρχεία του φακέλου (π.χ. data/legacy). */
    public ImportReport importAll(Path dir) throws IOException {
        Map<String, TucresFile> f = new LinkedHashMap<>();
        for (String name : List.of("LIMENES.DAT", "PLOIA.DAT", "THESEIS.DAT", "GRAMMES.DAT", "PROGRAMMA.DAT",
                "EPOXES.DAT", "TIMES.DAT", "PRAKTOREIA.DAT", "PELATES.DAT")) {
            Path p = dir.resolve(name);
            if (!Files.exists(p)) { report.error(name, 0, "δεν βρέθηκε"); continue; }
            f.put(name, TucresFile.parse(name, Files.readString(p, StandardCharsets.UTF_8), report));
        }
        if (f.containsKey("LIMENES.DAT")) ports(f.get("LIMENES.DAT"));
        if (f.containsKey("PLOIA.DAT")) vessels(f.get("PLOIA.DAT"), f.get("THESEIS.DAT"));
        if (f.containsKey("GRAMMES.DAT")) lines(f.get("GRAMMES.DAT"));
        if (f.containsKey("EPOXES.DAT")) seasons(f.get("EPOXES.DAT"));
        if (f.containsKey("TIMES.DAT")) prices(f.get("TIMES.DAT"));
        if (f.containsKey("PROGRAMMA.DAT")) templates(f.get("PROGRAMMA.DAT"));
        if (f.containsKey("PRAKTOREIA.DAT")) agencies(f.get("PRAKTOREIA.DAT"));
        if (f.containsKey("PELATES.DAT")) customers(f.get("PELATES.DAT"));
        return report;
    }

    public ImportReport report() { return report; }

    // ------------------------------------------------------------------ λιμάνια

    private void ports(TucresFile f) {
        int n = 0;
        for (TucresFile.Row r : f.rows) {
            try {
                String code = r.get("KOD");
                if (!code.matches("[A-Z]{3}")) throw new IllegalArgumentException("μη έγκυρος κωδικός λιμανιού «" + code + "»");
                if (!TucresFile.yesNo(r.get("ENERGO"))) { report.warn(f.name, r.line(), code + ": ανενεργό λιμάνι — παραλείπεται"); continue; }
                if (n >= AdminService.MAX_PORTS) { report.error(f.name, r.line(), "πάνω από " + AdminService.MAX_PORTS + " λιμάνια (FR-03) — το " + code + " παραλείπεται"); continue; }
                ctx.ports.save(new Port(code, TucresFile.title(r.get("ONOMA"))));
                n++;
            } catch (RuntimeException e) {
                report.warn(f.name, r.line(), e.getMessage());
            }
        }
        report.count("Λιμάνια", n);
    }

    // ------------------------------------------------------------------ πλοία και θέσεις

    private void vessels(TucresFile ploia, TucresFile theseis) {
        Map<String, List<SeatUnit>> units = new LinkedHashMap<>();
        if (theseis == null) report.error("THESEIS.DAT", 0, "χωρίς αρχείο θέσεων: τα πλοία εισάγονται χωρίς αριθμημένες θέσεις/καμπίνες");
        else for (TucresFile.Row r : theseis.rows) {
            try {
                AgencyCodes.Accommodation a = AgencyCodes.accommodation(r.get("KATIGORIA"));
                if (a.category() == SeatCategory.DECK) throw new IllegalArgumentException("το κατάστρωμα δεν έχει αριθμημένες θέσεις");
                int berths = Integer.parseInt(r.get("KLINES"));
                int expected = a.category() == SeatCategory.CABIN ? a.berths() : 1;
                if (berths != expected) {
                    report.warn(theseis.name, r.line(), r.get("PLOIO") + " " + r.get("ARITHMOS") + ": " + berths + " κλίνες για " + r.get("KATIGORIA") + " — χρησιμοποιούνται " + expected);
                    berths = expected;
                }
                String id = r.get("ARITHMOS");
                if (id.isEmpty()) throw new IllegalArgumentException("χωρίς αριθμό θέσης");
                List<SeatUnit> list = units.computeIfAbsent(r.get("PLOIO"), k -> new ArrayList<>());
                if (list.stream().anyMatch(u -> u.getId().equals(id))) throw new IllegalArgumentException(r.get("PLOIO") + ": διπλή θέση " + id);
                list.add(new SeatUnit(id, a.category(), berths, TucresFile.yesNo(r.get("KONTA_ANELKYSTIRA"))));
            } catch (RuntimeException e) {
                report.warn(theseis.name, r.line(), e.getMessage());
            }
        }
        int n = 0;
        for (TucresFile.Row r : ploia.rows) {
            String code = r.get("KOD");
            try {
                if (!TucresFile.yesNo(r.get("SE_YPIRESIA"))) { report.warn(ploia.name, r.line(), code + ": εκτός υπηρεσίας — παραλείπεται"); continue; }
                if (n >= AdminService.MAX_VESSELS) { report.error(ploia.name, r.line(), "πάνω από " + AdminService.MAX_VESSELS + " πλοία — το " + code + " παραλείπεται"); continue; }
                List<SeatUnit> u = units.getOrDefault(code, List.of());
                check(ploia.name, r, code, "THESEIS", u.stream().filter(x -> x.getCategory() == SeatCategory.NUMBERED_SEAT).count());
                check(ploia.name, r, code, "KAMP4", u.stream().filter(x -> x.getCategory() == SeatCategory.CABIN && x.getBerths() == 4).count());
                check(ploia.name, r, code, "KAMP2", u.stream().filter(x -> x.getCategory() == SeatCategory.CABIN && x.getBerths() == 2).count());
                Map<VehicleType, Integer> garage = new EnumMap<>(VehicleType.class);
                garage.put(VehicleType.CAR, Integer.parseInt(r.get("IX")));
                garage.put(VehicleType.MOTORCYCLE, Integer.parseInt(r.get("MOTO")));
                garage.put(VehicleType.TRUCK, Integer.parseInt(r.get("FORTIGA")));
                Vessel v = new Vessel(code, TucresFile.title(r.get("ONOMA")), Integer.parseInt(r.get("KATASTROMA")), u, garage);
                ctx.vessels.save(v);
                vessels.put(code, v);
                n++;
            } catch (RuntimeException e) {
                report.warn(ploia.name, r.line(), code + ": " + e.getMessage());
            }
        }
        units.keySet().stream().filter(k -> !vessels.containsKey(k))
                .forEach(k -> report.warn("THESEIS.DAT", 0, "θέσεις για άγνωστο πλοίο " + k + " — αγνοούνται"));
        report.count("Πλοία", n);
        report.count("Αριθμημένες θέσεις & καμπίνες", vessels.values().stream().mapToInt(v -> v.getUnits().size()).sum());
    }

    /** Η χωρητικότητα του PLOIA.DAT πρέπει να συμφωνεί με τις θέσεις του THESEIS.DAT· ισχύει το THESEIS (έχει τα αναγνωριστικά). */
    private void check(String file, TucresFile.Row r, String vessel, String col, long actual) {
        int declared = Integer.parseInt(r.get(col));
        if (declared != actual) report.warn(file, r.line(), vessel + ": " + col + "=" + declared + " αλλά στο THESEIS.DAT υπάρχουν " + actual + " — ισχύει το THESEIS.DAT");
    }

    // ------------------------------------------------------------------ γραμμές, εποχές, τιμές

    private void lines(TucresFile f) {
        for (TucresFile.Row r : f.rows) {
            try {
                String a = r.get("LIMANI_A"), b = r.get("LIMANI_B");
                if (ctx.ports.findById(a).isEmpty() || ctx.ports.findById(b).isEmpty()) throw new IllegalArgumentException(r.get("KOD") + ": άγνωστο λιμάνι");
                int minutes = Integer.parseInt(r.get("DIARKEIA_LEPTA"));
                if (minutes <= 0) throw new IllegalArgumentException(r.get("KOD") + ": μη θετική διάρκεια");
                lines.put(r.get("KOD"), new Line(r.get("KOD"), a, b, minutes, r.get("SYNITHES_PLOIO")));
            } catch (RuntimeException e) {
                report.warn(f.name, r.line(), e.getMessage());
            }
        }
        report.count("Γραμμές", lines.size());
    }

    private void seasons(TucresFile f) {
        if (f.columns.contains("APO_HHMM")) report.warn(f.name, 2, "τα πεδία λέγονται APO_HHMM/EOS_HHMM, αλλά περιέχουν ημέρα/μήνα (ΗΗ/ΜΜ) — διαβάζονται ως ΗΗ/ΜΜ");
        for (TucresFile.Row r : f.rows) {
            try {
                String from = r.get(f.columns.contains("APO_HHMM") ? "APO_HHMM" : "APO"), to = r.get(f.columns.contains("EOS_HHMM") ? "EOS_HHMM" : "EOS");
                seasons.put(r.get("EPOXI"), new Season(r.get("EPOXI"), TucresFile.monthDay(from), TucresFile.monthDay(to)));
            } catch (RuntimeException e) {
                report.warn(f.name, r.line(), e.getMessage());
            }
        }
        // κάθε ημέρα του έτους πρέπει να ανήκει σε ακριβώς μία εποχή
        LocalDate d = LocalDate.of(2027, 1, 1);
        for (int i = 0; i < 365; i++, d = d.plusDays(1)) {
            LocalDate day = d;
            long c = seasons.values().stream().filter(s -> new SeasonFare(s.name(), s.from(), s.to(), null).covers(day)).count();
            if (c != 1) { report.warn(f.name, 0, "η " + day.getDayOfMonth() + "/" + day.getMonthValue() + " ανήκει σε " + c + " εποχές"); break; }
        }
        report.count("Περίοδοι τιμολόγησης", seasons.size());
    }

    private void prices(TucresFile f) {
        int n = 0;
        for (TucresFile.Row r : f.rows) {
            try {
                String line = r.get("GRAMMI"), season = r.get("EPOXI"), cat = r.get("KATIGORIA");
                BigDecimal price = TucresFile.decimal(r.get("TIMI_EUR"));
                if (price.signum() < 0) throw new IllegalArgumentException("αρνητική τιμή");
                if (cat.equals("ΤΕΛΟΣ_ΥΠΗΡΕΣΙΑΣ")) {
                    if (price.signum() != 0) report.warn(f.name, r.line(), "τέλος υπηρεσίας " + price + " € — δεν προβλέπεται στους κανόνες τιμολόγησης (ΚΠ-ΤΙΜ), δεν εφαρμόζεται");
                    else report.count("Τέλος υπηρεσίας (0,00 €)", 1);
                    continue;
                }
                if (!lines.containsKey(line)) throw new IllegalArgumentException("τιμή για άγνωστη γραμμή " + line);
                if (!seasons.containsKey(season)) throw new IllegalArgumentException("τιμή για άγνωστη εποχή " + season);
                FareTable t = fares.computeIfAbsent(line, k -> new LinkedHashMap<>()).computeIfAbsent(season, k -> new FareTable());
                String amount = price.setScale(2, RoundingMode.HALF_UP).toPlainString();
                switch (cat) {
                    case "ΚΑΤΑΣΤΡΩΜΑ" -> t.passenger(SeatCategory.DECK, amount);
                    case "ΘΕΣΗ" -> t.passenger(SeatCategory.NUMBERED_SEAT, amount);
                    case "ΚΑΜΠΙΝΑ2" -> t.cabin(2, amount);
                    case "ΚΑΜΠΙΝΑ4" -> t.cabin(4, amount);
                    default -> t.vehicle(AgencyCodes.vehicle(cat), amount);
                }
                n++;
            } catch (RuntimeException e) {
                report.warn(f.name, r.line(), e.getMessage());
            }
        }
        report.count("Τιμές", n);
    }

    // ------------------------------------------------------------------ πρότυπα δρομολογίων

    private void templates(TucresFile f) {
        List<SailingTemplate> created = new ArrayList<>();
        for (TucresFile.Row r : f.rows) {
            String code = r.get("KOD");
            try {
                Line line = lines.get(r.get("GRAMMI"));
                if (line == null) throw new IllegalArgumentException("άγνωστη γραμμή " + r.get("GRAMMI"));
                boolean ab = switch (r.get("KATEYTHYNSI")) {
                    case "AB" -> true;
                    case "BA" -> false;
                    default -> throw new IllegalArgumentException("μη έγκυρη κατεύθυνση «" + r.get("KATEYTHYNSI") + "»");
                };
                String from = ab ? line.a() : line.b(), to = ab ? line.b() : line.a();
                Vessel v = vessels.get(r.get("PLOIO"));
                if (v == null) throw new IllegalArgumentException("άγνωστο πλοίο " + r.get("PLOIO"));
                if (!line.usualVessel().isEmpty() && !line.usualVessel().equals(v.getId()))
                    report.warn(f.name, r.line(), code + ": πλοίο " + v.getId() + ", ενώ το συνηθισμένο της γραμμής είναι " + line.usualVessel());
                LocalTime time = TucresFile.time(r.get("ANAXORISI"));
                Set<DayOfWeek> days = TucresFile.days(r.get("IMERES_DTTPPSK"));
                LocalDate validFrom = TucresFile.date(r.get("APO")), validTo = TucresFile.date(r.get("EOS"));
                List<SeasonFare> sf = seasonFares(line, v, f.name, r.line(), code);
                if (sf.isEmpty()) throw new IllegalArgumentException("χωρίς τιμοκατάλογο για τη γραμμή " + line.code());
                Sailing proto = new Sailing("PROTO-" + code, from, to, v.getId(), validFrom.atTime(time), line.minutes(),
                        sf.get(0).getFares().copy(), SailingInventory.fromVessel(v));
                String name = name(from, to, days, time, validFrom, validTo);
                SailingTemplate t = new SailingTemplate(code, name, proto, time, validFrom, validTo, days).withSeasons(sf, line.code());
                ctx.templates.save(t);
                created.add(t);
            } catch (RuntimeException e) {
                report.warn(f.name, r.line(), code + ": " + e.getMessage() + " — το πρότυπο παραλείπεται");
            }
        }
        conflicts(created);
        int sailings = 0;
        for (SailingTemplate t : created) sailings += ctx.scheduleService.generateAll(t).size();
        report.count("Πρότυπα δρομολογίων", created.size());
        report.count("Αναχωρήσεις", sailings);
    }

    /** Ναύλοι ανά εποχή για τη γραμμή, μόνο για όσες κατηγορίες διαθέτει το πλοίο. */
    private List<SeasonFare> seasonFares(Line line, Vessel v, String file, int row, String code) {
        List<SeasonFare> out = new ArrayList<>();
        Map<String, FareTable> byS = fares.getOrDefault(line.code(), Map.of());
        for (Season s : seasons.values()) {
            FareTable all = byS.get(s.name());
            if (all == null) { report.warn(file, row, code + ": δεν υπάρχουν τιμές για την εποχή " + s.name()); continue; }
            FareTable t = new FareTable();
            if (v.getDeckCapacity() > 0) {
                if (all.getPassengerFares().containsKey(SeatCategory.DECK)) t.passenger(SeatCategory.DECK, all.getPassengerFares().get(SeatCategory.DECK).toPlainString());
                else report.warn(file, row, code + ": το " + v.getId() + " έχει κατάστρωμα, αλλά δεν υπάρχει τιμή καταστρώματος (" + s.name() + ")");
            }
            if (v.countUnits(SeatCategory.NUMBERED_SEAT) > 0 && all.getPassengerFares().containsKey(SeatCategory.NUMBERED_SEAT))
                t.passenger(SeatCategory.NUMBERED_SEAT, all.getPassengerFares().get(SeatCategory.NUMBERED_SEAT).toPlainString());
            for (int berths : List.of(2, 4)) {
                boolean has = v.getUnits().stream().anyMatch(u -> u.getCategory() == SeatCategory.CABIN && u.getBerths() == berths);
                if (has && all.getCabinFares().containsKey(berths)) t.cabin(berths, all.getCabinFares().get(berths).toPlainString());
                else if (has) report.warn(file, row, code + ": το " + v.getId() + " έχει " + berths + "κλινες καμπίνες χωρίς τιμή (" + s.name() + ")");
            }
            for (VehicleType vt : VehicleType.values()) {
                if (v.getGarage().getOrDefault(vt, 0) <= 0) continue;
                if (all.getVehicleFares().containsKey(vt)) t.vehicle(vt, all.getVehicleFares().get(vt).toPlainString());
                else report.warn(file, row, code + ": το " + v.getId() + " δέχεται " + vt.label().toLowerCase() + " χωρίς τιμή (" + s.name() + ")");
            }
            out.add(new SeasonFare(s.name(), s.from(), s.to(), t));
        }
        return out;
    }

    /** Το ίδιο πλοίο δεν μπορεί να εκτελεί δύο δρομολόγια που επικαλύπτονται χρονικά. */
    private void conflicts(List<SailingTemplate> ts) {
        for (int i = 0; i < ts.size(); i++)
            for (int j = i + 1; j < ts.size(); j++) {
                SailingTemplate a = ts.get(i), b = ts.get(j);
                if (!a.getPrototype().getVesselId().equals(b.getPrototype().getVesselId())) continue;
                LocalDate from = a.getValidFrom().isAfter(b.getValidFrom()) ? a.getValidFrom() : b.getValidFrom();
                LocalDate to = a.getValidTo().isBefore(b.getValidTo()) ? a.getValidTo() : b.getValidTo();
                for (LocalDate d = from; !d.isAfter(to) && !d.isAfter(from.plusDays(14)); d = d.plusDays(1)) {
                    for (LocalDate e = d.minusDays(1); !e.isAfter(d.plusDays(1)); e = e.plusDays(1)) {
                        if (!a.runsOn(d) || !b.runsOn(e)) continue;
                        var aStart = d.atTime(a.getDepartureTime()); var aEnd = aStart.plusMinutes(a.getPrototype().getDurationMinutes());
                        var bStart = e.atTime(b.getDepartureTime()); var bEnd = bStart.plusMinutes(b.getPrototype().getDurationMinutes());
                        if (aStart.isBefore(bEnd) && bStart.isBefore(aEnd)) {
                            report.warn("PROGRAMMA.DAT", 0, a.getId() + " και " + b.getId() + ": το πλοίο " + a.getPrototype().getVesselId()
                                    + " έχει δύο δρομολόγια που επικαλύπτονται (π.χ. " + d + ") — εισάγονται ως έχουν, η διόρθωση είναι απόφαση της εταιρείας");
                            d = to; e = d.plusDays(2);   // μία προειδοποίηση ανά ζεύγος
                        }
                    }
                }
            }
    }

    private String name(String from, String to, Set<DayOfWeek> days, LocalTime time, LocalDate a, LocalDate b) {
        String daysText = days.size() == 7 ? "καθημερινά" : days.stream().map(d -> d.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag("el"))).collect(Collectors.joining("/"));
        return portName(from) + " → " + portName(to) + ", " + daysText + " " + time;
    }

    private String portName(String id) { return ctx.ports.findById(id).map(Port::getName).orElse(id); }

    // ------------------------------------------------------------------ πρακτορεία και πελάτες

    private void agencies(TucresFile f) {
        int n = 0;
        for (TucresFile.Row r : f.rows) {
            try {
                String code = r.get("KOD");
                BigDecimal rate = TucresFile.decimal(r.get("PROMITHEIA_POSOSTO")).movePointLeft(2);
                BigDecimal limit = TucresFile.decimal(r.get("ORIO_PISTOSIS"));
                if (rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) >= 0) throw new IllegalArgumentException(code + ": προμήθεια εκτός 0–100%");
                if (limit.signum() < 0) throw new IllegalArgumentException(code + ": αρνητικό όριο πίστωσης");
                if (!r.get("AFM").matches("\\d{9}")) report.warn(f.name, r.line(), code + ": ΑΦΜ «" + r.get("AFM") + "» δεν έχει 9 ψηφία");
                ctx.agencies.save(new Agency(code, r.get("EPONYMIA"), rate, new AgencyWallet(limit.setScale(2, RoundingMode.HALF_UP))));
                n++;
            } catch (RuntimeException e) {
                report.warn(f.name, r.line(), e.getMessage());
            }
        }
        report.count("Πρακτορεία", n);
    }

    private void customers(TucresFile f) {
        int n = 0;
        java.util.Set<String> emails = new java.util.HashSet<>();
        for (TucresFile.Row r : f.rows) {
            String code = r.get("KOD");
            try {
                String email = r.get("EMAIL").toLowerCase(Locale.ROOT);
                if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new IllegalArgumentException(code + ": μη έγκυρο email «" + email + "»");
                if (!emails.add(email)) throw new IllegalArgumentException(code + ": το email " + email + " υπάρχει ήδη");
                String phone = r.get("KINITO");
                if (phone.isEmpty()) report.warn(f.name, r.line(), code + ": χωρίς κινητό — εισάγεται χωρίς τηλέφωνο (δεν θα λαμβάνει SMS)");
                else if (!phone.matches("69\\d{8}")) report.warn(f.name, r.line(), code + ": μη έγκυρο κινητό «" + phone + "»");
                if (!r.get("IMNIA_GENNISIS").isEmpty()) TucresFile.date(r.get("IMNIA_GENNISIS"));
                String name = TucresFile.title(r.get("ONOMA")) + " " + TucresFile.title(r.get("EPONYMO"));
                String user = code.toLowerCase(Locale.ROOT);
                ctx.customers.save(new Customer(code, user, PasswordHasher.hash(IMPORTED_PASSWORD, user), name, email, phone,
                        new BillingInfo(name, "", r.get("MONIMOS_KATOIKOS").isEmpty() ? "" : TucresFile.title(r.get("MONIMOS_KATOIKOS")), "", "")));
                n++;
            } catch (RuntimeException e) {
                report.warn(f.name, r.line(), e.getMessage());
            }
        }
        report.count("Πελάτες", n);
    }
}
