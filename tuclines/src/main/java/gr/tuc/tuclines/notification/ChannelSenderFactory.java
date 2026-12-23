package gr.tuc.tuclines.notification;

import gr.tuc.tuclines.dao.NotificationDao;
import gr.tuc.tuclines.model.Channel;

/**
 * Factory: δίνει τον αποστολέα ενός καναλιού. Νέο κανάλι (π.χ. push) = νέα κλάση
 * + μία γραμμή εδώ· ο υπόλοιπος κώδικας δεν αλλάζει (NFR-05).
 */
public class ChannelSenderFactory {
    private final NotificationDao notifications;

    public ChannelSenderFactory(NotificationDao notifications) { this.notifications = notifications; }

    public ChannelSender create(Channel channel) {
        return switch (channel) {
            case EMAIL -> new EmailSender(notifications);
            case SMS -> new SmsSender(notifications);
            case IN_APP -> new InAppSender(notifications);
        };
    }
}
