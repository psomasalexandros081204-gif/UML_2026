package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionListener;

/** Οθόνη 7.8 — Ακύρωση και επιστροφή (UC-C08, FR-11, FR-12, ΚΠ-ΑΚΥ-1/2/4). */
public class CancelView extends Screen {
    private final JLabel booking = UiKit.strong(" "), hours = new JLabel(), policy = new JLabel(), refund = new JLabel(), activePolicy = UiKit.muted(" ");
    private final JButton back = UiKit.button("Επιστροφή"), confirm = UiKit.primary("Επιβεβαίωση ακύρωσης");

    public CancelView() {
        super("Ακύρωση κράτησης", "Οθόνη 8 · UC-C08 · FR-11 · ΚΠ-ΑΚΥ-1, ΚΠ-ΑΚΥ-4");
        refund.setFont(UiKit.font(Font.BOLD, 18));
        refund.setForeground(UiKit.NAVY);
        policy.setText("<html>≥ 7 ημέρες: 100% &nbsp;|&nbsp; 24 ώρες – 7 ημέρες: 50% &nbsp;|&nbsp; &lt; 24 ώρες: 0%<br>"
                + "Καθυστέρηση δρομολογίου > 90′: 100% (ΚΠ-ΑΚΥ-4) &nbsp;|&nbsp; Ακύρωση δρομολογίου: 100% αυτόματα</html>");
        FormPanel f = new FormPanel().row("Επιλεγμένη κράτηση", booking).row("Χρόνος έως αναχώρηση", hours)
                .row("Πολιτική επιστροφής", policy).row("Ενεργή πολιτική", activePolicy).row("Εκτιμώμενη επιστροφή", refund);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        b.setOpaque(false);
        b.add(back); b.add(confirm);
        f.full(b);
        JPanel card = UiKit.card(new JPanel(new BorderLayout()));
        card.add(f, BorderLayout.NORTH);
        body.add(card, BorderLayout.NORTH);
    }

    public void showPreview(String bookingText, String hoursText, String activePolicyName, String refundText) {
        booking.setText(bookingText); hours.setText(hoursText); activePolicy.setText(activePolicyName); refund.setText(refundText);
        confirm.setEnabled(true);
        clearMessage();
    }

    @Override public void reset() {
        booking.setText(" "); hours.setText(""); policy.setText(""); refund.setText(""); activePolicy.setText(" ");
        super.reset();
    }
    public void done(String message) { showSuccess(message); confirm.setEnabled(false); }
    public void onBack(ActionListener l) { back.addActionListener(l); }
    public void onConfirm(ActionListener l) { confirm.addActionListener(l); }
}
