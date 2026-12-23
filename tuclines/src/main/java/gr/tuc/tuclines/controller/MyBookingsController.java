package gr.tuc.tuclines.controller;

import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.Notification;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;
import gr.tuc.tuclines.model.TxStatus;
import gr.tuc.tuclines.model.TxType;
import gr.tuc.tuclines.model.Vehicle;
import gr.tuc.tuclines.service.CancellationService;
import gr.tuc.tuclines.service.RescheduleService;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.NavBar;
import gr.tuc.tuclines.view.Screens;
import gr.tuc.tuclines.view.UiKit;
import gr.tuc.tuclines.view.customer.CancelView;
import gr.tuc.tuclines.view.customer.CheckInView;
import gr.tuc.tuclines.view.customer.MyBookingsView;
import gr.tuc.tuclines.view.customer.NotificationsView;
import gr.tuc.tuclines.view.customer.RescheduleView;

import java.time.Duration;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Οι κρατήσεις μου και ειδοποιήσεις (7.10) και οι ενέργειες πάνω σε μια κράτηση: check-in (7.7), ακύρωση (7.8), αλλαγή (7.9). */
public class MyBookingsController extends Controller {
    private final MyBookingsView bookings;
    private final NotificationsView notifications;
    private final CheckInView checkIn;
    private final CancelView cancel;
    private final RescheduleView reschedule;
    private final NavBar navBar;
    private final BookingFlowController flow;

    public MyBookingsController(AppContext ctx, Session session, MainFrame frame, MyBookingsView bookings, NotificationsView notifications,
                                CheckInView checkIn, CancelView cancel, RescheduleView reschedule, BookingFlowController flow) {
        super(ctx, session, frame);
        this.bookings = bookings; this.notifications = notifications; this.checkIn = checkIn; this.cancel = cancel;
        this.reschedule = reschedule; this.navBar = frame.nav(); this.flow = flow;

        frame.onShow(Screens.MY_BOOKINGS, this::refreshBookings);
        bookings.onSelection(this::showSelected);
        bookings.onPay(e -> withSelected(b -> { session.bookingId = b.getId(); flow.showPricing(b); nav.show(Screens.PRICING); }));
        bookings.onCheckIn(e -> withSelected(b -> { checkIn.setCode(b.getId()); loadCheckIn(); nav.show(Screens.CHECK_IN); }));
        bookings.onCancel(e -> withSelected(b -> { session.bookingId = b.getId(); previewCancel(b); nav.show(Screens.CANCEL); }));
        bookings.onReschedule(e -> withSelected(b -> {
            session.bookingId = b.getId();
            Sailing s = ctx.bookingService.sailing(b.getSailingId());
            reschedule.start(b.getId() + " · " + describe(s), s.getScheduledDeparture().toLocalDate().plusDays(1));
            nav.show(Screens.RESCHEDULE);
        }));
        bookings.onAllNotifications(e -> nav.show(Screens.NOTIFICATIONS));

        frame.onShow(Screens.NOTIFICATIONS, this::refreshNotifications);
        notifications.onMarkRead(e -> { ctx.notificationService.markAllRead(session.customerId()); ctx.save(); refreshNotifications(); });

        frame.onShow(Screens.CHECK_IN, () -> { if (checkIn.code().isEmpty()) checkIn.clear(); });
        checkIn.onFind(e -> loadCheckIn());
        checkIn.onBack(e -> nav.back(Screens.MY_BOOKINGS));
        checkIn.onComplete(e -> attempt(checkIn, () -> {
            List<String> ids = checkIn.selectedPassengers();
            ctx.checkInService.checkIn(checkIn.code(), session.customerId(), ids, now());
            ctx.save();
            loadCheckIn();
            checkIn.showSuccess("Ολοκληρώθηκε το check-in για " + ids.size() + " επιβάτες");
        }));

        cancel.onBack(e -> nav.back(Screens.MY_BOOKINGS));
        cancel.onConfirm(e -> attempt(cancel, () -> {
            CancellationService.CancellationResult r = ctx.cancellationService.cancelByCustomer(session.bookingId, session.customerId(), now());
            ctx.save();
            cancel.done(r.message() + " · επιστροφή " + UiKit.money(r.refundAmount()) + refundState(session.bookingId));
        }));

        reschedule.onBack(e -> nav.back(Screens.MY_BOOKINGS));
        reschedule.onCheck(e -> attempt(reschedule, this::findAlternatives));
        reschedule.onOptionChanged(e -> previewReschedule());
        reschedule.onConfirm(e -> attempt(reschedule, () -> {
            RescheduleView.Option o = reschedule.selected();
            RescheduleService.RescheduleResult r = ctx.rescheduleService.move(session.bookingId, session.customerId(), o.sailingId(), now());
            ctx.save();
            reschedule.done(r.message());
        }));
    }

