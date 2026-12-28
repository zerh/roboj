package roboj.biometrics;

import java.util.function.Consumer;
import org.robovm.apple.foundation.NSErrorException;
import org.robovm.apple.localauthentication.LAContext;
import org.robovm.apple.localauthentication.LAPolicy;
import roboj.ios.IosHost;

/** Face ID or Touch ID. */
public final class IosBiometrics implements Biometrics {
    public IosBiometrics(IosHost host) {}

    @Override
    public boolean ready() {
        try {
            return new LAContext().canEvaluatePolicy(LAPolicy.DeviceOwnerAuthenticationWithBiometrics);
        } catch (NSErrorException e) {
            return false;
        }
    }

    @Override
    public void ask(String reason, Consumer<Boolean> done) {
        // A new one each time: iOS remembers the answer of the one before.
        LAContext context = new LAContext();
        // Without the button to write a password, which is for the app to ask.
        context.setLocalizedFallbackTitle("");
        context.evaluatePolicy(LAPolicy.DeviceOwnerAuthenticationWithBiometrics, reason, (ok, error) -> done.accept(ok));
    }
}
