package roboj.android;

/** The plugins of the app. RoboJ writes this file each time it builds. */
final class AppPlugins {
    private AppPlugins() {}

    static void install(AndroidHost host) {
        @PLUGINS@
    }
}
