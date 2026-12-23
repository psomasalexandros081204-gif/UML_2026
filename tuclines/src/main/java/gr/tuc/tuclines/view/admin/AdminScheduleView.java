package gr.tuc.tuclines.view.admin;

import gr.tuc.tuclines.model.Port;
import gr.tuc.tuclines.model.Vessel;
import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.util.Date;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/** Διαχειριστής: πρόγραμμα αναχωρήσεων ανά ημέρα και πρότυπα επαναλαμβανόμενων δρομολογίων (FR-18, FR-04). */
public class AdminScheduleView extends Screen {
    /** lockedReason: γιατί δεν επιτρέπεται καθυστέρηση/ακύρωση (null = επιτρέπεται). */
    public record SailingRow(String id, String route, String departure, String vessel, String status, String free, String lockedReason) { }
    public record TemplateRow(String id, String name, String period, String days) { }
    /** Στοιχεία νέου προτύπου από τον διάλογο. */
    public record TemplateInput(String id, String name, Port origin, Port destination, Vessel vessel, String time, String from, String to,
                                EnumSet<DayOfWeek> days, String minutes, Map<String, String> fares) { }

    private final JSpinner date = new JSpinner(new SpinnerDateModel());
    private final JButton show = UiKit.button("Εμφάνιση");
    private final UiKit.RowsModel<SailingRow> sailings = new UiKit.RowsModel<>(r -> new Object[] {r.id(), r.route(), r.departure(), r.vessel(), r.status(), r.free()},
            "Κωδικός", "Διαδρομή", "Αναχώρηση", "Πλοίο", "Κατάσταση", "Ελεύθερα (καταστρ./αριθμ./καμπ./ΙΧ)");
    private final JTable sailingTable = UiKit.table(sailings);
    private final JButton delay = UiKit.button("Καθυστέρηση +1 ώρα"), cancel = UiKit.button("Ακύρωση δρομολογίου");
    private final UiKit.RowsModel<TemplateRow> templates = new UiKit.RowsModel<>(r -> new Object[] {r.id(), r.name(), r.period(), r.days()},
            "Κωδικός", "Πρότυπο", "Περίοδος", "Ημέρες");
    private final JButton newTemplate = UiKit.primary("Νέο πρότυπο");

