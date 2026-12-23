package gr.tuc.tuclines.service;

import gr.tuc.tuclines.TestEnvironment;
import gr.tuc.tuclines.app.AppContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Αναζήτηση: προορισμοί ανά λιμάνι και επόμενη διαθέσιμη ημερομηνία. */
class SearchServiceTest {
    @TempDir Path tmp;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 8, 0);

    @Test
    void destinationsComeFromTemplates() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        assertEquals(List.of("CHQ", "HER", "MLO"), ctx.searchService.destinationsFrom("PIR"));
        assertEquals(List.of("HER"), ctx.searchService.destinationsFrom("JTR"));   // η Σαντορίνη συνδέεται μόνο με το Ηράκλειο
    }

    @Test
    void nextBookableDateSkipsDaysWithoutSailings() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        // Πειραιάς → Μήλος (T401) μόνο Τρ/Πε/Σα: μετά την Τρ 1/12 η επόμενη είναι η Πε 3/12, μετά την Πε η Σα 5/12
        assertEquals(LocalDate.of(2026, 12, 3), ctx.searchService.nextBookableDate("PIR", "MLO", LocalDate.of(2026, 12, 1), NOW).orElseThrow());
        assertEquals(LocalDate.of(2026, 12, 5), ctx.searchService.nextBookableDate("PIR", "MLO", LocalDate.of(2026, 12, 3), NOW).orElseThrow());
        // Ηράκλειο → Σαντορίνη τρέχει μόνο Απρίλιο–Οκτώβριο: η πρώτη αναχώρηση είναι πέρα από 60 ημέρες
        assertTrue(ctx.searchService.nextBookableDate("HER", "JTR", LocalDate.of(2026, 12, 1), NOW).isEmpty());
    }

    @Test
    void textFormatsLikeTheScreens() {
        assertEquals("1.234,50 €", Text.eur(new java.math.BigDecimal("1234.5")));
        assertEquals("1 ισχύον δελτίο", Text.count(1, "ισχύον δελτίο", "ισχύοντα δελτία"));
        assertEquals("3 ισχύοντα δελτία", Text.count(3, "ισχύον δελτίο", "ισχύοντα δελτία"));
    }
}
