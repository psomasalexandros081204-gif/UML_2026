package gr.tuc.tuclines.external.mock;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gr.tuc.plh302.mock.MockServerClient;
import gr.tuc.plh302.mock.MockServerException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Τοπικός αντικαταστάτης του διακομιστή του μαθήματος, για εκτέλεση χωρίς δίκτυο και για τα tests.
 * Επεκτείνει τον {@link MockServerClient} και απαντά στις ΙΔΙΕΣ μεθόδους με τις ΙΔΙΕΣ μορφές (JSON, XML),
 * από ένα αρχείο σεναρίου (data/scenarios/offline-scenario.json). Έτσι οι Adapters, οι επαναλήψεις και τα
 * παράθυρα χρόνου δοκιμάζονται ακριβώς όπως με τον πραγματικό διακομιστή.
 * <p>
 * Το σενάριο ορίζει και σκόπιμες βλάβες ανά ώρα: χωρίς απάντηση (timeout), HTTP 500/503/422, κομμένο σώμα.
 */
public class OfflineMockServer extends MockServerClient {
    public static final String FILE = "offline-scenario.json";
    private static final DateTimeFormatter GR = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final JsonObject scenario;
    private final Path legacyDir;
    private final Map<String, Integer> faultHits = new HashMap<>();
    private final Map<String, JsonObject> results = new LinkedHashMap<>();
    private final Map<String, JsonObject> events = new LinkedHashMap<>();
    private String lastTo = "";
    private String anchor;

    public OfflineMockServer(Path scenarioDir, Path legacyDir) {
        super("http://offline.invalid", "offline", 1);
        this.legacyDir = legacyDir;
        JsonObject s = new JsonObject();
        Path f = scenarioDir.resolve(FILE);
        if (Files.exists(f)) {
            try {
                s = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException e) {
                throw new IllegalStateException("Αποτυχία ανάγνωσης σεναρίου " + f, e);
            }
        }
        scenario = s;
        anchor = s.has("anchor") ? s.get("anchor").getAsString() : "2026-12-01";
    }

    @Override public String getBaseUrl() { return "χωρίς δίκτυο (σενάριο " + FILE + ")"; }

    // ------------------------------------------------------------------ Agency Service

    @Override public String getAgencyRequests(String from, String to) throws MockServerException {
        return getAgencyRequests(from, to, null);
    }

    @Override public String getAgencyRequests(String from, String to, String agency) throws MockServerException {
        String body = window("requests", "createdAt", from, to, agency);
        return fault("agency", to, "{\"from\":\"" + from + "\",\"to\":\"" + to + "\",\"count\":" + count(body) + ",\"requests\":" + body + "}");
    }

    @Override public String postResults(String json) throws MockServerException {
        fault("results", lastTo, "");
        JsonObject in = JsonParser.parseString(json).getAsJsonObject();
        JsonArray unknown = new JsonArray();
        int stored = 0;
        java.util.Set<String> known = new java.util.HashSet<>();
        for (JsonElement r : array("requests")) { String id = str(r.getAsJsonObject(), "requestId"); if (!id.isEmpty()) known.add(id); }
        for (JsonElement e : in.getAsJsonArray("results")) {
            JsonObject r = e.getAsJsonObject();
            String id = r.get("requestId").getAsString();
            if (!known.contains(id)) { unknown.add(id); continue; }
            if ("REJECTED".equals(r.get("status").getAsString()) && (!r.has("reason") || r.get("reason").isJsonNull()))
                throw new MockServerException(422, "{\"detail\":\"reason is required for REJECTED\"}", "422");
            results.put(id, r);
            stored++;
        }
        return "{\"stored\":" + stored + ",\"unknownRequestIds\":" + unknown + ",\"errors\":[]}";
    }

    @Override public String getResults() { return "{\"count\":" + results.size() + ",\"results\":" + toArray(results) + "}"; }

