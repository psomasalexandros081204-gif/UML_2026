package gr.tuc.tuclines.notification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Οι συγκεκριμένοι τύποι μηνυμάτων (αφαίρεση του Bridge). */
public final class Messages {
    private Messages() { }
    static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");
    /** Ποσό με ελληνική μορφή, π.χ. «1.234,50 €». */
    static String eur(BigDecimal v) { return String.format(java.util.Locale.forLanguageTag("el-GR"), "%,.2f €", v); }

    public static class BookingConfirmation extends NotificationMessage {
        private final String bookingId, route; private final LocalDateTime departure; private final BigDecimal total;
        public BookingConfirmation(ChannelSender s, String bookingId, String route, LocalDateTime departure, BigDecimal total) {
            super(s); this.bookingId = bookingId; this.route = route; this.departure = departure; this.total = total;
        }
        @Override public String title() { return "Επιβεβαίωση κράτησης " + bookingId; }
        @Override public String body() {
            return "Τα εισιτήρια για " + route + " στις " + WHEN.format(departure) + " εκδόθηκαν. Σύνολο: " + eur(total) + ".";
        }
    }

    public static class DelayNotice extends NotificationMessage {
        private final String route; private final LocalDateTime newDeparture; private final String reason;
        public DelayNotice(ChannelSender s, String route, LocalDateTime newDeparture, String reason) {
            super(s); this.route = route; this.newDeparture = newDeparture; this.reason = reason;
        }
        @Override public String title() { return "Καθυστέρηση δρομολογίου " + route; }
        @Override public String body() {
            return "Νέα εκτιμώμενη αναχώρηση: " + WHEN.format(newDeparture) + ". Αιτία: " + reason
                    + ". Μπορείτε να ακυρώσετε με πλήρη επιστροφή ή να αλλάξετε ημερομηνία χωρίς χρέωση.";
        }
    }

    public static class CancellationNotice extends NotificationMessage {
        private final String route; private final LocalDateTime departure; private final String reason;
        public CancellationNotice(ChannelSender s, String route, LocalDateTime departure, String reason) {
            super(s); this.route = route; this.departure = departure; this.reason = reason;
        }
        @Override public String title() { return "Ακύρωση δρομολογίου " + route; }
        @Override public String body() {
            return "Το δρομολόγιο της " + WHEN.format(departure) + " ακυρώθηκε (" + reason
                    + "). Θα λάβετε αυτόματα πλήρη επιστροφή στο αρχικό μέσο πληρωμής.";
        }
    }

    public static class RefundNotice extends NotificationMessage {
        private final String bookingId; private final BigDecimal amount;
        public RefundNotice(ChannelSender s, String bookingId, BigDecimal amount) {
            super(s); this.bookingId = bookingId; this.amount = amount;
        }
        @Override public String title() { return "Επιστροφή χρημάτων " + bookingId; }
        @Override public String body() { return "Επιστράφηκαν " + eur(amount) + " για την κράτηση " + bookingId + "."; }
    }

    /** Αποτυχημένη πληρωμή: ο πελάτης μαθαίνει την αιτία και ως πότε ισχύει ακόμη η προσωρινή κράτηση. */
    public static class PaymentFailed extends NotificationMessage {
        private final String bookingId, method, reason; private final BigDecimal amount; private final LocalDateTime holdUntil;
        public PaymentFailed(ChannelSender s, String bookingId, BigDecimal amount, String method, String reason, LocalDateTime holdUntil) {
            super(s); this.bookingId = bookingId; this.amount = amount; this.method = method; this.reason = reason; this.holdUntil = holdUntil;
        }
        @Override public String title() { return "Η πληρωμή δεν ολοκληρώθηκε · " + bookingId; }
        @Override public String body() {
            return "Η χρέωση " + eur(amount) + " (" + method + ") απορρίφθηκε: " + reason + ". Η προσωρινή κράτηση ισχύει έως "
                    + HOUR.format(holdUntil) + "· δοκιμάστε άλλον τρόπο πληρωμής από «Οι κρατήσεις μου».";
        }
    }

    public static class BookingCancelled extends NotificationMessage {
        private final String bookingId; private final BigDecimal refund;
        public BookingCancelled(ChannelSender s, String bookingId, BigDecimal refund) {
            super(s); this.bookingId = bookingId; this.refund = refund;
        }
        @Override public String title() { return "Ακύρωση κράτησης " + bookingId; }
        @Override public String body() {
            return refund.signum() > 0 ? "Η κράτηση ακυρώθηκε. Ποσό επιστροφής: " + eur(refund) + "."
                    : "Η κράτηση ακυρώθηκε χωρίς επιστροφή χρημάτων, σύμφωνα με την πολιτική ακυρώσεων.";
        }
    }
}
