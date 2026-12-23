package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.Sailing;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface SailingDao extends Dao<Sailing, String> {
    /** Αναχωρήσεις μιας σύνδεσης σε μια ημερομηνία (UC-C03), ταξινομημένες κατά ώρα. */
    List<Sailing> findByRouteAndDate(String originPortId, String destinationPortId, LocalDate date);
    /** Αναχωρήσεις με προγραμματισμένη ώρα στο [from, to). */
    List<Sailing> findDepartingBetween(LocalDateTime from, LocalDateTime to);
    /** Αναχωρήσεις από ένα λιμάνι με πραγματική ώρα στο [from, to) — για τα δελτία καιρού. */
    List<Sailing> findFromPortBetween(String portId, LocalDateTime from, LocalDateTime to);
    List<Sailing> findByTemplate(String templateId);
}
