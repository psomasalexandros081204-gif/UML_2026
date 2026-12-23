package gr.tuc.tuclines.pricing;

/** Ο κωδικός δεν υπάρχει ή δεν ισχύει για αυτή την κράτηση. */
public class InvalidPromoCodeException extends RuntimeException {
    public InvalidPromoCodeException(String message) { super(message); }
}
