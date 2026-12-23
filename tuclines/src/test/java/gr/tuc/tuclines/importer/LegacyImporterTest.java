package gr.tuc.tuclines.importer;

import gr.tuc.tuclines.TestEnvironment;
import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.VehicleType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Εισαγωγή TUCRES v2.3: μορφή, μετατροπές, ασυνέπειες. */
class LegacyImporterTest {
    @TempDir Path tmp;

    @Test
    void parsesOldFormatValues() {
        assertEquals(new BigDecimal("10000.00"), TucresFile.decimal("10000,00"));
        assertTrue(TucresFile.yesNo("Ν"));
        assertFalse(TucresFile.yesNo("Ο"));
        assertEquals(LocalTime.of(7, 30), TucresFile.time("0730"));
        assertEquals(Set.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.SATURDAY), TucresFile.days("0101010"));
        assertEquals("Χανιά (Σούδα)", TucresFile.title("ΧΑΝΙΆ (ΣΟΎΔΑ)"));
        assertEquals("Πειραιάς", TucresFile.title("ΠΕΙΡΑΙΆΣ"));   // τελικό σίγμα
        assertThrows(IllegalArgumentException.class, () -> TucresFile.days("1111111X"));
    }

    @Test
    void reportsStructuralProblemsAndSkipsOnlyBadRows() {
        ImportReport r = new ImportReport();
        TucresFile f = TucresFile.parse("PRAKTOREIA.DAT", "#TUCRES v2.3;EXPORT=PRAKTOREIA;ROWS=3;DATE=30/10/2026\r\nKOD;EPONYMIA\r\nAEGH;Aegean\r\nMINT\r\n", r);
        assertEquals(1, f.rows.size());
        assertTrue(r.issues().stream().anyMatch(i -> i.message().contains("αναμένονταν 2 πεδία")));
        assertTrue(r.issues().stream().anyMatch(i -> i.message().contains("#EOF")));
        assertTrue(r.issues().stream().anyMatch(i -> i.message().contains("δηλώνει 3 γραμμές")));
    }

    @Test
    void importsTheOfficialData() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        assertEquals(5, ctx.ports.count());
        assertEquals("Χανιά (Σούδα)", ctx.ports.findById("CHQ").orElseThrow().getName());
        var kyd = ctx.vessels.findById("KYD").orElseThrow();
        assertEquals(800, kyd.getDeckCapacity());
        assertEquals(300, kyd.countUnits(SeatCategory.NUMBERED_SEAT));
        assertEquals(40, kyd.countUnits(SeatCategory.CABIN));
        assertEquals(150, (int) kyd.getGarage().get(VehicleType.CAR));
        assertTrue(kyd.findUnit("4001").orElseThrow().isNearElevator());
        assertEquals(16, ctx.templates.count());
        var t401 = ctx.templates.findById("T401").orElseThrow();
        assertEquals("PIR", t401.getPrototype().getOriginPortId());
        assertEquals(240, t401.getPrototype().getDurationMinutes());
        assertEquals(LocalTime.of(7, 30), t401.getDepartureTime());
        var aegh = ctx.agencies.findById("AEGH").orElseThrow();
        assertEquals(new BigDecimal("0.0800"), aegh.getCommissionRate());
        assertEquals(new BigDecimal("10000.00"), aegh.getWallet().getCreditLimit());
        // το παλιό πρόγραμμα κρατά τα ονόματα πελατών με κεφαλαία χωρίς τόνους
        assertEquals("Μιχαλης Μανωλακης", ctx.customers.findById("P00001").orElseThrow().getFullName());
        assertEquals(156, ctx.customers.count());   // 150 εισαγόμενοι + 6 επίδειξης
    }
}
