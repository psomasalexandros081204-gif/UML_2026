package gr.tuc.tuclines.model;

/** Είδη αιτημάτων της Agency Service (FR-13). */
public enum AgencyRequestType {
    RESERVE("Κράτηση"), ISSUE("Έκδοση"), CANCEL("Ακύρωση"), SETTLEMENT("Εξόφληση");

    private final String label;
    AgencyRequestType(String label) { this.label = label; }
    public String label() { return label; }
}
