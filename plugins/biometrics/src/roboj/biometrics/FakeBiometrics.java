package roboj.biometrics;

import java.util.function.Consumer;
import roboj.plugin.Plugins;

/**
 * The one that {@code roboj test} uses. The person is recognized unless the test says otherwise:
 *
 * <pre>FakeBiometrics.now().answer = false;</pre>
 */
public final class FakeBiometrics implements Biometrics {
    public boolean ready = true, answer = true;
    /** Why the app asked the last time, or null. */
    public String reason;

    public static FakeBiometrics now() {
        return (FakeBiometrics) Plugins.get(Biometrics.class);
    }

    @Override
    public boolean ready() {
        return ready;
    }

    @Override
    public void ask(String why, Consumer<Boolean> done) {
        reason = why;
        done.accept(answer);
    }
}
