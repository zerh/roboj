package roboj.ios;

import org.robovm.apple.foundation.NSAutoreleasePool;
import org.robovm.apple.foundation.NSSet;
import org.robovm.apple.uikit.UIApplication;
import org.robovm.apple.uikit.UIApplicationDelegateAdapter;
import org.robovm.apple.uikit.UIApplicationLaunchOptions;
import org.robovm.apple.uikit.UIOpenURLContext;
import org.robovm.apple.uikit.UIScene;
import org.robovm.apple.uikit.UISceneConnectionOptions;
import org.robovm.apple.uikit.UISceneSession;
import org.robovm.apple.uikit.UIViewController;
import org.robovm.apple.uikit.UIWindow;
import org.robovm.apple.uikit.UIWindowScene;
import org.robovm.apple.uikit.UIWindowSceneDelegateAdapter;
import org.robovm.objc.annotation.CustomClass;
import org.robovm.rt.annotation.ForceLinkClass;
import roboj.ui.AppState;

@ForceLinkClass(Main.SceneDelegate.class)
public class Main {
    public static class AppDelegate extends UIApplicationDelegateAdapter {
        @Override
        public boolean didFinishLaunching(UIApplication application, UIApplicationLaunchOptions options) {
            return true;
        }
    }

    /** Info.plist.xml names this class; {@code preload} makes it visible to iOS. */
    @CustomClass(preload = true)
    public static class SceneDelegate extends UIWindowSceneDelegateAdapter {
        private UIWindow window;
        private RobojView view;
        private boolean hidden;

        @Override
        public void willConnect(UIScene scene, UISceneSession session, UISceneConnectionOptions options) {
            if (!(scene instanceof UIWindowScene)) return;
            UIViewController controller = new UIViewController();
            view = new RobojView(new @MAIN@(), controller);
            controller.setView(view);
            window = new UIWindow((UIWindowScene) scene);
            window.setRootViewController(controller);
            window.makeKeyAndVisible();
            tell(options.getURLContexts());
        }

        @Override
        public void openURLContexts(UIScene scene, NSSet<UIOpenURLContext> links) {
            tell(links);
        }

        private void tell(NSSet<UIOpenURLContext> links) {
            if (view == null || links == null) return;
            for (UIOpenURLContext link : links) view.link(link.getURL().getAbsoluteString());
        }

        @Override
        public void sceneDidBecomeActive(UIScene scene) {
            hidden = false;
            tell(AppState.ACTIVE);
        }

        @Override
        public void sceneWillResignActive(UIScene scene) {
            tell(AppState.COVERED);
        }

        @Override
        public void sceneDidEnterBackground(UIScene scene) {
            hidden = true;
            tell(AppState.HIDDEN);
        }

        /** iOS also says it when the app opens, and then nothing covers it. */
        @Override
        public void sceneWillEnterForeground(UIScene scene) {
            if (hidden) tell(AppState.COVERED);
        }

        private void tell(AppState state) {
            if (view != null) view.appState(state);
        }
    }

    public static void main(String[] args) {
        IosZones.register();
        try (NSAutoreleasePool pool = new NSAutoreleasePool()) {
            UIApplication.main(args, null, AppDelegate.class);
        }
    }
}
