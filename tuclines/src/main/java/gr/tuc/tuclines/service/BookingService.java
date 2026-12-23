package gr.tuc.tuclines.service;

import gr.tuc.tuclines.booking.BookingBuilder;
import gr.tuc.tuclines.dao.BookingDao;
import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.dao.SailingDao;
import gr.tuc.tuclines.dao.VesselDao;
import gr.tuc.tuclines.event.BookingChanged;
import gr.tuc.tuclines.event.EventBus;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.Vessel;
import gr.tuc.tuclines.pricing.PriceBreakdown;
import gr.tuc.tuclines.pricing.PricingService;
import gr.tuc.tuclines.validation.ValidationChainFactory;
import gr.tuc.tuclines.validation.ValidationContext;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Προσωρινή κράτηση (UC-C04) και αυτόματη λήξη (ΚΠ-ΧΩΡ-3). Κοινό για πελάτες και πρακτορεία. */
public class BookingService {
    private static final Set<BookingStatus> PURCHASED = Set.of(BookingStatus.ISSUED, BookingStatus.CHECKED_IN, BookingStatus.COMPLETED);

    private final SailingDao sailings;
    private final VesselDao vessels;
    private final BookingDao bookings;
    private final InventoryService inventory;
    private final PricingService pricing;
    private final IdGenerator ids;
    private final EventBus bus;

    public BookingService(SailingDao sailings, VesselDao vessels, BookingDao bookings, InventoryService inventory,
                          PricingService pricing, IdGenerator ids, EventBus bus) {
        this.sailings = sailings; this.vessels = vessels; this.bookings = bookings; this.inventory = inventory;
        this.pricing = pricing; this.ids = ids; this.bus = bus;
    }

    public Sailing sailing(String id) {
        return sailings.findById(id).orElseThrow(() -> new BusinessException("Άγνωστο δρομολόγιο " + id));
    }

    public Vessel vessel(Sailing s) {
        return vessels.findById(s.getVesselId()).orElseThrow(() -> new IllegalStateException("Άγνωστο πλοίο " + s.getVesselId()));
    }

    public Booking booking(String id) {
        return bookings.findById(id).orElseThrow(() -> new BusinessException("Άγνωστη κράτηση " + id));
    }

    /** Ξεκινά νέα κράτηση για ένα δρομολόγιο. */
    public BookingBuilder newBooking(String sailingId, LocalDateTime now) {
        Sailing s = sailing(sailingId);
        return BookingBuilder.forSailing(s, vessel(s), ids, now);
    }

    /** Προεπισκόπηση τιμής (οθόνη §7.5) χωρίς δέσμευση θέσεων. */
    public PriceBreakdown quote(BookingBuilder b) {
        return pricing.quote(b.sailing(), b.previewPassengers(), b.previewVehicles(), b.promoCode(), isFirstPurchase(b.customerId()));
    }

    /** WELCOME10: ο πελάτης δεν έχει αγοράσει ποτέ εισιτήριο. */
    public boolean isFirstPurchase(String customerId) {
        if (customerId == null) return false;
        return bookings.findByCustomer(customerId).stream()
                .noneMatch(b -> PURCHASED.contains(b.getStatus()) || (b.getStatus() == BookingStatus.CANCELLED && b.getPaymentMethodId() != null));
    }

    /**
     * Ελέγχει, τιμολογεί και δεσμεύει ατομικά. Αν αποτύχει οτιδήποτε, δεν δεσμεύεται τίποτα.
     * @throws BusinessException με μήνυμα για τον χρήστη
     */
    public Booking hold(BookingBuilder builder) {
        Sailing s = builder.sailing();
        return inventory.withSailing(s.getId(), () -> {
            Booking b = builder.build();
            ValidationChainFactory.hold().validate(ValidationContext.of(b, s, b.getCreatedAt()));
            PriceBreakdown price = pricing.quote(s, b.getPassengers(), b.getVehicles(), b.getPromoCode(), isFirstPurchase(b.getCustomerId()));
            b.applyPricing(price.total(), price.perItem());
            s.getInventory().reserve(b.getAllocations());
            sailings.save(s);
            bookings.save(b);
            bus.publish(new BookingChanged(b, null, BookingStatus.PROVISIONAL, b.getCreatedAt()));
            return b;
        });
    }

