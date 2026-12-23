package gr.tuc.tuclines.booking;

import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingSource;
import gr.tuc.tuclines.model.DiscountCategory;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.Vehicle;
import gr.tuc.tuclines.model.VehicleType;
import gr.tuc.tuclines.model.Vessel;
import gr.tuc.tuclines.service.BusinessException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Builder: η κράτηση συντίθεται βήμα-βήμα (οθόνες §7.4–7.6 ή αίτημα πρακτορείου) και το build()
 * ελέγχει όλους τους αναλλοίωτους κανόνες μαζί. Έτσι δεν υπάρχει ποτέ μισοτελειωμένη Booking.
 *
 * <pre>
 * Booking b = BookingBuilder.forSailing(sailing, vessel, ids, now)
 *         .customer("C-001")
 *         .addPassenger("Μαρία", 30, DiscountCategory.STUDENT, SeatCategory.NUMBERED_SEAT)
 *         .addVehicle(VehicleType.CAR, "ΧΝΑ-1234")
 *         .promoCode("SAVE5")
 *         .build();
 * </pre>
 * Το build() διαβάζει το απόθεμα, άρα καλείται από το BookingService μέσα στο lock του δρομολογίου.
 */
public class BookingBuilder {
    public static final int HOLD_MINUTES = 60;   // ΚΠ-ΧΩΡ-3

    private record PassengerSpec(String name, int age, DiscountCategory discount, SeatCategory seat, String unitId,
                                 boolean placeholder, Integer accommodationIndex, boolean noSeat) {
        PassengerSpec(String name, int age, DiscountCategory discount, SeatCategory seat, String unitId) {
            this(name, age, discount, seat, unitId, false, null, false);
        }
    }
    private record VehicleSpec(VehicleType type, String plate) { }

    private final Sailing sailing;
    private final Vessel vessel;
    private final IdGenerator ids;
    private final LocalDateTime now;
    private final List<PassengerSpec> passengers = new ArrayList<>();
    private final List<VehicleSpec> vehicles = new ArrayList<>();
    private String customerId, agencyId, agencyRef, promoCode;
    private LocalDateTime holdUntil;                                 // αλλιώς now + HOLD_MINUTES
    private final List<gr.tuc.tuclines.model.AccommodationLine> agencyLines = new ArrayList<>();

    private BookingBuilder(Sailing sailing, Vessel vessel, IdGenerator ids, LocalDateTime now) {
        if (!sailing.getVesselId().equals(vessel.getId())) throw new IllegalArgumentException("Λάθος πλοίο για το δρομολόγιο");
        this.sailing = sailing; this.vessel = vessel; this.ids = ids; this.now = now;
    }

    public static BookingBuilder forSailing(Sailing sailing, Vessel vessel, IdGenerator ids, LocalDateTime now) {
        return new BookingBuilder(sailing, vessel, ids, now);
    }

    public BookingBuilder customer(String customerId) { this.customerId = customerId; return this; }

    public BookingBuilder agency(String agencyId, String agencyRef) { this.agencyId = agencyId; this.agencyRef = agencyRef; return this; }

    public BookingBuilder addPassenger(String name, int age, DiscountCategory discount, SeatCategory seat) {
        return addPassenger(name, age, discount, seat, null);
    }

    /** @param unitId συγκεκριμένη αριθμημένη θέση ή καμπίνα· null = αυτόματη επιλογή */
    public BookingBuilder addPassenger(String name, int age, DiscountCategory discount, SeatCategory seat, String unitId) {
        if (name == null || name.isBlank()) throw new BusinessException("Το ονοματεπώνυμο επιβάτη είναι υποχρεωτικό");
        if (age < 0 || age > 120) throw new BusinessException("Μη έγκυρη ηλικία επιβάτη");
        if (seat == null) throw new BusinessException("Επιλέξτε κατηγορία θέσης για τον επιβάτη " + name);
        passengers.add(new PassengerSpec(name.trim(), age, discount == null ? DiscountCategory.NONE : discount, seat,
                unitId == null || unitId.isBlank() ? null : unitId.trim()));
        return this;
    }

    public BookingBuilder addVehicle(VehicleType type, String plate) {
        if (type == null) throw new BusinessException("Επιλέξτε τύπο οχήματος");
        if (plate == null || plate.isBlank()) throw new BusinessException("Ο αριθμός κυκλοφορίας είναι υποχρεωτικός");
        vehicles.add(new VehicleSpec(type, plate.trim().toUpperCase()));
        return this;
    }

