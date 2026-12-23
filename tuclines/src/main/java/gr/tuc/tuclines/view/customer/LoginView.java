package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.event.ActionListener;

/** Οθόνη 7.1 — Σύνδεση (UC-C01, FR-01). Και ο διαχειριστής συνδέεται από εδώ. */
public class LoginView extends Screen {
    /** Στοιχεία νέου λογαριασμού από τον διάλογο εγγραφής. */
    public record Registration(String username, String password, String fullName, String email, String phone) { }

    private final JTextField username = new JTextField(22);
    private final JPasswordField password = new JPasswordField(22);
    private final JButton login = UiKit.primary("Σύνδεση");
    private final JButton register = UiKit.button("Δημιουργία λογαριασμού");

    public LoginView() {
        super("TUC Lines — Σύνδεση", "Οθόνη 1 · UC-C01, UC-V01 · FR-01");
        JPanel card = UiKit.card(new JPanel());
        FormPanel form = new FormPanel()
                .row("Email / Όνομα χρήστη", username)
                .row("Κωδικός πρόσβασης", password);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.setOpaque(false);
        buttons.add(login);
        buttons.add(javax.swing.Box.createHorizontalStrut(10));
        buttons.add(register);
        form.full(buttons);
        form.full(UiKit.muted("Επίδειξη: πελάτες maria, giorgos, eleni, nikos, katerina, dimitris / demo123 · διαχειριστής admin / admin123"));
        card.add(form);
        JPanel center = new JPanel(new GridBagLayout());
        center.setOpaque(false);
        center.add(card);
        body.add(center);
        password.addActionListener(e -> login.doClick());
    }

    public String username() { return username.getText().trim(); }
    public String password() { return new String(password.getPassword()); }
    public void clearPassword() { password.setText(""); }
    @Override public void reset() { username.setText(""); password.setText(""); clearMessage(); }
    public void onLogin(ActionListener l) { login.addActionListener(l); }
    public void onRegister(ActionListener l) { register.addActionListener(l); }

    /** Διάλογος εγγραφής· null αν ο χρήστης τον έκλεισε. */
    public Registration askRegistration() {
        JTextField user = new JTextField(18), name = new JTextField(18), email = new JTextField(18), phone = new JTextField(18);
        JPasswordField pass = new JPasswordField(18);
        FormPanel f = new FormPanel().row("Όνομα χρήστη", user).row("Κωδικός (≥ 6)", pass).row("Ονοματεπώνυμο", name)
                .row("Email", email).row("Κινητό", phone);
        int r = JOptionPane.showConfirmDialog(this, f, "Νέος λογαριασμός · Οθόνη 11", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (r != JOptionPane.OK_OPTION) return null;
        return new Registration(user.getText().trim(), new String(pass.getPassword()), name.getText().trim(),
                email.getText().trim(), phone.getText().trim());
    }
}
