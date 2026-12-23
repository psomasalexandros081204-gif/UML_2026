package gr.tuc.tuclines.booking;

import gr.tuc.tuclines.model.CapacityAllocation;
import gr.tuc.tuclines.model.SailingInventory;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.SeatUnit;
import gr.tuc.tuclines.model.VehicleType;
import gr.tuc.tuclines.model.Vessel;
import gr.tuc.tuclines.service.BusinessException;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Αντιστοιχίζει επιβάτες σε θέσεις μιας αναχώρησης: ελέγχει τις θέσεις που επιλέχθηκαν και
 * διαλέγει αυτόματα ελεύθερες όπου δεν επιλέχθηκε. Οι επιβάτες με ίδια καμπίνα τη μοιράζονται.
 */
public final class SeatAllocator {
    private SeatAllocator() { }

    /** Αίτημα θέσης ενός επιβάτη. */
    public record SeatRequest(SeatCategory category, String unitId, boolean noSeat) {
        public SeatRequest(SeatCategory category, String unitId) { this(category, unitId, false); }
    }

    /** Αποτέλεσμα: μονάδα ανά επιβάτη (null για κατάστρωμα) και οι δεσμεύσεις χωρητικότητας. */
    public record Plan(List<String> unitPerPassenger, List<CapacityAllocation> allocations) { }

    public static Plan plan(Vessel vessel, SailingInventory inventory, List<SeatRequest> seats, List<VehicleType> vehicles) {
        List<String> units = new ArrayList<>();
        Map<String, Integer> occupancy = new LinkedHashMap<>();   // μονάδα → επιβάτες
        Set<String> chosenSeats = new HashSet<>();

        // 1. Ρητές επιλογές
        for (SeatRequest r : seats) {
            if (r.noSeat() || r.category() == SeatCategory.DECK || r.unitId() == null) { units.add(null); continue; }
            SeatUnit u = vessel.findUnit(r.unitId())
                    .orElseThrow(() -> new BusinessException("Η θέση " + r.unitId() + " δεν υπάρχει στο πλοίο"));
            if (u.getCategory() != r.category())
                throw new BusinessException("Η θέση " + r.unitId() + " δεν είναι " + r.category().label());
            if (inventory.isUnitTaken(u.getId())) throw new BusinessException("Η θέση " + u.getId() + " δεν είναι διαθέσιμη");
            if (u.getCategory() == SeatCategory.NUMBERED_SEAT && !chosenSeats.add(u.getId()))
                throw new BusinessException("Η θέση " + u.getId() + " επιλέχθηκε για δύο επιβάτες");
            occupancy.merge(u.getId(), 1, Integer::sum);
            if (occupancy.get(u.getId()) > u.getBerths())
                throw new BusinessException("Η καμπίνα " + u.getId() + " έχει " + u.getBerths() + " κλίνες");
            units.add(u.getId());
        }
        // 2. Αυτόματη επιλογή όπου δεν δόθηκε θέση
        for (int i = 0; i < seats.size(); i++) {
            SeatRequest r = seats.get(i);
            if (r.noSeat() || r.category() == SeatCategory.DECK || r.unitId() != null) continue;
            String picked = null;
            if (r.category() == SeatCategory.CABIN) {   // πρώτα καμπίνα της ίδιας κράτησης με ελεύθερη κλίνη
                for (var e : occupancy.entrySet()) {
                    SeatUnit u = vessel.findUnit(e.getKey()).orElseThrow();
                    if (u.getCategory() == SeatCategory.CABIN && e.getValue() < u.getBerths()) { picked = u.getId(); break; }
                }
            }
            if (picked == null) {
                // καμπίνα: η μικρότερη που χωρά όσους επιβάτες καμπίνας απομένουν χωρίς θέση (αλλιώς η μεγαλύτερη ελεύθερη)
                int remaining = 0;
                for (int j = i; j < seats.size(); j++)
                    if (!seats.get(j).noSeat() && seats.get(j).category() == SeatCategory.CABIN && seats.get(j).unitId() == null && units.get(j) == null) remaining++;
                SeatUnit best = null;
                for (SeatUnit u : vessel.getUnits()) {
                    if (u.getCategory() != r.category() || inventory.isUnitTaken(u.getId()) || occupancy.containsKey(u.getId())) continue;
                    if (r.category() != SeatCategory.CABIN) { best = u; break; }
                    boolean fits = u.getBerths() >= remaining, bestFits = best != null && best.getBerths() >= remaining;
                    if (best == null || (fits && (!bestFits || u.getBerths() < best.getBerths())) || (!fits && !bestFits && u.getBerths() > best.getBerths())) best = u;
                }
                if (best != null) picked = best.getId();
            }
            if (picked == null) throw new BusinessException("Δεν υπάρχουν διαθέσιμες θέσεις: " + r.category().label());
            occupancy.merge(picked, 1, Integer::sum);
            units.set(i, picked);
        }
        // 3. Δεσμεύσεις
        List<CapacityAllocation> alloc = new ArrayList<>();
        int deck = (int) seats.stream().filter(s -> !s.noSeat() && s.category() == SeatCategory.DECK).count();   // βρέφη χωρίς θέση: καμία δέσμευση
        if (deck > 0) alloc.add(CapacityAllocation.deck(deck));
        Map<String, SeatCategory> cats = new HashMap<>();
        for (int i = 0; i < seats.size(); i++) if (units.get(i) != null) cats.put(units.get(i), seats.get(i).category());
        for (String u : occupancy.keySet()) alloc.add(CapacityAllocation.unit(cats.get(u), u));
        Map<VehicleType, Integer> veh = new EnumMap<>(VehicleType.class);
        for (VehicleType t : vehicles) veh.merge(t, 1, Integer::sum);
        veh.forEach((t, n) -> alloc.add(CapacityAllocation.vehicle(t, n)));
        return new Plan(units, alloc);
    }
}
