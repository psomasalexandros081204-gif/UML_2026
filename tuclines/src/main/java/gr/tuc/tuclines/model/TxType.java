package gr.tuc.tuclines.model;

/** Είδος οικονομικής συναλλαγής. */
public enum TxType {
    CHARGE("Χρέωση πελάτη"),                     // μέσω gateway
    REFUND("Επιστροφή σε πελάτη"),               // μέσω gateway
    AGENCY_DEBIT("Χρέωση πρακτορείου"),          // έκδοση από πρακτορείο: αύξηση οφειλής
    AGENCY_CREDIT("Πίστωση πρακτορείου"),        // επιστροφή σε πρακτορείο: μείωση οφειλής
    AGENCY_SETTLEMENT("Εξόφληση πρακτορείου");   // πληρωμή από πρακτορείο

    private final String label;
    TxType(String label) { this.label = label; }
    public String label() { return label; }
}
