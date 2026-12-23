package gr.tuc.tuclines.controller;

import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.booking.BookingBuilder;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingInventory;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.Ticket;
import gr.tuc.tuclines.model.Vehicle;
import gr.tuc.tuclines.model.VehicleType;
import gr.tuc.tuclines.pricing.PriceBreakdown;
import gr.tuc.tuclines.service.PaymentService;
import gr.tuc.tuclines.service.SearchService;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.Screens;
import gr.tuc.tuclines.view.UiKit;
import gr.tuc.tuclines.view.customer.BookingDetailsView;
import gr.tuc.tuclines.view.customer.PaymentView;
import gr.tuc.tuclines.view.customer.PricingView;
import gr.tuc.tuclines.view.customer.SearchView;

import java.util.ArrayList;
import java.util.List;

/**
 * Η ροή αγοράς της §7.11: Αναζήτηση (7.3) → Στοιχεία κράτησης (7.4) → Εκπτώσεις (7.5) → Πληρωμή (7.6) → Εισιτήρια.
 */
public class BookingFlowController extends Controller {
    private final SearchView search;
    private final BookingDetailsView details;
    private final PricingView pricing;
    private final PaymentView payment;
    private boolean searchInitialised;

    public BookingFlowController(AppContext ctx, Session session, MainFrame frame, SearchView search, BookingDetailsView details,
                                 PricingView pricing, PaymentView payment) {
        super(ctx, session, frame);
        this.search = search; this.details = details; this.pricing = pricing; this.payment = payment;

        frame.onShow(Screens.SEARCH, this::initSearch);
        search.onSearch(e -> runSearch());
        search.onSelect(e -> selectSailing());
        search.onOriginChanged(e -> updateDestinations());

        details.setUnitProvider(cat -> session.sailingId == null ? List.of() : ctx.bookingService.availableUnits(session.sailingId, cat));
        details.onBack(e -> nav.back(Screens.SEARCH));
        details.onCheck(e -> attempt(details, this::checkAvailability));
        details.onHold(e -> attempt(details, this::hold));

        pricing.onApply(e -> attempt(pricing, () -> {
            PriceBreakdown p = ctx.bookingService.applyPromoCode(session.bookingId, session.customerId(), pricing.code(), now());
            ctx.save();
            pricing.showPrice(p, ctx.bookingService.booking(session.bookingId).getPassengers().size());
            pricing.showSuccess(p.promoCode() == null ? "Ο κωδικός αφαιρέθηκε" : "Ο κωδικός " + p.promoCode() + " εφαρμόστηκε");
        }));
        pricing.onBack(e -> pricingBack());
        frame.onBack(Screens.PRICING, this::pricingBack);
        pricing.onNext(e -> openPayment(session.bookingId));

        payment.onPay(e -> attempt(payment, this::pay));
        payment.onMyBookings(e -> nav.show(Screens.MY_BOOKINGS));
    }

    /**
     * «Πίσω» από τη σύνοψη: αν η κράτηση μόλις δημιουργήθηκε από τα στοιχεία κράτησης, ρωτά αν θα ακυρωθεί η δέσμευση·
     * αν ο χρήστης ήρθε από «Οι κρατήσεις μου», απλώς επιστρέφει και η προσωρινή κράτηση μένει.
     */
    private void pricingBack() {
        if (nav.previous() != Screens.BOOKING_DETAILS) { nav.back(Screens.MY_BOOKINGS); return; }
        {
            if (!UiKit.confirm(pricing, "Η προσωρινή κράτηση θα ακυρωθεί και οι θέσεις θα αποδεσμευτούν. Συνέχεια;")) return;
            attempt(pricing, () -> {
                ctx.cancellationService.cancelByCustomer(session.bookingId, session.customerId(), now());
                ctx.save();
                session.bookingId = null;
                nav.back(Screens.BOOKING_DETAILS);
            });
        }
    }

    // ------------------------------------------------------------------ 7.3 Αναζήτηση

    /** Αποσύνδεση: η επόμενη σύνδεση ξεκινά την αναζήτηση από την αρχή (λιμάνια, σημερινή ημερομηνία). */
    public void resetSession() { searchInitialised = false; }

    private void initSearch() {
        if (!searchInitialised) {
            search.setPorts(ctx.ports.findAll());
            updateDestinations();
            search.setDate(now().toLocalDate());
            searchInitialised = true;
        }
        search.setMinDate(now().toLocalDate());   // η προσομοίωση μπορεί να έχει προχωρήσει από την προηγούμενη φορά
    }

