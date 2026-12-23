package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Οθόνη 7.7 — Check-in (UC-C07, FR-09). Ανοίγει 2 ώρες και κλείνει 1 ώρα πριν την αναχώρηση. */
public class CheckInView extends Screen {
    private final JTextField code = new JTextField(14);
    private final JButton find = UiKit.button("Αναζήτηση");
    private final JLabel sailing = new JLabel("—"), state = UiKit.strong("—");
    private final JPanel passengersPanel = new JPanel();
    private final Map<String, JCheckBox> boxes = new LinkedHashMap<>();
    private final JButton complete = UiKit.primary("Ολοκλήρωση check-in");
    private final JButton back = UiKit.button("Πίσω");

    public CheckInView() {
        super("Check-in ταξιδιού", "Οθόνη 7 · UC-C07 · FR-09 · §2.9");
        passengersPanel.setOpaque(false);
        passengersPanel.setLayout(new BoxLayout(passengersPanel, BoxLayout.Y_AXIS));
        JPanel codeRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        codeRow.setOpaque(false);
        codeRow.add(code); codeRow.add(javax.swing.Box.createHorizontalStrut(6)); codeRow.add(find);
        FormPanel f = new FormPanel().row("Κωδικός κράτησης", codeRow).row("Δρομολόγιο", sailing).row("Επιβάτες", passengersPanel)
                .row("Κατάσταση", state);
        JPanel b = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        b.setOpaque(false);
        b.add(back); b.add(complete);
        f.full(b);
        JPanel card = UiKit.card(new JPanel(new BorderLayout()));
        card.add(f, BorderLayout.NORTH);
        body.add(card, BorderLayout.NORTH);
        code.addActionListener(e -> find.doClick());
    }

    public String code() { return code.getText().trim().toUpperCase(); }
    public void setCode(String c) { code.setText(c); }

    /** @param passengers id → (όνομα, ήδη check-in) */
    public void showBooking(String sailingText, boolean open, String stateText, Map<String, Map.Entry<String, Boolean>> passengers) {
        sailing.setText(sailingText);
        state.setText(stateText);
        state.setForeground(open ? UiKit.SUCCESS : UiKit.ERROR);
        passengersPanel.removeAll(); boxes.clear();
        passengers.forEach((id, e) -> {
            JCheckBox cb = new JCheckBox(e.getKey() + (e.getValue() ? " — έχει κάνει check-in" : ""), e.getValue());
            cb.setOpaque(false);
            cb.setEnabled(open && !e.getValue());
            boxes.put(id, cb);
            passengersPanel.add(cb);
        });
        complete.setEnabled(open);
        passengersPanel.revalidate();
        passengersPanel.repaint();
    }

    @Override public void reset() { code.setText(""); clear(); }
    public void clear() { sailing.setText("—"); state.setText("—"); state.setForeground(UiKit.MUTED); passengersPanel.removeAll(); boxes.clear(); complete.setEnabled(false); clearMessage(); }

    public List<String> selectedPassengers() {
        List<String> out = new ArrayList<>();
        boxes.forEach((id, cb) -> { if (cb.isSelected() && cb.isEnabled()) out.add(id); });
        return out;
    }

    public void onFind(ActionListener l) { find.addActionListener(l); }
    public void onComplete(ActionListener l) { complete.addActionListener(l); }
    public void onBack(ActionListener l) { back.addActionListener(l); }
}
