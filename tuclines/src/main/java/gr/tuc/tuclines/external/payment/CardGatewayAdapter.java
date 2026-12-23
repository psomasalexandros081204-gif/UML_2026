package gr.tuc.tuclines.external.payment;

import gr.tuc.tuclines.model.CardMethod;
import gr.tuc.tuclines.model.PaymentMethod;

import java.math.BigDecimal;

/** Adapter: μεταφράζει PaymentGateway → διεπαφή του παρόχου καρτών. */
public class CardGatewayAdapter implements PaymentGateway {
    private final SimulatedCardProvider provider;

    public CardGatewayAdapter(SimulatedCardProvider provider) { this.provider = provider; }

    @Override public PaymentResult charge(BigDecimal amount, PaymentMethod method, String reference) {
        CardMethod card = (CardMethod) method;
        return translate(provider.authorize(card.getToken(), cents(amount), "EUR", reference));
    }

    @Override public PaymentResult refund(String originalRef, BigDecimal amount, PaymentMethod method, String reference) {
        return translate(provider.reverse(originalRef, cents(amount), reference));
    }

    private static long cents(BigDecimal amount) { return amount.movePointRight(2).longValueExact(); }

    private static PaymentResult translate(SimulatedCardProvider.AuthResponse r) {
        return switch (r.responseCode()) {
            case "00" -> PaymentResult.ok(r.authCode());
            case "05" -> PaymentResult.failed("Η κάρτα απορρίφθηκε από την τράπεζα");
            case "91" -> PaymentResult.failed("Ο πάροχος καρτών δεν είναι διαθέσιμος· δοκιμάστε ξανά");
            default -> PaymentResult.failed("Άγνωστη απόκριση παρόχου: " + r.responseCode());
        };
    }
}
