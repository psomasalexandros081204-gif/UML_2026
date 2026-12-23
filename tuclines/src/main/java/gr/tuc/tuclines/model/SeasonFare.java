package gr.tuc.tuclines.model;

import java.time.LocalDate;
import java.time.MonthDay;

/**
 * Ναύλοι μιας περιόδου τιμολόγησης (EPOXES.DAT + TIMES.DAT), π.χ. ΥΨΗΛΗ 01/06–30/09.
 * Η περίοδος μπορεί να περνά την αλλαγή έτους (ΧΑΜΗΛΗ 01/10–31/05). Ημέρες ως «MM-dd».
 */
public class SeasonFare {
    private String season;
    private String from;   // MM-dd
    private String to;     // MM-dd
    private FareTable fares;

    public SeasonFare() { }
    public SeasonFare(String season, MonthDay from, MonthDay to, FareTable fares) {
        this.season = season; this.from = key(from); this.to = key(to); this.fares = fares;
    }

    public boolean covers(LocalDate d) {
        MonthDay f = MonthDay.parse("--" + from), t = MonthDay.parse("--" + to), x = MonthDay.from(d);
        return !f.isAfter(t) ? !x.isBefore(f) && !x.isAfter(t) : !x.isBefore(f) || !x.isAfter(t);
    }

    public String getSeason() { return season; }
    public FareTable getFares() { return fares; }
    public String describe() { return season + " " + from.substring(3) + "/" + from.substring(0, 2) + "–" + to.substring(3) + "/" + to.substring(0, 2); }

    private static String key(MonthDay m) { return String.format("%02d-%02d", m.getMonthValue(), m.getDayOfMonth()); }
}
