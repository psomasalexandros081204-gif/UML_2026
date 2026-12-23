package gr.tuc.tuclines.event;

import java.time.LocalDateTime;

/** Ολοκληρώθηκε ένα ωριαίο βήμα προσομοίωσης. */
public record StepCompleted(LocalDateTime stepTime, int logEntries, LocalDateTime occurredAt) implements DomainEvent { }
