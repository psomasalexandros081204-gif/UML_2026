package gr.tuc.tuclines.pricing;

import java.math.BigDecimal;

/** Ό,τι χρειάζεται ένας κωδικός για να αποφασίσει: ποσό μετά τις προσωπικές εκπτώσεις, επιβάτες, πρώτη αγορά. */
public record PromoContext(BigDecimal subtotal, int passengerCount, boolean firstPurchase) { }
