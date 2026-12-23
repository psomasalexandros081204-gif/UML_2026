package gr.tuc.tuclines.simulation;

import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.dao.SimulationLogDao;
import gr.tuc.tuclines.event.EventBus;
import gr.tuc.tuclines.event.StepCompleted;
import gr.tuc.tuclines.external.ServiceUnavailableException;
import gr.tuc.tuclines.external.agency.AgencyBatch;
import gr.tuc.tuclines.external.agency.AgencyFeed;
import gr.tuc.tuclines.external.agency.AgencyOutbox;
import gr.tuc.tuclines.external.weather.WeatherFeed;
import gr.tuc.tuclines.model.AgencyRequest;
import gr.tuc.tuclines.model.AgencyRequestType;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.SimulationLogEntry;
import gr.tuc.tuclines.model.TxStatus;
import gr.tuc.tuclines.service.Text;
import gr.tuc.tuclines.service.AgencyRequestProcessor;
import gr.tuc.tuclines.service.BookingService;
import gr.tuc.tuclines.service.RefundService;
import gr.tuc.tuclines.service.SailingLifecycleService;
import gr.tuc.tuclines.service.WeatherEvaluationService;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Ωριαία προσομοίωση (FR-16, §8.4.3, workflow των υπηρεσιών του μαθήματος). Κάθε step() εκτελεί τα 8 βήματα
 * με ΣΤΑΘΕΡΗ σειρά, άρα ίδιες είσοδοι δίνουν ίδια αποτελέσματα (NFR-06), σε τρεις φάσεις:
 * <ol>
 *   <li>ΛΗΨΗ (δίκτυο, χωρίς κλείδωμα δεδομένων): 1 δελτία καιρού και αιτήματα πρακτορείων του διαστήματος (last, t]·</li>
 *   <li>ΤΟΠΙΚΗ ΕΠΕΞΕΡΓΑΣΙΑ: 2 επικύρωση · 3 καιρός · 4 λήξη κρατήσεων · 5 αιτήματα πρακτορείων ·
 *       6 μεταβάσεις χρόνου · 7 επιστροφές·</li>
 *   <li>ΑΠΟΣΤΟΛΗ (δίκτυο): 8 αποθήκευση, αποτελέσματα και δηλώσεις πωλήσεων προς την Agency Service.</li>
 * </ol>
 * Τρέχει σε νήμα παρασκηνίου (SwingWorker)· ο χρήστης δεν περιμένει ποτέ τον διακομιστή.
 */
public class SimulationEngine {
    private final SimulationClock clock;
    private final WeatherFeed weather;
    private final AgencyFeed agencies;
    private final AgencyOutbox outbox;
    private final WeatherEvaluationService weatherEvaluation;
    private final BookingService bookings;
    private final AgencyRequestProcessor agencyProcessor;
    private final SailingLifecycleService lifecycle;
    private final RefundService refunds;
    private final SimulationLogDao logDao;
    private final IdGenerator ids;
    private final EventBus bus;
    private final Runnable persist;

    public SimulationEngine(SimulationClock clock, WeatherFeed weather, AgencyFeed agencies, AgencyOutbox outbox,
                            WeatherEvaluationService weatherEvaluation, BookingService bookings,
                            AgencyRequestProcessor agencyProcessor, SailingLifecycleService lifecycle, RefundService refunds,
                            SimulationLogDao logDao, IdGenerator ids, EventBus bus, Runnable persist) {
        this.clock = clock; this.weather = weather; this.agencies = agencies; this.outbox = outbox; this.weatherEvaluation = weatherEvaluation;
        this.bookings = bookings; this.agencyProcessor = agencyProcessor; this.lifecycle = lifecycle; this.refunds = refunds;
        this.logDao = logDao; this.ids = ids; this.bus = bus; this.persist = persist;
    }

    public String weatherProvider() { return weather.provider(); }

