package laundrytrack;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import laundrytrack.Model.*;

public final class Dao {
    private Dao() {}
    interface Sql<T> { T run(Connection c) throws SQLException; }
    interface Row<T> { T of(ResultSet r) throws SQLException; }

    static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("M/d/yyyy, h:mm:ss a", Locale.ENGLISH);
    static final String ORDER_SQL = "select o.*, cu.name cname from orders o join customers cu on cu.id=o.customer_id ";
    static String now() { return LocalDateTime.now().format(TS); }

    static <T> T db(Sql<T> f) {
        try (Connection c = Db.get()) { return f.run(c); }
        catch (AppException e) { throw e; }
        catch (SQLException e) { throw new AppException("Cannot use the database. Is MySQL running and laundrytrack.sql imported? (" + e.getMessage() + ")"); }
    }

    static void bind(PreparedStatement ps, Object[] a) throws SQLException { for (int i = 0; i < a.length; i++) ps.setObject(i + 1, a[i]); }
    static <T> List<T> list(Connection c, String sql, Row<T> f, Object... a) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, a);
            try (ResultSet r = ps.executeQuery()) { List<T> o = new ArrayList<>(); while (r.next()) o.add(f.of(r)); return o; }
        }
    }
    static <T> T one(Connection c, String sql, Row<T> f, Object... a) throws SQLException { List<T> l = list(c, sql, f, a); return l.isEmpty() ? null : l.get(0); }
    static int exec(Connection c, String sql, Object... a) throws SQLException { try (PreparedStatement ps = c.prepareStatement(sql)) { bind(ps, a); return ps.executeUpdate(); } }
    static long insert(Connection c, String sql, Object... a) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, a); ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) { k.next(); return k.getLong(1); }
        }
    }
    static int count(Connection c, String sql, Object... a) throws SQLException { return one(c, sql, r -> r.getInt(1), a); }
    static boolean mobileOk(String m) { return m != null && m.matches("09\\d{9}"); }

    // ---------- login and register ----------
    public static User login(String email, String pw) {
        return db(c -> {
            String e = email.trim().toLowerCase();
            String hash = one(c, "select password_hash from users where lower(email)=?", r -> r.getString(1), e);
            if (hash == null || !Pass.check(pw, hash)) throw new AppException("Wrong email or password. Try again.");
            return userByEmail(c, e);
        });
    }

    static User userByEmail(Connection c, String e) throws SQLException {
        return one(c, "select id,email,role,name,customer_id from users where lower(email)=?",
            r -> new User(r.getInt(1), r.getString(2), r.getString(3), r.getString(4), r.getObject(5) == null ? null : r.getInt(5)), e);
    }

    public static User register(String name, String mobile, String address, String email, String pw) {
        return db(c -> {
            String em = email.trim().toLowerCase(), nm = name.trim();
            if (nm.isEmpty() || address.trim().isEmpty() || !em.contains("@")) throw new AppException("Fill in your name, address and a valid email.");
            if (!mobileOk(mobile)) throw new AppException("Mobile must be 11 digits starting with 09.");
            if (pw.length() < 8) throw new AppException("Password must be at least 8 characters.");
            if (count(c, "select count(*) from users where lower(email)=?", em) > 0) throw new AppException("That email is already registered. Please log in.");
            Object[] old = one(c, "select id,mobile from customers where active=1 and lower(name)=lower(?)", r -> new Object[]{r.getInt(1), r.getString(2)}, nm);
            long cid;
            if (old != null) {
                if (!old[1].equals(mobile)) throw new AppException("A customer with this name already exists. Use the mobile number the shop has on file.");
                cid = (Integer) old[0];
            } else cid = insert(c, "insert into customers(name,mobile,address,active) values(?,?,?,1)", nm, mobile, address.trim());
            insert(c, "insert into users(email,password_hash,role,name,customer_id) values(?,?,'customer',?,?)", em, Pass.hash(pw), nm, cid);
            return userByEmail(c, em);
        });
    }

    static final Row<Customer> CUST = r -> new Customer(r.getInt("id"), r.getString("name"), r.getString("mobile"), r.getString("address"));

    public static List<Customer> customers() { return db(c -> list(c, "select * from customers where active=1 order by id", CUST)); }
    public static void addCustomer(String name, String mobile, String address) {
        if (name.isBlank()) throw new AppException("Enter the customer name.");
        if (!mobileOk(mobile)) throw new AppException("Mobile must be 11 digits starting with 09.");
        db(c -> insert(c, "insert into customers(name,mobile,address,active) values(?,?,?,1)", name.trim(), mobile, address.trim()));
    }
    public static void editCustomer(int id, String mobile, String address) {
        if (!mobileOk(mobile)) throw new AppException("Mobile must be 11 digits starting with 09.");
        db(c -> exec(c, "update customers set mobile=?, address=? where id=? and active=1", mobile, address.trim(), id));
    }
    public static void deleteCustomer(int id) {
        db(c -> {
            if (count(c, "select count(*) from orders where customer_id=? and status not in ('COMPLETED','CANCELLED')", id) > 0)
                throw new AppException("This customer has an active order and cannot be deleted.");
            return exec(c, "update customers set active=0 where id=?", id);
        });
    }

    static final Row<Service> SVC = r -> new Service(r.getInt("id"), r.getString("name"), r.getString("unit"), r.getBigDecimal("price"));
    public static List<Service> services() { return db(c -> list(c, "select * from services where active=1 order by id", SVC)); }

    static BigDecimal positive(String s, String msg) {
        try { BigDecimal b = new BigDecimal(s.trim()); if (b.signum() > 0) return b; } catch (Exception e) { /* fall through */ }
        throw new AppException(msg);
    }
    public static void addService(String name, String unit, String price) {
        if (name.isBlank()) throw new AppException("Enter the service name.");
        BigDecimal p = positive(price, "Price must be above 0.");
        db(c -> insert(c, "insert into services(name,unit,price,active) values(?,?,?,1)", name.trim(), unit, p));
    }
    public static void editService(int id, String name, String unit, String price) {
        if (name.isBlank()) throw new AppException("Enter the service name.");
        BigDecimal p = positive(price, "Price must be above 0.");
        db(c -> exec(c, "update services set name=?, unit=?, price=? where id=?", name.trim(), unit, p, id));
    }
    public static void deleteService(int id) { db(c -> exec(c, "update services set active=0 where id=?", id)); }

    static Order order(Connection c, ResultSet r) throws SQLException {
        int id = r.getInt("id");
        List<Item> items = list(c, "select service_name,qty,price from order_items where order_id=? order by id", x -> new Item(x.getString(1), x.getBigDecimal(2), x.getBigDecimal(3)), id);
        List<String> hist = list(c, "select text from order_history where order_id=? order by id", x -> x.getString(1), id);
        return new Order(id, r.getString("order_no"), r.getString("cname"), items, r.getBigDecimal("qty"), r.getBigDecimal("total"),
            r.getString("status"), r.getString("pay"), r.getString("receipt_no"), r.getString("paid_at"), hist);
    }

    public static List<Order> orders(User u) {
        return db(c -> u.admin() ? list(c, ORDER_SQL + "order by o.id", r -> order(c, r))
            : list(c, ORDER_SQL + "where o.customer_id=? order by o.id", r -> order(c, r), u.customerId()));
    }

    static Object[] guard(Connection c, User u, int id) throws SQLException {
        Object[] o = one(c, "select customer_id,status,pay,total,order_no from orders where id=?",
            r -> new Object[]{r.getInt(1), r.getString(2), r.getString(3), r.getBigDecimal(4), r.getString(5)}, id);
        if (o == null) throw new AppException("Order not found.");
        if (u != null && !u.admin() && !o[0].equals(u.customerId())) throw new AppException("Not allowed.");
        return o;
    }

    public static void createOrder(User u, String customerName, List<Item> lines) {
        if (lines.isEmpty()) throw new AppException("Add at least one service.");
        db(c -> {
            Integer cust = u.admin() ? one(c, "select id from customers where active=1 and lower(name)=lower(?)", r -> r.getInt(1), customerName) : u.customerId();
            if (cust == null) throw new AppException("Choose an existing customer.");
            List<Object[]> rows = new ArrayList<>(); BigDecimal total = BigDecimal.ZERO, qtyAll = BigDecimal.ZERO;
            for (Item l : lines) {
                if (l.qty().signum() <= 0) throw new AppException("Enter a quantity above 0.");
                BigDecimal price = one(c, "select price from services where active=1 and name=?", r -> r.getBigDecimal(1), l.name());
                if (price == null) throw new AppException("Service not found: " + l.name());
                rows.add(new Object[]{l.name(), l.qty(), price});
                total = total.add(l.qty().multiply(price)); qtyAll = qtyAll.add(l.qty());
            }
            c.setAutoCommit(false);
            try {
                long oid = insert(c, "insert into orders(order_no,customer_id,status,pay,total,qty) values(?,?,'RECEIVED','UNPAID',?,?)", "TMP" + System.nanoTime(), cust, total, qtyAll);
                exec(c, "update orders set order_no=? where id=?", String.format("LT-2026-%05d", oid), oid);
                for (Object[] r : rows) exec(c, "insert into order_items(order_id,service_name,qty,price) values(?,?,?,?)", oid, r[0], r[1], r[2]);
                c.commit();
            } catch (SQLException | RuntimeException e) { c.rollback(); throw e; }
            return null;
        });
    }

    public static void editOrder(User u, int id, Map<String, BigDecimal> qtys) {
        db(c -> {
            Object[] o = guard(c, u, id);
            if (!o[1].equals("RECEIVED")) throw new AppException("Only orders that are still RECEIVED can be edited.");
            for (Map.Entry<String, BigDecimal> e : qtys.entrySet()) {
                if (e.getValue().signum() <= 0) throw new AppException("Enter a quantity above 0.");
                exec(c, "update order_items set qty=? where order_id=? and service_name=?", e.getValue(), id, e.getKey());
            }
            return exec(c, "update orders set total=(select coalesce(sum(qty*price),0) from order_items where order_id=?), qty=(select coalesce(sum(qty),0) from order_items where order_id=?) where id=?", id, id, id);
        });
    }

    public static void cancel(User u, int id, String reason) {
        db(c -> {
            Object[] o = guard(c, u, id);
            if (!o[1].equals("RECEIVED")) throw new AppException("Only orders that are still RECEIVED can be cancelled.");
            if (reason.isBlank()) throw new AppException("Enter a reason for cancelling.");
            exec(c, "update orders set status='CANCELLED' where id=?", id);
            return exec(c, "insert into order_history(order_id,text) values(?,?)", id, "CANCELLED, " + now() + ": " + reason.trim());
        });
    }

    public static void next(int id) {
        db(c -> {
            Object[] o = guard(c, null, id);
            int i = Model.FLOW.indexOf((String) o[1]);
            if (i < 0 || i >= Model.FLOW.size() - 1) throw new AppException("This order cannot move to another step.");
            String nx = Model.FLOW.get(i + 1);
            exec(c, "update orders set status=? where id=?", nx, id);
            return exec(c, "insert into order_history(order_id,text) values(?,?)", id, nx + ", " + now());
        });
    }

    public static void pay(int id, BigDecimal amount) {
        db(c -> {
            Object[] o = guard(c, null, id);
            if (o[1].equals("CANCELLED")) throw new AppException("A cancelled order cannot be paid.");
            if (o[2].equals("PAID")) throw new AppException("This order is already paid.");
            if (amount.compareTo((BigDecimal) o[3]) != 0) throw new AppException("Amount must equal the total.");
            String no = (String) o[4];
            return exec(c, "update orders set pay='PAID', receipt_no=?, paid_at=? where id=?", "OR-2026-" + no.substring(no.length() - 5), now(), id);
        });
    }

    public static void unpay(int id, String reason) {
        db(c -> {
            Object[] o = guard(c, null, id);
            if (!o[2].equals("PAID")) throw new AppException("This order is not marked paid.");
            if (reason.isBlank()) throw new AppException("Enter a reason.");
            return exec(c, "update orders set pay='UNPAID', unpaid_reason=? where id=?", reason.trim(), id);
        });
    }

    static final Row<Stock> STK = r -> new Stock(r.getInt("id"), r.getString("item"), r.getString("unit"), r.getInt("stock"), r.getInt("reorder"));
    public static List<Stock> stock() { return db(c -> list(c, "select * from inventory order by id", STK)); }
    static int whole(String s, String msg) { if (s == null || !s.trim().matches("\\d{1,9}")) throw new AppException(msg); return Integer.parseInt(s.trim()); }
    public static void addStock(String item, String unit, String qty, String reorder) {
        if (item.isBlank() || unit.isBlank()) throw new AppException("Enter the item and its unit.");
        int q = whole(qty, "Use whole numbers, 0 or more."), r = whole(reorder, "Use whole numbers, 0 or more.");
        db(c -> insert(c, "insert into inventory(item,unit,stock,reorder) values(?,?,?,?)", item.trim(), unit.trim(), q, r));
    }
    public static void setStock(int id, String qty) {
        int q = whole(qty, "Use whole numbers, 0 or more.");
        db(c -> exec(c, "update inventory set stock=? where id=?", q, id));
    }
    public static void useStock(int id, String qty, String date) {
        int q = whole(qty, "Enter a quantity above 0.");
        if (q == 0) throw new AppException("Enter a quantity above 0.");
        db(c -> {
            if (exec(c, "update inventory set stock=stock-? where id=? and stock>=?", q, id, q) == 0) throw new AppException("Not enough stock.");
            return exec(c, "insert into inventory_usage(inventory_id,qty,used_on) values(?,?,?)", id, q, date);
        });
    }

    public static Stats stats() {
        return db(c -> new Stats(
            count(c, "select count(*) from orders where status not in ('COMPLETED','CANCELLED')"),
            count(c, "select count(*) from orders where status='READY'"),
            count(c, "select count(*) from orders where pay='UNPAID' and status<>'CANCELLED'"),
            count(c, "select count(*) from inventory where stock<=reorder"),
            list(c, "select item,stock,unit from inventory where stock<=reorder order by id", r -> r.getString(1) + ": " + r.getInt(2) + " " + r.getString(3)),
            list(c, "select order_no,status from orders order by id desc limit 5", r -> r.getString(1) + "  " + r.getString(2))));
    }
}
