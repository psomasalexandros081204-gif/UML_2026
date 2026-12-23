package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.BookingDao;
import gr.tuc.tuclines.dao.SailingDao;
import gr.tuc.tuclines.event.EventBus;
import gr.tuc.tuclines.event.SailingStatusChanged;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Κύκλος ζωής δρομολογίων (FR-04, §8.2). Κάθε αλλαγή γίνεται μέσα στο lock του δρομολογίου και
 * δημοσιεύεται ως SailingStatusChanged — ειδοποιήσεις και επιστροφές τις αναλαμβάνουν οι ακροατές.
 */
public class SailingLifecycleService {
    private final SailingDao sailings;
    private final BookingDao bookingDao;
    private final BookingService bookings;
    private final TicketIssuer tickets;
    private final InventoryService inventory;
    private final EventBus bus;

    public SailingLifecycleService(SailingDao sailings, BookingDao bookingDao, BookingService bookings, TicketIssuer tickets,
                                   InventoryService inventory, EventBus bus) {
        this.sailings = sailings; this.bookingDao = bookingDao; this.bookings = bookings; this.tickets = tickets;
        this.inventory = inventory; this.bus = bus;
    }

    public void transition(Sailing s, SailingStatus to, String reason, LocalDateTime now) {
        inventory.withSailing(s.getId(), () -> {
            SailingStatus from = s.transitionTo(to);
            sailings.save(s);
            bus.publish(new SailingStatusChanged(s, from, to, reason, now));
        });
    }

    /** Ορίζει τη συνολική καθυστέρηση (από την προγραμματισμένη ώρα) και περνά σε «Σε καθυστέρηση». */
    public void delay(Sailing s, int totalDelayMinutes, String reason, LocalDateTime now) {
        inventory.withSailing(s.getId(), () -> {
            if (totalDelayMinutes <= s.getDelayMinutes()) return;
            s.setDelayMinutes(totalDelayMinutes);
            if (s.getStatus() == SailingStatus.DELAYED) {
                sailings.save(s);
                bus.publish(new SailingStatusChanged(s, SailingStatus.DELAYED, SailingStatus.DELAYED, reason, now));
            } else {
                transition(s, SailingStatus.DELAYED, reason, now);
            }
        });
    }

    public void cancel(Sailing s, String reason, LocalDateTime now) { transition(s, SailingStatus.CANCELLED, reason, now); }

    /**
     * Βήμα 6 της προσομοίωσης: χρονικές μεταβάσεις με βάση την ΠΡΑΓΜΑΤΙΚΗ ώρα αναχώρησης
     * (οι προθεσμίες check-in επανυπολογίζονται μετά από καθυστέρηση, §2.9).
     * @param cleared δρομολόγια που έλαβαν επιβεβαίωση καιρού στο βήμα 3 και μπορούν να αναχωρήσουν
     */
    public List<String> advance(LocalDateTime t, Set<String> cleared) {
        List<String> log = new ArrayList<>();
        for (Sailing s : sailings.findDepartingBetween(t.minusDays(2), t.plusHours(3))) {
            if (s.getStatus().isFinal()) continue;
            for (int guard = 0; guard < 4; guard++) {
                SailingStatus next = nextStatus(s, t, cleared);
                if (next == null) break;
                transition(s, next, null, t);
                log.add(s.getId() + ": " + next.label() + lateNote(s, next, t));
                if (next == SailingStatus.DEPARTED) onDeparture(s, t);
                if (next == SailingStatus.COMPLETED) onCompletion(s, t);
            }
        }
        return log;
    }

    /**
     * Αν η μετάβαση έπρεπε να γίνει σε προηγούμενη ώρα (π.χ. το check-in άνοιγε πριν από την αρχή της προσομοίωσης),
     * το λέει, ώστε να μην φαίνεται λάθος ότι άνοιξε και έκλεισε στο ίδιο βήμα.
     */
    private static String lateNote(Sailing s, SailingStatus next, LocalDateTime t) {
        LocalDateTime due = switch (next) {
            case CHECKIN_OPEN -> s.effectiveDeparture().minusHours(2);
            case CHECKIN_CLOSED -> s.effectiveDeparture().minusHours(1);
            default -> null;
        };
        return due != null && due.isBefore(t) ? " (προβλεπόταν " + Text.hour(due) + ", εκτελέστηκε στο πρώτο διαθέσιμο βήμα)" : "";
    }

