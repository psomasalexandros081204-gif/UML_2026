package gr.tuc.tuclines.external;

import gr.tuc.plh302.mock.MockServerClient;
import gr.tuc.plh302.mock.MockServerException;
import gr.tuc.tuclines.TestEnvironment;
import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.external.agency.AgencyBatch;
import gr.tuc.tuclines.external.agency.MockAgencyAdapter;
import gr.tuc.tuclines.external.mock.FetchWindow;
import gr.tuc.tuclines.external.mock.Resilient;
import gr.tuc.tuclines.external.weather.HnmsWeatherAdapter;
import gr.tuc.tuclines.external.weather.MeteoWeatherAdapter;
import gr.tuc.tuclines.external.weather.WeatherFeed;
import gr.tuc.tuclines.model.AgencyRequest;
import gr.tuc.tuclines.model.AgencyRequestType;
import gr.tuc.tuclines.model.WeatherBulletin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/** Adapters, επαναλήψεις και παράθυρα χρόνου πάνω στις μορφές του διακομιστή του μαθήματος. */
class MockServicesTest {
    @TempDir Path tmp;
    private static final Set<String> PORTS = Set.of("PIR", "CHQ", "HER", "JTR", "MLO");

    @Test
    void bothWeatherProvidersGiveTheSameBulletins() {
        AppContext ctx = TestEnvironment.demoScenario(tmp);
        LocalDateTime t = LocalDateTime.of(2026, 12, 1, 12, 0);
        WeatherFeed.Fetch meteo = new MeteoWeatherAdapter(ctx.serviceClient, new FetchWindow(ctx.store, "m"), 3, () -> PORTS).fetch(t);
        WeatherFeed.Fetch hnms = new HnmsWeatherAdapter(ctx.serviceClient, new FetchWindow(ctx.store, "h"), 3, () -> PORTS).fetch(t);
        // στο (11:00, 12:00]: το DEMO-W04 που αντικαθιστά το DEMO-W03
        assertEquals(1, meteo.bulletins().size());
        WeatherBulletin a = meteo.bulletins().get(0), b = hnms.bulletins().get(0);
        assertEquals("DEMO-W04", a.getId());
        assertEquals(a.getId(), b.getId());
        assertEquals(a.getValidTo(), b.getValidTo());
        assertEquals(a.getWindBft(), b.getWindBft());
        assertEquals("DEMO-W03", b.getSupersedes());
        assertTrue(a.isSailingBan() && b.isSailingBan());
        assertEquals("ΕΜΥ", b.getProvider());
    }

    @Test
    void invalidRecordsAreRejectedOneByOne() {
        AppContext ctx = TestEnvironment.demoScenario(tmp);
        var adapter = new MeteoWeatherAdapter(ctx.serviceClient, new FetchWindow(ctx.store, "m"), 3, () -> PORTS);
        WeatherFeed.Fetch f = adapter.fetch(LocalDateTime.of(2026, 12, 1, 9, 30));
        // (08:30, 09:30]: άγνωστο λιμάνι XXX και 15 Bft — κανένα έγκυρο
        assertEquals(0, f.bulletins().size());
        assertEquals(2, f.rejected().size());
        assertTrue(f.rejected().get(0).contains("XXX"));
        assertTrue(f.rejected().get(1).contains("15 Bft"));
    }

    @Test
    void failedFetchDoesNotMoveTheWindow() {
        AppContext ctx = TestEnvironment.demoScenario(tmp);
        FetchWindow w = new FetchWindow(ctx.store, "agency-test");
        var adapter = new MockAgencyAdapter(ctx.serviceClient, w, 3);
        w.reset(LocalDateTime.of(2026, 12, 1, 16, 0));
        // 17:00: το σενάριο δίνει HTTP 500 σε όλες τις προσπάθειες
        assertThrows(ServiceUnavailableException.class, () -> adapter.requestsFor(LocalDateTime.of(2026, 12, 1, 17, 0)));
        assertEquals(LocalDateTime.of(2026, 12, 1, 16, 0), w.last());
        // 18:00: ζητείται όλο το (16:00, 18:00] — έρχονται και όσα δημιουργήθηκαν στο διάστημα που χάθηκε
        AgencyBatch b = adapter.requestsFor(LocalDateTime.of(2026, 12, 1, 18, 0));
        assertEquals(List.of("DEMO-R015", "DEMO-R017"), b.requests().stream().map(AgencyRequest::getId).toList());
        assertEquals(LocalDateTime.of(2026, 12, 1, 18, 0), w.last());
    }

