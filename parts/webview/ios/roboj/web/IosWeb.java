package roboj.web;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.foundation.NSBundle;
import org.robovm.apple.foundation.NSError;
import org.robovm.apple.foundation.NSKeyValueChangeInfo;
import org.robovm.apple.foundation.NSObject;
import org.robovm.apple.foundation.NSSet;
import org.robovm.apple.foundation.NSURL;
import org.robovm.apple.foundation.NSURLErrorCode;
import org.robovm.apple.uikit.UIAlertAction;
import org.robovm.apple.uikit.UIAlertActionStyle;
import org.robovm.apple.uikit.UIAlertController;
import org.robovm.apple.uikit.UIAlertControllerStyle;
import org.robovm.apple.uikit.UIEvent;
import org.robovm.apple.uikit.UITouch;
import org.robovm.apple.webkit.WKFrameInfo;
import org.robovm.apple.webkit.WKNavigation;
import org.robovm.apple.webkit.WKNavigationAction;
import org.robovm.apple.webkit.WKNavigationActionPolicy;
import org.robovm.apple.webkit.WKNavigationDelegateAdapter;
import org.robovm.apple.webkit.WKScriptMessage;
import org.robovm.apple.webkit.WKScriptMessageHandlerAdapter;
import org.robovm.apple.webkit.WKUIDelegateAdapter;
import org.robovm.apple.webkit.WKUserContentController;
import org.robovm.apple.webkit.WKUserScript;
import org.robovm.apple.webkit.WKUserScriptInjectionTime;
import org.robovm.apple.webkit.WKWebView;
import org.robovm.apple.webkit.WKWebViewConfiguration;
import org.robovm.apple.webkit.WKWindowFeatures;
import org.robovm.objc.block.VoidBlock1;
import org.robovm.objc.block.VoidBooleanBlock;
import roboj.device.Links;
import roboj.ios.IosHost;
import roboj.platform.Words;
import roboj.plugin.NativeBox;

/** WKWebView, which is Safari. */
public final class IosWeb implements Web {
    private static final String CHANNEL = "roboj";
    private static final String BRIDGE = "window.roboj = { send: function (text) { webkit.messageHandlers.roboj.postMessage(String(text)); } };";
    /** The others, such as {@code tel:}, are for another app. */
    private static final Set<String> INSIDE = new HashSet<>(Arrays.asList("https", "http", "file", "about", "data", "blob", "javascript"));
    private static final String[] WATCHED = {"loading", "title", "URL", "canGoBack"};

    private final IosHost host;

    public IosWeb(IosHost host) {
        this.host = host;
    }

    @Override
    public Engine open(Events events, boolean listens) {
        return new Browser(host, events, listens);
    }

    /** iOS also gives its touches to what is behind, and a list there would move too. */
    private static final class Page extends WKWebView {
        Page(WKWebViewConfiguration configuration) {
            super(new CGRect(0, 0, 1, 1), configuration);
        }

        @Override public void touchesBegan(NSSet<UITouch> touches, UIEvent event) {}
        @Override public void touchesMoved(NSSet<UITouch> touches, UIEvent event) {}
        @Override public void touchesEnded(NSSet<UITouch> touches, UIEvent event) {}
        @Override public void touchesCancelled(NSSet<UITouch> touches, UIEvent event) {}
    }

    private static final class Browser implements Engine {
        private final IosHost host;
        private final Events events;
        private final WKUserContentController scripts = new WKUserContentController();
        private final Page web;
        private final NativeBox box;
        private final boolean listens;
        // iOS does not keep them.
        private final Navigation navigation = new Navigation();
        private final Dialogs dialogs = new Dialogs();
        private final NSObject.NSKeyValueObserver watcher = new NSObject.NSKeyValueObserver() {
            @Override
            public void observeValue(String key, NSObject object, NSKeyValueChangeInfo change) {
                changed();
            }
        };

        Browser(IosHost host, Events events, boolean listens) {
            this.host = host;
            this.events = events;
            this.listens = listens;
            WKWebViewConfiguration configuration = new WKWebViewConfiguration();
            configuration.setAllowsInlineMediaPlayback(true);
            configuration.setUserContentController(scripts);
            if (listens) {
                scripts.addUserScript(new WKUserScript(BRIDGE, WKUserScriptInjectionTime.AtDocumentStart, false));
                scripts.addScriptMessageHandler(new WKScriptMessageHandlerAdapter() {
                    @Override
                    public void didReceiveScriptMessage(WKUserContentController from, WKScriptMessage message) {
                        events.message(String.valueOf(message.getBody()));
                    }
                }, CHANNEL);
            }
            web = new Page(configuration);
            web.setNavigationDelegate(navigation);
            web.setUIDelegate(dialogs);
            for (String key : WATCHED) web.addKeyValueObserver(key, watcher);
            box = host.embed(web);
        }

