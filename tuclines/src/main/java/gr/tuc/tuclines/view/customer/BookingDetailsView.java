package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.model.DiscountCategory;
import gr.tuc.tuclines.model.SeatCategory;
import gr.tuc.tuclines.model.VehicleType;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.DefaultCellEditor;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Οθόνη 7.4 — Επιβάτες, θέσεις και οχήματα (UC-C04, FR-05..08). */
public class BookingDetailsView extends Screen {
    public static final String AUTO = "Αυτόματα";

    /** Επεξεργάσιμη γραμμή επιβάτη. */
    public static class PassengerRow {
        public String name = "";
        public int age = 30;
        public DiscountCategory discount = DiscountCategory.NONE;
        public SeatCategory seat = SeatCategory.DECK;
        public String unit = AUTO;
    }

    /** Επεξεργάσιμη γραμμή οχήματος. */
    public static class VehicleRow {
        public VehicleType type = VehicleType.CAR;
        public String plate = "";
    }

    private final JLabel sailing = UiKit.strong(" ");
    private final JLabel availability = UiKit.muted(" ");
    private final PassengerModel passengers = new PassengerModel();
    private final VehicleModel vehicles = new VehicleModel();
    private final JTable passengerTable = UiKit.table(passengers);
    private final JTable vehicleTable = UiKit.table(vehicles);
    private final JButton addPassenger = UiKit.button("+ Επιβάτης"), removePassenger = UiKit.button("− Αφαίρεση");
    private final JButton addVehicle = UiKit.button("+ Όχημα"), removeVehicle = UiKit.button("− Αφαίρεση");
    private final JButton check = UiKit.button("Έλεγχος διαθεσιμότητας"), back = UiKit.button("Πίσω");
    private final JButton hold = UiKit.primary("Προσωρινή κράτηση");
    private Function<SeatCategory, List<String>> unitProvider = c -> List.of();

    public BookingDetailsView() {
        super("Στοιχεία κράτησης", "Οθόνη 4 · UC-C04 · FR-05, FR-06, FR-07, FR-08, FR-10");
        JPanel head = UiKit.card(new JPanel(new GridLayout(2, 1)));
        head.add(sailing);
        head.add(availability);
        body.add(head, BorderLayout.NORTH);

        passengerTable.setDefaultEditor(DiscountCategory.class, new DefaultCellEditor(combo(DiscountCategory.values())));
        passengerTable.setDefaultEditor(SeatCategory.class, new DefaultCellEditor(combo(SeatCategory.values())));
        passengerTable.getColumnModel().getColumn(4).setCellEditor(new UnitEditor());
        passengerTable.setDefaultRenderer(DiscountCategory.class, labelRenderer());
        passengerTable.setDefaultRenderer(SeatCategory.class, labelRenderer());
        passengerTable.getColumnModel().getColumn(0).setPreferredWidth(220);
        passengerTable.getColumnModel().getColumn(2).setPreferredWidth(200);
        vehicleTable.setDefaultEditor(VehicleType.class, new DefaultCellEditor(combo(VehicleType.values())));
        vehicleTable.setDefaultRenderer(VehicleType.class, labelRenderer());
        passengerTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        vehicleTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);

        JPanel tables = new JPanel(new BorderLayout(0, 12));
        tables.setOpaque(false);
        tables.add(section("Επιβάτες", passengerTable, addPassenger, removePassenger), BorderLayout.CENTER);
        JPanel v = section("Οχήματα (προαιρετικά)", vehicleTable, addVehicle, removeVehicle);
        v.setPreferredSize(new java.awt.Dimension(10, 170));
        tables.add(v, BorderLayout.SOUTH);
        body.add(tables, BorderLayout.CENTER);

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(UiKit.muted("Η προσωρινή κράτηση δεσμεύει τις θέσεις για 1 ώρα προσομοιωμένου χρόνου."), BorderLayout.WEST);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        b.setOpaque(false);
        b.add(back); b.add(check); b.add(hold);
        south.add(b, BorderLayout.EAST);
        body.add(south, BorderLayout.SOUTH);

