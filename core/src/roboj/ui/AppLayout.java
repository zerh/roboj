package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.function.BiConsumer;
import roboj.platform.Words;
import roboj.signal.Signal;

/**
 * Main structure of the app, like Vaadin's AppLayout. On phones it shows tabs at the bottom (or a
 * side menu with more than five sections); on wide screens, a fixed menu.
 *
 * <pre>
 * public class MainLayout extends AppLayout {
 *     public MainLayout() {
 *         title("My shop");
 *         addTabs(
 *             new Tab("Products", Icon.BOX, ProductsScreen::new).badge(Store::lowStock),
 *             new Tab("Settings", Icon.SETTINGS, SettingsScreen::new)
 *         );
 *     }
 * }
 * </pre>
 */
public abstract class AppLayout extends Page {
    private static final float WIDE = 700, SIDE = 250;

    private final List<Tab> tabs = new ArrayList<>();
    private final Signal<Integer> selected = Signal.signal(0);
    private final Menu side = new Menu(), bar = new Menu();
    private Component content;
    private Supplier<String> name;
    private boolean drawer, wide;

    protected AppLayout() {
        style("gap: 0");
        side.addClass("side-menu");
        bar.addClass("tab-bar");
        addChild(0, side);
        addChild(1, bar);
        bind(() -> show(selected.get()));
    }

    /** Name of the app, at the top of the side menu. */
    protected final void title(String text) {
        title(() -> text);
    }

    /** A name that changes with the language. */
    protected final void title(Supplier<String> text) {
        name = text;
        rebuild();
    }

    /** Adds sections, in order. The first one is shown at the start. */
    protected final void addTabs(Tab... items) {
        tabs.addAll(List.of(items));
        rebuild();
    }

    /** Uses a side menu on phones too, instead of tabs at the bottom. */
    protected final void useDrawer() {
        drawer = true;
    }

    /** Goes to another section. */
    public final void select(Tab tab) {
        select(tabs.indexOf(tab));
    }

    /** The section on screen. */
    public final Tab selected() {
        return tabs.get(selected.peek());
    }

    final void select(int index) {
        if (index >= 0 && index < tabs.size()) selected.set(index);
    }

    /** Leaves this layout as {@code old} was, with {@code copy} for each section already opened. */
    final void restore(AppLayout old, BiConsumer<Screen, Screen> copy) {
        for (int i = 0; i < Math.min(tabs.size(), old.tabs.size()); i++) {
            if (old.tabs.get(i).opened()) copy.accept(old.tabs.get(i).screen(), tabs.get(i).screen());
        }
        select(old.selected.peek());
    }

    private boolean usesDrawer() {
        return drawer || tabs.size() > 5;
    }

    private void rebuild() {
        side.removeAll();
        bar.removeAll();
        fill(side);
        for (int i = 0; i < tabs.size(); i++) bar.add(new TabButton(tabs.get(i), i));
    }

    private void fill(Menu menu) {
        if (name != null) menu.add(new Text(name).addClass("menu-title"));
        for (int i = 0; i < tabs.size(); i++) {
            int index = i;
            Tab tab = tabs.get(i);
            menu.add(new Row(
                    new IconView(tab.icon).addClass("menu-icon").addClass("menu-on", () -> selected.get() == index),
                    new Text(tab::text).addClass("menu-text").addClass("menu-on", () -> selected.get() == index).grow(),
                    new Text(() -> "" + tab.count()).addClass("menu-badge").visible(() -> tab.count() > 0)
            ).addClass("menu-item").addClass("menu-item-on", () -> selected.get() == index).onTap(() -> {
                ui.close(menu);
                select(index);
            }));
        }
    }

    private void show(int index) {
        if (tabs.isEmpty()) return;
        Screen next = roboj.signal.Reactive.untracked(tabs.get(index)::screen);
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
        bar.appear(!wide && !usesDrawer());
        float left = 0, bottom = 0;
        if (side.shown) {
            side.layout(SIDE, true, availH, true);
            left = SIDE;
        }
        if (bar.shown) {
            bar.layout(availW, true, INF, false);
            bottom = bar.h;
            bar.y = availH - bar.h;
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
    private final class Menu extends Container<Menu> {
        Menu() {
            super(false);
        }

        private boolean isBar() {
            return this == bar;
        }

        @Override
        String typeName() {
            return "Menu";
        }

        @Override
        void measure(float availW, boolean fillW, float availH, boolean fillH) {
            if (!isBar()) {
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
            if (!isBar()) {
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
            float top = ui.insetTop, bottom = ui.insetBottom, left = ui.insetLeft, right = ui.insetRight;
            if (isBar()) {
                c.fillRect(0, h, w, bottom, bg);
                c.fillRect(-left, 0, left, h + bottom, bg);
                c.fillRect(w, 0, right, h + bottom, bg);
                c.fillRect(-left, 0, left + w + right, 1, line);
            } else {
                c.fillRect(0, -top, w, top, bg);
                c.fillRect(0, h, w, bottom, bg);
                c.fillRect(-left, -top, left, h + top + bottom, bg);
                c.fillRect(w - 1, -top, 1, h + top + bottom, line);
            }
        }
    }

    /** A tab drawn in the bottom bar. */
    private final class TabButton extends Fluent<TabButton> {
        private final Tab tab;
        private final int index;

        TabButton(Tab tab, int index) {
            this.tab = tab;
            this.index = index;
            addClass("tab-on", () -> selected.get() == index);
            bind(() -> {
                tab.count();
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
            int color = visual(Prop.COLOR, 0);
            IconView.draw(c, tab.icon, w / 2 - 12, insetY() + 3, 24, color);
            Font f = style.font();
            String text = Text.breakLines(ui.platform.texts(), tab.text(), f, w - 6, 1).get(0);
            c.text(text, (w - ui.textWidth(text, f)) / 2, insetY() + 41, f, color);
            int n = tab.count();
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
            int n = tab.count();
            return tab.text() + (n > 0 ? ", " + n : "") + (selected.peek() == index ? Words.say(", seleccionada", ", selected") : "");
        }
    }
}
