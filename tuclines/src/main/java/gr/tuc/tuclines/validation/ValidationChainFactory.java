package gr.tuc.tuclines.validation;

/** Συνθέτει την αλυσίδα ανά περίπτωση. Νέος κανόνας = νέος κρίκος + μία γραμμή εδώ. */
public final class ValidationChainFactory {
    private ValidationChainFactory() { }

    /** Νέα προσωρινή κράτηση (πελάτης ή πρακτορείο). */
    public static RequestHandler hold() {
        RequestHandler head = new Handlers.SailingBookable();
        head.then(new Handlers.Capacity());
        return head;
    }

    /** Πληρωμή και έκδοση από πελάτη. */
    public static RequestHandler customerIssue() {
        RequestHandler head = new Handlers.SailingBookable();
        head.then(new Handlers.HoldNotExpired()).then(new Handlers.PaymentMethodOwned());
        return head;
    }

    /** Έκδοση από πρακτορείο. */
    public static RequestHandler agencyIssue() {
        RequestHandler head = new Handlers.SailingBookable();
        head.then(new Handlers.HoldNotExpired()).then(new Handlers.CreditLimit());
        return head;
    }
}
