package gr.tuc.tuclines.controller;

import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.model.Agency;
import gr.tuc.tuclines.model.AgencyRequest;
import gr.tuc.tuclines.model.FareTable;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingInventory;
import gr.tuc.tuclines.model.SailingTemplate;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.TxStatus;
import gr.tuc.tuclines.model.VehicleType;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.Screens;
import gr.tuc.tuclines.view.UiKit;
import gr.tuc.tuclines.view.admin.AdminMonitorView;
import gr.tuc.tuclines.view.admin.AdminPolicyView;
import gr.tuc.tuclines.view.admin.AdminScheduleView;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Οθόνες διαχειριστή: πρόγραμμα/πρότυπα, πολιτικές, παρακολούθηση. */
public class AdminController extends Controller {
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final AdminScheduleView schedule;
    private final AdminPolicyView policies;
    private final AdminMonitorView monitor;
    private boolean dateInitialised;

    public AdminController(AppContext ctx, Session session, MainFrame frame, AdminScheduleView schedule, AdminPolicyView policies, AdminMonitorView monitor) {
        super(ctx, session, frame);
        this.schedule = schedule; this.policies = policies; this.monitor = monitor;

        frame.onShow(Screens.ADMIN_SCHEDULE, () -> {
            if (!dateInitialised) { schedule.setDate(now().toLocalDate()); dateInitialised = true; }
            refreshSchedule();
        });
        schedule.onShow(e -> refreshSchedule());
        schedule.onDelay(e -> withSelected(id -> {
            String reason = schedule.askReason("Αιτία καθυστέρησης:");
            if (reason == null) return;
            ctx.adminService.delaySailing(id, 60, reason, now());
            done(schedule, "Το δρομολόγιο " + id + " καθυστερεί μία ακόμη ώρα· οι επιβάτες ειδοποιήθηκαν");
        }));
        schedule.onCancel(e -> withSelected(id -> {
            String reason = schedule.askReason("Αιτία ακύρωσης του " + id + " (όλοι οι επιβάτες παίρνουν πλήρη επιστροφή):");
            if (reason == null) return;
            ctx.adminService.cancelSailing(id, reason, now());
            done(schedule, "Το δρομολόγιο " + id + " ακυρώθηκε· έγιναν οι επιστροφές και οι ειδοποιήσεις");
        }));
        schedule.onNewTemplate(e -> createTemplate());

        frame.onShow(Screens.ADMIN_POLICIES, this::refreshPolicies);
        policies.onApply(e -> attempt(policies, () -> {
            ctx.policies.setRefund(policies.refund());
            ctx.policies.setWeather(policies.weather());
            ctx.policies.setAgencyPriority(policies.agency());
            ctx.save();
            refreshPolicies();
            policies.showSuccess("Οι πολιτικές ενημερώθηκαν και ισχύουν από το επόμενο βήμα");
        }));

        frame.onShow(Screens.ADMIN_MONITOR, this::refreshMonitor);
        monitor.onRefresh(e -> refreshMonitor());
    }

    /** Αποσύνδεση: η επόμενη σύνδεση δείχνει το πρόγραμμα της ημέρας της προσομοίωσης. */
    public void resetSession() { dateInitialised = false; }

    private void withSelected(java.util.function.Consumer<String> action) {
        AdminScheduleView.SailingRow r = schedule.selectedSailing();
        if (r == null) { schedule.showError("Επιλέξτε δρομολόγιο"); return; }
        attempt(schedule, () -> action.accept(r.id()));
    }

    private void done(gr.tuc.tuclines.view.Screen s, String msg) { ctx.save(); refreshSchedule(); s.showSuccess(msg); }

    // ------------------------------------------------------------------ πρόγραμμα

