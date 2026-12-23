package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.BookingDao;
import gr.tuc.tuclines.dao.CustomerDao;
import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.dao.TransactionDao;
import gr.tuc.tuclines.external.payment.PaymentGatewayFactory;
import gr.tuc.tuclines.external.payment.PaymentResult;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.PaymentMethod;
import gr.tuc.tuclines.model.TxStatus;
import gr.tuc.tuclines.model.TxType;
import gr.tuc.tuclines.notification.Messages;
import gr.tuc.tuclines.notification.NotificationService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Επιστροφές χρημάτων (FR-11, FR-12, ΚΠ-ΑΚΥ-2, ΚΠ-ΠΡΑ-4). Μπαίνουν πρώτα σε ουρά ως PENDING και
 * εκτελούνται στο βήμα 7 της προσομοίωσης (ή αμέσως μετά από ενέργεια χρήστη). Μια αποτυχημένη
 * επιστροφή μένει FAILED και ξαναδοκιμάζεται στο επόμενο βήμα (§8.5), έως MAX_ATTEMPTS φορές.
 */
public class RefundService {
    public static final int MAX_ATTEMPTS = 5;

    private final TransactionDao transactions;
    private final BookingDao bookings;
    private final CustomerDao customers;
    private final PaymentGatewayFactory gateways;
    private final WalletService wallets;
    private final NotificationService notifications;
    private final IdGenerator ids;

    public RefundService(TransactionDao transactions, BookingDao bookings, CustomerDao customers, PaymentGatewayFactory gateways,
                         WalletService wallets, NotificationService notifications, IdGenerator ids) {
        this.transactions = transactions; this.bookings = bookings; this.customers = customers; this.gateways = gateways;
        this.wallets = wallets; this.notifications = notifications; this.ids = ids;
    }

    /** Επιστροφή σε πελάτη, στο αρχικό μέσο πληρωμής. */
    public FinancialTransaction enqueueCustomerRefund(Booking b, BigDecimal amount, LocalDateTime now) {
        FinancialTransaction tx = new FinancialTransaction(ids.nextId("TX"), TxType.REFUND, amount, b.getId(),
                b.getCustomerId(), null, b.getPaymentMethodId(), now);
        transactions.save(tx);
        return tx;
    }

    /** Πίστωση wallet πρακτορείου. */
    public FinancialTransaction enqueueAgencyCredit(Booking b, BigDecimal amount, LocalDateTime now) {
        FinancialTransaction tx = new FinancialTransaction(ids.nextId("TX"), TxType.AGENCY_CREDIT, amount, b.getId(),
                null, b.getAgencyId(), null, now);
        transactions.save(tx);
        return tx;
    }

    /** Το καθαρό ποσό που χρεώθηκε το πρακτορείο για μια κράτηση. */
    public BigDecimal agencyDebitedAmount(String bookingId) {
        return transactions.findByBooking(bookingId).stream()
                .filter(t -> t.getType() == TxType.AGENCY_DEBIT && t.getStatus() == TxStatus.SUCCESS)
                .map(FinancialTransaction::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Εκτελεί όσες επιστροφές εκκρεμούν ή απέτυχαν. Επιστρέφει όσες επιχειρήθηκαν, με σταθερή σειρά. */
    public synchronized List<FinancialTransaction> processPending(LocalDateTime now) {
        List<FinancialTransaction> due = new ArrayList<>(transactions.findByStatus(TxStatus.PENDING));
        transactions.findByStatus(TxStatus.FAILED).stream().filter(t -> t.getAttempts() < MAX_ATTEMPTS).forEach(due::add);
        due.removeIf(t -> t.getType() != TxType.REFUND && t.getType() != TxType.AGENCY_CREDIT);
        due.sort(Comparator.comparing(FinancialTransaction::getId));
        for (FinancialTransaction tx : due) {
            if (tx.getType() == TxType.REFUND) refundCustomer(tx, now); else creditAgency(tx, now);
            transactions.save(tx);
        }
        return due;
    }

    private void refundCustomer(FinancialTransaction tx, LocalDateTime now) {
        Booking b = bookings.findById(tx.getBookingId()).orElseThrow();
        Optional<FinancialTransaction> charge = transactions.findByBooking(b.getId()).stream()
                .filter(t -> t.getType() == TxType.CHARGE && t.getStatus() == TxStatus.SUCCESS).findFirst();
        Optional<PaymentMethod> method = customers.findById(tx.getCustomerId()).flatMap(c -> c.findPaymentMethod(tx.getPaymentMethodId()));
        if (charge.isEmpty() || method.isEmpty()) { tx.markFailed("Δεν βρέθηκε η αρχική πληρωμή ή η μέθοδος πληρωμής", now); return; }
        PaymentResult r = "ZERO".equals(charge.get().getGatewayRef()) ? PaymentResult.ok("ZERO")
                : gateways.forMethod(method.get()).refund(charge.get().getGatewayRef(), tx.getAmount(), method.get(), tx.getId());
        if (r.success()) {
            tx.markSuccess(r.gatewayRef(), now);
            notifications.notify(b, false, now, s -> new Messages.RefundNotice(s, b.getId(), tx.getAmount()));
        } else {
            tx.markFailed(r.message(), now);
        }
    }

    private void creditAgency(FinancialTransaction tx, LocalDateTime now) {
        wallets.credit(wallets.agency(tx.getAgencyId()), tx.getAmount());
        tx.markSuccess(null, now);
    }

    public List<FinancialTransaction> forBooking(String bookingId) { return transactions.findByBooking(bookingId); }

    /** Χρήσιμο για την οθόνη «Οι κρατήσεις μου». */
    public Optional<Customer> customerOf(FinancialTransaction tx) { return customers.findById(tx.getCustomerId()); }
}
