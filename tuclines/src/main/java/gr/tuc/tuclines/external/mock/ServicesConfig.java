package gr.tuc.tuclines.external.mock;

import gr.tuc.plh302.mock.MockServerClient;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Ρυθμίσεις των εξωτερικών υπηρεσιών από το config.properties (δεν ανεβαίνει στο Git).
 * Το κλειδί της ομάδας υπάρχει μόνο εκεί, ποτέ στον κώδικα.
 */
public record ServicesConfig(boolean simulated, String apiKey, String baseUrl, int timeoutSeconds, int maxAttempts, String weatherProvider,
                             int agencyHoldMinutes) {

    public static final String FILE = "config.properties";

    /** Χωρίς αρχείο ρυθμίσεων: προσομοιωμένες υπηρεσίες. */
    public static ServicesConfig offline() { return new ServicesConfig(true, "", MockServerClient.DEFAULT_URL, 5, 3, "meteo", 60); }

    public static ServicesConfig load(Path dir) {
        Path f = dir.resolve(FILE);
        if (!Files.exists(f)) return offline();
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(f)) {
            p.load(in);
        } catch (IOException e) {
            return offline();
        }
        String base = p.getProperty("services.baseUrl", "").trim();
        return new ServicesConfig(
                Boolean.parseBoolean(p.getProperty("services.simulated", "true").trim()),
                p.getProperty("services.apiKey", "").trim(),
                base.isEmpty() ? MockServerClient.DEFAULT_URL : base,
                parse(p.getProperty("services.timeoutSeconds"), 5, 1),
                parse(p.getProperty("services.maxAttempts"), 3, 1),
                p.getProperty("services.weatherProvider", "meteo").trim().toLowerCase(),
                parse(p.getProperty("rules.agencyHoldMinutes"), 60, 1));
    }

    /** Ίδιες ρυθμίσεις, αλλά με προσομοιωμένες υπηρεσίες (π.χ. όταν λείπει το κλειδί). */
    public ServicesConfig asSimulated() { return new ServicesConfig(true, apiKey, baseUrl, timeoutSeconds, maxAttempts, weatherProvider, agencyHoldMinutes); }

    public boolean hasKey() { return apiKey != null && !apiKey.isBlank(); }

    public MockServerClient client() { return new MockServerClient(baseUrl, apiKey, timeoutSeconds); }

    private static int parse(String v, int def, int min) {
        try { return Math.max(min, Integer.parseInt(v.trim())); } catch (RuntimeException e) { return def; }
    }
}
