package gr.tuc.tuclines.tools;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Διαστήματα RESERVE → ISSUE στο σενάριο επίδειξης. */
class HoldGapReportTest {
    @Test
    void demoScenarioHasFivePairsWithTheLongestAt90Minutes() throws Exception {
        List<HoldGapReport.Gap> gaps = HoldGapReport.gaps(HoldGapReport.read(Path.of("data", "scenarios", "offline-scenario.json")));
        assertEquals(5, gaps.size());
        assertEquals("AEGH-0002", gaps.get(0).ref());
        assertEquals(90, gaps.get(0).minutes());
        String text = HoldGapReport.report(gaps, 60);
        assertTrue(text.contains("1 μετά τη λήξη"), text);
        assertTrue(HoldGapReport.report(gaps, 90).contains("0 μετά τη λήξη"), "διάστημα ίσο με τη διάρκεια δέσμευσης είναι εμπρόθεσμο");
    }
}
