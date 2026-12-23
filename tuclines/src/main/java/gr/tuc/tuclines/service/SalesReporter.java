package gr.tuc.tuclines.service;

import gr.tuc.tuclines.external.agency.AgencyOutbox;
import gr.tuc.tuclines.external.mock.AgencyCodes;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.SeatUnit;
import gr.tuc.tuclines.model.Vehicle;
import gr.tuc.tuclines.model.Vessel;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Δήλωση πωλήσεων και ακυρώσεων εκτός πρακτορείων (ιστότοπος/GUI) στην Agency Service, ώστε τα πρακτορεία να
 * βλέπουν σωστή διαθεσιμότητα (§3.4). Οι κρατήσεις πρακτορείων δεν δηλώνονται: το πρακτορείο τις μαθαίνει από τα
 * αποτελέσματα. Οι αλλαγές της εταιρείας (π.χ. ακύρωση λόγω καιρού) επίσης δεν δηλώνονται.
 */
public class SalesReporter {
    public static final String CHANNEL = "WEB";

    private final AgencyOutbox outbox;
    private final BookingService bookings;

    public SalesReporter(AgencyOutbox outbox, BookingService bookings) { this.outbox = outbox; this.bookings = bookings; }

    public void sold(Booking b, String sailingId, LocalDateTime at) { report("SOLD", b, sailingId, at); }
    public void cancelled(Booking b, String sailingId, LocalDateTime at) { report("CANCELLED", b, sailingId, at); }

    private void report(String type, Booking b, String sailingId, LocalDateTime at) {
        if (b.getCustomerId() == null) return;
        Map<String, Integer> items = items(b, bookings.vessel(bookings.sailing(sailingId)));
        if (!items.isEmpty()) outbox.enqueueSale(type, sailingId, CHANNEL, at, items);
    }

    /** Ποσότητα ανά κατηγορία της Agency Service· μια καμπίνα μετρά ως μία μονάδα. */
    static Map<String, Integer> items(Booking b, Vessel v) {
        Map<String, Integer> out = new LinkedHashMap<>();
        Set<String> cabins = new LinkedHashSet<>();
        for (Passenger p : b.getPassengers()) {
            if (p.isNoSeat()) continue;
            if (p.getSeatCategory() == SeatCategory.CABIN) { if (p.getUnitId() != null) cabins.add(p.getUnitId()); continue; }
            out.merge(AgencyCodes.code(p.getSeatCategory(), 0), 1, Integer::sum);
        }
        for (String c : cabins) {
            int berths = v.findUnit(c).map(SeatUnit::getBerths).orElse(4);
            out.merge(AgencyCodes.code(SeatCategory.CABIN, berths), 1, Integer::sum);
        }
        for (Vehicle x : b.getVehicles()) out.merge(AgencyCodes.code(x.getType()), 1, Integer::sum);
        return out;
    }
}