    public AdminScheduleView() {
        super("Πρόγραμμα δρομολογίων", "Οθόνη Α1 · UC-A01 · FR-18, FR-04, FR-03");
        date.setEditor(new JSpinner.DateEditor(date, "dd/MM/yyyy"));
        sailingTable.getColumnModel().getColumn(0).setPreferredWidth(150);
        sailingTable.getColumnModel().getColumn(1).setPreferredWidth(220);
        sailingTable.getColumnModel().getColumn(2).setPreferredWidth(230);
        sailingTable.getColumnModel().getColumn(5).setPreferredWidth(200);
        sailingTable.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            SailingRow r = selectedSailing();
            boolean ok = r == null || r.lockedReason() == null;
            delay.setEnabled(ok); cancel.setEnabled(ok);
            if (!ok) showInfo(r.id() + ": " + r.lockedReason()); else clearMessage();
        });
        JPanel top = UiKit.card(new JPanel(new BorderLayout(0, 8)));
        JPanel dr = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        dr.setOpaque(false);
        dr.add(UiKit.strong("Αναχωρήσεις της")); dr.add(date); dr.add(show);
        top.add(dr, BorderLayout.NORTH);
        top.add(new JScrollPane(sailingTable), BorderLayout.CENTER);
        JPanel ab = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        ab.setOpaque(false);
        ab.add(delay); ab.add(cancel);
        top.add(ab, BorderLayout.SOUTH);

        JPanel bottom = UiKit.card(new JPanel(new BorderLayout(0, 8)));
        JPanel th = new JPanel(new BorderLayout());
        th.setOpaque(false);
        th.add(UiKit.strong("Πρότυπα επαναλαμβανόμενων δρομολογίων"), BorderLayout.WEST);
        th.add(newTemplate, BorderLayout.EAST);
        bottom.add(th, BorderLayout.NORTH);
        bottom.add(new JScrollPane(UiKit.table(templates)), BorderLayout.CENTER);
        bottom.setPreferredSize(new java.awt.Dimension(10, 230));

        body.add(top, BorderLayout.CENTER);
        body.add(bottom, BorderLayout.SOUTH);
    }

    public LocalDate date() { return ((Date) date.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate(); }
    public void setDate(LocalDate d) { date.setValue(Date.from(d.atStartOfDay(ZoneId.systemDefault()).toInstant())); }
    public void showSailings(List<SailingRow> rows) { sailings.setItems(rows); delay.setEnabled(true); cancel.setEnabled(true); }
    public void showTemplates(List<TemplateRow> rows) { templates.setItems(rows); }
    public SailingRow selectedSailing() { return UiKit.selected(sailingTable); }
    public void onShow(ActionListener l) { show.addActionListener(l); }
    public void onDelay(ActionListener l) { delay.addActionListener(l); }
    public void onCancel(ActionListener l) { cancel.addActionListener(l); }
    public void onNewTemplate(ActionListener l) { newTemplate.addActionListener(l); }

    public String askReason(String question) {
        return JOptionPane.showInputDialog(this, question, "απόφαση εταιρείας");
    }

    public TemplateInput askTemplate(List<Port> ports, List<Vessel> vessels) {
        JTextField id = new JTextField("T-NEW", 10), name = new JTextField(22), time = new JTextField("10:00", 5), minutes = new JTextField("180", 5);
        JTextField from = new JTextField(10), to = new JTextField(10);
        JComboBox<Port> o = new JComboBox<>(ports.toArray(new Port[0])), d = new JComboBox<>(ports.toArray(new Port[0]));
        JComboBox<Vessel> v = new JComboBox<>(vessels.toArray(new Vessel[0]));
        JPanel days = new JPanel(new GridLayout(1, 7));
        JCheckBox[] boxes = new JCheckBox[7];
        for (DayOfWeek w : DayOfWeek.values()) {
            boxes[w.ordinal()] = new JCheckBox(w.getDisplayName(TextStyle.SHORT, UiKit.GREEK), true);
            days.add(boxes[w.ordinal()]);
        }
        Map<String, JTextField> fares = new java.util.LinkedHashMap<>();
        for (String k : List.of("Κατάστρωμα", "Αριθμημένη", "Καμπίνα", "Μοτοσικλέτα", "Επιβατικό", "Φορτηγό")) fares.put(k, new JTextField(6));
        JPanel farePanel = new JPanel(new GridLayout(2, 6, 4, 2));
        fares.keySet().forEach(k -> farePanel.add(UiKit.muted(k)));
        fares.values().forEach(farePanel::add);
        FormPanel f = new FormPanel().row("Κωδικός", id).row("Όνομα", name).row("Από", o).row("Προς", d).row("Πλοίο", v)
                .row("Ώρα αναχώρησης (ΩΩ:ΛΛ)", time).row("Διάρκεια (λεπτά)", minutes).row("Ισχύει από (ΗΗ/ΜΜ/ΕΕΕΕ)", from)
                .row("Ισχύει έως (ΗΗ/ΜΜ/ΕΕΕΕ)", to).row("Ημέρες", days).row("Ναύλοι (€)", farePanel)
                .full(UiKit.muted("Κενός ναύλος = η κατηγορία δεν διατίθεται σε αυτό το δρομολόγιο."));
        if (JOptionPane.showConfirmDialog(this, f, "Νέο πρότυπο δρομολογίου · Οθόνη Α1β", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION)
            return null;
        EnumSet<DayOfWeek> sel = EnumSet.noneOf(DayOfWeek.class);
        for (DayOfWeek w : DayOfWeek.values()) if (boxes[w.ordinal()].isSelected()) sel.add(w);
        Map<String, String> fareValues = new java.util.LinkedHashMap<>();
        fares.forEach((k, field) -> fareValues.put(k, field.getText().trim()));
        return new TemplateInput(id.getText().trim(), name.getText().trim(), (Port) o.getSelectedItem(), (Port) d.getSelectedItem(),
                (Vessel) v.getSelectedItem(), time.getText().trim(), from.getText().trim(), to.getText().trim(), sel, minutes.getText().trim(), fareValues);
    }
}
