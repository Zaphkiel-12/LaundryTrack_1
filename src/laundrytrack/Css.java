package laundrytrack;

import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.border.Border;

public final class Css {
    private Css() {}

    public static final class Style {
        public Color bg, fg = new Color(0x0C2154), border;
        public int borderW, radius, size = 14, pt, pr, pb, pl;
        public boolean bold;
        public String family = "Segoe UI";
        public Font font() { return new Font(family, bold ? Font.BOLD : Font.PLAIN, size); }
        public Border padding() { return BorderFactory.createEmptyBorder(pt, pl, pb, pr); }
    }

    private static final Map<String, Map<String, String>> RULES = new HashMap<>();
    private static final Map<String, Style> CACHE = new HashMap<>();

    static {
        try (InputStream in = Css.class.getResourceAsStream("laundrytrack.css")) {
            if (in != null) parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            else System.err.println("laundrytrack.css not found next to the classes.");
        } catch (IOException e) { e.printStackTrace(); }
    }

    private static void parse(String css) {
        css = css.replaceAll("(?s)/\\*.*?\\*/", "");
        Matcher m = Pattern.compile("([^{}]+)\\{([^}]*)\\}").matcher(css);
        while (m.find()) {
            Map<String, String> props = new HashMap<>();
            for (String d : m.group(2).split(";")) {
                int i = d.indexOf(':');
                if (i > 0) props.put(d.substring(0, i).trim().toLowerCase(), d.substring(i + 1).trim());
            }
            for (String sel : m.group(1).split(",")) RULES.computeIfAbsent(sel.trim(), k -> new HashMap<>()).putAll(props);
        }
    }

    /** state is "", "hover" or "focus". Later classes win over earlier ones. */
    public static Style of(String state, String... classes) {
        String key = state + "|" + String.join(" ", classes);
        Style cached = CACHE.get(key);
        if (cached != null) return cached;
        Map<String, String> p = new HashMap<>();
        for (String cl : classes) { Map<String, String> r = RULES.get("." + cl); if (r != null) p.putAll(r); }
        if (!state.isEmpty())
            for (String cl : classes) { Map<String, String> r = RULES.get("." + cl + ":" + state); if (r != null) p.putAll(r); }
        Style s = build(p);
        CACHE.put(key, s);
        return s;
    }

    private static Style build(Map<String, String> p) {
        Style s = new Style();
        if (p.containsKey("background")) s.bg = color(p.get("background"));
        if (p.containsKey("color")) { Color c = color(p.get("color")); if (c != null) s.fg = c; }
        if (p.containsKey("border")) {
            for (String t : p.get("border").split("\\s+")) {
                if (t.endsWith("px")) s.borderW = px(t);
                else if (t.startsWith("#")) s.border = color(t);
            }
        }
        if (p.containsKey("border-radius")) s.radius = px(p.get("border-radius"));
        if (p.containsKey("font-size")) s.size = px(p.get("font-size"));
        if (p.containsKey("font-weight")) s.bold = p.get("font-weight").equalsIgnoreCase("bold");
        if (p.containsKey("font-family")) s.family = p.get("font-family").replace("\"", "");
        if (p.containsKey("padding")) {
            String[] v = p.get("padding").trim().split("\\s+");
            int a = px(v[0]), b = v.length > 1 ? px(v[1]) : a, c = v.length > 2 ? px(v[2]) : a, d = v.length > 3 ? px(v[3]) : b;
            s.pt = a; s.pr = b; s.pb = c; s.pl = d;
        }
        return s;
    }

    private static int px(String t) { try { return Integer.parseInt(t.replace("px", "").trim()); } catch (NumberFormatException e) { return 0; } }

    private static Color color(String t) {
        t = t.trim();
        if (t.equalsIgnoreCase("transparent")) return new Color(0, 0, 0, 0);
        if (t.equalsIgnoreCase("white")) return Color.WHITE;
        if (t.startsWith("#")) {
            String h = t.substring(1);
            if (h.length() == 3) h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
            try { return new Color(Integer.parseInt(h, 16)); } catch (NumberFormatException e) { return null; }
        }
        return null;
    }
}
