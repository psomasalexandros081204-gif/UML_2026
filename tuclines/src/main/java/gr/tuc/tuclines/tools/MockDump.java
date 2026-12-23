package gr.tuc.tuclines.tools;

import gr.tuc.plh302.mock.MockServerClient;
import gr.tuc.plh302.mock.MockServerException;
import gr.tuc.plh302.mock.SimpleJson;
import gr.tuc.tuclines.external.mock.ServicesConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Βοηθητικό εργαλείο: αποθηκεύει σε αρχεία ό,τι δίνουν οι υπηρεσίες του μαθήματος για την ομάδα
 * (εξαγωγές παλιού προγράμματος, σενάριο, αιτήματα, δελτία). Κάνει ΜΟΝΟ αναγνώσεις: δεν αλλάζει
 * σενάριο, δεν καθαρίζει την εκτέλεση, δεν υποβάλλει αποτελέσματα.
 *
 * Εκτέλεση: mvn compile exec:java "-Dexec.mainClass=gr.tuc.tuclines.tools.MockDump"
 * Αποτέλεσμα: φάκελος data/mock-dump
 */
public final class MockDump {
    private MockDump() { }

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final DateTimeFormatter HNMS = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final List<String> errors = new ArrayList<>();
    private static Path out;
    private static MockServerClient client;

    public static void main(String[] args) throws IOException {
        ServicesConfig cfg = ServicesConfig.load(Path.of("."));
        String key = args.length > 0 ? args[0] : cfg.apiKey();
        if (key == null || key.isBlank()) {
            System.out.println("Δεν βρέθηκε κλειδί: συμπληρώστε το services.apiKey στο config.properties.");
            return;
        }
        client = new MockServerClient(cfg.baseUrl(), key, Math.max(10, cfg.timeoutSeconds()));
        out = Path.of("data", "mock-dump");
        Files.createDirectories(out.resolve("legacy"));
        System.out.println("Αποθήκευση στο " + out.toAbsolutePath());

        String team = call("team.json", () -> client.getTeam());
        call("scenarios.json", () -> client.getScenarios());
        String list = call("legacy/_list.json", () -> client.listLegacyExports());
        for (String name : legacyNames(list)) call("legacy/" + name, () -> client.getLegacyExport(name));

        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 0, 0);
        int days = 4;
        try {
            Map<String, Object> t = SimpleJson.parseObject(team);
            Map<?, ?> sim = (Map<?, ?>) t.get("suggestedSimulation");
            start = LocalDateTime.parse(sim.get("start").toString());
            days = (int) Double.parseDouble(sim.get("days").toString());
        } catch (RuntimeException e) {
            errors.add("team.json: δεν διαβάστηκε το suggestedSimulation (" + e.getMessage() + ") — χρησιμοποιήθηκε 1/12/2026, 4 ημέρες");
        }
        call("timetable.json", () -> client.getTimetable(null, null));
        // Μία κλήση ανά ημέρα (το όριο είναι 14 ημέρες ανά κλήση)
        for (int d = 0; d < days + 1; d++) {
            LocalDateTime from = start.plusDays(d).minusHours(d == 0 ? 24 : 0), to = start.plusDays(d + 1);
            String tag = to.toLocalDate().minusDays(1).toString();
            LocalDateTime f = from;
            call("requests/" + tag + ".json", () -> client.getAgencyRequests(ISO.format(f), ISO.format(to)));
            call("meteo/" + tag + ".json", () -> client.getMeteoBulletins(ISO.format(f), ISO.format(to)));
            call("hnms/" + tag + ".xml", () -> client.getHnmsDeltia(HNMS.format(f), HNMS.format(to)));
        }
        call("results.json", () -> client.getResults());
        // Η τεκμηρίωση του διακομιστή (σχήματα μηνυμάτων)· δεν υπάρχει μέθοδος στον client, οπότε απλή κλήση GET
        for (String doc : List.of("openapi.json", "docs"))
            call("server-" + doc.replace('/', '_') + (doc.endsWith(".json") ? "" : ".html"), () -> plainGet(cfg.baseUrl() + "/" + doc));
        call("sales-events.json", () -> client.getSalesEvents());

        // Διαστήματα RESERVE → ISSUE των αιτημάτων που κατέβηκαν (βλ. HoldGapReport)
        try {
            Files.writeString(out.resolve("_hold-gaps.txt"),
                    HoldGapReport.report(HoldGapReport.gaps(HoldGapReport.read(out.resolve("requests"))), cfg.agencyHoldMinutes()), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            errors.add("_hold-gaps.txt: " + e.getMessage());
        }
        Files.writeString(out.resolve("_errors.txt"), errors.isEmpty() ? "Καμία αποτυχία\r\n" : String.join("\r\n", errors) + "\r\n", StandardCharsets.UTF_8);
        System.out.println();
        System.out.println(errors.isEmpty() ? "Ολοκληρώθηκε χωρίς αποτυχίες." : "Ολοκληρώθηκε με " + errors.size() + " αποτυχίες (δείτε _errors.txt).");
        System.out.println("Συμπιέστε τον φάκελο data/mock-dump και στείλτε τον.");
    }

    private interface Call { String run() throws MockServerException; }

    /** Έως 4 προσπάθειες για σφάλματα που αξίζει να ξαναδοκιμαστούν· κάθε απάντηση αποθηκεύεται όπως ήρθε. */
    private static String call(String file, Call c) throws IOException {
        Path target = out.resolve(file);
        Files.createDirectories(target.getParent());
        for (int attempt = 1; attempt <= 4; attempt++) {
            try {
                String body = c.run();
                Files.writeString(target, body == null ? "" : body, StandardCharsets.UTF_8);
                System.out.println("  OK  " + file);
                return body;
            } catch (MockServerException e) {
                String msg = file + ": HTTP " + e.getStatus() + " " + e.getMessage() + (e.getBody() == null ? "" : " — " + e.getBody());
                if (!e.isTransient() || attempt == 4) {
                    errors.add(msg);
                    System.out.println("  !!  " + msg);
                    return null;
                }
                sleep(1500L * attempt);
            }
        }
        return null;
    }

    private static String plainGet(String url) throws MockServerException {
        try {
            var http = java.net.http.HttpClient.newHttpClient();
            var res = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(url)).timeout(java.time.Duration.ofSeconds(15)).GET().build(),
                    java.net.http.HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() / 100 != 2) throw new MockServerException(res.statusCode(), res.body(), "GET " + url);
            return res.body();
        } catch (IOException e) {
            throw new MockServerException(-1, null, e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new MockServerException(-1, null, "interrupted");
        }
    }

    private static List<String> legacyNames(String list) {
        List<String> names = new ArrayList<>();
        if (list != null) {
            try {
                Object o = SimpleJson.parse(list);
                collect(o, names);
            } catch (RuntimeException e) {
                errors.add("_list.json: " + e.getMessage());
            }
        }
        for (String n : List.of("LIMENES.DAT", "PLOIA.DAT", "THESEIS.DAT", "GRAMMES.DAT", "PROGRAMMA.DAT", "EPOXES.DAT", "TIMES.DAT", "PRAKTOREIA.DAT", "PELATES.DAT"))
            if (!names.contains(n)) names.add(n);
        return names;
    }

    private static void collect(Object o, List<String> names) {
        if (o instanceof String s && s.toUpperCase().endsWith(".DAT")) { if (!names.contains(s)) names.add(s); }
        else if (o instanceof List<?> l) l.forEach(x -> collect(x, names));
        else if (o instanceof Map<?, ?> m) m.values().forEach(x -> collect(x, names));
    }

    private static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
}
