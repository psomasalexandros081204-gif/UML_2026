package gr.tuc.tuclines.model;

/** Γραμμή «vehicles» ενός αιτήματος RESERVE: κατηγορία οχήματος και πλήθος. */
public record VehicleLine(VehicleType type, int quantity) { }
