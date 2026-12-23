package gr.tuc.tuclines.app;

import gr.tuc.tuclines.dao.AdministratorDao;
import gr.tuc.tuclines.dao.AgencyDao;
import gr.tuc.tuclines.dao.AgencyRequestDao;
import gr.tuc.tuclines.dao.BookingDao;
import gr.tuc.tuclines.dao.CustomerDao;
import gr.tuc.tuclines.dao.NotificationDao;
import gr.tuc.tuclines.dao.PortDao;
import gr.tuc.tuclines.dao.SailingDao;
import gr.tuc.tuclines.dao.SailingTemplateDao;
import gr.tuc.tuclines.dao.SimulationLogDao;
import gr.tuc.tuclines.dao.TicketDao;
import gr.tuc.tuclines.dao.TransactionDao;
import gr.tuc.tuclines.dao.VesselDao;
import gr.tuc.tuclines.dao.WeatherBulletinDao;
import gr.tuc.tuclines.dao.json.JsonDaos;
import gr.tuc.tuclines.dao.json.JsonDataStore;
import gr.tuc.tuclines.event.EventBus;
import gr.tuc.tuclines.event.SailingStatusChanged;
import gr.tuc.plh302.mock.MockServerClient;
import gr.tuc.tuclines.external.agency.AgencyFeed;
import gr.tuc.tuclines.external.agency.AgencyOutbox;
import gr.tuc.tuclines.external.agency.MockAgencyAdapter;
import gr.tuc.tuclines.external.mock.FetchWindow;
import gr.tuc.tuclines.external.mock.OfflineMockServer;
import gr.tuc.tuclines.external.mock.ServicesConfig;
import gr.tuc.tuclines.external.weather.HnmsWeatherAdapter;
import gr.tuc.tuclines.external.weather.MeteoWeatherAdapter;
import gr.tuc.tuclines.external.weather.WeatherProviders;
import gr.tuc.tuclines.model.Port;
import gr.tuc.tuclines.service.SalesReporter;
import gr.tuc.tuclines.external.payment.CardGatewayAdapter;
import gr.tuc.tuclines.external.payment.IrisGatewayAdapter;
import gr.tuc.tuclines.external.payment.PaymentGatewayFactory;
import gr.tuc.tuclines.external.payment.PaymentScenario;
import gr.tuc.tuclines.external.payment.SimulatedCardProvider;
import gr.tuc.tuclines.external.payment.SimulatedIrisProvider;
import gr.tuc.tuclines.model.CardMethod;
import gr.tuc.tuclines.model.IrisMethod;
import gr.tuc.tuclines.notification.ChannelSenderFactory;
import gr.tuc.tuclines.notification.NotificationService;
import gr.tuc.tuclines.notification.PassengerNotifier;
import gr.tuc.tuclines.policy.PolicyRegistry;
import gr.tuc.tuclines.pricing.PricingService;
import gr.tuc.tuclines.pricing.PromoCodeHandler;
import gr.tuc.tuclines.service.AdminService;
import gr.tuc.tuclines.service.AgencyRequestProcessor;
import gr.tuc.tuclines.service.AuthService;
import gr.tuc.tuclines.service.BookingService;
import gr.tuc.tuclines.service.CancellationRefundListener;
import gr.tuc.tuclines.service.CancellationService;
import gr.tuc.tuclines.service.CheckInService;
import gr.tuc.tuclines.service.InventoryService;
import gr.tuc.tuclines.service.PaymentService;
import gr.tuc.tuclines.service.ProfileService;
import gr.tuc.tuclines.service.RefundService;
import gr.tuc.tuclines.service.RescheduleService;
import gr.tuc.tuclines.service.RouteNames;
import gr.tuc.tuclines.service.SailingLifecycleService;
import gr.tuc.tuclines.service.ScheduleService;
import gr.tuc.tuclines.service.SearchService;
import gr.tuc.tuclines.service.TicketIssuer;
import gr.tuc.tuclines.service.WalletService;
import gr.tuc.tuclines.service.WeatherEvaluationService;
import gr.tuc.tuclines.simulation.SimulationClock;
import gr.tuc.tuclines.simulation.SimulationEngine;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.stream.Stream;

/**
 * Το μοναδικό σημείο όπου «δένονται» DAO, εξωτερικές υπηρεσίες, services και ακροατές κατά την εκκίνηση.
 * Οι controllers (στάδιο 3) παίρνουν από εδώ ό,τι χρειάζονται.
 * Για τα πραγματικά APIs αλλάζουν μόνο οι γραμμές «Εξωτερικές υπηρεσίες».
 */
