package laundrytrack;

import java.awt.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import laundrytrack.Model.*;

public final class Pages {
    private Pages() {}

    public abstract static class Page extends JPanel {
        public abstract void refresh();
    }

    static BigDecimal num(String s) { try { return new BigDecimal(s.trim()); } catch (Exception e) { return null; } }
    static String[] two(String first, String a, String b) { return new String[]{first, first.equals(a) ? b : a}; }

    abstract static class TablePage<T> extends Page {
        final User user;
        final DefaultTableModel model;
        final JTable table;
        final Ui.CssField search = Ui.field("Search");
        final JPanel tools = Ui.clear(new FlowLayout(FlowLayout.LEFT, 8, 0));
        List<T> all = List.of();
        final List<T> shown = new ArrayList<>();

        TablePage(User u, String title, int progressCol, String... cols) {
            user = u;
            setOpaque(false); setLayout(new BorderLayout(0, 14)); setBorder(new EmptyBorder(24, 28, 24, 28));
            model = new DefaultTableModel(cols, 0) { @Override public boolean isCellEditable(int r, int c) { return false; } };
            table = new JTable(model);
            JPanel top = Ui.clear(new BorderLayout(0, 14));
            top.add(Ui.label(title, "title"), BorderLayout.NORTH);
            search.setPreferredSize(new Dimension(240, 38)); tools.add(search);
            top.add(tools, BorderLayout.CENTER);
            add(top, BorderLayout.NORTH); add(Ui.table(table, progressCol), BorderLayout.CENTER);
            search.getDocument().addDocumentListener(new DocumentListener() {
                public void insertUpdate(DocumentEvent e) { filter(); }
                public void removeUpdate(DocumentEvent e) { filter(); }
                public void changedUpdate(DocumentEvent e) { filter(); }
            });
        }

        abstract List<T> fetch();
        abstract Object[] row(T t);

