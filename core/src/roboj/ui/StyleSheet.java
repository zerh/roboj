package roboj.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Styles of the app: the built-in ones plus {@code styles.css}. */
final class StyleSheet {
    private record Key(String type, Set<String> classes, Set<String> states) {}

    private final Css css;
    private final boolean dark;
    private final float textScale;
    private final Map<String, String> vars;
    private final Map<String, Map<Prop, List<Playback.Stop>>> tracks = new HashMap<>();
    private final Map<String, Integer> written = new HashMap<>();
    private final Map<Key, Style> cache = new HashMap<>();

    StyleSheet(String userCss, boolean dark) {
        this(userCss, dark, Map.of(), 1);
    }

    /** {@code changed} are the variables that the app changed while running. */
    StyleSheet(String userCss, boolean dark, Map<String, String> changed, float textScale) {
        this.dark = dark;
        this.textScale = textScale;
        css = Css.parse("roboj.css", DEFAULTS);
        css.append("styles.css", userCss);
        vars = new HashMap<>(css.light);
        if (dark) vars.putAll(css.dark);
        for (String name : changed.keySet()) {
            if (css.light.containsKey(name) || css.dark.containsKey(name)) continue;
            String near = Css.closest(name, css.light.keySet());
            throw new CssException("Theme.set: the variable " + name + " does not exist." + (near == null ? " Add it to :root in styles.css" : " Did you mean " + near + "?"));
        }
        vars.putAll(changed);
        css.keyframes.forEach((name, k) -> tracks.put(name, tracks(k)));
        for (Css.Rule r : css.rules) for (Css.Decl d : r.decls()) value(d);
    }

    /** What is written, with its variables replaced. */
    String resolved(Css.Decl d) {
        return Css.resolve(d.value(), vars, d.where(), 0);
    }

    private Object value(Css.Decl d) {
        Object v = Css.value(d, vars);
        if (d.prop() == Prop.ANIMATION) {
            for (Object o : (List<?>) v) {
                String name = ((Style.Play) o).name();
                if (tracks.containsKey(name)) continue;
                String near = Css.closest(name, tracks.keySet());
                throw new CssException(d.where() + "  there is no @keyframes " + name + "." + (near == null ? "" : " Did you mean " + near + "?"));
            }
        }
        return v;
    }

    /** The same keyframes seen from each property: which values it goes through. */
    private Map<Prop, List<Playback.Stop>> tracks(Css.Keyframes k) {
        Map<Prop, List<Playback.Stop>> out = new EnumMap<>(Prop.class);
        for (Css.Frame f : k.frames()) {
            for (Css.Decl d : f.decls()) {
                List<Playback.Stop> stops = out.computeIfAbsent(d.prop(), p -> new ArrayList<>());
                // Written twice for the same point: the last one counts, as in the rest of CSS.
                stops.removeIf(s -> s.at() == f.at());
                stops.add(new Playback.Stop(f.at(), Css.value(d, vars)));
            }
        }
        return out;
    }

    Map<Prop, List<Playback.Stop>> tracks(String animation) {
        return tracks.getOrDefault(animation, Map.of());
    }

    String source(String animation) {
        Css.Keyframes k = css.keyframes.get(animation);
        return k == null ? "" : k.source();
    }

    boolean dark() {
        return dark;
    }

    int color(String variable) {
        return Css.color(vars.get(variable));
    }

    /** A color written as in CSS, variables included. */
    int written(String css) {
        return written.computeIfAbsent(css, c -> Css.color(Css.resolve(c, vars, "", 0)));
    }

    Style style(String type, Set<String> classes, Set<String> states, List<Css.Decl> inline) {
        Style base = cache.computeIfAbsent(new Key(type, Set.copyOf(classes), Set.copyOf(states)), k -> {
            Style s = new Style();
            for (Css.Decl d : written(type, k.classes, k.states)) s.put(d.prop(), value(d));
            return s;
        });
        if (inline.isEmpty() && textScale == 1) return base;
        Style s = base.copy();
        for (Css.Decl d : inline) s.put(d.prop(), value(d));
        return scaled(type, s);
    }