public class AppContext {
    public static final String CLOCK_META = "simulation.clock";
    public static final String WEATHER_PROVIDER_META = "services.weatherProvider";

    public final JsonDataStore store;
    public final SimulationClock clock = SimulationClock.getInstance();
    public final EventBus bus = new EventBus();
    public final PolicyRegistry policies = new PolicyRegistry();

    // DAO
    public final PortDao ports;
    public final VesselDao vessels;
    public final SailingTemplateDao templates;
    public final SailingDao sailings;
    public final CustomerDao customers;
    public final AdministratorDao administrators;
    public final BookingDao bookings;
    public final TicketDao tickets;
    public final TransactionDao transactions;
    public final AgencyDao agencies;
    public final NotificationDao notifications;
    public final WeatherBulletinDao weatherBulletins;
    public final AgencyRequestDao agencyRequests;
    public final SimulationLogDao simulationLog;
    public final gr.tuc.tuclines.dao.OutboundMessageDao outbound;

    // Εξωτερικές υπηρεσίες
    public final ServicesConfig servicesConfig;
    /** Ο διακομιστής του μαθήματος ή ο τοπικός αντικαταστάτης του (ίδια διεπαφή, ίδιες μορφές). */
    public final MockServerClient serviceClient;
    public final SimulatedCardProvider cardProvider;
    public final SimulatedIrisProvider irisProvider;
    public final PaymentGatewayFactory gateways;
    public final FetchWindow weatherWindow;
    public final FetchWindow agencyWindow;
    public final WeatherProviders weatherFeed;
    public final AgencyFeed agencyFeed;
    public final AgencyOutbox agencyOutbox;
    public final SalesReporter salesReporter;

    // Services
    public final RouteNames routes;
    public final ScheduleService scheduleService;
    public final InventoryService inventoryService;
    public final PricingService pricingService;
    public final NotificationService notificationService;
    public final BookingService bookingService;
    public final TicketIssuer ticketIssuer;
    public final WalletService walletService;
    public final RefundService refundService;
    public final PaymentService paymentService;
    public final CancellationService cancellationService;
    public final RescheduleService rescheduleService;
    public final CheckInService checkInService;
    public final AgencyRequestProcessor agencyRequestProcessor;
    public final SailingLifecycleService lifecycleService;
    public final WeatherEvaluationService weatherEvaluationService;
    public final AuthService authService;
    public final ProfileService profileService;
    public final SearchService searchService;
    public final AdminService adminService;
    public final SimulationEngine simulation;

    /**
     * @param workingDir  φάκελος δεδομένων (data/runtime)
     * @param scenarioDir φάκελος σεναρίων εξωτερικών υπηρεσιών (data/scenarios)· μπορεί να μην υπάρχει
     */
    public AppContext(Path workingDir, Path scenarioDir) { this(workingDir, scenarioDir, ServicesConfig.offline()); }

