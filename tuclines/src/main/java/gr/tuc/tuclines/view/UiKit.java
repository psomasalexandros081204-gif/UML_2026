package gr.tuc.tuclines.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.UIManager;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Κοινή εμφάνιση και βοηθητικά για όλες τις οθόνες: χρώματα, γραμματοσειρές, μορφοποίηση, πίνακες. */
public final class UiKit {
    private UiKit() { }

    public static final Locale GREEK = Locale.forLanguageTag("el-GR");
    public static final Color NAVY = new Color(0x0B3D5C);
    public static final Color TEAL = new Color(0x0E7C86);
    public static final Color BG = new Color(0xF4F7F9);
    public static final Color CARD = Color.WHITE;
    public static final Color LINE = new Color(0xD9E2E8);
    public static final Color MUTED = new Color(0x5B6B76);
    public static final Color ERROR = new Color(0xB3261E);
    public static final Color SUCCESS = new Color(0x1E7D32);
    public static final Color WARN = new Color(0x9A6700);

    private static String family = Font.SANS_SERIF;
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("EEE dd/MM/yyyy HH:mm", GREEK);
    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("dd/MM HH:mm", GREEK);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", GREEK);

    /** Look and feel και γραμματοσειρά με ελληνικά. Καλείται μία φορά πριν φτιαχτεί οποιοδήποτε παράθυρο. */
    public static void install() {
        List<String> available = Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String f : List.of("Segoe UI", "DejaVu Sans", "Arial")) if (available.contains(f)) { family = f; break; }
        try {
            for (UIManager.LookAndFeelInfo i : UIManager.getInstalledLookAndFeels())
                if ("Nimbus".equals(i.getName())) { UIManager.setLookAndFeel(i.getClassName()); break; }
        } catch (Exception ignored) { /* μένει το προεπιλεγμένο */ }
        UIManager.put("nimbusBase", NAVY);
        UIManager.put("nimbusFocus", TEAL);
        UIManager.put("nimbusSelectionBackground", TEAL);
        UIManager.put("control", BG);
        // Ευανάγνωστο κείμενο στα ανενεργά κουμπιά (το προεπιλεγμένο του Nimbus σχεδόν δεν φαίνεται)
        UIManager.put("Button[Disabled].textForeground", new Color(0x46525C));
        UIManager.put("Button.disabledText", new Color(0x46525C));
        Font base = font(Font.PLAIN, 13);
        for (Object key : new ArrayList<>(UIManager.getLookAndFeelDefaults().keySet()))
            if (key.toString().endsWith(".font")) UIManager.put(key, base);
        UIManager.put("defaultFont", base);
    }

    public static Font font(int style, int size) { return new Font(family, style, size); }

    public static JLabel title(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Font.BOLD, 20));
        l.setForeground(NAVY);
        return l;
    }

    public static JLabel muted(String text) {
        JLabel l = new JLabel(text);
        l.setForeground(MUTED);
        l.setFont(font(Font.PLAIN, 12));
        return l;
    }

    public static JLabel strong(String text) {
        JLabel l = new JLabel(text);
        l.setFont(font(Font.BOLD, 14));
        return l;
    }

    public static JButton button(String text) {
        JButton b = new JButton(text);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setFocusPainted(false);
        return b;
    }

    /** Κύρια ενέργεια μιας οθόνης. */
    public static JButton primary(String text) {
        JButton b = button(text);
        b.putClientProperty("Nimbus.Overrides", null);
        b.setBackground(TEAL);
        b.setForeground(Color.WHITE);
        b.setFont(font(Font.BOLD, 13));
        return b;
    }

    public static <T extends JComponent> T card(T c) {
        c.setBackground(CARD);
        c.setOpaque(true);
        c.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE), BorderFactory.createEmptyBorder(14, 16, 14, 16)));
        return c;
    }

    // ------------------------------------------------------------------ μορφοποίηση

    public static String money(BigDecimal v) {
        NumberFormat f = NumberFormat.getNumberInstance(GREEK);
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        return f.format(v) + " €";
    }

    public static String dateTime(LocalDateTime t) { return t == null ? "" : DATE_TIME.format(t); }
    public static String shortDateTime(LocalDateTime t) { return t == null ? "" : SHORT.format(t); }
    public static String time(LocalDateTime t) { return t == null ? "" : TIME.format(t); }

    // ------------------------------------------------------------------ μηνύματα

    public static void error(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "TUC Lines", JOptionPane.ERROR_MESSAGE);
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "TUC Lines", JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "TUC Lines", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }

    // ------------------------------------------------------------------ πίνακες

    /** Πίνακας μόνο για ανάγνωση: στήλες + γραμμές, και το αντικείμενο κάθε γραμμής για επιλογή. */
    public static class RowsModel<T> extends AbstractTableModel {
        private final String[] columns;
        private final java.util.function.Function<T, Object[]> mapper;
        private final List<T> items = new ArrayList<>();

        public RowsModel(java.util.function.Function<T, Object[]> mapper, String... columns) {
            this.columns = columns;
            this.mapper = mapper;
        }

        public void setItems(List<T> rows) { items.clear(); items.addAll(rows); fireTableDataChanged(); }
        public T itemAt(int row) { return row < 0 || row >= items.size() ? null : items.get(row); }
        public List<T> items() { return List.copyOf(items); }
        @Override public int getRowCount() { return items.size(); }
        @Override public int getColumnCount() { return columns.length; }
        @Override public String getColumnName(int c) { return columns[c]; }
        @Override public Object getValueAt(int r, int c) { return mapper.apply(items.get(r))[c]; }
    }

    public static JTable table(javax.swing.table.TableModel model) {
        JTable t = new JTable(model);
        t.setRowHeight(26);
        t.setFillsViewportHeight(true);
        t.setAutoCreateRowSorter(false);
        t.getTableHeader().setReorderingAllowed(false);
        t.getTableHeader().setFont(font(Font.BOLD, 12));
        t.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        DefaultTableCellRenderer r = new DefaultTableCellRenderer();
        r.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
        t.setDefaultRenderer(Object.class, r);
        return t;
    }

    /** Επιλεγμένο αντικείμενο ενός πίνακα RowsModel, ή null. */
    @SuppressWarnings("unchecked")
    public static <T> T selected(JTable t) {
        if (!(t.getModel() instanceof RowsModel<?> m)) return null;
        int row = t.getSelectedRow();
        return row < 0 ? null : ((RowsModel<T>) m).itemAt(t.convertRowIndexToModel(row));
    }
}
