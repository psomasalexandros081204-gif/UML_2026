package gr.tuc.tuclines.model;

import java.time.LocalDateTime;

/** Εγγραφή του ημερολογίου προσομοίωσης (FR-16): τι έγινε, σε ποιο βήμα, σε ποια ώρα. */
public class SimulationLogEntry implements Identifiable {
    public enum Level { INFO, WARN }

    private String id;
    private LocalDateTime time;
    private int step;
    private Level level;
    private String message;

    public SimulationLogEntry() { }
    public SimulationLogEntry(String id, LocalDateTime time, int step, Level level, String message) {
        this.id = id; this.time = time; this.step = step; this.level = level; this.message = message;
    }
    @Override public String getId() { return id; }
    public LocalDateTime getTime() { return time; }
    public int getStep() { return step; }
    public Level getLevel() { return level; }
    public String getMessage() { return message; }
    @Override public String toString() { return time + " [" + step + "] " + (level == Level.WARN ? "! " : "") + message; }
}
