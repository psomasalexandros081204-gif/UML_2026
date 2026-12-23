package gr.tuc.tuclines.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Αίτημα πρακτορείου όπως το μετατρέπει ο AgencyServiceAdapter σε οντότητα πεδίου. */
public class AgencyRequest implements Identifiable {
    public enum Outcome { PENDING, ACCEPTED, REJECTED }

    private String id;
    private String agencyId;
    private AgencyRequestType type;
    private LocalDateTime timestamp;
    private String sailingId;
    private List<Passenger> passengers = new ArrayList<>();
    private List<Vehicle> vehicles = new ArrayList<>();
    private String agencyRef;        // αναφορά κράτησης του πρακτορείου
    private BigDecimal amount;       // για SETTLEMENT
    private Outcome outcome = Outcome.PENDING;
    private String resultMessage;
    private String bookingId;        // κράτηση που δημιουργήθηκε/αφορά
    private LocalDateTime processedAt; // ώρα του βήματος που το εκτέλεσε
    // Μορφή της Agency Service του μαθήματος
    private List<AccommodationLine> accommodations = new ArrayList<>();   // RESERVE
    private List<VehicleLine> vehicleLines = new ArrayList<>();           // RESERVE
    private int infantsWithoutSeat;                                       // RESERVE
    private List<IssuedPassenger> issuedPassengers = new ArrayList<>();   // ISSUE
    private List<IssuedVehicle> issuedVehicles = new ArrayList<>();       // ISSUE
    private List<Integer> passengerIndexes = new ArrayList<>();           // CANCEL (κενό = όλη η κράτηση)
    private List<Integer> vehicleIndexes = new ArrayList<>();             // CANCEL
    private String paymentReference;                                      // SETTLEMENT
    // Στοιχεία του αποτελέσματος που επιστρέφεται στην Agency Service
    private java.math.BigDecimal netAmount;
    private java.math.BigDecimal walletBalance;
    private List<java.util.Map<String, Object>> assignments = new ArrayList<>();

    public AgencyRequest() { }
    public AgencyRequest(String id, String agencyId, AgencyRequestType type, LocalDateTime timestamp) {
        this.id = id; this.agencyId = agencyId; this.type = type; this.timestamp = timestamp;
    }

    public void accept(String message, String bookingId) { outcome = Outcome.ACCEPTED; resultMessage = message; this.bookingId = bookingId; }
    public void reject(String reason) { outcome = Outcome.REJECTED; resultMessage = reason; }

    public LocalDateTime getProcessedAt() { return processedAt; }
    public void setProcessedAt(LocalDateTime processedAt) { this.processedAt = processedAt; }

    public List<AccommodationLine> getAccommodations() { return accommodations; }
    public List<VehicleLine> getVehicleLines() { return vehicleLines; }
    public int getInfantsWithoutSeat() { return infantsWithoutSeat; }
    public void setInfantsWithoutSeat(int n) { infantsWithoutSeat = n; }
    public List<IssuedPassenger> getIssuedPassengers() { return issuedPassengers; }
    public List<IssuedVehicle> getIssuedVehicles() { return issuedVehicles; }
    public List<Integer> getPassengerIndexes() { return passengerIndexes; }
    public List<Integer> getVehicleIndexes() { return vehicleIndexes; }
    public String getPaymentReference() { return paymentReference; }
    public void setPaymentReference(String ref) { paymentReference = ref; }
    public java.math.BigDecimal getNetAmount() { return netAmount; }
    public java.math.BigDecimal getWalletBalance() { return walletBalance; }
    public List<java.util.Map<String, Object>> getAssignments() { return assignments; }
    /** Στοιχεία του αποτελέσματος (προαιρετικά πεδία του postResults). */
    public void setResultDetails(java.math.BigDecimal net, java.math.BigDecimal balance, List<java.util.Map<String, Object>> assigned) {
        netAmount = net; walletBalance = balance; assignments = assigned == null ? new ArrayList<>() : new ArrayList<>(assigned);
    }

    @Override public String getId() { return id; }
    public String getAgencyId() { return agencyId; }
    public AgencyRequestType getType() { return type; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getSailingId() { return sailingId; }
    public void setSailingId(String sailingId) { this.sailingId = sailingId; }
    public List<Passenger> getPassengers() { return passengers; }
    public List<Vehicle> getVehicles() { return vehicles; }
    public String getAgencyRef() { return agencyRef; }
    public void setAgencyRef(String agencyRef) { this.agencyRef = agencyRef; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public Outcome getOutcome() { return outcome; }
    public String getResultMessage() { return resultMessage; }
    public String getBookingId() { return bookingId; }
}
