package gr.tuc.tuclines.model;

import java.time.LocalDateTime;

/** Ειδοποίηση που καταγράφεται και εμφανίζεται στο GUI (NFR-04). */
public class Notification implements Identifiable {
    private String id;
    private String customerId;
    private String agencyId;      // για κρατήσεις πρακτορείου
    private String bookingId;
    private String sailingId;
    private Channel channel;
    private String title;
    private String message;
    private LocalDateTime createdAt;
    private boolean read;

    public Notification() { }
    public Notification(String id, String customerId, String bookingId, String sailingId, Channel channel,
                        String title, String message, LocalDateTime createdAt) {
        this.id = id; this.customerId = customerId; this.bookingId = bookingId; this.sailingId = sailingId;
        this.channel = channel; this.title = title; this.message = message; this.createdAt = createdAt;
    }
    @Override public String getId() { return id; }
    public String getCustomerId() { return customerId; }
    public String getAgencyId() { return agencyId; }
    public Notification forAgency(String agencyId) { this.agencyId = agencyId; return this; }
    public String getBookingId() { return bookingId; }
    public String getSailingId() { return sailingId; }
    public Channel getChannel() { return channel; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isRead() { return read; }
    public void markRead() { this.read = true; }
}
