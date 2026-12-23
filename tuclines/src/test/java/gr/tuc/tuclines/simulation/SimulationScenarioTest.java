package gr.tuc.tuclines.simulation;

import gr.tuc.tuclines.TestEnvironment;
import gr.tuc.tuclines.app.AppContext;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gr.tuc.tuclines.model.AgencyRequest;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.SailingStatus;
import gr.tuc.tuclines.model.SimulationLogEntry;
import gr.tuc.tuclines.model.TxStatus;
import gr.tuc.tuclines.model.TxType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Τρέχει το σενάριο επίδειξης (data/scenarios) και ελέγχει τα αποτελέσματα και την επαναληψιμότητα. */
class SimulationScenarioTest {
    @TempDir Path tmp;

    private static final LocalDateTime UNTIL = LocalDateTime.of(2026, 12, 4, 0, 0);

    private AppContext run(Path dir) {
        AppContext ctx = TestEnvironment.demoScenario(dir);
        ctx.simulation.runUntil(UNTIL);
        return ctx;
    }

    @Test
    void demoScenarioProducesExpectedOutcomes() throws Exception {
        AppContext ctx = run(tmp.resolve("a"));

        // ΚΠ-ΚΑΙ-1: απαγόρευση 19:00–23:00 στα Χανιά → το Χανιά–Πειραιάς 21:00 καθυστερεί 2 ώρες και ολοκληρώνεται
        var chq = ctx.sailings.findById("T103-20261202").orElseThrow();
        assertEquals(120, chq.getDelayMinutes());
        assertEquals(SailingStatus.COMPLETED, chq.getStatus());

        // supersedes: το DEMO-W04 αντικαθιστά το DEMO-W03 και παρατείνει την απαγόρευση στο Ηράκλειο πέραν των 3 ωρών → ακύρωση
        assertTrue(ctx.weatherBulletins.findById("DEMO-W03").orElseThrow().isSuperseded());
        assertEquals(SailingStatus.CANCELLED, ctx.sailings.findById("T203-20261201").orElseThrow().getStatus());
        // άκυρα δελτία (άγνωστο λιμάνι, 15 Bft) απορρίπτονται ένα-ένα, χωρίς να αποθηκευτούν
        assertTrue(ctx.weatherBulletins.findById("DEMO-W05").isEmpty());
        assertTrue(ctx.weatherBulletins.findById("DEMO-W06").isEmpty());
        // Η κράτηση της Ελένης ακυρώθηκε· η επιστροφή IRIS απέτυχε στις 12:00 και πέτυχε στη 2η προσπάθεια
        Booking eleni = ctx.bookingService.forCustomer("C-003").get(0);
        assertEquals(BookingStatus.CANCELLED, eleni.getStatus());
        FinancialTransaction refund = ctx.transactions.findByBooking(eleni.getId()).stream()
                .filter(t -> t.getType() == TxType.REFUND).findFirst().orElseThrow();
        assertEquals(TxStatus.SUCCESS, refund.getStatus());
        assertEquals(2, refund.getAttempts());
        assertEquals(eleni.getTotalAmount(), refund.getAmount());

        // ΚΠ-ΚΑΙ-2: η Weather Service δεν απαντά στις 08:00 → το Πειραιάς–Μήλος 07:30 φεύγει στις 09:00
        var milos = ctx.sailings.findById("T401-20261203").orElseThrow();
        assertEquals(90, milos.getDelayMinutes());
        assertEquals(SailingStatus.COMPLETED, milos.getStatus());

        // Πρακτορεία: AEGH πλήρωσε παραπάνω (πιστωτικό υπόλοιπο), MINT μερική ακύρωση, KYDT εξόφληση
        assertEquals(new BigDecimal("-201.00"), ctx.agencies.findById("AEGH").orElseThrow().getWallet().getOwed());
        assertEquals(new BigDecimal("53.55"), ctx.agencies.findById("MINT").orElseThrow().getWallet().getOwed());
        assertEquals(new BigDecimal("623.80"), ctx.agencies.findById("KYDT").orElseThrow().getWallet().getOwed());
        assertEquals(AgencyRequest.Outcome.REJECTED, ctx.agencyRequests.findById("DEMO-R006").orElseThrow().getOutcome());   // καμπίνες
        assertEquals(AgencyRequest.Outcome.REJECTED, ctx.agencyRequests.findById("DEMO-R008").orElseThrow().getOutcome());   // χωρίς agencyRef
        assertTrue(ctx.agencyRequests.findById("DEMO-R012").orElseThrow().getResultMessage().contains("ορίου πίστωσης"));
        assertTrue(ctx.agencyRequests.findById("DEMO-R013").orElseThrow().getResultMessage().contains("έληξε"));
        assertEquals(AgencyRequest.Outcome.REJECTED, ctx.agencyRequests.findById("DEMO-R017").orElseThrow().getOutcome());   // εκτός προγράμματος

        // Κάθε αίτημα με requestId πήρε ακριβώς ένα αποτέλεσμα, και όλα έφτασαν στην υπηρεσία παρά τις βλάβες
        assertEquals(0, ctx.agencyOutbox.pending());
        JsonObject results = JsonParser.parseString(ctx.serviceClient.getResults()).getAsJsonObject();
        assertEquals(17, results.get("count").getAsInt());
        // Το διάστημα της αποτυχημένης ανάκτησης (17:00) ζητήθηκε ξανά στις 18:00: το DEMO-R017 δεν χάθηκε
        assertEquals(LocalDateTime.of(2026, 12, 1, 18, 0), ctx.agencyRequests.findById("DEMO-R017").orElseThrow().getProcessedAt());
    }

