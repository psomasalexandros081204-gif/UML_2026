package gr.tuc.tuclines.model;

/**
 * Μέθοδος πληρωμής στο προφίλ πελάτη (FR-02). Νέα μέθοδος = νέα υποκλάση
 * + καταχώριση στο PaymentGatewayFactory και στο JsonDataStore.
 */
public abstract class PaymentMethod implements Identifiable {
    protected String id;
    protected String label;

    protected PaymentMethod() { }
    protected PaymentMethod(String id, String label) { this.id = id; this.label = label; }

    @Override public String getId() { return id; }
    public String getLabel() { return label; }
    /** Σύντομη περιγραφή για εμφάνιση (χωρίς ευαίσθητα στοιχεία). */
    public abstract String displayName();
    @Override public String toString() { return displayName(); }
}
