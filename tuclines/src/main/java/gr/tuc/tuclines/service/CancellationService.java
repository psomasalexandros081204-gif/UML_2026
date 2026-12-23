package gr.tuc.tuclines.service;

import gr.tuc.tuclines.model.Agency;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingSource;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;
import gr.tuc.tuclines.notification.Messages;
import gr.tuc.tuclines.notification.NotificationService;
import gr.tuc.tuclines.policy.PolicyRegistry;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Ακυρώσεις κρατήσεων: από πελάτη (UC-C08), από πρακτορείο, και μαζικά όταν ακυρώνεται δρομολόγιο. */
public class CancellationService {
    /** Αποτέλεσμα για την οθόνη ακύρωσης. */
    public record CancellationResult(BigDecimal refundRatio, BigDecimal refundAmount, String message) { }

    private final BookingService bookings;
    private final InventoryService inventory;
    private final TicketIssuer tickets;
    private final RefundService refunds;
    private final PolicyRegistry policies;
    private final NotificationService notifications;

    public CancellationService(BookingService bookings, InventoryService inventory, TicketIssuer tickets, RefundService refunds,
                               PolicyRegistry policies, NotificationService notifications) {
        this.bookings = bookings; this.inventory = inventory; this.tickets = tickets; this.refunds = refunds;
        this.policies = policies; this.notifications = notifications;
    }

    /** Προεπισκόπηση: πόσα θα επιστραφούν αν ακυρωθεί τώρα (για επιβεβαίωση στην οθόνη). */
    public CancellationResult preview(String bookingId, LocalDateTime now) {
        Booking b = bookings.booking(bookingId);
        if (b.getStatus() == BookingStatus.PROVISIONAL) return new CancellationResult(BigDecimal.ZERO, BigDecimal.ZERO, "Η προσωρινή κράτηση ακυρώνεται χωρίς χρέωση");
        BigDecimal ratio = policies.customerRefund().refundRatio(b, bookings.sailing(b.getSailingId()), now);
        return new CancellationResult(ratio, amount(b.getTotalAmount(), ratio), policies.customerRefund().name());
    }


    /** Δήλωση πωλήσεων στην Agency Service (προαιρετικό: χωρίς αυτό δεν δηλώνεται τίποτα). */
    private SalesReporter sales;
    public void setSalesReporter(SalesReporter s) { this.sales = s; }

    public CancellationResult cancelByCustomer(String bookingId, String customerId, LocalDateTime now) {
        Booking pre = bookings.booking(bookingId);
        if (!customerId.equals(pre.getCustomerId())) throw new BusinessException("Η κράτηση δεν ανήκει σε αυτόν τον πελάτη");
        CancellationResult r = inventory.withSailing(pre.getSailingId(), () -> {
            Booking b = bookings.booking(bookingId);
            Sailing s = bookings.sailing(b.getSailingId());
            requireCancellable(b, s);
            if (b.getStatus() == BookingStatus.PROVISIONAL) {
                bookings.close(b, s, BookingStatus.CANCELLED, now);
                return new CancellationResult(BigDecimal.ZERO, BigDecimal.ZERO, "Η προσωρινή κράτηση ακυρώθηκε");
            }
            BigDecimal ratio = policies.customerRefund().refundRatio(b, s, now);
            BigDecimal refund = amount(b.getTotalAmount(), ratio);
            if (sales != null) sales.cancelled(b, b.getSailingId(), now);
            tickets.cancelAll(b);
            bookings.close(b, s, BookingStatus.CANCELLED, now);
            if (refund.signum() > 0) refunds.enqueueCustomerRefund(b, refund, now);
            notifications.notify(b, false, now, snd -> new Messages.BookingCancelled(snd, b.getId(), refund));
            return new CancellationResult(ratio, refund, "Η κράτηση ακυρώθηκε");
        });
        refunds.processPending(now);
        return r;
    }

    /** Ακύρωση εισιτηρίου πρακτορείου: πίστωση του καθαρού ποσού επί το ποσοστό της πολιτικής (ΚΠ-ΠΡΑ-4). */
    public CancellationResult cancelByAgency(Booking pre, Agency agency, LocalDateTime now) {
        return inventory.withSailing(pre.getSailingId(), () -> {
            Booking b = bookings.booking(pre.getId());
            Sailing s = bookings.sailing(b.getSailingId());
            requireCancellable(b, s);
            if (b.getStatus() == BookingStatus.PROVISIONAL) {
                bookings.close(b, s, BookingStatus.CANCELLED, now);
                return new CancellationResult(BigDecimal.ZERO, BigDecimal.ZERO, "Η προσωρινή κράτηση ακυρώθηκε");
            }
            BigDecimal ratio = policies.customerRefund().refundRatio(b, s, now);
            BigDecimal credit = amount(refunds.agencyDebitedAmount(b.getId()), ratio);
            tickets.cancelAll(b);
            bookings.close(b, s, BookingStatus.CANCELLED, now);
            if (credit.signum() > 0) refunds.enqueueAgencyCredit(b, credit, now);
            return new CancellationResult(ratio, credit, "Ακυρώθηκε· πίστωση " + Text.eur(credit) + " (" + percent(ratio) + ")");
        });
    }

    /**
     * Ακύρωση δρομολογίου (ΚΠ-ΑΚΥ-2): όλες οι κρατήσεις κλείνουν και μπαίνει στην ουρά πλήρης επιστροφή.
     * Καλείται από τον ακροατή του γεγονότος ακύρωσης, μέσα στο lock του δρομολογίου.
     */
    public List<Booking> cancelAllForSailing(Sailing s, LocalDateTime now) {
        return inventory.withSailing(s.getId(), () -> {
            List<Booking> affected = new ArrayList<>();
            for (Booking b : bookings.forSailing(s.getId())) {
                if (!b.getStatus().holdsCapacity()) continue;
                boolean paid = b.getStatus() != BookingStatus.PROVISIONAL;
                if (paid) tickets.cancelAll(b);
                bookings.close(b, s, BookingStatus.CANCELLED, now);
                if (paid) {
                    BigDecimal full = policies.companyCancellation().refundRatio(b, s, now);
                    if (b.getSource() == BookingSource.CUSTOMER) refunds.enqueueCustomerRefund(b, amount(b.getTotalAmount(), full), now);
                    else refunds.enqueueAgencyCredit(b, amount(refunds.agencyDebitedAmount(b.getId()), full), now);
                }
                affected.add(b);
            }
            return affected;
        });
    }

    private static void requireCancellable(Booking b, Sailing s) {
        if (!b.getStatus().holdsCapacity()) throw new BusinessException("Η κράτηση δεν μπορεί να ακυρωθεί (" + b.getStatus().label() + ")");
        if (s.getStatus() == SailingStatus.DEPARTED || s.getStatus().isFinal())
            throw new BusinessException("Το δρομολόγιο έχει ήδη " + s.getStatus().label().toLowerCase());
    }

    private static BigDecimal amount(BigDecimal total, BigDecimal ratio) {
        return total.multiply(ratio).setScale(2, RoundingMode.HALF_UP);
    }

    private static String percent(BigDecimal ratio) { return ratio.movePointRight(2).stripTrailingZeros().toPlainString() + "%"; }
}