    @Test
    void sameInputsGiveSameResults() {
        String first = log(run(tmp.resolve("x")));
        String second = log(run(tmp.resolve("y")));
        assertFalse(first.isEmpty());
        assertEquals(first, second);
    }

    /** Σενάριο με μόνο τα δοσμένα αιτήματα πρακτορείων (χωρίς δελτία και βλάβες). */
    private static AppContext withRequests(Path dir, String requestsJson) throws Exception {
        Path scen = java.nio.file.Files.createDirectories(dir.resolve("scen"));
        java.nio.file.Files.writeString(scen.resolve("offline-scenario.json"),
                "{\"scenario\":\"test\",\"anchor\":\"2026-12-01\",\"suggestedSimulation\":{\"start\":\"2026-12-01T00:00:00\",\"days\":1},"
                + "\"requests\":[" + requestsJson + "],\"bulletins\":[],\"faults\":[]}", java.nio.charset.StandardCharsets.UTF_8);
        gr.tuc.tuclines.external.mock.Resilient.setBackoffMillis(0);
        return TestEnvironment.fresh(dir, scen);
    }

    private static String reserve(String id, String ref, String at) {
        return "{\"requestId\":\"" + id + "\",\"agencyCode\":\"AEGH\",\"type\":\"RESERVE\",\"createdAt\":\"" + at + "\",\"agencyRef\":\"" + ref + "\","
             + "\"sailing\":{\"route\":\"PIR-HER\",\"fromPort\":\"PIR\",\"toPort\":\"HER\",\"sailingId\":\"T204-20261201\",\"departure\":\"2026-12-01T21:00:00\",\"shipCode\":\"ELY\"},"
             + "\"accommodations\":[{\"category\":\"DECK\",\"quantity\":1}]}";
    }

    private static String issue(String id, String ref, String at) {
        return "{\"requestId\":\"" + id + "\",\"agencyCode\":\"AEGH\",\"type\":\"ISSUE\",\"createdAt\":\"" + at + "\",\"agencyRef\":\"" + ref + "\","
             + "\"passengers\":[{\"index\":0,\"firstName\":\"Άννα\",\"lastName\":\"Δοκιμή\",\"birthDate\":\"1990-05-05\",\"discountCategory\":\"NONE\",\"accommodationIndex\":0}]}";
    }