    @Override public String postSalesEvents(String json) throws MockServerException {
        fault("sales", lastTo, "");
        JsonObject in = JsonParser.parseString(json).getAsJsonObject();
        JsonArray dup = new JsonArray(), unknown = new JsonArray();
        int stored = 0;
        for (JsonElement e : in.getAsJsonArray("events")) {
            JsonObject ev = e.getAsJsonObject();
            String id = ev.get("eventId").getAsString();
            if (events.containsKey(id)) { dup.add(id); continue; }
            String sailing = ev.get("sailingId").getAsString();
            if (!sailing.matches("T\\d+-\\d{8}") && !sailing.matches("T-.*-\\d{8}")) { unknown.add(id); continue; }
            events.put(id, ev);
            stored++;
        }
        return "{\"stored\":" + stored + ",\"duplicates\":" + dup + ",\"unknownSailing\":" + unknown + "}";
    }

    @Override public String getSalesEvents() { return "{\"count\":" + events.size() + ",\"events\":" + toArray(events) + "}"; }

    @Override public String getTimetable(String start, String end) { return "{\"count\":0,\"sailings\":[]}"; }

    // ------------------------------------------------------------------ Weather Service

    @Override public String getMeteoBulletins(String from, String to) throws MockServerException {
        String body = window("bulletins", "issued_at", from, to, null);
        return fault("meteo", to, "{\"provider\":\"MeteoSub Pro\",\"query_from\":\"" + from + "\",\"query_to\":\"" + to + "\",\"bulletins\":" + body + "}");
    }

