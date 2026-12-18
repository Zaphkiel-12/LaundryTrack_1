package laundrytrack;

import java.awt.*;
import java.util.function.Consumer;
import javax.swing.*;
import laundrytrack.Model.User;

final class Dialogs {
    private Dialogs() {}

    private static void row(JPanel p, GridBagConstraints g, JComponent c, int top) {
        g.gridy++; g.insets = new Insets(top, 0, 0, 0); p.add(c, g);
    }
    private static JDialog shell(Window owner, String title, JPanel body) {
        JDialog d = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        d.setContentPane(body); d.pack(); d.setResizable(false); d.setLocationRelativeTo(owner); return d;
    }
    private static Ui.CssPanel card() { Ui.CssPanel p = Ui.panel(new GridBagLayout(), "card"); p.setOpaque(true); p.setBackground(Color.WHITE); return p; }
    private static GridBagConstraints grid() {
        GridBagConstraints g = new GridBagConstraints(); g.gridx = 0; g.gridy = -1; g.weightx = 1; g.fill = GridBagConstraints.HORIZONTAL; return g;
    }
    private static <T extends JComponent> T size(T c) { c.setPreferredSize(new Dimension(360, 40)); return c; }
    private static JTextArea error() { JTextArea t = Ui.text(" ", "error"); t.setRows(2); t.setColumns(28); return t; }

    static void login(Window owner, Consumer<User> onLogin) {
        Ui.CssPanel body = card(); GridBagConstraints g = grid();
        Ui.CssField email = size(new Ui.CssField("Email", "input"));
        Ui.CssPassword pw = size(new Ui.CssPassword("Password", "input"));
        JTextArea err = error();
        Ui.CssButton go = Ui.button("Log in", "btn"), reg = Ui.button("No account? Register", "btn", "link"), close = Ui.button("Close", "btn", "link");
        row(body, g, Ui.label("Log in", "h2"), 0); row(body, g, email, 14); row(body, g, pw, 10);
        row(body, g, Ui.showPassword(pw), 6); row(body, g, err, 4); row(body, g, go, 6);
        JPanel links = Ui.clear(new FlowLayout(FlowLayout.CENTER, 6, 0)); links.add(reg); links.add(close); row(body, g, links, 6);
        JDialog d = shell(owner, "Log in", body);
        go.addActionListener(e -> {
            try { User u = Api.login(email.getText(), new String(pw.getPassword())); d.dispose(); onLogin.accept(u); }
            catch (AppException ex) { err.setText(ex.getMessage()); }
        });
        reg.addActionListener(e -> { d.dispose(); register(owner, onLogin); });
        close.addActionListener(e -> d.dispose());
        d.getRootPane().setDefaultButton(go); d.setVisible(true);
    }

    static void register(Window owner, Consumer<User> onLogin) {
        JTextArea err = error();
        JDialog[] d = new JDialog[1];
        Ui.CssPanel body = registerForm(err, u -> { d[0].dispose(); onLogin.accept(u); },
            () -> { d[0].dispose(); login(owner, onLogin); }, () -> d[0].dispose());
        d[0] = shell(owner, "Register", body); d[0].setVisible(true);
    }

    static Ui.CssPanel registerForm(JTextArea err, Consumer<User> onDone, Runnable onLoginLink, Runnable onClose) {
        Ui.CssPanel body = card(); GridBagConstraints g = grid();
        Ui.CssField name = size(new Ui.CssField("Full name", "input")), mobile = size(new Ui.CssField("Mobile (09XXXXXXXXX)", "input")),
            address = size(new Ui.CssField("Address (optional)", "input")), email = size(new Ui.CssField("Email", "input"));
        Ui.CssPassword p1 = size(new Ui.CssPassword("Password (8 or more characters)", "input")), p2 = size(new Ui.CssPassword("Confirm password", "input"));
        // Data privacy consent (FR-01, NFR-07)
        JCheckBox consent = new JCheckBox("<html><div style='width:250px'>I agree that the shop may collect and use my name, contact details and orders "
            + "to process my laundry and text me about it (Data Privacy Act of 2012, RA 10173).</div></html>");
        consent.setOpaque(false); consent.setFont(Css.of("", "muted").font()); consent.setForeground(Css.of("", "muted").fg);
        consent.setFocusPainted(false); consent.setVerticalTextPosition(SwingConstants.TOP);
        Ui.CssButton go = Ui.button("Create account", "btn"), login = Ui.button("Have an account? Log in", "btn", "link"), close = Ui.button("Close", "btn", "link");
        row(body, g, Ui.label("Register", "h2"), 0);
        for (JComponent c : new JComponent[]{name, mobile, address, email, p1, p2}) row(body, g, c, c == name ? 14 : 8);
        row(body, g, Ui.showPassword(p1, p2), 6); row(body, g, consent, 6); row(body, g, err, 4); row(body, g, go, 6);
        JPanel links = Ui.clear(new FlowLayout(FlowLayout.CENTER, 6, 0)); links.add(login); links.add(close); row(body, g, links, 6);
        go.addActionListener(e -> {
            String a = new String(p1.getPassword()), b = new String(p2.getPassword());
            if (!a.equals(b)) { err.setText("Passwords do not match."); return; }
            try { onDone.accept(Api.register(name.getText(), mobile.getText(), address.getText(), email.getText(), a, consent.isSelected())); }
            catch (AppException ex) { err.setText(ex.getMessage()); }
        });
        login.addActionListener(e -> onLoginLink.run());
        close.addActionListener(e -> onClose.run());
        return body;
    }
}
