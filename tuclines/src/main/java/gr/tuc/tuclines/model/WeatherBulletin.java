package gr.tuc.tuclines.model;

import java.time.LocalDateTime;

/** Δελτίο της Weather Service για ένα λιμάνι και χρονικό διάστημα. */
public class WeatherBulletin implements Identifiable {
    private String id;
    private String portId;
    private LocalDateTime issuedAt;
    private LocalDateTime validFrom;
    private LocalDateTime validTo;
    private boolean sailingBan;
    private String forecast;
    private Integer windBft;          // WIND_FORECAST: ένταση 0–12
    private String supersedes;        // δελτίο που αντικαθιστά
    private boolean superseded;       // το αντικατέστησε νεότερο δελτίο
    private String provider;          // MeteoSub Pro / ΕΜΥ / προσομοίωση

    public WeatherBulletin() { }
    public WeatherBulletin(String id, String portId, LocalDateTime issuedAt, LocalDateTime validFrom,
                           LocalDateTime validTo, boolean sailingBan, String forecast) {
        this.id = id; this.portId = portId; this.issuedAt = issuedAt; this.validFrom = validFrom;
        this.validTo = validTo; this.sailingBan = sailingBan; this.forecast = forecast;
    }

    public static WeatherBulletin of(String id, String portId, LocalDateTime issuedAt, LocalDateTime validFrom, LocalDateTime validTo,
                                     boolean ban, Integer windBft, String supersedes, String provider) {
        WeatherBulletin b = new WeatherBulletin(id, portId, issuedAt, validFrom, validTo, ban,
                ban ? "Απαγόρευση απόπλου" + (windBft == null ? "" : " (" + windBft + " Bft)") : "Πρόγνωση ανέμου " + (windBft == null ? "—" : windBft + " Bft"));
        b.windBft = windBft; b.supersedes = supersedes; b.provider = provider;
        return b;
    }

    /** Ισχύει (δεν έχει αντικατασταθεί) και καλύπτει τη στιγμή t. */
    public boolean activeAt(LocalDateTime t) { return !superseded && covers(t); }

    public Integer getWindBft() { return windBft; }
    public String getSupersedes() { return supersedes; }
    public boolean isSuperseded() { return superseded; }
    public void markSuperseded() { superseded = true; }
    public String getProvider() { return provider; }

    /** Καλύπτει το δελτίο τη στιγμή t; */
    public boolean covers(LocalDateTime t) { return !t.isBefore(validFrom) && t.isBefore(validTo); }

    @Override public String getId() { return id; }
    public String getPortId() { return portId; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public LocalDateTime getValidFrom() { return validFrom; }
    public LocalDateTime getValidTo() { return validTo; }
    public boolean isSailingBan() { return sailingBan; }
    public String getForecast() { return forecast; }
}
