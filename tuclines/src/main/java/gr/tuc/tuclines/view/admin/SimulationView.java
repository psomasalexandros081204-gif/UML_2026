package gr.tuc.tuclines.view.admin;

import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JToggleButton;
import javax.swing.SpinnerNumberModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionListener;
import java.util.List;

/** Ωριαία προσομοίωση (FR-16): βήματα, αυτόματη εκτέλεση και ημερολόγιο. */
public class SimulationView extends Screen {
    public record LogRow(String time, int step, boolean warning, String message) { }

    private final JLabel clock = new JLabel();
    private final JButton one = UiKit.primary("Ένα βήμα (+1 ώρα)");
    private final JSpinner count = new JSpinner(new SpinnerNumberModel(6, 1, 240, 1));
    private final JButton many = UiKit.button("Εκτέλεση βημάτων");
    private final JToggleButton auto = new JToggleButton("Αυτόματη εκτέλεση");
    private final JSpinner interval = new JSpinner(new SpinnerNumberModel(2, 1, 60, 1));
    private final UiKit.RowsModel<LogRow> log = new UiKit.RowsModel<>(r -> new Object[] {r.time(), r.step(), r.message()},
            "Ώρα", "Βήμα", "Τι έγινε");
    private final JTable table = UiKit.table(log);

    public SimulationView() {
        super("Προσομοίωση", "Οθόνη Α4 · UC-A04 · FR-16 · NFR-06");
        clock.setFont(UiKit.font(Font.BOLD, 22));
        clock.setForeground(UiKit.NAVY);
        JPanel controls = UiKit.card(new JPanel(new BorderLayout(0, 8)));
        controls.add(clock, BorderLayout.NORTH);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        b.setOpaque(false);
        b.add(one); b.add(javax.swing.Box.createHorizontalStrut(16));
        b.add(count); b.add(many); b.add(javax.swing.Box.createHorizontalStrut(16));
        b.add(auto); b.add(UiKit.muted("κάθε")); b.add(interval); b.add(UiKit.muted("δευτ."));
        controls.add(b, BorderLayout.CENTER);
        controls.add(UiKit.muted("1 ανάκτηση · 2 επικύρωση · 3 καιρός · 4 λήξη κρατήσεων · 5 πρακτορεία · 6 check-in/αναχωρήσεις · 7 επιστροφές · 8 αποθήκευση"), BorderLayout.SOUTH);
        body.add(controls, BorderLayout.NORTH);

        table.getColumnModel().getColumn(0).setPreferredWidth(120);
        table.getColumnModel().getColumn(0).setMaxWidth(150);
        table.getColumnModel().getColumn(1).setMaxWidth(60);
        table.getColumnModel().getColumn(2).setPreferredWidth(900);
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean f, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, v, sel, f, row, col);
                LogRow r = log.itemAt(t.convertRowIndexToModel(row));
                if (!sel) c.setForeground(r != null && r.warning() ? UiKit.ERROR : java.awt.Color.DARK_GRAY);
                return c;
            }
        });
        table.setDefaultRenderer(Integer.class, table.getDefaultRenderer(Object.class));
        JPanel logCard = UiKit.card(new JPanel(new BorderLayout()));
        logCard.add(new JScrollPane(table));
        body.add(logCard, BorderLayout.CENTER);
    }

    public void setClock(String text) { clock.setText(text); }
    public void showLog(List<LogRow> rows) {
        log.setItems(rows);
        if (!rows.isEmpty()) table.scrollRectToVisible(table.getCellRect(0, 0, true));   // τα νεότερα είναι πάνω
    }
    public void setRunning(boolean running) { one.setEnabled(!running); many.setEnabled(!running); count.setEnabled(!running); }
    public int count() { return (Integer) count.getValue(); }
    public int intervalSeconds() { return (Integer) interval.getValue(); }
    public boolean autoOn() { return auto.isSelected(); }
    public void onOne(ActionListener l) { one.addActionListener(l); }
    public void onMany(ActionListener l) { many.addActionListener(l); }
    public void onAuto(ActionListener l) { auto.addActionListener(l); }
}
