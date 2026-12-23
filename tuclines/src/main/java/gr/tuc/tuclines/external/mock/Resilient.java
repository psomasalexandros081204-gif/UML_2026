package gr.tuc.tuclines.external.mock;

import com.google.gson.JsonParseException;
import gr.tuc.plh302.mock.MockServerException;
import gr.tuc.tuclines.external.ServiceUnavailableException;

/**
 * Κλήση προς τον διακομιστή του μαθήματος με επαναλήψεις, σύμφωνα με τον οδηγό (§5):
 * <ul>
 *   <li>καμία απάντηση, 5xx, 408, 429 ({@code isTransient()}) → νέα προσπάθεια·</li>
 *   <li>4xx → λάθος δικό μας, καμία επανάληψη·</li>
 *   <li>απάντηση 200 με κομμένο/άκυρο σώμα → νέα προσπάθεια· γι' αυτό η μετατροπή γίνεται ΜΕΣΑ στην
 *       επανάληψη, ώστε μια κομμένη απάντηση να μην επεξεργάζεται ποτέ μερικώς.</li>
 * </ul>
 * Μετά τις προσπάθειες πετά {@link ServiceUnavailableException}: ο καλών δεν προχωρά το παράθυρο χρόνου.
 */
public final class Resilient {
    private Resilient() { }

    /** Μία κλήση και η μετατροπή της απάντησης σε δικά μας αντικείμενα. */
    @FunctionalInterface
    public interface Call<T> { T run() throws MockServerException; }

    /** Αναμονή ανάμεσα στις προσπάθειες (ms)· 0 στα tests. */
    private static volatile long backoffMillis = 300;

    public static void setBackoffMillis(long ms) { backoffMillis = Math.max(0, ms); }

    public static <T> T call(String service, int maxAttempts, Call<T> call) {
        String last = "";
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return call.run();
            } catch (MockServerException e) {
                last = describe(e);
                if (!e.isTransient()) throw new gr.tuc.tuclines.external.RequestRejectedException(service + ": " + last + " — δεν ξαναδοκιμάζεται", e.getStatus());
            } catch (JsonParseException | IllegalArgumentException | IllegalStateException | ClassCastException | NullPointerException e) {
                String why = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage().replaceAll("^[\\w.]+Exception: ", "");
                last = "άκυρη απάντηση (" + abbreviate(why) + ")";
            }
            if (attempt < maxAttempts && backoffMillis > 0) sleep(backoffMillis * attempt);
        }
        throw new ServiceUnavailableException(service + ": " + last + " — " + maxAttempts + " προσπάθειες");
    }

    static String describe(MockServerException e) {
        if (e.getStatus() < 0) return "δεν απάντησε (" + e.getMessage() + ")";
        String body = e.getBody() == null ? "" : " " + abbreviate(e.getBody());
        return "HTTP " + e.getStatus() + body;
    }

    private static String abbreviate(String s) { s = s.replaceAll("\\s+", " ").replaceAll(" See https?://\\S+", ""); return s.length() > 90 ? s.substring(0, 90) + "…" : s; }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
