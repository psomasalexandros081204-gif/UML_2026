package gr.tuc.tuclines.external;

/** Η υπηρεσία απέρριψε το αίτημά μας (4xx): λάθος δικό μας, δεν έχει νόημα νέα προσπάθεια. */
public class RequestRejectedException extends ServiceUnavailableException {
    private final int status;
    public RequestRejectedException(String message, int status) { super(message); this.status = status; }
    public int status() { return status; }
}
