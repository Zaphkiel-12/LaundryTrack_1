package laundrytrack;

import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.*;
import javax.swing.text.JTextComponent;
import laundrytrack.Css.Style;

public final class Ui {
    private Ui() {}

    /** Segoe UI has no check marks, stars or triangles, so text with those uses Segoe UI Symbol. */
    static Font fit(Font f, String text) {
        return text == null || f.canDisplayUpTo(text) < 0 ? f : new Font("Segoe UI Symbol", f.getStyle(), f.getSize());
    }

    static void box(Graphics g, int w, int h, Style s) {
        if (s.bg == null && s.borderW == 0) return;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int a = s.radius * 2;
        if (s.bg != null && s.bg.getAlpha() > 0) { g2.setColor(s.bg); g2.fillRoundRect(0, 0, w, h, a, a); }
        if (s.borderW > 0 && s.border != null) {
            g2.setColor(s.border); g2.setStroke(new BasicStroke(s.borderW));
            int o = s.borderW / 2;
            g2.drawRoundRect(o, o, w - 1 - 2 * o, h - 1 - 2 * o, a, a);
        }
        g2.dispose();
    }

    public static class CssPanel extends JPanel {
        String[] cls;
        CssPanel(LayoutManager l, String... cls) { super(l); setCss(cls); }
        public void setCss(String... c) { cls = c; Style s = Css.of("", c); setOpaque(false); setBorder(s.padding()); repaint(); }
        @Override protected void paintComponent(Graphics g) { box(g, getWidth(), getHeight(), Css.of("", cls)); super.paintComponent(g); }
    }
    public static CssPanel panel(LayoutManager l, String... cls) { return new CssPanel(l, cls); }
    public static JPanel clear(LayoutManager l) { JPanel p = new JPanel(l); p.setOpaque(false); return p; }

