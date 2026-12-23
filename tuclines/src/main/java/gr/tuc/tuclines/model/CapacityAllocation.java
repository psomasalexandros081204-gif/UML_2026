package gr.tuc.tuclines.model;

/**
 * Δέσμευση χωρητικότητας μιας κράτησης (ΔέσμευσηΧωρητικότητας, §8.1).
 * Είτε θέση επιβάτη (κατηγορία + προαιρετικά μονάδα) είτε θέση γκαράζ.
 */
public class CapacityAllocation {
    private SeatCategory seatCategory;   // null για όχημα
    private String unitId;               // μόνο για αριθμημένη θέση / καμπίνα
    private VehicleType vehicleType;     // null για επιβάτη
    private int quantity;

    public CapacityAllocation() { }

    public static CapacityAllocation deck(int quantity) {
        CapacityAllocation a = new CapacityAllocation();
        a.seatCategory = SeatCategory.DECK; a.quantity = quantity; return a;
    }
    public static CapacityAllocation unit(SeatCategory category, String unitId) {
        if (!category.isAssigned()) throw new IllegalArgumentException("Μονάδα μόνο για αριθμημένη θέση ή καμπίνα");
        CapacityAllocation a = new CapacityAllocation();
        a.seatCategory = category; a.unitId = unitId; a.quantity = 1; return a;
    }
    public static CapacityAllocation vehicle(VehicleType type, int quantity) {
        CapacityAllocation a = new CapacityAllocation();
        a.vehicleType = type; a.quantity = quantity; return a;
    }

    public boolean isVehicle() { return vehicleType != null; }
    public SeatCategory getSeatCategory() { return seatCategory; }
    public String getUnitId() { return unitId; }
    public VehicleType getVehicleType() { return vehicleType; }
    public int getQuantity() { return quantity; }

    @Override public String toString() {
        if (isVehicle()) return quantity + "× " + vehicleType.label();
        return unitId != null ? seatCategory.label() + " " + unitId : quantity + "× " + seatCategory.label();
    }
}
