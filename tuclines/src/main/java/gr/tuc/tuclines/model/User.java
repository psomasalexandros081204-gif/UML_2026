package gr.tuc.tuclines.model;

/** Χρήστης της γραφικής διεπαφής (πελάτης ή διαχειριστής). */
public abstract class User implements Identifiable {
    protected String id;
    protected String username;
    protected String passwordHash;   // "salt:sha256", ποτέ απλό κείμενο
    protected String fullName;

    protected User() { }
    protected User(String id, String username, String passwordHash, String fullName) {
        this.id = id; this.username = username; this.passwordHash = passwordHash; this.fullName = fullName;
    }

    @Override public String getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
}
