package laundrytrack;

import java.awt.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import laundrytrack.Model.*;

public final class Forms {
    private Forms() {}
    /** Use as a default value to get a password box. */
    static final Object PASSWORD = new Object();
    interface Submit { void run() throws AppException; }

    /** A dialog with OK and Cancel. When OK fails, the message is shown and the dialog stays open. */
    private static boolean dialog(Component parent, String title, JComponent content, Submit onOk) {
        Window w = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog d = new JDialog(w, title, Dialog.ModalityType.APPLICATION_MODAL);
        Ui.CssPanel body = Ui.panel(new BorderLayout(0, 14), "card"); body.setOpaque(true); body.setBackground(Color.WHITE);
        body.add(Ui.label(title, "h2"), BorderLayout.NORTH); body.add(content, BorderLayout.CENTER);
        JTextArea err = Ui.text(" ", "error"); err.setColumns(30);
        boolean[] done = new boolean[1];
        Ui.CssButton ok = Ui.button("OK", "btn"), cancel = Ui.button("Cancel", "btn", "ghost");
        ok.addActionListener(e -> {
            try { onOk.run(); done[0] = true; d.dispose(); }
            catch (AppException ex) { err.setText(ex.getMessage()); d.pack(); }
        });
        cancel.addActionListener(e -> d.dispose());
        JPanel buttons = Ui.clear(new FlowLayout(FlowLayout.RIGHT, 8, 0)); buttons.add(cancel); buttons.add(ok);
        JPanel south = Ui.clear(new BorderLayout(0, 8)); south.add(err, BorderLayout.NORTH); south.add(buttons, BorderLayout.SOUTH);
        body.add(south, BorderLayout.SOUTH);
        d.setContentPane(body); d.getRootPane().setDefaultButton(ok); d.pack(); d.setLocationRelativeTo(w); d.setVisible(true);
        return done[0];
    }

    /** spec is label, default, label, default... A String[] default makes a dropdown. Returns true when it was saved. */
    public static boolean ask(Component parent, String title, Consumer<Map<String, String>> onOk, Object... spec) {
        JPanel grid = Ui.clear(new GridBagLayout()); GridBagConstraints g = new GridBagConstraints();
        g.gridx = 0; g.fill = GridBagConstraints.HORIZONTAL; g.weightx = 1;
        Map<String, JComponent> inputs = new LinkedHashMap<>();
        for (int i = 0; i < spec.length; i += 2) {
            String label = (String) spec[i]; Object def = spec[i + 1];
            g.gridy = i; g.insets = new Insets(2, 0, 2, 0); grid.add(Ui.label(label, "muted"), g);
            JComponent in;
            if (def instanceof String[] opts) in = combo(opts);
            else if (def == PASSWORD) in = new Ui.CssPassword(null, "input");
            else { Ui.CssField f = new Ui.CssField(null, "input"); f.setText(String.valueOf(def)); in = f; }
            in.setPreferredSize(new Dimension(320, 38));
            g.gridy = i + 1; g.insets = new Insets(0, 0, 8, 0); grid.add(in, g);
            inputs.put(label, in);
        }
        return dialog(parent, title, grid, () -> {
            Map<String, String> out = new LinkedHashMap<>();
            inputs.forEach((k, c) -> out.put(k, c instanceof JComboBox<?> cb ? String.valueOf(cb.getSelectedItem())
                : c instanceof JPasswordField p ? new String(p.getPassword()) : ((JTextField) c).getText().trim()));
            onOk.accept(out);
        });
    }

    private static JComboBox<String> combo(String... opts) {
        JComboBox<String> cb = new JComboBox<>(opts); cb.setFont(Css.of("", "text").font()); return cb;
    }

    interface SaveOrder { void save(Integer customerId, Map<Integer, BigDecimal> qtys, String remarks); }

