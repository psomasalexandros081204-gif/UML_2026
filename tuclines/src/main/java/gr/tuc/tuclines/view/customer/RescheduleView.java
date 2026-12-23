package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.SpinnerDateModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.ActionListener;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/** Οθόνη 7.9 — Αλλαγή ημερομηνίας (UC-C09, ΚΠ-ΑΚΥ-3). */
public class RescheduleView extends Screen {
    /** Επιλογή νέου δρομολογίου. */
    public record Option(String sailingId, String text) { @Override public String toString() { return text; } }

    private final JLabel current = UiKit.strong(" "), difference = new JLabel("—");
    private final JSpinner date = new JSpinner(new SpinnerDateModel());
    private final JButton check = UiKit.button("Έλεγχος");
    private final JComboBox<Option> options = new JComboBox<>();
    private final JButton back = UiKit.button("Πίσω"), confirm = UiKit.primary("Επιβεβαίωση αλλαγής");

    public RescheduleView() {
        super("Αλλαγή ταξιδιού", "Οθόνη 9 · UC-C09 · ΚΠ-ΑΚΥ-3");
        date.setEditor(new JSpinner.DateEditor(date, "dd/MM/yyyy"));
        difference.setFont(UiKit.font(Font.BOLD, 16));
        JPanel dr = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        dr.setOpaque(false);
        dr.add(date); dr.add(javax.swing.Box.createHorizontalStrut(6)); dr.add(check);
        FormPanel f = new FormPanel().row("Τρέχον εισιτήριο", current).row("Νέα ημερομηνία", dr)
                .row("Διαθέσιμα δρομολόγια", options).row("Διαφορά ναύλου", difference);
        f.full(UiKit.muted("Χωρίς τέλος αλλαγής. Επιτρέπεται πριν ανοίξει το check-in, στην ίδια σύνδεση."));
        JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        b.setOpaque(false);
        b.add(back); b.add(confirm);
        f.full(b);
        JPanel card = UiKit.card(new JPanel(new BorderLayout()));
        card.add(f, BorderLayout.NORTH);
        body.add(card, BorderLayout.NORTH);
    }

    public void start(String currentText, LocalDate suggested) {
        current.setText(currentText);
        date.setValue(Date.from(suggested.atStartOfDay(ZoneId.systemDefault()).toInstant()));
        options.removeAllItems();
        difference.setText("—");
        confirm.setEnabled(false);
        clearMessage();
    }

    public LocalDate date() { return ((Date) date.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDate(); }
    public void showOptions(List<Option> list) { options.removeAllItems(); list.forEach(options::addItem); confirm.setEnabled(!list.isEmpty()); }
    public Option selected() { return (Option) options.getSelectedItem(); }
    public void showDifference(String text) { difference.setText(text); }
    @Override public void reset() {
        current.setText(" "); difference.setText("—"); options.removeAllItems(); confirm.setEnabled(false);
        super.reset();
    }
    public void done(String message) { showSuccess(message); confirm.setEnabled(false); }
    public void onCheck(ActionListener l) { check.addActionListener(l); }
    public void onOptionChanged(ActionListener l) { options.addActionListener(l); }
    public void onBack(ActionListener l) { back.addActionListener(l); }
    public void onConfirm(ActionListener l) { confirm.addActionListener(l); }
}
