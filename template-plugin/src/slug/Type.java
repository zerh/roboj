package @SLUG@;

import roboj.plugin.Plugins;

/** What the app can do with this plugin. It knows nothing about any phone. */
public interface @TYPE@ {
    /** The model of the phone. */
    String model();

    /** The one of the phone where the app is. */
    static @TYPE@ now() {
        return Plugins.get(@TYPE@.class);
    }
}
