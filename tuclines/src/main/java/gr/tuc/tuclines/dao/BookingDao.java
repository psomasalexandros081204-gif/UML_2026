package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.Booking;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BookingDao extends Dao<Booking, String> {
    List<Booking> findBySailing(String sailingId);
    List<Booking> findByCustomer(String customerId);
    Optional<Booking> findByAgencyRef(String agencyId, String agencyRef);
    /** Προσωρινές κρατήσεις με προθεσμία ≤ t, ταξινομημένες κατά id (επαναληψιμότητα). */
    List<Booking> findExpiredHolds(LocalDateTime t);
}
