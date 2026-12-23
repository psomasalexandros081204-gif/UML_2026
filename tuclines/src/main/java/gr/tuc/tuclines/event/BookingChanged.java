package gr.tuc.tuclines.event;

import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import java.time.LocalDateTime;

/** Αλλαγή κατάστασης κράτησης — χρήσιμο κυρίως για ανανέωση των οθονών. */
public record BookingChanged(Booking booking, BookingStatus from, BookingStatus to,
                             LocalDateTime occurredAt) implements DomainEvent { }
