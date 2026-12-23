package gr.tuc.tuclines.importer;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Ένα αρχείο εξαγωγής του παλιού προγράμματος (TUCRES v2.3): κεφαλίδα «#TUCRES v2.3;EXPORT=…;ROWS=n;…»,
 * ονόματα πεδίων, γραμμές με «;», «#EOF». Ελέγχει τη δομή και καταγράφει κάθε ασυνέπεια στην αναφορά·
 * μια χαλασμένη γραμμή παραλείπεται, το υπόλοιπο αρχείο εισάγεται.
 */
public final class TucresFile {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    public final String name;
    public final List<String> columns = new ArrayList<>();
    public final List<Row> rows = new ArrayList<>();

    /** Μία γραμμή δεδομένων, με τον αριθμό της στο αρχείο για τα μηνύματα. */
    public record Row(int line, Map<String, String> values) {
        public String get(String col) { String v = values.get(col); return v == null ? "" : v.trim(); }
    }

    private TucresFile(String name) { this.name = name; }

    public static TucresFile parse(String name, String text, ImportReport report) {
        TucresFile f = new TucresFile(name);
        String[] lines = text.replace("﻿", "").split("\r\n|\n", -1);
        int i = 0;
        while (i < lines.length && lines[i].isBlank()) i++;
        if (i >= lines.length || !lines[i].startsWith("#TUCRES")) {
            report.error(name, 1, "λείπει η κεφαλίδα #TUCRES — το αρχείο δεν εισάγεται");
            return f;
        }
        Map<String, String> header = new LinkedHashMap<>();
        for (String part : lines[i].split(";")) {
            int eq = part.indexOf('=');
            if (eq > 0) header.put(part.substring(0, eq).trim(), part.substring(eq + 1).trim());
        }
        if (!lines[i].contains("v2.3")) report.warn(name, i + 1, "έκδοση μορφής διαφορετική από v2.3: " + lines[i]);
        String expected = name.replace(".DAT", "");
        if (header.containsKey("EXPORT") && !expected.equalsIgnoreCase(header.get("EXPORT")))
            report.warn(name, i + 1, "η κεφαλίδα λέει EXPORT=" + header.get("EXPORT"));
        i++;
        if (i >= lines.length) { report.error(name, i, "λείπουν τα ονόματα πεδίων"); return f; }
        for (String c : lines[i].split(";", -1)) f.columns.add(c.trim());
        boolean eof = false;
        for (i = i + 1; i < lines.length; i++) {
            String l = lines[i];
            if (l.isBlank()) continue;
            if (l.startsWith("#EOF")) { eof = true; break; }
            if (l.startsWith("#")) continue;
            String[] parts = l.split(";", -1);
            if (parts.length != f.columns.size()) {
                report.warn(name, i + 1, "αναμένονταν " + f.columns.size() + " πεδία, βρέθηκαν " + parts.length + " — η γραμμή παραλείπεται");
                continue;
            }
            Map<String, String> m = new LinkedHashMap<>();
            for (int k = 0; k < parts.length; k++) m.put(f.columns.get(k), parts[k]);
            f.rows.add(new Row(i + 1, m));
        }
        if (!eof) report.warn(name, lines.length, "λείπει το #EOF — ίσως το αρχείο είναι κομμένο");
        if (header.containsKey("ROWS")) {
            try {
                int declared = Integer.parseInt(header.get("ROWS"));
                if (declared != f.rows.size()) report.warn(name, 1, "η κεφαλίδα δηλώνει " + declared + " γραμμές, διαβάστηκαν " + f.rows.size());
            } catch (NumberFormatException e) {
                report.warn(name, 1, "μη αριθμητικό ROWS=" + header.get("ROWS"));
            }
        }
        return f;
    }

    // ------------------------------------------------------------------ τιμές της παλιάς μορφής

    /** Δεκαδικά με κόμμα: «1500,00». */
    public static BigDecimal decimal(String v) {
        if (v == null || v.isBlank()) throw new IllegalArgumentException("κενό ποσό");
        return new BigDecimal(v.trim().replace(".", "").replace(',', '.'));
    }

    /** Ν/Ο (ελληνικά ή λατινικά γράμματα). */
    public static boolean yesNo(String v) {
        String s = v == null ? "" : v.trim().toUpperCase(Locale.ROOT);
        if (s.equals("Ν") || s.equals("N")) return true;
        if (s.equals("Ο") || s.equals("O")) return false;
        throw new IllegalArgumentException("μη έγκυρη τιμή Ν/Ο: «" + v + "»");
    }

    public static LocalDate date(String v) { return LocalDate.parse(v.trim(), DATE); }

    /** Ώρα ΩΩΛΛ: «2100» → 21:00. */
    public static LocalTime time(String v) {
        String s = v.trim();
        if (!s.matches("\\d{4}")) throw new IllegalArgumentException("μη έγκυρη ώρα ΩΩΛΛ: «" + v + "»");
        return LocalTime.of(Integer.parseInt(s.substring(0, 2)), Integer.parseInt(s.substring(2)));
    }

    /** Ημέρα και μήνας «ΗΗ/ΜΜ». */
    public static MonthDay monthDay(String v) {
        String[] p = v.trim().split("/");
        if (p.length != 2) throw new IllegalArgumentException("μη έγκυρη ημέρα ΗΗ/ΜΜ: «" + v + "»");
        return MonthDay.of(Integer.parseInt(p[1]), Integer.parseInt(p[0]));
    }

    /** Μάσκα ημερών Δευτέρα→Κυριακή: «1010101». */
    public static Set<DayOfWeek> days(String v) {
        String s = v.trim();
        if (!s.matches("[01]{7}")) throw new IllegalArgumentException("μη έγκυρη μάσκα ημερών: «" + v + "»");
        EnumSet<DayOfWeek> out = EnumSet.noneOf(DayOfWeek.class);
        for (int k = 0; k < 7; k++) if (s.charAt(k) == '1') out.add(DayOfWeek.of(k + 1));
        if (out.isEmpty()) throw new IllegalArgumentException("καμία ημέρα στη μάσκα");
        return out;
    }

    /** «ΧΑΝΙΆ (ΣΟΎΔΑ)» → «Χανιά (Σούδα)». */
    public static String title(String v) {
        String lower = v.trim().toLowerCase(Locale.forLanguageTag("el"));
        StringBuilder b = new StringBuilder(lower.length());
        boolean start = true;
        for (char c : lower.toCharArray()) {
            b.append(start && Character.isLetter(c) ? Character.toUpperCase(c) : c);
            start = !Character.isLetter(c) && c != '\'';
        }
        return b.toString().replace(" Ε/γ-ο/γ", " Ε/Γ-Ο/Γ").replace("Ε/γ-ο/γ", "Ε/Γ-Ο/Γ");
    }
}
