package laundrytrack;

import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.*;

public final class Forms {
    private Forms() {}

    public static Map<String, String> ask(Component parent, String title, Object... spec) {
        Window w = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog d = new JDialog(w, title, Dialog.ModalityType.APPLICATION_MODAL);
        Ui.CssPanel body = Ui.panel(new BorderLayout(0, 14), "card"); body.setOpaque(true); body.setBackground(Color.WHITE);
        body.add(Ui.label(title, "h2"), BorderLayout.NORTH);
        JPanel grid = Ui.clear(new GridBagLayout()); GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.fill = GridBagConstraints.HORIZONTAL; g.weightx = 1; g.insets = new Insets(2, 0, 2, 0);
        Map<String, JComponent> inputs = new LinkedHashMap<>();
        for (int i = 0; i < spec.length; i += 2) {
            String label = (String) spec[i]; Object def = spec[i + 1];
            g.gridy = i; grid.add(Ui.label(label, "muted"), g);
            JComponent in;
            if (def instanceof String[] opts) { JComboBox<String> cb = new JComboBox<>(opts); cb.setFont(Css.of("", "text").font()); in = cb; }
            else { Ui.CssField f = new Ui.CssField(null, "input"); f.setText(String.valueOf(def)); in = f; }
            in.setPreferredSize(new Dimension(320, 38));
            g.gridy = i + 1; g.insets = new Insets(0, 0, 8, 0); grid.add(in, g); g.insets = new Insets(2, 0, 2, 0);
            inputs.put(label, in);
        }
        body.add(grid, BorderLayout.CENTER);
        Map<String, String>[] result = new Map[1];
        Ui.CssButton ok = Ui.button("OK", "btn"), cancel = Ui.button("Cancel", "btn", "ghost");
        ok.addActionListener(e -> {
            Map<String, String> out = new LinkedHashMap<>();
            inputs.forEach((k, c) -> out.put(k, c instanceof JComboBox<?> cb ? String.valueOf(cb.getSelectedItem()) : ((JTextField) c).getText().trim()));
            result[0] = out; d.dispose();
        });
        cancel.addActionListener(e -> d.dispose());
        JPanel south = Ui.clear(new FlowLayout(FlowLayout.RIGHT, 8, 0)); south.add(cancel); south.add(ok);
        body.add(south, BorderLayout.SOUTH);
        d.setContentPane(body); d.getRootPane().setDefaultButton(ok); d.pack(); d.setLocationRelativeTo(w); d.setVisible(true);
        return result[0];
    }
}
