package roboj.biometrics;

import android.app.Activity;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import java.util.function.Consumer;
import roboj.android.AndroidHost;
import roboj.platform.Words;

/** The dialog of Android. Before Android 10 it cannot say whether there is a fingerprint, so it is not available there. */
public final class AndroidBiometrics implements Biometrics {
    private final Activity activity;

    public AndroidBiometrics(AndroidHost host) {
        activity = host.activity();
    }

    @SuppressWarnings("deprecation")
    @Override
    public boolean ready() {
        if (Build.VERSION.SDK_INT < 29) return false;
        BiometricManager m = activity.getSystemService(BiometricManager.class);
        if (m == null) return false;
        int answer = Build.VERSION.SDK_INT >= 30 ? m.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) : m.canAuthenticate();
        return answer == BiometricManager.BIOMETRIC_SUCCESS;
    }

    @Override
    public void ask(String reason, Consumer<Boolean> done) {
        if (Build.VERSION.SDK_INT < 29) {
            done.accept(false);
            return;
        }
        String app = activity.getApplicationInfo().loadLabel(activity.getPackageManager()).toString();
        new BiometricPrompt.Builder(activity).setTitle(app).setDescription(reason)
                .setNegativeButton(Words.say("Cancelar", "Cancel"), activity.getMainExecutor(), (dialog, which) -> done.accept(false))
                .build().authenticate(new CancellationSignal(), activity.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        done.accept(true);
                    }

                    /** The person left, or there were too many attempts. A single failed attempt does not get here. */
                    @Override
                    public void onAuthenticationError(int code, CharSequence why) {
                        done.accept(false);
                    }
                });
    }
}
