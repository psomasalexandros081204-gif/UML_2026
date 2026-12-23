package gr.tuc.tuclines.policy;

import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Sailing;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** ΚΠ-ΑΚΥ-2: ακύρωση με υπαιτιότητα εταιρείας ή καιρού — πάντα 100%. */
public class FullRefundPolicy implements RefundPolicy {
    @Override public BigDecimal refundRatio(Booking booking, Sailing sailing, LocalDateTime now) { return BigDecimal.ONE; }
    @Override public String name() { return "Πλήρης επιστροφή (ΚΠ-ΑΚΥ-2)"; }
}
