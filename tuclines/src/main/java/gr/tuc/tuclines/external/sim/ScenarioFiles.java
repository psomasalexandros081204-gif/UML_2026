package gr.tuc.tuclines.external.sim;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Τα σενάρια (data/scenarios/*.json) παίζουν τον ρόλο των εξωτερικών συστημάτων όσο
 * δεν έχουμε τα πραγματικά APIs. Αλλάζοντας ένα σενάριο αλλάζει η επίδειξη, όχι ο κώδικας.
 */
public final class ScenarioFiles {
    private ScenarioFiles() { }

    /** Διαβάζει ένα αρχείο σεναρίου ή επιστρέφει null αν δεν υπάρχει. */
    public static JsonElement read(Path dir, String name) {
        Path f = dir.resolve(name);
        if (!Files.exists(f)) return null;
        try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(r);
        } catch (IOException e) {
            throw new UncheckedIOException("Αποτυχία ανάγνωσης σεναρίου " + f, e);
        }
    }
}
