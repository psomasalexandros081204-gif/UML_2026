package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.CustomerDao;
import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.model.BillingInfo;
import gr.tuc.tuclines.model.CardMethod;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.IrisMethod;
import gr.tuc.tuclines.model.PaymentMethod;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

/**
 * Προφίλ πελάτη (UC-C02, FR-02). Ο πλήρης αριθμός κάρτας δεν αποθηκεύεται ποτέ: κρατάμε μόνο
 * token (εδώ προσομοιωμένο) και τα 4 τελευταία ψηφία.
 */
public class ProfileService {
    private static final DateTimeFormatter EXPIRY = DateTimeFormatter.ofPattern("MM/yy");

    private final CustomerDao customers;
    private final IdGenerator ids;

    public ProfileService(CustomerDao customers, IdGenerator ids) { this.customers = customers; this.ids = ids; }

    public Customer updateContact(Customer c, String fullName, String email, String phone) {
        checkContact(fullName, email);
        c.setFullName(fullName.trim()); c.setEmail(email.trim()); c.setPhone(phone == null ? null : phone.trim());
        customers.save(c);
        return c;
    }

    private static void checkContact(String fullName, String email) {
        if (fullName == null || fullName.isBlank()) throw new BusinessException("Το ονοματεπώνυμο είναι υποχρεωτικό");
        if (email == null || !email.contains("@")) throw new BusinessException("Μη έγκυρη διεύθυνση email");
    }

    /**
     * Αλλαγή κωδικού πρόσβασης: απαιτεί τον τρέχοντα κωδικό, τουλάχιστον 6 χαρακτήρες και ίδια επιβεβαίωση.
     * Ο κωδικός αποθηκεύεται μόνο ως hash (PasswordHasher).
     */
    public Customer changePassword(Customer c, String current, String newPassword, String confirm) {
        checkPassword(c, current, newPassword, confirm);
        c.setPasswordHash(PasswordHasher.hash(newPassword, c.getUsername()));
        customers.save(c);
        return c;
    }

    private static void checkPassword(Customer c, String current, String newPassword, String confirm) {
        if (current == null || !PasswordHasher.matches(current, c.getPasswordHash()))
            throw new BusinessException("Ο τρέχων κωδικός δεν είναι σωστός");
        if (newPassword == null || newPassword.length() < 6)
            throw new BusinessException("Ο νέος κωδικός πρέπει να έχει τουλάχιστον 6 χαρακτήρες");
        if (!newPassword.equals(confirm)) throw new BusinessException("Η επιβεβαίωση δεν ταιριάζει με τον νέο κωδικό");
        if (newPassword.equals(current)) throw new BusinessException("Ο νέος κωδικός είναι ίδιος με τον τρέχοντα");
    }

    /**
     * Αποθήκευση όλου του προφίλ από την οθόνη. Όλοι οι έλεγχοι γίνονται πριν από οποιαδήποτε αλλαγή,
     * ώστε ένα λάθος (π.χ. στον κωδικό) να μην αφήνει μισοαποθηκευμένα στοιχεία.
     * Αν τα πεδία κωδικού είναι κενά, ο κωδικός δεν αλλάζει.
     */
    public Customer saveProfile(Customer c, String fullName, String email, String phone, BillingInfo billing,
                                String currentPassword, String newPassword, String confirm) {
        checkContact(fullName, email);
        boolean pw = notBlank(currentPassword) || notBlank(newPassword) || notBlank(confirm);
        if (pw) checkPassword(c, currentPassword, newPassword, confirm);
        c.setFullName(fullName.trim()); c.setEmail(email.trim()); c.setPhone(phone == null ? null : phone.trim());
        c.setBilling(billing);
        if (pw) c.setPasswordHash(PasswordHasher.hash(newPassword, c.getUsername()));
        customers.save(c);
        return c;
    }

    private static boolean notBlank(String s) { return s != null && !s.isEmpty(); }

    public Customer updateBilling(Customer c, BillingInfo billing) {
        c.setBilling(billing);
        customers.save(c);
        return c;
    }

    public PaymentMethod addCard(Customer c, String holder, String number, String expiry, YearMonth today) {
        String digits = number == null ? "" : number.replaceAll("[\\s-]", "");
        if (!digits.matches("\\d{13,19}") || !luhn(digits)) throw new BusinessException("Μη έγκυρος αριθμός κάρτας");
        YearMonth exp;
        try { exp = YearMonth.parse(expiry.trim(), EXPIRY); }
        catch (RuntimeException e) { throw new BusinessException("Η λήξη πρέπει να είναι της μορφής ΜΜ/ΕΕ"); }
        if (exp.isBefore(today)) throw new BusinessException("Η κάρτα έχει λήξει");
        if (holder == null || holder.isBlank()) throw new BusinessException("Το όνομα κατόχου είναι υποχρεωτικό");
        String brand = digits.startsWith("4") ? "VISA" : digits.startsWith("5") ? "Mastercard" : "Κάρτα";
        String id = ids.nextId("PM");
        PaymentMethod m = new CardMethod(id, holder.trim().toUpperCase(), brand, digits.substring(digits.length() - 4),
                expiry.trim(), "tok_" + id);
        c.addPaymentMethod(m);
        customers.save(c);
        return m;
    }

    public PaymentMethod addIris(Customer c, String mobile, String bank) {
        String m = mobile == null ? "" : mobile.replaceAll("\\s", "");
        if (!m.matches("69\\d{8}")) throw new BusinessException("Το κινητό πρέπει να έχει 10 ψηφία και να ξεκινά από 69");
        if (bank == null || bank.isBlank()) throw new BusinessException("Επιλέξτε τράπεζα");
        PaymentMethod pm = new IrisMethod(ids.nextId("PM"), m, bank.trim());
        c.addPaymentMethod(pm);
        customers.save(c);
        return pm;
    }

    public void removePaymentMethod(Customer c, String methodId) {
        if (!c.removePaymentMethod(methodId)) throw new BusinessException("Η μέθοδος πληρωμής δεν βρέθηκε");
        customers.save(c);
    }

    static boolean luhn(String digits) {
        int sum = 0;
        boolean dbl = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (dbl) { d *= 2; if (d > 9) d -= 9; }
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }
}
