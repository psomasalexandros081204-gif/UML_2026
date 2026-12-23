package gr.tuc.tuclines.service;

/** Παραβίαση κανόνα πεδίου, με μήνυμα κατάλληλο για τον χρήστη. */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) { super(message); }
}
