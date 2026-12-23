package gr.tuc.tuclines.view;

/** Οι οθόνες της εφαρμογής. Οι αριθμοί αντιστοιχούν στα storyboards της §7 της Φάσης ΙΙ. */
public enum Screens {
    LOGIN("Σύνδεση"),                          // 7.1
    PROFILE("Προφίλ"),                         // 7.2
    SEARCH("Δρομολόγια"),                      // 7.3
    BOOKING_DETAILS("Στοιχεία κράτησης"),      // 7.4
    PRICING("Τιμολόγηση"),                     // 7.5
    PAYMENT("Πληρωμή"),                        // 7.6
    CHECK_IN("Check-in"),                      // 7.7
    CANCEL("Ακύρωση"),                         // 7.8
    RESCHEDULE("Αλλαγή ημερομηνίας"),          // 7.9
    MY_BOOKINGS("Οι κρατήσεις μου"),           // 7.10
    NOTIFICATIONS("Ειδοποιήσεις"),             // 7.10
    ADMIN_SCHEDULE("Πρόγραμμα"),
    ADMIN_POLICIES("Πολιτικές"),
    ADMIN_MONITOR("Παρακολούθηση"),
    SIMULATION("Προσομοίωση"),
    ADMIN_SERVICES("Υπηρεσίες");

    private final String label;
    Screens(String label) { this.label = label; }
    public String label() { return label; }
}
