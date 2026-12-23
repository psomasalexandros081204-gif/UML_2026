package gr.tuc.tuclines.event;

import java.time.LocalDateTime;

/** Γεγονός του πεδίου που ενδιαφέρει άλλα μέρη του συστήματος (Observer). */
public interface DomainEvent {
    LocalDateTime occurredAt();
}
