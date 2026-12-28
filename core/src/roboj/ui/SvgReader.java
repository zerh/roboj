package roboj.ui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Reads the text of an SVG file. What it does not know how to draw is left out, and said in {@link Svg#problems}. */
final class SvgReader {
    private static final Set<String> SHAPES = Set.of("path", "rect", "circle", "ellipse", "line", "polyline", "polygon");
    private static final Set<String> GROUPS = Set.of("svg", "g", "a", "switch");
    /** They draw nothing, so nobody misses them. */
    private static final Set<String> SILENT = Set.of("title", "desc", "metadata", "defs");
    private static final Map<String, String> NOT_YET = Map.of("text", "text: convert it to outlines", "style", "<style>: write the colors in each shape", "use", "<use>", "image", "images",
            "linearGradient", "gradients", "radialGradient", "gradients", "filter", "filters", "mask", "masks", "clipPath", "clipping");

    /** What the shapes inside of an element inherit. */
    private record State(String name, Matrix matrix, Map<String, String> style, float opacity, boolean hidden, List<String> ids) {}

    private final String text;
    private final Set<String> problems = new LinkedHashSet<>();
    private final List<Svg.Shape> shapes = new ArrayList<>();
    private final Deque<State> open = new ArrayDeque<>();
    private float[] box;
    private int at;

    SvgReader(String text) {
        this.text = text;
    }

    Svg read() {
        open.push(new State("", Matrix.NONE, Map.of(), 1, false, List.of()));
        while (true) {
            int start = text.indexOf('<', at);
            if (start < 0) break;
            if (skipped(start, "<!--", "-->") || skipped(start, "<?", "?>") || skipped(start, "<![CDATA[", "]]>") || skippedDoctype(start)) continue;
            at = start;
            int end = end(start);
            tag(text.substring(start + 1, end).strip());
            at = end + 1;
        }
        if (open.size() != 1) throw wrong("<" + open.peek().name() + "> is not closed");
        if (box == null) throw wrong("there is no <svg>");
        return new Svg(box, List.copyOf(shapes), List.copyOf(problems));
    }

    private boolean skipped(int start, String from, String to) {
        if (!text.startsWith(from, start)) return false;
        int end = text.indexOf(to, start);
        if (end < 0) throw wrong(from + " is not closed");
        at = end + to.length();
        return true;
    }

    /** It can have others inside. */
    private boolean skippedDoctype(int start) {
        if (!text.startsWith("<!", start)) return false;
        int depth = 0;
        for (at = start; at < text.length(); at++) {
            char c = text.charAt(at);
            if (c == '<') depth++;
            if (c == '>' && --depth == 0) break;
        }
        at++;
        return true;
    }

    /** Where the tag closes: a {@code >} inside quotes is only text. */
    private int end(int start) {
        char quote = 0;
        for (int i = start; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) quote = c == quote ? 0 : quote;
            else if (c == '"' || c == '\'') quote = c;
            else if (c == '>') return i;
        }
        throw wrong("a tag is not closed");
    }

    private void tag(String tag) {
        if (tag.startsWith("/")) {
            String name = plain(tag.substring(1).strip());
            if (open.size() < 2 || !open.peek().name().equals(name)) throw wrong("</" + name + "> closes nothing");
            open.pop();
            return;
        }
        boolean alone = tag.endsWith("/");
        String body = alone ? tag.substring(0, tag.length() - 1) : tag;
        int end = 0;
        while (end < body.length() && !Character.isWhitespace(body.charAt(end))) end++;
        String name = plain(body.substring(0, end));
        State state = inside(name, attributes(body.substring(end)));
        if (!alone) open.push(state);
    }

    /** Without the prefix that some programs write: {@code svg:path}. */
    private static String plain(String name) {
        return name.substring(name.indexOf(':') + 1);
    }

    private Map<String, String> attributes(String s) {
        Map<String, String> out = new HashMap<>();
        int i = 0;
        while (true) {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
            if (i >= s.length()) return out;
            int equals = s.indexOf('=', i);
            if (equals < 0) throw wrong("\"" + s.substring(i).strip() + "\" has no value");
            int from = equals + 1;
            while (from < s.length() && Character.isWhitespace(s.charAt(from))) from++;
            int to = from < s.length() && "\"'".indexOf(s.charAt(from)) >= 0 ? s.indexOf(s.charAt(from), from + 1) : -1;
            if (to < 0) throw wrong("the value of " + s.substring(i, equals).strip() + " needs quotes");
            out.put(s.substring(i, equals).strip(), characters(s.substring(from + 1, to)));
            i = to + 1;
        }
    }

    private static String characters(String s) {
        return s.indexOf('&') < 0 ? s : s.replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&");
    }

    private State inside(String name, Map<String, String> a) {
        State up = open.peek();
        Map<String, String> own = new HashMap<>(a);
        // What is in style wins over the attribute with the same name.
        for (String s : a.getOrDefault("style", "").split(";")) {
            String[] p = s.split(":", 2);
            if (p.length == 2) own.put(p[0].strip(), p[1].strip());
        }
        Map<String, String> style = new HashMap<>(up.style());
        style.putAll(own);
        List<String> ids = up.ids();
        if (a.containsKey("id")) {
            ids = new ArrayList<>(ids);
            ids.add(a.get("id"));
        }
        // The opacity is not inherited: each group adds its own.
        float opacity = up.opacity() * number(own.get("opacity"), 1);
        boolean hidden = up.hidden() || "none".equals(own.get("display")) || SILENT.contains(name) || !SHAPES.contains(name) && !GROUPS.contains(name);
        State state = new State(name, up.matrix().then(Matrix.read(a.getOrDefault("transform", ""), this)), style, opacity, hidden, ids);
        if (NOT_YET.containsKey(name)) problems.add(NOT_YET.get(name));
        for (String s : List.of("filter", "mask", "clip-path")) if (own.containsKey(s) && !own.get(s).equals("none")) problems.add(NOT_YET.get(s.equals("clip-path") ? "clipPath" : s));
        if (name.equals("svg") && box == null) box = box(a);
        if (SHAPES.contains(name) && !hidden) shape(name, a, state);
        return state;
    }

    private float[] box(Map<String, String> a) {
        String[] p = a.getOrDefault("viewBox", "").strip().split("[\\s,]+");
        if (p.length == 4) return new float[] {number(p[0], 0), number(p[1], 0), number(p[2], 0), number(p[3], 0)};
        float w = number(a.get("width"), 0), h = number(a.get("height"), 0);
        if (w <= 0 || h <= 0) throw wrong("the <svg> needs a viewBox");
        return new float[] {0, 0, w, h};
    }

    private void shape(String name, Map<String, String> a, State state) {
        Path path;
        try {
            path = switch (name) {
                case "path" -> Path.svg(a.getOrDefault("d", ""));
                case "rect" -> rect(a);
                case "circle" -> ellipse(a, number(a.get("r"), 0), number(a.get("r"), 0));
                case "ellipse" -> ellipse(a, number(a.get("rx"), 0), number(a.get("ry"), 0));
                case "line" -> new Path().move(number(a.get("x1"), 0), number(a.get("y1"), 0)).line(number(a.get("x2"), 0), number(a.get("y2"), 0));
                default -> points(a.getOrDefault("points", ""), name.equals("polygon"));
            };
        } catch (IndexOutOfBoundsException | NumberFormatException e) {
            throw wrong("the outline of a <" + name + "> is not complete");
        }
        Map<String, String> style = state.style();
        int fill = name.equals("line") ? 0 : paint(style.getOrDefault("fill", "black"), number(style.get("fill-opacity"), 1) * state.opacity(), style);
        int stroke = paint(style.getOrDefault("stroke", "none"), number(style.get("stroke-opacity"), 1) * state.opacity(), style);
        float width = number(style.get("stroke-width"), 1) * state.matrix().scale();
        shapes.add(new Svg.Shape(state.matrix().of(path), fill, stroke == 0 ? 0 : width, stroke, of(style, "fill"), of(style, "stroke"), state.ids()));
    }

    /** Whether it takes the color of the text where it is. */
    private static boolean of(Map<String, String> style, String what) {
        return "currentColor".equalsIgnoreCase(style.getOrDefault(what, ""));
    }

    private int paint(String value, float opacity, Map<String, String> style) {
        if (value.equals("none") || value.equals("transparent") || opacity <= 0) return 0;
        int color = 0xFF000000;
        if (value.startsWith("url(")) {
            problems.add("gradients");
            color = 0xFF808080;
        } else if (!value.equalsIgnoreCase("currentColor") && !value.equals("inherit")) {
            try {
                color = SvgColors.read(value.toLowerCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw wrong("\"" + value + "\" is not a color");
            }
        }
        return Math.round((color >>> 24) * Math.min(1, opacity)) << 24 | color & 0xFFFFFF;
    }

    private Path rect(Map<String, String> a) {
        float x = number(a.get("x"), 0), y = number(a.get("y"), 0), w = number(a.get("width"), 0), h = number(a.get("height"), 0);
        float rx = number(a.get("rx"), number(a.get("ry"), 0)), ry = number(a.get("ry"), rx);
        rx = Math.min(rx, w / 2);
        ry = Math.min(ry, h / 2);
        if (rx <= 0 || ry <= 0) return new Path().move(x, y).line(x + w, y).line(x + w, y + h).line(x, y + h).close();
        String corner = "a" + rx + " " + ry + " 0 0 1 ";
        return Path.svg("M" + (x + rx) + " " + y + "h" + (w - 2 * rx) + corner + rx + " " + ry + "v" + (h - 2 * ry) + corner + -rx + " " + ry
                + "h" + -(w - 2 * rx) + corner + -rx + " " + -ry + "v" + -(h - 2 * ry) + corner + rx + " " + -ry + "z");
    }

    private Path ellipse(Map<String, String> a, float rx, float ry) {
        float x = number(a.get("cx"), 0), y = number(a.get("cy"), 0);
        String half = "a" + rx + " " + ry + " 0 1 1 ";
        return Path.svg("M" + (x - rx) + " " + y + half + 2 * rx + " 0" + half + -2 * rx + " 0z");
    }

    private static Path points(String text, boolean closed) {
        String[] p = text.strip().split("[\\s,]+");
        Path out = new Path();
        for (int i = 0; i + 1 < p.length; i += 2) {
            float x = Float.parseFloat(p[i]), y = Float.parseFloat(p[i + 1]);
            if (i == 0) out.move(x, y);
            else out.line(x, y);
        }
        return closed ? out.close() : out;
    }

    float number(String value, float otherwise) {
        if (value == null || value.isBlank()) return otherwise;
        String clean = value.strip();
        boolean percent = clean.endsWith("%");
        try {
            float n = Float.parseFloat(clean.replaceAll("(px|pt|%)$", ""));
            return percent ? n / 100 : n;
        } catch (NumberFormatException e) {
            throw wrong("\"" + value + "\" is not a number");
        }
    }

    IllegalArgumentException wrong(String why) {
        int line = 1;
        for (int i = 0; i < Math.min(at, text.length()); i++) if (text.charAt(i) == '\n') line++;
        return new IllegalArgumentException("line " + line + ": " + why);
    }

    /** Moves, turns and resizes an outline. */
    record Matrix(float a, float b, float c, float d, float e, float f) {
        static final Matrix NONE = new Matrix(1, 0, 0, 1, 0, 0);

        static Matrix read(String text, SvgReader reader) {
            Matrix out = NONE;
            for (int at = 0; ; ) {
                int open = text.indexOf('(', at), close = text.indexOf(')', at);
                if (open < 0 || close < open) return out;
                String[] p = text.substring(open + 1, close).strip().split("[\\s,]+");
                float[] n = new float[6];
                for (int i = 0; i < Math.min(6, p.length); i++) n[i] = reader.number(p[i], 0);
                String name = text.substring(at, open).replace(",", "").strip();
                out = out.then(switch (name) {
                    case "translate" -> move(n[0], n[1]);
                    case "scale" -> new Matrix(n[0], 0, 0, p.length > 1 ? n[1] : n[0], 0, 0);
                    case "rotate" -> move(n[1], n[2]).then(turn(n[0])).then(move(-n[1], -n[2]));
                    case "matrix" -> new Matrix(n[0], n[1], n[2], n[3], n[4], n[5]);
                    case "skewX" -> new Matrix(1, 0, (float) Math.tan(Math.toRadians(n[0])), 1, 0, 0);
                    case "skewY" -> new Matrix(1, (float) Math.tan(Math.toRadians(n[0])), 0, 1, 0, 0);
                    default -> throw reader.wrong("\"" + name + "\" is not a transform");
                });
                at = close + 1;
            }
        }

        static Matrix move(float x, float y) {
            return new Matrix(1, 0, 0, 1, x, y);
        }

        private static Matrix turn(float degrees) {
            float cos = (float) Math.cos(Math.toRadians(degrees)), sin = (float) Math.sin(Math.toRadians(degrees));
            return new Matrix(cos, sin, -sin, cos, 0, 0);
        }

        /** What {@code o} does happens first. */
        Matrix then(Matrix o) {
            return new Matrix(a * o.a + c * o.b, b * o.a + d * o.b, a * o.c + c * o.d, b * o.c + d * o.d, a * o.e + c * o.f + e, b * o.e + d * o.f + f);
        }

        /** How much it enlarges, for the width of the lines. */
        float scale() {
            return (float) Math.sqrt(Math.abs(a * d - b * c));
        }

        Path of(Path path) {
            if (equals(NONE)) return path;
            Path out = new Path();
            path.replay(new Path.Sink() {
                @Override public void move(float x, float y) { out.move(x(x, y), y(x, y)); }
                @Override public void line(float x, float y) { out.line(x(x, y), y(x, y)); }
                @Override public void cubic(float x1, float y1, float x2, float y2, float x, float y) { out.cubic(x(x1, y1), y(x1, y1), x(x2, y2), y(x2, y2), x(x, y), y(x, y)); }
                @Override public void close() { out.close(); }
            });
            return out;
        }

        private float x(float x, float y) {
            return a * x + c * y + e;
        }

        private float y(float x, float y) {
            return b * x + d * y + f;
        }
    }
}
