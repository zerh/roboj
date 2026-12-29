package roboj.ui;

import java.net.URI;

/** Entry point of the app. */
public abstract class App {
    /** What the app shows first: a {@link Screen} or an {@link AppLayout}. */
    public abstract Page start();

    /**
     * Someone tapped a link of this app, in a web page or in another app. It is the same whether the app
     * was closed or open: {@link #start} has always been called before. The links that are of the app go in
     * {@code roboj.properties}, as {@code links=shop}.
     *
     * <pre>
     * protected void onLink(URI link) {
     *     store.look(link.getPath());    // shop://product/7
     * }
     * </pre>
     *
     * Anyone can write a link, so what it says is only a proposal: ask before doing what cannot be undone.
     */
    protected void onLink(URI link) {}
}