    /**
     * One dialog for a new order and for editing one: every service with its price, a quantity box and a live estimate.
     * customers is null when the customer is already known; old is null for a new order.
     */
    static boolean order(Component parent, String title, List<Customer> customers, List<Service> services, OrderDetail old, SaveOrder onSave) {
        Map<Integer, Item> had = new LinkedHashMap<>();
        if (old != null) for (Item i : old.items()) had.put(i.serviceId(), i);
        // Services already in the order keep their old price, also when the service was changed or deleted later (FR-10, FR-11).
        List<Service> rows = new ArrayList<>();
        for (Item i : had.values()) rows.add(new Service(i.serviceId(), i.name(), i.unit(), i.price()));
        for (Service s : services) if (!had.containsKey(s.id())) rows.add(s);

        JPanel content = Ui.clear(new BorderLayout(0, 12));
        JComboBox<String> who = customers == null ? null : combo(customers.stream().map(c -> c.name() + "  (" + c.mobile() + ")").toArray(String[]::new));
        if (who != null) {
            JPanel p = Ui.clear(new BorderLayout(0, 4)); p.add(Ui.label("Customer", "muted"), BorderLayout.NORTH); p.add(who); content.add(p, BorderLayout.NORTH);
        }

        JPanel grid = new JPanel(new GridBagLayout()); grid.setBackground(Color.WHITE); grid.setBorder(new EmptyBorder(4, 4, 4, 14));
        GridBagConstraints g = new GridBagConstraints(); g.anchor = GridBagConstraints.WEST; g.insets = new Insets(4, 0, 4, 16);
        String[] heads = {"Service", "Price", "Quantity", "Estimate"};
        for (int c = 0; c < heads.length; c++) { g.gridx = c; g.gridy = 0; grid.add(Ui.label(heads[c], "muted"), g); }
        Map<Service, Ui.CssField> qty = new LinkedHashMap<>(); Map<Service, JLabel> sums = new LinkedHashMap<>();
        JLabel total = Ui.label("", "h3");
        Runnable recount = () -> {
            BigDecimal t = BigDecimal.ZERO;
            for (Service s : rows) {
                BigDecimal q; try { q = new BigDecimal(qty.get(s).getText().trim()); } catch (NumberFormatException e) { q = BigDecimal.ZERO; }
                BigDecimal line = q.signum() > 0 ? q.multiply(s.price()).setScale(2, java.math.RoundingMode.HALF_UP) : BigDecimal.ZERO;
                sums.get(s).setText(line.signum() == 0 ? "-" : Model.peso(line)); t = t.add(line);
            }
            total.setText("Estimated total: " + Model.peso(t));
        };
        for (int r = 0; r < rows.size(); r++) {
            Service s = rows.get(r); Item i = had.get(s.id());
            Ui.CssField f = new Ui.CssField("0", "input"); f.setPreferredSize(new Dimension(90, 34)); f.setText(i == null ? "" : Model.n(i.qty()));
            JLabel sum = Ui.label("-", "chip"); sum.setPreferredSize(new Dimension(100, 20));
            qty.put(s, f); sums.put(s, sum); g.gridy = r + 1;
            g.gridx = 0; grid.add(Ui.label(s.name(), "chip"), g); g.gridx = 1; grid.add(Ui.label(Model.peso(s.price()) + " per " + s.unit(), "chip"), g);
            g.gridx = 2; grid.add(f, g); g.gridx = 3; grid.add(sum, g);
            onChange(f, recount);
        }
        recount.run();
        JScrollPane scroll = new JScrollPane(grid); scroll.setBorder(BorderFactory.createLineBorder(Css.of("", "tbl-edge").border));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        Dimension size = grid.getPreferredSize(); scroll.setPreferredSize(new Dimension(size.width + 24, Math.min(size.height + 6, 320)));
        content.add(scroll, BorderLayout.CENTER);

        Ui.CssField remarks = new Ui.CssField("Remarks (optional), for example: no bleach", "input"); remarks.setPreferredSize(new Dimension(320, 38));
        if (old != null) remarks.setText(old.remarks());
        JPanel south = Ui.clear(new BorderLayout(0, 10)); south.add(remarks, BorderLayout.NORTH); south.add(total, BorderLayout.SOUTH);
        content.add(south, BorderLayout.SOUTH);

        return dialog(parent, title, content, () -> {
            Map<Integer, BigDecimal> out = new LinkedHashMap<>();
            for (Service s : rows) {
                String t = qty.get(s).getText().trim();
                if (t.isEmpty() || t.equals("0")) continue;
                out.put(s.id(), Api.positive(t, "Quantity of " + s.name() + " must be a number above 0."));
            }
            onSave.save(who == null ? null : customers.get(who.getSelectedIndex()).id(), out, remarks.getText());
        });
    }

    static void onChange(JTextField f, Runnable r) {
        f.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { r.run(); }
            public void removeUpdate(DocumentEvent e) { r.run(); }
            public void changedUpdate(DocumentEvent e) { r.run(); }
        });
    }
}
