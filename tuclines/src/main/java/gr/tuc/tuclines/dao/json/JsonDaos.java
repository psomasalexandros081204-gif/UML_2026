package gr.tuc.tuclines.dao.json;

import gr.tuc.tuclines.dao.AdministratorDao;
import gr.tuc.tuclines.dao.AgencyDao;
import gr.tuc.tuclines.dao.AgencyRequestDao;
import gr.tuc.tuclines.dao.BookingDao;
import gr.tuc.tuclines.dao.CustomerDao;
import gr.tuc.tuclines.dao.NotificationDao;
import gr.tuc.tuclines.dao.PortDao;
import gr.tuc.tuclines.dao.SailingDao;
import gr.tuc.tuclines.dao.SailingTemplateDao;
import gr.tuc.tuclines.dao.TicketDao;
import gr.tuc.tuclines.dao.TransactionDao;
import gr.tuc.tuclines.dao.VesselDao;
import gr.tuc.tuclines.dao.WeatherBulletinDao;
import gr.tuc.tuclines.dao.SimulationLogDao;
import gr.tuc.tuclines.model.SimulationLogEntry;
import gr.tuc.tuclines.model.Administrator;
import gr.tuc.tuclines.model.Agency;
import gr.tuc.tuclines.model.AgencyRequest;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.FinancialTransaction;
import gr.tuc.tuclines.model.Identifiable;
import gr.tuc.tuclines.model.Notification;
import gr.tuc.tuclines.model.Port;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SailingTemplate;
import gr.tuc.tuclines.model.Ticket;
import gr.tuc.tuclines.model.TxStatus;
import gr.tuc.tuclines.model.Vessel;
import gr.tuc.tuclines.model.WeatherBulletin;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Οι συγκεκριμένες υλοποιήσεις JSON όλων των DAO. Ένα αρχείο = μία συλλογή. */
public final class JsonDaos {
    private JsonDaos() { }

    private static final Comparator<Identifiable> BY_ID = Comparator.comparing(Identifiable::getId);

    public static class Ports extends AbstractJsonDao<Port> implements PortDao {
        public Ports(JsonDataStore s) { super(s, "ports", Port.class); }
    }

    public static class Vessels extends AbstractJsonDao<Vessel> implements VesselDao {
        public Vessels(JsonDataStore s) { super(s, "vessels", Vessel.class); }
    }

    public static class Templates extends AbstractJsonDao<SailingTemplate> implements SailingTemplateDao {
        public Templates(JsonDataStore s) { super(s, "templates", SailingTemplate.class); }
    }

    public static class Sailings extends AbstractJsonDao<Sailing> implements SailingDao {
        private static final Comparator<Sailing> BY_DEPARTURE =
                Comparator.comparing(Sailing::getScheduledDeparture).thenComparing(Sailing::getId);
        public Sailings(JsonDataStore s) { super(s, "sailings", Sailing.class); }

        @Override public List<Sailing> findByRouteAndDate(String origin, String destination, LocalDate date) {
            return find(x -> x.getOriginPortId().equals(origin) && x.getDestinationPortId().equals(destination)
                    && x.getScheduledDeparture().toLocalDate().equals(date), BY_DEPARTURE);
        }
        @Override public List<Sailing> findDepartingBetween(LocalDateTime from, LocalDateTime to) {
            return find(x -> !x.getScheduledDeparture().isBefore(from) && x.getScheduledDeparture().isBefore(to), BY_DEPARTURE);
        }
        @Override public List<Sailing> findFromPortBetween(String portId, LocalDateTime from, LocalDateTime to) {
            return find(x -> x.getOriginPortId().equals(portId)
                    && !x.effectiveDeparture().isBefore(from) && x.effectiveDeparture().isBefore(to), BY_DEPARTURE);
        }
        @Override public List<Sailing> findByTemplate(String templateId) {
            return find(x -> templateId.equals(x.getTemplateId()), BY_DEPARTURE);
        }
    }

    public static class Customers extends AbstractJsonDao<Customer> implements CustomerDao {
        public Customers(JsonDataStore s) { super(s, "customers", Customer.class); }
        @Override public Optional<Customer> findByUsername(String username) {
            return findFirst(c -> c.getUsername().equalsIgnoreCase(username));
        }
    }

    public static class Administrators extends AbstractJsonDao<Administrator> implements AdministratorDao {
        public Administrators(JsonDataStore s) { super(s, "administrators", Administrator.class); }
        @Override public Optional<Administrator> findByUsername(String username) {
            return findFirst(a -> a.getUsername().equalsIgnoreCase(username));
        }
    }

