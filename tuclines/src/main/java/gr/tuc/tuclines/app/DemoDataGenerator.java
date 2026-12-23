package gr.tuc.tuclines.app;

import gr.tuc.tuclines.importer.ImportReport;
import gr.tuc.tuclines.importer.LegacyImporter;
import gr.tuc.tuclines.model.Administrator;
import gr.tuc.tuclines.model.BillingInfo;
import gr.tuc.tuclines.model.CardMethod;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.DiscountCategory;
import gr.tuc.tuclines.model.IrisMethod;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.VehicleType;
import gr.tuc.tuclines.service.PasswordHasher;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

/**
 * Δημιουργεί τα δεδομένα επίδειξης (data/seed):
 * <ol>
 *   <li>εισαγωγή των επίσημων δεδομένων του παλιού προγράμματος (data/legacy/*.DAT): λιμάνια, πλοία, θέσεις,
 *       γραμμές, πρόγραμμα, τιμές ανά εποχή, πρακτορεία, πελάτες·</li>
 *   <li>οι δικοί μας λογαριασμοί επίδειξης (πελάτες με μεθόδους πληρωμής, διαχειριστής)·</li>
 *   <li>κρατήσεις πελατών πάνω στο πραγματικό πρόγραμμα, που στήνουν τα σενάρια της επίδειξης.</li>
 * </ol>
 * Η προσομοίωση είναι ενημερωμένη έως τις 23:00 της 30/11/2026· το πρώτο βήμα επεξεργάζεται την 1/12/2026 00:00
 * (ημέρα D+0 του σεναρίου). Κωδικοί: πελάτες επίδειξης «demo123», εισαγόμενοι πελάτες «tuc2026», διαχειριστής «admin123».
 */
public class DemoDataGenerator {
    public static final LocalDate ANCHOR = LocalDate.of(2026, 12, 1);
    public static final LocalDateTime SIMULATION_START = ANCHOR.atStartOfDay().minusHours(1);   // το πρώτο βήμα επεξεργάζεται το D+0 00:00
    public static final Path LEGACY_DIR = Path.of("data", "legacy");
    public static final Path REPORT = Path.of("docs", "import-report.txt");

    public static void main(String[] args) throws IOException {
        Path seed = args.length > 0 ? Path.of(args[0]) : Main.SEED_DIR;
        ImportReport report = generate(seed, LEGACY_DIR);
        Files.createDirectories(REPORT.getParent());
        Files.writeString(REPORT, report.text(), StandardCharsets.UTF_8);
        System.out.println(report.text());
        System.out.println("Τα δεδομένα επίδειξης γράφτηκαν στο " + seed.toAbsolutePath() + " · αναφορά εισαγωγής: " + REPORT);
    }

