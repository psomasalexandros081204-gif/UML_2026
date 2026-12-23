package gr.tuc.tuclines.external.payment;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Adaptee: προσομοίωση IRIS με εντελώς διαφορετική διεπαφή από τις κάρτες
 * (ποσά ως κείμενο, καταστάσεις ISO 20022 "ACCP"/"RJCT", εξαίρεση όταν δεν απαντά).
 */
public class SimulatedIrisProvider {
    public record IrisTransfer(String transferId, String status, String reasonCode) { }

    /** Ο πάροχος δεν απάντησε (δίκτυο). */
    public static class IrisTimeoutException extends RuntimeException {
        public IrisTimeoutException(String m) { super(m); }
    }

    private final Set<String> rejectedMobiles = new HashSet<>();
    private final Set<LocalDateTime> offlineHours = new HashSet<>();
    private final Supplier<LocalDateTime> clock;
    private int sequence;

    public SimulatedIrisProvider(Supplier<LocalDateTime> clock) { this.clock = clock; }

    public void rejectMobile(String mobile) { rejectedMobiles.add(mobile); }
    public void offlineAt(LocalDateTime hour) { offlineHours.add(hour); }

    public synchronized IrisTransfer requestPayment(String payerMobile, String amount, String remittanceInfo) {
        if (offlineHours.contains(clock.get())) throw new IrisTimeoutException("IRIS timeout");
        if (rejectedMobiles.contains(payerMobile)) return new IrisTransfer(null, "RJCT", "AM04");
        return new IrisTransfer(String.format("IRIS%06d", ++sequence), "ACCP", null);
    }

    public synchronized IrisTransfer returnFunds(String originalTransferId, String amount, String remittanceInfo) {
        if (offlineHours.contains(clock.get())) throw new IrisTimeoutException("IRIS timeout");
        return new IrisTransfer(String.format("IRIS%06d", ++sequence), "ACCP", null);
    }
}
