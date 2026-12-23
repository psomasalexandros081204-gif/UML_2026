package gr.tuc.tuclines.model;

/** Κατηγορίες θέσης επιβάτη (ΚΠ-ΧΩΡ-2). */
public enum SeatCategory {
    DECK("Κατάστρωμα"),
    NUMBERED_SEAT("Αριθμημένη θέση"),
    CABIN("Καμπίνα");

    private final String label;
    SeatCategory(String label) { this.label = label; }
    public String label() { return label; }
    /** Οι αριθμημένες θέσεις και οι καμπίνες δεσμεύονται με συγκεκριμένο αναγνωριστικό. */
    public boolean isAssigned() { return this != DECK; }
}
