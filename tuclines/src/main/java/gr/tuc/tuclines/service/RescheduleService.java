package gr.tuc.tuclines.service;

import gr.tuc.tuclines.booking.SeatAllocator;
import gr.tuc.tuclines.dao.CustomerDao;
import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.dao.TransactionDao;
import gr.tuc.tuclines.external.payment.PaymentGatewayFactory;
import gr.tuc.tuclines.external.payment.PaymentResult;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.PaymentMethod;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;
import gr.tuc.tuclines.model.TxType;
import gr.tuc.tuclines.model.Vehicle;
import gr.tuc.tuclines.notification.Messages;
import gr.tuc.tuclines.notification.NotificationService;
import gr.tuc.tuclines.pricing.InvalidPromoCodeException;
import gr.tuc.tuclines.pricing.PriceBreakdown;
import gr.tuc.tuclines.pricing.PricingService;
import gr.tuc.tuclines.validation.Handlers;
import gr.tuc.tuclines.validation.ValidationContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Αλλαγή ημερομηνίας (UC-C09, ΚΠ-ΑΚΥ-3 όπως εξειδικεύτηκε στην §2.12): πριν ανοίξει το check-in,
 * ίδια σύνδεση, χωρίς τέλος αλλαγής· η διαφορά ναύλου χρεώνεται ή επιστρέφεται στο αρχικό μέσο.
 * Όλα γίνονται μέσα στα locks και των δύο δρομολογίων: ή μεταφέρεται ολόκληρη η κράτηση ή τίποτα.
 */
public class RescheduleService {
    public record RescheduleResult(BigDecimal fareDifference, String message) { }

    private final BookingService bookings;
    private final InventoryService inventory;
    private final PricingService pricing;
    private final CustomerDao customers;
    private final TransactionDao transactions;
    private final PaymentGatewayFactory gateways;
    private final TicketIssuer tickets;
    private final RefundService refunds;
    private final NotificationService notifications;
    private final RouteNames routes;
    private final IdGenerator ids;

    public RescheduleService(BookingService bookings, InventoryService inventory, PricingService pricing, CustomerDao customers,
                             TransactionDao transactions, PaymentGatewayFactory gateways, TicketIssuer tickets,
                             RefundService refunds, NotificationService notifications, RouteNames routes, IdGenerator ids) {
        this.bookings = bookings; this.inventory = inventory; this.pricing = pricing; this.customers = customers;
        this.transactions = transactions; this.gateways = gateways; this.tickets = tickets; this.refunds = refunds;
        this.notifications = notifications; this.routes = routes; this.ids = ids;
    }

    /** Εναλλακτικές αναχωρήσεις της ίδιας σύνδεσης (για την οθόνη επιλογής). */
    public List<Sailing> alternatives(String bookingId, List<Sailing> candidates, LocalDateTime now) {
        Booking b = bookings.booking(bookingId);
        Sailing current = bookings.sailing(b.getSailingId());
        List<Sailing> out = new ArrayList<>();
        for (Sailing s : candidates) {
            if (s.getId().equals(current.getId())) continue;
            if (!s.getOriginPortId().equals(current.getOriginPortId()) || !s.getDestinationPortId().equals(current.getDestinationPortId())) continue;
            if (s.getStatus().isBookable() && now.isBefore(s.effectiveDeparture().minusHours(1))) out.add(s);
        }
        return out;
    }

    /** Προεπισκόπηση διαφοράς ναύλου χωρίς καμία αλλαγή (οθόνη §7.9). */
    public RescheduleResult preview(String bookingId, String customerId, String targetSailingId, LocalDateTime now) {
        Booking b = bookings.booking(bookingId);
        Sailing from = bookings.sailing(b.getSailingId());
        Sailing to = bookings.sailing(targetSailingId);
        check(b, from, to, customerId, now);
        List<Passenger> moved = b.getPassengers().stream()
                .map(p -> new Passenger(p.getId(), p.getFullName(), p.getAge(), p.getDiscount(), p.getSeatCategory(), null)).toList();
        SeatAllocator.Plan plan = SeatAllocator.plan(bookings.vessel(to), to.getInventory(),
                moved.stream().map(p -> new SeatAllocator.SeatRequest(p.getSeatCategory(), null)).toList(),
                b.getVehicles().stream().map(Vehicle::getType).toList());
        String problem = to.getInventory().firstProblem(plan.allocations());
        if (problem != null) throw new BusinessException(problem);
        PriceBreakdown price;
        try { price = pricing.quote(to, moved, b.getVehicles(), b.getPromoCode(), true); }
        catch (InvalidPromoCodeException e) { price = pricing.quote(to, moved, b.getVehicles(), null, true); }
        BigDecimal diff = price.total().subtract(b.getTotalAmount());
        String msg = diff.signum() == 0 ? "Χωρίς διαφορά ναύλου" : diff.signum() > 0 ? "Χρέωση διαφοράς " + Text.eur(diff)
                : "Επιστροφή διαφοράς " + Text.eur(diff.negate());
        return new RescheduleResult(diff, msg);
    }


    /** Δήλωση πωλήσεων στην Agency Service (προαιρετικό: χωρίς αυτό δεν δηλώνεται τίποτα). */
    private SalesReporter sales;
    public void setSalesReporter(SalesReporter s) { this.sales = s; }