    private void withSelected(java.util.function.Consumer<Booking> action) {
        MyBookingsView.Row r = bookings.selected();
        if (r == null) { bookings.showError("Επιλέξτε κράτηση"); return; }
        attempt(bookings, () -> action.accept(ctx.bookingService.booking(r.id())));
    }

    // ------------------------------------------------------------------ 7.10

    public void refreshBookings() {
        if (!session.isCustomer()) return;
        List<MyBookingsView.Row> rows = new ArrayList<>();
        for (Booking b : ctx.bookingService.forCustomer(session.customerId())) {
            Sailing s = ctx.bookingService.sailing(b.getSailingId());
            String status = b.getStatus().label();
            if (b.getStatus().holdsCapacity() && (s.getStatus() == SailingStatus.DELAYED || s.getDelayMinutes() > 0)) status += " · δρομολόγιο +" + s.getDelayMinutes() / 60 + "ω";
            rows.add(new MyBookingsView.Row(b.getId(), ctx.routes.of(s), UiKit.dateTime(s.effectiveDeparture()), status, UiKit.money(b.getTotalAmount())));
        }
        bookings.showBookings(rows);
        List<String> notes = new ArrayList<>();
        for (Notification n : ctx.notificationService.inAppFor(session.customerId()).stream().limit(8).toList())
            notes.add((n.isRead() ? "" : "● ") + UiKit.shortDateTime(n.getCreatedAt()) + " — " + n.getTitle());
        bookings.showNotifications(notes);
        updateBadge();
    }

