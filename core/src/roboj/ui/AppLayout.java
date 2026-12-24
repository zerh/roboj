package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import roboj.signal.Signal;

/**
 * Main structure of the app, like Vaadin's AppLayout. On phones it shows tabs at the bottom (or a
 * side menu with more than five sections); on wide screens, a fixed menu.
 *
 * <pre>
 * public class MainLayout extends AppLayout {
 *     public MainLayout() {
 *         title("My shop");
 *         item("Products", Icon.BOX, ProductsScreen::new);
 *         item("Settings", Icon.SETTINGS, SettingsScreen::new);
 *     }
 * }
 * </pre>
 */
public abstract class AppLayout extends Screen {
    private static final float WIDE = 700, SIDE = 250;

    private static final class Item {
        final String text;
        final Icon icon;
        final Supplier<Screen> make;
        Supplier<Integer> badge = () -> 0;
        Screen screen;

        Item(String text, Icon icon, Supplier<Screen> make) {
            this.text = text;
            this.icon = icon;
            this.make = make;
        }
    }

    private final List<Item> items = new ArrayList<>();
    private final Signal<Integer> selected = Signal.signal(0);
    private final Menu side = new Menu(), tabs = new Menu();
    private Component content;
    private String name = "";
    private boolean drawer, wide;

    protected AppLayout() {
        style("gap: 0");
        side.addClass("side-menu");
        tabs.addClass("tab-bar");
        addChild(0, side);
        addChild(1, tabs);
        bind(() -> showItem(selected.get()));
    }

    /** Name of the app, at the top of the side menu. */
    @Override
    protected void title(String text) {
        name = text;
        rebuild();
    }

    protected final void item(String text, Icon icon, Supplier<Screen> screen) {
        items.add(new Item(text, icon, screen));
        rebuild();
    }

    /** With a number over the icon; zero is not shown. */
    protected final void item(String text, Icon icon, Supplier<Screen> screen, Supplier<Integer> badge) {
        Item item = new Item(text, icon, screen);
        item.badge = badge;
        items.add(item);
        rebuild();
    }

    /** Uses a side menu on phones too, instead of tabs. */
    protected final void drawer() {
        drawer = true;
    }

    /** Switches section. */
    public final void select(int index) {
        if (index >= 0 && index < items.size()) selected.set(index);
    }

    public final int selected() {
        return selected.peek();
    }

    /** Screen of each section; null if it has not been opened yet. */
    public final List<Screen> pages() {
        List<Screen> out = new ArrayList<>();
        for (Item i : items) out.add(i.screen);
        return out;
    }

    /** The screen of a section, created if needed. */
    public final Screen page(int index) {
        Item i = items.get(index);
        if (i.screen == null) i.screen = i.make.get();
        return i.screen;
    }

    private boolean usesDrawer() {
        return drawer || items.size() > 5;
    }

    private void rebuild() {
        side.removeAll();
        tabs.removeAll();
        fill(side);
        for (int i = 0; i < items.size(); i++) tabs.add(new Tab(i));
    }

    private void fill(Menu menu) {
        if (!name.isEmpty()) menu.add(new Text(name).addClass("menu-title"));
        for (int i = 0; i < items.size(); i++) {
            int index = i;
            Item item = items.get(i);
            menu.add(new Row(
                    new IconView(item.icon).addClass("menu-icon").addClass("menu-on", () -> selected.get() == index),
                    new Text(item.text).addClass("menu-text").addClass("menu-on", () -> selected.get() == index).grow(),
                    new Text(() -> "" + item.badge.get()).addClass("menu-badge").visible(() -> item.badge.get() > 0)
            ).addClass("menu-item").addClass("menu-item-on", () -> selected.get() == index).onTap(() -> {
                ui.close(menu);
                select(index);
            }));
        }
    }

    private void showItem(int index) {
        if (items.isEmpty()) return;
        Screen next = roboj.signal.Reactive.untracked(() -> page(index));
        if (next == content) return;
        if (content != null) {
            ui.focus(null);
            removeChild(content);
        }
        content = next;
        addChild(2, next);
    }

    /** False when the menu is already in view. */
    final boolean needsMenuButton() {
        return !wide && usesDrawer();
    }

