package gr.tuc.tuclines.external;

/** Η εξωτερική υπηρεσία δεν απάντησε ή απάντησε με άκυρο μήνυμα. */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message) { super(message); }
    public ServiceUnavailableException(String message, Throwable cause) { super(message, cause); }
}
