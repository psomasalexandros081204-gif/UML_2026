package gr.tuc.tuclines.model;

import gr.tuc.tuclines.TestData;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SailingPrototypeTest {

    @Test
    void eachSailingGetsItsOwnInventory() {
        SailingTemplate t = TestData.juneTemplate(EnumSet.allOf(DayOfWeek.class));
        Sailing june5 = t.createSailingFor(LocalDate.of(2027, 6, 5));
        Sailing june6 = t.createSailingFor(LocalDate.of(2027, 6, 6));

        june5.getInventory().reserve(List.of(CapacityAllocation.unit(SeatCategory.NUMBERED_SEAT, "A1")));

        assertTrue(june5.getInventory().isUnitTaken("A1"));
        assertFalse(june6.getInventory().isUnitTaken("A1"), "Η κράτηση στις 5/6 δεν πρέπει να πιάνει θέση στις 6/6");
        assertFalse(t.getPrototype().getInventory().isUnitTaken("A1"), "Το πρωτότυπο μένει ανέγγιχτο");
        assertNotSame(june5.getInventory(), june6.getInventory());
        assertNotSame(june5.getFares(), june6.getFares());
    }

    @Test
    void instanceTakesDateTimeIdAndScheduledStatus() {
        SailingTemplate t = TestData.juneTemplate(EnumSet.allOf(DayOfWeek.class));
        Sailing s = t.createSailingFor(LocalDate.of(2027, 6, 12));
        assertEquals("T1-20270612", s.getId());
        assertEquals("T1", s.getTemplateId());
        assertEquals(LocalDateTime.of(2027, 6, 12, 21, 0), s.getScheduledDeparture());
        assertEquals(SailingStatus.SCHEDULED, s.getStatus());
        assertEquals(new java.math.BigDecimal("50.00"), s.getFares().passengerFare(SeatCategory.NUMBERED_SEAT));
    }

    @Test
    void cannotCreateOutsideValidity() {
        SailingTemplate t = TestData.juneTemplate(EnumSet.of(DayOfWeek.MONDAY));
        assertThrows(IllegalArgumentException.class, () -> t.createSailingFor(LocalDate.of(2027, 7, 5)));
        assertThrows(IllegalArgumentException.class, () -> t.createSailingFor(LocalDate.of(2027, 6, 8))); // Τρίτη
    }
}
