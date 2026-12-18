package laundrytrack;

import java.awt.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import laundrytrack.Model.*;
import laundrytrack.api.ApiClient;

public final class Pages {
    private Pages() {}

    public abstract static class Page extends JPanel {
        public abstract void refresh();
    }

    static String[] two(String first, String a, String b) { return new String[]{first, first.equals(a) ? b : a}; }
    static String today() { return LocalDate.now().toString(); }

    /** Tells staff what happened to the text message (SRS 7.2). */
    static void smsResult(Component p, String sms) {
        switch (sms) {
            case "sent" -> Ui.info(p, "Saved. The customer was sent an SMS.");
            case "pending" -> Ui.info(p, "Saved. SMS pending: it was not sent yet and will be tried again.");
            case "failed" -> Ui.info(p, "Saved, but the SMS could not be sent.");
            case "disabled" -> Ui.info(p, "Saved. No SMS was sent because SMS is turned off on the server.");
            case "no_mobile" -> Ui.info(p, "Saved. No SMS was sent because this customer has no mobile number.");
            default -> { }
        }
    }

    abstract static class TablePage<T> extends Page {
        final User user;
        final DefaultTableModel model;
        final JTable table;
        final Ui.CssField search;
        final JPanel tools = Ui.clear(new FlowLayout(FlowLayout.LEFT, 8, 0));
        List<T> all = List.of();
        final List<T> shown = new ArrayList<>();

        TablePage(User u, String title, String searchHint, int progressCol, String... cols) {
            user = u; search = Ui.field(searchHint); search.setToolTipText(searchHint);
            setOpaque(false); setLayout(new BorderLayout(0, 14)); setBorder(new EmptyBorder(24, 28, 24, 28));
            model = new DefaultTableModel(cols, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } };
            table = new JTable(model);
            JPanel top = Ui.clear(new BorderLayout(0, 14));
            top.add(Ui.label(title, "title"), BorderLayout.NORTH);
            search.setPreferredSize(new Dimension(280, 38)); tools.add(search);
            top.add(tools, BorderLayout.CENTER);
            add(top, BorderLayout.NORTH); add(Ui.table(table, progressCol), BorderLayout.CENTER);
            Forms.onChange(search, this::filter);
        }

        abstract List<T> fetch();
        abstract Object[] row(T t);

        @Override public void refresh() {
            if (!ApiClient.loggedIn()) return; // the login just ended
            try { all = fetch(); } catch (AppException e) { all = List.of(); Ui.error(this, e.getMessage()); }
            filter();
        }
        void filter() {
            String q = search.getText().trim().toLowerCase();
            shown.clear(); model.setRowCount(0);
            for (T t : all) {
                Object[] r = row(t);
                if (Arrays.stream(r).map(String::valueOf).collect(Collectors.joining(" ")).toLowerCase().contains(q)) { shown.add(t); model.addRow(r); }
            }
        }
        T selected() { int r = table.getSelectedRow(); return r < 0 || r >= shown.size() ? null : shown.get(r); }

