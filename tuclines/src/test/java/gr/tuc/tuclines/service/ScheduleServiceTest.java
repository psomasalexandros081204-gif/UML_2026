package gr.tuc.tuclines.service;

import gr.tuc.tuclines.TestData;
import gr.tuc.tuclines.dao.json.JsonDaos;
import gr.tuc.tuclines.dao.json.JsonDataStore;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScheduleServiceTest {
    @TempDir Path dir;
    private JsonDaos.Sailings sailings;
    private ScheduleService service;

    @BeforeEach
    void setUp() {
        JsonDataStore store = JsonDataStore.getInstance();
        store.open(dir);
        sailings = new JsonDaos.Sailings(store);
        service = new ScheduleService(new JsonDaos.Templates(store), sailings);
    }

    @Test
    void dailyTemplateCreatesOneSailingPerDay() {
        List<Sailing> created = service.createTemplate(TestData.juneTemplate(EnumSet.allOf(DayOfWeek.class)));
        assertEquals(30, created.size());
        assertEquals(30, sailings.count());
    }

    @Test
    void respectsDaysOfWeek() {
        // Ιούνιος 2027: 4 Δευτέρες (7, 14, 21, 28) και 5 Τετάρτες (2, 9, 16, 23, 30)
        List<Sailing> created = service.createTemplate(
                TestData.juneTemplate(EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)));
        assertEquals(9, created.size());
    }

    @Test
    void generationIsRepeatableWithoutDuplicates() {
        SailingTemplate t = TestData.juneTemplate(EnumSet.allOf(DayOfWeek.class));
        service.createTemplate(t);
        assertTrue(service.generateAll(t).isEmpty());
        assertEquals(30, sailings.count());
    }

    @Test
    void rangeIsClampedToValidity() {
        SailingTemplate t = TestData.juneTemplate(EnumSet.allOf(DayOfWeek.class));
        List<Sailing> created = service.generate(t, LocalDate.of(2027, 5, 20), LocalDate.of(2027, 6, 3));
        assertEquals(3, created.size());
    }

    @Test
    void searchByRouteAndDate() {
        service.createTemplate(TestData.juneTemplate(EnumSet.allOf(DayOfWeek.class)));
        assertEquals(1, sailings.findByRouteAndDate("CHQ", "PIR", LocalDate.of(2027, 6, 15)).size());
        assertTrue(sailings.findByRouteAndDate("PIR", "CHQ", LocalDate.of(2027, 6, 15)).isEmpty());
    }
}
