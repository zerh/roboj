package roboj.ios;

import org.robovm.apple.foundation.NSAutoreleasePool;
import org.robovm.apple.uikit.UIApplication;
import org.robovm.apple.uikit.UIApplicationDelegateAdapter;
import org.robovm.apple.uikit.UIApplicationLaunchOptions;
import org.robovm.apple.uikit.UIScene;
import org.robovm.apple.uikit.UISceneConnectionOptions;
import org.robovm.apple.uikit.UISceneSession;
import org.robovm.apple.uikit.UIViewController;
import org.robovm.apple.uikit.UIWindow;
import org.robovm.apple.uikit.UIWindowScene;
import org.robovm.apple.uikit.UIWindowSceneDelegateAdapter;
import org.robovm.objc.annotation.CustomClass;
import org.robovm.rt.annotation.ForceLinkClass;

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

        @Override
        public void willConnect(UIScene scene, UISceneSession session, UISceneConnectionOptions options) {
            if (!(scene instanceof UIWindowScene)) return;
            UIViewController controller = new UIViewController();
            controller.setView(new RobojView(new @MAIN@(), controller));
            window = new UIWindow((UIWindowScene) scene);
            window.setRootViewController(controller);
            window.makeKeyAndVisible();
        }
    }

    public static void main(String[] args) {
        IosZones.register();
        try (NSAutoreleasePool pool = new NSAutoreleasePool()) {
            UIApplication.main(args, null, AppDelegate.class);
        }
    }
}
