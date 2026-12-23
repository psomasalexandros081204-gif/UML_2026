package gr.tuc.tuclines.model;

/** Διαχειριστής: πρόγραμμα δρομολογίων, πολιτικές, παρακολούθηση. */
public class Administrator extends User {
    public Administrator() { }
    public Administrator(String id, String username, String passwordHash, String fullName) {
        super(id, username, passwordHash, fullName);
    }
}
