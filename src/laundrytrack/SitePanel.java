package laundrytrack;

import java.awt.*;
import java.awt.geom.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import laundrytrack.Model.User;

public class SitePanel extends Ui.CssPanel {
    private final CardLayout cards = new CardLayout();
    private final JPanel stage = Ui.clear(cards);
    private final List<Ui.CssButton> navs = new ArrayList<>();
    private static final String[][] PANELS = {{"home", "Home"}, {"services", "Services"}, {"how", "How it works"}, {"contact", "Contact"}};

    public SitePanel(Window owner, Consumer<User> onLogin) {
        super(new BorderLayout(), "page");
      
        Ui.CssPanel strip = Ui.panel(new FlowLayout(FlowLayout.CENTER, 40, 0), "strip");
        for (String t : new String[]{"\u2713 Track your order online", "\u2713 Pay in cash at the shop", "\u2713 Careful, hygienic cleaning"}) strip.add(Ui.label(t, "strip-t"));
        Ui.CssPanel header = Ui.panel(new BorderLayout(), "header");
        header.add(Ui.label("LaundryTrack", "logo"), BorderLayout.WEST);
        JPanel nav = Ui.clear(new FlowLayout(FlowLayout.CENTER, 6, 0));
        for (String[] p : PANELS) {
            Ui.CssButton b = Ui.button(p[1], "nav"); b.addActionListener(e -> go(p[0])); navs.add(b); nav.add(b);
        }
        header.add(nav, BorderLayout.CENTER);
        JPanel auth = Ui.clear(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        Ui.CssButton login = Ui.button("Log in", "btn", "ghost"), reg = Ui.button("Register", "btn");
        login.addActionListener(e -> Dialogs.login(owner, onLogin)); reg.addActionListener(e -> Dialogs.register(owner, onLogin));
        auth.add(login); auth.add(reg); header.add(auth, BorderLayout.EAST);
        JPanel north = Ui.clear(new BorderLayout()); north.add(strip, BorderLayout.NORTH); north.add(header, BorderLayout.CENTER);
        add(north, BorderLayout.NORTH);

        stage.add(home(owner, onLogin), "home"); stage.add(services(), "services"); stage.add(how(), "how"); stage.add(contact(), "contact");
        add(stage, BorderLayout.CENTER);
        go("home");
    }

    void go(String id) {
        cards.show(stage, id);
        for (int i = 0; i < PANELS.length; i++) navs.get(i).setCss(PANELS[i][0].equals(id) ? new String[]{"nav", "on"} : new String[]{"nav"});
    }

    private JComponent home(Window owner, Consumer<User> onLogin) {
        Ui.CssPanel hero = Ui.panel(new GridBagLayout(), "hero");
        JPanel left = Ui.clear(null); left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        JTextArea p = Ui.text("Place your laundry order online, follow its status, and pay in cash at the shop.", "text");
        p.setPreferredSize(new Dimension(460, 56)); p.setMaximumSize(new Dimension(460, 56));
        JPanel chips = Ui.clear(new FlowLayout(FlowLayout.LEFT, 0, 0));
        for (String c : new String[]{"\u25CF Order any time", "\u25CF Clean and hygienic", "\u25CF Live status", "\u25CF Pay at the shop"}) { JLabel cl = Ui.label(c, "chip"); cl.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 18)); chips.add(cl); }
        JPanel btns = Ui.clear(new FlowLayout(FlowLayout.LEFT, 0, 0));
        Ui.CssButton order = Ui.button("Place an order  \u2192", "btn", "big"), how = Ui.button("\u25B6  How it works", "btn", "ghost", "big");
        order.addActionListener(e -> Dialogs.login(owner, onLogin)); how.addActionListener(e -> go("how"));
        btns.add(order); btns.add(Box.createHorizontalStrut(10)); btns.add(how);
        for (Component c : new Component[]{Ui.label("Clean clothes,", "h1"), Ui.label("fresh life!", "h1", "accent"), Box.createVerticalStrut(10), p, Box.createVerticalStrut(14), chips, Box.createVerticalStrut(22), btns}) {
            ((JComponent) c).setAlignmentX(Component.LEFT_ALIGNMENT); left.add(c);
        }
        GridBagConstraints g = new GridBagConstraints(); g.weightx = 1; g.weighty = 1; g.anchor = GridBagConstraints.CENTER;
        g.gridx = 0; hero.add(left, g); g.gridx = 1; hero.add(new Washer(), g);
        return hero;
    }

    private JComponent services() {
        Ui.CssPanel page = Ui.panel(new GridBagLayout(), "page");
        JPanel col = Ui.clear(new BorderLayout(0, 24));
        JLabel t = Ui.label("Our laundry services", "h2"); t.setHorizontalAlignment(SwingConstants.CENTER); col.add(t, BorderLayout.NORTH);
        JPanel row = Ui.clear(new GridLayout(1, 4, 16, 0));
        String[][] s = {{"Wash, dry and fold", "Everyday wear, washed and neatly folded."}, {"Wash, dry and press", "Washed, dried and pressed for a sharp look."},
            {"Dry cleaning", "Careful cleaning for delicate clothes."}, {"Comforters and bulky", "Comforters, curtains and bedsheets."}};
        for (int i = 0; i < 4; i++) {
            Ui.CssPanel card = Ui.panel(new BorderLayout(0, 10), "card"); card.setPreferredSize(new Dimension(240, 190));
            JPanel top = Ui.clear(new FlowLayout(FlowLayout.LEFT, 0, 0)); top.add(new Glyph(i));
            JPanel body = Ui.clear(new BorderLayout(0, 4)); body.add(Ui.label(s[i][0], "h3"), BorderLayout.NORTH); body.add(Ui.text(s[i][1], "muted"), BorderLayout.CENTER);
            card.add(top, BorderLayout.NORTH); card.add(body, BorderLayout.CENTER); row.add(card);
        }
        col.add(row, BorderLayout.CENTER); page.add(col); return page;
    }

    private JComponent how() {
        Ui.CssPanel page = Ui.panel(new GridBagLayout(), "pale");
        JPanel col = Ui.clear(new BorderLayout(0, 26));
        JLabel t = Ui.label("How it works", "h2"); t.setHorizontalAlignment(SwingConstants.CENTER); col.add(t, BorderLayout.NORTH);
        JPanel row = Ui.clear(new GridBagLayout()); GridBagConstraints g = new GridBagConstraints(); g.fill = GridBagConstraints.BOTH; g.weighty = 1;
        String[][] s = {{"Step 1", "Order", "Choose your services and quantity online."}, {"Step 2", "Bring", "Drop your laundry at the shop."},
            {"Step 3", "Track", "Follow each step from washing to ready."}, {"Step 4", "Claim and pay", "Pick up your laundry and pay in cash."}};
        for (int i = 0; i < 4; i++) {
            Ui.CssPanel card = Ui.panel(new BorderLayout(0, 6), "card"); card.setPreferredSize(new Dimension(220, 150));
            JPanel body = Ui.clear(new BorderLayout(0, 4)); body.add(Ui.label(s[i][1], "h3"), BorderLayout.NORTH); body.add(Ui.text(s[i][2], "muted"), BorderLayout.CENTER);
            card.add(Ui.label(s[i][0], "step-no"), BorderLayout.NORTH); card.add(body, BorderLayout.CENTER);
            g.gridx = i * 2; g.weightx = 1; row.add(card, g);
            if (i < 3) { g.gridx = i * 2 + 1; g.weightx = 0; JLabel a = Ui.label("\u2192", "arrow"); a.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10)); row.add(a, g); }
        }
        col.add(row, BorderLayout.CENTER);
        JPanel trust = Ui.clear(new GridLayout(1, 4, 16, 0));
        for (String[] x : new String[][]{{"Hygienic", "Clean, careful handling"}, {"On time", "Know when it is ready"}, {"Safe", "Your clothes, in safe hands"}, {"Transparent", "See every status change"}}) {
            JPanel c = Ui.clear(new GridLayout(2, 1)); JLabel a = Ui.label("\u2713 " + x[0], "h3"), b = Ui.label(x[1], "muted");
            a.setHorizontalAlignment(SwingConstants.CENTER); b.setHorizontalAlignment(SwingConstants.CENTER); c.add(a); c.add(b); trust.add(c);
        }
        col.add(trust, BorderLayout.SOUTH);
        page.add(col); return page;
    }

    private JComponent contact() {
        JPanel page = Ui.clear(new BorderLayout());
        Ui.CssPanel mid = Ui.panel(new GridBagLayout(), "page");
        JPanel col = Ui.clear(new BorderLayout(0, 18));
        JLabel t = Ui.label("What our customers say", "h2"); t.setHorizontalAlignment(SwingConstants.CENTER); col.add(t, BorderLayout.NORTH);
        col.add(new Reviews(), BorderLayout.CENTER); mid.add(col);
        page.add(mid, BorderLayout.CENTER);
        Ui.CssPanel footer = Ui.panel(new GridLayout(1, 4, 24, 0), "footer");
        footer.add(column("LaundryTrack", "Laundry service with online ordering and live order tracking."));
        JPanel links = Ui.clear(new GridLayout(0, 1)); links.add(Ui.label("Quick links", "f-title"));
        for (String[] p : PANELS) { Ui.CssButton b = Ui.button(p[1], "flink"); b.setHorizontalAlignment(SwingConstants.LEFT); b.addActionListener(e -> go(p[0])); links.add(b); }
        footer.add(links);
        footer.add(column("Our services", "Wash, dry and fold\nWash, dry and press\nDry cleaning\nComforters and bulky"));
        footer.add(column("Contact us", "[Shop address: replace with the real address]\n[Phone number]\n[Opening hours]"));
        page.add(footer, BorderLayout.SOUTH);
        return page;
    }
    private JPanel column(String title, String text) {
        JPanel c = Ui.clear(new BorderLayout(0, 6)); c.add(Ui.label(title, "f-title"), BorderLayout.NORTH); c.add(Ui.text(text, "f-text"), BorderLayout.CENTER); return c;
    }

    static class Reviews extends Ui.CssPanel {
        // Sample reviews: replace with real customer feedback.
        static final String[][] R = {{"Excellent service! Clothes are always fresh and neatly folded.", "Maria S., Binan"},
            {"I can see exactly when my laundry is ready. No more guessing.", "Juan C., Santa Rosa"}, {"Easy to order, and paying at the shop is convenient.", "Ana R., Calamba"}};
        int cur; final JTextArea quote = Ui.text("", "text"); final JLabel who = Ui.label("", "info"), dots = Ui.label("", "accent");
        Reviews() {
            super(new BorderLayout(10, 0), "card"); setPreferredSize(new Dimension(720, 210));
            Ui.CssButton prev = Ui.button("\u2039", "btn", "ghost"), next = Ui.button("\u203A", "btn", "ghost");
            prev.addActionListener(e -> step(-1)); next.addActionListener(e -> step(1));
            JPanel mid = Ui.clear(new GridLayout(4, 1, 0, 4)); JLabel stars = Ui.label("\u2605\u2605\u2605\u2605\u2605", "stars");
            stars.setHorizontalAlignment(SwingConstants.CENTER); who.setHorizontalAlignment(SwingConstants.CENTER); dots.setHorizontalAlignment(SwingConstants.CENTER);
            quote.setFont(quote.getFont().deriveFont(17f));
            JPanel q = Ui.clear(new BorderLayout()); q.add(quote, BorderLayout.CENTER);
            mid.add(stars); mid.add(q); mid.add(who); mid.add(dots);
            add(prev, BorderLayout.WEST); add(mid, BorderLayout.CENTER); add(next, BorderLayout.EAST);
            Timer t = new Timer(5000, e -> { if (isShowing()) step(1); }); t.start();
            render();
        }
        void step(int d) { cur = (cur + R.length + d) % R.length; render(); }
        void render() {
            quote.setText(R[cur][0]); who.setText(R[cur][1]);
            StringBuilder sb = new StringBuilder(); for (int i = 0; i < R.length; i++) sb.append(i == cur ? "\u25CF " : "\u25CB ");
            dots.setText(sb.toString().trim());
        }
    }
    
    static class Glyph extends JComponent {
        final int kind;
        Glyph(int kind) { this.kind = kind; setPreferredSize(new Dimension(52, 52)); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create(); g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Css.Style box = Css.of("", "icon"), blue = Css.of("", "accent");
            g2.setColor(box.bg); g2.fillRoundRect(0, 0, 52, 52, 24, 24);
            g2.setColor(blue.fg); g2.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (kind) {
                case 0 -> { g2.drawRoundRect(14, 10, 24, 32, 5, 5); g2.drawOval(19, 20, 14, 14); g2.drawLine(18, 15, 24, 15); }
                case 1 -> { Path2D p = new Path2D.Double(); p.moveTo(11, 36); p.lineTo(41, 36); p.curveTo(41, 24, 34, 18, 26, 18); p.lineTo(20, 18); p.curveTo(14, 18, 11, 24, 11, 36); g2.draw(p); g2.drawLine(18, 28, 32, 28); }
                case 2 -> { g2.drawArc(22, 10, 8, 8, 0, 270); g2.drawLine(26, 18, 26, 22); g2.drawLine(26, 22, 42, 34); g2.drawLine(26, 22, 10, 34); g2.drawLine(10, 34, 42, 34); }
                default -> { g2.drawLine(10, 14, 10, 38); g2.drawLine(10, 32, 42, 32); g2.drawLine(42, 32, 42, 38); g2.drawRoundRect(14, 22, 12, 7, 4, 4); g2.drawLine(30, 22, 42, 22); g2.drawLine(30, 22, 30, 32); g2.drawLine(42, 22, 42, 32); }
            }
            g2.dispose();
        }
    }

    static class Washer extends JComponent {
        double ang;
        Washer() { setPreferredSize(new Dimension(340, 430)); new Timer(40, e -> { ang += 0.07; if (isShowing()) repaint(); }).start(); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create(); g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int bw = 280, bh = 380, bx = (getWidth() - bw) / 2, by = (getHeight() - bh) / 2, cx = bx + bw / 2, cy = by + 225;
            g2.setColor(new Color(0x0B4FC4, false).brighter()); g2.setColor(new Color(11, 79, 196, 40)); g2.fillRoundRect(bx + 6, by + 14, bw, bh, 30, 30);
            g2.setColor(Color.WHITE); g2.fillRoundRect(bx, by, bw, bh, 30, 30);
            g2.setColor(new Color(0xd5e2f5)); g2.setStroke(new BasicStroke(3)); g2.drawRoundRect(bx, by, bw, bh, 30, 30);
            g2.setColor(new Color(0xeef3fb)); g2.fillRoundRect(bx + 2, by + 2, bw - 4, 64, 28, 28); g2.fillRect(bx + 2, by + 40, bw - 4, 26);
            g2.setColor(new Color(0xcfdaef)); g2.fillOval(bx + 24, by + 22, 26, 26);
            g2.setColor(new Color(0x0C2154)); g2.fillRoundRect(bx + bw - 100, by + 22, 76, 26, 8, 8);
            g2.setColor(new Color(0xcfdaef)); g2.fillOval(cx - 104, cy - 104, 208, 208);
            g2.setColor(new Color(0x0C2154)); g2.fillOval(cx - 88, cy - 88, 176, 176);
            g2.setColor(new Color(0x4f8cf0)); g2.fillOval(cx - 74, cy - 74, 148, 148);
            g2.setColor(new Color(0x0B4FC4));
            double deg = Math.toDegrees(ang);
            g2.fill(new Arc2D.Double(cx - 74, cy - 74, 148, 148, deg, 70, Arc2D.PIE));
            g2.fill(new Arc2D.Double(cx - 74, cy - 74, 148, 148, deg + 180, 70, Arc2D.PIE));
            g2.setColor(new Color(0xEAF3FF)); g2.fillOval(cx - 22, cy - 22, 44, 44);
            long now = System.currentTimeMillis();
            int[][] bub = {{bx - 18, 300, 26, 0}, {bx - 34, 220, 16, 2000}, {bx + bw - 6, 330, 20, 4000}};
            for (int[] b : bub) {
                double ph = ((now + b[3]) % 6000) / 6000.0; float a = (float) Math.sin(ph * Math.PI);
                int y = by + b[1] - (int) (ph * 100);
                g2.setColor(new Color(1f, 1f, 1f, a * 0.9f)); g2.fillOval(b[0], y, b[2], b[2]);
                g2.setColor(new Color(0.74f, 0.84f, 0.98f, a)); g2.setStroke(new BasicStroke(2)); g2.drawOval(b[0], y, b[2], b[2]);
            }
            g2.dispose();
        }
    }
}
