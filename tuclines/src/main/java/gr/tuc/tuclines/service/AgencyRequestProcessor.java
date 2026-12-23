package gr.tuc.tuclines.service;

import gr.tuc.tuclines.booking.BookingBuilder;
import gr.tuc.tuclines.dao.AgencyRequestDao;
import gr.tuc.tuclines.dao.BookingDao;
import gr.tuc.tuclines.external.mock.AgencyCodes;
import gr.tuc.tuclines.model.AccommodationLine;
import gr.tuc.tuclines.model.Agency;
import gr.tuc.tuclines.model.AgencyRequest;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.CapacityAllocation;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.IssuedPassenger;
import gr.tuc.tuclines.model.IssuedVehicle;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingInventory;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.SeatUnit;
import gr.tuc.tuclines.model.Vehicle;
import gr.tuc.tuclines.model.VehicleLine;
import gr.tuc.tuclines.model.Vessel;
import gr.tuc.tuclines.policy.PolicyRegistry;
import gr.tuc.tuclines.pricing.PriceBreakdown;
import gr.tuc.tuclines.pricing.PricingService;
import gr.tuc.tuclines.validation.ValidationChainFactory;
import gr.tuc.tuclines.validation.ValidationContext;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Επεξεργασία αιτημάτων πρακτορείων (FR-13, FR-14) στο βήμα της προσομοίωσης, στη μορφή της Agency Service:
 * <ul>
 *   <li>RESERVE: δέσμευση κατηγοριών και πλήθους, χωρίς ονόματα· οι θέσεις και οι καμπίνες ανατίθενται εδώ·</li>
 *   <li>ISSUE: τα στοιχεία των επιβατών/οχημάτων συμπληρώνουν τις θέσεις, νέα τιμολόγηση με τις εκπτώσεις,
 *       χρέωση του πρακτορείου με το καθαρό ποσό·</li>
 *   <li>CANCEL: ολόκληρης της κράτησης ή επιμέρους επιβατών/οχημάτων·</li>
 *   <li>SETTLEMENT: εξόφληση, μείωση οφειλής.</li>
 * </ul>
 * Ταξινόμηση με την ενεργή πολιτική προτεραιότητας. Κάθε αίτημα παίρνει ακριβώς ένα αποτέλεσμα· το ίδιο
 * requestId δεύτερη φορά αγνοείται. Ένα απορριφθέν αίτημα δεν αφήνει καμία αλλαγή και δεν επηρεάζει τα υπόλοιπα.
 */
public class AgencyRequestProcessor {
    /** Τα αιτήματα που εκτελέστηκαν (με τη σειρά) και όσα αγνοήθηκαν ως διπλότυπα. */
    public record Outcome(List<AgencyRequest> processed, List<String> duplicates) { }

    private final AgencyRequestDao requests;
    private final BookingDao bookingDao;
    private final BookingService bookings;
    private final WalletService wallets;
    private final CancellationService cancellations;
    private final TicketIssuer tickets;
    private final InventoryService inventory;
    private final PolicyRegistry policies;
    private final PricingService pricing;
    private final RefundService refunds;
    /** Διάρκεια δέσμευσης πρακτορείου, από τη χρονοσήμανση του αιτήματος. */
    private int holdMinutes = BookingBuilder.HOLD_MINUTES;

    public AgencyRequestProcessor(AgencyRequestDao requests, BookingDao bookingDao, BookingService bookings, WalletService wallets,
                                  CancellationService cancellations, TicketIssuer tickets, InventoryService inventory,
                                  PolicyRegistry policies, PricingService pricing, RefundService refunds) {
        this.requests = requests; this.bookingDao = bookingDao; this.bookings = bookings; this.wallets = wallets;
        this.cancellations = cancellations; this.tickets = tickets; this.inventory = inventory; this.policies = policies;
        this.pricing = pricing; this.refunds = refunds;
    }

    public AgencyRequestProcessor holdMinutes(int minutes) { this.holdMinutes = Math.max(1, minutes); return this; }
    public int holdMinutes() { return holdMinutes; }

