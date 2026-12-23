package gr.tuc.tuclines;

import gr.tuc.tuclines.model.FareTable;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingInventory;
import gr.tuc.tuclines.model.SailingTemplate;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.SeatUnit;
import gr.tuc.tuclines.model.VehicleType;
import gr.tuc.tuclines.model.Vessel;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Κοινά μικρά δεδομένα για τα tests. */
public final class TestData {
    private TestData() { }

    /** Πλοίο: 3 θέσεις καταστρώματος, 2 αριθμημένες (A1, A2), 1 καμπίνα (C1), 1 αυτοκίνητο. */
    public static Vessel tinyVessel() {
        return new Vessel("V", "Μικρό", 3,
                List.of(new SeatUnit("A1", SeatCategory.NUMBERED_SEAT, 1),
                        new SeatUnit("A2", SeatCategory.NUMBERED_SEAT, 1),
                        new SeatUnit("C1", SeatCategory.CABIN, 2)),
                Map.of(VehicleType.MOTORCYCLE, 0, VehicleType.CAR, 1, VehicleType.TRUCK, 0));
    }

    public static FareTable fares() {
        return new FareTable().passenger(SeatCategory.DECK, "40.00")
                .passenger(SeatCategory.NUMBERED_SEAT, "50.00").passenger(SeatCategory.CABIN, "90.00")
                .vehicle(VehicleType.CAR, "100.00");
    }

    /** Πρότυπο Χανιά→Πειραιάς 21:00 για τον Ιούνιο 2027, με τις δοσμένες ημέρες. */
    public static SailingTemplate juneTemplate(Set<DayOfWeek> days) {
        Vessel v = tinyVessel();
        Sailing proto = new Sailing("PROTO", "CHQ", "PIR", v.getId(), LocalDate.of(2027, 6, 1).atTime(21, 0),
                540, fares(), SailingInventory.fromVessel(v));
        return new SailingTemplate("T1", "Χανιά → Πειραιάς", proto, LocalTime.of(21, 0),
                LocalDate.of(2027, 6, 1), LocalDate.of(2027, 6, 30), days);
    }
}
