package gr.tuc.tuclines.service;

import gr.tuc.tuclines.TestEnvironment;
import gr.tuc.tuclines.app.AppContext;
import gr.tuc.tuclines.model.Booking;
import gr.tuc.tuclines.model.CapacityAllocation;
import gr.tuc.tuclines.model.DiscountCategory;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SeatCategory;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Ταυτόχρονες κρατήσεις (FR-07, Προδιαγραφή 7): η ίδια θέση δεν πουλιέται δύο φορές και το απόθεμα μένει
 * συνεπές όταν πελάτες κάνουν κρατήσεις ενώ τρέχει η προσομοίωση.
 */
class ConcurrencyTest {
    @TempDir Path tmp;

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 8, 0);
    private static final String MILOS = "T401-20261205";

    /** 16 νήματα ζητούν την ίδια αριθμημένη θέση την ίδια στιγμή· κερδίζει ακριβώς ένα. */
    @RepeatedTest(3)
    void sameSeatFromManyThreadsIsSoldOnce() throws Exception {
        AppContext ctx = TestEnvironment.fresh(tmp.resolve("t" + System.nanoTime()));
        int threads = 16;
        CountDownLatch ready = new CountDownLatch(threads), go = new CountDownLatch(1);
        AtomicInteger won = new AtomicInteger(), lost = new AtomicInteger();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> fs = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                String customer = String.format("C-%03d", 1 + i % 6);
                fs.add(pool.submit(() -> {
                    ready.countDown();
                    try { go.await(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
                    try {
                        ctx.bookingService.hold(ctx.bookingService.newBooking(MILOS, NOW).customer(customer)
                                .addPassenger("Επιβάτης", 30, DiscountCategory.NONE, SeatCategory.NUMBERED_SEAT, "005"));
                        won.incrementAndGet();
                    } catch (BusinessException | gr.tuc.tuclines.model.SailingInventory.CapacityException e) {
                        lost.incrementAndGet();
                    }
                }));
            }
            ready.await();
            go.countDown();
            for (Future<?> f : fs) f.get(30, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, won.get(), "ακριβώς μία κράτηση πρέπει να πάρει τη θέση 005");
        assertEquals(threads - 1, lost.get());
        Sailing s = ctx.sailings.findById(MILOS).orElseThrow();
        assertTrue(s.getInventory().isUnitTaken("005"));
    }

    /** Πελάτες κάνουν κρατήσεις καταστρώματος ενώ τρέχουν ωριαία βήματα: το απόθεμα συμφωνεί με τις κρατήσεις. */
    @Test
    void customersBookingDuringSimulationKeepInventoryConsistent() throws Exception {
        AppContext ctx = TestEnvironment.fresh(tmp.resolve("sim"));
        assertEquals(deckHeldByBookings(ctx), ctx.sailings.findById(MILOS).orElseThrow().getInventory().getDeckReserved());
        ExecutorService pool = Executors.newFixedThreadPool(5);
        AtomicInteger ok = new AtomicInteger();
        try {
            List<Future<?>> fs = new ArrayList<>();
            fs.add(pool.submit(() -> { for (int i = 0; i < 12; i++) ctx.simulation.step(); }));
            for (int c = 1; c <= 4; c++) {
                String customer = String.format("C-%03d", c);
                fs.add(pool.submit(() -> {
                    for (int i = 0; i < 10; i++) {
                        try {
                            ctx.bookingService.hold(ctx.bookingService.newBooking(MILOS, ctx.clock.now()).customer(customer)
                                    .addPassenger("Επιβάτης", 30, DiscountCategory.NONE, SeatCategory.DECK));
                            ok.incrementAndGet();
                        } catch (BusinessException e) {
                            // π.χ. κανόνας της κράτησης· το απόθεμα πρέπει να μείνει συνεπές
                        }
                    }
                }));
            }
            for (Future<?> f : fs) f.get(120, TimeUnit.SECONDS);
        } finally {
            pool.shutdownNow();
        }
        assertTrue(ok.get() > 0);
        assertEquals(deckHeldByBookings(ctx), ctx.sailings.findById(MILOS).orElseThrow().getInventory().getDeckReserved(),
                "το απόθεμα καταστρώματος πρέπει να ισούται με όσα κρατούν οι ενεργές κρατήσεις");
    }

    private static int deckHeldByBookings(AppContext ctx) {
        int held = 0;
        for (Booking b : ctx.bookings.findBySailing(MILOS)) {
            if (!b.getStatus().holdsCapacity()) continue;
            for (CapacityAllocation a : b.getAllocations())
                if (a.getSeatCategory() == SeatCategory.DECK) held += a.getQuantity();
        }
        return held;
    }
}
