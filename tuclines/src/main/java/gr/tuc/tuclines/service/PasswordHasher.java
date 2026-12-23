package gr.tuc.tuclines.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;

/** Αποθήκευση κωδικών ως "salt:SHA-256(salt+κωδικός)", ποτέ ως απλό κείμενο. */
public final class PasswordHasher {
    private PasswordHasher() { }

    /** Το salt δίνεται ρητά (π.χ. το username) ώστε τα δεδομένα επίδειξης να είναι ντετερμινιστικά. */
    public static String hash(String password, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest((salt + ":" + password).getBytes(StandardCharsets.UTF_8));
            return salt + ":" + Base64.getEncoder().encodeToString(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static boolean matches(String password, String stored) {
        if (stored == null || !stored.contains(":")) return false;
        String salt = stored.substring(0, stored.indexOf(':'));
        return MessageDigest.isEqual(hash(password, salt).getBytes(StandardCharsets.UTF_8),
                stored.getBytes(StandardCharsets.UTF_8));
    }
}
