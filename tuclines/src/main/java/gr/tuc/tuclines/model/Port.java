package gr.tuc.tuclines.model;

/** Λιμάνι του δικτύου (έως 5). */
public class Port implements Identifiable {
    private String id;
    private String name;

    public Port() { }
    public Port(String id, String name) { this.id = id; this.name = name; }

    @Override public String getId() { return id; }
    public String getName() { return name; }
    @Override public String toString() { return name; }
}
