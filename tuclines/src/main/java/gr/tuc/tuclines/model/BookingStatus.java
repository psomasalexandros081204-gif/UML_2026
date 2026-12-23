package gr.tuc.tuclines.model;

import java.util.EnumSet;
import java.util.Set;

/** Κύκλος ζωής κράτησης (§8.3 Φάσης ΙΙ). */
public enum BookingStatus {
    PROVISIONAL("Προσωρινή"),
    ISSUED("Εκδομένη"),
    CHECKED_IN("Check-in"),
    COMPLETED("Ολοκληρωμένη"),
    CANCELLED("Ακυρωμένη"),
    EXPIRED("Έληξε");

    private final String label;
    BookingStatus(String label) { this.label = label; }
    public String label() { return label; }

    public Set<BookingStatus> allowedNext() {
        return switch (this) {
            case PROVISIONAL -> EnumSet.of(ISSUED, CANCELLED, EXPIRED);
            case ISSUED -> EnumSet.of(CHECKED_IN, CANCELLED, COMPLETED);
            case CHECKED_IN -> EnumSet.of(COMPLETED, CANCELLED);
            case COMPLETED, CANCELLED, EXPIRED -> EnumSet.noneOf(BookingStatus.class);
        };
    }

    public boolean canTransitionTo(BookingStatus next) { return allowedNext().contains(next); }

    /** Κρατά δεσμευμένη χωρητικότητα; */
    public boolean holdsCapacity() {
        return this == PROVISIONAL || this == ISSUED || this == CHECKED_IN;
    }
}
