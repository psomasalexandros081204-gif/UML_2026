package gr.tuc.tuclines.external.payment;

/** Ενιαίο αποτέλεσμα πληρωμής/επιστροφής, ανεξάρτητα από τον πάροχο. */
public record PaymentResult(boolean success, String gatewayRef, String message) {
    public static PaymentResult ok(String ref) { return new PaymentResult(true, ref, null); }
    public static PaymentResult failed(String message) { return new PaymentResult(false, null, message); }
}
