package gr.tuc.tuclines.pricing;

import java.math.BigDecimal;

/** Αποτέλεσμα κωδικού: έκπτωση σε € ή λόγος απόρριψης (κωδικός γνωστός αλλά μη επιλέξιμος). */
public record PromoResult(BigDecimal discount, String rejection) {
    public static PromoResult of(BigDecimal discount) { return new PromoResult(discount, null); }
    public static PromoResult rejected(String why) { return new PromoResult(BigDecimal.ZERO, why); }
    public boolean accepted() { return rejection == null; }
}