    private void showSelected() {
        MyBookingsView.Row r = bookings.selected();
        if (r == null) { bookings.setActions(false, false, false, false); return; }
        Booking b = ctx.bookingService.booking(r.id());
        Sailing s = ctx.bookingService.sailing(b.getSailingId());
        StringBuilder t = new StringBuilder();
        t.append("Κράτηση ").append(b.getId()).append(" — ").append(b.getStatus().label()).append('\n');
        t.append(describe(s)).append('\n');
        t.append("Κατάσταση δρομολογίου: ").append(statusText(s)).append('\n');
        if (b.getStatus() == BookingStatus.PROVISIONAL) t.append("Δέσμευση έως: ").append(UiKit.dateTime(b.getExpiresAt())).append(" (ώρα προσομοίωσης)\n");
        t.append("\nΕπιβάτες:\n");
        for (Passenger p : b.getPassengers())
            t.append("  • ").append(p.getFullName()).append(" — ").append(p.getSeatCategory().label())
                    .append(p.getUnitId() == null ? "" : " " + p.getUnitId()).append(p.isCheckedIn() ? " — check-in ✓" : "").append('\n');
        for (Vehicle v : b.getVehicles()) t.append("  • ").append(v).append('\n');
        t.append("\nΣύνολο: ").append(UiKit.money(b.getTotalAmount()));
        if (b.getPromoCode() != null) t.append(" (κωδικός ").append(b.getPromoCode()).append(")");
        t.append('\n');
        for (FinancialTransaction tx : ctx.refundService.forBooking(b.getId())) {
            String kind = tx.getType() == TxType.CHARGE ? "Χρέωση" : tx.getType() == TxType.REFUND ? "Επιστροφή" : tx.getType().label();
            String st = tx.getStatus() == TxStatus.SUCCESS ? "ολοκληρώθηκε" : tx.getStatus() == TxStatus.FAILED ? "απέτυχε — " + tx.getMessage() : "εκκρεμεί";
            t.append(kind).append(' ').append(UiKit.money(tx.getAmount())).append(" — ").append(st).append('\n');
        }
        bookings.showDetails(t.toString());

        boolean active = b.getStatus().holdsCapacity() && s.getStatus() != SailingStatus.DEPARTED && !s.getStatus().isFinal();
        boolean canPay = b.getStatus() == BookingStatus.PROVISIONAL && !b.isHoldExpiredAt(now());
        boolean canCheckIn = (b.getStatus() == BookingStatus.ISSUED || b.getStatus() == BookingStatus.CHECKED_IN) && s.getStatus() == SailingStatus.CHECKIN_OPEN;
        boolean canReschedule = b.getStatus() == BookingStatus.ISSUED
                && (s.getStatus() == SailingStatus.SCHEDULED || s.getStatus() == SailingStatus.DELAYED)
                && now().isBefore(s.effectiveDeparture().minusHours(2));
        bookings.setActions(canPay, canCheckIn, canReschedule, active);
        if (b.getStatus() == BookingStatus.ISSUED && !canCheckIn && active)
            bookings.showInfo("Το check-in ανοίγει στις " + UiKit.dateTime(s.effectiveDeparture().minusHours(2)));
        else if (!active && !canPay) bookings.showInfo(noActionsReason(b, s));
        else bookings.clearMessage();
    }

    /** Γιατί μια κράτηση δεν επιτρέπει καμία ενέργεια — ώστε τα ανενεργά κουμπιά να μην μένουν ανεξήγητα. */
    private static String noActionsReason(Booking b, Sailing s) {
        return switch (b.getStatus()) {
            case COMPLETED -> "Το ταξίδι ολοκληρώθηκε· η κράτηση φυλάσσεται για το ιστορικό σας.";
            case CANCELLED -> "Η κράτηση έχει ακυρωθεί.";
            case EXPIRED -> "Η προσωρινή κράτηση έληξε χωρίς πληρωμή· οι θέσεις αποδεσμεύτηκαν.";
            default -> s.getStatus() == SailingStatus.DEPARTED ? "Το πλοίο έχει αναχωρήσει· δεν επιτρέπονται αλλαγές."
                    : "Το δρομολόγιο είναι " + s.getStatus().label().toLowerCase(UiKit.GREEK) + "· δεν επιτρέπονται αλλαγές.";
        };
    }

    // ------------------------------------------------------------------ ειδοποιήσεις

    private void refreshNotifications() {
        if (!session.isCustomer()) return;
        notifications.show(ctx.notificationService.inAppFor(session.customerId()).stream()
                .map(n -> new NotificationsView.Row(UiKit.shortDateTime(n.getCreatedAt()), n.getTitle(), n.getMessage(), n.isRead())).toList());
        updateBadge();
    }

    public void updateBadge() {
        if (!session.isCustomer()) return;
        long unread = ctx.notificationService.unreadCount(session.customerId());
        navBar.setBadge(Screens.NOTIFICATIONS, (int) unread);
    }

    // ------------------------------------------------------------------ 7.7 Check-in

