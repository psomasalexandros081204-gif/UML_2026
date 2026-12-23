package gr.tuc.tuclines.controller;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.external.ServiceUnavailableException;
import gr.tuc.tuclines.external.mock.Resilient;
import gr.tuc.tuclines.model.OutboundMessage;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.Screens;
import gr.tuc.tuclines.view.UiKit;
import gr.tuc.tuclines.view.admin.AdminServicesView;

import javax.swing.SwingWorker;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Οθόνη «Υπηρεσίες» του διαχειριστή. Κάθε κλήση προς τον διακομιστή γίνεται σε νήμα παρασκηνίου (SwingWorker),
 * ώστε ο χρήστης να μην περιμένει ποτέ την υπηρεσία· τα αποτελέσματα εμφανίζονται στο νήμα του Swing.
 */
public class ServicesController extends Controller {
    private final AdminServicesView view;
    private final Runnable afterChange;
    private final BooleanSupplier simulationRunning;
    private String currentScenario, currentAnchor;

    public ServicesController(AppContext ctx, Session session, MainFrame frame, AdminServicesView view, Runnable afterChange,
                              BooleanSupplier simulationRunning) {
        super(ctx, session, frame);
        this.view = view; this.afterChange = afterChange; this.simulationRunning = simulationRunning;
        frame.onShow(Screens.ADMIN_SERVICES, () -> { refreshLocal(); if (currentScenario == null) refreshTeam(); });
        view.onApplyProvider(e -> attempt(view, () -> {
            String key = view.selectedProvider();
            ctx.weatherFeed.select(key);
            ctx.save();
            refreshLocal();
            view.showSuccess("Πάροχος καιρού: " + ctx.weatherFeed.provider() + " — ισχύει από το επόμενο βήμα");
        }));
        view.onFlush(e -> background("Αποστολή μηνυμάτων", () -> ctx.agencyOutbox.flush(now()), log -> {
            ctx.save();
            refreshLocal();
            boolean warn = log.stream().anyMatch(l -> l.startsWith("! "));
            String text = String.join(" · ", log.stream().map(l -> l.startsWith("! ") ? l.substring(2) : l).toList());
            if (warn) view.showError(text); else view.showSuccess(text.isEmpty() ? "Δεν υπήρχε τίποτα για αποστολή" : text);
        }));
        view.onRefreshTeam(e -> refreshTeam());
        view.onChangeScenario(e -> changeScenario());
        view.onNewRun(e -> newRun());
    }

    private void refreshLocal() {
        String modeText = ctx.servicesConfig.simulated()
                ? "Τοπικό σενάριο, χωρίς δίκτυο"
                : "Διακομιστής του μαθήματος · " + ctx.serviceClient.getBaseUrl();
        LocalDateTime w = ctx.weatherWindow.last(), a = ctx.agencyWindow.last();
        String windows = "καιρός " + (w == null ? "—" : UiKit.shortDateTime(w)) + " · αιτήματα " + (a == null ? "—" : UiKit.shortDateTime(a));
        view.showConnection(modeText, ctx.weatherFeed.choices(), ctx.weatherFeed.activeKey(), windows, ctx.agencyOutbox.pending());
        List<OutboundMessage> all = new ArrayList<>(ctx.outbound.findAll());
        all.sort(Comparator.comparing(OutboundMessage::getId).reversed());
        List<AdminServicesView.OutRow> rows = new ArrayList<>();
        for (OutboundMessage m : all.stream().limit(200).toList())
            rows.add(new AdminServicesView.OutRow(m.getId(), m.getKind() == OutboundMessage.Kind.RESULT ? "Αποτέλεσμα" : "Δήλωση πώλησης", m.getKey(),
                    switch (m.getState()) { case PENDING -> "Εκκρεμεί"; case SENT -> "Στάλθηκε"; case FAILED -> "Απορρίφθηκε"; },
                    m.getAttempts(), m.getLastError() == null ? (m.getSentAt() == null ? "" : "στάλθηκε " + UiKit.shortDateTime(m.getSentAt())) : m.getLastError()));
        view.showOutbox(rows);
    }

    private void refreshTeam() {
        background("Στοιχεία σεναρίου", () -> call(() -> ctx.serviceClient.getTeam()), this::showTeam);
    }

    private void showTeam(String json) {
        JsonObject t = JsonParser.parseString(json).getAsJsonObject();
        currentScenario = str(t, "scenario");
        currentAnchor = str(t, "anchor");
        StringBuilder b = new StringBuilder();
        b.append("Ομάδα: ").append(str(t, "team")).append('\n');
        b.append("Σενάριο: ").append(currentScenario).append(t.has("scenarioTitle") ? " — " + str(t, "scenarioTitle") : "").append('\n');
        b.append("Ημέρα D+0: ").append(currentAnchor).append('\n');
        LocalDateTime start = start(t);
        if (start != null) {
            int days = t.getAsJsonObject("suggestedSimulation").has("days") ? t.getAsJsonObject("suggestedSimulation").get("days").getAsInt() : 0;
            b.append("Προτεινόμενη προσομοίωση: από ").append(UiKit.dateTime(start)).append(days > 0 ? " για " + days + " ημέρες (έως " + UiKit.dateTime(start.plusDays(days)) + ")" : "").append('\n');
        }
        if (t.has("resultsSubmitted")) b.append("Αποτελέσματα που έχει λάβει η υπηρεσία: ").append(str(t, "resultsSubmitted")).append('\n');
        b.append("\nΤοπική ώρα προσομοίωσης: ").append(UiKit.dateTime(now()));
        if (start != null && now().isBefore(start.minusHours(1)))
            b.append("\nΗ προσομοίωση είναι πριν από την αρχή του σεναρίου· με «Νέα εκτέλεση» ξεκινά από το D+0.");
        view.showTeam(b.toString());
    }

