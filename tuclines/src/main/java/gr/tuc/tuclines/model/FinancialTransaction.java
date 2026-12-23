package gr.tuc.tuclines.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Οικονομική συναλλαγή (ΟικονομικήΣυναλλαγή, §8.1). Η κατάστασή της είναι ανεξάρτητη από την κράτηση. */
public class FinancialTransaction implements Identifiable {
    private String id;
    private TxType type;
    private TxStatus status = TxStatus.PENDING;
    private BigDecimal amount;
    private String bookingId;
    private String customerId;
    private String agencyId;
    private String paymentMethodId;
    private String gatewayRef;     // αναφορά του παρόχου
    private String message;
    private int attempts;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public FinancialTransaction() { }
    public FinancialTransaction(String id, TxType type, BigDecimal amount, String bookingId,
                                String customerId, String agencyId, String paymentMethodId, LocalDateTime createdAt) {
        this.id = id; this.type = type; this.amount = amount; this.bookingId = bookingId;
        this.customerId = customerId; this.agencyId = agencyId; this.paymentMethodId = paymentMethodId;
        this.createdAt = createdAt; this.updatedAt = createdAt;
    }

    public void markSuccess(String gatewayRef, LocalDateTime at) {
        this.status = TxStatus.SUCCESS; this.gatewayRef = gatewayRef; this.attempts++; this.updatedAt = at;
        // η αιτία μιας προηγούμενης αποτυχίας κρατιέται για τον διαχειριστή
        this.message = message == null ? null : "Προηγούμενη αποτυχία: " + message;
    }
    public void markFailed(String message, LocalDateTime at) {
        this.status = TxStatus.FAILED; this.message = message; this.attempts++; this.updatedAt = at;
    }

    @Override public String getId() { return id; }
    public TxType getType() { return type; }
    public TxStatus getStatus() { return status; }
    public BigDecimal getAmount() { return amount; }
    public String getBookingId() { return bookingId; }
    public String getCustomerId() { return customerId; }
    public String getAgencyId() { return agencyId; }
    public String getPaymentMethodId() { return paymentMethodId; }
    public String getGatewayRef() { return gatewayRef; }
    public String getMessage() { return message; }
    public int getAttempts() { return attempts; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
