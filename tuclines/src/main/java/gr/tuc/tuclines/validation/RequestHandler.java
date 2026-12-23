package gr.tuc.tuclines.validation;

import gr.tuc.tuclines.service.BusinessException;

/**
 * Chain of Responsibility: κάθε κρίκος ελέγχει ΕΝΑ κριτήριο. Ο πρώτος που αποτυγχάνει σταματά
 * το αίτημα με αιτιολογία· αλλιώς το περνά στον επόμενο. Κοινοί κρίκοι για πελάτες και πρακτορεία,
 * διαφορετική σύνθεση ανά πηγή (ValidationChainFactory).
 */
public abstract class RequestHandler {
    private RequestHandler next;

    public RequestHandler then(RequestHandler next) { this.next = next; return next; }

    public final void validate(ValidationContext ctx) {
        String problem = check(ctx);
        if (problem != null) throw new BusinessException(problem);
        if (next != null) next.validate(ctx);
    }

    /** @return περιγραφή του προβλήματος, ή null αν ο έλεγχος πέρασε */
    protected abstract String check(ValidationContext ctx);
}
