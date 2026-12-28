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

    /** Runs JavaScript in the page. For an answer, the script calls {@code roboj.send}. */
    public void run(String script) {
        if (engine != null) engine.run(script);
        else scripts.add(script);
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
        scripts.forEach(engine::run);
        scripts.clear();
        return engine.box();
    }

    @Override
    protected void closed() {
        engine.close();
        engine = null;
        // When it is back, the person finds the page where it was.
        String last = address.peek();
        if (!last.isEmpty()) open(last);
        canGoBack.set(false);
        loading.set(false);
    }

    private final class Heard implements Web.Events {
        private boolean stale;

        private <T> void put(Signal<T> signal, T value) {
            Services.onUi(() -> {
                stale |= engine == null;
                if (stale) return;
                signal.set(value);
                refresh();
            });
        }

        @Override public void loading(boolean now) { put(loading, now); }
        @Override public void address(String now) { put(address, now); }
        @Override public void title(String now) { put(title, now); }
        @Override public void canGoBack(boolean now) { put(canGoBack, now); }
        @Override public void failed(String why) { put(error, why); }

        @Override
        public void message(String text) {
            Services.onUi(() -> {
                if (engine != null && !stale && onMessage != null) onMessage.accept(text);
            });
        }
    }
}
