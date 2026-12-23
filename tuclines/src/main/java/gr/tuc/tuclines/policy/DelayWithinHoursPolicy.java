package gr.tuc.tuclines.policy;

import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.WeatherBulletin;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/**
 * ΚΠ-ΚΑΙ-1: αν το απαγορευτικό λήγει εντός N ωρών (προεπιλογή 3) από την ΠΡΟΓΡΑΜΜΑΤΙΣΜΕΝΗ
 * αναχώρηση, καθυστέρηση μέχρι τη λήξη του· διαφορετικά ακύρωση.
 */
public class DelayWithinHoursPolicy implements WeatherDecisionPolicy {
    private final int hours;

    public DelayWithinHoursPolicy(int hours) { this.hours = hours; }

    @Override public WeatherDecision decide(Sailing s, List<WeatherBulletin> bans) {
        if (bans.isEmpty()) return WeatherDecision.proceed();
        WeatherBulletin last = bans.stream().max(Comparator.comparing(WeatherBulletin::getValidTo)).orElseThrow();
        LocalDateTime banEnd = roundUpToHour(last.getValidTo());
        if (!banEnd.isAfter(s.getScheduledDeparture().plusHours(hours))) {
            int delay = (int) Duration.between(s.getScheduledDeparture(), banEnd).toMinutes();
            return WeatherDecision.delay(Math.max(delay, s.getDelayMinutes()),
                    "απαγορευτικό απόπλου έως " + banEnd.toLocalTime() + " (" + last.getForecast() + ")");
        }
        return WeatherDecision.cancel("απαγορευτικό απόπλου πέραν των " + hours + " ωρών (" + last.getForecast() + ")");
    }

    private static LocalDateTime roundUpToHour(LocalDateTime t) {
        LocalDateTime h = t.truncatedTo(ChronoUnit.HOURS);
        return h.equals(t) ? h : h.plusHours(1);
    }

    @Override public String name() { return "Καθυστέρηση αν λήγει εντός " + hours + " ωρών, αλλιώς ακύρωση"; }
}
