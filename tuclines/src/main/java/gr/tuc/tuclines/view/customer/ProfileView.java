package gr.tuc.tuclines.view.customer;

import gr.tuc.tuclines.model.BillingInfo;
import gr.tuc.tuclines.model.Customer;
import gr.tuc.tuclines.model.PaymentMethod;
import gr.tuc.tuclines.view.FormPanel;
import gr.tuc.tuclines.view.Screen;
import gr.tuc.tuclines.view.UiKit;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.util.List;

/** Οθόνη 7.2 — Προφίλ και τρόποι πληρωμής (UC-C02, FR-02). */
public class ProfileView extends Screen {
    public record CardInput(String holder, String number, String expiry) { }
    public record IrisInput(String mobile, String bank) { }

    private final JTextField fullName = new JTextField(24), email = new JTextField(24), phone = new JTextField(24);
    private final JTextField billName = new JTextField(24), address = new JTextField(24), city = new JTextField(24),
            postal = new JTextField(24), taxId = new JTextField(24);
    private final JTextField username = new JTextField(24);
    private final JPasswordField currentPw = new JPasswordField(24), newPw = new JPasswordField(24), confirmPw = new JPasswordField(24);
    private final DefaultListModel<PaymentMethod> methodsModel = new DefaultListModel<>();
    private final JList<PaymentMethod> methods = new JList<>(methodsModel);
    private final JButton addCard = UiKit.button("Προσθήκη κάρτας"), addIris = UiKit.button("Προσθήκη IRIS"),
            remove = UiKit.button("Αφαίρεση"), save = UiKit.primary("Αποθήκευση");

    public ProfileView() {
        super("Προφίλ πελάτη", "Οθόνη 2 · UC-C02 · FR-02");
        JPanel grid = new JPanel(new GridLayout(1, 2, 16, 0));
        grid.setOpaque(false);
        username.setEditable(false);
        FormPanel contact = new FormPanel().row("Όνομα χρήστη", username).row("Ονοματεπώνυμο", fullName).row("Email", email).row("Κινητό", phone);
        contact.full(UiKit.strong("Στοιχεία χρέωσης"));
        contact.row("Επωνυμία", billName).row("Διεύθυνση", address).row("Πόλη", city).row("Τ.Κ.", postal).row("ΑΦΜ", taxId);
        contact.full(UiKit.strong("Αλλαγή κωδικού πρόσβασης"));
        contact.full(UiKit.muted("Αφήστε τα πεδία κενά αν δεν αλλάζετε κωδικό· τουλάχιστον 6 χαρακτήρες."));
        contact.row("Τρέχων κωδικός", currentPw).row("Νέος κωδικός", newPw).row("Επιβεβαίωση", confirmPw).filler();
        grid.add(UiKit.card(wrap(contact)));

        JPanel pay = new JPanel(new BorderLayout(0, 8));
        pay.add(UiKit.strong("Μέθοδοι πληρωμής"), BorderLayout.NORTH);
        pay.add(new JScrollPane(methods), BorderLayout.CENTER);
        JPanel pb = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        pb.setOpaque(false);
        pb.add(addCard); pb.add(addIris); pb.add(remove);
        pay.add(pb, BorderLayout.SOUTH);
        grid.add(UiKit.card(pay));
        body.add(grid, BorderLayout.CENTER);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        south.setOpaque(false);
        south.add(save);
        body.add(south, BorderLayout.SOUTH);
    }

    private static JPanel wrap(JPanel p) { JPanel w = new JPanel(new BorderLayout()); w.setOpaque(false); w.add(p); return w; }

    public void showCustomer(Customer c) {
        username.setText(c.getUsername());
        fullName.setText(c.getFullName()); email.setText(c.getEmail()); phone.setText(c.getPhone());
        clearPasswords();
        BillingInfo b = c.getBilling();
        billName.setText(b == null ? "" : b.getName()); address.setText(b == null ? "" : b.getAddress());
        city.setText(b == null ? "" : b.getCity()); postal.setText(b == null ? "" : b.getPostalCode()); taxId.setText(b == null ? "" : b.getTaxId());
        showMethods(c.getPaymentMethods());
    }

    @Override public void reset() {
        for (javax.swing.JTextField f : new javax.swing.JTextField[] {username, fullName, email, phone, billName, address, city, postal, taxId}) f.setText("");
        clearPasswords();
        methodsModel.clear();
        super.reset();
    }
    public void showMethods(List<PaymentMethod> list) { methodsModel.clear(); list.forEach(methodsModel::addElement); }
    public String fullName() { return fullName.getText(); }
    public String currentPassword() { return new String(currentPw.getPassword()); }
    public String newPassword() { return new String(newPw.getPassword()); }
    public String confirmPassword() { return new String(confirmPw.getPassword()); }
    public boolean passwordEntered() { return newPw.getPassword().length > 0 || currentPw.getPassword().length > 0 || confirmPw.getPassword().length > 0; }
    public void clearPasswords() { currentPw.setText(""); newPw.setText(""); confirmPw.setText(""); }
    public String email() { return email.getText(); }
    public String phone() { return phone.getText(); }
    public BillingInfo billing() {
        return new BillingInfo(billName.getText().trim(), address.getText().trim(), city.getText().trim(), postal.getText().trim(), taxId.getText().trim());
    }
    public PaymentMethod selectedMethod() { return methods.getSelectedValue(); }
    public void onAddCard(ActionListener l) { addCard.addActionListener(l); }
    public void onAddIris(ActionListener l) { addIris.addActionListener(l); }
    public void onRemove(ActionListener l) { remove.addActionListener(l); }
    public void onSave(ActionListener l) { save.addActionListener(l); }

    public CardInput askCard() {
        JTextField holder = new JTextField(18), number = new JTextField(18), expiry = new JTextField(6);
        FormPanel f = new FormPanel().row("Κάτοχος", holder).row("Αριθμός κάρτας", number).row("Λήξη (ΜΜ/ΕΕ)", expiry)
                .full(UiKit.muted("Δοκιμαστικός αριθμός: 4111 1111 1111 1111"));
        if (JOptionPane.showConfirmDialog(this, f, "Νέα κάρτα · Οθόνη 2β", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return null;
        return new CardInput(holder.getText(), number.getText(), expiry.getText());
    }

    public IrisInput askIris() {
        JTextField mobile = new JTextField(12);
        JComboBox<String> bank = new JComboBox<>(new String[] {"Εθνική Τράπεζα", "Eurobank", "Τράπεζα Πειραιώς", "Alpha Bank", "Παγκρήτια Τράπεζα"});
        FormPanel f = new FormPanel().row("Κινητό", mobile).row("Τράπεζα", bank);
        if (JOptionPane.showConfirmDialog(this, f, "Νέα μέθοδος IRIS · Οθόνη 2β", JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.OK_OPTION) return null;
        return new IrisInput(mobile.getText(), (String) bank.getSelectedItem());
    }
}
