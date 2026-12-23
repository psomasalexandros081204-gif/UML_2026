package gr.tuc.tuclines.view;

/** Ό,τι χρειάζεται ένας controller για να αλλάξει οθόνη και να δείξει μήνυμα, χωρίς να ξέρει το παράθυρο. */
public interface Navigator {
    /** Εμφανίζει μια οθόνη· η τρέχουσα μπαίνει στο ιστορικό για το «Πίσω». */
    void show(Screens screen);
    /** Επιστροφή στην προηγούμενη οθόνη του ιστορικού· αν δεν υπάρχει, στην fallback. */
    void back(Screens fallback);
    /** Η οθόνη από την οποία ήρθε ο χρήστης στην τρέχουσα (ή null). */
    Screens previous();
    /** Σβήνει το ιστορικό, π.χ. μετά από ολοκληρωμένη αγορά, ώστε το «Πίσω» να μη γυρίζει σε οθόνη που δεν ισχύει πια. */
    void clearHistory();
    void status(String message, boolean error);
}
