package gr.tuc.tuclines.tools;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import gr.tuc.tuclines.external.mock.ServicesConfig;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Διαστήματα RESERVE → ISSUE των πρακτορείων: για κάθε ISSUE βρίσκει το RESERVE με τον ίδιο κωδικό πρακτορείου
 * και αναφορά και δίνει τα λεπτά ανάμεσά τους, από το μεγαλύτερο. Δείχνει ποια ISSUE φτάνουν μετά τη διάρκεια
 * δέσμευσης (rules.agencyHoldMinutes) και βοηθά να επιλεγεί η τιμή της.
 *
 * <p>Διαβάζει αρχεία JSON με πίνακα "requests": τις απαντήσεις της Agency Service που αποθηκεύει το MockDump
 * (data/mock-dump/requests) ή ένα αρχείο σεναρίου (data/scenarios/offline-scenario.json).
 * Εκτέλεση: {@code mvn compile exec:java "-Dmain.class=gr.tuc.tuclines.tools.HoldGapReport" "-Dexec.args=<φάκελος ή αρχείο>"}
 */
public final class HoldGapReport {
    private static final DateTimeFormatter SHOW = DateTimeFormatter.ofPattern("dd/MM HH:mm");

    public record Gap(String agency, String ref, LocalDateTime reserved, LocalDateTime issued) {
        public long minutes() { return Duration.between(reserved, issued).toMinutes(); }
    }

    private HoldGapReport() { }

    /** Ζεύγη RESERVE → ISSUE από αιτήματα σε μορφή Agency Service, ταξινομημένα από το μεγαλύτερο διάστημα. */
    public static List<Gap> gaps(List<JsonObject> requests) {
        List<JsonObject> sorted = new ArrayList<>(requests);
        sorted.removeIf(r -> text(r, "createdAt") == null);
        sorted.sort(Comparator.comparing(r -> LocalDateTime.parse(text(r, "createdAt"))));
        Map<String, LocalDateTime> reserved = new HashMap<>();
        List<Gap> gaps = new ArrayList<>();
        for (JsonObject r : sorted) {
            String code = text(r, "agencyCode"), ref = text(r, "agencyRef"), type = text(r, "type");
            if (code == null || ref == null || type == null) continue;
            String key = code + "/" + ref;
            LocalDateTime t = LocalDateTime.parse(text(r, "createdAt"));
            if (type.equals("RESERVE")) reserved.putIfAbsent(key, t);
            else if (type.equals("ISSUE") && reserved.containsKey(key)) gaps.add(new Gap(code, ref, reserved.get(key), t));
        }
        gaps.sort(Comparator.comparingLong(Gap::minutes).reversed());
        return gaps;
    }

    /** Διαβάζει ένα αρχείο ή όλα τα *.json ενός φακέλου. Αρχεία χωρίς πίνακα "requests" αγνοούνται. */
    public static List<JsonObject> read(Path fileOrDir) throws IOException {
        List<Path> files = new ArrayList<>();
        if (Files.isDirectory(fileOrDir)) {
            try (Stream<Path> s = Files.list(fileOrDir)) {
                s.filter(p -> p.toString().endsWith(".json")).sorted().forEach(files::add);
            }
        } else files.add(fileOrDir);
        List<JsonObject> out = new ArrayList<>();
        for (Path f : files) {
            try {
                JsonElement root = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8));
                if (!root.isJsonObject() || !root.getAsJsonObject().has("requests")) continue;
                for (JsonElement e : root.getAsJsonObject().getAsJsonArray("requests"))
                    if (e.isJsonObject()) out.add(e.getAsJsonObject());
            } catch (RuntimeException e) {
                // κομμένο ή κενό αρχείο: δεν σταματά την αναφορά
            }
        }
        return out;
    }

    /** Κείμενο αναφοράς· διάστημα ίσο με τη διάρκεια δέσμευσης θεωρείται εμπρόθεσμο (όπως στο Booking.acceptsRequestAt). */
    public static String report(List<Gap> gaps, int holdMinutes) {
        StringBuilder sb = new StringBuilder();
        sb.append("Διαστήματα RESERVE → ISSUE (διάρκεια δέσμευσης ").append(holdMinutes).append(" λεπτά)\r\n");
        if (gaps.isEmpty()) return sb.append("Δεν βρέθηκαν ζεύγη RESERVE → ISSUE.\r\n").toString();
        long late = 0;
        for (Gap g : gaps) {
            boolean after = g.minutes() > holdMinutes;
            if (after) late++;
            sb.append(String.format("%-6s %-12s RESERVE %s → ISSUE %s  %4d′%s%n", g.agency(), g.ref(),
                    SHOW.format(g.reserved()), SHOW.format(g.issued()), g.minutes(), after ? "  μετά τη λήξη" : ""));
        }
        sb.append(gaps.size()).append(" ζεύγη· ").append(late).append(" μετά τη λήξη· μεγαλύτερο διάστημα ")
          .append(gaps.get(0).minutes()).append(" λεπτά (").append(gaps.get(0).ref()).append(")\r\n");
        return sb.toString();
    }

    public static void main(String[] args) throws IOException {
        Path in = Path.of(args.length > 0 ? args[0] : "data/mock-dump/requests");
        int hold = ServicesConfig.load(Path.of(".")).agencyHoldMinutes();
        String text = report(gaps(read(in)), hold);
        System.out.print(text);
        if (Files.isDirectory(in)) {   // φάκελος του MockDump: η αναφορά γράφεται δίπλα του (data/mock-dump/_hold-gaps.txt)
            Path out = in.toAbsolutePath().getParent().resolve("_hold-gaps.txt");
            Files.writeString(out, text, StandardCharsets.UTF_8);
            System.out.println("Αποθηκεύτηκε στο " + out);
        }
    }

    private static String text(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : null;
    }
}
