package gr.tuc.tuclines.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** Πελάτης με στοιχεία χρέωσης και αποθηκευμένες μεθόδους πληρωμής (FR-01, FR-02). */
public class Customer extends User {
    private String email;
    private String phone;
    private BillingInfo billing;
    private List<PaymentMethod> paymentMethods = new ArrayList<>();

    public Customer() { }
    public Customer(String id, String username, String passwordHash, String fullName,
                    String email, String phone, BillingInfo billing) {
        super(id, username, passwordHash, fullName);
        this.email = email; this.phone = phone; this.billing = billing;
    }

    public String getEmail() { return email; }
    public String getPhone() { return phone; }
    public BillingInfo getBilling() { return billing; }
    public void setBilling(BillingInfo billing) { this.billing = billing; }
    public void setEmail(String email) { this.email = email; }
    public void setPhone(String phone) { this.phone = phone; }
    public List<PaymentMethod> getPaymentMethods() { return Collections.unmodifiableList(paymentMethods); }
    public void addPaymentMethod(PaymentMethod m) { paymentMethods.add(m); }
    public boolean removePaymentMethod(String methodId) { return paymentMethods.removeIf(m -> m.getId().equals(methodId)); }
    public Optional<PaymentMethod> findPaymentMethod(String methodId) {
        return paymentMethods.stream().filter(m -> m.getId().equals(methodId)).findFirst();
    }
}
