package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.AdministratorDao;
import gr.tuc.tuclines.dao.CustomerDao;
import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.model.Administrator;
import gr.tuc.tuclines.model.BillingInfo;
import gr.tuc.tuclines.model.Customer;

import java.util.Optional;
import java.util.regex.Pattern;

/** Εγγραφή και σύνδεση (UC-C01, FR-01). */
public class AuthService {
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_.]{3,20}$");

    private final CustomerDao customers;
    private final AdministratorDao admins;
    private final IdGenerator ids;

    public AuthService(CustomerDao customers, AdministratorDao admins, IdGenerator ids) {
        this.customers = customers; this.admins = admins; this.ids = ids;
    }

    public Optional<Customer> loginCustomer(String username, String password) {
        return customers.findByUsername(username).filter(c -> PasswordHasher.matches(password, c.getPasswordHash()));
    }

    public Optional<Administrator> loginAdmin(String username, String password) {
        return admins.findByUsername(username).filter(a -> PasswordHasher.matches(password, a.getPasswordHash()));
    }

    public Customer register(String username, String password, String fullName, String email, String phone) {
        if (username == null || !USERNAME.matcher(username).matches())
            throw new BusinessException("Όνομα χρήστη: 3–20 λατινικοί χαρακτήρες, αριθμοί, _ ή .");
        if (customers.findByUsername(username).isPresent() || admins.findByUsername(username).isPresent())
            throw new BusinessException("Το όνομα χρήστη χρησιμοποιείται ήδη");
        if (password == null || password.length() < 6) throw new BusinessException("Ο κωδικός πρέπει να έχει τουλάχιστον 6 χαρακτήρες");
        if (fullName == null || fullName.isBlank()) throw new BusinessException("Το ονοματεπώνυμο είναι υποχρεωτικό");
        if (email == null || !EMAIL.matcher(email).matches()) throw new BusinessException("Μη έγκυρη διεύθυνση email");
        Customer c = new Customer(ids.nextId("C"), username, PasswordHasher.hash(password, username), fullName.trim(),
                email.trim(), phone == null ? null : phone.trim(), new BillingInfo(fullName.trim(), null, null, null, null));
        customers.save(c);
        return c;
    }
}
