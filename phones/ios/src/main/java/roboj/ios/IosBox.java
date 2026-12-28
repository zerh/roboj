package roboj.ios;

import java.util.Arrays;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.uikit.UIView;
import org.robovm.apple.uikit.UIViewController;
import roboj.plugin.NativeBox;

/** A view of iOS over what RoboJ draws, inside another one that cuts what a list hides. */
final class IosBox implements NativeBox {
    private final UIView window = new UIView(new CGRect(0, 0, 1, 1));
    private final UIView inside;
    /** Null if it is only a view. */
    private final UIViewController controller;
    private float[] placed = {};

    IosBox(RobojView root, UIView inside, UIViewController controller) {
        this.inside = inside;
        this.controller = controller;
        window.setClipsToBounds(true);
        window.setHidden(true);
        if (controller != null) root.controller.addChildViewController(controller);
        window.addSubview(inside);
        root.addSubview(window);
        if (controller != null) controller.didMoveToParentViewController(root.controller);
    }

    @Override
    public void place(float x, float y, float w, float h, float left, float top, float right, float bottom) {
        if (window.isHidden()) window.setHidden(false);
        float[] now = {x, y, w, h, left, top, right, bottom};
        if (Arrays.equals(now, placed)) return;
        placed = now;
        window.setFrame(new CGRect(left, top, right - left, bottom - top));
        inside.setFrame(new CGRect(x - left, y - top, w, h));
    }

    @Override
    public void hide() {
        if (!window.isHidden()) window.setHidden(true);
    }

    @Override
    public void close() {
        if (controller != null) controller.willMoveToParentViewController(null);
        window.removeFromSuperview();
        inside.removeFromSuperview();
        if (controller != null) controller.removeFromParentViewController();
    }
}
