package gr.tuc.tuclines.controller;

import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.PaymentMethod;
import gr.tuc.tuclines.view.MainFrame;
import gr.tuc.tuclines.view.Screens;
import gr.tuc.tuclines.view.UiKit;
import gr.tuc.tuclines.view.customer.LoginView;
import gr.tuc.tuclines.view.customer.ProfileView;

import java.time.YearMonth;
import java.util.function.Consumer;

/** Σύνδεση/εγγραφή (7.1) και προφίλ (7.2). */
public class AccountController extends Controller {
    private final LoginView login;
    private final ProfileView profile;

    public AccountController(AppContext ctx, Session session, MainFrame frame, LoginView login, ProfileView profile, Runnable onLoggedIn) {
        super(ctx, session, frame);
        this.login = login;
        this.profile = profile;

        login.onLogin(e -> {
            var c = ctx.authService.loginCustomer(login.username(), login.password());
            if (c.isPresent()) { session.login(c.get()); login.reset(); onLoggedIn.run(); return; }
            var a = ctx.authService.loginAdmin(login.username(), login.password());
            if (a.isPresent()) { session.login(a.get()); login.reset(); onLoggedIn.run(); return; }
            login.clearPassword();
            login.showError("Μη έγκυρα στοιχεία σύνδεσης");
        });
        login.onRegister(e -> {
            LoginView.Registration r = login.askRegistration();
            if (r == null) return;
            attempt(login, () -> {
                Customer c = ctx.authService.register(r.username(), r.password(), r.fullName(), r.email(), r.phone());
                ctx.save();
                session.login(c);
                onLoggedIn.run();
                nav.status("Καλώς ήρθατε, " + c.getFullName() + ". Προσθέστε μια μέθοδο πληρωμής από το Προφίλ.", false);
            });
        });

        frame.onShow(Screens.PROFILE, () -> { reload(); profile.showCustomer(session.customer()); profile.clearMessage(); });
        profile.onSave(e -> attempt(profile, () -> {
            Customer c = session.customer();
            boolean pw = profile.passwordEntered();
            ctx.profileService.saveProfile(c, profile.fullName(), profile.email(), profile.phone(), profile.billing(),
                    profile.currentPassword(), profile.newPassword(), profile.confirmPassword());
            ctx.save();
            profile.clearPasswords();
            profile.showSuccess(pw ? "Τα στοιχεία και ο κωδικός αποθηκεύτηκαν" : "Τα στοιχεία αποθηκεύτηκαν");
        }));
        profile.onAddCard(e -> {
            ProfileView.CardInput in = profile.askCard();
            if (in != null) changeMethods(c -> ctx.profileService.addCard(c, in.holder(), in.number(), in.expiry(), YearMonth.from(now())), "Η κάρτα προστέθηκε");
        });
        profile.onAddIris(e -> {
            ProfileView.IrisInput in = profile.askIris();
            if (in != null) changeMethods(c -> ctx.profileService.addIris(c, in.mobile(), in.bank()), "Η μέθοδος IRIS προστέθηκε");
        });
        profile.onRemove(e -> {
            PaymentMethod m = profile.selectedMethod();
            if (m == null) { profile.showError("Επιλέξτε μέθοδο πληρωμής"); return; }
            if (UiKit.confirm(profile, "Αφαίρεση της μεθόδου «" + m.displayName() + "»;"))
                changeMethods(c -> ctx.profileService.removePaymentMethod(c, m.getId()), "Η μέθοδος αφαιρέθηκε");
        });
    }

    private void changeMethods(Consumer<Customer> change, String ok) {
        attempt(profile, () -> {
            change.accept(session.customer());
            ctx.save();
            profile.showMethods(session.customer().getPaymentMethods());
            profile.showSuccess(ok);
        });
    }

    private void reload() { ctx.customers.findById(session.customerId()).ifPresent(session::refresh); }
}
