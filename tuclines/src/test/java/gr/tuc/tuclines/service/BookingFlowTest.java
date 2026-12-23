package gr.tuc.tuclines.service;

import gr.tuc.tuclines.TestEnvironment;
import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.model.AccommodationLine;
import gr.tuc.tuclines.model.AgencyRequest;
import gr.tuc.tuclines.model.AgencyRequestType;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.DiscountCategory;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.IssuedPassenger;
import gr.tuc.tuclines.model.IssuedVehicle;
import gr.tuc.tuclines.model.OutboundMessage;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.Ticket;
import gr.tuc.tuclines.model.TicketStatus;
import gr.tuc.tuclines.model.TxStatus;
import gr.tuc.tuclines.model.VehicleLine;
import gr.tuc.tuclines.model.VehicleType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Ροές κρατήσεων πάνω στα δεδομένα επίδειξης (εισαγωγή του παλιού προγράμματος). Ώρα: 1/12/2026 08:00.
 * Δρομολόγιο δοκιμών: Πειραιάς → Μήλος Σάββατο 5/12 07:30, πλοίο ΙΤΑΝΟΣ (450 κατάστρωμα, 200 θέσεις,
 * 6 τετράκλινες, 4 δίκλινες, 70 ΙΧ, 30 μοτοσικλέτες, 10 φορτηγά)· χειμερινές τιμές: κατάστρωμα 30, θέση 40,
 * δίκλινη 100, τετράκλινη 140, ΙΧ 75, μοτοσικλέτα 22, φορτηγό 200.
 */