    private static SailingStatus nextStatus(Sailing s, LocalDateTime t, Set<String> cleared) {
        LocalDateTime dep = s.effectiveDeparture();
        boolean openWindow = !t.isBefore(dep.minusHours(2));
        boolean closeWindow = !t.isBefore(dep.minusHours(1));
        boolean departureTime = !t.isBefore(dep);
        return switch (s.getStatus()) {
            case SCHEDULED -> openWindow ? SailingStatus.CHECKIN_OPEN : null;
            case CHECKIN_OPEN -> closeWindow ? SailingStatus.CHECKIN_CLOSED : null;
            case CHECKIN_CLOSED -> departureTime && cleared.contains(s.getId()) ? SailingStatus.DEPARTED : null;
            case DELAYED -> departureTime ? (cleared.contains(s.getId()) ? SailingStatus.DEPARTED : null)
                    : closeWindow ? SailingStatus.CHECKIN_CLOSED : openWindow ? SailingStatus.CHECKIN_OPEN : null;
            case DEPARTED -> !t.isBefore(s.estimatedArrival()) ? SailingStatus.COMPLETED : null;
            default -> null;
        };
    }

    /**
     * Νέα εκτέλεση με μεταγενέστερη ημέρα D+0: όσα δρομολόγια έχουν ολοκληρωθεί πριν από την αρχή
     * σημειώνονται ως ολοκληρωμένα (χωρίς ειδοποιήσεις — είναι «ιστορικό»), μαζί με τις κρατήσεις τους.
     */
    public int completeBefore(LocalDateTime start) {
        int n = 0;
        for (Sailing s : sailings.findDepartingBetween(LocalDateTime.of(2000, 1, 1, 0, 0), start)) {
            if (s.getStatus().isFinal() || s.estimatedArrival().isAfter(start)) continue;
            for (SailingStatus st : List.of(SailingStatus.CHECKIN_OPEN, SailingStatus.CHECKIN_CLOSED, SailingStatus.DEPARTED, SailingStatus.COMPLETED))
                if (s.getStatus().allowedNext().contains(st)) s.transitionTo(st);
            for (Booking b : bookingDao.findBySailing(s.getId())) {
                if (b.getStatus() == BookingStatus.PROVISIONAL) { inventory.release(b, s); b.transitionTo(BookingStatus.EXPIRED); bookingDao.save(b); }
                else if (b.getStatus() == BookingStatus.ISSUED || b.getStatus() == BookingStatus.CHECKED_IN) { b.transitionTo(BookingStatus.COMPLETED); bookingDao.save(b); }
            }
            sailings.save(s);
            n++;
        }
        return n;
    }

    /** Όσες προσωρινές κρατήσεις έμειναν απλήρωτες λήγουν με την αναχώρηση. */
    private void onDeparture(Sailing s, LocalDateTime t) {
        inventory.withSailing(s.getId(), () -> {
            for (Booking b : bookingDao.findBySailing(s.getId()))
                if (b.getStatus() == BookingStatus.PROVISIONAL) bookings.close(b, s, BookingStatus.EXPIRED, t);
        });
    }

    private void onCompletion(Sailing s, LocalDateTime t) {
        inventory.withSailing(s.getId(), () -> {
            for (Booking b : bookingDao.findBySailing(s.getId())) {
                if (b.getStatus() == BookingStatus.ISSUED || b.getStatus() == BookingStatus.CHECKED_IN) {
                    tickets.markUsed(b);
                    bookings.changeStatus(b, BookingStatus.COMPLETED, t);
                }
            }
        });
    }
}
