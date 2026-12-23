package gr.tuc.tuclines.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Κράτηση: ένα δρομολόγιο, ≥1 επιβάτες, προαιρετικά οχήματα. Πηγή: πελάτης XOR πρακτορείο.
 * Δημιουργείται μόνο από τον BookingBuilder (στάδιο 2), ώστε να μην υπάρχει μισοτελειωμένη.
 */
public class Booking implements Identifiable {
    private String id;
    private String sailingId;
    private BookingSource source;
    private String customerId;
    private String agencyId;
    private String agencyRef;            // αναγνωριστικό του πρακτορείου για την κράτηση
    private List<Passenger> passengers = new ArrayList<>();
    private List<Vehicle> vehicles = new ArrayList<>();
    private List<CapacityAllocation> allocations = new ArrayList<>();
    private BookingStatus status = BookingStatus.PROVISIONAL;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private String promoCode;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private String paymentMethodId;      // για επιστροφή στο αρχικό μέσο (FR-12)
    private Map<String, BigDecimal> itemPrices = new LinkedHashMap<>();  // id επιβάτη/οχήματος → τελική τιμή
    private List<AccommodationLine> agencyLines = new ArrayList<>();     // δέσμευση πρακτορείου: γραμμές του RESERVE

    public Booking() { }

    /** Κατασκευαστής για χρήση από τον builder. */
    public Booking(String id, String sailingId, BookingSource source, String customerId, String agencyId, String agencyRef,
                   List<Passenger> passengers, List<Vehicle> vehicles, List<CapacityAllocation> allocations,
                   LocalDateTime createdAt, LocalDateTime expiresAt, String promoCode) {
        if ((customerId == null) == (agencyId == null)) throw new IllegalArgumentException("Πηγή κράτησης: πελάτης XOR πρακτορείο");
        if (passengers == null || passengers.isEmpty()) throw new IllegalArgumentException("Απαιτείται τουλάχιστον ένας επιβάτης");
        this.id = id; this.sailingId = sailingId; this.source = source;
        this.customerId = customerId; this.agencyId = agencyId; this.agencyRef = agencyRef;
        this.passengers = new ArrayList<>(passengers);
        this.vehicles = vehicles == null ? new ArrayList<>() : new ArrayList<>(vehicles);
        this.allocations = new ArrayList<>(allocations);
        this.createdAt = createdAt; this.expiresAt = expiresAt; this.promoCode = promoCode;
    }

