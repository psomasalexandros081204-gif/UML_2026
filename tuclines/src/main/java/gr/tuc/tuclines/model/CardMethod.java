package gr.tuc.tuclines.model;

/** Κάρτα. Αποθηκεύονται μόνο token του παρόχου και τα 4 τελευταία ψηφία. */
public class CardMethod extends PaymentMethod {
    private String holderName;
    private String brand;
    private String last4;
    private String expiry;     // MM/YY
    private String token;      // αναφορά του παρόχου, όχι αριθμός κάρτας

    public CardMethod() { }
    public CardMethod(String id, String holderName, String brand, String last4, String expiry, String token) {
        super(id, brand + " •••• " + last4);
        this.holderName = holderName; this.brand = brand; this.last4 = last4; this.expiry = expiry; this.token = token;
    }
    public String getHolderName() { return holderName; }
    public String getBrand() { return brand; }
    public String getLast4() { return last4; }
    public String getExpiry() { return expiry; }
    public String getToken() { return token; }
    @Override public String displayName() { return "Κάρτα " + brand + " •••• " + last4; }
}