        @Override public void refresh() {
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

    public static class Customers extends TablePage<Customer> {
        public Customers(User u) {
            super(u, "Customers", -1, "Name", "Mobile", "Address");
            tool("Add customer", false, this::add);
            onRow("View", true, this::view); onRow("Edit", true, this::edit); onRow("Delete", true, this::delete);
        }
        @Override List<Customer> fetch() { return Dao.customers(); }
        @Override Object[] row(Customer c) { return new Object[]{c.name(), c.mobile(), c.address()}; }
        void add() {
            Map<String, String> v = Forms.ask(this, "Add customer", "Name", "", "Mobile", "", "Address", "");
            if (v != null) Dao.addCustomer(v.get("Name"), v.get("Mobile"), v.get("Address"));
        }
        void edit(Customer c) {
            Map<String, String> v = Forms.ask(this, "Edit customer", "Mobile", c.mobile(), "Address", c.address());
            if (v != null) Dao.editCustomer(c.id(), v.get("Mobile"), v.get("Address"));
        }
        void view(Customer c) {
            List<String> lines = new ArrayList<>(List.of(c.mobile(), c.address(), " ", "Orders:"));
            boolean any = false;
            for (Order o : Dao.orders(user)) if (o.customer().equals(c.name())) { lines.add("  " + o.no() + "  " + o.status()); any = true; }
            if (!any) lines.add("  No orders yet.");
            Ui.show(this, c.name(), lines);
        }
        void delete(Customer c) { if (Ui.yes(this, "Delete " + c.name() + "?")) Dao.deleteCustomer(c.id()); }
    }

    public static class Services extends TablePage<Service> {
        public Services(User u) {
            super(u, "Services", -1, "Service", "Unit", "Price");
            tool("Add service", false, this::add);
            onRow("Edit", true, this::edit); onRow("Delete", true, this::delete);
        }
        @Override List<Service> fetch() { return Dao.services(); }
        @Override Object[] row(Service s) { return new Object[]{s.name(), s.unit(), Model.peso(s.price())}; }
        void add() {
            Map<String, String> v = Forms.ask(this, "Add service", "Name", "", "Unit", new String[]{"kg", "piece"}, "Price", "");
            if (v != null) Dao.addService(v.get("Name"), v.get("Unit"), v.get("Price"));
        }
        void edit(Service s) {
            Map<String, String> v = Forms.ask(this, "Edit service", "Name", s.name(), "Unit", two(s.unit(), "kg", "piece"), "Price", Model.n(s.price()));
            if (v != null) Dao.editService(s.id(), v.get("Name"), v.get("Unit"), v.get("Price"));
        }
        void delete(Service s) { if (Ui.yes(this, "Delete " + s.name() + "?")) Dao.deleteService(s.id()); }
    }

    public static class Orders extends TablePage<Order> {
        public Orders(User u) {
            super(u, u.admin() ? "Orders" : "My orders", -1, "Order", "Customer", "Service", "Qty", "Total", "Status");
            tool("Create order", false, this::create);
            onRow("Track", true, o -> Ui.show(this, o.no(), history(o)));
            onRow("Edit", true, this::edit); onRow("Cancel", true, this::cancel);
        }
        @Override List<Order> fetch() { return Dao.orders(user); }
        @Override Object[] row(Order o) { return new Object[]{o.no(), o.customer(), o.service(), Model.n(o.qty()), Model.peso(o.total()), o.status()}; }

        static List<String> history(Order o) {
            List<String> l = new ArrayList<>(); l.add("Current status: " + o.status()); l.add(" ");
            if (o.history().isEmpty()) l.add("Received. No changes yet."); else l.addAll(o.history());
            return l;
        }
        void create() {
            List<Service> list = Dao.services();
            if (list.isEmpty()) { Ui.error(this, "There are no services yet."); return; }
            String[] svc = list.stream().map(Service::name).toArray(String[]::new);
            String[] custs = user.admin() ? Dao.customers().stream().map(Customer::name).toArray(String[]::new) : null;
            if (custs != null && custs.length == 0) { Ui.error(this, "Add a customer first."); return; }
            List<Item> items = new ArrayList<>(); String customer = user.name();
            do {
                List<Object> spec = new ArrayList<>();
                if (custs != null && items.isEmpty()) { spec.add("Customer"); spec.add(custs); }
                spec.add("Service"); spec.add(svc); spec.add("Quantity"); spec.add("");
                Map<String, String> v = Forms.ask(this, "Create order", spec.toArray());
                if (v == null) return;
                BigDecimal qty = num(v.get("Quantity"));
                if (qty == null || qty.signum() <= 0) { Ui.error(this, "Enter a quantity above 0."); return; }
                if (v.containsKey("Customer")) customer = v.get("Customer");
                Service s = list.stream().filter(x -> x.name().equals(v.get("Service"))).findFirst().orElseThrow();
                items.add(new Item(s.name(), qty, s.price()));
            } while (Ui.yes(this, "Add another service?"));
            BigDecimal total = items.stream().map(i -> i.qty().multiply(i.price())).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (!Ui.yes(this, "Estimated total: " + Model.peso(total) + ". Place order?")) return;
            Dao.createOrder(user, customer, items);
        }
        void edit(Order o) {
            if (!o.status().equals("RECEIVED")) { Ui.error(this, "Only orders that are still RECEIVED can be edited."); return; }
            Map<String, BigDecimal> qtys = new LinkedHashMap<>();
            for (Item i : o.items()) {
                Map<String, String> v = Forms.ask(this, "Edit " + o.no(), i.name(), Model.n(i.qty()));
                if (v == null) return;
                BigDecimal q = num(v.get(i.name()));
                if (q == null || q.signum() <= 0) { Ui.error(this, "Enter a quantity above 0."); return; }
                qtys.put(i.name(), q);
            }
            Dao.editOrder(user, o.id(), qtys);
        }
        void cancel(Order o) {
            Map<String, String> v = Forms.ask(this, "Cancel " + o.no(), "Reason", "");
            if (v != null) Dao.cancel(user, o.id(), v.get("Reason"));
        }
    }

    public static class Status extends TablePage<Order> {
        public Status(User u) {
            super(u, "Status", 3, "Order", "Customer", "Status", "Progress");
            if (u.admin()) onRow("Move to next step", false, o -> {
                if (!o.active()) { Ui.error(this, "This order cannot move to another step."); return; }
                Dao.next(o.id());
            });
            onRow("History", true, o -> Ui.show(this, o.no(), Orders.history(o)));
        }
        @Override List<Order> fetch() { return Dao.orders(user); }
        @Override Object[] row(Order o) {
            int i = Math.max(0, Model.FLOW.indexOf(o.status()));
            return new Object[]{o.no(), o.customer(), o.status(), o.status().equals("CANCELLED") ? 0 : i * 100 / (Model.FLOW.size() - 1)};
        }
        @Override void filter() { super.filter(); }
    }

    public static class Payments extends TablePage<Order> {
        public Payments(User u) {
            super(u, "Payments", -1, "Order", "Customer", "Total", "Payment", "Receipt");
            onRow("Record payment", false, this::pay); onRow("Receipt", true, this::receipt); onRow("Mark unpaid", true, this::unpay);
        }
        @Override List<Order> fetch() { return Dao.orders(user).stream().filter(o -> !o.status().equals("CANCELLED")).collect(Collectors.toList()); }
        @Override Object[] row(Order o) { return new Object[]{o.no(), o.customer(), Model.peso(o.total()), o.pay(), o.receipt() == null ? "-" : o.receipt()}; }
        void pay(Order o) {
            Map<String, String> v = Forms.ask(this, "Record payment " + o.no(), "Amount", Model.n(o.total()));
            if (v == null) return;
            BigDecimal a = num(v.get("Amount"));
            if (a == null || a.compareTo(o.total()) != 0) { Ui.error(this, "Amount must equal the total."); return; }
            Dao.pay(o.id(), a);
        }
        void unpay(Order o) {
            Map<String, String> v = Forms.ask(this, "Mark unpaid", "Reason", "");
            if (v != null) Dao.unpay(o.id(), v.get("Reason"));
        }
        void receipt(Order o) {
            if (!o.pay().equals("PAID")) { Ui.info(this, "This order has no receipt yet. Record the payment first."); return; }
            Ui.show(this, "Receipt " + o.receipt(), List.of("Order: " + o.no(), "Customer: " + o.customer(), "Service: " + o.service(),
                "Quantity: " + Model.n(o.qty()), "Total: " + Model.peso(o.total()), "Amount paid: " + Model.peso(o.total()), "Method: Cash", "Date: " + o.paid()));
        }
    }

    public static class Inventory extends TablePage<Stock> {
        public Inventory(User u) {
            super(u, "Inventory", -1, "Item", "Stock", "Unit", "Level");
            tool("Add item", false, this::add); onRow("Update stock", true, this::setStock); onRow("Record usage", true, this::use);
        }
        @Override List<Stock> fetch() { return Dao.stock(); }
        @Override Object[] row(Stock s) { return new Object[]{s.item(), s.stock(), s.unit(), s.low() ? "LOW" : "Good"}; }
        void add() {
            Map<String, String> v = Forms.ask(this, "Add item", "Item", "", "Unit", "", "Quantity", "", "Reorder", "");
            if (v != null) Dao.addStock(v.get("Item"), v.get("Unit"), v.get("Quantity"), v.get("Reorder"));
        }
        void setStock(Stock s) {
            Map<String, String> v = Forms.ask(this, "Update stock", "Quantity", String.valueOf(s.stock()));
            if (v != null) Dao.setStock(s.id(), v.get("Quantity"));
        }
        void use(Stock s) {
            Map<String, String> v = Forms.ask(this, "Record usage", "Quantity", "", "Date", new java.text.SimpleDateFormat("M/d/yyyy").format(new Date()));
            if (v != null) Dao.useStock(s.id(), v.get("Quantity"), v.get("Date"));
        }
    }

    public static class Dashboard extends Page {
        final JPanel body = Ui.clear(new BorderLayout(0, 16));
        public Dashboard(User u) {
            setOpaque(false); setLayout(new BorderLayout(0, 16)); setBorder(new EmptyBorder(24, 28, 24, 28));
            add(Ui.label("Dashboard", "title"), BorderLayout.NORTH); add(body, BorderLayout.CENTER);
        }
        @Override public void refresh() {
            Stats s;
            try { s = Dao.stats(); } catch (AppException e) { Ui.error(this, e.getMessage()); return; }
            body.removeAll();
            JPanel counts = Ui.clear(new GridLayout(1, 4, 16, 0));
            counts.add(count("Active orders", s.active())); counts.add(count("Ready for pickup", s.ready()));
            counts.add(count("Unpaid orders", s.unpaid())); counts.add(count("Low stock items", s.low()));
            JPanel lists = Ui.clear(new GridLayout(1, 2, 16, 0));
            lists.add(list("Low stock", s.lowItems())); lists.add(list("Recent orders", s.recent()));
            JPanel stack = Ui.clear(new BorderLayout(0, 16)); stack.add(counts, BorderLayout.NORTH); stack.add(lists, BorderLayout.CENTER);
            body.add(stack, BorderLayout.CENTER); body.revalidate(); body.repaint();
        }
        Ui.CssPanel count(String label, int n) {
            Ui.CssPanel c = Ui.panel(new GridLayout(2, 1, 0, 2), "card"); c.add(Ui.label(label, "muted")); c.add(Ui.label(String.valueOf(n), "big-num")); return c;
        }
        Ui.CssPanel list(String title, List<String> rows) {
            Ui.CssPanel c = Ui.panel(new BorderLayout(0, 8), "card"); c.add(Ui.label(title, "h3"), BorderLayout.NORTH);
            JPanel l = Ui.clear(new GridLayout(0, 1, 0, 4)); l.add(Ui.label(" ", "text"));
            l.removeAll(); if (rows.isEmpty()) l.add(Ui.label("None.", "muted")); else for (String r : rows) l.add(Ui.label(r, "text"));
            JPanel top = Ui.clear(new BorderLayout()); top.add(l, BorderLayout.NORTH); c.add(top, BorderLayout.CENTER); return c;
        }
    }
}