class BookingFlowTest {
    @TempDir Path tmp;

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 8, 0);
    private static final String MILOS = "T401-20261205";

    private Booking hold(AppContext ctx, String sailing, String customer, int trucks) {
        var b = ctx.bookingService.newBooking(sailing, NOW).customer(customer)
                .addPassenger("Επιβάτης", 30, DiscountCategory.NONE, SeatCategory.DECK);
        for (int i = 0; i < trucks; i++) b.addVehicle(VehicleType.TRUCK, "ΑΑΑ-" + i);
        return ctx.bookingService.hold(b);
    }

    @Test
    void holdPayAndIssueTickets() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        Booking b = ctx.bookingService.hold(ctx.bookingService.newBooking(MILOS, NOW).customer("C-006")
                .addPassenger("Δημήτρης", 40, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT, "005")
                .addPassenger("Ειρήνη", 6, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT)
                .addVehicle(VehicleType.CAR, "ΜΗΛ-1234"));
        assertEquals(BookingStatus.PROVISIONAL, b.getStatus());
        assertEquals(NOW.plusHours(1), b.getExpiresAt());
        assertEquals(new BigDecimal("135.00"), b.getTotalAmount());   // 40 + 20 (παιδί 50%) + 75
        Sailing s = ctx.sailings.findById(MILOS).orElseThrow();
        assertTrue(s.getInventory().isUnitTaken("005"));
        assertEquals(198, s.getInventory().available(SeatCategory.NUMBERED_SEAT));

        PaymentService.IssueResult r = ctx.paymentService.payAndIssue(b.getId(), "C-006", "PM-008", NOW);
        assertTrue(r.success());
        assertEquals(BookingStatus.ISSUED, ctx.bookings.findById(b.getId()).orElseThrow().getStatus());
        assertEquals(3, r.tickets().size());
        assertEquals(b.getTotalAmount(), r.tickets().stream().map(Ticket::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        assertFalse(ctx.notifications.findByCustomer("C-006").isEmpty());
        // Η πώληση δηλώνεται στην Agency Service: 2 θέσεις και 1 ΙΧ
        OutboundMessage sale = ctx.outbound.findPending(OutboundMessage.Kind.SALES_EVENT).get(0);
        assertTrue(sale.getJson().contains("\"type\":\"SOLD\"") && sale.getJson().contains("\"sailingId\":\"" + MILOS + "\""));
        assertTrue(sale.getJson().contains("{\"category\":\"SEAT\",\"quantity\":2}") && sale.getJson().contains("{\"category\":\"CAR\",\"quantity\":1}"));
    }

    @Test
    void seasonalFaresAndPerCabinPricing() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        // Χειμερινή τιμή (ΧΑΜΗΛΗ) τον Δεκέμβριο, θερινή (ΥΨΗΛΗ) τον Ιούλιο
        assertEquals(new BigDecimal("140.00"), ctx.sailings.findById(MILOS).orElseThrow().getFares().cabinFare(4));
        Sailing july = ctx.sailings.findById("T401-20270703").orElseThrow();
        assertEquals(new BigDecimal("170.00"), july.getFares().cabinFare(4));
        assertEquals(new BigDecimal("38.00"), july.getFares().passengerFare(SeatCategory.DECK));
        // Δύο επιβάτες σε καμπίνα: η μικρότερη που τους χωρά (δίκλινη, 100 €) μοιράζεται εξίσου
        Booking b = ctx.bookingService.hold(ctx.bookingService.newBooking(MILOS, NOW).customer("C-001")
                .addPassenger("Α", 30, DiscountCategory.NONE, SeatCategory.CABIN)
                .addPassenger("Β", 30, DiscountCategory.NONE, SeatCategory.CABIN));
        assertEquals(new BigDecimal("100.00"), b.getTotalAmount());
        assertTrue(b.getPassengers().get(0).getUnitId().startsWith("2"));
        assertEquals(b.getPassengers().get(0).getUnitId(), b.getPassengers().get(1).getUnitId());
    }

    @Test
    void declinedCardKeepsBookingProvisional() {
        AppContext ctx = TestEnvironment.fresh(tmp, TestEnvironment.paymentsScenario(tmp));
        Booking b = hold(ctx, MILOS, "C-005", 0);
        PaymentService.IssueResult r = ctx.paymentService.payAndIssue(b.getId(), "C-005", "PM-006", NOW);
        assertFalse(r.success());
        assertEquals(BookingStatus.PROVISIONAL, ctx.bookings.findById(b.getId()).orElseThrow().getStatus());
        List<FinancialTransaction> txs = ctx.transactions.findByBooking(b.getId());
        assertEquals(TxStatus.FAILED, txs.get(0).getStatus());
        // ο πελάτης ειδοποιείται για την απόρριψη και για το πότε λήγει η δέσμευση
        assertTrue(ctx.notifications.findByCustomer("C-005").stream()
                .anyMatch(n -> n.getTitle().contains("δεν ολοκληρώθηκε") && n.getMessage().contains("09:00")));
        assertTrue(ctx.outbound.findPending(OutboundMessage.Kind.SALES_EVENT).isEmpty());   // καμία πώληση
    }

    @Test
    void expiredHoldReleasesSeats() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        Booking b = hold(ctx, MILOS, "C-001", 2);
        Sailing s = ctx.sailings.findById(MILOS).orElseThrow();
        assertEquals(8, s.getInventory().availableVehicles(VehicleType.TRUCK));
        assertTrue(ctx.bookingService.expireHolds(NOW.plusMinutes(59)).isEmpty());
        assertEquals(1, ctx.bookingService.expireHolds(NOW.plusHours(1)).size());
        assertEquals(BookingStatus.EXPIRED, ctx.bookings.findById(b.getId()).orElseThrow().getStatus());
        assertEquals(10, s.getInventory().availableVehicles(VehicleType.TRUCK));
        assertThrows(BusinessException.class, () -> ctx.paymentService.payAndIssue(b.getId(), "C-001", "PM-001", NOW.plusHours(1)));
    }

    private static AgencyRequest reserve(String id, String agency, String ref, String sailing, LocalDateTime at,
                                         List<AccommodationLine> lines, List<VehicleLine> vehicles) {
        AgencyRequest r = new AgencyRequest(id, agency, AgencyRequestType.RESERVE, at);
        r.setSailingId(sailing);
        r.setAgencyRef(ref);
        r.getAccommodations().addAll(lines);
        r.getVehicleLines().addAll(vehicles);
        return r;
    }

    @Test
    void noOverbookingAcrossCustomersAndAgencies() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        hold(ctx, MILOS, "C-001", 9);
        // Το πρακτορείο ζητά 2 φορτηγά ενώ απομένει 1: απορρίπτεται ολόκληρο, και οι θέσεις του δεν δεσμεύονται.
        AgencyRequest r = reserve("X-1", "AEGH", "R-1", MILOS, NOW, List.of(new AccommodationLine("DECK", 2, null)),
                List.of(new VehicleLine(VehicleType.TRUCK, 2)));
        ctx.agencyRequestProcessor.process(List.of(r), NOW);
        assertEquals(AgencyRequest.Outcome.REJECTED, r.getOutcome());
        Sailing s = ctx.sailings.findById(MILOS).orElseThrow();
        assertEquals(1, s.getInventory().availableVehicles(VehicleType.TRUCK));
        assertEquals(449, s.getInventory().available(SeatCategory.DECK));
    }

    @Test
    void sameSeatCannotBeChosenTwice() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        ctx.bookingService.hold(ctx.bookingService.newBooking(MILOS, NOW).customer("C-001")
                .addPassenger("Α", 30, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT, "003"));
        assertThrows(BusinessException.class, () -> ctx.bookingService.hold(ctx.bookingService.newBooking(MILOS, NOW)
                .customer("C-002").addPassenger("Β", 30, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT, "003")));
    }

    @Test
    void customerCancellationFollowsPolicy() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        // Ο Νίκος έχει κράτηση για 9/12 21:00: πάνω από 7 ημέρες πριν → 100%, και δηλώνεται ακύρωση στην Agency Service
        Booking nikos = ctx.bookingService.forCustomer("C-004").get(0);
        CancellationService.CancellationResult r = ctx.cancellationService.cancelByCustomer(nikos.getId(), "C-004", NOW);
        assertEquals(BigDecimal.ONE, r.refundRatio());
        assertEquals(nikos.getTotalAmount(), r.refundAmount());
        assertTrue(ctx.transactions.findByBooking(nikos.getId()).stream()
                .anyMatch(t -> t.getStatus() == TxStatus.SUCCESS && t.getAmount().equals(nikos.getTotalAmount()) && t.getType().name().equals("REFUND")));
        assertTrue(ctx.outbound.findPending(OutboundMessage.Kind.SALES_EVENT).stream()
                .anyMatch(m -> m.getJson().contains("\"CANCELLED\"") && m.getJson().contains("{\"category\":\"CABIN_4\",\"quantity\":1}")));
        // Η Μαρία ταξιδεύει 2/12 21:00: 37 ώρες πριν → 50%
        Booking maria = ctx.bookingService.forCustomer("C-001").get(0);
        assertEquals(new BigDecimal("0.50"), ctx.cancellationService.preview(maria.getId(), NOW).refundRatio());
        assertThrows(BusinessException.class, () -> ctx.cancellationService.cancelByCustomer(maria.getId(), "C-002", NOW));
    }

    @Test
    void rescheduleMovesSeatsAndKeepsPrice() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        Booking nikos = ctx.bookingService.forCustomer("C-004").get(0);
        BigDecimal before = nikos.getTotalAmount();
        RescheduleService.RescheduleResult r = ctx.rescheduleService.move(nikos.getId(), "C-004", "T104-20261211", NOW);
        assertEquals(0, r.fareDifference().signum());
        Booking moved = ctx.bookings.findById(nikos.getId()).orElseThrow();
        assertEquals("T104-20261211", moved.getSailingId());
        assertEquals(before, moved.getTotalAmount());
        assertEquals(39, ctx.sailings.findById("T104-20261211").orElseThrow().getInventory().available(SeatCategory.CABIN));
        assertEquals(40, ctx.sailings.findById("T104-20261209").orElseThrow().getInventory().available(SeatCategory.CABIN));
        assertThrows(BusinessException.class, () -> ctx.rescheduleService.move(nikos.getId(), "C-004", "T103-20261211", NOW));
    }

    @Test
    void checkInOnlyWhileOpen() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        Booking maria = ctx.bookingService.forCustomer("C-001").get(0);
        List<String> ids = maria.getPassengers().stream().map(Passenger::getId).toList();
        assertThrows(BusinessException.class, () -> ctx.checkInService.checkIn(maria.getId(), "C-001", ids, NOW));
        Sailing s = ctx.sailings.findById(maria.getSailingId()).orElseThrow();
        ctx.lifecycleService.transition(s, SailingStatus.CHECKIN_OPEN, null, NOW);
        Booking checked = ctx.checkInService.checkIn(maria.getId(), "C-001", ids.subList(0, 1), NOW);
        assertEquals(BookingStatus.CHECKED_IN, checked.getStatus());
        assertTrue(checked.getPassengers().get(0).isCheckedIn());
        assertFalse(checked.getPassengers().get(1).isCheckedIn());
    }

    @Test
    void agencyReserveIssueAndPartialCancel() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        // RESERVE: 1 τετράκλινη για 4, 2 κατάστρωμα, 1 ΙΧ, 1 βρέφος χωρίς θέση — χωρίς ονόματα
        AgencyRequest res = reserve("A-1", "AEGH", "AEGH-9", MILOS, NOW,
                List.of(new AccommodationLine("CABIN_4", 1, 4), new AccommodationLine("DECK", 2, null)), List.of(new VehicleLine(VehicleType.CAR, 1)));
        res.setInfantsWithoutSeat(1);
        ctx.agencyRequestProcessor.process(List.of(res), NOW);
        assertEquals(AgencyRequest.Outcome.ACCEPTED, res.getOutcome(), res.getResultMessage());
        Booking b = ctx.bookings.findById(res.getBookingId()).orElseThrow();
        assertEquals(7, b.getPassengers().size());   // 4 στην καμπίνα + 2 κατάστρωμα + 1 βρέφος
        assertEquals(new BigDecimal("275.00"), b.getTotalAmount());   // 140 + 2×30 + 75 + 0
        Sailing s = ctx.sailings.findById(MILOS).orElseThrow();
        assertEquals(448, s.getInventory().available(SeatCategory.DECK));   // το βρέφος δεν παίρνει θέση
        assertEquals(1, res.getAssignments().size());   // η καμπίνα που ανατέθηκε

        // ISSUE: 3 στην καμπίνα (μία κλίνη μένει κενή), 2 στο κατάστρωμα (ο ένας φοιτητής), το βρέφος, το ΙΧ
        AgencyRequest iss = new AgencyRequest("A-2", "AEGH", AgencyRequestType.ISSUE, NOW.plusMinutes(10));
        iss.setAgencyRef("AEGH-9");
        LocalDate adult = LocalDate.of(1980, 1, 1);
        iss.getIssuedPassengers().addAll(List.of(
                new IssuedPassenger(0, "Μαρία", "Α", adult, DiscountCategory.NONE, 0, 1),
                new IssuedPassenger(1, "Γιώργος", "Α", adult, DiscountCategory.NONE, 0, 1),
                new IssuedPassenger(2, "Νίκος", "Α", adult, DiscountCategory.NONE, 0, 1),
                new IssuedPassenger(3, "Ελένη", "Β", adult, DiscountCategory.NONE, 1, null),
                new IssuedPassenger(4, "Ρένα", "Β", LocalDate.of(2004, 1, 1), DiscountCategory.STUDENT, 1, null),
                new IssuedPassenger(5, "Άρης", "Β", LocalDate.of(2026, 5, 1), DiscountCategory.INFANT, null, null)));
        iss.getIssuedVehicles().add(new IssuedVehicle(0, VehicleType.CAR, "ηρκ-1", 0));
        ctx.agencyRequestProcessor.process(List.of(iss), NOW.plusMinutes(10));
        assertEquals(AgencyRequest.Outcome.ACCEPTED, iss.getOutcome(), iss.getResultMessage());
        b = ctx.bookings.findById(b.getId()).orElseThrow();
        assertEquals(BookingStatus.ISSUED, b.getStatus());
        assertEquals(6, b.getPassengers().size());   // η κενή κλίνη αφαιρέθηκε, η καμπίνα μένει
        assertEquals(new BigDecimal("260.00"), b.getTotalAmount());   // 140 + 30 + 15 + 0 + 75
        assertEquals(new BigDecimal("239.20"), iss.getNetAmount());   // μείον 8% προμήθεια
        assertEquals(new BigDecimal("239.20"), ctx.agencies.findById("AEGH").orElseThrow().getWallet().getOwed());
        assertEquals("ΗΡΚ-1", b.getVehicles().get(0).getPlate());

        // CANCEL μόνο της φοιτήτριας (index 4): 4 ημέρες πριν → 50% του καθαρού της ποσού
        AgencyRequest cancel = new AgencyRequest("A-3", "AEGH", AgencyRequestType.CANCEL, NOW.plusMinutes(20));
        cancel.setAgencyRef("AEGH-9");
        cancel.getPassengerIndexes().add(4);
        ctx.agencyRequestProcessor.process(List.of(cancel), NOW.plusMinutes(20));
        assertEquals(AgencyRequest.Outcome.ACCEPTED, cancel.getOutcome(), cancel.getResultMessage());
        b = ctx.bookings.findById(b.getId()).orElseThrow();
        assertEquals(5, b.getPassengers().size());
        assertEquals(BookingStatus.ISSUED, b.getStatus());
        assertEquals(new BigDecimal("-6.90"), cancel.getNetAmount());   // 15 × 0,92 × 50%
        assertEquals(449, ctx.sailings.findById(MILOS).orElseThrow().getInventory().available(SeatCategory.DECK));
        assertEquals(1, ctx.tickets.findByBooking(b.getId()).stream().filter(t -> t.getStatus() == TicketStatus.CANCELLED).count());

        // Ίδιο requestId δεύτερη φορά → αγνοείται
        var again = ctx.agencyRequestProcessor.process(List.of(cancel), NOW.plusMinutes(30));
        assertTrue(again.processed().isEmpty());
        assertEquals(List.of("A-3"), again.duplicates());
    }

    @Test
    void agencyIssueRespectsCreditLimit() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        // KYDT: όριο 2.500 €, προμήθεια 8%.
        // 1η: 5 τετράκλινες (5 οδηγοί) + 3 φορτηγά = 700 + 600 = 1.300 → καθαρό 1.196
        // 2η: 1 δίκλινη + 3 φορτηγά = 700 → 644 (σύνολο 1.840)· 3η: 1 δίκλινη + 4 φορτηγά = 900 → 828 > 660 διαθέσιμα
        int[][] spec = {{5, 4, 3}, {1, 2, 3}, {1, 2, 4}};   // καμπίνες, κλίνες, φορτηγά
        for (int k = 0; k < spec.length; k++) {
            String ref = "KYDT-" + k;
            AgencyRequest r = reserve("K-" + k, "KYDT", ref, MILOS, NOW,
                    List.of(new AccommodationLine("CABIN_" + spec[k][1], spec[k][0], 1)), List.of(new VehicleLine(VehicleType.TRUCK, spec[k][2])));
            AgencyRequest i = new AgencyRequest("KI-" + k, "KYDT", AgencyRequestType.ISSUE, NOW.plusMinutes(10));
            i.setAgencyRef(ref);
            for (int c = 0; c < spec[k][0]; c++)
                i.getIssuedPassengers().add(new IssuedPassenger(c, "Οδηγός", k + "-" + c, LocalDate.of(1980, 1, 1), DiscountCategory.NONE, 0, c + 1));
            for (int t = 0; t < spec[k][2]; t++) i.getIssuedVehicles().add(new IssuedVehicle(t, VehicleType.TRUCK, "ΧΝΚ-" + k + t, t));
            ctx.agencyRequestProcessor.process(List.of(i, r), NOW);   // σειρά παράδοσης ανάποδη· η πολιτική τα ταξινομεί
            assertEquals(AgencyRequest.Outcome.ACCEPTED, r.getOutcome(), r.getResultMessage());
            if (k == 0) assertEquals(new BigDecimal("1196.00"), ctx.agencies.findById("KYDT").orElseThrow().getWallet().getOwed());
            if (k < 2) assertEquals(AgencyRequest.Outcome.ACCEPTED, i.getOutcome(), i.getResultMessage());
        }
        assertEquals(new BigDecimal("1840.00"), ctx.agencies.findById("KYDT").orElseThrow().getWallet().getOwed());
        AgencyRequest third = ctx.agencyRequests.findById("KI-2").orElseThrow();
        assertEquals(AgencyRequest.Outcome.REJECTED, third.getOutcome());
        assertTrue(third.getResultMessage().contains("ορίου πίστωσης"));
        // η απόρριψη δεν άφησε αλλαγές: η δέσμευση μένει προσωρινή, χωρίς ονόματα
        Booking held = ctx.bookings.findByAgencyRef("KYDT", "KYDT-2").orElseThrow();
        assertEquals(BookingStatus.PROVISIONAL, held.getStatus());
        assertTrue(held.getPassengers().stream().allMatch(Passenger::isPlaceholder));
    }

    @Test
    void registrationValidatesAndLoginWorks() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        assertThrows(BusinessException.class, () -> ctx.authService.register("maria", "secret1", "Χ", "x@y.gr", null));
        assertThrows(BusinessException.class, () -> ctx.authService.register("newuser", "123", "Χ", "x@y.gr", null));
        ctx.authService.register("newuser", "secret1", "Νέος Χρήστης", "new@user.gr", "6970000000");
        assertTrue(ctx.authService.loginCustomer("newuser", "secret1").isPresent());
        assertTrue(ctx.authService.loginCustomer("newuser", "wrong").isEmpty());
        assertTrue(ctx.authService.loginAdmin("admin", "admin123").isPresent());
        // Πελάτης του παλιού προγράμματος: όνομα χρήστη ο κωδικός του, αρχικός κωδικός πρόσβασης tuc2026
        assertTrue(ctx.authService.loginCustomer("p00001", "tuc2026").isPresent());
    }

    @Test
    void customerChangesPasswordFromProfile() {
        AppContext ctx = TestEnvironment.fresh(tmp);
        var c = ctx.authService.loginCustomer("p00001", "tuc2026").orElseThrow();
        var billing = c.getBilling();
        // λάθος τρέχων κωδικός, μικρός νέος, διαφορετική επιβεβαίωση: τίποτα δεν αλλάζει
        assertThrows(BusinessException.class, () -> ctx.profileService.saveProfile(c, "Νέο Όνομα", c.getEmail(), c.getPhone(), billing, "wrong", "newpass1", "newpass1"));
        assertThrows(BusinessException.class, () -> ctx.profileService.changePassword(c, "tuc2026", "123", "123"));
        assertThrows(BusinessException.class, () -> ctx.profileService.changePassword(c, "tuc2026", "newpass1", "newpass2"));
        assertTrue(!"Νέο Όνομα".equals(c.getFullName()));
        assertTrue(ctx.authService.loginCustomer("p00001", "tuc2026").isPresent());
        // σωστή αλλαγή μαζί με τα στοιχεία του προφίλ
        ctx.profileService.saveProfile(c, "Νέο Όνομα", c.getEmail(), c.getPhone(), billing, "tuc2026", "newpass1", "newpass1");
        assertTrue(ctx.authService.loginCustomer("p00001", "newpass1").isPresent());
        assertTrue(ctx.authService.loginCustomer("p00001", "tuc2026").isEmpty());
        assertEquals("Νέο Όνομα", ctx.authService.loginCustomer("p00001", "newpass1").orElseThrow().getFullName());
        // κενά πεδία κωδικού: ο κωδικός μένει ίδιος
        ctx.profileService.saveProfile(c, "Νέο Όνομα", c.getEmail(), c.getPhone(), billing, "", "", "");
        assertTrue(ctx.authService.loginCustomer("p00001", "newpass1").isPresent());
    }
}