    /** Επεξεργάζεται μια παρτίδα με σταθερή σειρά. */
    public Outcome process(List<AgencyRequest> batch, LocalDateTime now) {
        List<AgencyRequest> ordered = new ArrayList<>(batch);
        ordered.sort(policies.agencyPriority());
        List<AgencyRequest> done = new ArrayList<>();
        List<String> duplicates = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (AgencyRequest r : ordered) {
            if (!seen.add(r.getId()) || requests.findById(r.getId()).isPresent()) { duplicates.add(r.getId()); continue; }
            try {
                handle(r, now);
            } catch (BusinessException | SailingInventory.CapacityException | IllegalArgumentException | IllegalStateException e) {
                r.reject(e.getMessage());
            }
            r.setProcessedAt(now);
            requests.save(r);
            done.add(r);
        }
        return new Outcome(done, duplicates);
    }

    /** Για αίτημα με requestId που δεν μετατράπηκε: καταγράφεται ως απορριφθέν (μία φορά). */
    public boolean recordInvalid(String requestId, String reason, LocalDateTime now) {
        if (requests.findById(requestId).isPresent()) return false;
        AgencyRequest r = new AgencyRequest(requestId, "?", null, now);
        r.reject(reason);
        r.setProcessedAt(now);
        requests.save(r);
        return true;
    }

    private void handle(AgencyRequest r, LocalDateTime now) {
        Agency agency = wallets.agency(r.getAgencyId());
        switch (r.getType()) {
            case RESERVE -> reserve(r, agency, now);
            case ISSUE -> issue(r, agency, now);
            case CANCEL -> cancel(r, agency, now);
            case SETTLEMENT -> {
                FinancialTransaction tx = wallets.settle(agency, r.getAmount(), now);
                r.accept("Εξόφληση " + Text.eur(r.getAmount()) + (r.getPaymentReference() == null ? "" : " (" + r.getPaymentReference() + ")")
                        + " · " + balance(agency), null);
                r.setResultDetails(tx.getAmount(), agency.getWallet().getOwed(), List.of());
            }
        }
    }

    // ------------------------------------------------------------------ RESERVE

