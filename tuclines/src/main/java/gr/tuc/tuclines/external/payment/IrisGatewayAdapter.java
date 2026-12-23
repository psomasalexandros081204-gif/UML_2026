package gr.tuc.tuclines.external.payment;

import gr.tuc.tuclines.model.IrisMethod;
import gr.tuc.tuclines.model.PaymentMethod;

import java.math.BigDecimal;

/** Adapter: μεταφράζει PaymentGateway → διεπαφή IRIS (και τις εξαιρέσεις της σε αποτέλεσμα). */
public class IrisGatewayAdapter implements PaymentGateway {
    private final SimulatedIrisProvider provider;

    public IrisGatewayAdapter(SimulatedIrisProvider provider) { this.provider = provider; }

    @Override public PaymentResult charge(BigDecimal amount, PaymentMethod method, String reference) {
        IrisMethod iris = (IrisMethod) method;
        try {
            return translate(provider.requestPayment(iris.getMobile(), amount.toPlainString(), reference));
        } catch (SimulatedIrisProvider.IrisTimeoutException e) {
            return PaymentResult.failed("Το IRIS δεν απάντησε· δοκιμάστε ξανά");
        }
    }

    @Override public PaymentResult refund(String originalRef, BigDecimal amount, PaymentMethod method, String reference) {
        try {
            return translate(provider.returnFunds(originalRef, amount.toPlainString(), reference));
        } catch (SimulatedIrisProvider.IrisTimeoutException e) {
            return PaymentResult.failed("Το IRIS δεν απάντησε");
        }
    }

    private static PaymentResult translate(SimulatedIrisProvider.IrisTransfer t) {
        return "ACCP".equals(t.status()) ? PaymentResult.ok(t.transferId())
                : PaymentResult.failed("Η πληρωμή IRIS απορρίφθηκε (" + t.reasonCode() + ")");
    }
}