    public static class Bookings extends AbstractJsonDao<Booking> implements BookingDao {
        public Bookings(JsonDataStore s) { super(s, "bookings", Booking.class); }
        @Override public List<Booking> findBySailing(String sailingId) {
            return find(b -> b.getSailingId().equals(sailingId), BY_ID::compare);
        }
        @Override public List<Booking> findByCustomer(String customerId) {
            return find(b -> customerId.equals(b.getCustomerId()), Comparator.comparing(Booking::getCreatedAt).reversed());
        }
        @Override public Optional<Booking> findByAgencyRef(String agencyId, String agencyRef) {
            return findFirst(b -> agencyId.equals(b.getAgencyId()) && agencyRef.equals(b.getAgencyRef()));
        }
        @Override public List<Booking> findExpiredHolds(LocalDateTime t) {
            return find(b -> b.getStatus() == BookingStatus.PROVISIONAL && b.isHoldExpiredAt(t), BY_ID::compare);
        }
    }

    public static class Tickets extends AbstractJsonDao<Ticket> implements TicketDao {
        public Tickets(JsonDataStore s) { super(s, "tickets", Ticket.class); }
        @Override public List<Ticket> findByBooking(String bookingId) {
            return find(t -> t.getBookingId().equals(bookingId), BY_ID::compare);
        }
    }

    public static class Transactions extends AbstractJsonDao<FinancialTransaction> implements TransactionDao {
        public Transactions(JsonDataStore s) { super(s, "transactions", FinancialTransaction.class); }
        @Override public List<FinancialTransaction> findByBooking(String bookingId) {
            return find(t -> bookingId.equals(t.getBookingId()), BY_ID::compare);
        }
        @Override public List<FinancialTransaction> findByAgency(String agencyId) {
            return find(t -> agencyId.equals(t.getAgencyId()), BY_ID::compare);
        }
        @Override public List<FinancialTransaction> findByStatus(TxStatus status) {
            return find(t -> t.getStatus() == status, BY_ID::compare);
        }
    }

    public static class Agencies extends AbstractJsonDao<Agency> implements AgencyDao {
        public Agencies(JsonDataStore s) { super(s, "agencies", Agency.class); }
    }

    public static class Notifications extends AbstractJsonDao<Notification> implements NotificationDao {
        public Notifications(JsonDataStore s) { super(s, "notifications", Notification.class); }
        @Override public List<Notification> findByCustomer(String customerId) {
            return find(n -> customerId.equals(n.getCustomerId()),
                    Comparator.comparing(Notification::getCreatedAt).thenComparing(Notification::getId).reversed());
        }
    }

    public static class OutboundMessages extends AbstractJsonDao<gr.tuc.tuclines.model.OutboundMessage> implements gr.tuc.tuclines.dao.OutboundMessageDao {
        public OutboundMessages(JsonDataStore s) { super(s, "outbound_messages", gr.tuc.tuclines.model.OutboundMessage.class); }
        @Override public List<gr.tuc.tuclines.model.OutboundMessage> findPending(gr.tuc.tuclines.model.OutboundMessage.Kind kind) {
            return find(m -> m.getKind() == kind && m.getState() == gr.tuc.tuclines.model.OutboundMessage.State.PENDING, BY_ID::compare);
        }
        @Override public java.util.Optional<gr.tuc.tuclines.model.OutboundMessage> findByKey(gr.tuc.tuclines.model.OutboundMessage.Kind kind, String key) {
            return find(m -> m.getKind() == kind && key.equals(m.getKey()), BY_ID::compare).stream().findFirst();
        }
    }

    public static class WeatherBulletins extends AbstractJsonDao<WeatherBulletin> implements WeatherBulletinDao {
        public WeatherBulletins(JsonDataStore s) { super(s, "weather_bulletins", WeatherBulletin.class); }
        @Override public List<WeatherBulletin> findActive(String portId, LocalDateTime t) {
            return find(w -> w.getPortId().equals(portId) && w.activeAt(t), BY_ID::compare);
        }
    }

    public static class AgencyRequests extends AbstractJsonDao<AgencyRequest> implements AgencyRequestDao {
        public AgencyRequests(JsonDataStore s) { super(s, "agency_requests", AgencyRequest.class); }
        @Override public List<AgencyRequest> findByAgency(String agencyId) {
            return find(r -> r.getAgencyId().equals(agencyId), BY_ID::compare);
        }
    }

    public static class SimulationLog extends AbstractJsonDao<SimulationLogEntry> implements SimulationLogDao {
        public SimulationLog(JsonDataStore s) { super(s, "simulation_log", SimulationLogEntry.class); }
        @Override public List<SimulationLogEntry> latest(int n) {
            List<SimulationLogEntry> all = findAll();
            return all.subList(Math.max(0, all.size() - n), all.size());
        }
    }
}
