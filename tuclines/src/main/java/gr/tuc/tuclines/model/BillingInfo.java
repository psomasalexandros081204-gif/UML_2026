package gr.tuc.tuclines.model;

/** Στοιχεία χρέωσης πελάτη (FR-02). */
public class BillingInfo {
    private String name;
    private String address;
    private String city;
    private String postalCode;
    private String taxId;

    public BillingInfo() { }
    public BillingInfo(String name, String address, String city, String postalCode, String taxId) {
        this.name = name; this.address = address; this.city = city; this.postalCode = postalCode; this.taxId = taxId;
    }
    public String getName() { return name; }
    public String getAddress() { return address; }
    public String getCity() { return city; }
    public String getPostalCode() { return postalCode; }
    public String getTaxId() { return taxId; }
}
