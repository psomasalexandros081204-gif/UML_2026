package gr.tuc.tuclines.pricing;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/** Ανάλυση τιμής για την οθόνη τιμολόγησης (§7.5) και τιμές ανά επιβάτη/όχημα για τα εισιτήρια. */
public record PriceBreakdown(List<Line> lines, BigDecimal subtotal, String promoCode, BigDecimal promoDiscount,
                             BigDecimal total, Map<String, BigDecimal> perItem) {

    /** Μία γραμμή: επιβάτης ή όχημα. */
    public record Line(String itemId, String description, BigDecimal baseFare, int discountPercent, BigDecimal amount) { }

    public PriceBreakdown {
        lines = List.copyOf(lines);
        perItem = Collections.unmodifiableMap(perItem);
    }
}