        addPassenger.addActionListener(e -> { stopEditing(); passengers.add(new PassengerRow()); });
        removePassenger.addActionListener(e -> { stopEditing(); passengers.remove(passengerTable.getSelectedRow()); });
        addVehicle.addActionListener(e -> { stopEditing(); vehicles.add(new VehicleRow()); });
        removeVehicle.addActionListener(e -> { stopEditing(); vehicles.remove(vehicleTable.getSelectedRow()); });
    }

    private JPanel section(String title, JTable table, JButton add, JButton remove) {
        JPanel p = UiKit.card(new JPanel(new BorderLayout(0, 6)));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiKit.strong(title), BorderLayout.WEST);
        JPanel bt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        bt.setOpaque(false);
        bt.add(add); bt.add(remove);
        top.add(bt, BorderLayout.EAST);
        p.add(top, BorderLayout.NORTH);
        p.add(new JScrollPane(table), BorderLayout.CENTER);
        return p;
    }

    private static <T> JComboBox<T> combo(T[] values) {
        JComboBox<T> c = new JComboBox<>(values);
        c.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean s, boolean f) {
                return super.getListCellRendererComponent(l, label(v), i, s, f);
            }
        });
        return c;
    }

    private static javax.swing.table.DefaultTableCellRenderer labelRenderer() {
        return new javax.swing.table.DefaultTableCellRenderer() {
            @Override protected void setValue(Object v) { super.setValue(label(v)); }
        };
    }

    static String label(Object v) {
        if (v instanceof DiscountCategory d) return d == DiscountCategory.NONE ? d.label() : d.label() + " (" + d.percent() + "%)";
        if (v instanceof SeatCategory s) return s.label();
        if (v instanceof VehicleType t) return t.label();
        return v == null ? "" : v.toString();
    }

    /** Επιλογή συγκεκριμένης θέσης/καμπίνας: οι επιλογές εξαρτώνται από την κατηγορία της γραμμής. */
    @SuppressWarnings("unchecked")
    private class UnitEditor extends DefaultCellEditor {
        private final JComboBox<String> box;
        UnitEditor() { super(new JComboBox<String>()); box = (JComboBox<String>) getComponent(); }
        @Override public Component getTableCellEditorComponent(JTable t, Object value, boolean sel, int row, int col) {
            box.removeAllItems();
            box.addItem(AUTO);
            SeatCategory c = passengers.rows.get(row).seat;
            if (c != SeatCategory.DECK) unitProvider.apply(c).forEach(box::addItem);
            box.setSelectedItem(value);
            return box;
        }
    }

    // ------------------------------------------------------------------ μοντέλα πινάκων

    private static class PassengerModel extends AbstractTableModel {
        final List<PassengerRow> rows = new ArrayList<>();
        private final String[] cols = {"Ονοματεπώνυμο", "Ηλικία", "Κατηγορία / έκπτωση", "Κατηγορία θέσης", "Θέση / Καμπίνα"};
        void add(PassengerRow r) { rows.add(r); fireTableDataChanged(); }
        void remove(int i) { if (i >= 0 && i < rows.size() && rows.size() > 1) { rows.remove(i); fireTableDataChanged(); } }
        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }
        @Override public Class<?> getColumnClass(int c) {
            return switch (c) { case 1 -> Integer.class; case 2 -> DiscountCategory.class; case 3 -> SeatCategory.class; default -> String.class; };
        }
        @Override public boolean isCellEditable(int r, int c) { return c != 4 || rows.get(r).seat != SeatCategory.DECK; }
        @Override public Object getValueAt(int r, int c) {
            PassengerRow p = rows.get(r);
            return switch (c) { case 0 -> p.name; case 1 -> p.age; case 2 -> p.discount; case 3 -> p.seat;
                default -> p.seat == SeatCategory.DECK ? "—" : p.unit; };
        }
        @Override public void setValueAt(Object v, int r, int c) {
            PassengerRow p = rows.get(r);
            switch (c) {
                case 0 -> p.name = (String) v;
                case 1 -> p.age = v == null ? 0 : (Integer) v;
                case 2 -> p.discount = (DiscountCategory) v;
                case 3 -> { if (p.seat != v) p.unit = AUTO; p.seat = (SeatCategory) v; }
                default -> p.unit = v == null ? AUTO : v.toString();
            }
            fireTableRowsUpdated(r, r);
        }
    }

    private static class VehicleModel extends AbstractTableModel {
        final List<VehicleRow> rows = new ArrayList<>();
        void add(VehicleRow r) { rows.add(r); fireTableDataChanged(); }
        void remove(int i) { if (i >= 0 && i < rows.size()) { rows.remove(i); fireTableDataChanged(); } }
        @Override public int getRowCount() { return rows.size(); }
        @Override public int getColumnCount() { return 2; }
        @Override public String getColumnName(int c) { return c == 0 ? "Τύπος οχήματος" : "Αριθμός κυκλοφορίας"; }
        @Override public Class<?> getColumnClass(int c) { return c == 0 ? VehicleType.class : String.class; }
        @Override public boolean isCellEditable(int r, int c) { return true; }
        @Override public Object getValueAt(int r, int c) { return c == 0 ? rows.get(r).type : rows.get(r).plate; }
        @Override public void setValueAt(Object v, int r, int c) {
            if (c == 0) rows.get(r).type = (VehicleType) v; else rows.get(r).plate = (String) v;
            fireTableRowsUpdated(r, r);
        }
    }

    // ------------------------------------------------------------------ API για τον controller

    /** Νέα κράτηση: n κενοί επιβάτες και προαιρετικά ένα όχημα. */
    public void start(String sailingText, int passengerCount, VehicleType vehicle) {
        sailing.setText(sailingText);
        availability.setText(" ");
        passengers.rows.clear();
        for (int i = 0; i < passengerCount; i++) passengers.rows.add(new PassengerRow());
        passengers.fireTableDataChanged();
        vehicles.rows.clear();
        if (vehicle != null) { VehicleRow r = new VehicleRow(); r.type = vehicle; vehicles.rows.add(r); }
        vehicles.fireTableDataChanged();
        clearMessage();
    }

    @Override public void reset() { stopEditing(); start(" ", 0, null); }

    public void stopEditing() {
        if (passengerTable.isEditing()) passengerTable.getCellEditor().stopCellEditing();
        if (vehicleTable.isEditing()) vehicleTable.getCellEditor().stopCellEditing();
    }

    public List<PassengerRow> passengers() { stopEditing(); return List.copyOf(passengers.rows); }
    public List<VehicleRow> vehicles() { stopEditing(); return List.copyOf(vehicles.rows); }
    public void setUnitProvider(Function<SeatCategory, List<String>> p) { unitProvider = p; }
    public void showAvailability(String text) { availability.setText(text); }
    public void onCheck(ActionListener l) { check.addActionListener(l); }
    public void onHold(ActionListener l) { hold.addActionListener(l); }
    public void onBack(ActionListener l) { back.addActionListener(l); }
}
