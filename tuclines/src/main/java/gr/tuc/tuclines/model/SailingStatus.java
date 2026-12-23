package gr.tuc.tuclines.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Κύκλος ζωής δρομολογίου (§8.2 Φάσης ΙΙ, FR-04).
 * Κανονική ροή: SCHEDULED → CHECKIN_OPEN → CHECKIN_CLOSED → DEPARTED → COMPLETED.
 * DELAYED και CANCELLED είναι εναλλακτικές καταστάσεις.
 */
public enum SailingStatus {
    SCHEDULED("Προγραμματισμένο"),
    CHECKIN_OPEN("Ανοιχτό check-in"),
    CHECKIN_CLOSED("Κλειστό check-in"),
    DELAYED("Σε καθυστέρηση"),
    DEPARTED("Αναχώρησε"),
    COMPLETED("Ολοκληρώθηκε"),
    CANCELLED("Ακυρώθηκε");

    private final String label;
    SailingStatus(String label) { this.label = label; }
    public String label() { return label; }

    /** Επιτρεπτές μεταβάσεις, όπως στο διάγραμμα καταστάσεων. */
    public Set<SailingStatus> allowedNext() {
        return switch (this) {
            case SCHEDULED -> EnumSet.of(CHECKIN_OPEN, DELAYED, CANCELLED);
            case CHECKIN_OPEN -> EnumSet.of(CHECKIN_CLOSED, DELAYED, CANCELLED);
            // Από κλειστό check-in: αναχώρηση ή, λόγω καιρού, καθυστέρηση/ακύρωση.
            case CHECKIN_CLOSED -> EnumSet.of(DEPARTED, DELAYED, CANCELLED);
            // Μετά την άρση: επιστροφή στον κανονικό κύκλο ή αναχώρηση.
            case DELAYED -> EnumSet.of(SCHEDULED, CHECKIN_OPEN, CHECKIN_CLOSED, DEPARTED, CANCELLED);
            case DEPARTED -> EnumSet.of(COMPLETED);
            case COMPLETED, CANCELLED -> EnumSet.noneOf(SailingStatus.class);
        };
    }

    public boolean canTransitionTo(SailingStatus next) {
        return allowedNext().contains(next);
    }

    /** Δέχεται νέες κρατήσεις; */
    public boolean isBookable() {
        return this == SCHEDULED || this == CHECKIN_OPEN || this == DELAYED;
    }

    public boolean isFinal() { return this == COMPLETED || this == CANCELLED; }
}
