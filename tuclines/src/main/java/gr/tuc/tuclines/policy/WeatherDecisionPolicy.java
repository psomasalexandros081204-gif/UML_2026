package gr.tuc.tuclines.policy;

import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.WeatherBulletin;

import java.util.List;

/** Strategy: τι γίνεται με μια αναχώρηση όταν υπάρχει απαγορευτικό απόπλου. */
public interface WeatherDecisionPolicy {
    /**
     * @param bans απαγορευτικά του λιμανιού αναχώρησης που καλύπτουν την τρέχουσα ώρα αναχώρησης (μπορεί κενή λίστα)
     */
    WeatherDecision decide(Sailing sailing, List<WeatherBulletin> bans);
    String name();
}
