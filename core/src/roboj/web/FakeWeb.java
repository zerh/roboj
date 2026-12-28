package roboj.web;

import java.util.ArrayList;
import java.util.List;
import roboj.plugin.NativeBox;
import roboj.plugin.Plugins;
import roboj.ui.DrawnBox;
import roboj.ui.Icon;

/**
 * The one that {@code roboj test} uses. The test does what the page would do:
 *
 * <pre>
 * app.tap("Pay");
 * FakeWeb.now().says("paid");
 * assert app.sees("Thank you");
 * </pre>
 */
public final class FakeWeb implements Web {
    private Page last;

    /** The page that opened last. */
    public static Page now() {
        if (!(Plugins.get(Web.class) instanceof FakeWeb web) || web.last == null) throw new IllegalStateException("No web page is open");
        return web.last;
    }

    @Override
    public Engine open(Events events, boolean listens) {
        return last = new Page(events, listens);
    }

    /** An open page. */
    public static final class Page implements Engine {
        private final Events events;
        private final boolean listens;
        private String showing = "";
        private boolean open = true;
        /** The JavaScript that the app ran. */
        public final List<String> scripts = new ArrayList<>();

        private Page(Events events, boolean listens) {
            this.events = events;
            this.listens = listens;
        }

        /** What the app put there: an address, a file or the page itself. */
        public String showing() {
            return showing;
        }

        /** False when it is no longer on screen. */
        public boolean isOpen() {
            return open;
        }

        /** As if the page called {@code roboj.send}. */
        public void says(String text) {
            if (!listens) throw new IllegalStateException("The page does not have roboj.send: the WebView needs onMessage");
            events.message(text);
        }

        /** As if the person followed a link. */
        public void goes(String url, String title) {
            showing = url;
            events.address(url);
            events.title(title);
            events.canGoBack(true);
        }

        /** As if there were no internet. */
        public void fails(String why) {
            events.failed(why);
        }

        private void show(String what) {
            showing = what;
            events.loading(false);
            events.loaded();
        }

        @Override public NativeBox box() { return new DrawnBox(Icon.GLOBE, () -> showing, null); }
        @Override public void load(String url) { show(url); }
        @Override public void file(String name) { show(name); }
        @Override public void html(String text) { show(text); }
        @Override public void back() { events.canGoBack(false); }
        @Override public void reload() {}
        @Override public void run(String script) { scripts.add(script); }
        @Override public void close() { open = false; }
    }
}
