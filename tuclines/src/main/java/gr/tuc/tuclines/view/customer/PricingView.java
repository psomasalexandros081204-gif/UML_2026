package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.pricing.PriceBreakdown;
import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionListener;
import java.math.BigDecimal;

/** Οθόνη 7.5 — Εκπτώσεις και προσφορές (UC-C05, FR-10, ΚΠ-ΤΙΜ-2/3). */
public class PricingView extends Screen {
    private final JLabel booking = UiKit.strong(" ");
    private final UiKit.RowsModel<PriceBreakdown.Line> model = new UiKit.RowsModel<>(l -> new Object[] {
            l.description(), UiKit.money(l.baseFare()), l.discountPercent() == 0 ? "—" : l.discountPercent() + "%", UiKit.money(l.amount())},
            "Περιγραφή", "Βασικός ναύλος", "Έκπτωση ιδιότητας", "Ποσό");
    private final JTable lines = UiKit.table(model);
    private final JLabel passengerFare = new JLabel(), vehicleFare = new JLabel(), promoDiscount = new JLabel(), total = new JLabel();
    private final JTextField code = new JTextField(12);
    private final JButton apply = UiKit.button("Εφαρμογή"), back = UiKit.button("Πίσω"), next = UiKit.primary("Συνέχεια σε πληρωμή");

    public PricingView() {
        super("Σύνοψη τιμολόγησης", "Οθόνη 5 · UC-C06 (σύνοψη τιμής) · UC-C05 · FR-10");
        total.setFont(UiKit.font(Font.BOLD, 18));
        total.setForeground(UiKit.NAVY);
        JPanel top = UiKit.card(new JPanel(new BorderLayout()));
        top.add(booking);
        body.add(top, BorderLayout.NORTH);
        JPanel table = UiKit.card(new JPanel(new BorderLayout()));
        table.add(new JScrollPane(lines));
        body.add(table, BorderLayout.CENTER);

        JPanel codeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        codeRow.setOpaque(false);
        codeRow.add(code); codeRow.add(javax.swing.Box.createHorizontalStrut(6)); codeRow.add(apply);
        FormPanel sum = new FormPanel().row("Ναύλος επιβατών", passengerFare).row("Ναύλος οχημάτων", vehicleFare)
                .row("Κωδικός προσφοράς", codeRow).row("Έκπτωση κωδικού", promoDiscount).row("Τελικό ποσό", total);
        sum.full(UiKit.muted("Οι προσωπικές εκπτώσεις δεν αθροίζονται· ισχύει η μεγαλύτερη. Ένας κωδικός ανά κράτηση."));
        JPanel south = UiKit.card(new JPanel(new BorderLayout()));
        south.add(sum, BorderLayout.WEST);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        b.setOpaque(false);
        b.add(back); b.add(next);
        south.add(b, BorderLayout.SOUTH);
        body.add(south, BorderLayout.SOUTH);
        code.addActionListener(e -> apply.doClick());
    }

    @Override public void reset() {
        booking.setText(" "); model.setItems(java.util.List.of()); code.setText("");
        passengerFare.setText(""); vehicleFare.setText(""); promoDiscount.setText(""); total.setText("");
        super.reset();
    }
    public void showBooking(String text) { booking.setText(text); }

    public void showPrice(PriceBreakdown p, int passengerCount) {
        model.setItems(p.lines());
        BigDecimal pax = p.lines().subList(0, passengerCount).stream().map(PriceBreakdown.Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        passengerFare.setText(UiKit.money(pax));
        vehicleFare.setText(UiKit.money(p.subtotal().subtract(pax)));
        promoDiscount.setText(p.promoCode() == null ? "—" : p.promoCode() + ": −" + UiKit.money(p.promoDiscount()));
        total.setText(UiKit.money(p.total()));
        code.setText(p.promoCode() == null ? "" : p.promoCode());
    }

    public String code() { return code.getText().trim(); }
    public void onApply(ActionListener l) { apply.addActionListener(l); }
    public void onBack(ActionListener l) { back.addActionListener(l); }
    public void onNext(ActionListener l) { next.addActionListener(l); }
}
