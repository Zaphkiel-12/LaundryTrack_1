package laundrytrack;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.function.Function;
import javax.swing.SwingUtilities;
import laundrytrack.Model.*;
import laundrytrack.api.ApiClient;

/**
 * Everything the screens can ask the REST API for. The app has no database access of its own:
 * all rules (prices, totals, status steps, access) are checked by the API.
 */
public final class Api {
    private Api() {}

    /** Runs when the server says the login is no longer valid. */
    static Runnable onSessionEnd = () -> {};
    private static final int PAGE = 200;
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    // ---------- calling the API ----------
    private static <T> T call(Callable<T> c) {
        try { return Wait.run(c); }
        catch (AppException e) { throw e; }
        catch (ApiClient.ApiException e) {
            if (e.status == 401 && ApiClient.loggedIn()) {
                ApiClient.logout();
                SwingUtilities.invokeLater(onSessionEnd);
                throw new AppException("Your login has ended. Please log in again.");
            }
            throw new AppException(e.getMessage());
        }
        catch (java.net.http.HttpTimeoutException | java.net.ConnectException e) {
            throw new AppException("Cannot reach the LaundryTrack server. Start MySQL and start-api.bat, then try again.");
        }
        catch (Exception e) { throw new AppException("Something went wrong: " + e.getMessage()); }
    }
    private static JsonObject get(String path) { return call(() -> ApiClient.get(path)); }
    private static JsonObject post(String path, Object... body) { return call(() -> ApiClient.post(path, json(body))); }
    private static JsonObject patch(String path, Object... body) { return call(() -> ApiClient.patch(path, json(body))); }