    /** Τα ίδια δελτία σε XML της ΕΜΥ: ελληνικές ετικέτες, χρόνοι «dd/MM/yyyy HH:mm», κενό αντί για null. */
    @Override public String getHnmsDeltia(String apo, String eos) throws MockServerException {
        String from = LocalDateTime.parse(apo, GR).toString() + ":00", to = LocalDateTime.parse(eos, GR).toString() + ":00";
        StringBuilder x = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<deltia apo=\"" + apo + "\" eos=\"" + eos + "\">\n");
        for (JsonElement e : JsonParser.parseString(window("bulletins", "issued_at", from, to, null)).getAsJsonArray()) {
            JsonObject b = e.getAsJsonObject();
            x.append("  <deltio kodikos=\"").append(str(b, "bulletin_id")).append("\" limani=\"").append(str(b, "port_code"))
                    .append("\" ekdosi=\"").append(gr(str(b, "issued_at"))).append("\" eidos=\"")
                    .append("DEPARTURE_BAN".equals(str(b, "kind")) ? "APAGOREYSI_APOPLOY" : "WIND_FORECAST".equals(str(b, "kind")) ? "PROGNOSI_ANEMOY" : str(b, "kind"))
                    .append("\" isxys_apo=\"").append(gr(str(b, "valid_from"))).append("\" isxys_eos=\"").append(gr(str(b, "valid_to")))
                    .append("\" mpofor=\"").append(str(b, "wind_bft")).append("\" antikathista=\"").append(str(b, "supersedes")).append("\"/>\n");
        }
        x.append("</deltia>\n");
        return fault("hnms", to, x.toString());
    }

    // ------------------------------------------------------------------ ομάδα, σενάρια, παλιό πρόγραμμα

    @Override public String getTeam() {
        JsonObject t = new JsonObject();
        t.addProperty("team", "offline");
        t.addProperty("scenario", scenario.has("scenario") ? scenario.get("scenario").getAsString() : "offline-demo");
        t.addProperty("scenarioTitle", scenario.has("title") ? scenario.get("title").getAsString() : "Σενάριο χωρίς δίκτυο");
        t.addProperty("anchor", anchor);
        t.add("suggestedSimulation", scenario.has("suggestedSimulation") ? scenario.get("suggestedSimulation") : JsonParser.parseString("{\"start\":\"" + anchor + "T00:00:00\",\"days\":4}"));
        t.addProperty("requestsResolved", true);
        t.addProperty("resultsSubmitted", results.size());
        return t.toString();
    }

    @Override public String getScenarios() {
        return "{\"scenarios\":[{\"name\":\"" + (scenario.has("scenario") ? scenario.get("scenario").getAsString() : "offline-demo")
                + "\",\"title\":\"" + (scenario.has("title") ? scenario.get("title").getAsString().replace("\"", "'") : "Σενάριο χωρίς δίκτυο") + "\"}]}";
    }

    @Override public String setSession(String scenarioName, String newAnchor) { results.clear(); events.clear(); faultHits.clear(); if (newAnchor != null) anchor = newAnchor; return getTeam(); }

    @Override public String resetRun() { results.clear(); events.clear(); faultHits.clear(); return getTeam(); }

    @Override public String listLegacyExports() {
        return "{\"format\":\"TUCRES v2.3\",\"files\":[]}";
    }

    @Override public String getLegacyExport(String name) throws MockServerException {
        Path p = legacyDir.resolve(name);
        try {
            if (!Files.exists(p)) throw new MockServerException(404, "{\"detail\":\"Not Found\"}", "404");
            return Files.readString(p, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new MockServerException(-1, null, e.getMessage());
        }
    }

    // ------------------------------------------------------------------ βοηθητικά

    /** Οι εγγραφές με χρόνο στο (from, to]. */
    private String window(String collection, String timeField, String from, String to, String agency) {
        LocalDateTime f = LocalDateTime.parse(from), t = LocalDateTime.parse(to);
        if (java.time.Duration.between(f, t).toHours() > 336) throw new IllegalArgumentException("διάστημα πάνω από 14 ημέρες");
        lastTo = to;
        JsonArray out = new JsonArray();
        for (JsonElement e : array(collection)) {
            if (!e.isJsonObject() || !e.getAsJsonObject().has(timeField)) { out.add(e); continue; }   // σκόπιμα άκυρη εγγραφή
            LocalDateTime at = LocalDateTime.parse(e.getAsJsonObject().get(timeField).getAsString());
            if (at.isAfter(f) && !at.isAfter(t) && (agency == null || agency.equals(str(e.getAsJsonObject(), "agencyCode")))) out.add(e);
        }
        return out.toString();
    }

    /** Εφαρμόζει μια σκόπιμη βλάβη του σεναρίου για την κλήση op στην ώρα «to», αν υπάρχει. */
    private String fault(String op, String to, String body) throws MockServerException {
        for (JsonElement e : array("faults")) {
            JsonObject f = e.getAsJsonObject();
            if (!op.equals(str(f, "op")) || !to.startsWith(str(f, "at"))) continue;
            String key = op + "@" + to;
            int times = f.has("times") ? f.get("times").getAsInt() : Integer.MAX_VALUE;
            int hits = faultHits.merge(key, 1, Integer::sum);
            if (hits > times) return body;
            switch (str(f, "kind")) {
                case "timeout" -> throw new MockServerException(-1, null, "HttpTimeoutException");
                case "http500" -> throw new MockServerException(500, "Internal Server Error", "HTTP 500");
                case "http503" -> throw new MockServerException(503, "Service Unavailable", "HTTP 503");
                case "truncated" -> { return body.substring(0, Math.max(1, body.length() / 2)); }
                default -> throw new MockServerException(500, null, "HTTP 500");
            }
        }
        return body;
    }

    private JsonArray array(String name) {
        return scenario.has(name) && scenario.get(name).isJsonArray() ? scenario.getAsJsonArray(name) : new JsonArray();
    }

    private static int count(String arrayJson) { return JsonParser.parseString(arrayJson).getAsJsonArray().size(); }

    private static String toArray(Map<String, JsonObject> m) { JsonArray a = new JsonArray(); m.values().forEach(a::add); return a.toString(); }

    private static String str(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }

    private static String gr(String iso) { return iso.isEmpty() ? "" : LocalDateTime.parse(iso).format(GR); }
}
