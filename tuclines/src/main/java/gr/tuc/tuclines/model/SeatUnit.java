package gr.tuc.tuclines.model;

/** Φυσική αριθμημένη θέση ή καμπίνα του πλοίου. Η καμπίνα δεσμεύεται ολόκληρη. */
public class SeatUnit {
    private String id;
    private SeatCategory category;
    private int berths;   // κλίνες (1 για αριθμημένη θέση)
    private boolean nearElevator;   // «κοντά σε ανελκυστήρα» (THESEIS.DAT)

    public SeatUnit() { }
    public SeatUnit(String id, SeatCategory category, int berths) {
        if (!category.isAssigned()) throw new IllegalArgumentException("Το κατάστρωμα δεν έχει μονάδες");
        this.id = id; this.category = category; this.berths = berths;
    }

    public SeatUnit(String id, SeatCategory category, int berths, boolean nearElevator) { this(id, category, berths); this.nearElevator = nearElevator; }
    public boolean isNearElevator() { return nearElevator; }
    /** Περιγραφή για επιλογή θέσης, π.χ. «4003 · 4κλινη · ανελκυστήρας». */
    public String describe() {
        return id + (category == SeatCategory.CABIN ? " · " + berths + "κλινη" : "") + (nearElevator ? " · ανελκυστήρας" : "");
    }
    public String getId() { return id; }
    public SeatCategory getCategory() { return category; }
    public int getBerths() { return berths; }
}
