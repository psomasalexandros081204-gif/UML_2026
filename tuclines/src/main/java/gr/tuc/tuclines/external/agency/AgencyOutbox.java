package gr.tuc.tuclines.external.agency;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gr.tuc.plh302.mock.MockServerClient;
import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.dao.OutboundMessageDao;
import gr.tuc.tuclines.external.RequestRejectedException;
import gr.tuc.tuclines.external.ServiceUnavailableException;
import gr.tuc.tuclines.external.mock.Resilient;
import gr.tuc.tuclines.model.AgencyRequest;
import gr.tuc.tuclines.model.OutboundMessage;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ό,τι στέλνουμε στην Agency Service (§3.3, §3.4): αποτελέσματα αιτημάτων και δηλώσεις πωλήσεων/ακυρώσεων.
 * Κάθε μήνυμα αποθηκεύεται πρώτα ως «προς αποστολή»· το {@link #flush} τα στέλνει στο τέλος του βήματος με
 * την αρχική σειρά. Ό,τι αποτύχει μένει εκκρεμές και ξαναστέλνεται στο επόμενο βήμα (τίποτα δεν χάνεται).
 */
public class AgencyOutbox {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");
    private static final int BATCH = 50;
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final MockServerClient client;
    private final OutboundMessageDao outbox;
    private final IdGenerator ids;
    private final int attempts;

    public AgencyOutbox(MockServerClient client, OutboundMessageDao outbox, IdGenerator ids, int attempts) {
        this.client = client; this.outbox = outbox; this.ids = ids; this.attempts = attempts;
    }

    // ------------------------------------------------------------------ καταχώριση

    /** Ένα αποτέλεσμα ανά αίτημα· νέο αποτέλεσμα για το ίδιο requestId αντικαθιστά το προηγούμενο. */
    public void enqueueResult(AgencyRequest r) {
        JsonObject o = new JsonObject();
        o.addProperty("requestId", r.getId());
        o.addProperty("status", r.getOutcome() == AgencyRequest.Outcome.ACCEPTED ? "ACCEPTED" : "REJECTED");
        o.addProperty("processedAt", ISO.format(r.getProcessedAt()));
        if (r.getResultMessage() != null) o.addProperty("reason", r.getResultMessage());
        if (r.getOutcome() == AgencyRequest.Outcome.ACCEPTED) {
            if (r.getBookingId() != null) o.addProperty("bookingCode", r.getBookingId());
            if (r.getNetAmount() != null) o.addProperty("netAmount", r.getNetAmount());
            if (r.getWalletBalance() != null) o.addProperty("walletBalance", r.getWalletBalance());
            if (!r.getAssignments().isEmpty()) o.add("assignments", GSON.toJsonTree(r.getAssignments()));
        }
        put(OutboundMessage.Kind.RESULT, r.getId(), o.toString(), r.getProcessedAt());
    }

    /** Αποτέλεσμα REJECTED για αίτημα που δεν μετατράπηκε (ελλιπές/άκυρο αλλά με requestId). */
    public void enqueueRejection(String requestId, String reason, LocalDateTime at) {
        JsonObject o = new JsonObject();
        o.addProperty("requestId", requestId);
        o.addProperty("status", "REJECTED");
        o.addProperty("processedAt", ISO.format(at));
        o.addProperty("reason", reason);
        put(OutboundMessage.Kind.RESULT, requestId, o.toString(), at);
    }

    /** Δήλωση πώλησης/ακύρωσης εκτός πρακτορείων (§3.4). Επιστρέφει το eventId. */
    public String enqueueSale(String type, String sailingId, String channel, LocalDateTime at, Map<String, Integer> items) {
        String eventId = ids.nextId("SE");
        JsonObject o = new JsonObject();
        o.addProperty("eventId", eventId);
        o.addProperty("occurredAt", ISO.format(at));
        o.addProperty("type", type);
        o.addProperty("sailingId", sailingId);
        o.addProperty("channel", channel);
        JsonArray arr = new JsonArray();
        items.forEach((cat, q) -> { if (q > 0) { JsonObject i = new JsonObject(); i.addProperty("category", cat); i.addProperty("quantity", q); arr.add(i); } });
        o.add("items", arr);
        put(OutboundMessage.Kind.SALES_EVENT, eventId, o.toString(), at);
        return eventId;
    }

    private void put(OutboundMessage.Kind kind, String key, String json, LocalDateTime at) {
        var existing = outbox.findByKey(kind, key);
        if (existing.isPresent()) { existing.get().replace(json); outbox.save(existing.get()); return; }
        outbox.save(new OutboundMessage(ids.nextId("OUT"), kind, key, json, at));
    }

    public int pending() { return outbox.findPending(OutboundMessage.Kind.RESULT).size() + outbox.findPending(OutboundMessage.Kind.SALES_EVENT).size(); }

    // ------------------------------------------------------------------ αποστολή

    /** Στέλνει όσα εκκρεμούν· επιστρέφει γραμμές για το ημερολόγιο (με «!» μπροστά οι προειδοποιήσεις). */
    public synchronized List<String> flush(LocalDateTime t) {
        List<String> log = new ArrayList<>();
        send(OutboundMessage.Kind.RESULT, "results", "postResults", t, log);
        send(OutboundMessage.Kind.SALES_EVENT, "events", "postSalesEvents", t, log);
        return log;
    }

    private void send(OutboundMessage.Kind kind, String wrapper, String op, LocalDateTime t, List<String> log) {
        List<OutboundMessage> pending = outbox.findPending(kind);
        for (int i = 0; i < pending.size(); i += BATCH) {
            List<OutboundMessage> batch = pending.subList(i, Math.min(pending.size(), i + BATCH));
            if (!sendBatch(kind, wrapper, op, batch, t, log)) {
                return;   // η υπηρεσία δεν απαντά: τα υπόλοιπα περιμένουν το επόμενο βήμα, με την ίδια σειρά
            }
        }
    }

    /** @return false αν η υπηρεσία δεν ήταν διαθέσιμη (τα μηνύματα μένουν εκκρεμή) */
    private boolean sendBatch(OutboundMessage.Kind kind, String wrapper, String op, List<OutboundMessage> batch, LocalDateTime t, List<String> log) {
        JsonArray arr = new JsonArray();
        for (OutboundMessage m : batch) arr.add(JsonParser.parseString(m.getJson()));
        JsonObject body = new JsonObject();
        body.add(wrapper, arr);
        String text = body.toString();
        try {
            JsonObject reply = Resilient.call("Agency Service " + op, attempts, () -> {
                String r = kind == OutboundMessage.Kind.RESULT ? client.postResults(text) : client.postSalesEvents(text);
                JsonObject o = JsonParser.parseString(r).getAsJsonObject();
                if (!o.has("stored")) throw new IllegalArgumentException("απάντηση χωρίς 'stored'");
                return o;
            });
            Map<String, String> problems = problems(reply, kind);
            int ok = 0;
            for (OutboundMessage m : batch) {
                String p = problems.get(m.getKey());
                if (p == null) { m.markSent(t, null); ok++; }
                else if (p.startsWith("duplicate")) { m.markSent(t, "ήδη καταχωρισμένο"); ok++; }
                else { m.markRejected(p); log.add("! " + op + ": " + m.getKey() + " — " + p); }
                outbox.save(m);
            }
            log.add(op + ": στάλθηκαν " + ok + " από " + batch.size());
            return true;
        } catch (RequestRejectedException e) {
            if (batch.size() > 1) {
                // κάποιο μήνυμα είναι άκυρο: στέλνονται ένα-ένα για να βρεθεί ποιο
                for (OutboundMessage m : batch) sendBatch(kind, wrapper, op, List.of(m), t, log);
                return true;
            }
            OutboundMessage m = batch.get(0);
            m.markRejected(e.getMessage());
            outbox.save(m);
            log.add("! " + op + ": " + m.getKey() + " απορρίφθηκε — " + e.getMessage());
            return true;
        } catch (ServiceUnavailableException e) {
            for (OutboundMessage m : batch) { m.markAttemptFailed(e.getMessage()); outbox.save(m); }
            log.add("! " + e.getMessage() + " — " + batch.size() + " μηνύματα θα ξανασταλούν στο επόμενο βήμα");
            return false;
        }
    }

    /** requestId/eventId → πρόβλημα, από τα πεδία unknownRequestIds/errors ή duplicates/unknownSailing της απάντησης. */
    private static Map<String, String> problems(JsonObject reply, OutboundMessage.Kind kind) {
        Map<String, String> out = new LinkedHashMap<>();
        if (kind == OutboundMessage.Kind.RESULT) {
            for (String id : ids(reply.get("unknownRequestIds"))) out.put(id, "άγνωστο requestId για την υπηρεσία");
            if (reply.has("errors") && reply.get("errors").isJsonArray())
                for (JsonElement e : reply.getAsJsonArray("errors")) {
                    if (e.isJsonObject()) {
                        JsonObject o = e.getAsJsonObject();
                        String id = o.has("requestId") ? o.get("requestId").getAsString() : null;
                        if (id != null) out.put(id, "σφάλμα: " + (o.has("error") ? o.get("error").getAsString() : o.toString()));
                    } else if (e.isJsonPrimitive()) out.put(e.getAsString(), "σφάλμα στο αποτέλεσμα");
                }
        } else {
            for (String id : ids(reply.get("duplicates"))) out.put(id, "duplicate");
            for (String id : ids(reply.get("unknownSailing"))) out.put(id, "άγνωστο δρομολόγιο για την υπηρεσία");
        }
        return out;
    }

    private static Set<String> ids(JsonElement e) {
        Set<String> out = new HashSet<>();
        if (e != null && e.isJsonArray())
            for (JsonElement x : e.getAsJsonArray()) {
                if (x.isJsonPrimitive()) out.add(x.getAsString());
                else if (x.isJsonObject()) for (String k : List.of("eventId", "requestId", "id"))
                    if (x.getAsJsonObject().has(k)) { out.add(x.getAsJsonObject().get(k).getAsString()); break; }
            }
        return out;
    }
}
