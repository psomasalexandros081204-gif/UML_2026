package gr.tuc.tuclines.model;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Απόθεμα θέσεων ΜΙΑΣ αναχώρησης. Η ίδια φυσική θέση χρησιμοποιείται σε διαφορετικές
 * αναχωρήσεις αλλά ποτέ δύο φορές στην ίδια (§8.1.1, ΚΠ-ΧΩΡ-1).
 * Η κλάση δεν είναι thread-safe: ο συγχρονισμός γίνεται στο InventoryService.
 */
public class SailingInventory {
    private int deckCapacity;
    private int deckReserved;
    private Map<SeatCategory, Integer> unitCapacity = new EnumMap<>(SeatCategory.class);
    private Map<String, SeatCategory> takenUnits = new LinkedHashMap<>();
    private Map<VehicleType, Integer> vehicleCapacity = new EnumMap<>(VehicleType.class);
    private Map<VehicleType, Integer> vehicleReserved = new EnumMap<>(VehicleType.class);

    public SailingInventory() { }

    /** Κενό απόθεμα με τη χωρητικότητα του πλοίου. */
    public static SailingInventory fromVessel(Vessel v) {
        SailingInventory inv = new SailingInventory();
        inv.deckCapacity = v.getDeckCapacity();
        for (SeatCategory c : SeatCategory.values()) {
            if (c.isAssigned()) inv.unitCapacity.put(c, v.countUnits(c));
        }
        for (VehicleType t : VehicleType.values()) {
            inv.vehicleCapacity.put(t, v.getGarage().getOrDefault(t, 0));
            inv.vehicleReserved.put(t, 0);
        }
        return inv;
    }

    /** Ελέγχει αν ΟΛΕΣ οι δεσμεύσεις χωρούν (όλα ή τίποτα). */
    public boolean canReserve(List<CapacityAllocation> request) {
        return firstProblem(request) == null;
    }

    /** Επιστρέφει περιγραφή του πρώτου προβλήματος ή null αν όλα χωρούν. */
    public String firstProblem(List<CapacityAllocation> request) {
        int deck = 0;
        Set<String> units = new HashSet<>();
        Map<SeatCategory, Integer> unitsPerCat = new EnumMap<>(SeatCategory.class);
        Map<VehicleType, Integer> veh = new EnumMap<>(VehicleType.class);
        for (CapacityAllocation a : request) {
            if (a.getQuantity() <= 0) return "Μη έγκυρη ποσότητα";
            if (a.isVehicle()) {
                veh.merge(a.getVehicleType(), a.getQuantity(), Integer::sum);
            } else if (a.getSeatCategory() == SeatCategory.DECK) {
                deck += a.getQuantity();
            } else {
                String u = a.getUnitId();
                if (u == null) return "Απαιτείται επιλογή θέσης για " + a.getSeatCategory().label();
                if (!units.add(u)) return "Η θέση " + u + " ζητήθηκε δύο φορές";
                if (takenUnits.containsKey(u)) return "Η θέση " + u + " δεν είναι διαθέσιμη";
                unitsPerCat.merge(a.getSeatCategory(), 1, Integer::sum);
            }
        }
        if (deckReserved + deck > deckCapacity) return "Δεν υπάρχουν αρκετές θέσεις καταστρώματος";
        for (var e : unitsPerCat.entrySet()) {
            if (available(e.getKey()) < e.getValue()) return "Δεν υπάρχουν αρκετές θέσεις: " + e.getKey().label();
        }
        for (var e : veh.entrySet()) {
            if (availableVehicles(e.getKey()) < e.getValue()) return "Δεν υπάρχει χώρος στο γκαράζ: " + e.getKey().label();
        }
        return null;
    }

    /** Δεσμεύει όλα τα στοιχεία ή κανένα. */
    public void reserve(List<CapacityAllocation> request) {
        String problem = firstProblem(request);
        if (problem != null) throw new CapacityException(problem);
        for (CapacityAllocation a : request) {
            if (a.isVehicle()) vehicleReserved.merge(a.getVehicleType(), a.getQuantity(), Integer::sum);
            else if (a.getSeatCategory() == SeatCategory.DECK) deckReserved += a.getQuantity();
            else takenUnits.put(a.getUnitId(), a.getSeatCategory());
        }
    }

    /** Αποδεσμεύει όσα είχε δεσμεύσει μια κράτηση. */
    public void release(List<CapacityAllocation> allocations) {
        for (CapacityAllocation a : allocations) {
            if (a.isVehicle()) {
                vehicleReserved.merge(a.getVehicleType(), -a.getQuantity(), Integer::sum);
                if (vehicleReserved.get(a.getVehicleType()) < 0) throw new IllegalStateException("Αρνητική δέσμευση γκαράζ");
            } else if (a.getSeatCategory() == SeatCategory.DECK) {
                deckReserved -= a.getQuantity();
                if (deckReserved < 0) throw new IllegalStateException("Αρνητική δέσμευση καταστρώματος");
            } else {
                takenUnits.remove(a.getUnitId());
            }
        }
    }

    public int available(SeatCategory c) {
        if (c == SeatCategory.DECK) return deckCapacity - deckReserved;
        long taken = takenUnits.values().stream().filter(x -> x == c).count();
        return unitCapacity.getOrDefault(c, 0) - (int) taken;
    }
    public int availableVehicles(VehicleType t) {
        return vehicleCapacity.getOrDefault(t, 0) - vehicleReserved.getOrDefault(t, 0);
    }
    public boolean isUnitTaken(String unitId) { return takenUnits.containsKey(unitId); }
    public int getDeckReserved() { return deckReserved; }

    /** Βαθύ αντίγραφο: κάθε αναχώρηση έχει δικό της, ανεξάρτητο απόθεμα. */
    public SailingInventory copy() {
        SailingInventory c = new SailingInventory();
        c.deckCapacity = deckCapacity;
        c.deckReserved = deckReserved;
        c.unitCapacity = new EnumMap<>(SeatCategory.class);
        c.unitCapacity.putAll(unitCapacity);
        c.takenUnits = new LinkedHashMap<>(takenUnits);
        c.vehicleCapacity = new EnumMap<>(VehicleType.class);
        c.vehicleCapacity.putAll(vehicleCapacity);
        c.vehicleReserved = new EnumMap<>(VehicleType.class);
        c.vehicleReserved.putAll(vehicleReserved);
        return c;
    }

    /** Εξαίρεση όταν μια δέσμευση δεν χωρά. */
    public static class CapacityException extends RuntimeException {
        public CapacityException(String message) { super(message); }
    }
}