    /** Θέση δέσμευσης πρακτορείου χωρίς ονόματα· τα στοιχεία έρχονται με το ISSUE. */
    public BookingBuilder addPlaceholder(SeatCategory seat, String unitId, Integer accommodationIndex, boolean noSeat) {
        passengers.add(new PassengerSpec(null, 30, DiscountCategory.NONE, seat, unitId, true, accommodationIndex, noSeat));
        return this;
    }
    /** Οι γραμμές του RESERVE, ώστε το ISSUE να βρει τη θέση κάθε επιβάτη. */
    public BookingBuilder agencyLines(List<gr.tuc.tuclines.model.AccommodationLine> lines) { agencyLines.clear(); agencyLines.addAll(lines); return this; }
    /** Προθεσμία της δέσμευσης (πρακτορεία: από τη χρονοσήμανση του αιτήματος). */
    public BookingBuilder holdUntil(LocalDateTime t) { this.holdUntil = t; return this; }

    public BookingBuilder promoCode(String code) { this.promoCode = code == null || code.isBlank() ? null : code.trim().toUpperCase(); return this; }

    public Sailing sailing() { return sailing; }
    public String customerId() { return customerId; }
    public String promoCode() { return promoCode; }

    /** Επιβάτες/οχήματα με προσωρινά ids, για προεπισκόπηση τιμής χωρίς δέσμευση. */
    public List<Passenger> previewPassengers() {
        List<Passenger> out = new ArrayList<>();
        for (int i = 0; i < passengers.size(); i++) {
            PassengerSpec p = passengers.get(i);
            out.add(new Passenger("P" + (i + 1), p.name(), p.age(), p.discount(), p.seat(), p.unitId()));
        }
        return out;
    }

    public List<Vehicle> previewVehicles() {
        List<Vehicle> out = new ArrayList<>();
        for (int i = 0; i < vehicles.size(); i++) out.add(new Vehicle("V" + (i + 1), vehicles.get(i).type(), vehicles.get(i).plate()));
        return out;
    }

    /** Ελέγχει τους αναλλοίωτους κανόνες, αντιστοιχίζει θέσεις και επιστρέφει προσωρινή κράτηση (1 ώρα). */
    public Booking build() {
        if ((customerId == null) == (agencyId == null)) throw new BusinessException("Η κράτηση ανήκει σε πελάτη ή σε πρακτορείο");
        if (agencyId != null && (agencyRef == null || agencyRef.isBlank())) throw new BusinessException("Λείπει η αναφορά κράτησης του πρακτορείου");
        if (passengers.isEmpty()) throw new BusinessException("Απαιτείται τουλάχιστον ένας επιβάτης");

        SeatAllocator.Plan plan = SeatAllocator.plan(vessel, sailing.getInventory(),
                passengers.stream().map(p -> new SeatAllocator.SeatRequest(p.seat(), p.unitId(), p.noSeat())).toList(),
                vehicles.stream().map(VehicleSpec::type).toList());

        String id = ids.nextId("BK");
        List<Passenger> pax = new ArrayList<>();
        for (int i = 0; i < passengers.size(); i++) {
            PassengerSpec p = passengers.get(i);
            String pid = id + "-P" + (i + 1);
            pax.add(p.placeholder() ? Passenger.placeholder(pid, p.seat(), plan.unitPerPassenger().get(i), p.accommodationIndex(), p.noSeat())
                    : new Passenger(pid, p.name(), p.age(), p.discount(), p.seat(), plan.unitPerPassenger().get(i)));
        }
        List<Vehicle> veh = new ArrayList<>();
        for (int i = 0; i < vehicles.size(); i++) veh.add(new Vehicle(id + "-V" + (i + 1), vehicles.get(i).type(), vehicles.get(i).plate()));

        Booking b = new Booking(id, sailing.getId(), customerId != null ? BookingSource.CUSTOMER : BookingSource.AGENCY,
                customerId, agencyId, agencyRef, pax, veh, plan.allocations(), now, holdUntil != null ? holdUntil : now.plusMinutes(HOLD_MINUTES), promoCode);
        if (!agencyLines.isEmpty()) b.setAgencyLines(agencyLines);
        return b;
    }
}
