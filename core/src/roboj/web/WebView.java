package roboj.web;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.plugin.NativeBox;
import roboj.plugin.Plugins;
import roboj.signal.Signal;
import roboj.ui.NativeView;

/**
 * A web page inside the app, with the browser of the phone:
 *
 * <pre>add(new WebView("https://example.com").grow());</pre>
 *
 * It also opens a page of the app itself, {@code new WebView("help.html")}, which is in {@code res/}.
 * What it does is in signals: {@link #loading}, {@link #title}, {@link #address}, {@link #canGoBack}
 * and {@link #error}.
 *
 * <p>A page can talk to the app. After {@link #onMessage}, its JavaScript has {@code roboj.send("text")}.
 * Use it only with pages that you trust: any other one that opens there has it too.
 */
public final class WebView extends NativeView<WebView> {
    /** Whether a page is on its way. */
    public final Signal<Boolean> loading = new Signal<>(false);
    public final Signal<Boolean> canGoBack = new Signal<>(false);
    /** What the page calls itself. */
    public final Signal<String> title = new Signal<>("");
    /** Where it is now, after the links that the person followed. */
    public final Signal<String> address = new Signal<>("");
    /** Why the last page did not open, or empty. */
    public final Signal<String> error = new Signal<>("");

    private Web.Engine engine;
    /** What to show when it gets on screen. */
    private Consumer<Web.Engine> content = e -> {};
    /** Whether there is a page to run JavaScript in. */
    private boolean settled;
    /** What was asked for before that. */
    private final List<String> scripts = new ArrayList<>();
    private Consumer<String> onMessage;

    public WebView() {}

    /** An address, or a file of {@code res/}. */
    public WebView(String page) {
        open(page);
    }

    /** An address, or a file of {@code res/}. Phones only open {@code https}. */
    public WebView open(String page) {
        address.set(page);
        return show(page.matches("[a-zA-Z][a-zA-Z0-9+.-]*:.*") ? e -> e.load(page) : e -> e.file(page));
    }

    /** A page written by the app. Its images and links start in {@code res/}. */
    public WebView html(String text) {
        address.set("");
        return show(e -> e.html(text));
    }

    private WebView show(Consumer<Web.Engine> next) {
        content = next;
        error.set("");
        settled = false;
        if (engine != null) next.accept(engine);
        return this;
    }

    /** To the page before. Nothing happens if there is none: see {@link #canGoBack}. */
    public void goBack() {
        if (engine != null) engine.back();
    }

    public void reload() {
        error.set("");
        if (engine != null) engine.reload();
    }

    /** Runs JavaScript in the page, once it has loaded. For an answer, the script calls {@code roboj.send}. */
    public void run(String script) {
        scripts.add(script);
        flush();
    }

    private void flush() {
        if (engine == null || !settled) return;
        List<String> now = List.copyOf(scripts);
        scripts.clear();
        now.forEach(engine::run);
    }

    /** What the page says with {@code roboj.send("text")}. Say it before the component is on screen. */
    public WebView onMessage(Consumer<String> action) {
        onMessage = action;
        return this;
    }

    @Override
    protected NativeBox open() {
        engine = Plugins.get(Web.class).open(new Heard(), onMessage != null);
        content.accept(engine);
        return engine.box();
    }

    @Override
    protected void closed() {
        engine.close();
        engine = null;
        settled = false;
        scripts.clear();
        // When it is back, the person finds the page where it was.
        String last = address.peek();
        if (!last.isEmpty()) open(last);
        canGoBack.set(false);
        loading.set(false);
    }

    private final class Heard implements Web.Events {
        private boolean stale;

        private void now(Runnable action) {
            Services.onUi(() -> {
                stale |= engine == null;
                if (!stale) action.run();
            });
        }

        private <T> void put(Signal<T> signal, T value) {
            now(() -> {
                signal.set(value);
                refresh();
            });
        }

        private void settled(boolean yes) {
            now(() -> {
                settled = yes;
                flush();
            });
        }

        @Override
        public void loading(boolean now) {
            now(() -> {
                if (now != loading.peek()) settled = !now;
                loading.set(now);
                flush();
            });
        }

        @Override public void loaded() { settled(true); }
        @Override public void address(String now) { put(address, now); }
        @Override public void title(String now) { put(title, now); }
        @Override public void canGoBack(boolean now) { put(canGoBack, now); }

        @Override
        public void failed(String why) {
            put(error, why);
            // The page of before is still there.
            if (!why.isEmpty()) settled(true);
        }

        @Override
        public void message(String text) {
            now(() -> {
                if (onMessage != null) onMessage.accept(text);
            });
        }
    }
}
