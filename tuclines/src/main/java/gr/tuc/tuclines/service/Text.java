package gr.tuc.tuclines.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Μορφοποίηση ποσών και ωρών στα μηνύματα της λογικής, ίδια με αυτή που δείχνουν οι οθόνες. */
public final class Text {
    private Text() { }
    private static final Locale GREEK = Locale.forLanguageTag("el-GR");
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM HH:mm");
    private static final DateTimeFormatter HOUR = DateTimeFormatter.ofPattern("HH:mm");

    /** «1.234,50 €» */
    public static String eur(BigDecimal v) { return String.format(GREEK, "%,.2f €", v); }
    /** «10/01 13:20» */
    public static String when(LocalDateTime t) { return WHEN.format(t); }
    /** «13:20» */
    public static String hour(LocalDateTime t) { return HOUR.format(t); }
    /** Ενικός ή πληθυντικός: plural(1, "δελτίο", "δελτία") → «1 δελτίο». */
    public static String count(int n, String one, String many) { return n + " " + (n == 1 ? one : many); }
}
