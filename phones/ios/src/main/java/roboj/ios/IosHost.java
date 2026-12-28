package roboj.ios;

import org.robovm.apple.uikit.UIView;
import org.robovm.apple.uikit.UIViewController;
import roboj.plugin.NativeBox;

/** What a plugin gets from the app on the iPhone. Its class has a constructor that receives it. */
public interface IosHost {
    /** To show something over the app. */
    UIViewController controller();

    /** Puts a view where a {@code NativeView} of the app is, and moves it with it. */
    NativeBox embed(UIView view);

    /** The same with a controller, for the parts of iOS that come in one. */
    NativeBox embed(UIViewController controller);
}
