package gr.tuc.tuclines.controller;

import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.model.SimulationLogEntry;
import gr.tuc.tuclines.simulation.StepReport;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.Screens;
import gr.tuc.tuclines.view.UiKit;
import gr.tuc.tuclines.view.admin.SimulationView;

import javax.swing.SwingWorker;
import javax.swing.Timer;
import java.util.List;

/**
 * Τρέχει τη μηχανή προσομοίωσης σε νήμα παρασκηνίου (SwingWorker), ώστε το GUI να μένει διαθέσιμο
 * (Προδιαγραφή 7). Μετά από κάθε βήμα ενημερώνει, στο νήμα του Swing, ρολόι και οθόνες.
 */
public class SimulationController extends Controller {
    private final SimulationView view;
    private final MainFrame frame;
    private final Runnable afterStep;
    private final Timer autoTimer;
    private SwingWorker<Void, StepReport> running;

    public SimulationController(AppContext ctx, Session session, MainFrame frame, SimulationView view, Runnable afterStep) {
        super(ctx, session, frame);
        this.view = view; this.frame = frame; this.afterStep = afterStep;
        autoTimer = new Timer(2000, e -> { if (running == null) run(1); });

        frame.onShow(Screens.SIMULATION, this::refresh);
        view.onOne(e -> run(1));
        view.onMany(e -> run(view.count()));
        view.onAuto(e -> {
            if (view.autoOn()) { autoTimer.setDelay(view.intervalSeconds() * 1000); autoTimer.start(); nav.status("Αυτόματη εκτέλεση: ένα βήμα κάθε " + view.intervalSeconds() + " δευτ.", false); }
            else { autoTimer.stop(); nav.status("Η αυτόματη εκτέλεση σταμάτησε", false); }
        });
        frame.nav().stepButton().addActionListener(e -> run(1));
    }

    public boolean isRunning() { return running != null; }
    public void stopAuto() { autoTimer.stop(); }

    /** n βήματα στο παρασκήνιο· ένα τρέξιμο τη φορά. */
    public void run(int n) {
        if (running != null) return;
        view.setRunning(true);
        frame.nav().stepButton().setEnabled(false);
        running = new SwingWorker<>() {
            @Override protected Void doInBackground() {
                for (int i = 0; i < n && !isCancelled(); i++) publish(ctx.simulation.step());
                return null;
            }
            @Override protected void process(List<StepReport> reports) {
                StepReport last = reports.get(reports.size() - 1);
                long warnings = reports.stream().filter(StepReport::hasWarnings).count();
                nav.status("Ολοκληρώθηκε το βήμα " + UiKit.dateTime(last.time()) + (warnings > 0 ? " — με προειδοποιήσεις" : ""), warnings > 0);
                afterStep.run();
            }
            @Override protected void done() {
                running = null;
                view.setRunning(false);
                frame.nav().stepButton().setEnabled(true);
                try { get(); } catch (Exception e) {
                    Throwable c = e.getCause() == null ? e : e.getCause();
                    nav.status("Σφάλμα προσομοίωσης: " + c.getMessage(), true);
                    stopAuto();
                }
                afterStep.run();
            }
        };
        running.execute();
    }

    public void refresh() {
        view.setClock("Ώρα προσομοίωσης: " + UiKit.dateTime(now()));
        // Νεότερες ώρες πρώτα· μέσα σε κάθε ώρα τα γεγονότα μένουν με τη σειρά των βημάτων 1→8
        List<SimulationLogEntry> entries = new java.util.ArrayList<>(ctx.simulationLog.latest(400));
        java.util.Map<java.time.LocalDateTime, Integer> order = new java.util.HashMap<>();
        for (int i = 0; i < entries.size(); i++) order.putIfAbsent(entries.get(i).getTime(), i);
        List<Integer> index = new java.util.ArrayList<>();
        for (int i = 0; i < entries.size(); i++) index.add(i);
        index.sort(java.util.Comparator.comparing((Integer i) -> entries.get(i).getTime()).reversed().thenComparing(i -> i));
        List<SimulationLogEntry> sorted = index.stream().map(entries::get).toList();
        entries.clear(); entries.addAll(sorted);
        view.showLog(entries.stream().map(e -> new SimulationView.LogRow(UiKit.shortDateTime(e.getTime()), e.getStep(),
                e.getLevel() == SimulationLogEntry.Level.WARN, e.getMessage())).toList());
    }
}