        private static String res() {
            return NSBundle.getMainBundle().getBundlePath() + "/";
        }

        private void changed() {
            events.loading(web.isLoading());
            events.canGoBack(web.canGoBack());
            String title = web.getTitle();
            events.title(title == null ? "" : title);
            NSURL url = web.getURL();
            if (url == null) return;
            String whole = "about:blank".equals(url.getAbsoluteString()) ? "" : url.getAbsoluteString();
            events.address(url.isFileURL() ? inRes(url.getPath() + "/", whole) : whole);
        }

        /** The name of a file of the app. The iPhone simulator writes the folders before it in two ways. */
        private static String inRes(String path, String other) {
            String res = res(), folder = res.substring(res.lastIndexOf('/', res.length() - 2));
            int at = path.lastIndexOf(folder), start = at + folder.length();
            return at < 0 ? other : path.length() > start ? path.substring(start, path.length() - 1) : "";
        }

        private final class Navigation extends WKNavigationDelegateAdapter {
            @Override
            public void decidePolicyForNavigationAction(WKWebView from, WKNavigationAction action, VoidBlock1<WKNavigationActionPolicy> decide) {
                NSURL url = action.getRequest().getURL();
                String scheme = url == null ? null : url.getScheme();
                boolean main = action.getTargetFrame() == null || action.getTargetFrame().isMainFrame();
                boolean outside = main && scheme != null && !INSIDE.contains(scheme.toLowerCase(Locale.ROOT));
                decide.invoke(outside ? WKNavigationActionPolicy.Cancel : WKNavigationActionPolicy.Allow);
                if (outside) Links.open(url.getAbsoluteString());
            }

            @Override
            public void didStartProvisionalNavigation(WKWebView from, WKNavigation navigation) {
                events.failed("");
            }

            @Override
            public void didFinishNavigation(WKWebView from, WKNavigation navigation) {
                events.loaded();
            }

            @Override
            public void didFailProvisionalNavigation(WKWebView from, WKNavigation navigation, NSError error) {
                failed(error);
            }

            @Override
            public void didFailNavigation(WKWebView from, WKNavigation navigation, NSError error) {
                failed(error);
            }

            private void failed(NSError error) {
                // Another page was asked for before this one was ready.
                if (error.getErrorCode() == NSURLErrorCode.Cancelled) return;
                events.failed(error.getLocalizedDescription());
            }

            @Override
            public void webContentProcessDidTerminate(WKWebView from) {
                from.reload();
            }
        }

        /** Android shows by itself what a page asks with JavaScript. iOS leaves it to the app. */
        private final class Dialogs extends WKUIDelegateAdapter {
            /** A link that asks for another tab. */
            @Override
            public WKWebView createWebView(WKWebView from, WKWebViewConfiguration configuration, WKNavigationAction action, WKWindowFeatures features) {
                from.loadRequest(action.getRequest());
                return null;
            }

            @Override
            public void runJavaScriptAlertPanel(WKWebView from, String message, WKFrameInfo frame, Runnable done) {
                UIAlertController alert = new UIAlertController(null, message, UIAlertControllerStyle.Alert);
                alert.addAction(new UIAlertAction("OK", UIAlertActionStyle.Default, a -> done.run()));
                host.controller().presentViewController(alert, true, null);
            }

            @Override
            public void runJavaScriptConfirmPanel(WKWebView from, String message, WKFrameInfo frame, VoidBooleanBlock done) {
                UIAlertController alert = new UIAlertController(null, message, UIAlertControllerStyle.Alert);
                alert.addAction(new UIAlertAction(Words.say("Cancelar", "Cancel"), UIAlertActionStyle.Cancel, a -> done.invoke(false)));
                alert.addAction(new UIAlertAction("OK", UIAlertActionStyle.Default, a -> done.invoke(true)));
                host.controller().presentViewController(alert, true, null);
            }
        }

        @Override public NativeBox box() { return box; }
        @Override public void back() { web.goBack(); }
        @Override public void reload() { web.reload(); }
        @Override public void run(String script) { web.evaluateJavaScript(script, null); }

        @Override
        public void load(String url) {
            NSURL to = new NSURL(url);
            if (to.getScheme() == null) events.failed(url);
            else web.loadURL(to);
        }

        @Override
        public void file(String name) {
            web.loadFileURL(new NSURL(new java.io.File(res() + name)), new NSURL(new java.io.File(res())));
        }

        @Override
        public void html(String text) {
            web.loadHTMLString(text, new NSURL(new java.io.File(res())));
        }

        @Override
        public void close() {
            for (String key : WATCHED) web.removeKeyValueObserver(key, watcher);
            web.stopLoading();
            web.setNavigationDelegate(null);
            web.setUIDelegate(null);
            if (listens) scripts.removeScriptMessageHandler(CHANNEL);
        }
    }
}