    private void updateDestinations() {
        if (search.from() == null) return;
        List<String> ids = ctx.searchService.destinationsFrom(search.from().getId());
        search.setDestinations(ctx.ports.findAll().stream().filter(p -> ids.contains(p.getId())).toList());
    }

    private void runSearch() {
        attempt(search, () -> {
            if (search.from() == null || search.to() == null) throw new IllegalArgumentException("Επιλέξτε λιμάνια");
            boolean moved = search.date().isBefore(now().toLocalDate());
            if (moved) search.setMinDate(now().toLocalDate());   // παρελθούσα ημερομηνία → αναζήτηση για σήμερα
            List<SearchService.Offer> offers = ctx.searchService.search(search.from().getId(), search.to().getId(), search.date(), now());
            List<SearchView.Row> rows = new ArrayList<>();
            for (SearchService.Offer o : offers) {
                Sailing s = o.sailing();
                String status = o.bookable() ? statusText(s) : closedReason(s);
                rows.add(new SearchView.Row(s.getId(), UiKit.dateTime(s.effectiveDeparture()), UiKit.shortDateTime(s.estimatedArrival()),
                        vesselName(s), o.deck(), o.seats(), o.cabins(), o.cars(), UiKit.money(o.fromFare()), status, o.bookable()));
            }
            search.showResults(rows);
            String note = moved ? "Η ημερομηνία είχε περάσει· εμφανίζεται η σημερινή. " : "";
            long open = rows.stream().filter(SearchView.Row::bookable).count();
            if (open == 0) {
                String next = ctx.searchService.nextBookableDate(search.from().getId(), search.to().getId(), search.date(), now())
                        .map(d -> "Επόμενη ημερομηνία με διαθέσιμο δρομολόγιο: " + d.format(java.time.format.DateTimeFormatter.ofPattern("EEE dd/MM", UiKit.GREEK)) + ".")
                        .orElse("Δεν υπάρχει διαθέσιμο δρομολόγιο τις επόμενες 60 ημέρες.");
                search.showInfo(note + (rows.isEmpty() ? "Δεν υπάρχει δρομολόγιο αυτή την ημέρα. " : "Κανένα δεν δέχεται πλέον κρατήσεις. ") + next);
            }
            else search.showInfo(note + open + " από " + rows.size() + " δρομολόγια δέχονται κρατήσεις. Επιλέξτε ένα και πατήστε «Επιλογή».");
        });
    }

    private void selectSailing() {
        SearchView.Row r = search.selectedRow();
        if (r == null) { search.showError("Επιλέξτε δρομολόγιο από τα αποτελέσματα"); return; }
        if (!r.bookable()) { search.showError(closedReason(ctx.bookingService.sailing(r.sailingId()))); return; }
        session.sailingId = r.sailingId();
        session.passengers = search.passengers();
        session.vehicle = search.vehicle();
        Sailing s = ctx.bookingService.sailing(r.sailingId());
        details.start(describe(s), session.passengers, session.vehicle);
        details.showAvailability(availabilityText(s));
        nav.show(Screens.BOOKING_DETAILS);
    }

    /** Γιατί ένα δρομολόγιο δεν δέχεται κρατήσεις, σε μορφή κατανοητή από τον πελάτη. */
    private String closedReason(Sailing s) {
        if (s.getStatus().isFinal()) return statusText(s) + " · δεν δέχεται κρατήσεις";
        if (!s.getStatus().isBookable()) return statusText(s) + " · κλειστό για κρατήσεις";
        return "Οι κρατήσεις έκλεισαν (1 ώρα πριν την αναχώρηση)";
    }

    // ------------------------------------------------------------------ 7.4 Στοιχεία κράτησης

    private String availabilityText(Sailing s) {
        SailingInventory inv = s.getInventory();
        return "Διαθέσιμα: κατάστρωμα " + inv.available(SeatCategory.DECK) + " · αριθμημένες " + inv.available(SeatCategory.NUMBERED_SEAT)
                + " · καμπίνες " + inv.available(SeatCategory.CABIN) + " · ΙΧ " + inv.availableVehicles(VehicleType.CAR)
                + " · μοτοσικλέτες " + inv.availableVehicles(VehicleType.MOTORCYCLE) + " · φορτηγά " + inv.availableVehicles(VehicleType.TRUCK);
    }

    private BookingBuilder builder() {
        BookingBuilder b = ctx.bookingService.newBooking(session.sailingId, now()).customer(session.customerId());
        int i = 1;
        for (BookingDetailsView.PassengerRow p : details.passengers()) {
            if (p.name == null || p.name.isBlank()) throw new IllegalArgumentException("Συμπληρώστε το ονοματεπώνυμο του επιβάτη " + i);
            b.addPassenger(p.name, p.age, p.discount, p.seat, BookingDetailsView.AUTO.equals(p.unit) ? null : p.unit);
            i++;
        }
        for (BookingDetailsView.VehicleRow v : details.vehicles()) b.addVehicle(v.type, v.plate);
        return b;
    }