    /**
     * @param config ρυθμίσεις εξωτερικών υπηρεσιών (config.properties): διακομιστής του μαθήματος ή τοπικό σενάριο
     */
    public AppContext(Path workingDir, Path scenarioDir, ServicesConfig config) {
        store = JsonDataStore.getInstance();
        store.open(workingDir);
        ports = new JsonDaos.Ports(store);
        vessels = new JsonDaos.Vessels(store);
        templates = new JsonDaos.Templates(store);
        sailings = new JsonDaos.Sailings(store);
        customers = new JsonDaos.Customers(store);
        administrators = new JsonDaos.Administrators(store);
        bookings = new JsonDaos.Bookings(store);
        tickets = new JsonDaos.Tickets(store);
        transactions = new JsonDaos.Transactions(store);
        agencies = new JsonDaos.Agencies(store);
        notifications = new JsonDaos.Notifications(store);
        weatherBulletins = new JsonDaos.WeatherBulletins(store);
        agencyRequests = new JsonDaos.AgencyRequests(store);
        simulationLog = new JsonDaos.SimulationLog(store);
        outbound = new JsonDaos.OutboundMessages(store);

        String saved = store.getMeta(CLOCK_META);
        if (saved != null) clock.set(LocalDateTime.parse(saved));
        policies.restore(store.getMeta(PolicyRegistry.REFUND), store.getMeta(PolicyRegistry.WEATHER), store.getMeta(PolicyRegistry.AGENCY));
        policies.onChange(store::putMeta);

        // --- Εξωτερικές υπηρεσίες: Adapters πάνω σε προσομοιωμένους παρόχους
        cardProvider = new SimulatedCardProvider(clock::now);
        irisProvider = new SimulatedIrisProvider(clock::now);
        PaymentScenario.apply(scenarioDir, cardProvider, irisProvider);
        gateways = new PaymentGatewayFactory()
                .register(CardMethod.class, new CardGatewayAdapter(cardProvider))
                .register(IrisMethod.class, new IrisGatewayAdapter(irisProvider));
        // Agency & Weather Service: ΕΝΑ σημείο μιλά με τον client του μαθήματος· το υπόλοιπο σύστημα βλέπει δικά του αντικείμενα
        servicesConfig = config.simulated() || !config.hasKey() ? config.asSimulated() : config;
        serviceClient = servicesConfig.simulated()
                ? new OfflineMockServer(scenarioDir, scenarioDir.resolveSibling("legacy"))
                : servicesConfig.client();
        int attempts = servicesConfig.maxAttempts();
        java.util.function.Supplier<java.util.Set<String>> knownPorts = () -> ports.findAll().stream().map(Port::getId).collect(java.util.stream.Collectors.toSet());
        weatherWindow = new FetchWindow(store, "weather");
        agencyWindow = new FetchWindow(store, "agency");
        weatherFeed = new WeatherProviders()
                .add("meteo", new MeteoWeatherAdapter(serviceClient, weatherWindow, attempts, knownPorts))
                .add("hnms", new HnmsWeatherAdapter(serviceClient, weatherWindow, attempts, knownPorts));
        String provider = store.getMeta(WEATHER_PROVIDER_META) != null ? store.getMeta(WEATHER_PROVIDER_META) : servicesConfig.weatherProvider();
        if (weatherFeed.choices().containsKey(provider)) weatherFeed.select(provider);
        weatherFeed.onChange(k -> store.putMeta(WEATHER_PROVIDER_META, k));
        agencyFeed = new MockAgencyAdapter(serviceClient, agencyWindow, attempts);
        agencyOutbox = new AgencyOutbox(serviceClient, outbound, store, attempts);

        // --- Services
        routes = new RouteNames(ports);
        scheduleService = new ScheduleService(templates, sailings);
        inventoryService = new InventoryService();
        pricingService = new PricingService(PromoCodeHandler.defaultChain())
                .withCabinBerths((vesselId, unitId) -> vessels.findById(vesselId).flatMap(v -> v.findUnit(unitId)).map(gr.tuc.tuclines.model.SeatUnit::getBerths).orElse(null));
        notificationService = new NotificationService(new ChannelSenderFactory(notifications), store, notifications);
        bookingService = new BookingService(sailings, vessels, bookings, inventoryService, pricingService, store, bus);
        ticketIssuer = new TicketIssuer(tickets, store);
        walletService = new WalletService(agencies, transactions, store);
        refundService = new RefundService(transactions, bookings, customers, gateways, walletService, notificationService, store);
        paymentService = new PaymentService(bookingService, customers, transactions, gateways, inventoryService, ticketIssuer,
                notificationService, routes, store);
        cancellationService = new CancellationService(bookingService, inventoryService, ticketIssuer, refundService, policies, notificationService);
        rescheduleService = new RescheduleService(bookingService, inventoryService, pricingService, customers, transactions, gateways,
                ticketIssuer, refundService, notificationService, routes, store);
        checkInService = new CheckInService(bookingService, inventoryService);
        agencyRequestProcessor = new AgencyRequestProcessor(agencyRequests, bookings, bookingService, walletService,
                cancellationService, ticketIssuer, inventoryService, policies, pricingService, refundService)
                .holdMinutes(servicesConfig.agencyHoldMinutes());
        salesReporter = new SalesReporter(agencyOutbox, bookingService);
        paymentService.setSalesReporter(salesReporter);
        cancellationService.setSalesReporter(salesReporter);
        rescheduleService.setSalesReporter(salesReporter);
        lifecycleService = new SailingLifecycleService(sailings, bookings, bookingService, ticketIssuer, inventoryService, bus);
        weatherEvaluationService = new WeatherEvaluationService(sailings, weatherBulletins, policies, lifecycleService);
        authService = new AuthService(customers, administrators, store);
        profileService = new ProfileService(customers, store);
        searchService = new SearchService(sailings, templates);
        adminService = new AdminService(ports, vessels, sailings, lifecycleService, refundService);

        // --- Observer: η σειρά μετράει — πρώτα ειδοποίηση (βλέπει τις ενεργές κρατήσεις), μετά επιστροφές
        bus.subscribe(SailingStatusChanged.class, new PassengerNotifier(bookings, notificationService, routes));
        bus.subscribe(SailingStatusChanged.class, new CancellationRefundListener(cancellationService));

        simulation = new SimulationEngine(clock, weatherFeed, agencyFeed, agencyOutbox, weatherEvaluationService, bookingService,
                agencyRequestProcessor, lifecycleService, refundService, simulationLog, store, bus, this::save);
    }

