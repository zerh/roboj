package @SLUG@;

import org.robovm.apple.uikit.UIDevice;
import roboj.ios.IosHost;

/** The classes of iOS have the names of Apple, in org.robovm.apple. This folder is compiled as Java 8. */
public final class Ios@TYPE@ implements @TYPE@ {
    public Ios@TYPE@(IosHost host) {}

    @Override
    public String model() {
        return UIDevice.getCurrentDevice().getModel();
    }
}
