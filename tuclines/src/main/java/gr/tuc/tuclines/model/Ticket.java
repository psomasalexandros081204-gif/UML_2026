package gr.tuc.tuclines.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Εισιτήριο: ένα ανά επιβάτη και ένα ανά όχημα (§8.5). */
public class Ticket implements Identifiable {
    private String id;
    private String bookingId;
    private String passengerId;   // ή
    private String vehicleId;
    private BigDecimal amount;
    private TicketStatus status = TicketStatus.VALID;
    private LocalDateTime issuedAt;

    public Ticket() { }
    public Ticket(String id, String bookingId, String passengerId, String vehicleId, BigDecimal amount, LocalDateTime issuedAt) {
        if ((passengerId == null) == (vehicleId == null)) throw new IllegalArgumentException("Εισιτήριο: επιβάτης XOR όχημα");
        this.id = id; this.bookingId = bookingId; this.passengerId = passengerId; this.vehicleId = vehicleId;
        this.amount = amount; this.issuedAt = issuedAt;
    }
    @Override public String getId() { return id; }
    public String getBookingId() { return bookingId; }
    public String getPassengerId() { return passengerId; }
    public String getVehicleId() { return vehicleId; }
    public BigDecimal getAmount() { return amount; }
    public TicketStatus getStatus() { return status; }
    public void setStatus(TicketStatus status) { this.status = status; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
}
