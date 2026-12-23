package gr.tuc.tuclines.policy;

import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Sailing;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

/** ΚΠ-ΑΚΥ-1: ≥ 7 ημέρες 100%, ≥ 24 ώρες 50%, αλλιώς 0%. Μετράει από την προγραμματισμένη αναχώρηση. */
public class TimeBasedRefundPolicy implements RefundPolicy {
    static final BigDecimal HALF = new BigDecimal("0.50");

    @Override public BigDecimal refundRatio(Booking booking, Sailing sailing, LocalDateTime now) {
        if (Duration.between(now, sailing.getScheduledDeparture()).compareTo(Duration.ofDays(7)) >= 0) return BigDecimal.ONE;
        if (Duration.between(now, sailing.getScheduledDeparture()).compareTo(Duration.ofHours(24)) >= 0) return HALF;
        return BigDecimal.ZERO;
    }
    @Override public String name() { return "Κλίμακα χρόνου (ΚΠ-ΑΚΥ-1)"; }
}
