package roboj.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import roboj.anim.Curve;
import roboj.anim.Physics;

/**
 * Reader for RoboJ's CSS subset: {@code .class} and {@code Component} selectors,
 * {@code :active/:disabled/:focus/:checked}, variables in {@code :root} and
 * {@code @media (prefers-color-scheme: dark)}, and {@code @keyframes}. Anything unsupported is an error, never ignored.
 */
final class Css {
    record Decl(Prop prop, String value, String where) {}

    record Rule(String type, String cls, String state, List<Decl> decls) {
        boolean matches(String componentType, Set<String> classes, Set<String> states) {
            return (type == null || type.equals(componentType))
                    && (cls == null || classes.contains(cls))
                    && (state == null || states.contains(state));
        }
    }

    /** What changes at a point of a {@code @keyframes}, from 0 to 1. */
    record Frame(double at, List<Decl> decls) {}

    /** A {@code @keyframes}. {@code source} is its text, to know if it changed. */
    record Keyframes(List<Frame> frames, String source) {}

    final List<Rule> rules = new ArrayList<>();
    final Map<String, String> light = new HashMap<>();
    final Map<String, String> dark = new HashMap<>();
    final Map<String, Keyframes> keyframes = new HashMap<>();

    private static final Set<String> STATES = Set.of("active", "disabled", "focus", "checked");

    private static final String NAME = "[A-Za-z_-][\\w-]*";

    private String src;
    private String file;
    private int pos;

    static Css parse(String file, String source) {
        Css css = new Css();
        css.append(file, source);
        return css;
    }

    void append(String fileName, String source) {
        src = stripComments(source);
        file = fileName;
        pos = 0;
        block(false, false);
    }

    /** Reads {@code padding: 16; gap: 12}, as in {@code style("...")}. */
    static List<Decl> inline(String source) {
        Css css = new Css();
        css.src = source;
        css.file = "style(\"" + source + "\")";
        return css.declarations(false);
    }

    private static String stripComments(String s) {
        StringBuilder out = new StringBuilder(s);
        int i = 0;
        while ((i = out.indexOf("/*", i)) >= 0) {
            int end = out.indexOf("*/", i + 2);
            if (end < 0) end = out.length() - 2;
            for (int k = i; k < end + 2; k++) if (out.charAt(k) != '\n') out.setCharAt(k, ' ');
        }
        return out.toString();
    }

    private String where(int at) {
        if (file.startsWith("style(")) return file;
        int line = 1;
        for (int i = 0; i < at && i < src.length(); i++) if (src.charAt(i) == '\n') line++;
        return file + ":" + line;
    }

    private CssException error(int at, String message) {
        return new CssException(where(at) + "  " + message);
    }