    public static class CssButton extends JButton {
        String[] cls; boolean hover;
        CssButton(String text, String... cls) {
            super(text);
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            this.cls = cls; apply();
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; apply(); repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; apply(); repaint(); }
            });
        }
        public void setCss(String... c) { cls = c; apply(); repaint(); }
        void apply() { Style s = Css.of(hover ? "hover" : "", cls); setForeground(s.fg); setFont(fit(s.font(), getText())); setBorder(s.padding()); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g; g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            box(g, getWidth(), getHeight(), Css.of(hover ? "hover" : "", cls)); super.paintComponent(g);
        }
    }
    public static CssButton button(String text, String... cls) { CssButton b = new CssButton(text, cls); return b; }

    static void paintField(JTextComponent c, Graphics g, String hint, String[] cls) {
        Graphics2D g2 = (Graphics2D) g; g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        box(g, c.getWidth(), c.getHeight(), Css.of(c.hasFocus() ? "focus" : "", cls));
    }
    static void paintHint(JTextComponent c, Graphics g, String hint) {
        if (hint == null || !c.getText().isEmpty()) return;
        Style h = Css.of("", "hint");
        g.setColor(h.fg); g.setFont(c.getFont());
        FontMetrics fm = g.getFontMetrics(); Insets in = c.getInsets();
        g.drawString(hint, in.left, (c.getHeight() + fm.getAscent() - fm.getDescent()) / 2);
    }
    static void setup(JTextComponent c, String[] cls) {
        Style s = Css.of("", cls); c.setOpaque(false); c.setFont(s.font()); c.setForeground(s.fg); c.setCaretColor(s.fg);
        c.setBorder(BorderFactory.createEmptyBorder(s.pt + 2, s.pl + 2, s.pb + 2, s.pr + 2));
        c.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) { c.repaint(); }
            @Override public void focusLost(java.awt.event.FocusEvent e) { c.repaint(); }
        });
    }
    public static class CssField extends JTextField {
        final String hint; final String[] cls;
        CssField(String hint, String... cls) { this.hint = hint; this.cls = cls; setup(this, cls); }
        @Override protected void paintComponent(Graphics g) { paintField(this, g, hint, cls); super.paintComponent(g); paintHint(this, g, hint); }
    }
    public static class CssPassword extends JPasswordField {
        final String hint; final String[] cls;
        CssPassword(String hint, String... cls) { this.hint = hint; this.cls = cls; setup(this, cls); }
        @Override protected void paintComponent(Graphics g) { paintField(this, g, hint, cls); super.paintComponent(g); paintHint(this, g, hint); }
    }
    public static CssField field(String hint) { return new CssField(hint, "input"); }
    public static CssPassword password(String hint) { return new CssPassword(hint, "input"); }
    public static JCheckBox showPassword(JPasswordField... fields) {
        JCheckBox cb = new JCheckBox("Show password"); Style s = Css.of("", "muted");
        cb.setOpaque(false); cb.setFont(s.font()); cb.setForeground(s.fg); cb.setFocusPainted(false);
        cb.addActionListener(e -> { for (JPasswordField f : fields) f.setEchoChar(cb.isSelected() ? (char) 0 : '\u2022'); });
        return cb;
    }

    public static JLabel label(String text, String... cls) {
        JLabel l = new JLabel(text); Style s = Css.of("", cls);
        l.setForeground(s.fg); l.setFont(fit(s.font(), text)); l.setBorder(s.padding()); return l;
    }
    /** A status shown as a colored label (SRS 7.1). */
    public static JLabel pill(String status) {
        JLabel l = new JLabel(status) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g; g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                FontMetrics fm = g.getFontMetrics(getFont()); int h = fm.getHeight() + 6, left = getInsets().left - 10;
                Graphics at = g.create(left, (getHeight() - h) / 2, fm.stringWidth(getText()) + 20, h);
                box(at, fm.stringWidth(getText()) + 20, h, Css.of("", "pill", statusClass(getText()))); at.dispose();
                super.paintComponent(g);
            }
        };
        Style s = Css.of("", "pill", statusClass(status));
        l.setForeground(s.fg); l.setFont(s.font()); l.setBorder(BorderFactory.createEmptyBorder(3, 10, 3, 10)); return l;
    }
    
    public static JTextArea text(String text, String... cls) {
        JTextArea t = new JTextArea(text); Style s = Css.of("", cls);
        t.setEditable(false); t.setFocusable(false); t.setOpaque(false); t.setLineWrap(true); t.setWrapStyleWord(true);
        t.setFont(s.font()); t.setForeground(s.fg); t.setBorder(null); return t;
    }

    public static void error(Component p, String msg) { JOptionPane.showMessageDialog(p, msg, "LaundryTrack", JOptionPane.ERROR_MESSAGE); }
    public static void info(Component p, String msg) { JOptionPane.showMessageDialog(p, msg, "LaundryTrack", JOptionPane.INFORMATION_MESSAGE); }
    public static boolean yes(Component p, String msg) { return JOptionPane.showConfirmDialog(p, msg, "LaundryTrack", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION; }
 
    public static void show(Component parent, String title, List<String> lines) {
        Window w = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog d = new JDialog(w, title, Dialog.ModalityType.APPLICATION_MODAL);
        CssPanel body = panel(new BorderLayout(0, 12), "card"); body.setOpaque(true); body.setBackground(Color.WHITE);
        body.add(label(title, "h2"), BorderLayout.NORTH);
        JPanel list = clear(new GridLayout(0, 1, 0, 4));
        for (String l : lines) list.add(label(l, "chip"));
        list.setBorder(new EmptyBorder(0, 0, 0, 16));
        JScrollPane sp = new JScrollPane(list); sp.setBorder(null); sp.getViewport().setBackground(Color.WHITE); sp.getVerticalScrollBar().setUnitIncrement(16);
        Dimension size = list.getPreferredSize(); sp.setPreferredSize(new Dimension(Math.min(size.width + 24, 900), Math.min(size.height + 4, 460)));
        body.add(sp, BorderLayout.CENTER);
        CssButton close = button("Close", "btn"); close.addActionListener(e -> d.dispose());
        JPanel south = clear(new FlowLayout(FlowLayout.RIGHT, 0, 0)); south.add(close); body.add(south, BorderLayout.SOUTH);
        d.setContentPane(body); d.getRootPane().setDefaultButton(close); d.pack();
        d.setMinimumSize(new Dimension(340, 160)); d.setLocationRelativeTo(w); d.setVisible(true);
    }

    public static JScrollPane table(JTable t, int progressColumn) {
        Style th = Css.of("", "th"), td = Css.of("", "td"), alt = Css.of("", "td", "td-alt"), sel = Css.of("", "sel");
        t.setRowHeight(36); t.setShowGrid(false); t.setIntercellSpacing(new Dimension(0, 0)); t.setFillsViewportHeight(true);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); t.setFont(td.font());
        JTableHeader h = t.getTableHeader(); h.setReorderingAllowed(false); h.setPreferredSize(new Dimension(100, 38));
        h.setDefaultRenderer((tb, v, s, f, r, c) -> {
            JLabel l = new JLabel(String.valueOf(v)); l.setOpaque(true); l.setBackground(th.bg); l.setForeground(th.fg);
            l.setFont(th.font()); l.setBorder(th.padding()); return l;
        });
        DefaultTableCellRenderer base = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable tb, Object v, boolean s, boolean f, int r, int c) {
                super.getTableCellRendererComponent(tb, v, false, false, r, c);
                String text = String.valueOf(v); Color back = s ? sel.bg : (r % 2 == 0 ? td.bg : alt.bg);
                if (statusClass(text) != null) {
                    JLabel p = pill(text); p.setBorder(BorderFactory.createEmptyBorder(0, td.pl + 10, 0, 10));
                    JPanel cell = new JPanel(new BorderLayout()); cell.setBackground(back); cell.add(p); return cell;
                }
                setOpaque(true); setBorder(td.padding()); setFont(td.font()); setBackground(back); setForeground(td.fg);
                setToolTipText(text);
                return this;
            }
        };
        t.setDefaultRenderer(Object.class, base);
        if (progressColumn >= 0) t.getColumnModel().getColumn(progressColumn).setCellRenderer((tb, v, s, f, r, c) -> {
            int pct = v instanceof Integer ? (Integer) v : 0; Style bar = Css.of("", "bar"), fill = Css.of("", "bar-fill");
            boolean even = r % 2 == 0, selected = s;
            JPanel p = new JPanel(null) {
                @Override protected void paintComponent(Graphics g) {
                    g.setColor(selected ? sel.bg : (even ? td.bg : alt.bg)); g.fillRect(0, 0, getWidth(), getHeight());
                    Graphics2D g2 = (Graphics2D) g; g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                    int w = Math.min(getWidth() - 24, 160), y = getHeight() / 2 - 4;
                    g2.setColor(bar.bg); g2.fillRoundRect(12, y, w, 8, 8, 8);
                    g2.setColor(fill.bg); g2.fillRoundRect(12, y, Math.max(0, w * pct / 100), 8, 8, 8);
                }
            };
            return p;
        });
        JScrollPane sp = new JScrollPane(t); sp.setColumnHeaderView(t.getTableHeader()); sp.getViewport().setBackground(Color.WHITE);
        Style edge = Css.of("", "tbl-edge"); sp.setBorder(BorderFactory.createLineBorder(edge.border));
        return sp;
    }
    /** The color of each status in SRS 7.1, or null when the text is not a status. */
    static String statusClass(String s) {
        return switch (s) {
            case "Received", "Washing" -> "st-blue";
            case "Drying" -> "st-yellow";
            case "Folding" -> "st-purple";
            case "Ready for Pickup", "Completed", "Paid", "Good", "Active" -> "st-green";
            case "Cancelled", "Unpaid", "Receipt voided", "Low Stock", "Inactive" -> "st-red";
            default -> null;
        };
    }
}