    private void checkAvailability() {
        Sailing s = ctx.bookingService.sailing(session.sailingId);
        details.showAvailability(availabilityText(s));
        BookingBuilder b = builder();
        for (BookingDetailsView.PassengerRow p : details.passengers()) {
            if (p.seat != SeatCategory.DECK && !BookingDetailsView.AUTO.equals(p.unit)
                    && !ctx.bookingService.availableUnits(session.sailingId, p.seat).contains(p.unit))
                throw new IllegalArgumentException("Η θέση " + p.unit + " δεν είναι πλέον διαθέσιμη — επιλέξτε άλλη ή «Αυτόματα»");
        }
        PriceBreakdown q = ctx.bookingService.quote(b);
        details.showSuccess("Υπάρχει διαθεσιμότητα. Εκτιμώμενο κόστος: " + UiKit.money(q.total()));
    }

    private void hold() {
        Booking b = ctx.bookingService.hold(builder());
        ctx.save();
        session.bookingId = b.getId();
        showPricing(b);
        nav.show(Screens.PRICING);
        nav.status("Προσωρινή κράτηση " + b.getId() + " έως " + UiKit.time(b.getExpiresAt()) + " (ώρα προσομοίωσης)", false);
    }

    // ------------------------------------------------------------------ 7.5 Τιμολόγηση

    void showPricing(Booking b) {
        Sailing s = ctx.bookingService.sailing(b.getSailingId());
        pricing.showBooking("Κράτηση " + b.getId() + " · " + describe(s) + " · δέσμευση έως " + UiKit.time(b.getExpiresAt()));
        pricing.showPrice(ctx.bookingService.breakdown(b), b.getPassengers().size());
        pricing.clearMessage();
    }

    // ------------------------------------------------------------------ 7.6 Πληρωμή

    void openPayment(String bookingId) {
        Booking b = ctx.bookingService.booking(bookingId);
        session.bookingId = bookingId;
        payment.resetPayButton();
        payment.showBooking(b.getId() + " · " + ctx.routes.of(ctx.bookingService.sailing(b.getSailingId())),
                UiKit.dateTime(b.getExpiresAt()) + " (ώρα προσομοίωσης)", UiKit.money(b.getTotalAmount()),
                ctx.customers.findById(session.customerId()).orElseThrow().getPaymentMethods());
        nav.show(Screens.PAYMENT);
    }

    private void pay() {
        var method = payment.selectedMethod();
        if (method == null) throw new IllegalArgumentException("Επιλέξτε τρόπο πληρωμής");
        PaymentService.IssueResult r = ctx.paymentService.payAndIssue(session.bookingId, session.customerId(), method.getId(), now());
        ctx.save();
        if (!r.success()) { payment.showFailure(r.message()); return; }
        nav.clearHistory();   // η αγορά ολοκληρώθηκε: το «Πίσω» δεν πρέπει να ξαναπηγαίνει στη σύνοψη ή στην πληρωμή
        Booking b = ctx.bookingService.booking(session.bookingId);
        payment.showTickets("Η πληρωμή ολοκληρώθηκε · εκδόθηκαν " + r.tickets().size() + " εισιτήρια για την κράτηση " + b.getId(),
                ticketRows(b, r.tickets()));
        nav.status("Τα εισιτήρια εκδόθηκαν — θα τα βρείτε και στις «Οι κρατήσεις μου»", false);
    }

    static List<PaymentView.TicketRow> ticketRows(Booking b, List<Ticket> tickets) {
        List<PaymentView.TicketRow> rows = new ArrayList<>();
        for (Ticket t : tickets) {
            if (t.getPassengerId() != null) {
                Passenger p = b.findPassenger(t.getPassengerId());
                rows.add(new PaymentView.TicketRow(t.getId(), p.getFullName(),
                        p.getSeatCategory().label() + (p.getUnitId() == null ? "" : " " + p.getUnitId()), UiKit.money(t.getAmount())));
            } else {
                Vehicle v = b.getVehicles().stream().filter(x -> x.getId().equals(t.getVehicleId())).findFirst().orElseThrow();
                rows.add(new PaymentView.TicketRow(t.getId(), v.toString(), "Γκαράζ", UiKit.money(t.getAmount())));
            }
        }
        return rows;
    }
}
