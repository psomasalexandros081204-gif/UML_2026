package gr.tuc.tuclines.controller;

import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.event.BookingChanged;
import gr.tuc.tuclines.event.SailingStatusChanged;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.Screens;
import gr.tuc.tuclines.view.UiKit;
import gr.tuc.tuclines.view.admin.AdminMonitorView;
import gr.tuc.tuclines.view.admin.AdminPolicyView;
import gr.tuc.tuclines.view.admin.AdminScheduleView;
import gr.tuc.tuclines.view.admin.SimulationView;
import gr.tuc.tuclines.view.customer.BookingDetailsView;
import gr.tuc.tuclines.view.customer.CancelView;
import gr.tuc.tuclines.view.customer.CheckInView;
import gr.tuc.tuclines.view.customer.LoginView;
import gr.tuc.tuclines.view.customer.MyBookingsView;
import gr.tuc.tuclines.view.customer.NotificationsView;
import gr.tuc.tuclines.view.customer.PaymentView;
import gr.tuc.tuclines.view.customer.PricingView;
import gr.tuc.tuclines.view.customer.ProfileView;
import gr.tuc.tuclines.view.customer.RescheduleView;
import gr.tuc.tuclines.view.customer.SearchView;

import javax.swing.SwingUtilities;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Συναρμολόγηση του GUI: δημιουργεί όλα τα Views και τους Controllers, ορίζει το μενού ανά ρόλο και
 * ενημερώνει τις οθόνες όταν αλλάζει κάτι στο μοντέλο (γεγονότα από το EventBus — Observer).
 */
public class AppController {
    private static final List<Screens> CUSTOMER_MENU = List.of(Screens.SEARCH, Screens.MY_BOOKINGS, Screens.NOTIFICATIONS, Screens.PROFILE);
    private static final List<Screens> ADMIN_MENU = List.of(Screens.ADMIN_SCHEDULE, Screens.ADMIN_MONITOR, Screens.ADMIN_POLICIES, Screens.SIMULATION, Screens.ADMIN_SERVICES);
    /** Οθόνες που ανανεώνονται μόνες τους μετά από κάθε βήμα προσομοίωσης. */
    private static final Set<Screens> LIVE = EnumSet.of(Screens.MY_BOOKINGS, Screens.NOTIFICATIONS, Screens.ADMIN_SCHEDULE,
            Screens.ADMIN_MONITOR, Screens.SIMULATION);

    private final AppContext ctx;
    private final Session session = new Session();
    private final MainFrame frame = new MainFrame();
    private final MyBookingsController myBookings;
    private final AdminController admin;
    private final BookingFlowController flow;
    private final SimulationController simulation;
    private boolean refreshQueued;

