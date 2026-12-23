package gr.tuc.tuclines.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Πλοίο με χωρητικότητα ανά κατηγορία θέσης και γκαράζ ανά κατηγορία οχήματος. */
public class Vessel implements Identifiable {
    private String id;
    private String name;
    private int deckCapacity;
    private List<SeatUnit> units = new ArrayList<>();
    private Map<VehicleType, Integer> garage = new EnumMap<>(VehicleType.class);

    public Vessel() { }
    public Vessel(String id, String name, int deckCapacity, List<SeatUnit> units, Map<VehicleType, Integer> garage) {
        this.id = id; this.name = name; this.deckCapacity = deckCapacity;
        this.units = new ArrayList<>(units);
        this.garage = new EnumMap<>(VehicleType.class);
        this.garage.putAll(garage);
    }

    @Override public String getId() { return id; }
    public String getName() { return name; }
    public int getDeckCapacity() { return deckCapacity; }
    public List<SeatUnit> getUnits() { return Collections.unmodifiableList(units); }
    public Map<VehicleType, Integer> getGarage() { return Collections.unmodifiableMap(garage); }

    public int countUnits(SeatCategory c) {
        return (int) units.stream().filter(u -> u.getCategory() == c).count();
    }

    public Optional<SeatUnit> findUnit(String unitId) {
        return units.stream().filter(u -> u.getId().equals(unitId)).findFirst();
    }

    @Override public String toString() { return name; }
}
