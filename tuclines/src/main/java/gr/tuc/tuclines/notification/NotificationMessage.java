package gr.tuc.tuclines.notification;

import gr.tuc.tuclines.model.Notification;

import java.time.LocalDateTime;

/**
 * Bridge — αφαίρεση: ΤΙ λέει μια ειδοποίηση. Κρατά αναφορά σε έναν ChannelSender,
 * έτσι 4 τύποι μηνυμάτων × 3 κανάλια = 7 κλάσεις αντί για 12.
 */
public abstract class NotificationMessage {
    protected final ChannelSender sender;

    protected NotificationMessage(ChannelSender sender) { this.sender = sender; }

    public abstract String title();
    public abstract String body();

    /** Στέλνει το μήνυμα μέσω του καναλιού του. */
    public void send(String id, Recipient to, String bookingId, String sailingId, LocalDateTime at) {
        Notification n = new Notification(id, to.customerId(), bookingId, sailingId, sender.channel(),
                title(), body(), at);
        if (to.agencyId() != null) n.forAgency(to.agencyId());
        sender.deliver(n);
    }

    /** Παραλήπτης: πελάτης ή πρακτορείο. */
    public record Recipient(String customerId, String agencyId) {
        public static Recipient customer(String id) { return new Recipient(id, null); }
        public static Recipient agency(String id) { return new Recipient(null, id); }
    }
}
