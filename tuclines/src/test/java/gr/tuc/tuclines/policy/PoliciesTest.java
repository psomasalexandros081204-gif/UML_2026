package gr.tuc.tuclines.policy;

import gr.tuc.tuclines.TestData;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;
import gr.tuc.tuclines.model.WeatherBulletin;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PoliciesTest {
    /** Αναχώρηση 5/6/2027 21:00. */
    private Sailing sailing() {
        return TestData.juneTemplate(EnumSet.allOf(DayOfWeek.class)).createSailingFor(LocalDate.of(2027, 6, 5));
    }
    private static final LocalDateTime DEP = LocalDateTime.of(2027, 6, 5, 21, 0);

    @Test
    void timeBasedRefundBoundaries() {
        RefundPolicy p = new TimeBasedRefundPolicy();
        Sailing s = sailing();
        assertEquals(BigDecimal.ONE, p.refundRatio(null, s, DEP.minusDays(7)));
        assertEquals(new BigDecimal("0.50"), p.refundRatio(null, s, DEP.minusDays(7).plusMinutes(1)));
        assertEquals(new BigDecimal("0.50"), p.refundRatio(null, s, DEP.minusHours(24)));
        assertEquals(BigDecimal.ZERO, p.refundRatio(null, s, DEP.minusHours(24).plusMinutes(1)));
    }

    @Test
    void delayOver90MinutesGivesFullRefund() {
        RefundPolicy p = new DelayAwareRefundPolicy(new TimeBasedRefundPolicy());
        Sailing s = sailing();
        s.transitionTo(SailingStatus.DELAYED);
        s.setDelayMinutes(120);
        assertEquals(BigDecimal.ONE, p.refundRatio(null, s, DEP.minusHours(2)));
        s.setDelayMinutes(60);
        assertEquals(BigDecimal.ZERO, p.refundRatio(null, s, DEP.minusHours(2)));
    }

    private static WeatherBulletin ban(LocalDateTime from, LocalDateTime to) {
        return new WeatherBulletin("W", "CHQ", from, from, to, true, "9 Beaufort");
    }

    @Test
    void banEndingWithinThreeHoursDelays() {
        WeatherDecision d = new DelayWithinHoursPolicy(3).decide(sailing(), List.of(ban(DEP.minusHours(2), DEP.plusHours(2))));
        assertEquals(WeatherDecision.Type.DELAY, d.type());
        assertEquals(120, d.delayMinutes());
    }

    @Test
    void banEndingExactlyAtThreeHoursStillDelaysAndPartialHourRoundsUp() {
        DelayWithinHoursPolicy p = new DelayWithinHoursPolicy(3);
        assertEquals(180, p.decide(sailing(), List.of(ban(DEP, DEP.plusHours(3)))).delayMinutes());
        assertEquals(120, p.decide(sailing(), List.of(ban(DEP, DEP.plusMinutes(90)))).delayMinutes());
    }

    @Test
    void longerBanCancels() {
        assertEquals(WeatherDecision.Type.CANCEL,
                new DelayWithinHoursPolicy(3).decide(sailing(), List.of(ban(DEP, DEP.plusHours(3).plusMinutes(1)))).type());
        assertEquals(WeatherDecision.Type.PROCEED, new DelayWithinHoursPolicy(3).decide(sailing(), List.of()).type());
    }

    @Test
    void registryChangesActivePolicyAtRuntime() {
        PolicyRegistry r = new PolicyRegistry();
        assertTrue(r.weather() instanceof DelayWithinHoursPolicy);
        r.setWeather("cancel-any");
        assertTrue(r.weather() instanceof CancelOnAnyBanPolicy);
        assertThrows(IllegalArgumentException.class, () -> r.setWeather("δεν-υπάρχει"));
    }
}
