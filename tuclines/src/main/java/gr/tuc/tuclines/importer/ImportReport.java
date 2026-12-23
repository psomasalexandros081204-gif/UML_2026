package gr.tuc.tuclines.importer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Ό,τι διαπιστώθηκε κατά την εισαγωγή: πόσα εισήχθησαν και κάθε ασυνέπεια του παλιού προγράμματος. */
public class ImportReport {
    public record Issue(boolean error, String file, int line, String message) {
        @Override public String toString() { return (error ? "ΣΦΑΛΜΑ " : "Προσοχή ") + file + (line > 0 ? ":" + line : "") + " — " + message; }
    }

    private final List<Issue> issues = new ArrayList<>();
    private final Map<String, Integer> counts = new LinkedHashMap<>();

    public void warn(String file, int line, String msg) { issues.add(new Issue(false, file, line, msg)); }
    public void error(String file, int line, String msg) { issues.add(new Issue(true, file, line, msg)); }
    public void count(String what, int n) { counts.merge(what, n, Integer::sum); }

    public List<Issue> issues() { return List.copyOf(issues); }
    public Map<String, Integer> counts() { return Map.copyOf(counts); }
    public boolean hasErrors() { return issues.stream().anyMatch(Issue::error); }

    public String text() {
        StringBuilder b = new StringBuilder("Εισαγωγή δεδομένων παλιού προγράμματος (TUCRES v2.3)\r\n\r\n");
        counts.forEach((k, v) -> b.append(String.format("  %-28s %d%n", k, v)));
        b.append("\r\nΑσυνέπειες (").append(issues.size()).append("):\r\n");
        if (issues.isEmpty()) b.append("  καμία\r\n");
        for (Issue i : issues) b.append("  ").append(i).append("\r\n");
        return b.toString();
    }
}