    public void refreshSchedule() {
        LocalDate d = schedule.date();
        List<Sailing> list = ctx.sailings.findDepartingBetween(d.atStartOfDay(), d.plusDays(1).atStartOfDay());
        List<AdminScheduleView.SailingRow> rows = new ArrayList<>();
        for (Sailing s : list) {
            SailingInventory i = s.getInventory();
            String free = i.available(SeatCategory.DECK) + " / " + i.available(SeatCategory.NUMBERED_SEAT) + " / "
                    + i.available(SeatCategory.CABIN) + " / " + i.availableVehicles(VehicleType.CAR);
            String dep = UiKit.dateTime(s.effectiveDeparture())
                    + (s.getDelayMinutes() > 0 ? " (αρχικά " + UiKit.time(s.getScheduledDeparture()) + ")" : "");
            String locked = switch (s.getStatus()) {
                case COMPLETED -> "το δρομολόγιο έχει ολοκληρωθεί — δεν επιτρέπεται καθυστέρηση ή ακύρωση";
                case CANCELLED -> "το δρομολόγιο έχει ήδη ακυρωθεί";
                case DEPARTED -> "το πλοίο έχει ήδη αναχωρήσει — δεν επιτρέπεται καθυστέρηση ή ακύρωση";
                default -> s.getStatus().isFinal() ? "το δρομολόγιο δεν αλλάζει πια" : null;
            };
            rows.add(new AdminScheduleView.SailingRow(s.getId(), ctx.routes.of(s), dep, vesselName(s), statusText(s), free, locked));
        }
        schedule.showSailings(rows);
        List<AdminScheduleView.TemplateRow> t = new ArrayList<>();
        for (SailingTemplate st : ctx.templates.findAll()) {
            String days = st.getDaysOfWeek().size() == 7 ? "Καθημερινά" : st.getDaysOfWeek().stream()
                    .map(w -> w.getDisplayName(TextStyle.SHORT, UiKit.GREEK)).collect(Collectors.joining(", "));
            t.add(new AdminScheduleView.TemplateRow(st.getId(), st.getName(), D.format(st.getValidFrom()) + " – " + D.format(st.getValidTo()), days));
        }
        schedule.showTemplates(t);
    }

    private void createTemplate() {
        AdminScheduleView.TemplateInput in = schedule.askTemplate(ctx.ports.findAll(), ctx.vessels.findAll());
        if (in == null) return;
        attempt(schedule, () -> {
            if (in.id().isBlank() || in.name().isBlank()) throw new IllegalArgumentException("Συμπληρώστε κωδικό και όνομα προτύπου");
            if (in.days().isEmpty()) throw new IllegalArgumentException("Επιλέξτε τουλάχιστον μία ημέρα");
            LocalTime time;
            LocalDate from, to;
            int minutes;
            try {
                time = LocalTime.parse(in.time());
                from = LocalDate.parse(in.from(), D);
                to = LocalDate.parse(in.to(), D);
                minutes = Integer.parseInt(in.minutes());
            } catch (RuntimeException e) {
                throw new IllegalArgumentException("Ελέγξτε ώρα (ΩΩ:ΛΛ), ημερομηνίες (ΗΗ/ΜΜ/ΕΕΕΕ) και διάρκεια");
            }
            if (minutes <= 0) throw new IllegalArgumentException("Η διάρκεια πρέπει να είναι θετική");
            FareTable fares = new FareTable();
            Map<String, String> f = in.fares();
            fare(f.get("Κατάστρωμα"), v -> fares.passenger(SeatCategory.DECK, v));
            fare(f.get("Αριθμημένη"), v -> fares.passenger(SeatCategory.NUMBERED_SEAT, v));
            fare(f.get("Καμπίνα"), v -> fares.passenger(SeatCategory.CABIN, v));
            fare(f.get("Μοτοσικλέτα"), v -> fares.vehicle(VehicleType.MOTORCYCLE, v));
            fare(f.get("Επιβατικό"), v -> fares.vehicle(VehicleType.CAR, v));
            fare(f.get("Φορτηγό"), v -> fares.vehicle(VehicleType.TRUCK, v));
            if (fares.getPassengerFares().isEmpty()) throw new IllegalArgumentException("Ορίστε τουλάχιστον έναν ναύλο επιβάτη");
            Sailing proto = new Sailing("PROTO-" + in.id(), in.origin().getId(), in.destination().getId(), in.vessel().getId(),
                    from.atTime(time), minutes, fares, SailingInventory.fromVessel(in.vessel()));
            SailingTemplate t = new SailingTemplate(in.id(), in.name(), proto, time, from, to, in.days());
            int n = ctx.scheduleService.createTemplate(t).size();
            ctx.save();
            refreshSchedule();
            schedule.showSuccess("Το πρότυπο δημιουργήθηκε με " + n + " αναχωρήσεις");
        });
    }

