package laundrytrack;

import java.awt.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import laundrytrack.Model.User;

public class AppPanel extends Ui.CssPanel {
    private final CardLayout cards = new CardLayout();
    private final Ui.CssPanel content = Ui.panel(cards, "content");
    private final Map<String, Pages.Page> pages = new LinkedHashMap<>();
    private final Map<String, Ui.CssButton> navs = new LinkedHashMap<>();

    public AppPanel(User u, Runnable onLogout) {
        super(new BorderLayout(), "page");
        if (u.admin()) {
            pages.put("Dashboard", new Pages.Dashboard(u)); pages.put("Customers", new Pages.Customers(u)); pages.put("Services", new Pages.Services(u));
            pages.put("Orders", new Pages.Orders(u)); pages.put("Status", new Pages.Status(u)); pages.put("Payments", new Pages.Payments(u));
            pages.put("Inventory", new Pages.Inventory(u));
        } else { pages.put("Orders", new Pages.Orders(u)); pages.put("Status", new Pages.Status(u)); }

        Ui.CssPanel side = Ui.panel(null, "sidebar");
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS)); side.setPreferredSize(new Dimension(220, 0));
        JLabel brand = Ui.label("LaundryTrack", "brand"); brand.setAlignmentX(Component.LEFT_ALIGNMENT); brand.setBorder(BorderFactory.createEmptyBorder(0, 6, 18, 0));
        side.add(brand);
        for (String name : pages.keySet()) {
            Ui.CssButton b = Ui.button(name.equals("Orders") && !u.admin() ? "My orders" : name, "side");
            b.setHorizontalAlignment(SwingConstants.LEFT); b.setAlignmentX(Component.LEFT_ALIGNMENT); b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            b.addActionListener(e -> open(name)); navs.put(name, b); side.add(b); side.add(Box.createVerticalStrut(3));
            content.add(pages.get(name), name);
        }
        side.add(Box.createVerticalGlue());
        JLabel who = Ui.label(u.name(), "who"), role = Ui.label(u.admin() ? "Admin" : "Customer", "who-role");
        who.setAlignmentX(Component.LEFT_ALIGNMENT); role.setAlignmentX(Component.LEFT_ALIGNMENT);
        who.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 0)); role.setBorder(BorderFactory.createEmptyBorder(0, 6, 10, 0));
        Ui.CssButton out = Ui.button("Log out", "side"); out.setHorizontalAlignment(SwingConstants.LEFT); out.setAlignmentX(Component.LEFT_ALIGNMENT);
        out.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40)); out.addActionListener(e -> onLogout.run());
        side.add(who); side.add(role); side.add(out);
        add(side, BorderLayout.WEST); add(content, BorderLayout.CENTER);
        open(pages.keySet().iterator().next());
    }

    private void open(String name) {
        cards.show(content, name);
        navs.forEach((k, b) -> b.setCss(k.equals(name) ? new String[]{"side", "side-on"} : new String[]{"side"}));
        pages.get(name).refresh();
    }
}
