package roboj.ui;

import java.util.function.Supplier;

/** A section of an {@link AppLayout}: its name, its icon and the screen it opens. */
public final class Tab {
    private final Supplier<String> text;
    final Icon icon;
    private final Supplier<Screen> make;
    private Supplier<Integer> badge = () -> 0;
    private Screen screen;

    /** The screen is created the first time the tab is opened, and then kept. */
    public Tab(String text, Icon icon, Supplier<Screen> screen) {
        this(() -> text, icon, screen);
    }

    /** With a name that changes with the language. */
    public Tab(Supplier<String> text, Icon icon, Supplier<Screen> screen) {
        this.text = text;
        this.icon = icon;
        make = screen;
    }

    /** A number over the icon, which follows the signals it reads. Zero is not shown. */
    public Tab badge(Supplier<Integer> count) {
        badge = count;
        return this;
    }

    String text() {
        return text.get();
    }

    int count() {
        return badge.get();
    }

    boolean opened() {
        return screen != null;
    }

    Screen screen() {
        if (screen == null) screen = make.get();
        return screen;
    }
}
