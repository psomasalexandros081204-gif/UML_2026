package gr.tuc.tuclines.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static gr.tuc.tuclines.TestData.tinyVessel;
import static org.junit.jupiter.api.Assertions.*;

class SailingInventoryTest {

    @Test
    void reservesAndReleasesAllCategories() {
        SailingInventory inv = SailingInventory.fromVessel(tinyVessel());
        List<CapacityAllocation> req = List.of(CapacityAllocation.deck(2),
                CapacityAllocation.unit(SeatCategory.NUMBERED_SEAT, "A1"),
                CapacityAllocation.unit(SeatCategory.CABIN, "C1"),
                CapacityAllocation.vehicle(VehicleType.CAR, 1));
        inv.reserve(req);
        assertEquals(1, inv.available(SeatCategory.DECK));
        assertEquals(1, inv.available(SeatCategory.NUMBERED_SEAT));
        assertEquals(0, inv.available(SeatCategory.CABIN));
        assertEquals(0, inv.availableVehicles(VehicleType.CAR));
        inv.release(req);
        assertEquals(3, inv.available(SeatCategory.DECK));
        assertEquals(1, inv.availableVehicles(VehicleType.CAR));
        assertFalse(inv.isUnitTaken("A1"));
    }

    @Test
    void sameSeatIsNeverSoldTwice() {
        SailingInventory inv = SailingInventory.fromVessel(tinyVessel());
        inv.reserve(List.of(CapacityAllocation.unit(SeatCategory.NUMBERED_SEAT, "A1")));
        assertThrows(SailingInventory.CapacityException.class,
                () -> inv.reserve(List.of(CapacityAllocation.unit(SeatCategory.NUMBERED_SEAT, "A1"))));
    }

    @Test
    void duplicateSeatInsideOneRequestIsRejected() {
        SailingInventory inv = SailingInventory.fromVessel(tinyVessel());
        assertFalse(inv.canReserve(List.of(CapacityAllocation.unit(SeatCategory.NUMBERED_SEAT, "A2"),
                CapacityAllocation.unit(SeatCategory.NUMBERED_SEAT, "A2"))));
    }

    @Test
    void allOrNothingWhenOnePartDoesNotFit() {
        SailingInventory inv = SailingInventory.fromVessel(tinyVessel());
        List<CapacityAllocation> tooMuch = List.of(CapacityAllocation.deck(1), CapacityAllocation.vehicle(VehicleType.CAR, 2));
        assertThrows(SailingInventory.CapacityException.class, () -> inv.reserve(tooMuch));
        // Τίποτα δεν δεσμεύτηκε, ούτε η θέση καταστρώματος.
        assertEquals(3, inv.available(SeatCategory.DECK));
        assertEquals(1, inv.availableVehicles(VehicleType.CAR));
    }

    @Test
    void deckOverbookingIsPrevented() {
        SailingInventory inv = SailingInventory.fromVessel(tinyVessel());
        inv.reserve(List.of(CapacityAllocation.deck(3)));
        assertNotNull(inv.firstProblem(List.of(CapacityAllocation.deck(1))));
    }

    @Test
    void missingVehicleCategoryHasNoCapacity() {
        SailingInventory inv = SailingInventory.fromVessel(tinyVessel());
        assertFalse(inv.canReserve(List.of(CapacityAllocation.vehicle(VehicleType.TRUCK, 1))));
    }
}