    private void changeScenario() {
        if (refuseWhileRunning()) return;
        background("Διαθέσιμα σενάρια", () -> call(() -> ctx.serviceClient.getScenarios()), json -> {
            List<String> names = new ArrayList<>();
            JsonElement root = JsonParser.parseString(json);
            JsonElement list = root.isJsonObject() && root.getAsJsonObject().has("scenarios") ? root.getAsJsonObject().get("scenarios") : root;
            if (list.isJsonArray()) for (JsonElement e : list.getAsJsonArray())
                names.add(e.isJsonObject() ? str(e.getAsJsonObject(), e.getAsJsonObject().has("name") ? "name" : "scenario") : e.getAsString());
            if (names.isEmpty()) { view.showError("Η υπηρεσία δεν επέστρεψε σενάρια"); return; }
            AdminServicesView.SessionChoice c = view.askSession(names, currentScenario, currentAnchor);
            if (c == null) return;
            if (!UiKit.confirm(view, "Η αλλαγή σεναρίου καθαρίζει την εκτέλεση στην υπηρεσία και επαναφέρει τα τοπικά δεδομένα στα δεδομένα επίδειξης. Συνέχεια;")) return;
            background("Αλλαγή σεναρίου", () -> {
                String team = call(() -> ctx.serviceClient.setSession(c.scenario(), c.anchor().isEmpty() ? null : c.anchor()));
                return restart(team);
            }, this::restarted);
        });
    }

    private void newRun() {
        if (refuseWhileRunning()) return;
        if (!UiKit.confirm(view, "Νέα εκτέλεση: καθαρίζονται τα αιτήματα, τα αποτελέσματα και οι δηλώσεις στην υπηρεσία, και τα τοπικά δεδομένα "
                + "επανέρχονται στα δεδομένα επίδειξης με ώρα την αρχή του σεναρίου. Συνέχεια;")) return;
        background("Νέα εκτέλεση", () -> restart(call(() -> ctx.serviceClient.resetRun())), this::restarted);
    }

    /** Τοπική επαναφορά με αρχή την ημέρα D+0 του σεναρίου που επέστρεψε η υπηρεσία (σε νήμα παρασκηνίου). */
    private String[] restart(String teamJson) {
        JsonObject t = JsonParser.parseString(teamJson).getAsJsonObject();
        LocalDateTime start = start(t);
        if (start == null) start = LocalDateTime.parse(str(t, "anchor") + "T00:00:00");
        int completed = ctx.newRun(start);
        return new String[] {teamJson, "Νέα εκτέλεση από " + UiKit.dateTime(start) + (completed > 0 ? " · " + completed + " προηγούμενα δρομολόγια σημειώθηκαν ολοκληρωμένα" : "")};
    }

    private void restarted(String[] r) {
        showTeam(r[0]);
        refreshLocal();
        afterChange.run();
        view.showSuccess(r[1]);
    }

    private boolean refuseWhileRunning() {
        if (!simulationRunning.getAsBoolean()) return false;
        view.showError("Η προσομοίωση τρέχει· σταματήστε την αυτόματη εκτέλεση πρώτα");
        return true;
    }

    // ------------------------------------------------------------------ βοηθητικά

    private String call(Resilient.Call<String> c) {
        return Resilient.call("Υπηρεσία", ctx.servicesConfig.maxAttempts(), () -> {
            String body = c.run();
            JsonParser.parseString(body);   // κομμένη απάντηση → νέα προσπάθεια
            return body;
        });
    }

    private <T> void background(String what, Callable<T> work, Consumer<T> onDone) {
        view.setBusy(true);
        view.showInfo(what + "…");
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return work.call(); }
            @Override protected void done() {
                view.setBusy(false);
                try {
                    T result = get();
                    view.clearMessage();
                    onDone.accept(result);
                } catch (Exception e) {
                    Throwable c = e.getCause() == null ? e : e.getCause();
                    view.showError(what + ": " + (c instanceof ServiceUnavailableException || c instanceof gr.tuc.tuclines.service.BusinessException
                            ? c.getMessage() : c.getClass().getSimpleName() + " " + c.getMessage()));
                }
            }
        }.execute();
    }

    private static LocalDateTime start(JsonObject t) {
        if (!t.has("suggestedSimulation") || !t.get("suggestedSimulation").isJsonObject()) return null;
        JsonObject s = t.getAsJsonObject("suggestedSimulation");
        return s.has("start") ? LocalDateTime.parse(s.get("start").getAsString()) : null;
    }

    private static String str(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : ""; }
}