    private void space() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++;
    }

    private void block(boolean nested, boolean darkMode) {
        while (true) {
            space();
            if (pos >= src.length()) {
                if (nested) throw error(pos, "missing a closing brace }");
                return;
            }
            if (src.charAt(pos) == '}') {
                if (!nested) throw error(pos, "extra closing brace }");
                pos++;
                return;
            }
            int start = pos;
            int open = src.indexOf('{', pos);
            if (open < 0) throw error(start, "expected {");
            String selector = src.substring(start, open).trim();
            pos = open + 1;
            if (selector.startsWith("@media")) {
                String query = selector.replaceAll("\\s+", "");
                if (!query.equals("@media(prefers-color-scheme:dark)")) {
                    throw error(start, "only @media (prefers-color-scheme: dark) is supported");
                }
                block(true, true);
            } else if (selector.startsWith("@keyframes")) {
                if (darkMode) throw error(start, "inside @media you can only redefine variables in :root");
                keyframes(selector.substring(10).trim(), start);
            } else if (selector.startsWith("@")) {
                throw error(start, selector.split("\\s")[0] + " is not supported");
            } else if (selector.equals(":root")) {
                variables(darkMode ? dark : light);
            } else {
                if (darkMode) throw error(start, "inside @media you can only redefine variables in :root");
                List<Decl> decls = declarations(true);
                for (String one : selector.split(",")) rules.add(rule(one.trim(), start, decls));
            }
        }
    }

    private void keyframes(String name, int start) {
        if (!name.matches(NAME)) throw error(start, "@keyframes needs a name: @keyframes pulse { ... }");
        List<Frame> frames = new ArrayList<>();
        while (true) {
            space();
            if (pos >= src.length()) throw error(start, "missing a closing brace } in @keyframes " + name);
            if (src.charAt(pos) == '}') break;
            int at = pos, end = pos;
            while (end < src.length() && "{};".indexOf(src.charAt(end)) < 0) end++;
            String points = src.substring(at, end).trim();
            if (end >= src.length() || src.charAt(end) != '{') throw error(at, "expected from, to or a percentage, but found \"" + points + "\"");
            pos = end + 1;
            List<Decl> decls = declarations(true);
            for (Decl d : decls) if (!ANIMATABLE.contains(d.prop)) throw new CssException(d.where + "  " + d.prop.css + CAN_MOVE);
            for (String p : points.split(",")) frames.add(new Frame(point(p.trim(), at), decls));
        }
        pos++;
        if (frames.isEmpty()) throw error(start, "@keyframes " + name + " is empty");
        frames.sort(java.util.Comparator.comparingDouble(Frame::at));
        keyframes.put(name, new Keyframes(frames, src.substring(start, pos).replaceAll("\\s+", " ")));
    }

    private double point(String p, int at) {
        if (p.equals("from")) return 0;
        if (p.equals("to")) return 1;
        if (p.matches("\\d+(\\.\\d+)?%")) {
            double v = Double.parseDouble(p.substring(0, p.length() - 1)) / 100;
            if (v <= 1) return v;
        }
        throw error(at, "expected from, to or a percentage up to 100%, but found \"" + p + "\"");
    }

    private Rule rule(String selector, int at, List<Decl> decls) {
        if (selector.matches(".*[\\s>+~].*")) {
            throw error(at, "\"" + selector + "\": nested selectors are not supported; use a class");
        }
        String rest = selector, state = null, type = null, cls = null;
        int colon = rest.indexOf(':');
        if (colon >= 0) {
            state = rest.substring(colon + 1);
            rest = rest.substring(0, colon);
            if (!STATES.contains(state)) {
                throw error(at, ":" + state + " is not supported. Use :active, :disabled, :focus or :checked");
            }
        }
        int dot = rest.indexOf('.');
        if (dot >= 0) {
            cls = rest.substring(dot + 1);
            rest = rest.substring(0, dot);
        }
        if (!rest.isEmpty()) type = rest;
        if ((cls != null && !cls.matches("[\\w-]+")) || (type != null && !type.matches("[A-Z]\\w*")) || (cls == null && type == null)) {
            throw error(at, "unsupported selector: \"" + selector + "\". Use .class or the name of a component");
        }
        return new Rule(type, cls, state, decls);
    }

    private void variables(Map<String, String> into) {
        for (String[] d : pairs(true)) {
            if (!d[0].startsWith("--")) throw new CssException(d[2] + "  :root only takes variables, such as --primary");
            into.put(d[0], d[1]);
        }
    }

    private List<String[]> pairs(boolean closed) {
        List<String[]> out = new ArrayList<>();
        while (true) {
            space();
            if (pos >= src.length()) {
                if (closed) throw error(pos, "missing a closing brace }");
                return out;
            }
            char c = src.charAt(pos);
            if (c == '}') {
                pos++;
                return out;
            }
            if (c == ';') {
                pos++;
                continue;
            }
            int start = pos, end = pos;
            while (end < src.length() && src.charAt(end) != ';' && src.charAt(end) != '}') end++;
            String text = src.substring(start, end);
            int colon = text.indexOf(':');
            if (colon < 0) throw error(start, "expected \"property: value\" but found \"" + text.trim() + "\"");
            out.add(new String[] {text.substring(0, colon).trim(), text.substring(colon + 1).trim(), where(start)});
            pos = end;
        }
    }

    private List<Decl> declarations(boolean closed) {
        List<Decl> out = new ArrayList<>();
        for (String[] d : pairs(closed)) {
            expand(d[0], d[1], d[2], out);
        }
        // Validate now whatever does not depend on variables, to report the error with its line.
        for (Decl d : out) if (!d.value.contains("var(")) value(d, Map.of());
        return out;
    }

    private static void expand(String name, String value, String where, List<Decl> out) {
        switch (name) {
            case "background" -> out.add(new Decl(Prop.BACKGROUND_COLOR, value, where));
            case "padding", "margin" -> {
                String[] v = value.split("\\s+");
                if (v.length > 4 || value.isEmpty()) throw new CssException(where + "  " + name + " takes 1 to 4 values");
                String top = v[0], right = v.length > 1 ? v[1] : top, bottom = v.length > 2 ? v[2] : top, left = v.length > 3 ? v[3] : right;
                String prefix = name.toUpperCase(Locale.ROOT);
                out.add(new Decl(Prop.valueOf(prefix + "_TOP"), top, where));
                out.add(new Decl(Prop.valueOf(prefix + "_RIGHT"), right, where));
                out.add(new Decl(Prop.valueOf(prefix + "_BOTTOM"), bottom, where));
                out.add(new Decl(Prop.valueOf(prefix + "_LEFT"), left, where));
            }
            case "border" -> {
                if (value.equals("none")) {
                    out.add(new Decl(Prop.BORDER_WIDTH, "0", where));
                    return;
                }
                String[] v = value.split("\\s+", 3);
                if (v.length != 3 || !v[1].equals("solid")) throw new CssException(where + "  border is written \"1px solid color\"");
                out.add(new Decl(Prop.BORDER_WIDTH, v[0], where));
                out.add(new Decl(Prop.BORDER_COLOR, v[2], where));
            }
            default -> {
                Prop p = Prop.byCss(name);
                if (p == null) throw new CssException(where + "  \"" + name + "\" is not supported." + hint(name));
                out.add(new Decl(p, value, where));
            }
        }
    }

    private static String hint(String name) {
        if (name.equals("display") || name.startsWith("grid")) return " Use Row, Column or flex-wrap.";
        if (name.equals("float") || name.equals("position")) return " Use Row and Column.";
        if (name.startsWith("animation-")) return " Write it all in animation: pulse 1s ease infinite.";
        if (name.startsWith("transition-")) return " Write it all in transition: opacity 200ms ease.";
        List<String> all = new ArrayList<>(List.of("background", "padding", "margin", "border"));
        for (Prop p : Prop.values()) all.add(p.css);
        String best = closest(name, all);
        return best == null ? "" : " Did you mean " + best + "?";
    }

    static String closest(String name, Iterable<String> options) {
        String best = null;
        int bestDistance = Math.max(2, name.length() / 3) + 1;
        for (String o : options) {
            int d = distance(name, o);
            if (d < bestDistance) {
                bestDistance = d;
                best = o;
            }
        }
        return best;
    }

    private static int distance(String a, String b) {
        int[] row = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) row[j] = j;
        for (int i = 1; i <= a.length(); i++) {
            int diagonal = row[0];
            row[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int next = Math.min(Math.min(row[j], row[j - 1]) + 1, diagonal + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                diagonal = row[j];
                row[j] = next;
            }
        }
        return row[b.length()];
    }

    // ---- values ----

    static Object value(Decl d, Map<String, String> vars) {
        String v = resolve(d.value, vars, d.where, 0);
        try {
            return switch (d.prop.kind) {
                case LENGTH -> length(v);
                case SIZE -> v.endsWith("%")
                        ? new Style.Size(Float.parseFloat(v.substring(0, v.length() - 1)), true)
                        : new Style.Size(length(v), false);
                case RATIO -> ratio(v);
                case NUMBER -> Float.parseFloat(v);
                case COLOR -> color(v);
                case WEIGHT -> switch (v) {
                    case "normal" -> 400;
                    case "bold" -> 700;
                    default -> Integer.parseInt(v);
                };
                case KEYWORD -> keyword(d.prop, v);
                case SHADOW -> shadow(v);
                case TRANSFORM -> transform(v);
                case TRANSITION -> transitions(v);
                case ANIMATION -> animations(v);
            };
        } catch (IllegalArgumentException e) {
            String detail = e.getMessage() == null || e instanceof NumberFormatException ? "" : " (" + e.getMessage() + ")";
            throw new CssException(d.where + "  invalid value for " + d.prop.css + ": \"" + v + "\"" + detail);
        }
    }

    static String resolve(String value, Map<String, String> vars, String where, int depth) {
        int i = value.indexOf("var(");
        if (i < 0) return value;
        int end = value.indexOf(')', i);
        if (end < 0 || depth > 20) throw new CssException(where + "  malformed var(): " + value);
        String name = value.substring(i + 4, end).trim();
        String found = vars.get(name);
        if (found == null) {
            String near = closest(name, vars.keySet());
            throw new CssException(where + "  the variable " + name + " does not exist." + (near == null ? "" : " Did you mean " + near + "?"));
        }
        return resolve(value.substring(0, i) + found + value.substring(end + 1), vars, where, depth + 1);
    }

    /** {@code 16 / 9}, or how many times wider than tall. */
    private static float ratio(String v) {
        float r = 0;
        try {
            String[] p = v.split("/", -1);
            if (p.length <= 2) r = Float.parseFloat(p[0]) / (p.length == 2 ? Float.parseFloat(p[1]) : 1);
        } catch (NumberFormatException e) {
            // Explained below.
        }
        if (!(r > 0) || Float.isInfinite(r)) throw new IllegalArgumentException("write it as \"16 / 9\"");
        return r;
    }

    private static float length(String v) {
        String n = v.endsWith("px") ? v.substring(0, v.length() - 2) : v;
        return Float.parseFloat(n);
    }

    private static final Map<Prop, Set<String>> WORDS = Map.of(
            Prop.ALIGN_ITEMS, Set.of("stretch", "flex-start", "center", "flex-end"),
            Prop.ALIGN_SELF, Set.of("stretch", "flex-start", "center", "flex-end"),
            Prop.JUSTIFY_CONTENT, Set.of("flex-start", "center", "flex-end", "space-between", "space-around"),
            Prop.FLEX_WRAP, Set.of("nowrap", "wrap"),
            Prop.TEXT_ALIGN, Set.of("left", "center", "right"),
            Prop.TEXT_DECORATION, Set.of("none", "line-through", "underline"),
            Prop.OBJECT_FIT, Set.of("cover", "contain"));

    private static String keyword(Prop p, String v) {
        Set<String> valid = WORDS.get(p);
        if (!valid.contains(v)) throw new IllegalArgumentException("use " + String.join(", ", new java.util.TreeSet<>(valid)));
        return v;
    }

    private static final Map<String, Integer> NAMES = Map.of(
            "transparent", 0, "white", 0xFFFFFFFF, "black", 0xFF000000, "red", 0xFFEF4444, "green", 0xFF22C55E,
            "blue", 0xFF3B82F6, "gray", 0xFF6B7280, "orange", 0xFFF97316, "yellow", 0xFFEAB308, "purple", 0xFFA855F7);

    static int color(String v) {
        Integer named = NAMES.get(v);
        if (named != null) return named;
        if (v.startsWith("#")) {
            String h = v.substring(1);
            if (h.length() == 3) h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
            if (h.length() == 6) return 0xFF000000 | Integer.parseInt(h, 16);
            if (h.length() == 8) return Integer.parseInt(h.substring(6), 16) << 24 | Integer.parseInt(h.substring(0, 6), 16);
        }
        if (v.startsWith("rgb") && v.endsWith(")")) {
            String[] p = v.substring(v.indexOf('(') + 1, v.length() - 1).split("[,\\s/]+");
            if (p.length >= 3) {
                int a = p.length > 3 ? Math.round(Float.parseFloat(p[3]) * 255) : 255;
                return a << 24 | Integer.parseInt(p[0]) << 16 | Integer.parseInt(p[1]) << 8 | Integer.parseInt(p[2]);
            }
        }
        throw new IllegalArgumentException("unknown color");
    }

    /** Splits by the given character without breaking what is inside parentheses. */
    private static List<String> split(String v, char separator) {
        List<String> out = new ArrayList<>();
        int depth = 0, start = 0;
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c == '(') depth++;
            if (c == ')') depth--;
            if (c == separator && depth == 0) {
                if (i > start) out.add(v.substring(start, i).trim());
                start = i + 1;
            }
        }
        if (start < v.length()) out.add(v.substring(start).trim());
        out.removeIf(String::isEmpty);
        return out;
    }

    private static Style.Shadow shadow(String v) {
        if (v.equals("none")) return new Style.Shadow(0, 0, 0, 0);
        List<String> p = split(v, ' ');
        if (p.size() != 4) throw new IllegalArgumentException("write it as \"x y blur color\"");
        return new Style.Shadow(length(p.get(0)), length(p.get(1)), length(p.get(2)), color(p.get(3)));
    }

    private static Transform transform(String v) {
        if (v.equals("none")) return Transform.NONE;
        float x = 0, y = 0, scale = 1, rotate = 0;
        for (String f : split(v, ' ')) {
            int open = f.indexOf('(');
            if (open < 0 || !f.endsWith(")")) throw new IllegalArgumentException("expected a function");
            String[] a = f.substring(open + 1, f.length() - 1).split("\\s*,\\s*");
            switch (f.substring(0, open)) {
                case "scale" -> scale = Float.parseFloat(a[0]);
                case "rotate" -> rotate = Float.parseFloat(a[0].replace("deg", ""));
                case "translateX" -> x = length(a[0]);
                case "translateY" -> y = length(a[0]);
                case "translate" -> {
                    x = length(a[0]);
                    y = a.length > 1 ? length(a[1]) : 0;
                }
                default -> throw new IllegalArgumentException("use scale, rotate or translate");
            }
        }
        return new Transform(x, y, scale, rotate);
    }

    private static final Set<Prop> ANIMATABLE =
            Set.of(Prop.OPACITY, Prop.TRANSFORM, Prop.BACKGROUND_COLOR, Prop.COLOR, Prop.BORDER_RADIUS, Prop.BORDER_COLOR);

    private static final String CAN_MOVE = " cannot be animated; use opacity, transform, background, color, border-color or border-radius";

    private static List<Style.Transition> transitions(String v) {
        List<Style.Transition> out = new ArrayList<>();
        if (v.equals("none")) return out;
        for (String one : split(v, ',')) {
            List<String> p = split(one, ' ');
            Prop prop = null;
            String name = p.get(0).equals("background") ? "background-color" : p.get(0);
            if (!name.equals("all")) {
                prop = Prop.byCss(name);
                if (prop == null || !ANIMATABLE.contains(prop)) throw new IllegalArgumentException(name + CAN_MOVE);
            }
            Timing t = new Timing();
            for (String w : p.subList(1, p.size())) if (!t.read(w)) throw new IllegalArgumentException("cannot understand \"" + w + "\"");
            out.add(new Style.Transition(prop, t.millis < 0 ? 200 : t.millis, t.delay, t.curve));
        }
        return out;
    }

    /** {@code name duration curve delay repetitions}, with the name first and the rest in any order. */
    private static List<Style.Play> animations(String v) {
        List<Style.Play> out = new ArrayList<>();
        if (v.equals("none")) return out;
        for (String one : split(v, ',')) {
            List<String> p = split(one, ' ');
            String name = p.get(0);
            if (!name.matches(NAME) || new Timing().read(name)) throw new IllegalArgumentException("write the name of its @keyframes first");
            Timing t = new Timing();
            double count = 1;
            boolean alternate = false, forwards = false, backwards = false;
            for (String w : p.subList(1, p.size())) {
                if (t.read(w)) continue;
                if (w.matches("\\d+(\\.\\d+)?")) {
                    count = Double.parseDouble(w);
                    continue;
                }
                switch (w) {
                    case "infinite" -> count = Double.POSITIVE_INFINITY;
                    case "alternate" -> alternate = true;
                    case "forwards" -> forwards = true;
                    case "backwards" -> backwards = true;
                    case "both" -> forwards = backwards = true;
                    default -> throw new IllegalArgumentException("cannot understand \"" + w + "\"");
                }
            }
            if (t.millis <= 0) throw new IllegalArgumentException("it needs a duration, such as 300ms");
            out.add(new Style.Play(name, t.millis, t.delay, count, alternate, forwards, backwards, t.curve, String.join(" ", p)));
        }
        return out;
    }

    /** Duration, delay and curve, as {@code transition} and {@code animation} write them. */
    private static final class Timing {
        double millis = -1, delay;
        Curve curve = Curve.EASE;

        /** False if the word is something else. */
        boolean read(String w) {
            if (w.startsWith("spring(")) {
                String[] a = w.substring(7, w.length() - 1).split("\\s*,\\s*");
                double stiffness = Double.parseDouble(a[0]), damping = a.length > 1 ? Double.parseDouble(a[1]) : 20;
                Physics.Spring s = new Physics.Spring(1, stiffness, damping, 0, 1, 0, 0.001, 0.01);
                double seconds = 0;
                while (seconds < 5 && !s.done(seconds)) seconds += 1 / 120.0;
                double total = seconds;
                millis = total * 1000;
                curve = t -> t >= 1 ? 1 : s.x(t * total);
                return true;
            }
            if (w.startsWith("cubic-bezier(")) {
                String[] a = w.substring(13, w.length() - 1).split("\\s*,\\s*");
                curve = Curve.cubicBezier(Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]));
                return true;
            }
            if (w.matches("-?[\\d.]+m?s")) {
                double t = w.endsWith("ms") ? Double.parseDouble(w.substring(0, w.length() - 2)) : Double.parseDouble(w.substring(0, w.length() - 1)) * 1000;
                if (millis >= 0) {
                    delay = t;
                } else {
                    if (t < 0) throw new IllegalArgumentException("a duration cannot be negative");
                    millis = t;
                }
                return true;
            }
            Curve named = switch (w) {
                case "linear" -> Curve.LINEAR;
                case "ease" -> Curve.EASE;
                case "ease-in" -> Curve.EASE_IN;
                case "ease-out" -> Curve.EASE_OUT;
                case "ease-in-out" -> Curve.EASE_IN_OUT;
                default -> null;
            };
            if (named != null) curve = named;
            return named != null;
        }
    }
}
