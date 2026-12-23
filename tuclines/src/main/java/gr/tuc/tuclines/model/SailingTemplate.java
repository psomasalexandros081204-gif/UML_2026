package gr.tuc.tuclines.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.Set;

/**
 * Πρότυπο επαναλαμβανόμενου δρομολογίου (FR-18), π.χ. «καθημερινά 21:00, Ιούνιος–Σεπτέμβριος».
 * Κρατά ένα πρωτότυπο Sailing και δημιουργεί αναχωρήσεις αντιγράφοντάς το (Prototype).
 */
public class SailingTemplate implements Identifiable {
    private static final DateTimeFormatter ID_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private String id;
    private String name;
    private Sailing prototype;
    private LocalTime departureTime;
    private LocalDate validFrom;
    private LocalDate validTo;
    private Set<DayOfWeek> daysOfWeek = EnumSet.allOf(DayOfWeek.class);
    /** Ναύλοι ανά περίοδο· αν λείπουν, ισχύουν οι ναύλοι του πρωτοτύπου. */
    private java.util.List<SeasonFare> seasonFares = new java.util.ArrayList<>();
    private String lineCode;   // γραμμή του παλιού προγράμματος, π.χ. CHQ-PIR

    public SailingTemplate() { }

    public SailingTemplate(String id, String name, Sailing prototype, LocalTime departureTime,
                           LocalDate validFrom, LocalDate validTo, Set<DayOfWeek> daysOfWeek) {
        if (validTo.isBefore(validFrom)) throw new IllegalArgumentException("Λάθος περίοδος ισχύος");
        this.id = id; this.name = name; this.prototype = prototype; this.departureTime = departureTime;
        this.validFrom = validFrom; this.validTo = validTo;
        this.daysOfWeek = daysOfWeek == null || daysOfWeek.isEmpty() ? EnumSet.allOf(DayOfWeek.class) : EnumSet.copyOf(daysOfWeek);
    }

    /** Ισχύει το πρότυπο αυτή την ημέρα; */
    public boolean runsOn(LocalDate date) {
        return !date.isBefore(validFrom) && !date.isAfter(validTo) && daysOfWeek.contains(date.getDayOfWeek());
    }

    /** Αναγνωριστικό της αναχώρησης μιας ημέρας: σταθερό, άρα η δημιουργία είναι επαναλήψιμη. */
    public String sailingIdFor(LocalDate date) { return id + "-" + date.format(ID_DATE); }

    /** Νέα αναχώρηση για την ημέρα: αντίγραφο του πρωτοτύπου με δική του ώρα και απόθεμα. */
    public Sailing createSailingFor(LocalDate date) {
        if (!runsOn(date)) throw new IllegalArgumentException("Το πρότυπο " + id + " δεν ισχύει στις " + date);
        Sailing s = prototype.copy();
        s.prepareAsInstance(sailingIdFor(date), id, date.atTime(departureTime));
        fareFor(date).ifPresent(f -> s.setFares(f.getFares().copy()));
        return s;
    }

    /** Η περίοδος τιμολόγησης που ισχύει μια ημέρα. */
    public java.util.Optional<SeasonFare> fareFor(LocalDate date) {
        return seasonFares == null ? java.util.Optional.empty() : seasonFares.stream().filter(f -> f.covers(date)).findFirst();
    }
    public SailingTemplate withSeasons(java.util.List<SeasonFare> fares, String lineCode) { this.seasonFares = new java.util.ArrayList<>(fares); this.lineCode = lineCode; return this; }
    public java.util.List<SeasonFare> getSeasonFares() { return seasonFares == null ? java.util.List.of() : java.util.List.copyOf(seasonFares); }
    public String getLineCode() { return lineCode; }

    @Override public String getId() { return id; }
    public String getName() { return name; }
    public Sailing getPrototype() { return prototype; }
    public LocalTime getDepartureTime() { return departureTime; }
    public LocalDate getValidFrom() { return validFrom; }
    public LocalDate getValidTo() { return validTo; }
    public Set<DayOfWeek> getDaysOfWeek() { return EnumSet.copyOf(daysOfWeek); }
    @Override public String toString() { return name; }
}