    /**
     * Ένα βήμα: το ρολόι προχωρά μία ώρα και επεξεργάζεται η νέα ώρα. Έτσι η ώρα που βλέπει ο χρήστης
     * είναι πάντα η τελευταία ώρα που έχει επεξεργαστεί — οι ενέργειές του γίνονται σε ενημερωμένο κόσμο.
     */
    public synchronized StepReport step() {
        LocalDateTime t = clock.advanceOneHour();
        List<SimulationLogEntry> log = new ArrayList<>();

        // ---- ΛΗΨΗ. 1. Μια υπηρεσία που δεν απαντά δεν σταματά την προσομοίωση· το διάστημα ζητείται ξανά στο επόμενο βήμα
        WeatherFeed.Fetch fetched = null;
        try {
            fetched = weather.fetch(t);
            if (!fetched.bulletins().isEmpty())
                info(log, t, 1, "Weather Service (" + weather.provider() + "): " + Text.count(fetched.bulletins().size(), "νέο δελτίο", "νέα δελτία"));
        } catch (ServiceUnavailableException e) {
            warn(log, t, 1, e.getMessage() + " — ισχύουν τα τελευταία γνωστά δελτία, χωρίς επιβεβαίωση καιρού σε αυτό το βήμα");
        }
        AgencyBatch batch = AgencyBatch.empty();
        try {
            batch = agencies.requestsFor(t);
            int n = batch.requests().size() + batch.invalid().size() + batch.malformed().size();
            if (n > 0) info(log, t, 1, "Agency Service: " + Text.count(n, "νέο αίτημα", "νέα αιτήματα"));
        } catch (ServiceUnavailableException e) {
            warn(log, t, 1, e.getMessage() + " — τα αιτήματα θα παραληφθούν στο επόμενο βήμα");
        }

        // ---- ΤΟΠΙΚΗ ΕΠΕΞΕΡΓΑΣΙΑ
        // 2. Επικύρωση: άκυρα δελτία/αιτήματα απορρίπτονται ένα-ένα· τα αιτήματα με requestId παίρνουν αποτέλεσμα REJECTED
        if (fetched != null) for (String bad : fetched.rejected()) warn(log, t, 2, "Απορρίφθηκε " + bad);
        for (String bad : batch.malformed()) warn(log, t, 2, bad);
        for (var e : batch.invalid().entrySet()) {
            if (agencyProcessor.recordInvalid(e.getKey(), e.getValue(), t)) {
                outbox.enqueueRejection(e.getKey(), e.getValue(), t);
                warn(log, t, 2, "Απορρίφθηκε " + e.getKey() + " — " + e.getValue());
            }
        }

        // 3. Καιρός (ΚΠ-ΚΑΙ-1, ΚΠ-ΚΑΙ-2)
        List<String> weatherLog = new ArrayList<>();
        Set<String> cleared = weatherEvaluation.evaluate(t, fetched == null ? null : fetched.bulletins(), weatherLog);
        weatherLog.forEach(m -> info(log, t, 3, m));

        // 4. Λήξη προσωρινών κρατήσεων — ΠΡΙΝ από τα αιτήματα πρακτορείων (§2.2). Εξαιρούνται οι δεσμεύσεις
        //    για τις οποίες στην ίδια παρτίδα έφτασε ISSUE έως και την προθεσμία τους (ΚΠ-ΧΩΡ-3)
        Map<String, LocalDateTime> issueAt = new HashMap<>();
        for (AgencyRequest r : batch.requests())
            if (r.getType() == AgencyRequestType.ISSUE && r.getAgencyRef() != null && r.getTimestamp() != null)
                issueAt.merge(r.getAgencyId() + "/" + r.getAgencyRef(), r.getTimestamp(), (a, b) -> a.isBefore(b) ? a : b);
        Predicate<Booking> issuedInTime = b -> {
            LocalDateTime at = b.getAgencyId() == null ? null : issueAt.get(b.getAgencyId() + "/" + b.getAgencyRef());
            return at != null && b.acceptsRequestAt(at);
        };
        for (Booking b : bookings.expireHolds(t, issuedInTime)) info(log, t, 4, "Έληξε η κράτηση " + b.getId() + " — οι θέσεις αποδεσμεύτηκαν");

        // 5. Αιτήματα πρακτορείων, με την ενεργή πολιτική προτεραιότητας· κάθε αίτημα → ακριβώς ένα αποτέλεσμα
        AgencyRequestProcessor.Outcome outcome = agencyProcessor.process(batch.requests(), t);
        for (AgencyRequest r : outcome.processed()) {
            String m = r.getAgencyId() + " " + r.getType().label() + " [" + r.getId() + "]: " + r.getResultMessage();
            if (r.getOutcome() == AgencyRequest.Outcome.REJECTED) warn(log, t, 5, "Απορρίφθηκε — " + m); else info(log, t, 5, m);
            outbox.enqueueResult(r);
        }
        for (String dup : outcome.duplicates()) info(log, t, 5, "Αγνοήθηκε το αίτημα " + dup + " — έχει ήδη επεξεργαστεί");
        // Αν το ISSUE που κράτησε μια δέσμευση απέτυχε για άλλο λόγο (π.χ. πιστωτικό όριο), η δέσμευση λήγει τώρα
        for (Booking b : bookings.expireHolds(t)) info(log, t, 5, "Έληξε η κράτηση " + b.getId() + " — οι θέσεις αποδεσμεύτηκαν");

        // 6. Μεταβάσεις χρόνου: check-in, αναχώρηση, ολοκλήρωση
        lifecycle.advance(t, cleared).forEach(m -> info(log, t, 6, m));

        // 7. Επιστροφές χρημάτων (νέες και αποτυχημένες από προηγούμενα βήματα)
        for (FinancialTransaction tx : refunds.processPending(t)) {
            String m = tx.getType().label() + " " + Text.eur(tx.getAmount()) + " για " + tx.getBookingId();
            if (tx.getStatus() == TxStatus.SUCCESS) info(log, t, 7, "Επιστροφή: " + m);
            else warn(log, t, 7, "Αποτυχία επιστροφής: " + m + " — " + tx.getMessage() + " (νέα προσπάθεια στο επόμενο βήμα)");
        }

        // ---- ΑΠΟΣΤΟΛΗ. 8. Πρώτα αποθήκευση (τίποτα δεν χάνεται αν κοπεί η σύνδεση), μετά αποστολή, μετά ξανά αποθήκευση
        persist.run();
        for (String line : outbox.flush(t)) {
            if (line.startsWith("! ")) warn(log, t, 8, line.substring(2)); else info(log, t, 8, line);
        }
        log.forEach(logDao::save);
        persist.run();
        bus.publish(new StepCompleted(t, log.size(), t));
        return new StepReport(t, log);
    }

    /** Τρέχει βήματα μέχρι να επεξεργαστεί και η ώρα until. */
    public List<StepReport> runUntil(LocalDateTime until) {
        List<StepReport> out = new ArrayList<>();
        while (clock.now().isBefore(until)) out.add(step());
        return out;
    }

    private void info(List<SimulationLogEntry> log, LocalDateTime t, int step, String m) {
        log.add(new SimulationLogEntry(ids.nextId("LOG"), t, step, SimulationLogEntry.Level.INFO, m));
    }
    private void warn(List<SimulationLogEntry> log, LocalDateTime t, int step, String m) {
        log.add(new SimulationLogEntry(ids.nextId("LOG"), t, step, SimulationLogEntry.Level.WARN, m));
    }
}
