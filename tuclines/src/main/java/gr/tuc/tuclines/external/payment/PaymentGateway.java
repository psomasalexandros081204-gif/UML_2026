package gr.tuc.tuclines.external.payment;

import gr.tuc.tuclines.model.PaymentMethod;

import java.math.BigDecimal;

/**
 * Adapter — target: η ΜΙΑ διεπαφή που ξέρει η business logic. Κάθε πάροχος έχει δική του,
 * διαφορετική διεπαφή· ένας Adapter ανά πάροχο τη μεταφράζει σε αυτήν.
 */
public interface PaymentGateway {
    PaymentResult charge(BigDecimal amount, PaymentMethod method, String reference);
    PaymentResult refund(String originalRef, BigDecimal amount, PaymentMethod method, String reference);
}
