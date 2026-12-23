package gr.tuc.tuclines.model;

/** Όχημα από αίτημα ISSUE. */
public record IssuedVehicle(int index, VehicleType type, String plate, Integer driverIndex) { }
