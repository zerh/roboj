package roboj.platform;

import roboj.plugin.NativeBox;

/** The system's video player, placed over what RoboJ draws. In the simulator, a tap opens it outside. */
public interface VideoBox extends NativeBox {
    /** Closing it closes the whole player. */
    Playback playback();

    @Override
    default void close() {
        playback().close();
    }
}
