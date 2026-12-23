package gr.tuc.tuclines.validation;

import gr.tuc.tuclines.model.Agency;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.PaymentMethod;
import gr.tuc.tuclines.model.Sailing;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Τα στοιχεία ενός αιτήματος που ελέγχει η αλυσίδα. Πεδία που δεν αφορούν μια πηγή μένουν null. */
public record ValidationContext(Booking booking, Sailing sailing, LocalDateTime now,
                                Customer customer, PaymentMethod method, Agency agency, BigDecimal amount) {
    public static ValidationContext of(Booking b, Sailing s, LocalDateTime now) {
        return new ValidationContext(b, s, now, null, null, null, null);
    }
    public ValidationContext withCustomer(Customer c, PaymentMethod m) {
        return new ValidationContext(booking, sailing, now, c, m, agency, amount);
    }
    public ValidationContext withAgency(Agency a, BigDecimal netAmount) {
        return new ValidationContext(booking, sailing, now, customer, method, a, netAmount);
    }
}
