package gr.tuc.tuclines.controller;

import gr.tuc.tuclines.model.Administrator;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.VehicleType;

/** Η κατάσταση της τρέχουσας σύνδεσης και της ροής κράτησης. */
public class Session {
    private Customer customer;
    private Administrator admin;
    /** Ροή κράτησης: επιλεγμένο δρομολόγιο και κριτήρια αναζήτησης. */
    String sailingId;
    int passengers = 1;
    VehicleType vehicle;
    /** Η κράτηση που επεξεργάζεται ο πελάτης (τιμολόγηση, πληρωμή, check-in, ακύρωση, αλλαγή). */
    String bookingId;

    public void login(Customer c) { customer = c; admin = null; }
    public void login(Administrator a) { admin = a; customer = null; }
    public void logout() { customer = null; admin = null; sailingId = null; bookingId = null; vehicle = null; passengers = 1; }
    public Customer customer() { return customer; }
    public Administrator admin() { return admin; }
    public boolean isCustomer() { return customer != null; }
    public boolean isAdmin() { return admin != null; }
    public String customerId() { return customer == null ? null : customer.getId(); }
    void refresh(Customer c) { customer = c; }
}