    public RescheduleResult move(String bookingId, String customerId, String targetSailingId, LocalDateTime now) {
        Booking pre = bookings.booking(bookingId);
        RescheduleResult result = inventory.withSailings(pre.getSailingId(), targetSailingId, () -> {
            Booking b = bookings.booking(bookingId);
            Sailing from = bookings.sailing(b.getSailingId());
            Sailing to = bookings.sailing(targetSailingId);
            Customer c = customers.findById(customerId).orElseThrow(() -> new BusinessException("Άγνωστος πελάτης"));
            check(b, from, to, customerId, now);

            // Νέες θέσεις στο νέο δρομολόγιο (οι αριθμοί θέσεων δεν μεταφέρονται)
            SeatAllocator.Plan plan = SeatAllocator.plan(bookings.vessel(to), to.getInventory(),
                    b.getPassengers().stream().map(p -> new SeatAllocator.SeatRequest(p.getSeatCategory(), null)).toList(),
                    b.getVehicles().stream().map(Vehicle::getType).toList());
            String problem = to.getInventory().firstProblem(plan.allocations());
            if (problem != null) throw new BusinessException(problem);

            List<Passenger> moved = new ArrayList<>();
            for (int i = 0; i < b.getPassengers().size(); i++) {
                Passenger p = b.getPassengers().get(i);
                moved.add(new Passenger(p.getId(), p.getFullName(), p.getAge(), p.getDiscount(), p.getSeatCategory(), plan.unitPerPassenger().get(i)));
            }
            PriceBreakdown price;
            try {
                price = pricing.quote(to, moved, b.getVehicles(), b.getPromoCode(), true);
            } catch (InvalidPromoCodeException e) {   // π.χ. SAVE5 κάτω από 40 € στη νέα τιμή
                price = pricing.quote(to, moved, b.getVehicles(), null, true);
            }
            BigDecimal diff = price.total().subtract(b.getTotalAmount());

            PaymentMethod m = c.findPaymentMethod(b.getPaymentMethodId())
                    .orElseThrow(() -> new BusinessException("Η αρχική μέθοδος πληρωμής δεν υπάρχει πια στο προφίλ"));
            if (diff.signum() > 0) {
                FinancialTransaction tx = new FinancialTransaction(ids.nextId("TX"), TxType.CHARGE, diff, b.getId(), c.getId(), null, m.getId(), now);
                PaymentResult r = gateways.forMethod(m).charge(diff, m, b.getId());
                if (!r.success()) { tx.markFailed(r.message(), now); transactions.save(tx); throw new BusinessException(r.message()); }
                tx.markSuccess(r.gatewayRef(), now);
                transactions.save(tx);
            }

            if (sales != null) sales.cancelled(b, from.getId(), now);
            to.getInventory().reserve(plan.allocations());
            inventory.release(b, from);
            tickets.cancelAll(b);
            for (int i = 0; i < b.getPassengers().size(); i++) {
                Passenger p = b.getPassengers().get(i);
                p.assignUnit(p.getSeatCategory(), plan.unitPerPassenger().get(i));
            }
            b.moveTo(to.getId(), plan.allocations());
            b.applyPricing(price.total(), price.perItem());
            tickets.issue(b, now);
            if (sales != null) sales.sold(b, to.getId(), now);
            if (diff.signum() < 0) refunds.enqueueCustomerRefund(b, diff.negate(), now);
            bookings.saveAll(b, from, to);
            notifications.notify(b, false, now, s -> new Messages.BookingConfirmation(s, b.getId(), routes.of(to),
                    to.getScheduledDeparture(), b.getTotalAmount()));
            String msg = diff.signum() == 0 ? "Η ημερομηνία άλλαξε χωρίς χρέωση"
                    : diff.signum() > 0 ? "Η ημερομηνία άλλαξε· χρεώθηκε διαφορά " + Text.eur(diff)
                    : "Η ημερομηνία άλλαξε· επιστρέφεται διαφορά " + Text.eur(diff.negate());
            return new RescheduleResult(diff, msg);
        });
        refunds.processPending(now);
        return result;
    }

    private static void check(Booking b, Sailing from, Sailing to, String customerId, LocalDateTime now) {
        if (!customerId.equals(b.getCustomerId())) throw new BusinessException("Η κράτηση δεν ανήκει σε αυτόν τον πελάτη");
        if (b.getStatus() != BookingStatus.ISSUED) throw new BusinessException("Αλλαγή ημερομηνίας μόνο για εκδομένα εισιτήρια χωρίς check-in");
        boolean beforeCheckIn = (from.getStatus() == SailingStatus.SCHEDULED || from.getStatus() == SailingStatus.DELAYED)
                && now.isBefore(from.effectiveDeparture().minusHours(2));
        if (!beforeCheckIn) throw new BusinessException("Η αλλαγή ημερομηνίας επιτρέπεται μόνο πριν ανοίξει το check-in");
        if (from.getId().equals(to.getId())) throw new BusinessException("Επιλέξτε διαφορετικό δρομολόγιο");
        if (!from.getOriginPortId().equals(to.getOriginPortId()) || !from.getDestinationPortId().equals(to.getDestinationPortId()))
            throw new BusinessException("Το νέο δρομολόγιο πρέπει να είναι στην ίδια σύνδεση");
        new Handlers.SailingBookable().validate(ValidationContext.of(b, to, now));
    }
}
