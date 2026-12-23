package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.IdGenerator;
import gr.tuc.tuclines.dao.TicketDao;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.Ticket;
import gr.tuc.tuclines.model.TicketStatus;
import gr.tuc.tuclines.model.Vehicle;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Έκδοση/ακύρωση εισιτηρίων: ένα ανά επιβάτη και ένα ανά όχημα (§8.5). */
public class TicketIssuer {
    private final TicketDao tickets;
    private final IdGenerator ids;

    public TicketIssuer(TicketDao tickets, IdGenerator ids) { this.tickets = tickets; this.ids = ids; }

    public List<Ticket> issue(Booking b, LocalDateTime now) {
        List<Ticket> out = new ArrayList<>();
        for (Passenger p : b.getPassengers())
            out.add(new Ticket(ids.nextId("TK"), b.getId(), p.getId(), null, b.getItemPrices().get(p.getId()), now));
        for (Vehicle v : b.getVehicles())
            out.add(new Ticket(ids.nextId("TK"), b.getId(), null, v.getId(), b.getItemPrices().get(v.getId()), now));
        out.forEach(tickets::save);
        return out;
    }

    public void cancelAll(Booking b) { setStatus(b, TicketStatus.CANCELLED); }

    /** Μερική ακύρωση: ακυρώνονται μόνο τα εισιτήρια των επιβατών/οχημάτων που αφαιρέθηκαν. */
    public void cancelFor(Booking b, java.util.Collection<String> itemIds) {
        for (Ticket t : tickets.findByBooking(b.getId())) {
            String item = t.getPassengerId() != null ? t.getPassengerId() : t.getVehicleId();
            if (t.getStatus() == TicketStatus.VALID && itemIds.contains(item)) { t.setStatus(TicketStatus.CANCELLED); tickets.save(t); }
        }
    }

    /** Στην ολοκλήρωση: τα εισιτήρια επιβατών που έκαναν check-in σημειώνονται ως χρησιμοποιημένα. */
    public void markUsed(Booking b) {
        for (Ticket t : tickets.findByBooking(b.getId())) {
            if (t.getStatus() != TicketStatus.VALID) continue;
            boolean used = t.getVehicleId() != null
                    || b.getPassengers().stream().anyMatch(p -> p.getId().equals(t.getPassengerId()) && p.isCheckedIn());
            if (used) { t.setStatus(TicketStatus.USED); tickets.save(t); }
        }
    }

    public List<Ticket> forBooking(String bookingId) { return tickets.findByBooking(bookingId); }

    private void setStatus(Booking b, TicketStatus s) {
        for (Ticket t : tickets.findByBooking(b.getId())) {
            if (t.getStatus() == TicketStatus.VALID) { t.setStatus(s); tickets.save(t); }
        }
    }
}
