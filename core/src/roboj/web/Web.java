package roboj.web;

import roboj.plugin.NativeBox;

/** The browser that each phone has inside. Apps use {@link WebView}. */
public interface Web {
    /** {@code listens} is whether the pages have {@code roboj.send(...)}. */
    Engine open(Events events, boolean listens);

    interface Engine {
        NativeBox box();

        void load(String url);

        /** A file of {@code res/}. */
        void file(String name);

        /** Its images and links start in {@code res/}. */
        void html(String text);

        void back();

        void reload();

        void run(String script);

        /** After its box has closed. */
        void close();
    }

    /** What happens in it. It can come from any thread. */
    interface Events {
        void loading(boolean now);

        /** The page is whole, and its JavaScript can be called. */
        void loaded();

        /** For a file of {@code res/}, its name. */
        void address(String now);

        void title(String now);

        void canGoBack(boolean now);

        void failed(String why);

        void message(String text);
    }
}
