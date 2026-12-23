package gr.tuc.tuclines.policy;

import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.WeatherBulletin;

import java.util.List;

/** Αυστηρή εναλλακτική: κάθε απαγορευτικό ακυρώνει το δρομολόγιο. */
public class CancelOnAnyBanPolicy implements WeatherDecisionPolicy {
    @Override public WeatherDecision decide(Sailing s, List<WeatherBulletin> bans) {
        return bans.isEmpty() ? WeatherDecision.proceed()
                : WeatherDecision.cancel("απαγορευτικό απόπλου (" + bans.get(0).getForecast() + ")");
    }
    @Override public String name() { return "Ακύρωση σε κάθε απαγορευτικό"; }
}
