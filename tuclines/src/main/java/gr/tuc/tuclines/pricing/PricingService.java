package gr.tuc.tuclines.pricing;

import gr.tuc.tuclines.model.DiscountCategory;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.FareTable;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.Vehicle;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Τιμολόγηση (UC-C05, ΚΠ-ΤΙΜ-1..3):
 * 1. ναύλος επιβάτη × (1 − μεγαλύτερη έκπτωση· η ηλικία δίνει αυτόματα βρέφος/παιδί)
 * 2. ναύλος οχήματος χωρίς προσωπικές εκπτώσεις
 * 3. ένας κωδικός προσφοράς στο σύνολο, μέσω της αλυσίδας
 * 4. το σύνολο δεν γίνεται ποτέ αρνητικό
 */
public class PricingService {
    private final PromoCodeHandler promoChain;

    public PricingService(PromoCodeHandler promoChain) { this.promoChain = promoChain; }

    /** Κλίνες μιας καμπίνας (πλοίο, μονάδα) — για ναύλο ανά καμπίνα. */
    private java.util.function.BiFunction<String, String, Integer> berths = (v, u) -> null;
    public PricingService withCabinBerths(java.util.function.BiFunction<String, String, Integer> lookup) { this.berths = lookup; return this; }

    /**
     * Βασικός ναύλος κάθε επιβάτη. Με τιμοκατάλογο ανά καμπίνα, ο ναύλος της καμπίνας μοιράζεται εξίσου στους
     * επιβάτες της (η στρογγυλοποίηση στον τελευταίο). Χωρίς επιλεγμένη καμπίνα (προεπισκόπηση), οι επιβάτες
     * καμπίνας θεωρούνται μία ομάδα στη μικρότερη καμπίνα που τους χωρά.
     */
    private Map<String, BigDecimal> baseFares(Sailing sailing, List<Passenger> passengers) {
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        FareTable fares = sailing.getFares();
        Map<String, List<Passenger>> cabins = new LinkedHashMap<>();
        for (Passenger p : passengers) {
            if (p.getSeatCategory() == SeatCategory.CABIN && fares.hasCabinFares()) cabins.computeIfAbsent(p.getUnitId() == null ? "*" : p.getUnitId(), k -> new ArrayList<>()).add(p);
            else out.put(p.getId(), p.isNoSeat() ? BigDecimal.ZERO : fares.passengerFare(p.getSeatCategory()));
        }
        cabins.forEach((unit, group) -> {
            Integer b = "*".equals(unit) ? null : berths.apply(sailing.getVesselId(), unit);
            int size = b != null ? b : fares.getCabinFares().keySet().stream().filter(k -> k >= group.size()).findFirst()
                    .orElse(fares.getCabinFares().keySet().stream().max(Integer::compare).orElseThrow());
            int cabinsNeeded = "*".equals(unit) ? (int) Math.ceil(group.size() / (double) size) : 1;
            BigDecimal total = fares.cabinFare(size).multiply(BigDecimal.valueOf(cabinsNeeded));
            BigDecimal share = total.divide(BigDecimal.valueOf(group.size()), 2, RoundingMode.HALF_UP), assigned = BigDecimal.ZERO;
            for (int i = 0; i < group.size(); i++) {
                BigDecimal v = i == group.size() - 1 ? total.subtract(assigned) : share;
                out.put(group.get(i).getId(), v);
                assigned = assigned.add(v);
            }
        });
        return out;
    }

    /** Η έκπτωση που πραγματικά ισχύει: η μεγαλύτερη ανάμεσα στη δηλωμένη και σε αυτή της ηλικίας. */
    public static DiscountCategory effectiveDiscount(Passenger p) {
        DiscountCategory byAge = p.getAge() < 2 ? DiscountCategory.INFANT
                : p.getAge() <= 10 ? DiscountCategory.CHILD : DiscountCategory.NONE;
        return byAge.percent() > p.getDiscount().percent() ? byAge : p.getDiscount();
    }

    public PriceBreakdown quote(Sailing sailing, List<Passenger> passengers, List<Vehicle> vehicles,
                                String promoCode, boolean firstPurchase) {
        List<PriceBreakdown.Line> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        Map<String, BigDecimal> bases = baseFares(sailing, passengers);
        for (Passenger p : passengers) {
            BigDecimal base = bases.get(p.getId());
            DiscountCategory d = effectiveDiscount(p);
            BigDecimal amount = base.subtract(base.multiply(d.ratio())).setScale(2, RoundingMode.HALF_UP);
            lines.add(new PriceBreakdown.Line(p.getId(), p.getFullName() + " — " + p.getSeatCategory().label()
                    + (d == DiscountCategory.NONE ? "" : " (" + d.label() + ")"), base, d.percent(), amount));
            subtotal = subtotal.add(amount);
        }
        for (Vehicle v : vehicles) {
            BigDecimal base = sailing.getFares().vehicleFare(v.getType()).setScale(2, RoundingMode.HALF_UP);
            lines.add(new PriceBreakdown.Line(v.getId(), v.toString(), base, 0, base));
            subtotal = subtotal.add(base);
        }

        BigDecimal promo = BigDecimal.ZERO;
        String code = promoCode == null || promoCode.isBlank() ? null : promoCode.trim().toUpperCase();
        if (code != null) {
            PromoResult r = promoChain.handle(code, new PromoContext(subtotal, passengers.size(), firstPurchase))
                    .orElseThrow(() -> new InvalidPromoCodeException("Ο κωδικός " + code + " δεν υπάρχει"));
            if (!r.accepted()) throw new InvalidPromoCodeException(r.rejection());
            promo = r.discount().min(subtotal);
        }
        BigDecimal total = subtotal.subtract(promo).max(BigDecimal.ZERO);
        return new PriceBreakdown(lines, subtotal, code, promo, total, distribute(lines, subtotal, total));
    }

    /** Μοιράζει το τελικό ποσό στα εισιτήρια αναλογικά· η στρογγυλοποίηση πάει στο τελευταίο. */
    private static Map<String, BigDecimal> distribute(List<PriceBreakdown.Line> lines, BigDecimal subtotal, BigDecimal total) {
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        BigDecimal assigned = BigDecimal.ZERO;
        for (int i = 0; i < lines.size(); i++) {
            PriceBreakdown.Line l = lines.get(i);
            BigDecimal share;
            if (i == lines.size() - 1) share = total.subtract(assigned);
            else if (subtotal.signum() == 0) share = BigDecimal.ZERO.setScale(2);
            else share = l.amount().multiply(total).divide(subtotal, 2, RoundingMode.HALF_UP);
            out.put(l.itemId(), share);
            assigned = assigned.add(share);
        }
        return out;
    }
}
