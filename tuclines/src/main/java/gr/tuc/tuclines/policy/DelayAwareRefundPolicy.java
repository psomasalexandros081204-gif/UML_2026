package gr.tuc.tuclines.policy;

import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ΚΠ-ΑΚΥ-4: αν το δρομολόγιο καθυστερεί πάνω από 90 λεπτά (Κανονισμός ΕΕ 1177/2010),
 * επιστρέφεται 100%· αλλιώς ισχύει η βασική πολιτική που τυλίγει.
 */
public class DelayAwareRefundPolicy implements RefundPolicy {
    public static final int THRESHOLD_MINUTES = 90;
    private final RefundPolicy base;

    public DelayAwareRefundPolicy(RefundPolicy base) { this.base = base; }

    @Override public BigDecimal refundRatio(Booking booking, Sailing sailing, LocalDateTime now) {
        boolean notYetDeparted = !sailing.getStatus().isFinal() && sailing.getStatus() != SailingStatus.DEPARTED;
        if (notYetDeparted && sailing.getDelayMinutes() > THRESHOLD_MINUTES) return BigDecimal.ONE;
        return base.refundRatio(booking, sailing, now);
    }
    @Override public String name() { return base.name() + " + πλήρης σε καθυστέρηση >90′ (ΚΠ-ΑΚΥ-4)"; }
}
