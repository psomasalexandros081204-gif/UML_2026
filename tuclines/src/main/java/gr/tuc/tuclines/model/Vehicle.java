package gr.tuc.tuclines.model;

/** Όχημα μιας κράτησης. */
public class Vehicle {
    private String id;
    private VehicleType type;
    private String plate;
    private Integer agencyIndex;   // index του οχήματος στο αίτημα ISSUE του πρακτορείου

    public Vehicle() { }
    public Vehicle(String id, VehicleType type, String plate) { this.id = id; this.type = type; this.plate = plate; }
    public String getId() { return id; }
    public VehicleType getType() { return type; }
    public String getPlate() { return plate; }
    public Integer getAgencyIndex() { return agencyIndex; }
    /** Έκδοση πρακτορείου: πινακίδα και index του οχήματος. */
    public void fillIn(String plate, int agencyIndex) { this.plate = plate; this.agencyIndex = agencyIndex; }
    @Override public String toString() { return type.label() + " " + plate; }
}
