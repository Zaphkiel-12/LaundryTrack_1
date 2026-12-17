package laundrytrack;

import java.math.BigDecimal;
import java.util.*;

public final class Model {
    private Model() {}
    public static final List<String> FLOW = List.of("RECEIVED", "WASHING", "DRYING", "FOLDING", "READY", "COMPLETED");

    public record User(int id, String email, String role, String name, Integer customerId) {
        public boolean admin() { return "admin".equals(role); }
    }
    public record Customer(int id, String name, String mobile, String address) {}
    public record Service(int id, String name, String unit, BigDecimal price) {}
    public record Item(String name, BigDecimal qty, BigDecimal price) {}
    public record Order(int id, String no, String customer, List<Item> items, BigDecimal qty, BigDecimal total,
                        String status, String pay, String receipt, String paid, List<String> history) {
        public String service() { StringJoiner j = new StringJoiner(", "); for (Item i : items) j.add(i.name()); return j.toString(); }
        public boolean active() { return !status.equals("COMPLETED") && !status.equals("CANCELLED"); }
    }
    public record Stock(int id, String item, String unit, int stock, int reorder) { public boolean low() { return stock <= reorder; } }
    public record Stats(int active, int ready, int unpaid, int low, List<String> lowItems, List<String> recent) {}

    public static String n(BigDecimal b) { return b.stripTrailingZeros().toPlainString(); }
    public static String peso(BigDecimal b) { return "\u20b1" + n(b); }
}
