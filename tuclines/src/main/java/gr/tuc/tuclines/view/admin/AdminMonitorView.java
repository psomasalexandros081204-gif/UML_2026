package gr.tuc.tuclines.view.admin;

import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.List;

/** Διαχειριστής: πρακτορεία και wallet, αιτήματα πρακτορείων, συναλλαγές σε εκκρεμότητα (FR-13..15). */
public class AdminMonitorView extends Screen {
    public record AgencyRow(String name, String commission, String limit, String owed, String available) { }
    public record RequestRow(String time, String processed, String agency, String type, String outcome, String message) { }
    public record TxRow(String id, String time, String type, String amount, String booking, String status, int attempts, String message) { }

    private final UiKit.RowsModel<AgencyRow> agencies = new UiKit.RowsModel<>(r -> new Object[] {r.name(), r.commission(), r.limit(), r.owed(), r.available()},
            "Πρακτορείο", "Προμήθεια", "Όριο πίστωσης", "Οφειλή / πίστωση", "Διαθέσιμο για εκδόσεις");
    private final UiKit.RowsModel<RequestRow> requests = new UiKit.RowsModel<>(r -> new Object[] {r.time(), r.processed(), r.agency(), r.type(), r.outcome(), r.message()},
            "Στάλθηκε", "Εκτελέστηκε", "Πρακτορείο", "Αίτημα", "Αποτέλεσμα", "Μήνυμα");
    private final UiKit.RowsModel<TxRow> txs = new UiKit.RowsModel<>(r -> new Object[] {r.id(), r.time(), r.type(), r.amount(), r.booking(), r.status(), r.attempts(), r.message()},
            "Συναλλαγή", "Ώρα", "Τύπος", "Ποσό", "Κράτηση / πρακτ.", "Κατάσταση", "Προσπάθειες", "Μήνυμα");
    private final JButton refresh = UiKit.button("Ανανέωση");

    public AdminMonitorView() {
        super("Παρακολούθηση", "Οθόνη Α3 · UC-A03 · FR-13, FR-14");
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Πρακτορεία", new JScrollPane(UiKit.table(agencies)));
        var rt = UiKit.table(requests);
        int[] rw = {90, 90, 80, 90, 100, 560};
        for (int i = 0; i < rw.length; i++) rt.getColumnModel().getColumn(i).setPreferredWidth(rw[i]);
        tabs.addTab("Αιτήματα πρακτορείων", new JScrollPane(rt));
        var tt = UiKit.table(txs);
        int[] tw = {90, 90, 170, 90, 150, 90, 100, 360};
        for (int i = 0; i < tw.length; i++) tt.getColumnModel().getColumn(i).setPreferredWidth(tw[i]);
        tabs.addTab("Συναλλαγές", new JScrollPane(tt));
        body.add(tabs, BorderLayout.CENTER);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        b.setOpaque(false);
        b.add(refresh);
        body.add(b, BorderLayout.SOUTH);
    }

    public void show(List<AgencyRow> a, List<RequestRow> r, List<TxRow> t) { agencies.setItems(a); requests.setItems(r); txs.setItems(t); }
    public void onRefresh(ActionListener l) { refresh.addActionListener(l); }
}
