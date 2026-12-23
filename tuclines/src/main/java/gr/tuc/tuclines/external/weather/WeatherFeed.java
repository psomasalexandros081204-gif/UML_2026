package gr.tuc.tuclines.external.weather;

import gr.tuc.tuclines.model.WeatherBulletin;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Adapter — target: τα δελτία καιρού που εκδόθηκαν από την τελευταία επιτυχημένη ανάκτηση έως την ώρα t,
 * ως οντότητες πεδίου. Υλοποιείται μία φορά ανά πάροχο (MeteoSub Pro σε JSON, ΕΜΥ σε XML)· η αλλαγή
 * παρόχου αφορά μόνο αυτή την κλάση.
 */
public interface WeatherFeed {
    /** Αποτέλεσμα ανάκτησης: έγκυρα δελτία και περιγραφές όσων εγγραφών απορρίφθηκαν μία-μία. */
    record Fetch(List<WeatherBulletin> bulletins, List<String> rejected) { }

    /**
     * Τα δελτία του διαστήματος (τελευταία επιτυχία, t]. Σε επιτυχία το διάστημα θεωρείται ανακτημένο.
     * @throws gr.tuc.tuclines.external.ServiceUnavailableException αν η υπηρεσία δεν απαντά ή απαντά άκυρα
     *         μετά από όλες τις προσπάθειες· τότε το διάστημα ζητείται ξανά στο επόμενο βήμα.
     */
    Fetch fetch(LocalDateTime t);

    /** Όνομα παρόχου για το ημερολόγιο και την οθόνη του διαχειριστή. */
    String provider();
}
