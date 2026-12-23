package gr.tuc.tuclines.external.payment;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Adaptee: προσομοίωση παρόχου καρτών με ΔΙΚΗ ΤΟΥ διεπαφή (ποσά σε λεπτά, κωδικοί απόκρισης "00"/"05"/"91").
 * Όταν δοθεί το πραγματικό API, αντικαθίσταται από τον client του — ο CardGatewayAdapter αλλάζει, τίποτε άλλο.
 */
public class SimulatedCardProvider {
    /** Απόκριση με τη μορφή του παρόχου. */
    public record AuthResponse(String responseCode, String authCode, String text) { }

    private final Set<String> declinedTokens = new HashSet<>();
    private final Set<LocalDateTime> offlineHours = new HashSet<>();
    private final Supplier<LocalDateTime> clock;
    private int sequence;

    public SimulatedCardProvider(Supplier<LocalDateTime> clock) { this.clock = clock; }

    public void declineToken(String token) { declinedTokens.add(token); }
    public void offlineAt(LocalDateTime hour) { offlineHours.add(hour); }

    public synchronized AuthResponse authorize(String cardToken, long amountCents, String currency, String merchantRef) {
        if (offlineHours.contains(clock.get())) return new AuthResponse("91", null, "Issuer or switch inoperative");
        if (declinedTokens.contains(cardToken)) return new AuthResponse("05", null, "Do not honour");
        return new AuthResponse("00", String.format("AUTH%06d", ++sequence), "Approved");
    }

    public synchronized AuthResponse reverse(String authCode, long amountCents, String merchantRef) {
        if (offlineHours.contains(clock.get())) return new AuthResponse("91", null, "Issuer or switch inoperative");
        return new AuthResponse("00", String.format("RFND%06d", ++sequence), "Approved");
    }
}
