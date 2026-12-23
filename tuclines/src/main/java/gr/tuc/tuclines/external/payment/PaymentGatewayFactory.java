package gr.tuc.tuclines.external.payment;

import gr.tuc.tuclines.model.PaymentMethod;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Factory: δίνει τον σωστό gateway για μια μέθοδο πληρωμής, χωρίς instanceof στη business logic.
 * Νέα μέθοδος (π.χ. PayPal) = register(PayPalMethod.class, new PayPalAdapter(...)) στο AppContext.
 */
public class PaymentGatewayFactory {
    private final Map<Class<? extends PaymentMethod>, PaymentGateway> gateways = new LinkedHashMap<>();

    public PaymentGatewayFactory register(Class<? extends PaymentMethod> type, PaymentGateway gateway) {
        gateways.put(type, gateway);
        return this;
    }

    public PaymentGateway forMethod(PaymentMethod method) {
        PaymentGateway g = gateways.get(method.getClass());
        if (g == null) throw new IllegalArgumentException("Δεν υποστηρίζεται η μέθοδος πληρωμής " + method.getClass().getSimpleName());
        return g;
    }
}