    @Test
    void transientErrorsAreRetriedButClientErrorsAreNot() {
        Resilient.setBackoffMillis(0);
        AtomicInteger calls = new AtomicInteger();
        String ok = Resilient.call("X", 3, () -> {
            if (calls.incrementAndGet() < 3) throw new MockServerException(503, "busy", "503");
            return "ok";
        });
        assertEquals("ok", ok);
        assertEquals(3, calls.get());

        calls.set(0);
        assertThrows(RequestRejectedException.class, () -> Resilient.call("X", 3, () -> {
            calls.incrementAndGet();
            throw new MockServerException(422, "{\"detail\":\"bad\"}", "422");
        }));
        assertEquals(1, calls.get());   // 4xx: λάθος δικό μας, καμία επανάληψη

        calls.set(0);
        assertThrows(ServiceUnavailableException.class, () -> Resilient.call("X", 2, () -> {
            calls.incrementAndGet();
            return gr.tuc.tuclines.external.agency.MockAgencyAdapter.parsePage("{\"from\":\"a\",\"requ");   // κομμένο σώμα με HTTP 200
        }));
        assertEquals(2, calls.get());
    }

    @Test
    void requestsWithoutIdAreOnlyLoggedAndInvalidOnesGetARejection() {
        AgencyBatch b = MockAgencyAdapter.parsePage("""
                {"requests":[
                 {"type":"RESERVE","agencyCode":"KYDT","createdAt":"2026-12-01T11:10:00"},
                 {"requestId":"R8","type":"RESERVE","agencyCode":"KYDT","createdAt":"2026-12-01T11:20:00","sailing":{"sailingId":"T204-20261201"},"accommodations":[{"category":"DECK","quantity":1}]},
                 {"requestId":"R9","type":"SETTLEMENT","agencyCode":"KYDT","createdAt":"2026-12-01T11:30:00","amount":100.0,"currency":"EUR"}
                ]}""");
        assertEquals(1, b.malformed().size());
        assertEquals(List.of("R8"), List.copyOf(b.invalid().keySet()));
        assertTrue(b.invalid().get("R8").contains("agencyRef"));
        assertEquals(AgencyRequestType.SETTLEMENT, b.requests().get(0).getType());
    }

    @Test
    void outboxResendsAfterFailureAndMarksUnknownIds() {
        AppContext ctx = TestEnvironment.demoScenario(tmp);
        AgencyRequest known = new AgencyRequest("DEMO-R001", "AEGH", AgencyRequestType.RESERVE, LocalDateTime.of(2026, 12, 1, 9, 10));
        known.reject("δοκιμή");
        known.setProcessedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        ctx.agencyOutbox.enqueueResult(known);
        ctx.agencyOutbox.enqueueRejection("NOT-IN-SCENARIO", "δοκιμή", LocalDateTime.of(2026, 12, 1, 10, 0));
        // το σενάριο κάνει την υποβολή αποτελεσμάτων να λήγει στις 11:00: χρειάζεται μια ανάκτηση για να «ξέρει» την ώρα
        try { ctx.serviceClient.getAgencyRequests("2026-12-01T10:00:00", "2026-12-01T11:00:00"); } catch (MockServerException e) { throw new AssertionError(e); }
        List<String> log = ctx.agencyOutbox.flush(LocalDateTime.of(2026, 12, 1, 11, 0));
        assertTrue(log.get(0).startsWith("! "));
        assertEquals(2, ctx.agencyOutbox.pending());
        try { ctx.serviceClient.getAgencyRequests("2026-12-01T11:00:00", "2026-12-01T12:00:00"); } catch (MockServerException e) { throw new AssertionError(e); }
        log = ctx.agencyOutbox.flush(LocalDateTime.of(2026, 12, 1, 12, 0));
        assertEquals(0, ctx.agencyOutbox.pending());
        assertTrue(log.stream().anyMatch(l -> l.contains("NOT-IN-SCENARIO") && l.contains("άγνωστο requestId")));
    }

    @Test
    void offlineServerIsAClientSubstitute() {
        AppContext ctx = TestEnvironment.demoScenario(tmp);
        assertTrue(ctx.serviceClient instanceof MockServerClient);
        assertTrue(ctx.servicesConfig.simulated());
    }
}
