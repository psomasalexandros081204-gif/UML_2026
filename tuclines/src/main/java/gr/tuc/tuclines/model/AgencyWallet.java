package gr.tuc.tuclines.model;

import java.math.BigDecimal;

/**
 * Λογαριασμός πρακτορείου με όριο πίστωσης (FR-14, ΚΠ-ΠΡΑ-2..4).
 * owed = τρέχουσα οφειλή προς την εταιρεία. Έκδοση που ξεπερνά το όριο απορρίπτεται.
 */
public class AgencyWallet {
    private BigDecimal creditLimit = BigDecimal.ZERO;
    private BigDecimal owed = BigDecimal.ZERO;

    public AgencyWallet() { }
    public AgencyWallet(BigDecimal creditLimit) { this.creditLimit = creditLimit; }

    public boolean canDebit(BigDecimal amount) { return owed.add(amount).compareTo(creditLimit) <= 0; }

    /** Έκδοση εισιτηρίου: αύξηση οφειλής κατά το καθαρό ποσό. */
    public void debit(BigDecimal amount) {
        requirePositive(amount);
        if (!canDebit(amount)) throw new IllegalStateException("Υπέρβαση ορίου πίστωσης");
        owed = owed.add(amount);
    }
    /** Επιστροφή χρημάτων: πίστωση (μείωση οφειλής). Η οφειλή μπορεί να γίνει αρνητική (προπληρωμή). */
    public void credit(BigDecimal amount) { requirePositive(amount); owed = owed.subtract(amount); }
    /** Ειδοποίηση εξόφλησης. */
    public void settle(BigDecimal amount) { requirePositive(amount); owed = owed.subtract(amount); }

    public BigDecimal available() { return creditLimit.subtract(owed); }
    public BigDecimal getCreditLimit() { return creditLimit; }
    public BigDecimal getOwed() { return owed; }
    public void setCreditLimit(BigDecimal creditLimit) { this.creditLimit = creditLimit; }

    private static void requirePositive(BigDecimal a) {
        if (a == null || a.signum() <= 0) throw new IllegalArgumentException("Το ποσό πρέπει να είναι θετικό");
    }
}
