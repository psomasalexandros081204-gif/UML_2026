package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.SailingDao;
import gr.tuc.tuclines.dao.WeatherBulletinDao;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;
import gr.tuc.tuclines.model.WeatherBulletin;
import gr.tuc.tuclines.policy.PolicyRegistry;
import gr.tuc.tuclines.policy.WeatherDecision;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Βήμα 3 της προσομοίωσης: εφαρμογή ΚΠ-ΚΑΙ-1 (μέσω της ενεργής WeatherDecisionPolicy) και ΚΠ-ΚΑΙ-2.
 * Επιστρέφει τα δρομολόγια που μπορούν να αναχωρήσουν σε αυτό το βήμα.
 */
public class WeatherEvaluationService {
    /** Ορίζοντας: απαγορευτικά που επηρεάζουν αναχωρήσεις έως τόσες ώρες μπροστά αξιολογούνται από τώρα. */
    public static final int HORIZON_HOURS = 24;
    /** ΚΠ-ΚΑΙ-2: πέρα από τόσες ώρες χωρίς επιβεβαίωση μετά την προγραμματισμένη αναχώρηση → ακύρωση. */
    public static final int UNCONFIRMED_LIMIT_HOURS = 3;

    private final SailingDao sailings;
    private final WeatherBulletinDao bulletins;
    private final PolicyRegistry policies;
    private final SailingLifecycleService lifecycle;

    public WeatherEvaluationService(SailingDao sailings, WeatherBulletinDao bulletins, PolicyRegistry policies,
                                    SailingLifecycleService lifecycle) {
        this.sailings = sailings; this.bulletins = bulletins; this.policies = policies; this.lifecycle = lifecycle;
    }

    /**
     * @param fetched τα δελτία που επέστρεψε η υπηρεσία, ή null αν δεν απάντησε / απάντησε άκυρα
     */
    public Set<String> evaluate(LocalDateTime t, List<WeatherBulletin> fetched, List<String> log) {
        if (fetched != null) for (WeatherBulletin w : fetched) {
            if (bulletins.findById(w.getId()).isPresent()) continue;   // κάθε δελτίο αποθηκεύεται μία φορά
            if (w.getSupersedes() != null) bulletins.findById(w.getSupersedes()).ifPresent(old -> {
                old.markSuperseded();
                bulletins.save(old);
                log.add("Το δελτίο " + w.getId() + " αντικαθιστά το " + old.getId() + " (" + old.getPortId() + ")");
            });
            bulletins.save(w);
            if (w.isSailingBan()) log.add("Απαγόρευση απόπλου " + w.getPortId() + " " + Text.when(w.getValidFrom()) + "–" + Text.hour(w.getValidTo())
                    + (w.getWindBft() == null ? "" : " (" + w.getWindBft() + " Bft)") + " — δελτίο " + w.getId());
        }
        Set<String> cleared = new HashSet<>();
        for (Sailing s : sailings.findDepartingBetween(t.minusDays(2), t.plusHours(HORIZON_HOURS))) {
            if (s.getStatus().isFinal() || s.getStatus() == SailingStatus.DEPARTED) continue;
            if (s.effectiveDeparture().isAfter(t.plusHours(HORIZON_HOURS))) continue;

            // ΚΠ-ΚΑΙ-1: γνωστά απαγορευτικά που καλύπτουν την τρέχουσα ώρα αναχώρησης
            List<WeatherBulletin> bans = bulletins.findActive(s.getOriginPortId(), s.effectiveDeparture())
                    .stream().filter(WeatherBulletin::isSailingBan).toList();
            WeatherDecision d = policies.weather().decide(s, bans);
            if (d.type() == WeatherDecision.Type.CANCEL) {
                lifecycle.cancel(s, d.reason(), t);
                log.add(s.getId() + ": ακύρωση — " + d.reason());
                continue;
            }
            if (d.type() == WeatherDecision.Type.DELAY && d.delayMinutes() > s.getDelayMinutes()) {
                lifecycle.delay(s, d.delayMinutes(), d.reason(), t);
                log.add(s.getId() + ": καθυστέρηση έως " + s.effectiveDeparture().toLocalTime() + " — " + d.reason());
            }

            // ΚΠ-ΚΑΙ-2: για όσα αναχωρούν τώρα απαιτείται επιβεβαίωση καιρού σε αυτό το βήμα
            boolean due = !s.effectiveDeparture().isAfter(t)
                    && (s.getStatus() == SailingStatus.CHECKIN_CLOSED || s.getStatus() == SailingStatus.DELAYED);
            if (!due) continue;
            if (fetched != null) { cleared.add(s.getId()); continue; }
            if (!t.isBefore(s.getScheduledDeparture().plusHours(UNCONFIRMED_LIMIT_HOURS))) {
                lifecycle.cancel(s, "χωρίς επιβεβαίωση καιρού για πάνω από " + UNCONFIRMED_LIMIT_HOURS + " ώρες", t);
                log.add(s.getId() + ": ακύρωση — καμία επιβεβαίωση καιρού (ΚΠ-ΚΑΙ-2)");
            } else {
                int total = (int) Duration.between(s.getScheduledDeparture(), t.plusHours(1)).toMinutes();
                lifecycle.delay(s, total, "αναμονή επιβεβαίωσης καιρού", t);
                log.add(s.getId() + ": καθυστέρηση 1 ώρας — η Weather Service δεν απάντησε (ΚΠ-ΚΑΙ-2)");
            }
        }
        return cleared;
    }
}
