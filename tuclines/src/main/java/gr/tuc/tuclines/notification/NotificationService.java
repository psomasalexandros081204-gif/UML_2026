package gr.tuc.tuclines.notification;

import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.dao.NotificationDao;
import gr.tuc.tuclines.model.Notification;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Channel;

import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

/** Επιλέγει κανάλια και στέλνει ένα μήνυμα σε όλα, μέσω Factory + Bridge. */
public class NotificationService {
    /** Επείγοντα (καθυστέρηση, ακύρωση) και με SMS· τα υπόλοιπα εντός εφαρμογής και email. */
    private static final List<Channel> NORMAL = List.of(Channel.IN_APP, Channel.EMAIL);
    private static final List<Channel> URGENT = List.of(Channel.IN_APP, Channel.EMAIL, Channel.SMS);

    private final ChannelSenderFactory factory;
    private final IdGenerator ids;
    private final NotificationDao notifications;

    public NotificationService(ChannelSenderFactory factory, IdGenerator ids, NotificationDao notifications) {
        this.factory = factory;
        this.ids = ids;
        this.notifications = notifications;
    }

    /** Οι ειδοποιήσεις εντός εφαρμογής ενός πελάτη, νεότερες πρώτες (οθόνη §7.10). */
    public List<Notification> inAppFor(String customerId) {
        return notifications.findByCustomer(customerId).stream().filter(n -> n.getChannel() == Channel.IN_APP).toList();
    }

    public long unreadCount(String customerId) { return inAppFor(customerId).stream().filter(n -> !n.isRead()).count(); }

    public void markAllRead(String customerId) {
        for (Notification n : inAppFor(customerId)) if (!n.isRead()) { n.markRead(); notifications.save(n); }
    }

    /**
     * @param message φτιάχνει το μήνυμα για έναν αποστολέα — π.χ. {@code s -> new DelayNotice(s, ...)}
     */
    public void notify(Booking booking, boolean urgent, LocalDateTime at, Function<ChannelSender, NotificationMessage> message) {
        NotificationMessage.Recipient to = booking.getCustomerId() != null
                ? NotificationMessage.Recipient.customer(booking.getCustomerId())
                : NotificationMessage.Recipient.agency(booking.getAgencyId());
        // Τα πρακτορεία ενημερώνονται μόνο με ένα κανάλι (καταγραφή), όχι SMS.
        List<Channel> channels = booking.getCustomerId() == null ? List.of(Channel.EMAIL) : urgent ? URGENT : NORMAL;
        for (Channel c : channels) {
            message.apply(factory.create(c)).send(ids.nextId("NT"), to, booking.getId(), booking.getSailingId(), at);
        }
    }
}
