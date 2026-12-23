package gr.tuc.tuclines.external.payment;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import gr.tuc.tuclines.external.sim.ScenarioFiles;

import java.nio.file.Path;
import java.time.LocalDateTime;

/** Φορτώνει το data/scenarios/payments.json: κάρτες που απορρίπτονται, ώρες εκτός λειτουργίας. */
public final class PaymentScenario {
    private PaymentScenario() { }

    public static void apply(Path scenarioDir, SimulatedCardProvider card, SimulatedIrisProvider iris) {
        JsonElement root = ScenarioFiles.read(scenarioDir, "payments.json");
        if (root == null) return;
        JsonObject o = root.getAsJsonObject();
        if (o.has("declinedCardTokens")) o.getAsJsonArray("declinedCardTokens").forEach(e -> card.declineToken(e.getAsString()));
        if (o.has("rejectedIrisMobiles")) o.getAsJsonArray("rejectedIrisMobiles").forEach(e -> iris.rejectMobile(e.getAsString()));
        if (o.has("cardOfflineHours")) o.getAsJsonArray("cardOfflineHours").forEach(e -> card.offlineAt(LocalDateTime.parse(e.getAsString())));
        if (o.has("irisOfflineHours")) o.getAsJsonArray("irisOfflineHours").forEach(e -> iris.offlineAt(LocalDateTime.parse(e.getAsString())));
    }
}
