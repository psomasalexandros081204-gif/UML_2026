package gr.tuc.tuclines.model;

import java.math.BigDecimal;

/** Κατηγορίες έκπτωσης επιβάτη (ΚΠ-ΤΙΜ-2). Ισχύει η μεγαλύτερη, χωρίς άθροιση. */
public enum DiscountCategory {
    NONE("Χωρίς έκπτωση", 0),
    STUDENT("Φοιτητής", 50),
    WAR_DISABLED("Ανάπηρος πολέμου", 50),
    WAR_DISABLED_ESCORT("Συνοδός αναπήρου πολέμου", 50),
    CONSCRIPT("Οπλίτης", 50),
    CHILD("Παιδί 2–10 ετών", 50),
    INFANT("Βρέφος 0–2 ετών", 100),
    ISLAND_RESIDENT("Μόνιμος κάτοικος νησιού", 40),
    LARGE_FAMILY("Πολύτεκνος", 50),
    DISABLED("ΑμΕΑ", 50),
    DISABLED_COMPANION("Συνοδός ΑμΕΑ", 50),
    THREE_CHILD_FAMILY("Τρίτεκνος", 25),
    NAT_PENSIONER("Συνταξιούχος ΝΑΤ", 30);

    private final String label;
    private final int percent;

    DiscountCategory(String label, int percent) {
        this.label = label;
        this.percent = percent;
    }

    public String label() { return label; }
    public int percent() { return percent; }
    public BigDecimal ratio() { return BigDecimal.valueOf(percent).movePointLeft(2); }
}
