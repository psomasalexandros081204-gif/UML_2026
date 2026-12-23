package gr.tuc.tuclines.external.agency;

import java.time.LocalDateTime;

/** Adapter — target: τα αιτήματα πρακτορείων του διαστήματος (τελευταία επιτυχία, t], ως οντότητες πεδίου. */
public interface AgencyFeed {
    /** @throws gr.tuc.tuclines.external.ServiceUnavailableException αν η υπηρεσία δεν απαντά ή απαντά άκυρα */
    AgencyBatch requestsFor(LocalDateTime t);
}
