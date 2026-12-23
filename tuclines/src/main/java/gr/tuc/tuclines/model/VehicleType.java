package gr.tuc.tuclines.model;

/** Κατηγορίες οχήματος για τη χωρητικότητα γκαράζ (ΚΠ-ΧΩΡ-2). */
public enum VehicleType {
    MOTORCYCLE("Μοτοσικλέτα"),
    CAR("Επιβατικό"),
    TRUCK("Φορτηγό");

    private final String label;
    VehicleType(String label) { this.label = label; }
    public String label() { return label; }
}
