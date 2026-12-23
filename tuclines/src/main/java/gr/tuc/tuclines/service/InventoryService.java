package gr.tuc.tuclines.service;

import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Sailing;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Ταυτοχρονισμός (Προδιαγραφή 7): ένα lock ανά δρομολόγιο. Ό,τι διαβάζει και αλλάζει το απόθεμα
 * μιας αναχώρησης (κράτηση, έκδοση, λήξη, ακύρωση, αλλαγή κατάστασης) τρέχει μέσα σε αυτό,
 * είτε έρχεται από το GUI είτε από το νήμα της προσομοίωσης.
 * Σειρά απόκτησης όταν χρειάζονται πολλά: δρομολόγια (κατά id) → πρακτορείο. Έτσι δεν γίνεται deadlock.
 */
public class InventoryService {
    private final ConcurrentHashMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

    private ReentrantLock lockFor(String sailingId) { return locks.computeIfAbsent(sailingId, k -> new ReentrantLock()); }

    public <T> T withSailing(String sailingId, Supplier<T> action) {
        ReentrantLock l = lockFor(sailingId);
        l.lock();
        try { return action.get(); } finally { l.unlock(); }
    }

    public void withSailing(String sailingId, Runnable action) { withSailing(sailingId, () -> { action.run(); return null; }); }

    /** Δύο δρομολόγια (αλλαγή ημερομηνίας): πάντα με σειρά id. */
    public <T> T withSailings(String a, String b, Supplier<T> action) {
        String first = a.compareTo(b) <= 0 ? a : b, second = first.equals(a) ? b : a;
        return withSailing(first, () -> withSailing(second, action));
    }

    /** Αποδεσμεύει τη χωρητικότητα μιας κράτησης (καλείται μέσα στο lock του δρομολογίου). */
    public void release(Booking b, Sailing s) {
        if (!lockFor(s.getId()).isHeldByCurrentThread()) throw new IllegalStateException("Απαιτείται το lock του δρομολογίου");
        s.getInventory().release(b.getAllocations());
    }
}
