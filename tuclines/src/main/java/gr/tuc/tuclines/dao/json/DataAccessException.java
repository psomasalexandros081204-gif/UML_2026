package gr.tuc.tuclines.dao.json;

/** Σφάλμα πρόσβασης στα αρχεία δεδομένων. */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) { super(message, cause); }
}
