package gr.tuc.tuclines.model;

/** Επιβάτης μιας κράτησης. */
public class Passenger {
    private String id;
    private String fullName;
    private int age;
    private DiscountCategory discount = DiscountCategory.NONE;
    private SeatCategory seatCategory;
    private String unitId;        // αριθμημένη θέση ή καμπίνα, αλλιώς null
    private boolean checkedIn;
    private boolean placeholder;     // δέσμευση πρακτορείου: τα στοιχεία έρχονται με την έκδοση
    private boolean noSeat;          // βρέφος χωρίς δική του θέση: δεν δεσμεύει χωρητικότητα
    private Integer agencyIndex;     // index του επιβάτη στο αίτημα ISSUE του πρακτορείου
    private Integer accommodationIndex; // γραμμή της δέσμευσης πρακτορείου στην οποία ανήκει

    public Passenger() { }
    public Passenger(String id, String fullName, int age, DiscountCategory discount, SeatCategory seatCategory, String unitId) {
        this.id = id; this.fullName = fullName; this.age = age;
        this.discount = discount == null ? DiscountCategory.NONE : discount;
        this.seatCategory = seatCategory; this.unitId = unitId;
    }

    public String getId() { return id; }
    public String getFullName() { return fullName; }
    public int getAge() { return age; }
    public DiscountCategory getDiscount() { return discount; }
    public SeatCategory getSeatCategory() { return seatCategory; }
    public String getUnitId() { return unitId; }
    public boolean isCheckedIn() { return checkedIn; }
    public void setCheckedIn(boolean checkedIn) { this.checkedIn = checkedIn; }
    /** Θέση δέσμευσης πρακτορείου χωρίς ονόματα. */
    public static Passenger placeholder(String id, SeatCategory category, String unitId, Integer accommodationIndex, boolean noSeat) {
        Passenger p = new Passenger(id, noSeat ? "Βρέφος (χωρίς θέση)" : "Θέση " + category.label().toLowerCase(), 30,
                noSeat ? DiscountCategory.INFANT : DiscountCategory.NONE, category, unitId);
        p.placeholder = true; p.noSeat = noSeat; p.accommodationIndex = accommodationIndex;
        if (noSeat) p.age = 1;
        return p;
    }
    /** Έκδοση πρακτορείου: η θέση παίρνει τα στοιχεία του επιβάτη. */
    public void fillIn(String fullName, int age, DiscountCategory discount, int agencyIndex) {
        this.fullName = fullName; this.age = age; this.discount = discount == null ? DiscountCategory.NONE : discount;
        this.agencyIndex = agencyIndex; this.placeholder = false;
    }
    public boolean isPlaceholder() { return placeholder; }
    public boolean isNoSeat() { return noSeat; }
    public Integer getAgencyIndex() { return agencyIndex; }
    public Integer getAccommodationIndex() { return accommodationIndex; }
    public void assignUnit(SeatCategory category, String unitId) { this.seatCategory = category; this.unitId = unitId; }
    @Override public String toString() { return fullName; }
}