    /** What is written for a component, in order: the last one of each property counts. */
    List<Css.Decl> written(String type, Set<String> classes, Set<String> states) {
        List<Css.Decl> out = new ArrayList<>();
        // First components, then classes, then states: no specificity, no cascade.
        for (int pass = 0; pass < 4; pass++) {
            for (Css.Rule r : css.rules) {
                int order = (r.cls() != null ? 1 : 0) + (r.state() != null ? 2 : 0);
                if (order == pass && r.matches(type, classes, states)) out.addAll(r.decls());
            }
        }
        return out;
    }

    /** With an icon above, the names of the sections have no room to grow. The phones do not enlarge theirs either. */
    private static final Set<String> SAME_TEXT = Set.of("Tab");
    /** Their height is written for one line of normal text. */
    private static final Set<String> ONE_LINE = Set.of("Button", "TextField", "Select", "DatePicker", "TimePicker", "Header");

    /** As the person asked the phone to write. What has a fixed height grows as much as its line of text. */
    private Style scaled(String type, Style s) {
        if (textScale == 1 || SAME_TEXT.contains(type)) return s;
        float size = s.num(Prop.FONT_SIZE, 16);
        s.put(Prop.FONT_SIZE, size * textScale);
        if (textScale > 1 && ONE_LINE.contains(type) && s.get(Prop.HEIGHT, null) instanceof Style.Size h && !h.percent()) {
            s.put(Prop.HEIGHT, new Style.Size(h.value() + size * 1.4f * (textScale - 1), false));
        }
        return s;
    }

