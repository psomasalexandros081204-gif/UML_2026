package gr.tuc.tuclines.notification;

import gr.tuc.tuclines.dao.BookingDao;
import gr.tuc.tuclines.event.SailingStatusChanged;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.SailingStatus;
import gr.tuc.tuclines.service.RouteNames;

import java.util.function.Consumer;

/**
 * Observer: ειδοποιεί όσους έχουν ενεργή κράτηση όταν ένα δρομολόγιο καθυστερεί ή ακυρώνεται (FR-17).
 * Εγγράφεται ΠΡΙΝ από τον ακροατή επιστροφών, ώστε να βλέπει τις κρατήσεις πριν κλείσουν.
 */
public class PassengerNotifier implements Consumer<SailingStatusChanged> {
    private final BookingDao bookings;
    private final NotificationService notifications;
    private final RouteNames routes;

    public PassengerNotifier(BookingDao bookings, NotificationService notifications, RouteNames routes) {
        this.bookings = bookings; this.notifications = notifications; this.routes = routes;
    }

    @Override public void accept(SailingStatusChanged e) {
        if (e.to() != SailingStatus.DELAYED && e.to() != SailingStatus.CANCELLED) return;
        String route = routes.of(e.sailing());
        String reason = e.reason() == null ? "επιχειρησιακοί λόγοι" : e.reason();
        for (Booking b : bookings.findBySailing(e.sailing().getId())) {
            if (!b.getStatus().holdsCapacity()) continue;
            if (e.to() == SailingStatus.DELAYED) {
                notifications.notify(b, true, e.occurredAt(), s -> new Messages.DelayNotice(s, route, e.sailing().effectiveDeparture(), reason));
            } else {
                notifications.notify(b, true, e.occurredAt(), s -> new Messages.CancellationNotice(s, route, e.sailing().getScheduledDeparture(), reason));
            }
        }
    }
}
