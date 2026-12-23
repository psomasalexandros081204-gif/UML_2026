package gr.tuc.tuclines.controller;

import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingInventory;
import gr.tuc.tuclines.model.Vessel;
import gr.tuc.tuclines.pricing.InvalidPromoCodeException;
import gr.tuc.tuclines.service.BusinessException;
import gr.tuc.tuclines.view.Navigator;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import java.time.LocalDateTime;

/**
 * Βάση των controllers (MVC): έχουν πρόσβαση στο μοντέλο (services μέσω AppContext), στη σύνδεση
 * και στην πλοήγηση. Τα σφάλματα κανόνων πεδίου εμφανίζονται στην οθόνη, δεν «σκάνε».
 */
abstract class Controller {
    protected final AppContext ctx;
    protected final Session session;
    protected final Navigator nav;

    protected Controller(AppContext ctx, Session session, Navigator nav) {
        this.ctx = ctx; this.session = session; this.nav = nav;
    }

    /** Εκτελεί μια ενέργεια χρήστη· παραβίαση κανόνα → μήνυμα στην οθόνη. Επιστρέφει αν πέτυχε. */
    protected boolean attempt(Screen screen, Runnable action) {
        try {
            screen.clearMessage();
            action.run();
            return true;
        } catch (BusinessException | InvalidPromoCodeException | SailingInventory.CapacityException | IllegalArgumentException | IllegalStateException e) {
            screen.showError(e.getMessage());
            return false;
        }
    }

    protected LocalDateTime now() { return ctx.clock.now(); }

    protected String vesselName(Sailing s) { return ctx.vessels.findById(s.getVesselId()).map(Vessel::getName).orElse(s.getVesselId()); }

    /** «Χανιά (Σούδα) → Πειραιάς · Κυρ 10/01/2027 21:00 · Κνωσός Παλάς», με την καθυστέρηση αν υπάρχει. */
    protected String describe(Sailing s) {
        String when = UiKit.dateTime(s.getScheduledDeparture());
        if (s.getDelayMinutes() > 0) when += " (νέα ώρα " + UiKit.time(s.effectiveDeparture()) + ")";
        return ctx.routes.of(s) + " · " + when + " · " + vesselName(s);
    }

    protected String statusText(Sailing s) {
        String t = s.getStatus().label();
        if (s.getDelayMinutes() > 0 && !s.getStatus().isFinal()) t += " · +" + s.getDelayMinutes() / 60 + "ω";
        return t;
    }
}
