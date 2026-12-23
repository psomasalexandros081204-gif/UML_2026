package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.Notification;
import java.util.List;

public interface NotificationDao extends Dao<Notification, String> {
    /** Νεότερες πρώτες. */
    List<Notification> findByCustomer(String customerId);
}
