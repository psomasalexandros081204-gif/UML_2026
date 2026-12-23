package gr.tuc.tuclines.simulation;

import gr.tuc.tuclines.model.SimulationLogEntry;

import java.time.LocalDateTime;
import java.util.List;

/** Τι έγινε σε ένα ωριαίο βήμα. */
public record StepReport(LocalDateTime time, List<SimulationLogEntry> entries) {
    public boolean hasWarnings() { return entries.stream().anyMatch(e -> e.getLevel() == SimulationLogEntry.Level.WARN); }
}
