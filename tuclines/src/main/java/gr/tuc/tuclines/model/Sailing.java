package gr.tuc.tuclines.model;

import java.time.LocalDateTime;

/**
 * Συγκεκριμένη αναχώρηση (Δρομολόγιο). Λειτουργεί και ως πρωτότυπο (Prototype)
 * μέσα σε ένα SailingTemplate: οι επαναλαμβανόμενες αναχωρήσεις φτιάχνονται με copy().
 */
public class Sailing implements Identifiable {
    private String id;
    private String templateId;
    private String originPortId;
    private String destinationPortId;
    private String vesselId;
    private LocalDateTime scheduledDeparture;
    private int durationMinutes;
    private int delayMinutes;
    private SailingStatus status = SailingStatus.SCHEDULED;
    private FareTable fares;
    private SailingInventory inventory;

    public Sailing() { }

    public Sailing(String id, String originPortId, String destinationPortId, String vesselId,
                   LocalDateTime scheduledDeparture, int durationMinutes, FareTable fares, SailingInventory inventory) {
        if (originPortId.equals(destinationPortId)) throw new IllegalArgumentException("Αφετηρία και προορισμός πρέπει να διαφέρουν");
        this.id = id; this.originPortId = originPortId; this.destinationPortId = destinationPortId;
        this.vesselId = vesselId; this.scheduledDeparture = scheduledDeparture;
        this.durationMinutes = durationMinutes; this.fares = fares; this.inventory = inventory;
    }

    /**
     * Prototype: βαθύ αντίγραφο. Ναύλοι και απόθεμα αντιγράφονται, ώστε μια κράτηση
     * σε μία αναχώρηση να μην επηρεάζει καμία άλλη.
     */
    public Sailing copy() {
        Sailing s = new Sailing();
        s.id = id; s.templateId = templateId;
        s.originPortId = originPortId; s.destinationPortId = destinationPortId;
        s.vesselId = vesselId; s.scheduledDeparture = scheduledDeparture;
        s.durationMinutes = durationMinutes; s.delayMinutes = delayMinutes;
        s.status = status;
        s.fares = fares == null ? null : fares.copy();
        s.inventory = inventory == null ? null : inventory.copy();
        return s;
    }

    /** Μετάβαση κατάστασης σύμφωνα με το διάγραμμα §8.2. */
    public SailingStatus transitionTo(SailingStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new IllegalStateException("Μη επιτρεπτή μετάβαση δρομολογίου " + id + ": " + status + " → " + next);
        }
        SailingStatus old = status;
        status = next;
        return old;
    }

    /** Ορίζει τη συνολική καθυστέρηση σε σχέση με την προγραμματισμένη ώρα. */
    public void setDelayMinutes(int minutes) {
        if (minutes < 0) throw new IllegalArgumentException("Αρνητική καθυστέρηση");
        this.delayMinutes = minutes;
    }

    public LocalDateTime effectiveDeparture() { return scheduledDeparture.plusMinutes(delayMinutes); }
    public LocalDateTime estimatedArrival() { return effectiveDeparture().plusMinutes(durationMinutes); }

    @Override public String getId() { return id; }
    void setId(String id) { this.id = id; }
    public String getTemplateId() { return templateId; }
    public String getOriginPortId() { return originPortId; }
    public String getDestinationPortId() { return destinationPortId; }
    public String getVesselId() { return vesselId; }
    public LocalDateTime getScheduledDeparture() { return scheduledDeparture; }
    public int getDurationMinutes() { return durationMinutes; }
    public int getDelayMinutes() { return delayMinutes; }
    public SailingStatus getStatus() { return status; }
    public FareTable getFares() { return fares; }
    /** Ναύλοι της περιόδου τιμολόγησης (καλείται από το πρότυπο κατά τη δημιουργία). */
    void setFares(FareTable f) { this.fares = f; }
    public SailingInventory getInventory() { return inventory; }

    /** Χρησιμοποιείται μόνο από το SailingTemplate κατά τη δημιουργία αναχώρησης. */
    void prepareAsInstance(String newId, String templateId, LocalDateTime departure) {
        this.id = newId; this.templateId = templateId;
        this.scheduledDeparture = departure; this.delayMinutes = 0;
        this.status = SailingStatus.SCHEDULED;
    }

    @Override public String toString() { return id + " " + originPortId + "→" + destinationPortId + " " + scheduledDeparture; }
}