    private static void fare(String text, java.util.function.Consumer<String> set) {
        if (text == null || text.isBlank()) return;
        try {
            BigDecimal v = new BigDecimal(text.replace(',', '.'));
            if (v.signum() < 0) throw new NumberFormatException();
            set.accept(v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Μη έγκυρος ναύλος: " + text);
        }
    }

    // ------------------------------------------------------------------ πολιτικές

    private void refreshPolicies() {
        var p = ctx.policies;
        policies.showChoices(p.refundChoices(), p.refundKey(), p.weatherChoices(), p.weatherKey(), p.agencyChoices(), p.agencyKey());
        policies.showActive(p.describeActive());
    }

    // ------------------------------------------------------------------ παρακολούθηση

    public void refreshMonitor() {
        List<AdminMonitorView.AgencyRow> a = new ArrayList<>();
        for (Agency ag : ctx.agencies.findAll())
        {
            BigDecimal owed = ag.getWallet().getOwed();
            String balance = owed.signum() > 0 ? "Οφειλή " + UiKit.money(owed) : owed.signum() < 0 ? "Πιστωτικό υπόλοιπο " + UiKit.money(owed.negate()) : "—";
            a.add(new AdminMonitorView.AgencyRow(ag.getName() + " (" + ag.getId() + ")", ag.getCommissionRate().movePointRight(2).stripTrailingZeros().toPlainString() + "%",
                    UiKit.money(ag.getWallet().getCreditLimit()), balance, UiKit.money(ag.getWallet().available())));
        }
        List<AdminMonitorView.RequestRow> r = new ArrayList<>();
        List<AgencyRequest> reqs = new ArrayList<>(ctx.agencyRequests.findAll());
        reqs.sort(Comparator.comparing(AgencyRequest::getTimestamp).reversed());
        for (AgencyRequest q : reqs)
            r.add(new AdminMonitorView.RequestRow(UiKit.shortDateTime(q.getTimestamp()), UiKit.shortDateTime(q.getProcessedAt()), q.getAgencyId(), q.getType() == null ? "—" : q.getType().label(),
                    q.getOutcome() == AgencyRequest.Outcome.ACCEPTED ? "Δεκτό" : q.getOutcome() == AgencyRequest.Outcome.REJECTED ? "Απορρίφθηκε" : "Εκκρεμεί",
                    q.getResultMessage()));
        List<AdminMonitorView.TxRow> t = new ArrayList<>();
        List<FinancialTransaction> txs = new ArrayList<>(ctx.transactions.findAll());
        txs.sort(Comparator.comparing(FinancialTransaction::getId).reversed());
        for (FinancialTransaction x : txs)
            t.add(new AdminMonitorView.TxRow(x.getId(), UiKit.shortDateTime(x.getUpdatedAt()), x.getType().label(), UiKit.money(x.getAmount()),
                    x.getBookingId() != null ? x.getBookingId() : x.getAgencyId() != null ? x.getAgencyId() : "—",
                    x.getStatus() == TxStatus.SUCCESS ? "Επιτυχής" : x.getStatus() == TxStatus.FAILED ? "Απέτυχε" : "Εκκρεμεί",
                    x.getAttempts(), x.getMessage() == null ? "" : x.getMessage()));
        monitor.show(a, r, t);
    }
}
