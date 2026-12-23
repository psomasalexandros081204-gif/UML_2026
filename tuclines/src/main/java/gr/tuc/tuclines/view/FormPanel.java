package gr.tuc.tuclines.view;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/** Φόρμα δύο στηλών «ετικέτα — πεδίο», όπως στα storyboards. */
public class FormPanel extends JPanel {
    private int row;

    public FormPanel() {
        super(new GridBagLayout());
        setOpaque(false);
    }

    public FormPanel row(String label, JComponent field) {
        GridBagConstraints l = new GridBagConstraints();
        l.gridx = 0; l.gridy = row; l.anchor = GridBagConstraints.LINE_START; l.insets = new Insets(5, 0, 5, 16);
        JLabel lab = new JLabel(label);
        lab.setForeground(UiKit.MUTED);
        add(lab, l);
        GridBagConstraints f = new GridBagConstraints();
        f.gridx = 1; f.gridy = row; f.weightx = 1; f.fill = GridBagConstraints.HORIZONTAL; f.insets = new Insets(5, 0, 5, 0);
        add(field, f);
        row++;
        return this;
    }

    /** Γραμμή που καταλαμβάνει και τις δύο στήλες (π.χ. κουμπιά). */
    public FormPanel full(JComponent c) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.gridy = row++; g.gridwidth = 2; g.anchor = GridBagConstraints.LINE_START; g.insets = new Insets(10, 0, 4, 0);
        add(c, g);
        return this;
    }

    /** Σπρώχνει τα πεδία προς τα πάνω. */
    public FormPanel filler() {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.gridy = row++; g.weighty = 1; g.gridwidth = 2;
        add(new JLabel(), g);
        return this;
    }
}
