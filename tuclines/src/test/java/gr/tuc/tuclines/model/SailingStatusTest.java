package gr.tuc.tuclines.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static gr.tuc.tuclines.TestData.fares;
import static gr.tuc.tuclines.TestData.tinyVessel;
import static org.junit.jupiter.api.Assertions.*;

class SailingStatusTest {

    private Sailing sailing() {
        return new Sailing("S1", "CHQ", "PIR", "V", LocalDateTime.of(2027, 6, 1, 21, 0), 540,
                fares(), SailingInventory.fromVessel(tinyVessel()));
    }

    @Test
    void normalFlowFollowsStateDiagram() {
        Sailing s = sailing();
        s.transitionTo(SailingStatus.CHECKIN_OPEN);
        s.transitionTo(SailingStatus.CHECKIN_CLOSED);
        s.transitionTo(SailingStatus.DEPARTED);
        s.transitionTo(SailingStatus.COMPLETED);
        assertEquals(SailingStatus.COMPLETED, s.getStatus());
    }

    @Test
    void delayIsOptionalAndCanReturnToNormalFlow() {
        Sailing s = sailing();
        s.transitionTo(SailingStatus.DELAYED);
        s.transitionTo(SailingStatus.CHECKIN_OPEN);
        assertEquals(SailingStatus.CHECKIN_OPEN, s.getStatus());
    }

    @Test
    void cannotCancelAfterDeparture() {
        Sailing s = sailing();
        s.transitionTo(SailingStatus.CHECKIN_OPEN);
        s.transitionTo(SailingStatus.CHECKIN_CLOSED);
        s.transitionTo(SailingStatus.DEPARTED);
        assertThrows(IllegalStateException.class, () -> s.transitionTo(SailingStatus.CANCELLED));
    }

    @Test
    void cancelledIsFinal() {
        Sailing s = sailing();
        s.transitionTo(SailingStatus.CANCELLED);
        assertTrue(s.getStatus().isFinal());
        assertThrows(IllegalStateException.class, () -> s.transitionTo(SailingStatus.SCHEDULED));
    }

    @Test
    void delayShiftsEffectiveDepartureAndArrival() {
        Sailing s = sailing();
        s.setDelayMinutes(120);
        assertEquals(LocalDateTime.of(2027, 6, 1, 23, 0), s.effectiveDeparture());
        assertEquals(LocalDateTime.of(2027, 6, 2, 8, 0), s.estimatedArrival());
    }

    @Test
    void originAndDestinationMustDiffer() {
        assertThrows(IllegalArgumentException.class, () -> new Sailing("S", "PIR", "PIR", "V",
                LocalDateTime.of(2027, 6, 1, 9, 0), 60, fares(), SailingInventory.fromVessel(tinyVessel())));
    }

    @Test
    void bookingStatusRules() {
        assertTrue(BookingStatus.PROVISIONAL.canTransitionTo(BookingStatus.EXPIRED));
        assertFalse(BookingStatus.ISSUED.canTransitionTo(BookingStatus.EXPIRED));
        assertFalse(BookingStatus.EXPIRED.holdsCapacity());
        assertTrue(BookingStatus.CHECKED_IN.holdsCapacity());
    }
}
