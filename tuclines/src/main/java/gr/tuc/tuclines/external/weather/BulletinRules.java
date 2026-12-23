package gr.tuc.tuclines.external.weather;

import gr.tuc.tuclines.model.WeatherBulletin;

import java.time.LocalDateTime;
import java.util.Set;

/** Κοινοί έλεγχοι εγκυρότητας δελτίου για όλους τους παρόχους (workflow, «Δελτία καιρού»). */
final class BulletinRules {
    private BulletinRules() { }

    static WeatherBulletin build(String id, String port, LocalDateTime issued, LocalDateTime from, LocalDateTime to, boolean ban,
                                 Integer bft, String supersedes, Set<String> knownPorts, String provider) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("χωρίς αναγνωριστικό");
        if (!knownPorts.contains(port)) throw new IllegalArgumentException("άγνωστο λιμάνι " + port);
        if (!to.isAfter(from)) throw new IllegalArgumentException("η λήξη δεν είναι μετά την έναρξη");
        if (bft != null && (bft < 0 || bft > 12)) throw new IllegalArgumentException("ένταση ανέμου " + bft + " Bft εκτός 0–12");
        if (!ban && bft == null) throw new IllegalArgumentException("πρόγνωση ανέμου χωρίς ένταση");
        return WeatherBulletin.of(id, port, issued, from, to, ban, bft, supersedes, provider);
    }
}
