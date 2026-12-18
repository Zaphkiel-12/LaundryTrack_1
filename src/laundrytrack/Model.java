package laundrytrack;

import java.math.BigDecimal;
import java.util.List;

/** The data the screens show, as the REST API sends it. */
public final class Model {
    private Model() {}
    public static final List<String> FLOW = List.of("Received", "Washing", "Drying", "Folding", "Ready for Pickup", "Completed");

    public record User(int id, String email, String role, String name, Integer customerId) {
        /** Admin and Staff are one role in the SRS. */
        public boolean admin() { return "admin_staff".equals(role); }
    }
    public record Customer(int id, String name, String mobile, String address, String email) {}
    public record Service(int id, String name, String unit, BigDecimal price) {}
    public record Item(int serviceId, String name, String unit, BigDecimal qty, BigDecimal price, BigDecimal subtotal) {}
    public record Order(int id, String no, String customer, String services, BigDecimal total, String status, String pay, String created) {
        public boolean active() { return !status.equals("Completed") && !status.equals("Cancelled"); }
        public boolean unpaid() { return pay.equals("Unpaid") && !status.equals("Cancelled"); }
        /** The next allowed status, or null when there is none. */
        public String next() { int i = FLOW.indexOf(status); return i < 0 || i == FLOW.size() - 1 ? null : FLOW.get(i + 1); }
    }
    public record OrderDetail(Order order, List<Item> items, String remarks, String pickup) {}
    public record History(String status, String remarks, String by, String when) {}
    public record Payment(int id, String receipt, int orderId, String orderNo, String customer, BigDecimal amount, String date, String status) {}
    public record Sales(List<Payment> payments, int count, BigDecimal total) {}
    public record Receipt(String no, String orderNo, String customer, List<Item> items, BigDecimal total, BigDecimal paid, String method, String date) {}
    public record Stock(int id, String item, String unit, BigDecimal stock, BigDecimal reorder, boolean low) {}
    public record Staff(int id, String name, String email, boolean active) {}

    public static String n(BigDecimal b) { return b.signum() == 0 ? "0" : b.stripTrailingZeros().toPlainString(); }
    public static String peso(BigDecimal b) { return "\u20b1" + money(b); }
    public static String money(BigDecimal b) { return String.format(java.util.Locale.ENGLISH, "%,.2f", b); }
}
