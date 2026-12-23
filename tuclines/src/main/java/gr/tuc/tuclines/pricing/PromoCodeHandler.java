package gr.tuc.tuclines.pricing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/**
 * Chain of Responsibility για τους κωδικούς προσφοράς (ΚΠ-ΤΙΜ-3): κάθε κρίκος αναγνωρίζει
 * ΕΝΑΝ κωδικό. Αν δεν είναι δικός του, τον περνά στον επόμενο. Κανείς δεν τον αναγνωρίζει = άκυρος.
 */
public abstract class PromoCodeHandler {
    private PromoCodeHandler next;

    /** Συνδέει τον επόμενο κρίκο και τον επιστρέφει, ώστε να γράφεται a.then(b).then(c). */
    public PromoCodeHandler then(PromoCodeHandler next) { this.next = next; return next; }

    public final Optional<PromoResult> handle(String code, PromoContext ctx) {
        if (code().equalsIgnoreCase(code.trim())) return Optional.of(apply(ctx));
        return next == null ? Optional.empty() : next.handle(code, ctx);
    }

    protected abstract String code();
    protected abstract PromoResult apply(PromoContext ctx);

    protected static BigDecimal percent(BigDecimal amount, int pct) {
        return amount.multiply(BigDecimal.valueOf(pct)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    /** Η προεπιλεγμένη αλυσίδα της Φάσης Ι (§2.5). */
    public static PromoCodeHandler defaultChain() {
        PromoCodeHandler head = new Welcome10();
        head.then(new Family15()).then(new Save5());
        return head;
    }

    /** 10% για πρώτη αγορά. */
    static class Welcome10 extends PromoCodeHandler {
        @Override protected String code() { return "WELCOME10"; }
        @Override protected PromoResult apply(PromoContext c) {
            return c.firstPurchase() ? PromoResult.of(percent(c.subtotal(), 10))
                    : PromoResult.rejected("Ο κωδικός WELCOME10 ισχύει μόνο για την πρώτη αγορά");
        }
    }

    /** 15% σε κράτηση με 4 ή περισσότερους επιβάτες — μετρούν και τα βρέφη (απόφαση 26/11). */
    static class Family15 extends PromoCodeHandler {
        @Override protected String code() { return "FAMILY15"; }
        @Override protected PromoResult apply(PromoContext c) {
            return c.passengerCount() >= 4 ? PromoResult.of(percent(c.subtotal(), 15))
                    : PromoResult.rejected("Ο κωδικός FAMILY15 απαιτεί τουλάχιστον 4 επιβάτες");
        }
    }

    /** 5 € για αγορά τουλάχιστον 40 €. */
    static class Save5 extends PromoCodeHandler {
        private static final BigDecimal MIN = new BigDecimal("40.00"), OFF = new BigDecimal("5.00");
        @Override protected String code() { return "SAVE5"; }
        @Override protected PromoResult apply(PromoContext c) {
            return c.subtotal().compareTo(MIN) >= 0 ? PromoResult.of(OFF)
                    : PromoResult.rejected("Ο κωδικός SAVE5 απαιτεί αγορά τουλάχιστον 40 €");
        }
    }
}
