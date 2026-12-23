package gr.tuc.tuclines.notification;

import gr.tuc.tuclines.dao.NotificationDao;
import gr.tuc.tuclines.model.Channel;
import gr.tuc.tuclines.model.Notification;

/** Κοινή βάση των καναλιών: «αποστολή» = καταγραφή με το κανάλι της. */
abstract class LoggingSender implements ChannelSender {
    private final NotificationDao notifications;
    LoggingSender(NotificationDao notifications) { this.notifications = notifications; }
    @Override public void deliver(Notification n) {
        if (n.getChannel() != channel()) throw new IllegalArgumentException("Λάθος κανάλι");
        notifications.save(n);
    }
}

class EmailSender extends LoggingSender {
    EmailSender(NotificationDao d) { super(d); }
    @Override public Channel channel() { return Channel.EMAIL; }
}

class SmsSender extends LoggingSender {
    SmsSender(NotificationDao d) { super(d); }
    @Override public Channel channel() { return Channel.SMS; }
}

class InAppSender extends LoggingSender {
    InAppSender(NotificationDao d) { super(d); }
    @Override public Channel channel() { return Channel.IN_APP; }
}
