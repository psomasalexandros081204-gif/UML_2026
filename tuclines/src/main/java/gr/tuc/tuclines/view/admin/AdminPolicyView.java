package gr.tuc.tuclines.view.admin;

import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.List;
import java.util.Map;

/** Διαχειριστής: ενεργές πολιτικές της εταιρείας (FR-19, Strategy). */
public class AdminPolicyView extends Screen {
    /** Επιλογή πολιτικής: κλειδί + περιγραφή. */
    public record Choice(String key, String name) { @Override public String toString() { return name; } }

    private final JComboBox<Choice> refund = new JComboBox<>(), weather = new JComboBox<>(), agency = new JComboBox<>();
    private final JLabel active = new JLabel();
    private final JButton apply = UiKit.primary("Εφαρμογή");

    public AdminPolicyView() {
        super("Πολιτικές", "Οθόνη Α2 · UC-A02 · FR-19, FR-11, FR-15");
        FormPanel f = new FormPanel().row("Επιστροφές σε ακύρωση πελάτη", refund).row("Απαγορευτικό απόπλου", weather)
                .row("Προτεραιότητα αιτημάτων πρακτορείων", agency);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        b.setOpaque(false);
        b.add(apply);
        f.full(b);
        f.full(UiKit.strong("Σε ισχύ"));
        f.full(active);
        JPanel card = UiKit.card(new JPanel(new BorderLayout()));
        card.add(f, BorderLayout.NORTH);
        body.add(card, BorderLayout.NORTH);
    }

    public void showChoices(Map<String, String> r, String rk, Map<String, String> w, String wk, Map<String, String> a, String ak) {
        fill(refund, r, rk); fill(weather, w, wk); fill(agency, a, ak);
    }

    private static void fill(JComboBox<Choice> box, Map<String, String> options, String selected) {
        box.removeAllItems();
        options.forEach((k, v) -> { Choice c = new Choice(k, v); box.addItem(c); if (k.equals(selected)) box.setSelectedItem(c); });
    }

    public void showActive(List<String> lines) { active.setText("<html>" + String.join("<br>", lines) + "</html>"); }
    public String refund() { return ((Choice) refund.getSelectedItem()).key(); }
    public String weather() { return ((Choice) weather.getSelectedItem()).key(); }
    public String agency() { return ((Choice) agency.getSelectedItem()).key(); }
    public void onApply(ActionListener l) { apply.addActionListener(l); }
}
