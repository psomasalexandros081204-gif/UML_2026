package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.model.Port;
import gr.tuc.tuclines.model.VehicleType;
import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.SpinnerDateModel;
import javax.swing.SpinnerNumberModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/** Οθόνη 7.3 — Αναζήτηση δρομολογίων (UC-C03, FR-05, FR-03). */
public class SearchView extends Screen {
    /** Μία γραμμή αποτελεσμάτων όπως την εμφανίζει η οθόνη. */
    public record Row(String sailingId, String departure, String arrival, String vessel, int deck, int seats, int cabins,
                      int cars, String fromFare, String status, boolean bookable) { }

    private final JComboBox<Port> from = new JComboBox<>(), to = new JComboBox<>();
    private final JSpinner date = new JSpinner(new SpinnerDateModel());
    private final JSpinner passengers = new JSpinner(new SpinnerNumberModel(1, 1, 9, 1));
    private final JComboBox<Object> vehicle = new JComboBox<>();
    private final JButton search = UiKit.primary("Αναζήτηση");
    private final JButton select = UiKit.primary("Επιλογή");
    private final UiKit.RowsModel<Row> model = new UiKit.RowsModel<>(r -> new Object[] {
            r.departure(), r.arrival(), r.vessel(), r.deck(), r.seats(), r.cabins(), r.cars(), r.fromFare(), r.status()},
            "Αναχώρηση", "Άφιξη (εκτ.)", "Πλοίο", "Κατάστρωμα", "Αριθμημένες", "Καμπίνες", "Θέσεις ΙΧ", "Από", "Κατάσταση");
    private final JTable results = UiKit.table(model);

    public SearchView() {
        super("Αναζήτηση ταξιδιού", "Οθόνη 3 · UC-C03 · FR-05, FR-03");
        date.setEditor(new JSpinner.DateEditor(date, "dd/MM/yyyy"));
        vehicle.addItem("Χωρίς όχημα");
        for (VehicleType t : VehicleType.values()) vehicle.addItem(t);
        vehicle.setRenderer(new javax.swing.DefaultListCellRenderer() {   // «Φορτηγό», όχι «TRUCK»
            @Override public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> l, Object v, int i, boolean sel, boolean focus) {
                return super.getListCellRendererComponent(l, v instanceof VehicleType t ? t.label() : v, i, sel, focus);
            }
        });
        JPanel route = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        route.setOpaque(false);
        route.add(from); route.add(javax.swing.Box.createHorizontalStrut(8)); route.add(UiKit.muted("→")); route.add(javax.swing.Box.createHorizontalStrut(8)); route.add(to);
        JPanel pv = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        pv.setOpaque(false);
        pv.add(passengers); pv.add(javax.swing.Box.createHorizontalStrut(8)); pv.add(vehicle);
        FormPanel form = new FormPanel().row("Από / Προς", route).row("Ημερομηνία", date).row("Επιβάτες / Όχημα", pv);
        JPanel sb = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        sb.setOpaque(false);
        sb.add(search);
        form.full(sb);
        JPanel top = UiKit.card(new JPanel(new BorderLayout()));
        top.add(form, BorderLayout.WEST);
        body.add(top, BorderLayout.NORTH);

        JPanel res = UiKit.card(new JPanel(new BorderLayout(0, 8)));
        res.add(UiKit.strong("Αποτελέσματα"), BorderLayout.NORTH);
        res.add(new JScrollPane(results), BorderLayout.CENTER);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        south.setOpaque(false);
        south.add(select);
        res.add(south, BorderLayout.SOUTH);
        body.add(res, BorderLayout.CENTER);
        int[] widths = {170, 110, 140, 90, 90, 80, 80, 80, 260};
        for (int i = 0; i < widths.length; i++) results.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        // «Επιλογή» ενεργό μόνο για δρομολόγιο που δέχεται κρατήσεις
        results.getSelectionModel().addListSelectionListener(e -> {
            Row r = selectedRow();
            select.setEnabled(r == null || r.bookable());
        });
        results.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { if (e.getClickCount() == 2) select.doClick(); }
        });
    }

    public void setPorts(List<Port> ports) {
        from.removeAllItems();
        ports.forEach(from::addItem);
    }
    /** Οι προορισμοί που έχουν γραμμή από το επιλεγμένο λιμάνι αναχώρησης· κρατά τον τρέχοντα αν υπάρχει ακόμη. */
    public void setDestinations(List<Port> ports) {
        Port keep = to();
        to.removeAllItems();
        ports.forEach(to::addItem);
        if (keep != null) for (Port p : ports) if (p.getId().equals(keep.getId())) { to.setSelectedItem(p); break; }
    }
    public void onOriginChanged(ActionListener l) { from.addActionListener(l); }
    public void setDate(LocalDate d) { date.setValue(toDate(d)); }
    /** Η πρώτη επιτρεπτή ημερομηνία (η ημέρα της προσομοίωσης)· αν η τρέχουσα είναι παλαιότερη, μετακινείται εκεί. */
    public void setMinDate(LocalDate d) {
        if (date().isBefore(d)) setDate(d);
        ((SpinnerDateModel) date.getModel()).setStart(toDate(d));
    }
    private static Date toDate(LocalDate d) { return Date.from(d.atStartOfDay(ZoneId.systemDefault()).toInstant()); }
    public Port from() { return (Port) from.getSelectedItem(); }
    public Port to() { return (Port) to.getSelectedItem(); }
    public LocalDate date() { return ((Date) date.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate(); }
    public int passengers() { return (Integer) passengers.getValue(); }
    public VehicleType vehicle() { return vehicle.getSelectedItem() instanceof VehicleType t ? t : null; }
    @Override public void reset() {
        model.setItems(List.of());
        passengers.setValue(1);
        vehicle.setSelectedIndex(0);
        select.setEnabled(true);
        super.reset();
    }
    public void showResults(List<Row> rows) { model.setItems(rows); select.setEnabled(true); }
    public Row selectedRow() { return UiKit.selected(results); }
    public void onSearch(ActionListener l) { search.addActionListener(l); }
    public void onSelect(ActionListener l) { select.addActionListener(l); }
}
