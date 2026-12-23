package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.List;

/** Οθόνη 7.10 — Οι κρατήσεις μου και ειδοποιήσεις (UC-C10, FR-17, FR-05). */
public class MyBookingsView extends Screen {
    /** Γραμμή κράτησης. */
    public record Row(String id, String route, String departure, String status, String amount) { }

    private final UiKit.RowsModel<Row> model = new UiKit.RowsModel<>(r -> new Object[] {r.id(), r.route(), r.departure(), r.status(), r.amount()},
            "Κράτηση", "Δρομολόγιο", "Αναχώρηση", "Κατάσταση", "Ποσό");
    private final JTable table = UiKit.table(model);
    private final JTextArea details = new JTextArea(9, 30);
    private final DefaultListModel<String> notes = new DefaultListModel<>();
    private final JButton checkIn = UiKit.button("Check-in"), cancel = UiKit.button("Ακύρωση"), reschedule = UiKit.button("Αλλαγή ημερομηνίας"),
            pay = UiKit.button("Πληρωμή"), allNotes = UiKit.button("Προβολή όλων");

    public MyBookingsView() {
        super("Οι κρατήσεις μου", "Οθόνη 10 · UC-C10 · FR-05, FR-17");
        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(230);
        table.getColumnModel().getColumn(2).setPreferredWidth(150);
        table.getColumnModel().getColumn(3).setPreferredWidth(190);
        table.getColumnModel().getColumn(4).setPreferredWidth(80);
        details.setEditable(false);
        details.setLineWrap(true);
        details.setWrapStyleWord(true);
        details.setFont(UiKit.font(java.awt.Font.PLAIN, 13));

        JPanel left = UiKit.card(new JPanel(new BorderLayout(0, 8)));
        left.add(new JScrollPane(table), BorderLayout.CENTER);
        JPanel det = new JPanel(new BorderLayout(0, 6));
        det.setOpaque(false);
        det.add(UiKit.strong("Λεπτομέρειες"), BorderLayout.NORTH);
        det.add(new JScrollPane(details), BorderLayout.CENTER);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        b.setOpaque(false);
        b.add(pay); b.add(checkIn); b.add(reschedule); b.add(cancel);
        det.add(b, BorderLayout.SOUTH);
        left.add(det, BorderLayout.SOUTH);

        JPanel right = UiKit.card(new JPanel(new BorderLayout(0, 8)));
        right.add(UiKit.strong("Ειδοποιήσεις"), BorderLayout.NORTH);
        JList<String> list = new JList<>(notes);
        right.add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel rb = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        rb.setOpaque(false);
        rb.add(allNotes);
        right.add(rb, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.65);
        split.setBorder(null);
        split.setOpaque(false);
        body.add(split, BorderLayout.CENTER);
        setActions(false, false, false, false);
    }

    /** Νέα λίστα κρατήσεων· μένει επιλεγμένη η ίδια κράτηση (π.χ. μετά από βήμα προσομοίωσης), αλλιώς η πρώτη. */
    public void showBookings(List<Row> rows) {
        Row before = selected();
        model.setItems(rows);
        setActions(false, false, false, false);
        if (rows.isEmpty()) {
            details.setText("Δεν έχετε κρατήσεις ακόμη.\n\nΒρείτε δρομολόγιο από το μενού «Δρομολόγια» και ολοκληρώστε μια κράτηση· θα εμφανιστεί εδώ.");
            return;
        }
        int index = 0;
        if (before != null) for (int i = 0; i < rows.size(); i++) if (rows.get(i).id().equals(before.id())) { index = i; break; }
        table.setRowSelectionInterval(index, index);
        table.scrollRectToVisible(table.getCellRect(index, 0, true));
    }
    @Override public void reset() { model.setItems(List.of()); details.setText(""); notes.clear(); setActions(false, false, false, false); super.reset(); }
    public void showNotifications(List<String> items) { notes.clear(); if (items.isEmpty()) notes.addElement("Δεν υπάρχουν ειδοποιήσεις"); else items.forEach(notes::addElement); }
    public Row selected() { return UiKit.selected(table); }
    public void showDetails(String text) { details.setText(text); details.setCaretPosition(0); }
    public void setActions(boolean canPay, boolean canCheckIn, boolean canReschedule, boolean canCancel) {
        pay.setEnabled(canPay); checkIn.setEnabled(canCheckIn); reschedule.setEnabled(canReschedule); cancel.setEnabled(canCancel);
    }
    public void onSelection(Runnable r) { table.getSelectionModel().addListSelectionListener(e -> { if (!e.getValueIsAdjusting()) r.run(); }); }
    public void onPay(ActionListener l) { pay.addActionListener(l); }
    public void onCheckIn(ActionListener l) { checkIn.addActionListener(l); }
    public void onCancel(ActionListener l) { cancel.addActionListener(l); }
    public void onReschedule(ActionListener l) { reschedule.addActionListener(l); }
    public void onAllNotifications(ActionListener l) { allNotes.addActionListener(l); }
}
