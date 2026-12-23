package gr.tuc.tuclines.pricing;

import gr.tuc.tuclines.TestData;
import gr.tuc.tuclines.model.DiscountCategory;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.Vehicle;
import gr.tuc.tuclines.model.VehicleType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Ναύλοι στο TestData: κατάστρωμα 40, αριθμημένη 50, καμπίνα 90, αυτοκίνητο 100. */
class PricingServiceTest {
    private final PricingService pricing = new PricingService(PromoCodeHandler.defaultChain());
    private final Sailing sailing = TestData.juneTemplate(EnumSet.allOf(DayOfWeek.class)).createSailingFor(LocalDate.of(2027, 6, 5));

    private static Passenger p(String id, int age, DiscountCategory d, SeatCategory s) { return new Passenger(id, id, age, d, s, null); }
    private static BigDecimal eur(String s) { return new BigDecimal(s); }

    @Test
    void largestDiscountAppliesAndAgeCounts() {
        PriceBreakdown q = pricing.quote(sailing, List.of(
                p("adult", 40, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT),         // 50.00
                p("resident", 30, DiscountCategory.ISLAND_RESIDENT, SeatCategory.DECK),    // 40 − 40% = 24.00
                p("child", 8, DiscountCategory.ISLAND_RESIDENT, SeatCategory.DECK),        // παιδί 50% > 40% → 20.00
                p("infant", 1, DiscountCategory.NONE, SeatCategory.DECK)),                 // δωρεάν
                List.of(), null, false);
        assertEquals(eur("94.00"), q.total());
        assertEquals(100, q.lines().get(3).discountPercent());
    }

    @Test
    void vehiclesGetNoPersonalDiscount() {
        PriceBreakdown q = pricing.quote(sailing, List.of(p("s", 22, DiscountCategory.STUDENT, SeatCategory.DECK)),
                List.of(new Vehicle("v", VehicleType.CAR, "ΧΝΑ-1")), null, false);
        assertEquals(eur("120.00"), q.total());   // 20 + 100
    }

    @Test
    void welcome10OnlyForFirstPurchase() {
        List<Passenger> one = List.of(p("a", 40, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT));
        assertEquals(eur("45.00"), pricing.quote(sailing, one, List.of(), "welcome10", true).total());
        assertThrows(InvalidPromoCodeException.class, () -> pricing.quote(sailing, one, List.of(), "WELCOME10", false));
    }

    @Test
    void family15CountsInfantsAndAppliesToWholeBasket() {
        List<Passenger> family = List.of(p("a", 40, DiscountCategory.NONE, SeatCategory.DECK), p("b", 38, DiscountCategory.NONE, SeatCategory.DECK),
                p("c", 5, DiscountCategory.NONE, SeatCategory.DECK), p("d", 1, DiscountCategory.NONE, SeatCategory.DECK));
        // 40 + 40 + 20 + 0 + αυτοκίνητο 100 = 200 → −15% = 170
        PriceBreakdown q = pricing.quote(sailing, family, List.of(new Vehicle("v", VehicleType.CAR, "X")), "FAMILY15", false);
        assertEquals(eur("30.00"), q.promoDiscount());
        assertEquals(eur("170.00"), q.total());
        assertThrows(InvalidPromoCodeException.class, () -> pricing.quote(sailing, family.subList(0, 3), List.of(), "FAMILY15", false));
    }

    @Test
    void save5NeedsAtLeast40() {
        assertEquals(eur("35.00"), pricing.quote(sailing, List.of(p("a", 40, DiscountCategory.NONE, SeatCategory.DECK)), List.of(), "SAVE5", false).total());
        assertThrows(InvalidPromoCodeException.class,
                () -> pricing.quote(sailing, List.of(p("a", 22, DiscountCategory.STUDENT, SeatCategory.DECK)), List.of(), "SAVE5", false));
    }

    @Test
    void unknownCodeIsRejected() {
        assertThrows(InvalidPromoCodeException.class,
                () -> pricing.quote(sailing, List.of(p("a", 40, DiscountCategory.NONE, SeatCategory.DECK)), List.of(), "FREE100", false));
    }

    @Test
    void ticketAmountsAddUpToTotal() {
        List<Passenger> pax = List.of(p("a", 40, DiscountCategory.NONE, SeatCategory.DECK), p("b", 40, DiscountCategory.NONE, SeatCategory.DECK),
                p("c", 40, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT));
        PriceBreakdown q = pricing.quote(sailing, pax, List.of(), "SAVE5", false);
        BigDecimal sum = q.perItem().values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(q.total(), sum);
        assertEquals(eur("125.00"), q.total());
    }
}
