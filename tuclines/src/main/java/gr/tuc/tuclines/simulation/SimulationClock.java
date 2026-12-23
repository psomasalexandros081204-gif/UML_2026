package gr.tuc.tuclines.simulation;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Singleton: ο προσομοιωμένος χρόνος. ΟΛΟΙ οι κανόνες (λήξη κράτησης, κλίμακα επιστροφής,
 * check-in) μετρούν σε αυτόν, ποτέ σε ώρα συστήματος — έτσι η προσομοίωση είναι επαναλήψιμη (NFR-06).
 */
public final class SimulationClock {
    private static final class Holder { private static final SimulationClock INSTANCE = new SimulationClock(); }
    public static SimulationClock getInstance() { return Holder.INSTANCE; }

    private LocalDateTime now = LocalDateTime.of(2026, 12, 1, 8, 0);

    private SimulationClock() { }

    public synchronized LocalDateTime now() { return now; }

    /** Ορίζει την αρχή της προσομοίωσης. Στρογγυλεύει στην ώρα. */
    public synchronized void set(LocalDateTime t) { this.now = t.truncatedTo(ChronoUnit.HOURS); }

    /** Ένα βήμα προσομοίωσης. */
    public synchronized LocalDateTime advanceOneHour() {
        now = now.plusHours(1);
        return now;
    }
}