    private void loadCheckIn() {
        attempt(checkIn, () -> {
            if (checkIn.code().isEmpty()) throw new IllegalArgumentException("Δώστε κωδικό κράτησης");
            Booking b = ctx.bookingService.booking(checkIn.code());
            if (!session.customerId().equals(b.getCustomerId())) throw new IllegalArgumentException("Η κράτηση δεν βρέθηκε στον λογαριασμό σας");
            Sailing s = ctx.bookingService.sailing(b.getSailingId());
            boolean open = s.getStatus() == SailingStatus.CHECKIN_OPEN
                    && (b.getStatus() == BookingStatus.ISSUED || b.getStatus() == BookingStatus.CHECKED_IN);
            String state = open ? "Το check-in είναι ανοιχτό έως " + UiKit.time(s.effectiveDeparture().minusHours(1))
                    : "Το check-in είναι κλειστό · ανοίγει " + UiKit.dateTime(s.effectiveDeparture().minusHours(2))
                      + " και κλείνει " + UiKit.time(s.effectiveDeparture().minusHours(1));
            if (!b.getStatus().holdsCapacity()) state = "Η κράτηση είναι " + b.getStatus().label().toLowerCase();
            Map<String, Map.Entry<String, Boolean>> pax = new LinkedHashMap<>();
            for (Passenger p : b.getPassengers()) pax.put(p.getId(), new AbstractMap.SimpleEntry<>(p.getFullName(), p.isCheckedIn()));
            checkIn.showBooking(describe(s), open, state, pax);
        });
    }

    // ------------------------------------------------------------------ 7.8 Ακύρωση

    private void previewCancel(Booking b) {
        Sailing s = ctx.bookingService.sailing(b.getSailingId());
        Duration left = Duration.between(now(), s.getScheduledDeparture());
        String hours = left.isNegative() ? "—" : left.toDays() > 0 ? left.toDays() + " ημέρες και " + left.toHoursPart() + " ώρες" : left.toHours() + " ώρες";
        CancellationService.CancellationResult p = ctx.cancellationService.preview(b.getId(), now());
        cancel.showPreview(b.getId() + " · " + describe(s), hours, p.message(),
                UiKit.money(p.refundAmount()) + " (" + p.refundRatio().movePointRight(2).stripTrailingZeros().toPlainString() + "%)");
    }

    private String refundState(String bookingId) {
        return ctx.refundService.forBooking(bookingId).stream().filter(t -> t.getType() == TxType.REFUND).reduce((a, b) -> b)
                .map(t -> t.getStatus() == TxStatus.SUCCESS ? " — ολοκληρώθηκε στο αρχικό μέσο πληρωμής"
                        : " — προς διεκπεραίωση (" + t.getMessage() + "), νέα προσπάθεια στο επόμενο βήμα")
                .orElse("");
    }

    // ------------------------------------------------------------------ 7.9 Αλλαγή ημερομηνίας

    private void findAlternatives() {
        Booking b = ctx.bookingService.booking(session.bookingId);
        Sailing s = ctx.bookingService.sailing(b.getSailingId());
        List<Sailing> candidates = ctx.sailings.findByRouteAndDate(s.getOriginPortId(), s.getDestinationPortId(), reschedule.date());
        List<RescheduleView.Option> opts = new ArrayList<>();
        for (Sailing c : ctx.rescheduleService.alternatives(b.getId(), candidates, now()))
            opts.add(new RescheduleView.Option(c.getId(), UiKit.dateTime(c.effectiveDeparture()) + " · " + vesselName(c)));
        reschedule.showOptions(opts);
        if (opts.isEmpty()) reschedule.showInfo("Δεν υπάρχουν διαθέσιμα δρομολόγια στη σύνδεση αυτή την ημερομηνία.");
        else previewReschedule();
    }

    private void previewReschedule() {
        RescheduleView.Option o = reschedule.selected();
        if (o == null) { reschedule.showDifference("—"); return; }
        attempt(reschedule, () -> reschedule.showDifference(
                ctx.rescheduleService.preview(session.bookingId, session.customerId(), o.sailingId(), now()).message()));
    }
}