    public static ImportReport generate(Path seedDir, Path legacyDir) throws IOException {
        Files.createDirectories(seedDir);
        try (Stream<Path> s = Files.list(seedDir)) {
            for (Path p : (Iterable<Path>) s::iterator) Files.deleteIfExists(p);
        }
        AppContext ctx = new AppContext(seedDir);

        // --- 1. Επίσημα δεδομένα (Προδιαγραφή 8)
        ImportReport report = new LegacyImporter(ctx).importAll(legacyDir);
        if (report.hasErrors()) throw new IllegalStateException("Η εισαγωγή απέτυχε:\n" + report.text());

        // Όσα δρομολόγια ολοκληρώθηκαν πριν την αρχή της προσομοίωσης σημειώνονται ως ολοκληρωμένα
        for (Sailing s : ctx.sailings.findDepartingBetween(LocalDate.of(2000, 1, 1).atStartOfDay(), SIMULATION_START)) {
            if (s.estimatedArrival().isAfter(SIMULATION_START)) continue;
            for (SailingStatus st : List.of(SailingStatus.CHECKIN_OPEN, SailingStatus.CHECKIN_CLOSED, SailingStatus.DEPARTED, SailingStatus.COMPLETED))
                s.transitionTo(st);
            ctx.sailings.save(s);
        }

        // --- 2. Λογαριασμοί επίδειξης (δικοί μας, πέρα από τους πελάτες του παλιού προγράμματος)
        String demo = "demo123";
        customer(ctx, "C-001", "maria", demo, "Μαρία Παπαδάκη", "maria@example.gr", "6971000001", "Χανιά",
                new CardMethod("PM-001", "MARIA PAPADAKI", "VISA", "4242", "08/28", "tok_card_maria"),
                new IrisMethod("PM-002", "6971000001", "Τράπεζα Πειραιώς"));
        customer(ctx, "C-002", "giorgos", demo, "Γιώργος Νικολάου", "giorgos@example.gr", "6971000002", "Μήλος",
                new CardMethod("PM-003", "GIORGOS NIKOLAOU", "Mastercard", "5555", "11/27", "tok_card_giorgos"));
        customer(ctx, "C-003", "eleni", demo, "Ελένη Κωνσταντίνου", "eleni@example.gr", "6971000003", "Ηράκλειο",
                new IrisMethod("PM-004", "6971000003", "Eurobank"));
        customer(ctx, "C-004", "nikos", demo, "Νίκος Σταυρόπουλος", "nikos@example.gr", "6971000004", "Ρέθυμνο",
                new CardMethod("PM-005", "NIKOS STAVROPOULOS", "VISA", "1881", "03/29", "tok_card_nikos"));
        customer(ctx, "C-005", "katerina", demo, "Κατερίνα Μανωλάκη", "katerina@example.gr", "6971000005", "Πειραιάς",
                new CardMethod("PM-006", "KATERINA MANOLAKI", "VISA", "0002", "01/27", "tok_card_declined"));
        customer(ctx, "C-006", "dimitris", demo, "Δημήτρης Αλεξίου", "dimitris@example.gr", "6971000006", "Μήλος",
                new IrisMethod("PM-007", "6971000006", "Εθνική Τράπεζα"),
                new CardMethod("PM-008", "DIMITRIS ALEXIOU", "Mastercard", "7777", "06/28", "tok_card_dimitris"));
        ctx.administrators.save(new Administrator("A-001", "admin", PasswordHasher.hash("admin123", "admin"), "Διαχειριστής TUC Lines"));

        // --- 3. Κρατήσεις πελατών πριν την αρχή της προσομοίωσης (στήνουν τα σενάρια της επίδειξης)
        LocalDateTime bookedAt = LocalDateTime.of(2026, 11, 25, 10, 0);
        // Ελένη (IRIS): Ηράκλειο→Πειραιάς Τρ 1/12 — ακύρωση από παρατεταμένη απαγόρευση· η επιστροφή IRIS αποτυγχάνει μία φορά
        seedBooking(ctx, "T203-20261201", "C-003", "PM-004", bookedAt, b -> b
                .addPassenger("Ελένη Κωνσταντίνου", 35, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT)
                .addPassenger("Σοφία Κωνσταντίνου", 8, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT));
        // Μαρία: Χανιά→Πειραιάς Τε 2/12 — απαγόρευση απόπλου 19:00–23:00 → καθυστέρηση
        seedBooking(ctx, "T103-20261202", "C-001", "PM-001", bookedAt, b -> b
                .addPassenger("Μαρία Παπαδάκη", 22, DiscountCategory.STUDENT, SeatCategory.NUMBERED_SEAT)
                .addPassenger("Ανδρέας Παπαδάκης", 54, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT)
                .addVehicle(VehicleType.CAR, "ΧΝΙ-4521"));
        // Γιώργος: Πειραιάς→Μήλος Πε 3/12 07:30 — η Weather Service δεν απαντά στην αναχώρηση (ΚΠ-ΚΑΙ-2)
        seedBooking(ctx, "T401-20261203", "C-002", "PM-003", bookedAt, b -> b
                .addPassenger("Γιώργος Νικολάου", 41, DiscountCategory.ISLAND_RESIDENT, SeatCategory.NUMBERED_SEAT)
                .addVehicle(VehicleType.CAR, "ΗΡΚ-1188"));
        // Νίκος: Πειραιάς→Χανιά Τε 9/12, τετράκλινη καμπίνα — για αλλαγή ημερομηνίας και ακύρωση από το GUI
        seedBooking(ctx, "T104-20261209", "C-004", "PM-005", bookedAt, b -> b
                .addPassenger("Νίκος Σταυρόπουλος", 45, DiscountCategory.LARGE_FAMILY, SeatCategory.CABIN)
                .addPassenger("Άννα Σταυροπούλου", 43, DiscountCategory.LARGE_FAMILY, SeatCategory.CABIN)
                .addPassenger("Γιάννης Σταυρόπουλος", 12, DiscountCategory.LARGE_FAMILY, SeatCategory.CABIN)
                .addPassenger("Μαρίνα Σταυροπούλου", 1, DiscountCategory.NONE, SeatCategory.CABIN)
                .promoCode("FAMILY15"));

        // Οι δηλώσεις πωλήσεων των κρατήσεων επίδειξης δεν στέλνονται: έγιναν «πριν» από την εκτέλεση του σεναρίου
        ctx.outbound.findAll().forEach(m -> ctx.outbound.delete(m.getId()));
        ctx.agencyWindow.reset(SIMULATION_START);
        ctx.weatherWindow.reset(SIMULATION_START);
        ctx.clock.set(SIMULATION_START);
        ctx.save();
        return report;
    }

    // ------------------------------------------------------------------ βοηθητικά

    private static void seedBooking(AppContext ctx, String sailingId, String customerId, String methodId,
                                    LocalDateTime at, java.util.function.UnaryOperator<gr.tuc.tuclines.booking.BookingBuilder> fill) {
        var builder = fill.apply(ctx.bookingService.newBooking(sailingId, at).customer(customerId));
        var booking = ctx.bookingService.hold(builder);
        var result = ctx.paymentService.payAndIssue(booking.getId(), customerId, methodId, at);
        if (!result.success()) throw new IllegalStateException("Αποτυχία κράτησης επίδειξης: " + result.message());
    }

    private static void customer(AppContext ctx, String id, String user, String pass, String name, String email,
                                 String phone, String city, gr.tuc.tuclines.model.PaymentMethod... methods) {
        Customer c = new Customer(id, user, PasswordHasher.hash(pass, user), name, email, phone,
                new BillingInfo(name, "Οδός Επίδειξης 1", city, "73100", "0000000" + id.substring(2)));
        for (var m : methods) c.addPaymentMethod(m);
        ctx.customers.save(c);
    }
}