    /** ISSUE ακριβώς στην προθεσμία, και ISSUE εμπρόθεσμο που το παραλαμβάνει το επόμενο βήμα: δεκτά (ΚΠ-ΧΩΡ-3). */
    @Test
    void issueExactlyAtHoldDeadlineIsAccepted() throws Exception {
        AppContext ctx = withRequests(tmp.resolve("d"), String.join(",",
                reserve("T-R1", "TST-1", "2026-12-01T10:00:00"), issue("T-I1", "TST-1", "2026-12-01T11:00:00"),
                reserve("T-R2", "TST-2", "2026-12-01T09:30:00"), issue("T-I2", "TST-2", "2026-12-01T10:15:00")));
        ctx.simulation.runUntil(LocalDateTime.of(2026, 12, 1, 12, 0));
        for (String id : List.of("T-I1", "T-I2"))
            assertEquals(AgencyRequest.Outcome.ACCEPTED, ctx.agencyRequests.findById(id).orElseThrow().getOutcome(),
                    () -> id + ": " + ctx.agencyRequests.findById(id).orElseThrow().getResultMessage());
        for (Booking b : ctx.bookings.findBySailing("T204-20261201"))
            if ("AEGH".equals(b.getAgencyId()) && b.getAgencyRef().startsWith("TST-")) assertEquals(BookingStatus.ISSUED, b.getStatus());
    }

    /** ISSUE 90 λεπτά μετά το RESERVE: απορρίπτεται με δέσμευση 60 λεπτών, γίνεται δεκτό με 120. */
    @Test
    void longerAgencyHoldAcceptsLateIssue() throws Exception {
        String reqs = String.join(",", reserve("T-R1", "TST-1", "2026-12-01T10:00:00"), issue("T-I1", "TST-1", "2026-12-01T11:30:00"));
        AppContext a = withRequests(tmp.resolve("h60"), reqs);
        a.simulation.runUntil(LocalDateTime.of(2026, 12, 1, 13, 0));
        assertEquals(AgencyRequest.Outcome.REJECTED, a.agencyRequests.findById("T-I1").orElseThrow().getOutcome());
        assertTrue(a.agencyRequests.findById("T-I1").orElseThrow().getResultMessage().contains("έληξε"));

        AppContext b = withRequests(tmp.resolve("h120"), reqs);
        b.agencyRequestProcessor.holdMinutes(120);
        b.simulation.runUntil(LocalDateTime.of(2026, 12, 1, 13, 0));
        assertEquals(AgencyRequest.Outcome.ACCEPTED, b.agencyRequests.findById("T-I1").orElseThrow().getOutcome());
    }

    /** Αναχώρηση στις και μισή (07:30): check-in ανοίγει στο βήμα 06:00, κλείνει στο 07:00, αναχωρεί στο 08:00. */
    @Test
    void halfHourDepartureMovesInTheStepThatCoversIt() throws Exception {
        AppContext ctx = withRequests(tmp.resolve("hh"), "");
        String id = "T401-20261201";
        ctx.simulation.runUntil(LocalDateTime.of(2026, 12, 1, 5, 0));
        assertEquals(SailingStatus.SCHEDULED, ctx.sailings.findById(id).orElseThrow().getStatus());
        ctx.simulation.runUntil(LocalDateTime.of(2026, 12, 1, 6, 0));
        assertEquals(SailingStatus.CHECKIN_OPEN, ctx.sailings.findById(id).orElseThrow().getStatus());
        ctx.simulation.runUntil(LocalDateTime.of(2026, 12, 1, 7, 0));
        assertEquals(SailingStatus.CHECKIN_CLOSED, ctx.sailings.findById(id).orElseThrow().getStatus());
        ctx.simulation.runUntil(LocalDateTime.of(2026, 12, 1, 8, 0));
        assertEquals(SailingStatus.DEPARTED, ctx.sailings.findById(id).orElseThrow().getStatus());
        ctx.simulation.runUntil(LocalDateTime.of(2026, 12, 1, 12, 0));
        assertEquals(SailingStatus.COMPLETED, ctx.sailings.findById(id).orElseThrow().getStatus());
    }

    private static String log(AppContext ctx) {
        List<SimulationLogEntry> all = ctx.simulationLog.findAll();
        return all.stream().map(SimulationLogEntry::toString).collect(Collectors.joining("\n"));
    }
}
