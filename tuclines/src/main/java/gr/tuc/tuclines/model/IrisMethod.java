package gr.tuc.tuclines.model;

/** Πληρωμή μέσω IRIS με αριθμό κινητού συνδεδεμένο σε τράπεζα. */
public class IrisMethod extends PaymentMethod {
    private String mobile;
    private String bank;

    public IrisMethod() { }
    public IrisMethod(String id, String mobile, String bank) {
        super(id, "IRIS " + mobile);
        this.mobile = mobile; this.bank = bank;
    }
    public String getMobile() { return mobile; }
    public String getBank() { return bank; }
    @Override public String displayName() {
        String m = mobile.length() > 4 ? "••••" + mobile.substring(mobile.length() - 4) : mobile;
        return "IRIS " + m + " (" + bank + ")";
    }
}
