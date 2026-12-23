package gr.tuc.tuclines.external.weather;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gr.tuc.plh302.mock.MockServerClient;
import gr.tuc.tuclines.external.mock.FetchWindow;
import gr.tuc.tuclines.external.mock.Resilient;
import gr.tuc.tuclines.model.WeatherBulletin;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** Adapter για τον σημερινό πάροχο, MeteoSub Pro: JSON με ονόματα snake_case και χρόνους ISO (§4.1). */
public class MeteoWeatherAdapter implements WeatherFeed {
    static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final MockServerClient client;
    private final FetchWindow window;
    private final int attempts;
    private final Supplier<Set<String>> knownPorts;

    public MeteoWeatherAdapter(MockServerClient client, FetchWindow window, int attempts, Supplier<Set<String>> knownPorts) {
        this.client = client; this.window = window; this.attempts = attempts; this.knownPorts = knownPorts;
    }

    @Override public String provider() { return "MeteoSub Pro"; }

    @Override public Fetch fetch(LocalDateTime t) {
        LocalDateTime from = window.from(t);
        Fetch f = Resilient.call("Weather Service (MeteoSub Pro)", attempts, () -> parse(client.getMeteoBulletins(ISO.format(from), ISO.format(t))));
        window.succeeded(t);
        return f;
    }

    /** Ελέγχει τη δομή όλης της απάντησης (αλλιώς νέα προσπάθεια) και κάθε δελτίο χωριστά (άκυρο → μόνο αυτό απορρίπτεται). */
    Fetch parse(String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        if (!root.has("bulletins") || !root.get("bulletins").isJsonArray()) throw new IllegalArgumentException("λείπει το 'bulletins'");
        List<WeatherBulletin> ok = new ArrayList<>();
        List<String> bad = new ArrayList<>();
        Set<String> ports = knownPorts.get();
        for (JsonElement e : root.getAsJsonArray("bulletins")) {
            String id = "?";
            try {
                JsonObject b = e.getAsJsonObject();
                id = text(b, "bulletin_id");
                String kind = text(b, "kind");
                Integer bft = b.has("wind_bft") && !b.get("wind_bft").isJsonNull() ? b.get("wind_bft").getAsInt() : null;
                ok.add(BulletinRules.build(id, text(b, "port_code"), LocalDateTime.parse(text(b, "issued_at")),
                        LocalDateTime.parse(text(b, "valid_from")), LocalDateTime.parse(text(b, "valid_to")),
                        switch (kind) {
                            case "DEPARTURE_BAN" -> true;
                            case "WIND_FORECAST" -> false;
                            default -> throw new IllegalArgumentException("άγνωστο είδος " + kind);
                        }, bft, optional(b, "supersedes"), ports, provider()));
            } catch (RuntimeException ex) {
                bad.add("δελτίο " + id + ": " + (ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage()));
            }
        }
        return new Fetch(ok, bad);
    }

    private static String text(JsonObject o, String k) {
        if (!o.has(k) || o.get(k).isJsonNull()) throw new IllegalArgumentException("λείπει το " + k);
        return o.get(k).getAsString();
    }

    private static String optional(JsonObject o, String k) {
        return !o.has(k) || o.get(k).isJsonNull() || o.get(k).getAsString().isBlank() ? null : o.get(k).getAsString();
    }
}