    /** json("name", "Ana", "price", 45) */
    private static JsonObject json(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i < kv.length; i += 2) {
            String k = (String) kv[i]; Object v = kv[i + 1];
            if (v instanceof JsonElement e) o.add(k, e);
            else if (v instanceof Number n) o.addProperty(k, n);
            else if (v instanceof Boolean b) o.addProperty(k, b);
            else if (v != null) o.addProperty(k, v.toString());
        }
        return o;
    }
    private static <T> List<T> list(JsonElement data, Function<JsonObject, T> f) {
        List<T> out = new ArrayList<>(); for (JsonElement e : data.getAsJsonArray()) out.add(f.apply(e.getAsJsonObject())); return out;
    }
    /** Reads every page of a list. */
    private static <T> List<T> all(String path, Function<JsonObject, T> f) {
        return call(() -> {
            List<T> out = new ArrayList<>();
            for (int offset = 0; ; offset += PAGE) {
                List<T> page = list(ApiClient.get(path + "?limit=" + PAGE + "&offset=" + offset).get("data"), f);
                out.addAll(page);
                if (page.size() < PAGE) return out;
            }
        });
    }
    private static boolean has(JsonObject o, String k) { return o.has(k) && !o.get(k).isJsonNull(); }
    private static String str(JsonObject o, String k) { return has(o, k) ? o.get(k).getAsString() : ""; }
    private static BigDecimal dec(JsonObject o, String k) { return o.get(k).getAsBigDecimal(); }
    private static int id(JsonObject o) { return o.get("id").getAsInt(); }
    private static String when(JsonObject o, String k) { return has(o, k) ? WHEN.format(Instant.parse(str(o, k))) : ""; }

    // ---------- checks made before sending ----------
    static BigDecimal number(String s, String msg) {
        try { return new BigDecimal(s.trim()); } catch (NumberFormatException e) { throw new AppException(msg); }
    }
    static BigDecimal positive(String s, String msg) {
        BigDecimal b = number(s, msg); if (b.signum() <= 0) throw new AppException(msg); return b;
    }
    private static String need(String s, String msg) { if (s.isBlank()) throw new AppException(msg); return s.trim(); }
    private static String mobile(String s) {
        if (!s.trim().matches("09\\d{9}")) throw new AppException("Mobile must be 11 digits starting with 09.");
        return s.trim();
    }
    static String date(String s) {
        try { return LocalDate.parse(s.trim()).toString(); }
        catch (java.time.DateTimeException e) { throw new AppException("Write the date like " + LocalDate.now() + "."); }
    }

    // ---------- login and register ----------
    public static User login(String email, String pw) {
        need(email, "Enter your email."); if (pw.isEmpty()) throw new AppException("Enter your password.");
        JsonObject u = call(() -> ApiClient.login(email.trim(), pw));
        return new User(id(u), str(u, "email"), str(u, "role"), str(u, "full_name"), has(u, "customer_id") ? u.get("customer_id").getAsInt() : null);
    }
    public static User register(String name, String mobile, String address, String email, String pw, boolean consent) {
        String requiredName = need(name, "Enter your full name.");
        String requiredEmail = need(email, "Enter your email.");
        JsonObject body = json("full_name", requiredName, "address", address.trim(),
            "email", requiredEmail, "password", pw, "consent", consent);
        if (!mobile.trim().isEmpty()) body.addProperty("mobile_number", mobile(mobile));
        if (pw.length() < 8) throw new AppException("Password must be at least 8 characters.");
        if (!consent) throw new AppException("Please agree to the use of your data to continue.");
        call(() -> ApiClient.register(body));
        return login(email, pw);
    }

    // ---------- customers ----------
    private static Customer customer(JsonObject o) { return new Customer(id(o), str(o, "full_name"), str(o, "mobile_number"), str(o, "address"), str(o, "email")); }
    private static Object[] customerBody(String name, String mobile, String address) {
        return new Object[]{"full_name", need(name, "Enter the name."), "mobile_number", mobile(mobile), "address", address.trim()};
    }
    public static List<Customer> customers() { return all("/customers", Api::customer); }
    public static Customer customer(int id) { return customer(get("/customers/" + id)); }
    public static List<Order> customerOrders(int id) { return list(get("/customers/" + id).get("orders"), Api::order); }
    public static void addCustomer(String name, String mobile, String address) { post("/customers", customerBody(name, mobile, address)); }
    public static void editCustomer(int id, String name, String mobile, String address) { patch("/customers/" + id, customerBody(name, mobile, address)); }
    public static void editMyProfile(String name, String mobile, String address) { patch("/customers/me", customerBody(name, mobile, address)); }
    public static void deleteCustomer(int id) { call(() -> ApiClient.delete("/customers/" + id)); }

    // ---------- services ----------
    private static Object[] serviceBody(String name, String unit, String price) {
        return new Object[]{"name", need(name, "Enter the service name."), "unit", unit, "price", positive(price, "Price must be a number above 0.")};
    }
    public static List<Service> services() { return list(get("/services").get("data"), o -> new Service(id(o), str(o, "name"), str(o, "unit"), dec(o, "price"))); }
    public static void addService(String name, String unit, String price) { post("/services", serviceBody(name, unit, price)); }
    public static void editService(int id, String name, String unit, String price) { patch("/services/" + id, serviceBody(name, unit, price)); }
    public static void deleteService(int id) { call(() -> ApiClient.delete("/services/" + id)); }

    // ---------- orders and status ----------
    private static Order order(JsonObject o) {
        return new Order(id(o), str(o, "order_no"), str(o, "customer_name"), str(o, "services"), dec(o, "total_amount"),
            str(o, "status"), str(o, "payment_status"), when(o, "created_at"));
    }
    private static Item item(JsonObject o) {
        return new Item(has(o, "service_id") ? o.get("service_id").getAsInt() : 0, str(o, "service_name"), str(o, "unit"),
            dec(o, "quantity"), dec(o, "unit_price"), dec(o, "subtotal"));
    }
    private static JsonArray items(Map<Integer, BigDecimal> qtys) {
        if (qtys.isEmpty()) throw new AppException("Enter a quantity for at least one service.");
        JsonArray a = new JsonArray(); qtys.forEach((sid, q) -> a.add(json("service_id", sid, "quantity", q))); return a;
    }
    public static List<Order> orders() { return all("/orders", Api::order); }
    public static OrderDetail order(int id) {
        JsonObject o = get("/orders/" + id);
        return new OrderDetail(order(o), list(o.get("items"), Api::item), str(o, "remarks"), when(o, "pickup_date"));
    }
    public static List<History> history(int id) {
        return list(get("/orders/" + id + "/history").get("data"), o -> new History(str(o, "status"), str(o, "remarks"), str(o, "updated_by"), when(o, "changed_at")));
    }
    /** customerId is null when a customer orders for themselves. Returns the new order. */
    public static Order createOrder(Integer customerId, Map<Integer, BigDecimal> qtys, String remarks) {
        return order(post("/orders", "customer_id", customerId, "items", items(qtys), "remarks", remarks.trim()));
    }
    public static void editOrder(int id, Map<Integer, BigDecimal> qtys, String remarks) { patch("/orders/" + id, "items", items(qtys), "remarks", remarks.trim()); }
    /** Returns what happened to the SMS: sent, pending, failed, disabled, no_mobile or not_applicable. */
    public static String setStatus(int id, String status) { return str(patch("/orders/" + id + "/status", "status", status), "sms"); }
    public static String cancel(int id, String reason) {
        return str(patch("/orders/" + id + "/status", "status", "Cancelled", "reason", need(reason, "Enter a reason for cancelling.")), "sms");
    }

    // ---------- payments ----------
    private static Payment payment(JsonObject o) {
        return new Payment(id(o), str(o, "receipt_no"), o.get("order_id").getAsInt(), str(o, "order_no"), str(o, "customer_name"),
            dec(o, "amount"), when(o, "payment_date"), str(o, "status"));
    }
    public static List<Payment> payments() { return all("/payments", Api::payment); }
    /** Payments from one date to another, with the count and total computed by the server. */
    public static Sales sales(String from, String to) {
        String q = "/payments?from=" + date(from) + "&to=" + date(to) + "&limit=" + PAGE + "&offset=";
        return call(() -> {
            List<Payment> out = new ArrayList<>();
            for (int offset = 0; ; offset += PAGE) {
                JsonObject r = ApiClient.get(q + offset);
                List<Payment> page = list(r.get("data"), Api::payment); out.addAll(page);
                if (page.size() < PAGE) {
                    JsonObject s = r.getAsJsonObject("sales");
                    return new Sales(out, s.get("count").getAsInt(), dec(s, "total"));
                }
            }
        });
    }
    public static int pay(int orderId, String amount, String date) {
        return id(post("/orders/" + orderId + "/payments", "amount", positive(amount, "Amount must be a number above 0."), "payment_date", date(date)));
    }
    public static void unpay(int paymentId, String reason) { patch("/payments/" + paymentId, "status", "Unpaid", "reason", need(reason, "Enter a reason.")); }
    public static Receipt receipt(int paymentId) {
        JsonObject o = get("/payments/" + paymentId + "/receipt");
        return new Receipt(str(o, "receipt_no"), str(o, "order_no"), str(o, "customer"), list(o.get("items"), Api::item),
            dec(o, "total"), dec(o, "amount_paid"), str(o, "method"), when(o, "date"));
    }

    // ---------- inventory ----------
    private static BigDecimal stockNumber(String s) {
        BigDecimal b = number(s, "Use numbers, 0 or more."); if (b.signum() < 0) throw new AppException("Use numbers, 0 or more."); return b;
    }
    private static Object[] stockBody(String item, String unit, String qty, String reorder) {
        return new Object[]{"name", need(item, "Enter the item."), "unit", need(unit, "Enter the unit."), "quantity", stockNumber(qty), "reorder_level", stockNumber(reorder)};
    }
    public static List<Stock> stock() {
        return list(get("/inventory-items").get("data"), o -> new Stock(id(o), str(o, "name"), str(o, "unit"), dec(o, "quantity"), dec(o, "reorder_level"), o.get("low_stock").getAsBoolean()));
    }
    public static void addStock(String item, String unit, String qty, String reorder) { post("/inventory-items", stockBody(item, unit, qty, reorder)); }
    public static void editStock(int id, String item, String unit, String qty, String reorder) { patch("/inventory-items/" + id, stockBody(item, unit, qty, reorder)); }
    public static void useStock(int id, String qty, String date) {
        post("/inventory-items/" + id + "/usages", "quantity", positive(qty, "Enter a quantity above 0."), "usage_date", date(date));
    }

    // ---------- staff accounts ----------
    public static List<Staff> staff() { return list(get("/users/staff").get("data"), o -> new Staff(id(o), str(o, "full_name"), str(o, "email"), o.get("is_active").getAsBoolean())); }
    public static void addStaff(String name, String email, String pw) {
        post("/users/staff", "full_name", need(name, "Enter the name."), "email", need(email, "Enter the email."), "password", pw);
    }
    public static void setStaffActive(int id, boolean active) { patch("/users/" + id, "is_active", active); }
    public static void resetStaffPassword(int id, String pw) { patch("/users/" + id, "new_password", pw); }

    /** Sales grouped by day, newest first: day -> {number of payments, total}. */
    static Map<String, BigDecimal[]> byDay(List<Payment> payments) {
        Map<String, BigDecimal[]> days = new LinkedHashMap<>();
        payments.stream().filter(p -> p.status().equals("Paid")).sorted((a, b) -> b.date().compareTo(a.date()))
            .forEach(p -> days.merge(p.date().substring(0, 10), new BigDecimal[]{BigDecimal.ONE, p.amount()},
                (x, y) -> new BigDecimal[]{x[0].add(y[0]), x[1].add(y[1])}));
        return days;
    }
}
