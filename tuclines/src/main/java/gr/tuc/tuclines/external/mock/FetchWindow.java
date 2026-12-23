package gr.tuc.tuclines.external.mock;

import gr.tuc.tuclines.dao.json.JsonDataStore;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Παράθυρο ανάκτησης (from, to] μιας υπηρεσίας: from = η τελευταία επιτυχημένη ανάκτηση, to = η ώρα του βήματος.
 * Το from προχωρά μόνο μετά από επιτυχία, οπότε μετά από αποτυχία το επόμενο βήμα ζητά και το διάστημα που χάθηκε.
 * Αποθηκεύεται στο meta του JsonDataStore, ώστε να επιβιώνει της επανεκκίνησης.
 */
public class FetchWindow {
    /** Μέγιστο εύρος κλήσης στον διακομιστή (§1.3). */
    public static final Duration MAX = Duration.ofHours(336);

    private final JsonDataStore store;
    private final String key;

    public FetchWindow(JsonDataStore store, String name) { this.store = store; this.key = "fetch." + name + ".last"; }

    /** Η αρχή (αποκλειστική) του παραθύρου για ένα βήμα στην ώρα t. */
    public LocalDateTime from(LocalDateTime t) {
        String v = store.getMeta(key);
        LocalDateTime last = v == null ? t.minusHours(1) : LocalDateTime.parse(v);
        if (!last.isBefore(t)) last = t.minusHours(1);
        if (Duration.between(last, t).compareTo(MAX) > 0) last = t.minus(MAX);
        return last;
    }

    /** Η ανάκτηση έως t πέτυχε (και επεξεργάστηκε): το επόμενο παράθυρο ξεκινά από εδώ. */
    public void succeeded(LocalDateTime t) { store.putMeta(key, t.toString()); }

    public LocalDateTime last() { String v = store.getMeta(key); return v == null ? null : LocalDateTime.parse(v); }

    /** Νέα εκτέλεση (resetRun / αλλαγή σεναρίου): το πρώτο παράθυρο ξεκινά από την αρχή της προσομοίωσης. */
    public void reset(LocalDateTime start) { store.putMeta(key, start.toString()); }
}
