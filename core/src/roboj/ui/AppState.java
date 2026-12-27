package roboj.ui;

import java.util.function.Supplier;

/**
 * Whether the person is with the app or has left it. It is the same on both phones.
 *
 * <pre>
 * bind(AppState.now(), state -&gt; {
 *     switch (state) {
 *         case ACTIVE -&gt; load();
 *         case COVERED -&gt; clock.pause();
 *         case HIDDEN -&gt; save();
 *     }
 * });
 * </pre>
 */
public enum AppState {
    /** On screen, and what the person touches is the app. */
    ACTIVE,
    /**
     * Still in sight, but with something over it: a call, a permission or the notifications. A phone
     * can also go from {@link #ACTIVE} to {@link #HIDDEN} without it.
     */
    COVERED,
    /**
     * Out of sight. The phone can stop the app shortly after, or close it, without another word: what
     * must not be lost is saved here. For what takes longer there is {@link roboj.device.Background}.
     */
    HIDDEN;

    /** It is read like a signal, but only the phone changes it. */
    public static Supplier<AppState> now() {
        return () -> UI.current() == null ? ACTIVE : UI.current().appState();
    }
}
