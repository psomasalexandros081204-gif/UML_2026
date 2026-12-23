package gr.tuc.tuclines.dao;

import gr.tuc.tuclines.TestData;
import gr.tuc.tuclines.dao.json.JsonDaos;
import gr.tuc.tuclines.dao.json.JsonDataStore;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.BookingSource;
import gr.tuc.tuclines.model.BookingStatus;
import gr.tuc.tuclines.model.CapacityAllocation;
import gr.tuc.tuclines.model.CardMethod;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.DiscountCategory;
import gr.tuc.tuclines.model.IrisMethod;
import gr.tuc.tuclines.model.Passenger;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.service.PasswordHasher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class JsonDataStoreTest {
    @TempDir Path dir;

    @Test
    void everythingSurvivesSaveAndReload() {
        JsonDataStore store = JsonDataStore.getInstance();
        store.open(dir);
        JsonDaos.Customers customers = new JsonDaos.Customers(store);
        JsonDaos.Sailings sailings = new JsonDaos.Sailings(store);
        JsonDaos.Bookings bookings = new JsonDaos.Bookings(store);

        Customer c = new Customer("C-1", "maria", PasswordHasher.hash("pw", "maria"), "Μαρία", "m@x.gr", "69", null);
        c.addPaymentMethod(new CardMethod("PM-1", "MARIA", "VISA", "4242", "08/28", "tok"));
        c.addPaymentMethod(new IrisMethod("PM-2", "6971000001", "Πειραιώς"));
        customers.save(c);

        Sailing s = TestData.juneTemplate(EnumSet.allOf(DayOfWeek.class)).createSailingFor(LocalDate.of(2027, 6, 5));
        List<CapacityAllocation> alloc = List.of(CapacityAllocation.unit(SeatCategory.NUMBERED_SEAT, "A2"));
        s.getInventory().reserve(alloc);
        sailings.save(s);

        Booking b = new Booking(store.nextId("BK"), s.getId(), BookingSource.CUSTOMER, "C-1", null, null,
                List.of(new Passenger("P1", "Μαρία", 30, DiscountCategory.STUDENT, SeatCategory.NUMBERED_SEAT, "A2")),
                List.of(), alloc, LocalDateTime.of(2027, 6, 1, 10, 0), LocalDateTime.of(2027, 6, 1, 11, 0), null);
        bookings.save(b);
        store.flush();

        // Επαναφόρτωση από τον δίσκο
        store.open(dir);
        Customer c2 = customers.findByUsername("MARIA").orElseThrow();
        assertEquals(2, c2.getPaymentMethods().size());
        assertTrue(c2.getPaymentMethods().get(0) instanceof CardMethod);
        assertTrue(c2.getPaymentMethods().get(1) instanceof IrisMethod);
        assertTrue(PasswordHasher.matches("pw", c2.getPasswordHash()));
        assertFalse(PasswordHasher.matches("λάθος", c2.getPasswordHash()));

        Sailing s2 = sailings.findById(s.getId()).orElseThrow();
        assertTrue(s2.getInventory().isUnitTaken("A2"));
        assertEquals(LocalDateTime.of(2027, 6, 5, 21, 0), s2.getScheduledDeparture());

        Booking b2 = bookings.findById("BK-000001").orElseThrow();
        assertEquals(DiscountCategory.STUDENT, b2.getPassengers().get(0).getDiscount());
        assertEquals(1, bookings.findExpiredHolds(LocalDateTime.of(2027, 6, 1, 11, 0)).size());
        assertTrue(bookings.findExpiredHolds(LocalDateTime.of(2027, 6, 1, 10, 59)).isEmpty());
        assertEquals(BookingStatus.PROVISIONAL, b2.getStatus());

        // Ο μετρητής αναγνωριστικών συνεχίζει μετά την επαναφόρτωση
        assertEquals("BK-000002", store.nextId("BK"));
        assertTrue(Files.exists(dir.resolve("customers.json")));
    }

    @Test
    void bookingSourceMustBeExclusive() {
        assertThrows(IllegalArgumentException.class, () -> new Booking("B", "S", BookingSource.CUSTOMER, "C", "AG", null,
                List.of(new Passenger("P", "X", 30, null, SeatCategory.DECK, null)), List.of(), List.of(),
                LocalDateTime.now(), LocalDateTime.now(), null));
    }
}
