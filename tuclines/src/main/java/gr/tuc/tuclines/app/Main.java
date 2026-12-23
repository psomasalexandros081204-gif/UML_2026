package gr.tuc.tuclines.app;

import gr.tuc.tuclines.model.SimulationLogEntry;
import gr.tuc.tuclines.simulation.StepReport;

import java.nio.file.Path;

/**
 * Σημείο εκκίνησης. Χωρίς παραμέτρους ανοίγει το γραφικό περιβάλλον.
 * Παράμετροι:
 *   --reset         επαναφορά των δεδομένων επίδειξης
 *   --console       χωρίς γραφικό περιβάλλον: τυπώνει σύνοψη
 *   --simulate N    χωρίς γραφικό περιβάλλον: τρέχει N ωριαία βήματα και τυπώνει το ημερολόγιο
 */
public class Main {
    public static final Path SEED_DIR = Path.of("data", "seed");
    public static final Path WORK_DIR = Path.of("data", "runtime");
    public static final Path SCENARIO_DIR = Path.of("data", "scenarios");

    public static void main(String[] args) {
        boolean reset = false, console = false;
        int steps = 0;
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--reset")) reset = true;
            if (args[i].equals("--console")) console = true;
            if (args[i].equals("--simulate") && i + 1 < args.length) { steps = Integer.parseInt(args[++i]); console = true; }
        }
        AppContext.prepareWorkingDir(SEED_DIR, WORK_DIR, reset);
        var config = gr.tuc.tuclines.external.mock.ServicesConfig.load(Path.of("."));
        AppContext ctx = new AppContext(WORK_DIR, SCENARIO_DIR, config);
        ctx.setSeedDir(SEED_DIR);

        if (!console && !java.awt.GraphicsEnvironment.isHeadless()) {
            javax.swing.SwingUtilities.invokeLater(() -> {
                gr.tuc.tuclines.view.UiKit.install();
                new gr.tuc.tuclines.controller.AppController(ctx).start();
            });
            return;
        }

        out("TUC Lines - δεδομένα από " + WORK_DIR.toAbsolutePath());
        out("Ώρα προσομοίωσης: " + ctx.clock.now());
        out("Υπηρεσίες: " + (ctx.servicesConfig.simulated() ? "τοπικό σενάριο (χωρίς δίκτυο)" : "διακομιστής " + ctx.serviceClient.getBaseUrl())
                + " · καιρός: " + ctx.weatherFeed.provider());
        out(String.format("Λιμάνια: %d | Πλοία: %d | Πρότυπα: %d | Αναχωρήσεις: %d",
                ctx.ports.count(), ctx.vessels.count(), ctx.templates.count(), ctx.sailings.count()));
        out(String.format("Πελάτες: %d | Διαχειριστές: %d | Πρακτορεία: %d | Κρατήσεις: %d",
                ctx.customers.count(), ctx.administrators.count(), ctx.agencies.count(), ctx.bookings.count()));
        ctx.policies.describeActive().forEach(p -> out("Πολιτική - " + p));

        for (int i = 0; i < steps; i++) {
            StepReport r = ctx.simulation.step();
            for (SimulationLogEntry e : r.entries()) out(e.toString());
        }
        if (steps > 0) out("Η προσομοίωση σταμάτησε στις " + ctx.clock.now() + " (τα δεδομένα αποθηκεύτηκαν).");
    }

    /**
     * Η κονσόλα των Windows (κωδικοσελίδα 737) έχει ελληνικά αλλά όχι μερικά σύμβολα.
     * Αντικαθίστανται μόνο στην εκτύπωση· τα δεδομένα μένουν ως έχουν.
     */
    private static void out(String s) {
        System.out.println(s.replace("—", "-").replace("→", "->").replace("′", "'")
                .replace("·", "|").replace("€", "EUR").replace("…", "..."));
    }
}
