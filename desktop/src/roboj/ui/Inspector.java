package roboj.ui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** What the simulator knows about a component on screen. It does not go into the app. */
public final class Inspector {
    private Inspector() {}

    /** A property of {@code styles.css}: what is written, what it is worth and where it is. */
    public record Property(String name, String written, String value, String where) {}

    /** The deepest component at a point of the window, or null. */
    public static Node at(UI ui, float x, float y) {
        Component root = ui.root(), found = root == null ? null : root.hit(x, y);
        return found == null ? null : new Node(found);
    }

    /** A component, until the screen closes. */
    public static final class Node {
        private final Component component;

        private Node(Component component) {
            this.component = component;
        }

        public boolean onScreen() {
            return component.ui != null && component.present();
        }

        /** Its class, with the package if it belongs to the app. */
        public String type() {
            Class<?> c = component.getClass();
            while (c.isAnonymousClass()) c = c.getSuperclass();
            return c.getPackageName().equals("roboj.ui") ? component.typeName() : c.getName();
        }

        /** As it would be written in {@code styles.css}: {@code Button.secondary:disabled}. */
        public String selector() {
            return component.typeName() + component.classes.stream().sorted().map(c -> "." + c).collect(Collectors.joining())
                    + component.states.stream().sorted().map(s -> ":" + s).collect(Collectors.joining());
        }

        public String text() {
            return component.accessibleText();
        }

        /** Left, top, width and height in the window. */
        public float[] box() {
            float[] p = component.windowPosition();
            return new float[] {p[0], p[1], component.w, component.h};
        }

        /** What contains it, from the screen to itself. */
        public List<Node> path() {
            List<Node> out = new ArrayList<>();
            for (Component c = component; c != null; c = c.parent) out.add(0, new Node(c));
            return out;
        }

        /** The styles that count, with the ones of {@code styles.css} and {@code style(...)} first. */
        public List<Property> styles() {
            if (component.ui == null) return List.of();
            StyleSheet sheet = component.ui.theme;
            Map<Prop, Css.Decl> last = new EnumMap<>(Prop.class);
            for (Css.Decl d : sheet.written(component.typeName(), component.classes, component.states)) last.put(d.prop(), d);
            for (Css.Decl d : component.inline) last.put(d.prop(), d);
            List<Property> yours = new ArrayList<>(), builtIn = new ArrayList<>();
            for (Css.Decl d : last.values()) {
                Property p = new Property(d.prop().css, d.value(), sheet.resolved(d), d.where());
                (d.where().startsWith("roboj.css") ? builtIn : yours).add(p);
            }
            yours.addAll(builtIn);
            return joined(yours);
        }

        /** The four sides of {@code padding} and {@code margin} in one line, if they were written together. */
        private static List<Property> joined(List<Property> all) {
            List<Property> out = new ArrayList<>();
            for (int i = 0; i < all.size(); i++) {
                Property top = all.get(i);
                String name = top.name.replace("-top", "");
                if (top.name.endsWith("-top") && i + 3 < all.size()) {
                    Property right = all.get(i + 1), bottom = all.get(i + 2), left = all.get(i + 3);
                    if (left.name.equals(name + "-left") && top.where.equals(right.where) && top.where.equals(bottom.where) && top.where.equals(left.where)) {
                        String value = top.value + " " + right.value + " " + bottom.value + " " + left.value;
                        out.add(new Property(name, value, value, top.where));
                        i += 3;
                        continue;
                    }
                }
                out.add(top);
            }
            return out;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Node n && n.component == component;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(component);
        }
    }
}
