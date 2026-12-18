package laundrytrack;

import java.awt.*;
import java.awt.print.PrinterException;
import javax.swing.*;
import laundrytrack.Model.*;

/** The printable receipt (FR-25). */
final class ReceiptDialog {
    private ReceiptDialog() {}
    private static final int W = 44;

    static String text(Receipt r) {
        StringBuilder s = new StringBuilder();
        s.append(center("LaundryTrack")).append(center("OFFICIAL RECEIPT")).append(line());
        s.append(pair("Receipt no.", r.no())).append(pair("Order no.", r.orderNo())).append(pair("Date", r.date())).append(pair("Customer", r.customer())).append(line());
        for (Item i : r.items()) {
            s.append(i.name()).append('\n');
            s.append(pair("  " + Model.n(i.qty()) + " " + i.unit() + " x " + Model.money(i.price()), Model.money(i.subtotal())));
        }
        s.append(line()).append(pair("TOTAL (PHP)", Model.money(r.total()))).append(pair("Amount paid (PHP)", Model.money(r.paid())));
        s.append(pair("Method", r.method().substring(0, 1).toUpperCase() + r.method().substring(1))).append(line()).append(center("Thank you!"));
        return s.toString();
    }
    private static String center(String t) { return " ".repeat((W - t.length()) / 2) + t + "\n"; }
    private static String line() { return "-".repeat(W) + "\n"; }
    private static String pair(String a, String b) { return a + " ".repeat(Math.max(1, W - a.length() - b.length())) + b + "\n"; }

    static void show(Component parent, int paymentId) {
        Receipt r = Api.receipt(paymentId);
        Window w = SwingUtilities.getWindowAncestor(parent);
        JDialog d = new JDialog(w, "Receipt " + r.no(), Dialog.ModalityType.APPLICATION_MODAL);
        JTextArea paper = new JTextArea(text(r)); paper.setEditable(false); paper.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        paper.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        Ui.CssPanel body = Ui.panel(new BorderLayout(0, 12), "card"); body.setOpaque(true); body.setBackground(Color.WHITE);
        JScrollPane sp = new JScrollPane(paper); sp.setBorder(BorderFactory.createLineBorder(Css.of("", "tbl-edge").border)); body.add(sp, BorderLayout.CENTER);
        Ui.CssButton print = Ui.button("Print", "btn"), close = Ui.button("Close", "btn", "ghost");
        print.addActionListener(e -> {
            try { paper.print(); } catch (PrinterException ex) { Ui.error(d, "Could not print: " + ex.getMessage()); }
        });
        close.addActionListener(e -> d.dispose());
        JPanel south = Ui.clear(new FlowLayout(FlowLayout.RIGHT, 8, 0)); south.add(close); south.add(print); body.add(south, BorderLayout.SOUTH);
        d.setContentPane(body); d.pack(); d.setSize(d.getWidth() + 20, Math.min(d.getHeight(), 640)); d.setLocationRelativeTo(w); d.setVisible(true);
    }
}
