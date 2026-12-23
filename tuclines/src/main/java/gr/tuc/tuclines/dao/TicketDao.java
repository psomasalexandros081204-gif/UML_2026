package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.model.Ticket;
import java.util.List;

public interface TicketDao extends Dao<Ticket, String> {
    List<Ticket> findByBooking(String bookingId);
}
