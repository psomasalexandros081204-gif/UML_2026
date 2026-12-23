package gr.tuc.tuclines.model;

import java.time.LocalDateTime;

/**
 * Μήνυμα προς την Agency Service που περιμένει αποστολή: αποτέλεσμα αιτήματος (postResults) ή δήλωση
 * πώλησης/ακύρωσης (postSalesEvents). Αποθηκεύεται, ώστε μια αποτυχημένη αποστολή να ξαναγίνει στο
 * επόμενο βήμα ακόμη και μετά από επανεκκίνηση, με την αρχική σειρά.
 */
public class OutboundMessage implements Identifiable {
    public enum Kind { RESULT, SALES_EVENT }
    public enum State { PENDING, SENT, FAILED }

    private String id;              // OUT-000001: καθορίζει και τη σειρά αποστολής
    private Kind kind;
    private String key;             // requestId ή eventId
    private String json;            // το αντικείμενο όπως θα σταλεί
    private LocalDateTime createdAt;
    private State state = State.PENDING;
    private int attempts;
    private String lastError;
    private LocalDateTime sentAt;

    public OutboundMessage() { }
    public OutboundMessage(String id, Kind kind, String key, String json, LocalDateTime createdAt) {
        this.id = id; this.kind = kind; this.key = key; this.json = json; this.createdAt = createdAt;
    }

    public void markSent(LocalDateTime at, String note) { state = State.SENT; attempts++; sentAt = at; lastError = note; }
    public void markAttemptFailed(String error) { attempts++; lastError = error; }
    /** Η υπηρεσία το απέρριψε οριστικά (π.χ. άγνωστο requestId): δεν ξαναστέλνεται. */
    public void markRejected(String error) { state = State.FAILED; attempts++; lastError = error; }
    /** Νέο αποτέλεσμα για το ίδιο requestId: αντικαθιστά το προηγούμενο (η υπηρεσία κρατά το τελευταίο). */
    public void replace(String newJson) { json = newJson; state = State.PENDING; lastError = null; }

    @Override public String getId() { return id; }
    public Kind getKind() { return kind; }
    public String getKey() { return key; }
    public String getJson() { return json; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public State getState() { return state; }
    public int getAttempts() { return attempts; }
    public String getLastError() { return lastError; }
    public LocalDateTime getSentAt() { return sentAt; }
}
