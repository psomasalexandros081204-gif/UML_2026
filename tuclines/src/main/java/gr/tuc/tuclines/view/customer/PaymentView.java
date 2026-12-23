package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.model.PaymentMethod;
import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;

/** Οθόνη 7.6 — Πληρωμή και έκδοση εισιτηρίων (UC-C06). Η επιτυχία δείχνει τα εισιτήρια (7.11). */
public class PaymentView extends Screen {
    /** Γραμμή εισιτηρίου για εμφάνιση. */
    public record TicketRow(String ticketId, String holder, String seat, String amount) { }

    private final JLabel booking = UiKit.strong(" "), expires = new JLabel(), amount = new JLabel();
    private final JPanel methodsPanel = new JPanel();
    private final List<JRadioButton> radios = new ArrayList<>();
    private final List<PaymentMethod> methods = new ArrayList<>();
    private final JButton pay = UiKit.primary("Πληρωμή και έκδοση");
    private final JButton myBookings = UiKit.primary("Οι κρατήσεις μου");
    private final CardLayout states = new CardLayout();
    private final JPanel stateCards = new JPanel(states);
    private final UiKit.RowsModel<TicketRow> tickets = new UiKit.RowsModel<>(t -> new Object[] {t.ticketId(), t.holder(), t.seat(), t.amount()},
            "Εισιτήριο", "Επιβάτης / Όχημα", "Θέση", "Ποσό");
    private final JLabel successText = UiKit.strong(" ");

    public PaymentView() {
        super("Ολοκλήρωση αγοράς", "Οθόνη 6 · UC-C06 · FR-02, FR-05, FR-08, FR-10 · NFR-03");
        amount.setFont(UiKit.font(Font.BOLD, 18));
        amount.setForeground(UiKit.NAVY);
        methodsPanel.setOpaque(false);
        methodsPanel.setLayout(new BoxLayout(methodsPanel, BoxLayout.Y_AXIS));
        FormPanel form = new FormPanel().row("Κράτηση", booking).row("Λήξη δέσμευσης", expires).row("Πληρωτέο", amount)
                .row("Τρόπος πληρωμής", methodsPanel);
        JPanel pb = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        pb.setOpaque(false);
        pb.add(pay);
        form.full(pb);
        JPanel payCard = UiKit.card(new JPanel(new BorderLayout()));
        payCard.add(form, BorderLayout.NORTH);

        JPanel done = UiKit.card(new JPanel(new BorderLayout(0, 10)));
        successText.setForeground(UiKit.SUCCESS);
        done.add(successText, BorderLayout.NORTH);
        JTable t = UiKit.table(tickets);
        done.add(new JScrollPane(t), BorderLayout.CENTER);
        JPanel db = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        db.setOpaque(false);
        db.add(myBookings);
        done.add(db, BorderLayout.SOUTH);

        stateCards.setOpaque(false);
        stateCards.add(payCard, "pay");
        stateCards.add(done, "done");
        body.add(stateCards, BorderLayout.CENTER);
    }

    public void showBooking(String code, String expiresAt, String total, List<PaymentMethod> available) {
        booking.setText(code); expires.setText(expiresAt); amount.setText(total);
        methodsPanel.removeAll(); radios.clear(); methods.clear();
        ButtonGroup g = new ButtonGroup();
        for (PaymentMethod m : available) {
            JRadioButton r = new JRadioButton(m.displayName());
            r.setOpaque(false);
            g.add(r); radios.add(r); methods.add(m); methodsPanel.add(r);
        }
        if (radios.isEmpty()) methodsPanel.add(UiKit.muted("Δεν υπάρχει μέθοδος πληρωμής — προσθέστε από το Προφίλ."));
        else radios.get(0).setSelected(true);
        methodsPanel.revalidate();
        pay.setEnabled(true);
        states.show(stateCards, "pay");
        clearMessage();
    }

    public PaymentMethod selectedMethod() {
        for (int i = 0; i < radios.size(); i++) if (radios.get(i).isSelected()) return methods.get(i);
        return null;
    }

    /** Επιτυχία: εμφάνιση εισιτηρίων. */
    public void showTickets(String message, List<TicketRow> rows) {
        successText.setText(message);
        tickets.setItems(rows);
        states.show(stateCards, "done");
    }

    /** Αποτυχία: μένουμε στην οθόνη, το κουμπί γίνεται «Επανάληψη». */
    public void showFailure(String message) {
        showError("Η πληρωμή δεν επιβεβαιώθηκε: " + message + " — δεν εκδόθηκαν εισιτήρια.");
        pay.setText("Επανάληψη");
    }

    @Override public void reset() {
        showBooking(" ", "", "", List.of());
        tickets.setItems(List.of());
        resetPayButton();
    }
    public void resetPayButton() { pay.setText("Πληρωμή και έκδοση"); }
    public void onPay(ActionListener l) { pay.addActionListener(l); }
    public void onMyBookings(ActionListener l) { myBookings.addActionListener(l); }
}
