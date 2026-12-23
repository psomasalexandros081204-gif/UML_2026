package gr.tuc.tuclines.view;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.List;
import java.util.function.Consumer;

/** Το μενού κάθε storyboard («TUC LINES • Αρχική | Δρομολόγια | …») μαζί με ρολόι προσομοίωσης και χρήστη. */
public class NavBar extends JPanel {
    private final JPanel items = new JPanel();   // BoxLayout: τα στοιχεία δεν αναδιπλώνονται ποτέ
    private final JLabel clock = new JLabel();
    private final JLabel user = new JLabel();
    private final JButton step = UiKit.button("+1 ώρα");
    private final JButton logout = UiKit.button("Αποσύνδεση");
    private final JButton back = UiKit.button("← Πίσω");
    private Consumer<Screens> onNavigate = s -> { };
    private Screens active;

    public NavBar() {
        super(new BorderLayout());
        items.setLayout(new javax.swing.BoxLayout(items, javax.swing.BoxLayout.X_AXIS));
        setBackground(UiKit.NAVY);
        setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
        JLabel logo = new JLabel("TUC LINES");
        logo.setFont(UiKit.font(Font.BOLD, 18));
        logo.setForeground(Color.WHITE);
        logo.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 18));
        JPanel left = new JPanel(new BorderLayout());
        left.setOpaque(false);
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        brand.setOpaque(false);
        brand.add(logo);
        back.setToolTipText("Επιστροφή στην προηγούμενη οθόνη");
        back.setEnabled(false);
        brand.add(back);
        brand.add(javax.swing.Box.createHorizontalStrut(14));
        left.add(brand, BorderLayout.WEST);
        items.setOpaque(false);
        left.add(items, BorderLayout.CENTER);
        add(left, BorderLayout.CENTER);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        right.setOpaque(false);
        clock.setForeground(new Color(0xCFE8EC));
        clock.setFont(UiKit.font(Font.BOLD, 13));
        user.setForeground(Color.WHITE);
        step.setToolTipText("Ένα βήμα προσομοίωσης (μία ώρα)");
        right.add(clock);
        right.add(step);
        right.add(user);
        right.add(logout);
        add(right, BorderLayout.EAST);
    }

    public void setItems(List<Screens> screens) {
        items.removeAll();
        for (Screens s : screens) {
            JButton b = new JButton(s.label());
            b.setContentAreaFilled(false);
            b.setBorderPainted(false);
            b.setFocusPainted(false);
            b.setForeground(Color.WHITE);
            b.setFont(UiKit.font(Font.PLAIN, 13));
            b.putClientProperty("screen", s);
            b.addActionListener(e -> onNavigate.accept(s));
            items.add(b);
        }
        highlight(active);
        items.revalidate();
        items.repaint();
    }

    public void highlight(Screens s) {
        active = s;
        for (var c : items.getComponents()) {
            if (c instanceof JButton b) {
                boolean on = b.getClientProperty("screen") == s;
                                b.setForeground(on ? new Color(0x7FD6DE) : Color.WHITE);
            }
        }
    }

    /** Αριθμός δίπλα σε ένα στοιχείο του μενού, π.χ. «Ειδοποιήσεις (2)». */
    public void setBadge(Screens s, int count) {
        for (var c : items.getComponents())
            if (c instanceof JButton b && b.getClientProperty("screen") == s) b.setText(count > 0 ? s.label() + " (" + count + ")" : s.label());
    }

    public void setClock(String text) { clock.setText(text); }
    public void setClockTooltip(String text) { clock.setToolTipText(text); }
    public void setUser(String text) { user.setText(text); }
    public void setSessionVisible(boolean visible) {
        user.setVisible(visible); logout.setVisible(visible); step.setVisible(visible); items.setVisible(visible); back.setVisible(visible);
    }
    public void onNavigate(Consumer<Screens> c) { onNavigate = c; }
    public JButton stepButton() { return step; }
    public JButton logoutButton() { return logout; }
    public JButton backButton() { return back; }
    public void setBackEnabled(boolean enabled) { back.setEnabled(enabled); }
}
