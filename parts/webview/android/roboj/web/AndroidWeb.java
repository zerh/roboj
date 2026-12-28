package roboj.web;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.graphics.Bitmap;
import android.net.Uri;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.util.Locale;
import java.util.Set;
import roboj.android.AndroidHost;
import roboj.device.Links;
import roboj.platform.Words;
import roboj.plugin.NativeBox;
import roboj.ui.DrawnBox;
import roboj.ui.Icon;

/** Android System WebView, which is Chrome and updates by itself. */
public final class AndroidWeb implements Web {
    private static final String RES = "file:///android_asset/";
    /** The others, such as {@code tel:}, are for another app. */
    private static final Set<String> INSIDE = Set.of("https", "http", "file", "about", "data", "blob", "javascript");

    private final AndroidHost host;

    public AndroidWeb(AndroidHost host) {
        this.host = host;
    }

    @Override
    public Engine open(Events events, boolean listens) {
        try {
            return new Browser(host, events, listens);
        } catch (RuntimeException e) {
            // Android System WebView is an app: it can be disabled, or updating at this moment.
            return new Missing(events);
        }
    }

    private record Missing(Events events) implements Engine {
        private void say() {
            events.failed(Words.say("Este teléfono no tiene activo Android System WebView", "Android System WebView is not enabled on this phone"));
        }

        @Override public NativeBox box() { return new DrawnBox(Icon.GLOBE, () -> "", null); }
        @Override public void load(String url) { say(); }
        @Override public void file(String name) { say(); }
        @Override public void html(String text) { say(); }
        @Override public void back() {}
        @Override public void reload() { say(); }
        @Override public void run(String script) {}
        @Override public void close() {}
    }

    private static final class Browser implements Engine {
        private final Events events;
        private final WebView web;
        private final NativeBox box;
        /** Android closes it when it runs out of memory. */
        private boolean gone;

        @SuppressLint({"SetJavaScriptEnabled", "JavascriptInterface"})
        Browser(AndroidHost host, Events events, boolean listens) {
            this.events = events;
            web = new WebView(host.activity());
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            s.setBuiltInZoomControls(true);
            s.setDisplayZoomControls(false);
            s.setAllowFileAccess(false);
            s.setAllowContentAccess(false);
            web.setWebViewClient(new Client());
            web.setWebChromeClient(new Chrome(host));
            if (listens) web.addJavascriptInterface(new Object() {
                @JavascriptInterface
                public void send(String text) {
                    events.message(text);
                }
            }, "roboj");
            box = host.embed(web);
        }

        private void moved(String url) {
            if (url == null || url.equals("about:blank")) url = "";
            events.address(url.equals(RES) ? "" : url.startsWith(RES) ? Uri.decode(url.substring(RES.length())) : url);
            events.canGoBack(web.canGoBack());
        }

        private final class Client extends WebViewClient {
            private boolean failed;

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String scheme = request.getUrl().getScheme();
                if (!request.isForMainFrame() || scheme == null || INSIDE.contains(scheme.toLowerCase(Locale.ROOT))) return false;
                Links.open(request.getUrl().toString());
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap icon) {
                failed = false;
                events.loading(true);
                events.failed("");
                moved(url);
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean again) {
                if (!failed) moved(url);
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (!request.isForMainFrame()) return;
                failed = true;
                events.failed(String.valueOf(error.getDescription()));
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                events.loading(false);
                events.canGoBack(view.canGoBack());
                events.loaded();
            }

            @Override
            public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                gone = true;
                events.loading(false);
                events.failed("Android closed the page");
                return true;
            }
        }

        private final class Chrome extends WebChromeClient {
            private final AndroidHost host;

            Chrome(AndroidHost host) {
                this.host = host;
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                events.title(title == null ? "" : title);
            }

            /** {@code <input type="file">}. */
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> done, FileChooserParams wants) {
                try {
                    return host.start(wants.createIntent(), (ok, data) -> done.onReceiveValue(FileChooserParams.parseResult(ok ? Activity.RESULT_OK : Activity.RESULT_CANCELED, data)));
                } catch (ActivityNotFoundException e) {
                    return false;
                }
            }
        }

        @Override public NativeBox box() { return box; }
        @Override public void load(String url) { if (!gone) web.loadUrl(url); }
        @Override public void file(String name) { if (!gone) web.loadUrl(RES + Uri.encode(name, "/?#=&")); }
        @Override public void html(String text) { if (!gone) web.loadDataWithBaseURL(RES, text, "text/html", "UTF-8", null); }
        @Override public void back() { if (!gone) web.goBack(); }
        @Override public void reload() { if (!gone) web.reload(); }
        @Override public void run(String script) { if (!gone) web.evaluateJavascript(script, null); }

        /** The box leaves the screen in a moment, and Android wants that first. */
        @Override
        public void close() {
            web.post(web::destroy);
        }
    }
}
