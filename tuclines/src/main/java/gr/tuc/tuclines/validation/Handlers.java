package gr.tuc.tuclines.validation;

import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.Sailing;

import java.time.format.DateTimeFormatter;

/** Οι συγκεκριμένοι κρίκοι της αλυσίδας. */
public final class Handlers {
    private Handlers() { }
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    /** Το δρομολόγιο δέχεται κρατήσεις και δεν έχει κλείσει το check-in (1 ώρα πριν). */
    public static class SailingBookable extends RequestHandler {
        @Override protected String check(ValidationContext c) {
            Sailing s = c.sailing();
            if (!s.getStatus().isBookable()) return "Το δρομολόγιο δεν δέχεται κρατήσεις (" + s.getStatus().label() + ")";
            if (!c.now().isBefore(s.effectiveDeparture().minusHours(1)))
                return "Οι κρατήσεις έκλεισαν: το check-in έκλεισε στις " + HM.format(s.effectiveDeparture().minusHours(1));
            return null;
        }
    }

    /** Η κράτηση είναι προσωρινή και η προθεσμία πληρωμής δεν έχει λήξει (ΚΠ-ΧΩΡ-3). */
    public static class HoldNotExpired extends RequestHandler {
        @Override protected String check(ValidationContext c) {
            if (c.booking().getStatus() != BookingStatus.PROVISIONAL)
                return "Η κράτηση δεν είναι προσωρινή (" + c.booking().getStatus().label() + ")";
            // Αίτημα πρακτορείου: εμπρόθεσμο έως και την προθεσμία· πελάτης στο GUI: μέχρι πριν από αυτήν
            boolean expired = c.agency() != null ? !c.booking().acceptsRequestAt(c.now()) : c.booking().isHoldExpiredAt(c.now());
            if (expired)
                return "Η προθεσμία πληρωμής έληξε στις " + HM.format(c.booking().getExpiresAt());
            return null;
        }
    }

    /** Όλες οι δεσμεύσεις χωρούν στο απόθεμα (ΚΠ-ΧΩΡ-1, όλα ή τίποτα). */
    public static class Capacity extends RequestHandler {
        @Override protected String check(ValidationContext c) {
            return c.sailing().getInventory().firstProblem(c.booking().getAllocations());
        }
    }

    /** Η έκδοση δεν ξεπερνά το όριο πίστωσης του πρακτορείου (ΚΠ-ΠΡΑ-3). */
    public static class CreditLimit extends RequestHandler {
        @Override protected String check(ValidationContext c) {
            if (c.agency() == null) return "Άγνωστο πρακτορείο";
            if (!c.agency().getWallet().canDebit(c.amount()))
                return "Υπέρβαση ορίου πίστωσης: διαθέσιμα " + gr.tuc.tuclines.service.Text.eur(c.agency().getWallet().available()) + ", απαιτούνται " + gr.tuc.tuclines.service.Text.eur(c.amount());
            return null;
        }
    }

    /** Η μέθοδος πληρωμής ανήκει στον πελάτη της κράτησης. */
    public static class PaymentMethodOwned extends RequestHandler {
        @Override protected String check(ValidationContext c) {
            if (c.customer() == null || !c.customer().getId().equals(c.booking().getCustomerId()))
                return "Η κράτηση δεν ανήκει σε αυτόν τον πελάτη";
            if (c.method() == null || c.customer().findPaymentMethod(c.method().getId()).isEmpty())
                return "Επιλέξτε μια αποθηκευμένη μέθοδο πληρωμής";
            return null;
        }
    }
}