    /**
     * Εφαρμογή (ή αφαίρεση, με κενό κωδικό) κωδικού προσφοράς σε προσωρινή κράτηση — οθόνη §7.5.
     * @throws gr.tuc.tuclines.pricing.InvalidPromoCodeException αν ο κωδικός δεν ισχύει· η κράτηση μένει ως είχε
     */
    public PriceBreakdown applyPromoCode(String bookingId, String customerId, String code, LocalDateTime now) {
        Booking pre = booking(bookingId);
        return inventory.withSailing(pre.getSailingId(), () -> {
            Booking b = booking(bookingId);
            if (!customerId.equals(b.getCustomerId())) throw new BusinessException("Η κράτηση δεν ανήκει σε αυτόν τον πελάτη");
            if (b.getStatus() != BookingStatus.PROVISIONAL || b.isHoldExpiredAt(now))
                throw new BusinessException("Ο κωδικός εφαρμόζεται μόνο σε ενεργή προσωρινή κράτηση");
            String c = code == null || code.isBlank() ? null : code.trim().toUpperCase();
            PriceBreakdown price = pricing.quote(sailing(b.getSailingId()), b.getPassengers(), b.getVehicles(), c, isFirstPurchase(customerId));
            b.setPromoCode(c);
            b.applyPricing(price.total(), price.perItem());
            bookings.save(b);
            return price;
        });
    }

    /** Ανάλυση τιμής μιας υπάρχουσας κράτησης (για εμφάνιση). */
    public PriceBreakdown breakdown(Booking b) {
        try {
            return pricing.quote(sailing(b.getSailingId()), b.getPassengers(), b.getVehicles(), b.getPromoCode(),
                    b.getCustomerId() != null && b.getStatus() == BookingStatus.PROVISIONAL && isFirstPurchase(b.getCustomerId()));
        } catch (gr.tuc.tuclines.pricing.InvalidPromoCodeException e) {
            return pricing.quote(sailing(b.getSailingId()), b.getPassengers(), b.getVehicles(), null, false);
        }
    }

    /** Ελεύθερες αριθμημένες θέσεις ή καμπίνες μιας αναχώρησης, για επιλογή στην οθόνη §7.4. */
    public List<String> availableUnits(String sailingId, gr.tuc.tuclines.model.SeatCategory category) {
        Sailing s = sailing(sailingId);
        return vessel(s).getUnits().stream()
                .filter(u -> u.getCategory() == category && !s.getInventory().isUnitTaken(u.getId()))
                .map(gr.tuc.tuclines.model.SeatUnit::getId).toList();
    }

    /** Λήγουν οι προσωρινές κρατήσεις με προθεσμία ≤ now και αποδεσμεύονται οι θέσεις τους. */
    public List<Booking> expireHolds(LocalDateTime now) { return expireHolds(now, b -> false); }

    /**
     * Όπως η expireHolds(now), αλλά αφήνει τις κρατήσεις για τις οποίες ισχύει το keep
     * (στην προσομοίωση: δεσμεύσεις πρακτορείων με εμπρόθεσμο ISSUE στην ίδια παρτίδα αιτημάτων).
     */
    public List<Booking> expireHolds(LocalDateTime now, Predicate<Booking> keep) {
        List<Booking> expired = new ArrayList<>();
        for (Booking candidate : bookings.findExpiredHolds(now)) {
            if (keep.test(candidate)) continue;
            inventory.withSailing(candidate.getSailingId(), () -> {
                Booking b = booking(candidate.getId());
                if (!b.isHoldExpiredAt(now)) return;   // πληρώθηκε στο μεταξύ
                close(b, sailing(b.getSailingId()), BookingStatus.EXPIRED, now);
                expired.add(b);
            });
        }
        return expired;
    }

    /** Κλείνει κράτηση που κρατά χωρητικότητα: αποδέσμευση, νέα κατάσταση, αποθήκευση, γεγονός. */
    void close(Booking b, Sailing s, BookingStatus to, LocalDateTime now) {
        inventory.release(b, s);
        BookingStatus from = b.transitionTo(to);
        sailings.save(s);
        bookings.save(b);
        bus.publish(new BookingChanged(b, from, to, now));
    }

    void changeStatus(Booking b, BookingStatus to, LocalDateTime now) {
        BookingStatus from = b.transitionTo(to);
        bookings.save(b);
        bus.publish(new BookingChanged(b, from, to, now));
    }

    void saveAll(Booking b, Sailing... touched) {
        for (Sailing s : touched) sailings.save(s);
        bookings.save(b);
        bus.publish(new BookingChanged(b, b.getStatus(), b.getStatus(), b.getCreatedAt()));
    }

    public List<Booking> forCustomer(String customerId) { return bookings.findByCustomer(customerId); }
    public List<Booking> forSailing(String sailingId) { return bookings.findBySailing(sailingId); }
}
