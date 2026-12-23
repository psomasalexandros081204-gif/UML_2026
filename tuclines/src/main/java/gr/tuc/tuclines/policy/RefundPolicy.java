package gr.tuc.tuclines.policy;

import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Sailing;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Strategy: τι ποσοστό επιστρέφεται όταν ακυρώνεται μια κράτηση. */
public interface RefundPolicy {
    /** Ποσοστό 0..1 της αξίας της κράτησης. */
    BigDecimal refundRatio(Booking booking, Sailing sailing, LocalDateTime now);
    String name();
}
