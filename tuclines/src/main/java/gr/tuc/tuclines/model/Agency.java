package gr.tuc.tuclines.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Συνεργαζόμενο πρακτορείο. Δεν χρησιμοποιεί το GUI· τα αιτήματά του έρχονται από την Agency Service. */
public class Agency implements Identifiable {
    private String id;
    private String name;
    private BigDecimal commissionRate;   // π.χ. 0.10
    private AgencyWallet wallet;

    public Agency() { }
    public Agency(String id, String name, BigDecimal commissionRate, AgencyWallet wallet) {
        this.id = id; this.name = name; this.commissionRate = commissionRate; this.wallet = wallet;
    }

    /** Καθαρό ποσό = τιμή − προμήθεια (ΚΠ-ΠΡΑ-2). */
    public BigDecimal netAmount(BigDecimal price) {
        return price.subtract(price.multiply(commissionRate)).setScale(2, RoundingMode.HALF_UP);
    }

    @Override public String getId() { return id; }
    public String getName() { return name; }
    public BigDecimal getCommissionRate() { return commissionRate; }
    public AgencyWallet getWallet() { return wallet; }
    @Override public String toString() { return name; }
}
