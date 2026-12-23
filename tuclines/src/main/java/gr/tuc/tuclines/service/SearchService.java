package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.SailingDao;
import gr.tuc.tuclines.dao.SailingTemplateDao;
import gr.tuc.tuclines.model.SailingTemplate;
import gr.tuc.tuclines.model.Sailing;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.VehicleType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

/** Αναζήτηση δρομολογίων (UC-C03, FR-05) με διαθεσιμότητα ανά κατηγορία. */
public class SearchService {
    /** Μία γραμμή αποτελεσμάτων. */
    public record Offer(Sailing sailing, int deck, int seats, int cabins, int cars, BigDecimal fromFare, boolean bookable) { }

    private final SailingDao sailings;
    private final SailingTemplateDao templates;

    public SearchService(SailingDao sailings, SailingTemplateDao templates) { this.sailings = sailings; this.templates = templates; }

    /** Λιμάνια με γραμμή από το origin (από τα πρότυπα δρομολογίων), ώστε ο πελάτης να μη ψάχνει συνδέσεις που δεν υπάρχουν. */
    public List<String> destinationsFrom(String origin) {
        TreeSet<String> out = new TreeSet<>();
        for (SailingTemplate t : templates.findAll())
            if (t.getPrototype().getOriginPortId().equals(origin)) out.add(t.getPrototype().getDestinationPortId());
        return new ArrayList<>(out);
    }

    /** Η πρώτη ημερομηνία μετά την after (έως 60 ημέρες) με δρομολόγιο που δέχεται ακόμη κρατήσεις. */
    public Optional<LocalDate> nextBookableDate(String origin, String destination, LocalDate after, LocalDateTime now) {
        for (int i = 1; i <= 60; i++) {
            LocalDate d = after.plusDays(i);
            if (search(origin, destination, d, now).stream().anyMatch(Offer::bookable)) return Optional.of(d);
        }
        return Optional.empty();
    }

    public List<Offer> search(String origin, String destination, LocalDate date, LocalDateTime now) {
        if (origin == null || destination == null || origin.equals(destination))
            throw new BusinessException("Επιλέξτε διαφορετικά λιμάνια αναχώρησης και άφιξης");
        List<Offer> out = new ArrayList<>();
        for (Sailing s : sailings.findByRouteAndDate(origin, destination, date)) {
            var inv = s.getInventory();
            boolean bookable = s.getStatus().isBookable() && now.isBefore(s.effectiveDeparture().minusHours(1));
            out.add(new Offer(s, inv.available(SeatCategory.DECK), inv.available(SeatCategory.NUMBERED_SEAT),
                    inv.available(SeatCategory.CABIN), inv.availableVehicles(VehicleType.CAR),
                    s.getFares().passengerFare(SeatCategory.DECK), bookable));
        }
        return out;
    }
}