        void tool(String label, boolean ghost, Runnable r) {
            Ui.CssButton b = Ui.button(label, ghost ? new String[]{"btn", "ghost", "small"} : new String[]{"btn", "small"});
            b.addActionListener(e -> {
                try { r.run(); } catch (AppException ex) { Ui.error(this, ex.getMessage()); }
                refresh();
            });
            tools.add(b);
        }
        void onRow(String label, boolean ghost, Consumer<T> a) {
            tool(label, ghost, () -> {
                T t = selected();
                if (t == null) { Ui.info(this, "Select a row first."); return; }
                a.accept(t);
            });
        }
    }

    // ---------- Module 1: customers ----------
    public static class Customers extends TablePage<Customer> {
        public Customers(User u) {
            super(u, "Customers", "Search name or mobile", -1, "Name", "Mobile", "Address", "Email");
            tool("Add walk-in customer", false, this::add);
            onRow("View", true, this::view); onRow("Edit", true, this::edit); onRow("Delete", true, this::delete);
        }
        @Override List<Customer> fetch() { return Api.customers(); }
        @Override Object[] row(Customer c) { return new Object[]{c.name(), c.mobile(), c.address(), c.email().isEmpty() ? "-" : c.email()}; }
        void add() {
            Forms.ask(this, "Add walk-in customer", v -> Api.addCustomer(v.get("Name"), v.get("Mobile"), v.get("Address")), "Name", "", "Mobile", "", "Address", "");
        }
        void edit(Customer c) {
            Forms.ask(this, "Edit customer", v -> Api.editCustomer(c.id(), v.get("Name"), v.get("Mobile"), v.get("Address")),
                "Name", c.name(), "Mobile", c.mobile(), "Address", c.address());
        }
        void view(Customer c) {
            List<String> lines = new ArrayList<>(List.of("Mobile: " + c.mobile(), "Address: " + c.address(), "Account: " + (c.email().isEmpty() ? "none (walk-in)" : c.email()), " ", "Order history:"));
            List<Order> orders = Api.customerOrders(c.id());
            for (Order o : orders) lines.add(o.no() + "   " + o.created().substring(0, 10) + "   " + Model.peso(o.total()) + "   " + o.status() + "   " + o.pay());
            if (orders.isEmpty()) lines.add("No orders yet.");
            Ui.show(this, c.name(), lines);
        }
        void delete(Customer c) { if (Ui.yes(this, "Delete " + c.name() + "? Past orders are kept.")) Api.deleteCustomer(c.id()); }
    }

    /** A customer's own details (FR-05). */
    public static class Profile extends Page {
        final User user; final Consumer<String> onName;
        final Ui.CssField name = Ui.field(""), email = Ui.field(""), mobile = Ui.field("09XXXXXXXXX"), address = Ui.field("");
        public Profile(User u, Consumer<String> onName) {
            user = u; this.onName = onName;
            setOpaque(false); setLayout(new BorderLayout(0, 16)); setBorder(new EmptyBorder(24, 28, 24, 28));
            add(Ui.label("My Profile", "title"), BorderLayout.NORTH);
            Ui.CssPanel card = Ui.panel(new GridBagLayout(), "card"); GridBagConstraints g = new GridBagConstraints();
            g.gridx = 0; g.gridy = 0; g.fill = GridBagConstraints.HORIZONTAL;
            Object[][] rows = {{"Full name", name}, {"Email (cannot be changed)", email}, {"Mobile", mobile}, {"Address", address}};
            for (Object[] r : rows) {
                g.insets = new Insets(4, 0, 2, 0); card.add(Ui.label((String) r[0], "muted"), g); g.gridy++;
                ((JComponent) r[1]).setPreferredSize(new Dimension(380, 38)); g.insets = new Insets(0, 0, 8, 0); card.add((JComponent) r[1], g); g.gridy++;
            }
            email.setEditable(false); email.setForeground(Css.of("", "muted").fg);
            Ui.CssButton save = Ui.button("Save changes", "btn"); save.addActionListener(e -> save());
            g.fill = GridBagConstraints.NONE; g.anchor = GridBagConstraints.WEST; g.insets = new Insets(8, 0, 0, 0); card.add(save, g);
            JPanel left = Ui.clear(new FlowLayout(FlowLayout.LEFT, 0, 0)); left.add(card); add(left, BorderLayout.CENTER);
        }
        @Override public void refresh() {
            try {
                Customer c = Api.customer(user.customerId());
                name.setText(c.name()); email.setText(c.email()); mobile.setText(c.mobile()); address.setText(c.address());
            } catch (AppException e) { Ui.error(this, e.getMessage()); }
        }
        void save() {
            try {
                Api.editMyProfile(name.getText(), mobile.getText(), address.getText());
                onName.accept(name.getText().trim()); Ui.info(this, "Your profile was saved.");
            } catch (AppException e) { Ui.error(this, e.getMessage()); }
        }
    }

    // ---------- Module 2: services ----------
    public static class Services extends TablePage<Service> {
        public Services(User u) {
            super(u, "Services and Prices", "Search service", -1, "Service", "Unit", "Price");
            if (!u.admin()) return; // customers can only look (FR-09)
            tool("Add service", false, this::add);
            onRow("Edit", true, this::edit); onRow("Delete", true, this::delete);
        }
        @Override List<Service> fetch() { return Api.services(); }
        @Override Object[] row(Service s) { return new Object[]{s.name(), "per " + s.unit(), Model.peso(s.price())}; }
        void add() {
            Forms.ask(this, "Add service", v -> Api.addService(v.get("Name"), v.get("Unit"), v.get("Price")), "Name", "", "Unit", new String[]{"kg", "piece"}, "Price", "");
        }
        void edit(Service s) {
            Forms.ask(this, "Edit service", v -> Api.editService(s.id(), v.get("Name"), v.get("Unit"), v.get("Price")),
                "Name", s.name(), "Unit", two(s.unit(), "kg", "piece"), "Price", Model.n(s.price()));
        }
        void delete(Service s) { if (Ui.yes(this, "Delete " + s.name() + "? It stays in past orders.")) Api.deleteService(s.id()); }
    }

    // ---------- Module 3: orders ----------
    public static class Orders extends TablePage<Order> {
        public Orders(User u) {
            super(u, u.admin() ? "Orders" : "My Orders", "Order no., name, status or date", -1, "Order", "Date", "Customer", "Services", "Total", "Payment", "Status");
            int[] widths = {115, 120, 120, 190, 80, 80, 125};
            for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            tool("New order", false, this::create);
            onRow("Details and history", true, o -> details(this, o.id()));
            if (u.admin()) onRow("Edit", true, this::edit); // FR-15: Admin or Staff only
            onRow("Cancel order", true, this::cancel);
        }
        @Override List<Order> fetch() { return Api.orders(); }
        @Override Object[] row(Order o) { return new Object[]{o.no(), o.created(), o.customer(), o.services(), Model.peso(o.total()), o.pay(), o.status()}; }

        static void details(Component p, int id) { Ui.show(p, "Order details", detailLines(Api.order(id), Api.history(id))); }
        static List<String> detailLines(OrderDetail d, List<History> history) {
            Order o = d.order();
            List<String> l = new ArrayList<>(List.of("Order no.: " + o.no(), "Customer: " + o.customer(), "Ordered: " + o.created(), "Status: " + o.status(), "Payment: " + o.pay()));
            if (!d.pickup().isEmpty()) l.add("Picked up: " + d.pickup());
            if (!d.remarks().isEmpty()) l.add("Remarks: " + d.remarks());
            l.add(" "); l.add("Items:");
            for (Item i : d.items()) l.add(i.name() + ":  " + Model.n(i.qty()) + " " + i.unit() + " x " + Model.peso(i.price()) + " = " + Model.peso(i.subtotal()));
            l.add("Total: " + Model.peso(o.total())); l.add(" "); l.add("Status history:");
            for (History h : history) l.add(h.when() + "   " + h.status() + "   by " + h.by() + (h.remarks().isEmpty() ? "" : "   (" + h.remarks() + ")"));
            return l;
        }
        void create() {
            List<Service> services = Api.services();
            if (services.isEmpty()) throw new AppException("There are no services yet.");
            List<Customer> customers = user.admin() ? Api.customers() : null;
            if (customers != null && customers.isEmpty()) throw new AppException("Add a customer first.");
            Order[] made = new Order[1];
            if (Forms.order(this, "New order", customers, services, null, (cust, qtys, remarks) -> made[0] = Api.createOrder(cust, qtys, remarks)))
                Ui.info(this, "Order " + made[0].no() + " was placed. Total: " + Model.peso(made[0].total()) + ". Please pay in cash at the shop.");
        }
        void edit(Order o) {
            if (!o.status().equals("Received")) throw new AppException("Only orders that are still Received can be edited.");
            Forms.order(this, "Edit " + o.no(), null, Api.services(), Api.order(o.id()), (cust, qtys, remarks) -> Api.editOrder(o.id(), qtys, remarks));
        }
        void cancel(Order o) {
            if (!o.status().equals("Received")) throw new AppException("Only orders that are still Received can be cancelled.");
            String[] sms = {""};
            if (Forms.ask(this, "Cancel " + o.no(), v -> sms[0] = Api.cancel(o.id(), v.get("Reason")), "Reason", "")) smsResult(this, sms[0]);
        }
    }

    // ---------- Module 4: status ----------
    public static class Status extends TablePage<Order> {
        public Status(User u) {
            super(u, "Order Status", "Order no., name or status", 3, "Order", "Customer", "Status", "Progress", "Payment");
            if (u.admin()) onRow("Move to next step", false, this::next);
            onRow("Details and history", true, o -> Orders.details(this, o.id()));
        }
        @Override List<Order> fetch() { return Api.orders(); }
        @Override Object[] row(Order o) {
            int i = Math.max(0, Model.FLOW.indexOf(o.status()));
            return new Object[]{o.no(), o.customer(), o.status(), o.status().equals("Cancelled") ? 0 : i * 100 / (Model.FLOW.size() - 1), o.pay()};
        }
        void next(Order o) {
            if (o.next() == null) throw new AppException("This order cannot move to another step.");
            if (o.next().equals("Completed") && o.unpaid()) throw new AppException("Record the payment first. An order must be Paid before it is Completed.");
            if (Ui.yes(this, "Move " + o.no() + " from " + o.status() + " to " + o.next() + "?")) smsResult(this, Api.setStatus(o.id(), o.next()));
        }
    }

    // ---------- Module 5: payments ----------
    /** An order that still has to be paid (payment is null) or a payment record. */
    record PayRow(int orderId, String orderNo, String customer, BigDecimal amount, Payment payment) {
        boolean paid() { return payment != null && payment.status().equals("Paid"); }
    }
    public static class Payments extends TablePage<PayRow> {
        final Map<Integer, Order> unpaid = new HashMap<>();
        public Payments(User u) {
            super(u, u.admin() ? "Payments and Receipts" : "Payment History", "Receipt no., order no. or name", -1, "Receipt", "Order", "Customer", "Amount", "Date", "Payment");
            if (u.admin()) onRow("Record payment", false, this::pay);
            onRow("Receipt", true, this::receipt);
            if (u.admin()) onRow("Mark unpaid", true, this::unpay);
        }
        @Override List<PayRow> fetch() {
            unpaid.clear(); List<PayRow> rows = new ArrayList<>();
            for (Order o : Api.orders()) if (o.unpaid()) { unpaid.put(o.id(), o); rows.add(new PayRow(o.id(), o.no(), o.customer(), o.total(), null)); }
            for (Payment p : Api.payments()) rows.add(new PayRow(p.orderId(), p.orderNo(), p.customer(), p.amount(), p));
            return rows;
        }
        @Override Object[] row(PayRow r) {
            Payment p = r.payment();
            return new Object[]{p == null ? "-" : p.receipt(), r.orderNo(), r.customer(), Model.peso(r.amount()), p == null ? "-" : p.date(), p == null || r.paid() ? (r.paid() ? "Paid" : "Unpaid") : "Receipt voided"};
        }
        void pay(PayRow r) {
            Order o = unpaid.get(r.orderId());
            if (o == null) throw new AppException("This order has no payment due.");
            int[] id = new int[1];
            if (Forms.ask(this, "Record cash payment", v -> id[0] = Api.pay(o.id(), v.get("Amount (" + o.no() + ")"), v.get("Date")),
                "Amount (" + o.no() + ")", Model.n(o.total()), "Date", today())) ReceiptDialog.show(this, id[0]);
        }
        void unpay(PayRow r) {
            if (!r.paid()) throw new AppException("This row is not marked Paid.");
            Forms.ask(this, "Mark " + r.orderNo() + " unpaid", v -> Api.unpay(r.payment().id(), v.get("Reason")), "Reason", "");
        }
        void receipt(PayRow r) {
            if (!r.paid()) throw new AppException("There is no receipt until the payment is recorded.");
            ReceiptDialog.show(this, r.payment().id());
        }
    }

    /** Sales report for the Admin or Staff (SRS 2.2 and the use case diagram). */
    public static class Report extends Page {
        final Ui.CssField from = Ui.field("From"), to = Ui.field("To");
        final JLabel count = Ui.label("0", "big-num"), total = Ui.label("-", "big-num");
        final DefaultTableModel model = new DefaultTableModel(new String[]{"Date", "Payments", "Sales"}, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } };
        public Report() {
            setOpaque(false); setLayout(new BorderLayout(0, 14)); setBorder(new EmptyBorder(24, 28, 24, 28));
            from.setText(LocalDate.now().withDayOfMonth(1).toString()); to.setText(today());
            JPanel tools = Ui.clear(new FlowLayout(FlowLayout.LEFT, 8, 0));
            for (Ui.CssField f : new Ui.CssField[]{from, to}) { tools.add(Ui.label(f == from ? "From" : "To", "muted")); f.setPreferredSize(new Dimension(130, 38)); tools.add(f); }
            Ui.CssButton show = Ui.button("Show", "btn", "small"); show.addActionListener(e -> refresh()); tools.add(show);
            JPanel cards = Ui.clear(new GridLayout(1, 2, 16, 0));
            for (Object[] c : new Object[][]{{"Paid transactions", count}, {"Total sales", total}}) {
                Ui.CssPanel card = Ui.panel(new GridLayout(2, 1, 0, 2), "card"); card.add(Ui.label((String) c[0], "muted")); card.add((JLabel) c[1]); cards.add(card);
            }
            JPanel top = Ui.clear(new BorderLayout(0, 14)); top.add(Ui.label("Sales Report", "title"), BorderLayout.NORTH); top.add(tools, BorderLayout.CENTER); top.add(cards, BorderLayout.SOUTH);
            add(top, BorderLayout.NORTH); add(Ui.table(new JTable(model), -1), BorderLayout.CENTER);
        }
        @Override public void refresh() {
            if (!ApiClient.loggedIn()) return;
            try {
                Sales s = Api.sales(from.getText(), to.getText());
                count.setText(String.valueOf(s.count())); total.setText(Model.peso(s.total()));
                model.setRowCount(0);
                Api.byDay(s.payments()).forEach((day, v) -> model.addRow(new Object[]{day, Model.n(v[0]), Model.peso(v[1])}));
            } catch (AppException e) { Ui.error(this, e.getMessage()); }
        }
    }

    // ---------- Module 6: inventory ----------
    public static class Inventory extends TablePage<Stock> {
        public Inventory(User u) {
            super(u, "Inventory and Supply Usage", "Search item", -1, "Item", "Stock", "Unit", "Reorder level", "Level");
            tool("Add item", false, this::add); onRow("Update stock", true, this::edit); onRow("Record usage", true, this::use);
        }
        @Override List<Stock> fetch() { return Api.stock(); }
        @Override Object[] row(Stock s) { return new Object[]{s.item(), Model.n(s.stock()), s.unit(), Model.n(s.reorder()), s.low() ? "Low Stock" : "Good"}; }
        void add() {
            Forms.ask(this, "Add item", v -> Api.addStock(v.get("Item"), v.get("Unit"), v.get("Quantity"), v.get("Reorder level")), "Item", "", "Unit", "", "Quantity", "", "Reorder level", "");
        }
        void edit(Stock s) {
            Forms.ask(this, "Update stock", v -> Api.editStock(s.id(), v.get("Item"), v.get("Unit"), v.get("Quantity"), v.get("Reorder level")),
                "Item", s.item(), "Unit", s.unit(), "Quantity", Model.n(s.stock()), "Reorder level", Model.n(s.reorder()));
        }
        void use(Stock s) {
            Forms.ask(this, "Record usage: " + s.item(), v -> Api.useStock(s.id(), v.get("Quantity used"), v.get("Date")), "Quantity used", "", "Date", today());
        }
    }

    // ---------- staff accounts ----------
    public static class StaffAccounts extends TablePage<Staff> {
        public StaffAccounts(User u) {
            super(u, "Staff Accounts", "Search name or email", -1, "Name", "Email", "Account");
            tool("Add staff", false, this::add); onRow("Reset password", true, this::reset); onRow("Deactivate / Reactivate", true, this::toggle);
        }
        @Override List<Staff> fetch() { return Api.staff(); }
        @Override Object[] row(Staff s) { return new Object[]{s.name(), s.email(), s.active() ? "Active" : "Inactive"}; }
        static String same(Map<String, String> v) {
            if (!v.get("Password").equals(v.get("Confirm password"))) throw new AppException("Passwords do not match.");
            return v.get("Password");
        }
        void add() {
            Forms.ask(this, "Add staff", v -> Api.addStaff(v.get("Full name"), v.get("Email"), same(v)),
                "Full name", "", "Email", "", "Password", Forms.PASSWORD, "Confirm password", Forms.PASSWORD);
        }
        void reset(Staff s) {
            if (Forms.ask(this, "Reset password: " + s.name(), v -> Api.resetStaffPassword(s.id(), same(v)), "Password", Forms.PASSWORD, "Confirm password", Forms.PASSWORD))
                Ui.info(this, "The new password was saved.");
        }
        void toggle(Staff s) { if (Ui.yes(this, (s.active() ? "Deactivate " : "Reactivate ") + s.name() + "?")) Api.setStaffActive(s.id(), !s.active()); }
    }

    // ---------- dashboard ----------
    public static class Dashboard extends Page {
        final User user;
        final JPanel body = Ui.clear(new BorderLayout(0, 16));
        public Dashboard(User u) {
            user = u;
            setOpaque(false); setLayout(new BorderLayout(0, 16)); setBorder(new EmptyBorder(24, 28, 24, 28));
            add(Ui.label("Dashboard", "title"), BorderLayout.NORTH); add(body, BorderLayout.CENTER);
        }
        @Override public void refresh() {
            if (!ApiClient.loggedIn()) return;
            List<Order> orders; List<Stock> low;
            try {
                orders = Api.orders();
                low = user.admin() ? Api.stock().stream().filter(Stock::low).toList() : List.of();
            } catch (AppException e) { Ui.error(this, e.getMessage()); return; }
            body.removeAll();
            JPanel counts = Ui.clear(new GridLayout(1, 0, 16, 0));
            counts.add(count("Active orders", orders.stream().filter(Order::active).count(), "big-num"));
            counts.add(count("Ready for pickup", orders.stream().filter(o -> o.status().equals("Ready for Pickup")).count(), "big-num"));
            counts.add(count("Unpaid orders", orders.stream().filter(Order::unpaid).count(), "big-num"));
            if (user.admin()) counts.add(count("Low stock items", low.size(), low.isEmpty() ? "big-num" : "big-bad"));
            JPanel lists = Ui.clear(new GridLayout(1, 0, 16, 0));
            if (user.admin()) lists.add(list("Low stock", low.stream().map(s -> Ui.label(s.item() + ": " + Model.n(s.stock()) + " " + s.unit(), "text", "bad")).toList()));
            lists.add(list("Recent orders", orders.stream().limit(8).map(o -> (JComponent) recent(o)).toList()));
            JPanel stack = Ui.clear(new BorderLayout(0, 16)); stack.add(counts, BorderLayout.NORTH); stack.add(lists, BorderLayout.CENTER);
            body.add(stack, BorderLayout.CENTER); body.revalidate(); body.repaint();
        }
        static JPanel recent(Order o) {
            JPanel p = Ui.clear(new FlowLayout(FlowLayout.LEFT, 0, 0));
            JLabel no = Ui.label(o.no(), "text"); no.setBorder(new EmptyBorder(0, 0, 0, 14)); p.add(no); p.add(Ui.pill(o.status())); return p;
        }
        static Ui.CssPanel count(String label, long n, String css) {
            Ui.CssPanel c = Ui.panel(new GridLayout(2, 1, 0, 2), "card"); c.add(Ui.label(label, "muted")); c.add(Ui.label(String.valueOf(n), css)); return c;
        }
        static Ui.CssPanel list(String title, List<? extends JComponent> rows) {
            Ui.CssPanel c = Ui.panel(new BorderLayout(0, 8), "card"); c.add(Ui.label(title, "h3"), BorderLayout.NORTH);
            JPanel l = Ui.clear(new GridLayout(0, 1, 0, 6));
            if (rows.isEmpty()) l.add(Ui.label("None.", "muted")); else rows.forEach(l::add);
            JPanel top = Ui.clear(new BorderLayout()); top.add(l, BorderLayout.NORTH); c.add(top, BorderLayout.CENTER); return c;
        }
    }
}
