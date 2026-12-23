package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.List;

/** Όλες οι ειδοποιήσεις (συνέχεια της οθόνης 7.10, FR-17). */
public class NotificationsView extends Screen {
    public record Row(String time, String title, String message, boolean read) { }

    private final UiKit.RowsModel<Row> model = new UiKit.RowsModel<>(r -> new Object[] {r.read() ? "" : "●", r.time(), r.title(), r.message()},
            "", "Ώρα", "Θέμα", "Μήνυμα");
    private final JTable table = UiKit.table(model);
    private final JButton markRead = UiKit.button("Σήμανση όλων ως αναγνωσμένων");

    public NotificationsView() {
        super("Ειδοποιήσεις", "Οθόνη 10β · UC-C10 · FR-17 · NFR-04");
        table.getColumnModel().getColumn(0).setMaxWidth(28);
        table.getColumnModel().getColumn(1).setPreferredWidth(110);
        table.getColumnModel().getColumn(1).setMaxWidth(140);
        table.getColumnModel().getColumn(2).setPreferredWidth(240);
        table.getColumnModel().getColumn(3).setPreferredWidth(560);
        JPanel card = UiKit.card(new JPanel(new BorderLayout(0, 8)));
        card.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        b.setOpaque(false);
        b.add(markRead);
        card.add(b, BorderLayout.SOUTH);
        body.add(card, BorderLayout.CENTER);
        // Το πλήρες μήνυμα ως tooltip, μόνο πάνω από μια ειδοποίηση (όχι στο κενό μέρος του πίνακα)
        table.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                Row r = row < 0 ? null : model.itemAt(table.convertRowIndexToModel(row));
                table.setToolTipText(r == null ? null : "<html><body style='width:420px'><b>" + esc(r.title()) + "</b><br>" + esc(r.message()) + "</body></html>");
            }
        });
    }

    @Override public void reset() { model.setItems(List.of()); super.reset(); }
    public void show(List<Row> rows) {
        model.setItems(rows);
        if (rows.isEmpty()) showInfo("Δεν υπάρχουν ειδοποιήσεις. Εδώ θα βλέπετε επιβεβαιώσεις, καθυστερήσεις, ακυρώσεις και επιστροφές.");
        else showInfo("Περάστε το ποντίκι πάνω από μια ειδοποίηση για να δείτε ολόκληρο το μήνυμα.");
    }
    private static String esc(String s) { return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;"); }
    public void onMarkRead(ActionListener l) { markRead.addActionListener(l); }
}
