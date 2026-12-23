package gr.tuc.tuclines.view.admin;

import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.util.List;
import java.util.Map;

/**
 * Διαχειριστής: εξωτερικές υπηρεσίες του μαθήματος (workflow «Προετοιμασία»): λειτουργία (διακομιστής ή τοπικό
 * σενάριο), πάροχος καιρού, σενάριο και ημέρα D+0 της ομάδας, νέα εκτέλεση, μηνύματα προς την Agency Service.
 */
public class AdminServicesView extends Screen {
    public record OutRow(String id, String kind, String key, String state, int attempts, String note) { }
    /** Επιλογή σεναρίου από τον διάλογο. */
    public record SessionChoice(String scenario, String anchor) { }

    private final JLabel mode = UiKit.strong(" "), windows = new JLabel(" "), pending = new JLabel(" ");
    private final JComboBox<String> provider = new JComboBox<>();
    private final JButton applyProvider = UiKit.button("Εφαρμογή");
    private final JButton flush = UiKit.button("Αποστολή εκκρεμών τώρα");
    private final JTextArea team = new JTextArea(7, 40);
    private final JButton refreshTeam = UiKit.button("Ανανέωση από την υπηρεσία");
    private final JButton changeScenario = UiKit.button("Αλλαγή σεναρίου / D+0…");
    private final JButton newRun = UiKit.primary("Νέα εκτέλεση από την αρχή");
    private final UiKit.RowsModel<OutRow> out = new UiKit.RowsModel<>(r -> new Object[] {r.id(), r.kind(), r.key(), r.state(), r.attempts(), r.note()},
            "Μήνυμα", "Είδος", "Αίτημα / δήλωση", "Κατάσταση", "Προσπάθειες", "Σημείωση");
    private List<String> providerKeys = List.of();

    public AdminServicesView() {
        super("Εξωτερικές υπηρεσίες", "Οθόνη Α5 · UC-A05 · FR-15, FR-13 · NFR-03");
        JPanel top = new JPanel(new GridLayout(1, 2, 12, 0));
        top.setOpaque(false);

        JPanel conn = UiKit.card(new JPanel(new BorderLayout(0, 8)));
        conn.add(UiKit.strong("Σύνδεση"), BorderLayout.NORTH);
        JPanel pv = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        pv.setOpaque(false);
        pv.add(provider); pv.add(applyProvider);
        JPanel fl = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        fl.setOpaque(false);
        fl.add(pending); fl.add(flush);
        FormPanel f = new FormPanel().row("Λειτουργία", mode).row("Πάροχος καιρού", pv).row("Τελευταία ανάκτηση", windows).row("Προς αποστολή", fl)
                .full(UiKit.muted("Αλλαγή λειτουργίας: config.properties → services.simulated (επόμενη εκκίνηση)."));
        conn.add(f, BorderLayout.CENTER);

        JPanel scen = UiKit.card(new JPanel(new BorderLayout(0, 8)));
        scen.add(UiKit.strong("Σενάριο της ομάδας"), BorderLayout.NORTH);
        team.setEditable(false);
        team.setLineWrap(true);
        team.setWrapStyleWord(true);
        team.setFont(UiKit.font(java.awt.Font.PLAIN, 13));
        scen.add(new JScrollPane(team), BorderLayout.CENTER);
        JPanel sb = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        sb.setOpaque(false);
        sb.add(refreshTeam); sb.add(changeScenario); sb.add(newRun);
        scen.add(sb, BorderLayout.SOUTH);

        top.add(conn);
        top.add(scen);
        body.add(top, BorderLayout.NORTH);

        JPanel outCard = UiKit.card(new JPanel(new BorderLayout(0, 8)));
        outCard.add(UiKit.strong("Μηνύματα προς την Agency Service (αποτελέσματα αιτημάτων, δηλώσεις πωλήσεων)"), BorderLayout.NORTH);
        JTable t = UiKit.table(out);
        int[] w = {100, 110, 150, 100, 90, 420};
        for (int i = 0; i < w.length; i++) t.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        outCard.add(new JScrollPane(t), BorderLayout.CENTER);
        body.add(outCard, BorderLayout.CENTER);
    }

    public void showConnection(String modeText, Map<String, String> providers, String active, String windowsText, int pendingCount) {
        mode.setText(modeText);
        providerKeys = List.copyOf(providers.keySet());
        provider.removeAllItems();
        providers.values().forEach(provider::addItem);
        provider.setSelectedIndex(Math.max(0, providerKeys.indexOf(active)));
        windows.setText(windowsText);
        pending.setText(pendingCount == 0 ? "κανένα μήνυμα" : pendingCount + " μηνύματα");
        flush.setEnabled(pendingCount > 0);
    }

    public String selectedProvider() { int i = provider.getSelectedIndex(); return i < 0 ? null : providerKeys.get(i); }
    public void showTeam(String text) { team.setText(text); team.setCaretPosition(0); }
    public void showOutbox(List<OutRow> rows) { out.setItems(rows); }
    public void setBusy(boolean busy) { refreshTeam.setEnabled(!busy); changeScenario.setEnabled(!busy); newRun.setEnabled(!busy); }

    public SessionChoice askSession(List<String> scenarios, String current, String anchor) {
        JComboBox<String> s = new JComboBox<>(scenarios.toArray(new String[0]));
        if (current != null) s.setSelectedItem(current);
        JTextField a = new JTextField(anchor == null ? "" : anchor, 10);
        FormPanel f = new FormPanel().row("Σενάριο", s).row("Ημέρα D+0 (ΕΕΕΕ-ΜΜ-ΗΗ)", a)
                .full(UiKit.muted("Κενή ημέρα = η προεπιλογή του σεναρίου. Η αλλαγή καθαρίζει την τρέχουσα εκτέλεση στην υπηρεσία."));
        if (JOptionPane.showConfirmDialog(this, f, "Σενάριο και ημέρα D+0 · Οθόνη Α5β", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return null;
        return new SessionChoice((String) s.getSelectedItem(), a.getText().trim());
    }

    public void onApplyProvider(ActionListener l) { applyProvider.addActionListener(l); }
    public void onFlush(ActionListener l) { flush.addActionListener(l); }
    public void onRefreshTeam(ActionListener l) { refreshTeam.addActionListener(l); }
    public void onChangeScenario(ActionListener l) { changeScenario.addActionListener(l); }
    public void onNewRun(ActionListener l) { newRun.addActionListener(l); }
}
