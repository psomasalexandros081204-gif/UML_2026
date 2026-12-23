package gr.tuc.tuclines.service;

import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;

import java.time.LocalDateTime;
import java.util.List;

/** Check-in (UC-C07, FR-09): επιτρέπεται όσο το δρομολόγιο είναι «Ανοιχτό check-in» (2 ώρες έως 1 ώρα πριν). */
public class CheckInService {
    private final BookingService bookings;
    private final InventoryService inventory;

    public CheckInService(BookingService bookings, InventoryService inventory) {
        this.bookings = bookings; this.inventory = inventory;
    }

    public Booking checkIn(String bookingId, String customerId, List<String> passengerIds, LocalDateTime now) {
        Booking pre = bookings.booking(bookingId);
        return inventory.withSailing(pre.getSailingId(), () -> {
            Booking b = bookings.booking(bookingId);
            Sailing s = bookings.sailing(b.getSailingId());
            if (!customerId.equals(b.getCustomerId())) throw new BusinessException("Η κράτηση δεν ανήκει σε αυτόν τον πελάτη");
            if (s.getStatus() != SailingStatus.CHECKIN_OPEN)
                throw new BusinessException("Το check-in δεν είναι ανοιχτό (" + s.getStatus().label() + "). Ανοίγει 2 ώρες πριν την αναχώρηση.");
            if (b.getStatus() != BookingStatus.ISSUED && b.getStatus() != BookingStatus.CHECKED_IN)
                throw new BusinessException("Check-in μόνο για εκδομένα εισιτήρια");
            if (passengerIds == null || passengerIds.isEmpty()) throw new BusinessException("Επιλέξτε τουλάχιστον έναν επιβάτη");
            for (String id : passengerIds) {
                Passenger p = b.findPassenger(id);
                p.setCheckedIn(true);
            }
            if (b.getStatus() == BookingStatus.ISSUED) bookings.changeStatus(b, BookingStatus.CHECKED_IN, now);
            else bookings.saveAll(b);
            return b;
        });
    }
}