    final void openDrawer() {
        Menu menu = new Menu();
        menu.addClass("side-menu");
        fill(menu);
        ui.open(new Overlay(Overlay.Kind.DRAWER, menu, null));
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        wide = availW >= WIDE;
        side.appear(wide);
        tabs.appear(!wide && !usesDrawer());
        float left = 0, bottom = 0;
        if (side.shown) {
            side.layout(SIDE, true, availH, true);
            left = SIDE;
        }
        if (tabs.shown) {
            tabs.layout(availW, true, INF, false);
            bottom = tabs.h;
            tabs.y = availH - tabs.h;
        }
        if (content != null) {
            content.layout(availW - left, true, availH - bottom, true);
            content.x = left;
        }
        contentW = availW;
        contentH = availH;
    }

    @Override
    void arrange() {}

    /** Menu container. Its background reaches the window edges, behind the system bars. */
    private final class Menu extends Container {
        Menu() {
            super(false);
        }

        private boolean isTabs() {
            return this == tabs;
        }

        @Override
        String typeName() {
            return "Menu";
        }

        @Override
        void measure(float availW, boolean fillW, float availH, boolean fillH) {
            if (!isTabs()) {
                super.measure(availW, fillW, availH, fillH);
                return;
            }
            float each = availW / Math.max(1, children.size());
            contentH = 0;
            for (int i = 0; i < children.size(); i++) {
                Component c = children.get(i);
                c.layout(each, true, INF, false);
                contentH = Math.max(contentH, c.h);
            }
            contentW = availW;
        }

        @Override
        void arrange() {
            if (!isTabs()) {
                super.arrange();
                return;
            }
            for (int i = 0; i < children.size(); i++) {
                children.get(i).x = insetX() + i * innerW() / children.size();
                children.get(i).y = insetY();
            }
        }

        @Override
        void paintContent(Canvas c) {
            int bg = visual(Prop.BACKGROUND_COLOR, 0), line = ui.theme.color("--border");
            float top = ui.insetTop(), bottom = ui.insetBottom();
            if (isTabs()) {
                c.fillRect(0, h, w, bottom, bg);
                c.fillRect(0, 0, w, 1, line);
            } else {
                c.fillRect(0, -top, w, top, bg);
                c.fillRect(0, h, w, bottom, bg);
                c.fillRect(w - 1, -top, 1, h + top + bottom, line);
            }
        }
    }

    /** Bottom tab. */
    private final class Tab extends Component {
        private final int index;

        Tab(int index) {
            this.index = index;
            addClass("tab-on", () -> selected.get() == index);
            bind(() -> {
                items.get(index).badge.get();
                repaint();
            });
            onTap(() -> select(index));
        }

        @Override
        String typeName() {
            return "Tab";
        }

        @Override
        void measure(float availW, boolean fillW, float availH, boolean fillH) {
            contentW = availW;
            contentH = 44;
        }

        @Override
        void paintContent(Canvas c) {
            Item item = items.get(index);
            int color = visual(Prop.COLOR, 0);
            IconView.draw(c, item.icon, w / 2 - 12, insetY() + 3, 24, color);
            Font f = style.font();
            String text = Text.breakLines(ui.platform.texts(), item.text, f, w - 6, 1).get(0);
            c.text(text, (w - ui.textWidth(text, f)) / 2, insetY() + 41, f, color);
            int n = item.badge.get();
            if (n > 0) {
                String label = n > 99 ? "99+" : "" + n;
                Font small = new Font(11, 700);
                float bw = Math.max(17, ui.textWidth(label, small) + 9);
                c.fillRoundRect(w / 2 + 5, insetY(), bw, 17, 8.5f, ui.theme.color("--danger"));
                c.text(label, w / 2 + 5 + (bw - ui.textWidth(label, small)) / 2, insetY() + 12.5f, small, 0xFFFFFFFF);
            }
        }

        @Override
        String role() {
            return "tab";
        }

        @Override
        String accessibleText() {
            int n = items.get(index).badge.get();
            return items.get(index).text + (n > 0 ? ", " + n : "") + (selected.peek() == index ? Words.say(", seleccionada", ", selected") : "");
        }
    }
}