    public BookingStatus transitionTo(BookingStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new IllegalStateException("Μη επιτρεπτή μετάβαση κράτησης " + id + ": " + status + " → " + next);
        }
        BookingStatus old = status;
        status = next;
        return old;
    }

    /** Έχει λήξει η προσωρινή δέσμευση στον χρόνο t; (t ≥ expiresAt — ισχύει για τη λήξη στο ωριαίο βήμα) */
    public boolean isHoldExpiredAt(LocalDateTime t) {
        return status == BookingStatus.PROVISIONAL && expiresAt != null && !t.isBefore(expiresAt);
    }

    /**
     * Είναι εμπρόθεσμο ένα αίτημα που έφτασε τη στιγμή t; (t ≤ expiresAt, ΚΠ-ΧΩΡ-3)
     * Ένα ISSUE πρακτορείου ακριβώς στην προθεσμία είναι δεκτό, ενώ για τη λήξη στο βήμα η ίδια στιγμή μετρά ως λήξη.
     */
    public boolean acceptsRequestAt(LocalDateTime t) {
        return status == BookingStatus.PROVISIONAL && (expiresAt == null || !t.isAfter(expiresAt));
    }

    @Override public String getId() { return id; }
    public String getSailingId() { return sailingId; }
    public BookingSource getSource() { return source; }
    public String getCustomerId() { return customerId; }
    public String getAgencyId() { return agencyId; }
    public String getAgencyRef() { return agencyRef; }
    public List<Passenger> getPassengers() { return Collections.unmodifiableList(passengers); }
    public List<Vehicle> getVehicles() { return Collections.unmodifiableList(vehicles); }
    public List<CapacityAllocation> getAllocations() { return Collections.unmodifiableList(allocations); }
    public BookingStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public String getPromoCode() { return promoCode; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    public String getPaymentMethodId() { return paymentMethodId; }
    public Map<String, BigDecimal> getItemPrices() { return Collections.unmodifiableMap(itemPrices); }
    /** Ορίζει συνολικό ποσό και τιμή ανά επιβάτη/όχημα, όπως τα υπολόγισε το PricingService. */
    public void applyPricing(BigDecimal total, Map<String, BigDecimal> perItem) {
        this.totalAmount = total;
        this.itemPrices = new LinkedHashMap<>(perItem);
    }
    public Passenger findPassenger(String passengerId) {
        return passengers.stream().filter(p -> p.getId().equals(passengerId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Άγνωστος επιβάτης " + passengerId));
    }
    public List<AccommodationLine> getAgencyLines() { return agencyLines == null ? List.of() : Collections.unmodifiableList(agencyLines); }
    public void setAgencyLines(List<AccommodationLine> lines) { agencyLines = new ArrayList<>(lines); }
    public void setExpiresAt(LocalDateTime t) { expiresAt = t; }

    /**
     * Μερική ακύρωση: αφαιρεί επιβάτες/οχήματα και επιστρέφει τις δεσμεύσεις χωρητικότητας που ελευθερώνονται.
     * Μια καμπίνα ελευθερώνεται μόνο όταν φύγει ο τελευταίος επιβάτης της.
     */
    public List<CapacityAllocation> remove(java.util.Collection<String> passengerIds, java.util.Collection<String> vehicleIds) {
        List<CapacityAllocation> freed = new ArrayList<>();
        int deck = 0;
        java.util.Set<String> unitsLeftCandidates = new java.util.HashSet<>();
        for (java.util.Iterator<Passenger> it = passengers.iterator(); it.hasNext(); ) {
            Passenger p = it.next();
            if (!passengerIds.contains(p.getId())) continue;
            it.remove();
            itemPrices.remove(p.getId());
            if (p.isNoSeat()) continue;
            if (p.getSeatCategory() == SeatCategory.DECK) deck++;
            else if (p.getUnitId() != null) unitsLeftCandidates.add(p.getUnitId());
        }
        for (String u : unitsLeftCandidates) {
            boolean stillUsed = passengers.stream().anyMatch(p -> u.equals(p.getUnitId()));
            if (stillUsed) continue;
            for (java.util.Iterator<CapacityAllocation> it = allocations.iterator(); it.hasNext(); ) {
                CapacityAllocation a = it.next();
                if (u.equals(a.getUnitId())) { it.remove(); freed.add(a); break; }
            }
        }
        if (deck > 0) {
            freed.add(CapacityAllocation.deck(deck));
            shrink(a -> !a.isVehicle() && a.getSeatCategory() == SeatCategory.DECK, deck, CapacityAllocation::deck);
        }
        java.util.Map<VehicleType, Integer> veh = new java.util.EnumMap<>(VehicleType.class);
        for (java.util.Iterator<Vehicle> it = vehicles.iterator(); it.hasNext(); ) {
            Vehicle v = it.next();
            if (!vehicleIds.contains(v.getId())) continue;
            it.remove();
            itemPrices.remove(v.getId());
            veh.merge(v.getType(), 1, Integer::sum);
        }
        veh.forEach((t, n) -> {
            freed.add(CapacityAllocation.vehicle(t, n));
            shrink(a -> a.isVehicle() && a.getVehicleType() == t, n, q -> CapacityAllocation.vehicle(t, q));
        });
        totalAmount = itemPrices.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return freed;
    }

    private void shrink(java.util.function.Predicate<CapacityAllocation> match, int by, java.util.function.IntFunction<CapacityAllocation> make) {
        for (int i = 0; i < allocations.size(); i++) {
            CapacityAllocation a = allocations.get(i);
            if (!match.test(a)) continue;
            int left = a.getQuantity() - by;
            if (left > 0) allocations.set(i, make.apply(left)); else allocations.remove(i);
            return;
        }
    }

    public void setPaymentMethodId(String paymentMethodId) { this.paymentMethodId = paymentMethodId; }
    public void setPromoCode(String promoCode) { this.promoCode = promoCode; }
    /** Χρήση από την αλλαγή ημερομηνίας (UC-C09). */
    public void moveTo(String newSailingId, List<CapacityAllocation> newAllocations) {
        this.sailingId = newSailingId; this.allocations = new ArrayList<>(newAllocations);
    }
}
