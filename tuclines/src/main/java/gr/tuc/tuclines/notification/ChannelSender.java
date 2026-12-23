package gr.tuc.tuclines.notification;

import gr.tuc.tuclines.model.Channel;
import gr.tuc.tuclines.model.Notification;

/**
 * Bridge — υλοποιητής: ΠΩΣ φτάνει μια ειδοποίηση (email, SMS, εντός εφαρμογής).
 * Στο σύστημα οι ειδοποιήσεις καταγράφονται, δεν αποστέλλονται πραγματικά (NFR-04).
 */
public interface ChannelSender {
    Channel channel();
    void deliver(Notification notification);
}
