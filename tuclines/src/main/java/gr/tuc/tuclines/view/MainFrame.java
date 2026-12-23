package gr.tuc.tuclines.view;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;

/** Το κύριο παράθυρο: μενού, οθόνες σε CardLayout, γραμμή κατάστασης. */
public class MainFrame extends JFrame implements Navigator {
    private final NavBar nav = new NavBar();
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JLabel statusBar = new JLabel(" ");
    private final Map<Screens, Runnable> onShow = new EnumMap<>(Screens.class);
    private final Timer clearStatus = new Timer(8000, e -> statusBar.setText(" "));
    private final Map<Screens, Runnable> backOverride = new EnumMap<>(Screens.class);
    private final Deque<Screens> history = new ArrayDeque<>();
    private Screens current;

    public MainFrame() {
        super("TUC Lines — Ακτοπλοϊκές κρατήσεις");
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 720));
        setSize(1280, 800);
        setLocationRelativeTo(null);
        add(nav, BorderLayout.NORTH);
        content.setBackground(UiKit.BG);
        add(content, BorderLayout.CENTER);
        statusBar.setBorder(BorderFactory.createEmptyBorder(4, 16, 4, 16));
        add(statusBar, BorderLayout.SOUTH);
        clearStatus.setRepeats(false);
        nav.backButton().addActionListener(e -> backPressed());
    }

    private final java.util.List<Screen> screens = new java.util.ArrayList<>();

    public void addScreen(Screens id, Screen screen) { content.add(screen, id.name()); screens.add(screen); }

    /** Αποσύνδεση: καμία οθόνη δεν κρατά δεδομένα του προηγούμενου χρήστη. */
    public void resetScreens() { screens.forEach(Screen::reset); }

    /** Τι κάνει ο controller κάθε φορά που εμφανίζεται μια οθόνη (π.χ. ανανέωση δεδομένων). */
    public void onShow(Screens id, Runnable r) { onShow.put(id, r); }

    /** Ειδική συμπεριφορά του «Πίσω» για μια οθόνη (π.χ. επιβεβαίωση πριν ακυρωθεί προσωρινή κράτηση). */
    public void onBack(Screens id, Runnable r) { backOverride.put(id, r); }

    @Override public void show(Screens screen) {
        if (current != null && current != screen && current != Screens.LOGIN) {
            history.remove(screen);   // χωρίς κύκλους: κάθε οθόνη μία φορά στο ιστορικό
            history.push(current);
            while (history.size() > 20) history.removeLast();
        }
        display(screen);
    }

    /** Ξαναδείχνει την τρέχουσα οθόνη με φρέσκα δεδομένα, χωρίς να αλλάξει το ιστορικό. */
    public void refresh() { if (current != null) display(current); }

    public Screens current() { return current; }

    @Override public Screens previous() { return history.peek(); }

    @Override public void back(Screens fallback) {
        Screens target = history.isEmpty() ? fallback : history.pop();
        if (target != null && target != current) display(target);
        else updateBack();
    }

    @Override public void clearHistory() { history.clear(); updateBack(); }

    /** Καθαρίζει τη γραμμή κατάστασης (π.χ. στην αποσύνδεση, ώστε ο επόμενος χρήστης να μη βλέπει μηνύματα του προηγούμενου). */
    public void clearStatus() { clearStatus.stop(); statusBar.setText(" "); }

    private void backPressed() {
        Runnable r = current == null ? null : backOverride.get(current);
        if (r != null) r.run(); else back(null);
    }

    private void display(Screens screen) {
        current = screen;
        Runnable r = onShow.get(screen);
        if (r != null) r.run();
        cards.show(content, screen.name());
        nav.highlight(screen);
        updateBack();
    }

    private void updateBack() { nav.setBackEnabled(!history.isEmpty()); }

    @Override public void status(String message, boolean error) {
        statusBar.setForeground(error ? UiKit.ERROR : UiKit.MUTED);
        statusBar.setText(message);
        clearStatus.restart();
    }

    public NavBar nav() { return nav; }
}
