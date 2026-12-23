package roboj.ui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Estilos de la app: los de fábrica más {@code styles.css}. */
final class Theme {
    private record Key(String type, Set<String> classes, Set<String> states) {}

    private final Css css;
    private final boolean dark;
    private final Map<String, String> vars;
    private final Map<Key, Style> cache = new HashMap<>();

    Theme(String userCss, boolean dark) {
        this.dark = dark;
        css = Css.parse("roboj.css", DEFAULTS);
        css.append("styles.css", userCss);
        vars = new HashMap<>(css.light);
        if (dark) vars.putAll(css.dark);
        for (Css.Rule r : css.rules) for (Css.Decl d : r.decls()) Css.value(d, vars);
    }

    boolean dark() {
        return dark;
    }

    int color(String variable) {
        return Css.color(vars.get(variable));
    }

    Style style(String type, Set<String> classes, Set<String> states, List<Css.Decl> inline) {
        Style base = cache.computeIfAbsent(new Key(type, Set.copyOf(classes), Set.copyOf(states)), k -> {
            Style s = new Style();
            // Primero componentes, después clases, después estados: sin especificidad ni cascada.
            for (int pass = 0; pass < 4; pass++) {
                for (Css.Rule r : css.rules) {
                    int order = (r.cls() != null ? 1 : 0) + (r.state() != null ? 2 : 0);
                    if (order == pass && r.matches(type, k.classes, k.states)) {
                        for (Css.Decl d : r.decls()) s.put(d.prop(), Css.value(d, vars));
                    }
                }
            }
            return s;
        });
        if (inline.isEmpty()) return base;
        Style s = base.copy();
        for (Css.Decl d : inline) s.put(d.prop(), Css.value(d, vars));
        return s;
    }

    private static final String DEFAULTS = """
            :root {
              --primary: #2563eb; --on-primary: #ffffff; --background: #f6f7f9; --surface: #ffffff;
              --text: #111827; --muted: #6b7280; --border: #e2e5ea; --field: #ffffff; --danger: #dc2626;
            }
            @media (prefers-color-scheme: dark) {
              :root {
                --primary: #5b8df6; --on-primary: #ffffff; --background: #0e1116; --surface: #181c23;
                --text: #f3f4f6; --muted: #9aa2af; --border: #2b313b; --field: #181c23; --danger: #f87171;
              }
            }
            Screen { background: var(--background); }
            Text { color: var(--text); font-size: 16; line-height: 1.4; }
            Row { gap: 8; align-items: center; }
            Column { gap: 8; }
            Button {
              background: var(--primary); color: var(--on-primary); font-size: 16; font-weight: 600;
              padding: 0 18; height: 46; border-radius: 12; text-align: center;
              transition: transform 120ms ease-out, opacity 150ms, background 150ms;
            }
            Button:active { transform: scale(0.97); opacity: 0.85; }
            Button:disabled { opacity: 0.4; }
            .secondary { background: transparent; color: var(--primary); border: 1px solid var(--border); }
            .danger { background: var(--danger); }
            TextField {
              background: var(--field); color: var(--text); border: 1px solid var(--border); border-radius: 12;
              height: 46; padding: 0 14; font-size: 16; transition: border-color 150ms;
            }
            TextField:focus { border-color: var(--primary); }
            TextField:disabled { opacity: 0.5; }
            Checkbox { color: var(--text); font-size: 16; min-height: 32; }
            Switch { color: var(--text); font-size: 16; min-height: 34; }
            Checkbox:disabled { opacity: 0.4; }
            Switch:disabled { opacity: 0.4; }
            Divider { height: 1; background: var(--border); }
            Spinner { width: 28; height: 28; color: var(--primary); align-self: center; }
            Header { height: 52; gap: 4; align-items: center; padding: 0 8; }
            HeaderTitle { font-size: 18; font-weight: 700; color: var(--text); }
            """;
}
