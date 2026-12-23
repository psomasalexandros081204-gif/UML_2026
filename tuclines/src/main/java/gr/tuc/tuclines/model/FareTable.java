package gr.tuc.tuclines.model;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * Βασικοί ναύλοι δρομολογίου (ΚΠ-ΤΙΜ-1): ανά επιβάτη και κατηγορία θέσης, ανά όχημα και τύπο.
 * Για την καμπίνα ο ναύλος είναι ανά επιβάτη που φιλοξενείται σε αυτήν.
 */
public class FareTable {
    private Map<SeatCategory, BigDecimal> passengerFares = new EnumMap<>(SeatCategory.class);
    private Map<VehicleType, BigDecimal> vehicleFares = new EnumMap<>(VehicleType.class);
    /** Ναύλος ολόκληρης καμπίνας ανά αριθμό κλινών (τιμοκατάλογος του παλιού προγράμματος: ΚΑΜΠΙΝΑ2 / ΚΑΜΠΙΝΑ4). */
    private Map<Integer, BigDecimal> cabinFares = new java.util.TreeMap<>();

    public FareTable() { }

    public FareTable passenger(SeatCategory c, String amount) {
        passengerFares.put(c, new BigDecimal(amount)); return this;
    }
    public FareTable vehicle(VehicleType t, String amount) {
        vehicleFares.put(t, new BigDecimal(amount)); return this;
    }

    public FareTable cabin(int berths, String amount) { cabinFares.put(berths, new BigDecimal(amount)); return this; }
    /** Ναύλος ανά καμπίνα (όχι ανά επιβάτη) — αν ο τιμοκατάλογος τον ορίζει. */
    public boolean hasCabinFares() { return cabinFares != null && !cabinFares.isEmpty(); }
    public BigDecimal cabinFare(int berths) {
        BigDecimal f = cabinFares == null ? null : cabinFares.get(berths);
        if (f == null) throw new IllegalStateException("Δεν ορίστηκε ναύλος για καμπίνα " + berths + " κλινών");
        return f;
    }
    public Map<Integer, BigDecimal> getCabinFares() { return cabinFares == null ? Map.of() : Collections.unmodifiableMap(cabinFares); }
    /** Διατίθεται η κατηγορία σε αυτό το δρομολόγιο; */
    public boolean offers(SeatCategory c) { return passengerFares.containsKey(c) || (c == SeatCategory.CABIN && hasCabinFares()); }

    public BigDecimal passengerFare(SeatCategory c) {
        BigDecimal f = passengerFares.get(c);
        if (f == null) throw new IllegalStateException("Δεν ορίστηκε ναύλος για " + c);
        return f;
    }
    public BigDecimal vehicleFare(VehicleType t) {
        BigDecimal f = vehicleFares.get(t);
        if (f == null) throw new IllegalStateException("Δεν ορίστηκε ναύλος για " + t);
        return f;
    }
    public Map<SeatCategory, BigDecimal> getPassengerFares() { return Collections.unmodifiableMap(passengerFares); }
    public Map<VehicleType, BigDecimal> getVehicleFares() { return Collections.unmodifiableMap(vehicleFares); }

    /** Βαθύ αντίγραφο (BigDecimal είναι αμετάβλητα, αρκεί νέος χάρτης). */
    public FareTable copy() {
        FareTable t = new FareTable();
        t.passengerFares = new EnumMap<>(SeatCategory.class);
        t.passengerFares.putAll(passengerFares);
        t.vehicleFares = new EnumMap<>(VehicleType.class);
        t.vehicleFares.putAll(vehicleFares);
        t.cabinFares = new java.util.TreeMap<>();
        if (cabinFares != null) t.cabinFares.putAll(cabinFares);
        return t;
    }
}
