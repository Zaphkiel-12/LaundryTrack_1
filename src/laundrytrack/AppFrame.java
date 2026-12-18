package laundrytrack;

import java.awt.CardLayout;
import java.awt.Dimension;
import javax.swing.JFrame;
import laundrytrack.Model.User;
import laundrytrack.api.ApiClient;

public class AppFrame extends JFrame {
    private final CardLayout cards = new CardLayout();
    private final Ui.CssPanel root = Ui.panel(cards, "page");
    private AppPanel app;

    public AppFrame() {
        super("LaundryTrack");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1200, 760);
        setMinimumSize(new Dimension(980, 640));
        setLocationRelativeTo(null);
        root.add(new SitePanel(this, this::showApp), "site");
        setContentPane(root);
        Api.onSessionEnd = this::showSite;
    }

    void showApp(User u) {
        if (app != null) root.remove(app);
        app = new AppPanel(u, this::showSite);
        root.add(app, "app");
        cards.show(root, "app");
    }

    void showSite() {
        ApiClient.logout();
        cards.show(root, "site");
        if (app != null) { root.remove(app); app = null; }
    }
}
