package gr.tuc.tuclines.event;

import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingStatus;
import java.time.LocalDateTime;

/** Αλλαγή κατάστασης ή καθυστέρησης δρομολογίου. Για νέα καθυστέρηση ενώ ήδη καθυστερεί: from == to == DELAYED. */
public record SailingStatusChanged(Sailing sailing, SailingStatus from, SailingStatus to, String reason,
                                   LocalDateTime occurredAt) implements DomainEvent { }
