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
 * Lector del subconjunto de CSS de RoboJ: selectores {@code .clase}, {@code Componente} y
 * {@code :active/:disabled/:focus/:checked}, variables en {@code :root} y
 * {@code @media (prefers-color-scheme: dark)}. Lo que no se soporta da error; nunca se ignora.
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

    final List<Rule> rules = new ArrayList<>();
    final Map<String, String> light = new HashMap<>();
    final Map<String, String> dark = new HashMap<>();

    private static final Set<String> STATES = Set.of("active", "disabled", "focus", "checked");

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

    /** Lee {@code padding: 16; gap: 12}, como en {@code style("...")}. */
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
                if (nested) throw error(pos, "falta una llave de cierre }");
                return;
            }
            if (src.charAt(pos) == '}') {
                if (!nested) throw error(pos, "sobra una llave de cierre }");
                pos++;
                return;
            }
            int start = pos;
            int open = src.indexOf('{', pos);
            if (open < 0) throw error(start, "se esperaba {");
            String selector = src.substring(start, open).trim();
            pos = open + 1;
            if (selector.startsWith("@media")) {
                String query = selector.replaceAll("\\s+", "");
                if (!query.equals("@media(prefers-color-scheme:dark)")) {
                    throw error(start, "solo se soporta @media (prefers-color-scheme: dark)");
                }
                block(true, true);
            } else if (selector.startsWith("@")) {
                throw error(start, selector.split("\\s")[0] + " no está soportado");
            } else if (selector.equals(":root")) {
                variables(darkMode ? dark : light);
            } else {
                if (darkMode) throw error(start, "dentro de @media solo puedes redefinir variables en :root");
                List<Decl> decls = declarations(true);
                for (String one : selector.split(",")) rules.add(rule(one.trim(), start, decls));
            }
        }
    }

    private Rule rule(String selector, int at, List<Decl> decls) {
        if (selector.matches(".*[\\s>+~].*")) {
            throw error(at, "\"" + selector + "\": los selectores anidados no están soportados; usa una clase");
        }
        String rest = selector, state = null, type = null, cls = null;
        int colon = rest.indexOf(':');
        if (colon >= 0) {
            state = rest.substring(colon + 1);
            rest = rest.substring(0, colon);
            if (!STATES.contains(state)) {
                throw error(at, ":" + state + " no está soportado. Usa :active, :disabled, :focus o :checked");
            }
        }
        int dot = rest.indexOf('.');
        if (dot >= 0) {
            cls = rest.substring(dot + 1);
            rest = rest.substring(0, dot);
        }
        if (!rest.isEmpty()) type = rest;
        if ((cls != null && !cls.matches("[\\w-]+")) || (type != null && !type.matches("[A-Z]\\w*")) || (cls == null && type == null)) {
            throw error(at, "selector no soportado: \"" + selector + "\". Usa .clase o el nombre de un componente");
        }
        return new Rule(type, cls, state, decls);
    }

    private void variables(Map<String, String> into) {
        for (String[] d : pairs(true)) {
            if (!d[0].startsWith("--")) throw new CssException(d[2] + "  en :root solo van variables, como --primary");
            into.put(d[0], d[1]);
        }
    }

    private List<String[]> pairs(boolean closed) {
        List<String[]> out = new ArrayList<>();
        while (true) {
            space();
            if (pos >= src.length()) {
                if (closed) throw error(pos, "falta una llave de cierre }");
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
            if (colon < 0) throw error(start, "se esperaba \"propiedad: valor\" y encontré \"" + text.trim() + "\"");
            out.add(new String[] {text.substring(0, colon).trim(), text.substring(colon + 1).trim(), where(start)});
            pos = end;
        }
    }

    private List<Decl> declarations(boolean closed) {
        List<Decl> out = new ArrayList<>();
        for (String[] d : pairs(closed)) {
            expand(d[0], d[1], d[2], out);
        }
        // Valida ya lo que no dependa de variables, para dar el error con su línea.
        for (Decl d : out) if (!d.value.contains("var(")) value(d, Map.of());
        return out;
    }

    private static void expand(String name, String value, String where, List<Decl> out) {
        switch (name) {
            case "background" -> out.add(new Decl(Prop.BACKGROUND_COLOR, value, where));
            case "padding", "margin" -> {
                String[] v = value.split("\\s+");
                if (v.length > 4 || value.isEmpty()) throw new CssException(where + "  " + name + " acepta de 1 a 4 valores");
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
                if (v.length != 3 || !v[1].equals("solid")) throw new CssException(where + "  border se escribe \"1px solid color\"");
                out.add(new Decl(Prop.BORDER_WIDTH, v[0], where));
                out.add(new Decl(Prop.BORDER_COLOR, v[2], where));
            }
            default -> {
                Prop p = Prop.byCss(name);
                if (p == null) throw new CssException(where + "  \"" + name + "\" no está soportado." + hint(name));
                out.add(new Decl(p, value, where));
            }
        }
    }

    private static String hint(String name) {
        if (name.equals("display") || name.startsWith("grid")) return " Usa Row, Column o flex-wrap.";
        if (name.equals("float") || name.equals("position")) return " Usa Row y Column.";
        List<String> all = new ArrayList<>(List.of("background", "padding", "margin", "border"));
        for (Prop p : Prop.values()) all.add(p.css);
        String best = closest(name, all);
        return best == null ? "" : " ¿Quisiste decir " + best + "?";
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

    // ---- valores ----

    static Object value(Decl d, Map<String, String> vars) {
        String v = resolve(d.value, vars, d.where, 0);
        try {
            return switch (d.prop.kind) {
                case LENGTH -> length(v);
                case SIZE -> v.endsWith("%")
                        ? new Style.Size(Float.parseFloat(v.substring(0, v.length() - 1)), true)
                        : new Style.Size(length(v), false);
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
            };
        } catch (IllegalArgumentException e) {
            String detail = e.getMessage() == null || e instanceof NumberFormatException ? "" : " (" + e.getMessage() + ")";
            throw new CssException(d.where + "  valor inválido para " + d.prop.css + ": \"" + v + "\"" + detail);
        }
    }

    private static String resolve(String value, Map<String, String> vars, String where, int depth) {
        int i = value.indexOf("var(");
        if (i < 0) return value;
        int end = value.indexOf(')', i);
        if (end < 0 || depth > 20) throw new CssException(where + "  var() mal escrito: " + value);
        String name = value.substring(i + 4, end).trim();
        String found = vars.get(name);
        if (found == null) {
            String near = closest(name, vars.keySet());
            throw new CssException(where + "  la variable " + name + " no existe." + (near == null ? "" : " ¿Quisiste decir " + near + "?"));
        }
        return resolve(value.substring(0, i) + found + value.substring(end + 1), vars, where, depth + 1);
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
        if (!valid.contains(v)) throw new IllegalArgumentException("usa " + String.join(", ", new java.util.TreeSet<>(valid)));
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
        throw new IllegalArgumentException("color desconocido");
    }

    /** Separa por el carácter indicado sin romper lo que va entre paréntesis. */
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
        if (p.size() != 4) throw new IllegalArgumentException("se escribe \"x y difuminado color\"");
        return new Style.Shadow(length(p.get(0)), length(p.get(1)), length(p.get(2)), color(p.get(3)));
    }

    private static Transform transform(String v) {
        if (v.equals("none")) return Transform.NONE;
        float x = 0, y = 0, scale = 1, rotate = 0;
        for (String f : split(v, ' ')) {
            int open = f.indexOf('(');
            if (open < 0 || !f.endsWith(")")) throw new IllegalArgumentException("se esperaba una función");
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
                default -> throw new IllegalArgumentException("usa scale, rotate o translate");
            }
        }
        return new Transform(x, y, scale, rotate);
    }

    private static final Set<Prop> ANIMATABLE =
            Set.of(Prop.OPACITY, Prop.TRANSFORM, Prop.BACKGROUND_COLOR, Prop.COLOR, Prop.BORDER_RADIUS, Prop.BORDER_COLOR);

    private static List<Style.Transition> transitions(String v) {
        List<Style.Transition> out = new ArrayList<>();
        if (v.equals("none")) return out;
        for (String one : split(v, ',')) {
            List<String> p = split(one, ' ');
            Prop prop = null;
            String name = p.get(0).equals("background") ? "background-color" : p.get(0);
            if (!name.equals("all")) {
                prop = Prop.byCss(name);
                if (prop == null || !ANIMATABLE.contains(prop)) {
                    throw new IllegalArgumentException(name + " no se puede animar; usa opacity, transform, background, color, border-color o border-radius");
                }
            }
            double millis = 200, delay = 0;
            boolean seenTime = false;
            Curve curve = Curve.EASE;
            for (String w : p.subList(1, p.size())) {
                if (w.startsWith("spring(")) {
                    String[] a = w.substring(7, w.length() - 1).split("\\s*,\\s*");
                    double stiffness = Double.parseDouble(a[0]), damping = a.length > 1 ? Double.parseDouble(a[1]) : 20;
                    Physics.Spring s = new Physics.Spring(1, stiffness, damping, 0, 1, 0, 0.001, 0.01);
                    double seconds = 0;
                    while (seconds < 5 && !s.done(seconds)) seconds += 1 / 120.0;
                    double total = seconds;
                    millis = total * 1000;
                    curve = t -> t >= 1 ? 1 : s.x(t * total);
                } else if (w.startsWith("cubic-bezier(")) {
                    String[] a = w.substring(13, w.length() - 1).split("\\s*,\\s*");
                    curve = Curve.cubicBezier(Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3]));
                } else if (w.matches("[\\d.]+m?s")) {
                    double t = w.endsWith("ms") ? Double.parseDouble(w.substring(0, w.length() - 2)) : Double.parseDouble(w.substring(0, w.length() - 1)) * 1000;
                    if (seenTime) delay = t; else millis = t;
                    seenTime = true;
                } else {
                    curve = switch (w) {
                        case "linear" -> Curve.LINEAR;
                        case "ease" -> Curve.EASE;
                        case "ease-in" -> Curve.EASE_IN;
                        case "ease-out" -> Curve.EASE_OUT;
                        case "ease-in-out" -> Curve.EASE_IN_OUT;
                        default -> throw new IllegalArgumentException("no entiendo \"" + w + "\"");
                    };
                }
            }
            out.add(new Style.Transition(prop, millis, delay, curve));
        }
        return out;
    }
}
