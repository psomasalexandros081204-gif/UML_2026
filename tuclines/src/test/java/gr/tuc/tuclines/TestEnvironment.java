package gr.tuc.tuclines;

import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.app.DemoDataGenerator;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Πλήρες περιβάλλον με τα δεδομένα επίδειξης σε προσωρινό φάκελο. */
public final class TestEnvironment {
    private TestEnvironment() { }

    /** Χωρίς σενάρια εξωτερικών υπηρεσιών (όλα διαθέσιμα, καμία κάρτα δεν απορρίπτεται). */
    public static AppContext fresh(Path tmp) { return fresh(tmp, tmp.resolve("no-scenarios")); }

    private static Path cachedSeed;

    /** Τα δεδομένα επίδειξης (εισαγωγή του παλιού προγράμματος + λογαριασμοί/κρατήσεις επίδειξης), μία φορά ανά εκτέλεση. */
    public static synchronized Path seed() {
        try {
            if (cachedSeed == null) {
                Path dir = Files.createTempDirectory("tuclines-seed");
                DemoDataGenerator.generate(dir, Path.of("data", "legacy"));
                cachedSeed = dir;
            }
            return cachedSeed;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static AppContext fresh(Path tmp, Path scenarioDir) {
        Path work = tmp.resolve("work");
        AppContext.prepareWorkingDir(seed(), work, true);
        return new AppContext(work, scenarioDir);
    }

    /** Με το σενάριο επίδειξης χωρίς δίκτυο (data/scenarios): αιτήματα, δελτία, βλάβες, πληρωμές. */
    public static AppContext demoScenario(Path tmp) {
        gr.tuc.tuclines.external.mock.Resilient.setBackoffMillis(0);
        return fresh(tmp, Path.of("data", "scenarios"));
    }

    /** Φάκελος σεναρίων με ένα payments.json που απορρίπτει τη δοκιμαστική κάρτα της Κατερίνας. */
    public static Path paymentsScenario(Path tmp) {
        try {
            Path dir = Files.createDirectories(tmp.resolve("scen"));
            Files.writeString(dir.resolve("payments.json"), "{\"declinedCardTokens\": [\"tok_card_declined\"]}");
            return dir;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