    private void reserve(AgencyRequest r, Agency agency, LocalDateTime now) {
        if (r.getSailingId() == null) throw new BusinessException("Το δρομολόγιο δεν υπάρχει στο πρόγραμμα της εταιρείας");
        if (bookingDao.findByAgencyRef(agency.getId(), r.getAgencyRef()).isPresent())
            throw new BusinessException("Υπάρχει ήδη κράτηση με αναφορά " + r.getAgencyRef());
        Sailing s = bookings.sailing(r.getSailingId());
        Vessel v = bookings.vessel(s);
        LocalDateTime requestedAt = r.getTimestamp().isBefore(now) ? r.getTimestamp() : now;
        Booking booking = inventory.withSailing(s.getId(), () -> {
            BookingBuilder b = bookings.newBooking(s.getId(), requestedAt).agency(agency.getId(), r.getAgencyRef())
                    .holdUntil(requestedAt.plusMinutes(holdMinutes));
            Set<String> chosen = new HashSet<>();
            List<AccommodationLine> lines = new ArrayList<>();
            for (int i = 0; i < r.getAccommodations().size(); i++) {
                AccommodationLine req = r.getAccommodations().get(i);
                AgencyCodes.Accommodation a = AgencyCodes.accommodation(req.getCategory());
                if (!s.getFares().offers(a.category()) || (a.category() == SeatCategory.CABIN && !s.getFares().getCabinFares().containsKey(a.berths())))
                    throw new BusinessException("Η κατηγορία " + req.getCategory() + " δεν διατίθεται σε αυτό το δρομολόγιο");
                AccommodationLine line = new AccommodationLine(req.getCategory(), req.getQuantity(), req.getOccupantsPerCabin());
                if (a.category() == SeatCategory.CABIN) {
                    int occupants = req.getOccupantsPerCabin() == null ? a.berths() : req.getOccupantsPerCabin();
                    if (occupants < 1 || occupants > a.berths())
                        throw new BusinessException("Μη έγκυρος αριθμός επιβατών ανά καμπίνα " + req.getCategory() + ": " + occupants);
                    List<String> cabins = freeCabins(v, s.getInventory(), a.berths(), req.getQuantity(), chosen);
                    if (cabins.size() < req.getQuantity())
                        throw new BusinessException("Δεν υπάρχει διαθεσιμότητα για " + req.getQuantity() + " " + (a.berths() == 2 ? "δίκλινες" : "τετράκλινες") + " καμπίνες");
                    for (String cabin : cabins) for (int k = 0; k < occupants; k++) b.addPlaceholder(SeatCategory.CABIN, cabin, i, false);
                    line.setUnitIds(cabins);
                } else {
                    for (int k = 0; k < req.getQuantity(); k++) b.addPlaceholder(a.category(), null, i, false);
                }
                lines.add(line);
            }
            for (int k = 0; k < r.getInfantsWithoutSeat(); k++) b.addPlaceholder(SeatCategory.DECK, null, null, true);
            for (VehicleLine vl : r.getVehicleLines()) for (int k = 0; k < vl.quantity(); k++) b.addVehicle(vl.type(), "—");
            b.agencyLines(lines);
            Booking held = bookings.hold(b);
            // οι αριθμημένες θέσεις ανατέθηκαν από τον SeatAllocator: καταγράφονται ανά γραμμή, με τη σειρά
            for (int i = 0; i < lines.size(); i++) {
                AccommodationLine line = held.getAgencyLines().get(i);
                if (AgencyCodes.accommodation(line.getCategory()).category() == SeatCategory.NUMBERED_SEAT) {
                    int idx = i;
                    line.setUnitIds(held.getPassengers().stream().filter(p -> Integer.valueOf(idx).equals(p.getAccommodationIndex()))
                            .map(Passenger::getUnitId).toList());
                }
            }
            bookingDao.save(held);
            return held;
        });
        List<Map<String, Object>> assigned = new ArrayList<>();
        for (int i = 0; i < booking.getAgencyLines().size(); i++) {
            List<String> units = booking.getAgencyLines().get(i).getUnitIds();
            for (int j = 0; j < units.size(); j++) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("accommodationIndex", i);
                m.put("unit", j + 1);
                m.put("seat", units.get(j));
                assigned.add(m);
            }
        }
        r.accept("Δέσμευση έως " + Text.when(booking.getExpiresAt()) + " · τιμή " + Text.eur(booking.getTotalAmount()), booking.getId());
        r.setResultDetails(null, agency.getWallet().getOwed(), assigned);
    }

    /** Ελεύθερες καμπίνες με ακριβώς τόσες κλίνες· πρώτα όσες είναι κοντά σε ανελκυστήρα, μετά με τη σειρά του πλοίου. */
    private static List<String> freeCabins(Vessel v, SailingInventory inv, int berths, int count, Set<String> chosen) {
        List<SeatUnit> free = new ArrayList<>();
        for (SeatUnit u : v.getUnits())
            if (u.getCategory() == SeatCategory.CABIN && u.getBerths() == berths && !inv.isUnitTaken(u.getId()) && !chosen.contains(u.getId())) free.add(u);
        List<String> out = free.stream().limit(count).map(SeatUnit::getId).toList();
        chosen.addAll(out);
        return out;
    }

    // ------------------------------------------------------------------ ISSUE

    private void issue(AgencyRequest r, Agency agency, LocalDateTime now) {
        Booking found = byRef(agency, r.getAgencyRef());
        record Fill(Passenger slot, IssuedPassenger who) { }
        record VFill(Vehicle slot, IssuedVehicle what) { }
        String[] note = {""};
        FinancialTransaction tx = inventory.withSailing(found.getSailingId(), () -> wallets.withAgency(agency.getId(), () -> {
            Booking b = bookings.booking(found.getId());
            Sailing s = bookings.sailing(b.getSailingId());
            if (b.getStatus() != BookingStatus.PROVISIONAL) throw new BusinessException(switch (b.getStatus()) {
                case EXPIRED -> "Η δέσμευση " + r.getAgencyRef() + " έληξε στις " + Text.when(b.getExpiresAt()) + " χωρίς έκδοση";
                case CANCELLED -> "Η κράτηση " + r.getAgencyRef() + " έχει ακυρωθεί";
                default -> "Η κράτηση " + r.getAgencyRef() + " έχει ήδη εκδοθεί";
            });

            // 1. Σχέδιο: κάθε επιβάτης σε μια θέση της γραμμής του (χωρίς αλλαγές ακόμη)
            List<Fill> fills = new ArrayList<>();
            Set<String> used = new HashSet<>();
            Set<Integer> indexes = new HashSet<>();
            for (IssuedPassenger ip : r.getIssuedPassengers()) {
                if (!indexes.add(ip.index())) throw new BusinessException("Διπλός επιβάτης με index " + ip.index());
                Passenger slot = slotFor(b, ip, used);
                used.add(slot.getId());
                fills.add(new Fill(slot, ip));
            }
            List<VFill> vfills = new ArrayList<>();
            Set<String> vused = new HashSet<>();
            for (IssuedVehicle iv : r.getIssuedVehicles()) {
                Vehicle slot = b.getVehicles().stream().filter(x -> x.getType() == iv.type() && !vused.contains(x.getId())).findFirst()
                        .orElseThrow(() -> new BusinessException("Το όχημα " + iv.index() + " (" + iv.type().label() + ") δεν υπάρχει στη δέσμευση"));
                vused.add(slot.getId());
                vfills.add(new VFill(slot, iv));
            }
            // θέσεις χωρίς στοιχεία: καμπίνα με λιγότερους επιβάτες είναι δεκτή· κατάστρωμα/θέσεις/οχήματα αποδεσμεύονται
            List<String> unusedPassengers = b.getPassengers().stream().filter(p -> !used.contains(p.getId())).map(Passenger::getId).toList();
            List<String> unusedVehicles = b.getVehicles().stream().filter(x -> !vused.contains(x.getId())).map(Vehicle::getId).toList();
            if (fills.isEmpty()) throw new BusinessException("Δεν δόθηκαν επιβάτες");

            // 2. Τιμή με τα πραγματικά στοιχεία (εκπτώσεις, ηλικίες) πάνω σε αντίγραφα — ακόμη καμία αλλαγή
            List<Passenger> priced = new ArrayList<>();
            for (Fill f : fills) priced.add(new Passenger(f.slot().getId(), f.who().fullName().trim(), age(f.who(), s), f.who().discount(),
                    f.slot().getSeatCategory(), f.slot().getUnitId()));
            List<Vehicle> pricedVehicles = vfills.stream().map(f -> new Vehicle(f.slot().getId(), f.slot().getType(), f.what().plate())).toList();
            PriceBreakdown price = pricing.quote(s, priced, pricedVehicles, null, false);
            BigDecimal net = agency.netAmount(price.total());
            // Το ISSUE κρίνεται τη στιγμή που έφτασε (χρονοσήμανση), όχι στην ώρα του βήματος που το παρέλαβε (§2.2)
            LocalDateTime arrivedAt = r.getTimestamp() != null && r.getTimestamp().isBefore(now) ? r.getTimestamp() : now;
            ValidationChainFactory.agencyIssue().validate(ValidationContext.of(b, s, arrivedAt).withAgency(agency, net));

            // 3. Εφαρμογή
            if (!unusedPassengers.isEmpty() || !unusedVehicles.isEmpty()) {
                List<CapacityAllocation> freed = b.remove(unusedPassengers, unusedVehicles);
                s.getInventory().release(freed);
                long seats = freed.stream().filter(a -> !a.isVehicle()).mapToInt(CapacityAllocation::getQuantity).sum();
                long cars = freed.stream().filter(CapacityAllocation::isVehicle).mapToInt(CapacityAllocation::getQuantity).sum();
                if (seats + cars > 0) note[0] = " · αποδεσμεύτηκαν " + (seats > 0 ? seats + " θέσεις χωρίς στοιχεία" : "") + (seats > 0 && cars > 0 ? " και " : "") + (cars > 0 ? cars + " οχήματα" : "");
            }
            for (Fill f : fills) f.slot().fillIn(f.who().fullName().trim(), age(f.who(), s), f.who().discount(), f.who().index());
            for (VFill f : vfills) f.slot().fillIn(f.what().plate().trim().toUpperCase(), f.what().index());
            b.applyPricing(price.total(), price.perItem());
            FinancialTransaction debit = wallets.debit(agency, net, b.getId(), now);
            tickets.issue(b, now);
            bookings.changeStatus(b, BookingStatus.ISSUED, now);
            bookings.saveAll(b, s);
            return debit;
        }));
        Booking b = bookings.booking(found.getId());
        List<Map<String, Object>> assigned = new ArrayList<>();
        for (Passenger p : b.getPassengers()) {
            if (p.getAgencyIndex() == null) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("passengerIndex", p.getAgencyIndex());
            m.put("seat", p.getUnitId());
            assigned.add(m);
        }
        r.accept("Εκδόθηκαν " + b.getPassengers().size() + " εισιτήρια επιβατών" + (b.getVehicles().isEmpty() ? "" : " και " + b.getVehicles().size() + " οχημάτων")
                + " · χρέωση " + Text.eur(tx.getAmount()) + " · " + balance(agency) + note[0], b.getId());
        r.setResultDetails(tx.getAmount(), agency.getWallet().getOwed(), assigned);
    }

    /** Η θέση της κράτησης για έναν επιβάτη του ISSUE: γραμμή (accommodationIndex) και καμπίνα (cabinNo) της γραμμής. */
    private static Passenger slotFor(Booking b, IssuedPassenger ip, Set<String> used) {
        if (ip.accommodationIndex() == null) {   // βρέφος χωρίς θέση
            return b.getPassengers().stream().filter(p -> p.isNoSeat() && !used.contains(p.getId())).findFirst()
                    .orElseThrow(() -> new BusinessException("Ο επιβάτης " + ip.index() + " δεν έχει θέση και η δέσμευση δεν περιλαμβάνει βρέφος χωρίς θέση"));
        }
        int i = ip.accommodationIndex();
        if (i < 0 || i >= b.getAgencyLines().size()) throw new BusinessException("Ο επιβάτης " + ip.index() + " αναφέρεται σε ανύπαρκτη γραμμή θέσεων " + i);
        AccommodationLine line = b.getAgencyLines().get(i);
        String unit = null;
        if (AgencyCodes.accommodation(line.getCategory()).category() == SeatCategory.CABIN) {
            int no = ip.cabinNo() == null ? 1 : ip.cabinNo();
            if (no < 1 || no > line.getUnitIds().size()) throw new BusinessException("Ο επιβάτης " + ip.index() + ": καμπίνα " + no + " ανύπαρκτη στη γραμμή " + i);
            unit = line.getUnitIds().get(no - 1);
        }
        String u = unit;
        return b.getPassengers().stream()
                .filter(p -> !p.isNoSeat() && Integer.valueOf(i).equals(p.getAccommodationIndex()) && !used.contains(p.getId()) && (u == null || u.equals(p.getUnitId())))
                .findFirst()
                .orElseThrow(() -> new BusinessException("Περισσότεροι επιβάτες από τις θέσεις της γραμμής " + i + (u == null ? "" : " (καμπίνα " + u + ")")));
    }

    private static int age(IssuedPassenger p, Sailing s) {
        if (p.birthDate() == null) return 30;
        int years = Period.between(p.birthDate(), s.getScheduledDeparture().toLocalDate()).getYears();
        if (years < 0) throw new BusinessException("Ημερομηνία γέννησης μετά το ταξίδι για τον επιβάτη " + p.index());
        return years;
    }

    // ------------------------------------------------------------------ CANCEL

    private void cancel(AgencyRequest r, Agency agency, LocalDateTime now) {
        Booking b = byRef(agency, r.getAgencyRef());
        boolean partial = !r.getPassengerIndexes().isEmpty() || !r.getVehicleIndexes().isEmpty();
        if (partial) {
            List<String> pax = new ArrayList<>(), veh = new ArrayList<>();
            for (int idx : r.getPassengerIndexes())
                pax.add(b.getPassengers().stream().filter(p -> Integer.valueOf(idx).equals(p.getAgencyIndex())).findFirst()
                        .orElseThrow(() -> new BusinessException("Άγνωστος επιβάτης με index " + idx + " στην κράτηση " + r.getAgencyRef())).getId());
            for (int idx : r.getVehicleIndexes())
                veh.add(b.getVehicles().stream().filter(x -> Integer.valueOf(idx).equals(x.getAgencyIndex())).findFirst()
                        .orElseThrow(() -> new BusinessException("Άγνωστο όχημα με index " + idx + " στην κράτηση " + r.getAgencyRef())).getId());
            boolean everything = pax.size() == b.getPassengers().size() && veh.size() == b.getVehicles().size();
            if (!everything) { partialCancel(r, agency, b, pax, veh, now); return; }
        }
        BigDecimal before = agency.getWallet().getOwed();
        CancellationService.CancellationResult res = cancellations.cancelByAgency(b, agency, now);
        r.accept(res.message() + " · μετά την πίστωση: " + balanceText(before.subtract(res.refundAmount())), b.getId());
        r.setResultDetails(res.refundAmount().negate(), before.subtract(res.refundAmount()), List.of());
    }

    private void partialCancel(AgencyRequest r, Agency agency, Booking pre, List<String> pax, List<String> veh, LocalDateTime now) {
        if (pre.getStatus() != BookingStatus.ISSUED) throw new BusinessException("Μερική ακύρωση γίνεται μόνο σε εκδομένη κράτηση");
        BigDecimal before = agency.getWallet().getOwed();
        BigDecimal credit = inventory.withSailing(pre.getSailingId(), () -> {
            Booking b = bookings.booking(pre.getId());
            Sailing s = bookings.sailing(b.getSailingId());
            if (s.getStatus() == gr.tuc.tuclines.model.SailingStatus.DEPARTED || s.getStatus().isFinal())
                throw new BusinessException("Το δρομολόγιο έχει ήδη " + s.getStatus().label().toLowerCase());
            BigDecimal removedPrice = BigDecimal.ZERO;
            for (String id : pax) removedPrice = removedPrice.add(b.getItemPrices().getOrDefault(id, BigDecimal.ZERO));
            for (String id : veh) removedPrice = removedPrice.add(b.getItemPrices().getOrDefault(id, BigDecimal.ZERO));
            BigDecimal ratio = policies.customerRefund().refundRatio(b, s, now);
            BigDecimal c = agency.netAmount(removedPrice).multiply(ratio).setScale(2, RoundingMode.HALF_UP);
            List<String> items = new ArrayList<>(pax);
            items.addAll(veh);
            tickets.cancelFor(b, items);
            s.getInventory().release(b.remove(pax, veh));
            bookings.saveAll(b, s);
            if (c.signum() > 0) refunds.enqueueAgencyCredit(b, c, now);
            return c;
        });
        r.accept("Ακυρώθηκαν " + pax.size() + " επιβάτες" + (veh.isEmpty() ? "" : " και " + veh.size() + " οχήματα") + " · πίστωση " + Text.eur(credit)
                + " · μετά την πίστωση: " + balanceText(before.subtract(credit)), pre.getId());
        r.setResultDetails(credit.negate(), before.subtract(credit), List.of());
    }

    private Booking byRef(Agency a, String ref) {
        return bookingDao.findByAgencyRef(a.getId(), ref)
                .orElseThrow(() -> new BusinessException("Δεν βρέθηκε κράτηση με αναφορά " + ref));
    }

    /** «οφειλή 63,12 €» ή, αν το πρακτορείο έχει πληρώσει παραπάνω, «πιστωτικό υπόλοιπο 100,00 €». */
    static String balance(Agency a) { return balanceText(a.getWallet().getOwed()); }

    static String balanceText(BigDecimal owed) {
        return owed.signum() < 0 ? "πιστωτικό υπόλοιπο " + Text.eur(owed.negate()) : "οφειλή " + Text.eur(owed);
    }
}
