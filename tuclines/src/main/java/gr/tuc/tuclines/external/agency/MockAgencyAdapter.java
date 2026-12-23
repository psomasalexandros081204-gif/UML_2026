package gr.tuc.tuclines.external.agency;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gr.tuc.plh302.mock.MockServerClient;
import gr.tuc.tuclines.external.mock.AgencyCodes;
import gr.tuc.tuclines.external.mock.FetchWindow;
import gr.tuc.tuclines.external.mock.Resilient;
import gr.tuc.tuclines.model.AccommodationLine;
import gr.tuc.tuclines.model.AgencyRequest;
import gr.tuc.tuclines.model.AgencyRequestType;
import gr.tuc.tuclines.model.IssuedPassenger;
import gr.tuc.tuclines.model.IssuedVehicle;
import gr.tuc.tuclines.model.VehicleLine;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter: αιτήματα της Agency Service του μαθήματος (JSON, camelCase, §3.2) → AgencyRequest.
 * Η απάντηση ελέγχεται ολόκληρη μέσα στην επανάληψη· κάθε αίτημα μετατρέπεται χωριστά, ώστε ένα άκυρο
 * αίτημα να απορρίπτεται μόνο του.
 */
public class MockAgencyAdapter implements AgencyFeed {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final MockServerClient client;
    private final FetchWindow window;
    private final int attempts;

    public MockAgencyAdapter(MockServerClient client, FetchWindow window, int attempts) {
        this.client = client; this.window = window; this.attempts = attempts;
    }

    @Override public AgencyBatch requestsFor(LocalDateTime t) {
        LocalDateTime from = window.from(t);
        AgencyBatch b = Resilient.call("Agency Service", attempts, () -> parsePage(client.getAgencyRequests(ISO.format(from), ISO.format(t))));
        window.succeeded(t);
        return b;
    }

    public static AgencyBatch parsePage(String body) {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        if (!root.has("requests") || !root.get("requests").isJsonArray()) throw new IllegalArgumentException("λείπει το 'requests'");
        List<AgencyRequest> ok = new ArrayList<>();
        Map<String, String> invalid = new LinkedHashMap<>();
        List<String> malformed = new ArrayList<>();
        for (JsonElement e : root.getAsJsonArray("requests")) {
            String id = e.isJsonObject() && e.getAsJsonObject().has("requestId") && !e.getAsJsonObject().get("requestId").isJsonNull()
                    ? e.getAsJsonObject().get("requestId").getAsString() : null;
            try {
                ok.add(parse(e.getAsJsonObject()));
            } catch (RuntimeException ex) {
                String why = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
                if (id == null || id.isBlank()) malformed.add("Αίτημα πρακτορείου χωρίς requestId: " + why + " — " + abbreviate(e.toString()));
                else invalid.put(id, "Άκυρο αίτημα: " + why);
            }
        }
        return new AgencyBatch(ok, invalid, malformed);
    }

