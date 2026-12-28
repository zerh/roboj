package roboj.ios;

/** The plugins of the app. RoboJ writes this file each time it builds. */
final class AppPlugins {
    private AppPlugins() {}

    static void install(IosHost host) {
        @PLUGINS@
    }
}
