package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.OutboundMessage;

import java.util.List;
import java.util.Optional;

public interface OutboundMessageDao extends Dao<OutboundMessage, String> {
    /** Όσα περιμένουν αποστολή, με τη σειρά δημιουργίας. */
    List<OutboundMessage> findPending(OutboundMessage.Kind kind);
    Optional<OutboundMessage> findByKey(OutboundMessage.Kind kind, String key);
}
