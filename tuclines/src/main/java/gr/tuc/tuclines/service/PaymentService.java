package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.CustomerDao;
import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.dao.TransactionDao;
import gr.tuc.tuclines.external.payment.PaymentGatewayFactory;
import gr.tuc.tuclines.external.payment.PaymentResult;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.PaymentMethod;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.Ticket;
import gr.tuc.tuclines.model.TxType;
import gr.tuc.tuclines.notification.Messages;
import gr.tuc.tuclines.notification.NotificationService;
import gr.tuc.tuclines.validation.ValidationChainFactory;
import gr.tuc.tuclines.validation.ValidationContext;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Πληρωμή και έκδοση από πελάτη (UC-C06). Τρέχει μέσα στο lock του δρομολογίου, ώστε η
 * προσωρινή κράτηση να μη λήξει την ώρα της πληρωμής. Αποτυχία πληρωμής δεν αλλάζει την κράτηση:
 * ο πελάτης μπορεί να ξαναδοκιμάσει μέχρι τη λήξη.
 */
public class PaymentService {
    /** Αποτέλεσμα για την οθόνη πληρωμής. */
    public record IssueResult(boolean success, String message, List<Ticket> tickets) { }

    private final BookingService bookings;
    private final CustomerDao customers;
    private final TransactionDao transactions;
    private final PaymentGatewayFactory gateways;
    private final InventoryService inventory;
    private final TicketIssuer tickets;
    private final NotificationService notifications;
    private final RouteNames routes;
    private final IdGenerator ids;

    public PaymentService(BookingService bookings, CustomerDao customers, TransactionDao transactions,
                          PaymentGatewayFactory gateways, InventoryService inventory, TicketIssuer tickets,
                          NotificationService notifications, RouteNames routes, IdGenerator ids) {
        this.bookings = bookings; this.customers = customers; this.transactions = transactions; this.gateways = gateways;
        this.inventory = inventory; this.tickets = tickets; this.notifications = notifications; this.routes = routes; this.ids = ids;
    }


    /** Δήλωση πωλήσεων στην Agency Service (προαιρετικό: χωρίς αυτό δεν δηλώνεται τίποτα). */
    private SalesReporter sales;
    public void setSalesReporter(SalesReporter s) { this.sales = s; }

    public IssueResult payAndIssue(String bookingId, String customerId, String paymentMethodId, LocalDateTime now) {
        Booking pre = bookings.booking(bookingId);
        return inventory.withSailing(pre.getSailingId(), () -> {
            Booking b = bookings.booking(bookingId);
            Sailing s = bookings.sailing(b.getSailingId());
            Customer c = customers.findById(customerId).orElseThrow(() -> new BusinessException("Άγνωστος πελάτης"));
            PaymentMethod m = c.findPaymentMethod(paymentMethodId).orElse(null);
            ValidationChainFactory.customerIssue().validate(ValidationContext.of(b, s, now).withCustomer(c, m));

            FinancialTransaction tx = new FinancialTransaction(ids.nextId("TX"), TxType.CHARGE, b.getTotalAmount(),
                    b.getId(), c.getId(), null, m.getId(), now);
            PaymentResult r = b.getTotalAmount().signum() == 0 ? PaymentResult.ok("ZERO")
                    : gateways.forMethod(m).charge(b.getTotalAmount(), m, b.getId());
            if (!r.success()) {
                tx.markFailed(r.message(), now);
                transactions.save(tx);
                notifications.notify(b, false, now, sender -> new Messages.PaymentFailed(sender, b.getId(), b.getTotalAmount(),
                        m.toString(), r.message(), b.getExpiresAt()));
                return new IssueResult(false, r.message(), List.of());
            }
            tx.markSuccess(r.gatewayRef(), now);
            transactions.save(tx);
            b.setPaymentMethodId(m.getId());
            List<Ticket> issued = tickets.issue(b, now);
            bookings.changeStatus(b, BookingStatus.ISSUED, now);
            if (sales != null) sales.sold(b, b.getSailingId(), now);
            notifications.notify(b, false, now, sender -> new Messages.BookingConfirmation(sender, b.getId(),
                    routes.of(s), s.getScheduledDeparture(), b.getTotalAmount()));
            return new IssueResult(true, "Τα εισιτήρια εκδόθηκαν", issued);
        });
    }
}