    private static final String DEFAULTS = """
            :root {
              --primary: #006af5; --on-primary: #ffffff; --background: #f5f7fa; --surface: #ffffff;
              --text: #18273a; --muted: #64748b; --border: #e0e6ed; --field: #ffffff; --danger: #e02424;
            }
            @media (prefers-color-scheme: dark) {
              :root {
                --primary: #3d8bff; --on-primary: #ffffff; --background: #101721; --surface: #1a2330;
                --text: #eef3f9; --muted: #94a3b8; --border: #2a3646; --field: #1a2330; --danger: #ff6b6b;
              }
            }
            Screen { background: var(--background); }
            Text { color: var(--text); font-size: 16; line-height: 1.4; }
            Row { gap: 8; align-items: center; }
            Column, Dynamic { gap: 8; }
            Button {
              background: var(--primary); color: var(--on-primary); font-size: 16; font-weight: 600;
              padding: 0 18; height: 44; border-radius: 10; text-align: center;
              transition: transform 120ms ease-out, opacity 150ms, background 150ms;
            }
            Button:active { transform: scale(0.97); opacity: 0.85; }
            Button:disabled { opacity: 0.4; }
            .secondary { background: transparent; color: var(--primary); border: 1px solid var(--border); }
            .danger { background: var(--danger); }
            TextField {
              background: var(--field); color: var(--text); border: 1px solid var(--border); border-radius: 10;
              height: 44; padding: 0 14; font-size: 16; transition: border-color 150ms;
            }
            TextField:focus { border-color: var(--primary); }
            TextField:disabled { opacity: 0.5; }
            TextArea {
              background: var(--field); color: var(--text); border: 1px solid var(--border); border-radius: 10;
              min-height: 96; padding: 11 14; font-size: 16; transition: border-color 150ms;
            }
            TextArea:focus { border-color: var(--primary); }
            TextArea:disabled { opacity: 0.5; }
            Select, DatePicker, TimePicker {
              background: var(--field); color: var(--text); border: 1px solid var(--border); border-radius: 10;
              height: 44; padding: 0 14; font-size: 16;
            }
            Select:disabled, DatePicker:disabled, TimePicker:disabled { opacity: 0.5; }
            IconView { color: var(--text); width: 24; height: 24; }
            ProgressBar { height: 8; border-radius: 4; background: var(--border); color: var(--primary); }
            Checkbox { color: var(--text); font-size: 16; min-height: 32; }
            Switch { color: var(--text); font-size: 16; min-height: 34; }
            Checkbox:disabled { opacity: 0.4; }
            Switch:disabled { opacity: 0.4; }
            Divider { height: 1; background: var(--border); }
            Spinner { width: 28; height: 28; color: var(--primary); align-self: center; }
            Header { height: 52; gap: 4; align-items: center; padding: 0 8; }
            .header-menu { width: 44; height: 44; padding: 0; background: transparent; color: var(--text); }
            .header-action { height: 44; min-width: 44; padding: 0 11; background: transparent; color: var(--primary); }
            ScrollRow { gap: 8; }
            Slider { color: var(--primary); font-size: 13; font-weight: 600; }
            Slider:disabled { opacity: 0.4; }
            .swipe { padding: 0 22; gap: 10; }
            .swipe-left { background: var(--danger); justify-content: flex-end; }
            .swipe-right { background: var(--primary); }
            .swipe-icon { width: 22; height: 22; color: #ffffff; }
            .swipe-text { color: #ffffff; font-weight: 600; }
            .password-eye { width: 44; background: transparent; color: var(--muted); padding: 0; }
            .clock { gap: 8; }
            .clock-time { font-size: 34; font-weight: 700; text-align: center; }
            .clock-name { font-size: 13; color: var(--muted); }
            .clock-halves { gap: 4; }
            .clock-choice { height: 40; padding: 0; background: var(--background); color: var(--text); font-weight: 400; border-radius: 10; }
            .clock-chosen { background: var(--primary); color: var(--on-primary); font-weight: 700; }
            .menu-title { font-size: 20; font-weight: 700; margin: 8 12 14 12; }
            .side-menu { background: var(--surface); padding: 12; gap: 4; }
            .menu-item { padding: 11 12; border-radius: 10; gap: 12; transition: background 150ms; }
            .menu-item:active { background: var(--background); }
            .menu-item-on { background: var(--background); }
            .menu-icon { width: 22; height: 22; color: var(--muted); }
            .menu-text { font-weight: 600; font-size: 15; }
            .menu-on { color: var(--primary); }
            .menu-badge { color: var(--muted); font-size: 14; font-weight: 600; }
            .tab-bar { background: var(--surface); padding: 6 0 2 0; }
            Tab { color: var(--muted); font-size: 11; font-weight: 600; transition: color 150ms; }
            .tab-on { color: var(--primary); }
            Dialog { background: var(--surface); border-radius: 20; padding: 22; gap: 10; box-shadow: 0 10 30 rgba(0, 0, 0, 0.25); }
            Sheet { background: var(--surface); border-radius: 20; padding: 20 16 12 16; gap: 8; }
            .dialog-title { font-size: 18; font-weight: 700; }
            .dialog-buttons { margin: 10 0 0 0; }
            .option { padding: 13 6; border-radius: 10; }
            .option:active { background: var(--background); }
            .calendar-month { text-align: center; font-weight: 600; }
            .calendar-arrow { width: 40; height: 40; padding: 0; background: transparent; color: var(--text); }
            .calendar-name { text-align: center; color: var(--muted); font-size: 13; }
            .calendar-day { height: 40; padding: 0; background: transparent; color: var(--text); font-weight: 400; border-radius: 20; }
            .calendar-today { color: var(--primary); font-weight: 700; }
            .calendar-chosen { background: var(--primary); color: var(--on-primary); font-weight: 700; }
            MapView { background: var(--border); }
            .map-credits { background: rgba(255, 255, 255, 0.75); padding: 2 6; gap: 6; border-radius: 4; }
            .map-credit { color: #334155; font-size: 11; line-height: 1.2; }
            .map-offline { background: rgba(15, 23, 42, 0.8); color: #ffffff; font-size: 13; font-weight: 600; padding: 6 12; border-radius: 16; }
            .map-location { width: 20; height: 20; border-radius: 10; background: #006af5; border: 3px solid #ffffff; box-shadow: 0 1 6 rgba(0, 0, 0, 0.4); }
            HeaderTitle { font-size: 18; font-weight: 700; color: var(--text); }
            """;
}
