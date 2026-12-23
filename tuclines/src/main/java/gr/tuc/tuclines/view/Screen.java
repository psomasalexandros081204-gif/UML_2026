package gr.tuc.tuclines.view;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;

/**
 * Βάση κάθε οθόνης (View του MVC): τίτλος, αναφορά στο storyboard, περιεχόμενο και γραμμή μηνύματος.
 * Οι οθόνες ΔΕΝ καλούν services· εκθέτουν στοιχεία και μεθόδους εμφάνισης, και ο controller κάνει τα υπόλοιπα.
 */
public abstract class Screen extends JPanel {
    private final JLabel message = new JLabel(" ");
    protected final JPanel body = new JPanel(new BorderLayout(12, 12));

    protected Screen(String title, String reference) {
        super(new BorderLayout());
        setBackground(UiKit.BG);
        setBorder(BorderFactory.createEmptyBorder(18, 24, 12, 24));
        JPanel head = new JPanel();
        head.setOpaque(false);
        head.setLayout(new BoxLayout(head, BoxLayout.Y_AXIS));
        head.add(UiKit.title(title));
        if (reference != null) head.add(UiKit.muted(reference));
        head.add(Box.createVerticalStrut(10));
        add(head, BorderLayout.NORTH);
        body.setOpaque(false);
        add(body, BorderLayout.CENTER);
        message.setBorder(BorderFactory.createEmptyBorder(8, 2, 0, 2));
        message.setFont(UiKit.font(java.awt.Font.BOLD, 13));
        add(message, BorderLayout.SOUTH);
    }

    public void showError(String text) { setMessage(text, UiKit.ERROR); }
    public void showSuccess(String text) { setMessage(text, UiKit.SUCCESS); }
    public void showInfo(String text) { setMessage(text, UiKit.MUTED); }
    /**
     * Καθαρίζει ό,τι έδειχνε η οθόνη για τον προηγούμενο χρήστη· καλείται σε κάθε αποσύνδεση.
     * Οι οθόνες που κρατούν δεδομένα το επεκτείνουν.
     */
    public void reset() { clearMessage(); }
    public void clearMessage() { setMessage(" ", UiKit.MUTED); }

    private void setMessage(String text, Color c) {
        message.setForeground(c);
        message.setText(text == null || text.isBlank() ? " " : text);
    }
}