    static AgencyRequest parse(JsonObject m) {
        String id = text(m, "requestId");
        AgencyRequestType type = switch (text(m, "type")) {
            case "RESERVE" -> AgencyRequestType.RESERVE;
            case "ISSUE" -> AgencyRequestType.ISSUE;
            case "CANCEL" -> AgencyRequestType.CANCEL;
            case "SETTLEMENT" -> AgencyRequestType.SETTLEMENT;
            default -> throw new IllegalArgumentException("άγνωστο είδος " + m.get("type"));
        };
        AgencyRequest r = new AgencyRequest(id, text(m, "agencyCode"), type, LocalDateTime.parse(text(m, "createdAt")));
        switch (type) {
            case RESERVE -> {
                r.setAgencyRef(text(m, "agencyRef"));
                JsonObject sailing = m.has("sailing") && m.get("sailing").isJsonObject() ? m.getAsJsonObject("sailing") : null;
                if (sailing == null) throw new IllegalArgumentException("λείπει το sailing");
                r.setSailingId(optional(sailing, "sailingId"));   // null: δρομολόγιο εκτός προγράμματος → απόρριψη στην επεξεργασία
                JsonArray acc = array(m, "accommodations");
                if (acc.isEmpty()) throw new IllegalArgumentException("χωρίς θέσεις");
                for (JsonElement a : acc) {
                    JsonObject o = a.getAsJsonObject();
                    String cat = AgencyCodes.accommodation(text(o, "category")).code();
                    int q = positive(o, "quantity");
                    Integer occ = o.has("occupantsPerCabin") && !o.get("occupantsPerCabin").isJsonNull() ? o.get("occupantsPerCabin").getAsInt() : null;
                    r.getAccommodations().add(new AccommodationLine(cat, q, occ));
                }
                if (m.has("vehicles") && m.get("vehicles").isJsonArray())
                    for (JsonElement v : m.getAsJsonArray("vehicles"))
                        r.getVehicleLines().add(new VehicleLine(AgencyCodes.vehicle(text(v.getAsJsonObject(), "category")), positive(v.getAsJsonObject(), "quantity")));
                if (m.has("infantsWithoutSeat") && !m.get("infantsWithoutSeat").isJsonNull()) {
                    int n = m.get("infantsWithoutSeat").getAsInt();
                    if (n < 0) throw new IllegalArgumentException("αρνητικό infantsWithoutSeat");
                    r.setInfantsWithoutSeat(n);
                }
            }
            case ISSUE -> {
                r.setAgencyRef(text(m, "agencyRef"));
                for (JsonElement p : array(m, "passengers")) {
                    JsonObject o = p.getAsJsonObject();
                    r.getIssuedPassengers().add(new IssuedPassenger(o.get("index").getAsInt(), text(o, "firstName"), text(o, "lastName"),
                            o.has("birthDate") && !o.get("birthDate").isJsonNull() ? LocalDate.parse(o.get("birthDate").getAsString()) : null,
                            AgencyCodes.discount(optional(o, "discountCategory")),
                            o.has("accommodationIndex") && !o.get("accommodationIndex").isJsonNull() ? o.get("accommodationIndex").getAsInt() : null,
                            o.has("cabinNo") && !o.get("cabinNo").isJsonNull() ? o.get("cabinNo").getAsInt() : null));
                }
                if (r.getIssuedPassengers().isEmpty()) throw new IllegalArgumentException("χωρίς επιβάτες");
                if (m.has("vehicles") && m.get("vehicles").isJsonArray())
                    for (JsonElement v : m.getAsJsonArray("vehicles")) {
                        JsonObject o = v.getAsJsonObject();
                        r.getIssuedVehicles().add(new IssuedVehicle(o.get("index").getAsInt(), AgencyCodes.vehicle(text(o, "category")),
                                text(o, "plateNumber"), o.has("driverIndex") && !o.get("driverIndex").isJsonNull() ? o.get("driverIndex").getAsInt() : null));
                    }
            }
            case CANCEL -> {
                r.setAgencyRef(text(m, "agencyRef"));
                if (m.has("passengerIndexes") && m.get("passengerIndexes").isJsonArray())
                    m.getAsJsonArray("passengerIndexes").forEach(x -> r.getPassengerIndexes().add(x.getAsInt()));
                if (m.has("vehicleIndexes") && m.get("vehicleIndexes").isJsonArray())
                    m.getAsJsonArray("vehicleIndexes").forEach(x -> r.getVehicleIndexes().add(x.getAsInt()));
            }
            case SETTLEMENT -> {
                BigDecimal amount = m.has("amount") && !m.get("amount").isJsonNull() ? m.get("amount").getAsBigDecimal() : null;
                if (amount == null || amount.signum() <= 0) throw new IllegalArgumentException("μη θετικό ποσό εξόφλησης");
                if (m.has("currency") && !"EUR".equalsIgnoreCase(m.get("currency").getAsString()))
                    throw new IllegalArgumentException("νόμισμα " + m.get("currency").getAsString() + " — δεκτό μόνο EUR");
                r.setAmount(amount);
                r.setPaymentReference(optional(m, "paymentReference"));
            }
        }
        return r;
    }

    private static String text(JsonObject o, String k) {
        if (!o.has(k) || o.get(k).isJsonNull() || o.get(k).getAsString().isBlank()) throw new IllegalArgumentException("λείπει το " + k);
        return o.get(k).getAsString();
    }
    private static String optional(JsonObject o, String k) {
        return !o.has(k) || o.get(k).isJsonNull() || o.get(k).getAsString().isBlank() ? null : o.get(k).getAsString();
    }
    private static JsonArray array(JsonObject o, String k) {
        if (!o.has(k) || !o.get(k).isJsonArray()) throw new IllegalArgumentException("λείπει το " + k);
        return o.getAsJsonArray(k);
    }
    private static int positive(JsonObject o, String k) {
        if (!o.has(k) || o.get(k).isJsonNull()) throw new IllegalArgumentException("λείπει το " + k);
        int v = o.get(k).getAsInt();
        if (v <= 0) throw new IllegalArgumentException(k + " ≤ 0");
        return v;
    }
    private static String abbreviate(String s) { return s.length() > 100 ? s.substring(0, 100) + "…" : s; }
}