    private Path seedDir;
    /** Ο φάκελος των δεδομένων επίδειξης, για «Νέα εκτέλεση» από το GUI. */
    public void setSeedDir(Path dir) { seedDir = dir; }

    /**
     * Νέα εκτέλεση (workflow «Καθαρή εκτέλεση»): τα δεδομένα επανέρχονται στα δεδομένα επίδειξης, το ρολόι πάει
     * μία ώρα πριν από την αρχή του σεναρίου (το πρώτο βήμα επεξεργάζεται το D+0) και τα παράθυρα ανάκτησης
     * ξεκινούν από εκεί. Η υπηρεσία καθαρίζεται χωριστά με resetRun/setSession.
     * @return πόσα δρομολόγια σημειώθηκαν ως ολοκληρωμένα μέχρι την αρχή
     */
    public synchronized int newRun(LocalDateTime start) {
        if (seedDir == null) throw new IllegalStateException("Δεν έχει οριστεί φάκελος δεδομένων επίδειξης");
        LocalDateTime before = start.minusHours(1);
        Path work = store.getDataDir();
        prepareWorkingDir(seedDir, work, true);
        store.open(work);
        LocalDateTime seedClock = LocalDateTime.parse(store.getMeta(CLOCK_META));
        if (before.isBefore(seedClock))
            throw new gr.tuc.tuclines.service.BusinessException("Η αρχή του σεναρίου (" + start + ") είναι πριν από τα δεδομένα επίδειξης ("
                    + seedClock.plusHours(1) + ")· επιλέξτε ημέρα D+0 από " + seedClock.plusHours(1).toLocalDate() + " και μετά");
        policies.restore(store.getMeta(PolicyRegistry.REFUND), store.getMeta(PolicyRegistry.WEATHER), store.getMeta(PolicyRegistry.AGENCY));
        int completed = lifecycleService.completeBefore(before);
        clock.set(before);
        weatherWindow.reset(before);
        agencyWindow.reset(before);
        store.putMeta(CLOCK_META, before.toString());
        store.flushAll();
        return completed;
    }

    /** Χωρίς σενάρια εξωτερικών υπηρεσιών (π.χ. για τη δημιουργία δεδομένων επίδειξης). */
    public AppContext(Path workingDir) { this(workingDir, workingDir.resolve("no-scenarios")); }

    /** Αποθηκεύει δεδομένα και τρέχουσα ώρα προσομοίωσης. */
    public void save() {
        store.putMeta(CLOCK_META, clock.now().toString());
        store.flush();
    }

    /**
     * Αντιγράφει τα δεδομένα επίδειξης (seed) στον φάκελο εργασίας, αν αυτός είναι κενός
     * ή αν ζητηθεί επαναφορά. Τα seed δεν αλλάζουν ποτέ από την εφαρμογή.
     */
    public static void prepareWorkingDir(Path seedDir, Path workingDir, boolean reset) {
        try {
            Files.createDirectories(workingDir);
            boolean empty;
            try (Stream<Path> s = Files.list(workingDir)) { empty = s.findAny().isEmpty(); }
            if (!empty && !reset) return;
            if (reset) {
                try (Stream<Path> s = Files.list(workingDir)) {
                    for (Path p : (Iterable<Path>) s::iterator) Files.deleteIfExists(p);
                }
            }
            try (Stream<Path> s = Files.list(seedDir)) {
                for (Path p : (Iterable<Path>) s::iterator) {
                    if (p.toString().endsWith(".json")) {
                        Files.copy(p, workingDir.resolve(p.getFileName()), StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Αποτυχία προετοιμασίας δεδομένων", e);
        }
    }
}