    public AppController(AppContext ctx) {
        this.ctx = ctx;
        LoginView login = new LoginView();
        ProfileView profile = new ProfileView();
        SearchView search = new SearchView();
        BookingDetailsView details = new BookingDetailsView();
        PricingView pricing = new PricingView();
        PaymentView payment = new PaymentView();
        CheckInView checkIn = new CheckInView();
        CancelView cancel = new CancelView();
        RescheduleView reschedule = new RescheduleView();
        MyBookingsView bookings = new MyBookingsView();
        NotificationsView notifications = new NotificationsView();
        AdminScheduleView schedule = new AdminScheduleView();
        AdminPolicyView policies = new AdminPolicyView();
        AdminMonitorView monitor = new AdminMonitorView();
        SimulationView simView = new SimulationView();
        gr.tuc.tuclines.view.admin.AdminServicesView servicesView = new gr.tuc.tuclines.view.admin.AdminServicesView();

        frame.addScreen(Screens.LOGIN, login);
        frame.addScreen(Screens.PROFILE, profile);
        frame.addScreen(Screens.SEARCH, search);
        frame.addScreen(Screens.BOOKING_DETAILS, details);
        frame.addScreen(Screens.PRICING, pricing);
        frame.addScreen(Screens.PAYMENT, payment);
        frame.addScreen(Screens.CHECK_IN, checkIn);
        frame.addScreen(Screens.CANCEL, cancel);
        frame.addScreen(Screens.RESCHEDULE, reschedule);
        frame.addScreen(Screens.MY_BOOKINGS, bookings);
        frame.addScreen(Screens.NOTIFICATIONS, notifications);
        frame.addScreen(Screens.ADMIN_SCHEDULE, schedule);
        frame.addScreen(Screens.ADMIN_POLICIES, policies);
        frame.addScreen(Screens.ADMIN_MONITOR, monitor);
        frame.addScreen(Screens.SIMULATION, simView);
        frame.addScreen(Screens.ADMIN_SERVICES, servicesView);

        new AccountController(ctx, session, frame, login, profile, this::onLoggedIn);
        flow = new BookingFlowController(ctx, session, frame, search, details, pricing, payment);
        myBookings = new MyBookingsController(ctx, session, frame, bookings, notifications, checkIn, cancel, reschedule, flow);
        admin = new AdminController(ctx, session, frame, schedule, policies, monitor);
        simulation = new SimulationController(ctx, session, frame, simView, this::afterChange);
        new ServicesController(ctx, session, frame, servicesView, this::afterChange, simulation::isRunning);

        frame.nav().onNavigate(this::go);
        frame.nav().logoutButton().addActionListener(e -> logout());
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { exit(); }
        });

        // Observer: αλλαγές στο μοντέλο (από το GUI ή από τη προσομοίωση) → ανανέωση στο νήμα του Swing
        ctx.bus.subscribe(SailingStatusChanged.class, e -> queueRefresh());
        ctx.bus.subscribe(BookingChanged.class, e -> queueRefresh());

        updateClock();
        frame.nav().setSessionVisible(false);
        go(Screens.LOGIN);
    }

    public void start() { frame.setVisible(true); }
    public MainFrame frame() { return frame; }

    private void go(Screens s) { frame.show(s); }

    private void onLoggedIn() {
        frame.nav().setSessionVisible(true);
        if (session.isCustomer()) {
            frame.nav().setItems(CUSTOMER_MENU);
            frame.nav().setUser(session.customer().getFullName());
            myBookings.updateBadge();
            go(Screens.SEARCH);
            frame.clearHistory();
        } else {
            frame.nav().setItems(ADMIN_MENU);
            frame.nav().setUser("Διαχειριστής");   // σύντομο: το μενού του διαχειριστή έχει 5 επιλογές
            go(Screens.SIMULATION);
            frame.clearHistory();
        }
    }

    private void logout() {
        session.logout();
        // καμία οθόνη δεν κρατά δεδομένα του προηγούμενου χρήστη (αναζήτηση, κράτηση, πληρωμή, προφίλ…)
        frame.resetScreens();
        flow.resetSession();
        admin.resetSession();
        frame.nav().setItems(List.of());
        frame.nav().setSessionVisible(false);
        go(Screens.LOGIN);
        frame.clearHistory();
        frame.clearStatus();
    }

    private void queueRefresh() {
        if (refreshQueued) return;
        refreshQueued = true;
        SwingUtilities.invokeLater(() -> { refreshQueued = false; afterChange(); });
    }

    /** Μετά από βήμα προσομοίωσης ή αλλαγή στο μοντέλο: ρολόι, σήμα ειδοποιήσεων, και η τρέχουσα οθόνη αν είναι «ζωντανή». */
    private void afterChange() {
        updateClock();
        if (session.isCustomer()) myBookings.updateBadge();
        // Ανανεώνεται η οθόνη που βλέπει πραγματικά ο χρήστης (και όταν έφτασε σε αυτήν από κουμπί, όχι από το μενού)
        if (LIVE.contains(frame.current()) && (session.isCustomer() || session.isAdmin())) frame.refresh();
    }

    private void updateClock() { frame.nav().setClock(UiKit.dateTime(ctx.clock.now()));
        frame.nav().setClockTooltip("Ώρα προσομοίωσης"); }

    private void exit() {
        if (simulation.isRunning() && !UiKit.confirm(frame, "Η προσομοίωση τρέχει. Έξοδος μετά το τρέχον βήμα;")) return;
        simulation.stopAuto();
        ctx.save();
        frame.dispose();
        System.exit(0);
    }
}
