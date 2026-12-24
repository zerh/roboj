package roboj.device;

import roboj.platform.Services;

/**
 * Sounds and music, from {@code res/}, from {@link roboj.data.Files} or from the internet.
 *
 * <pre>
 * Audio.play("ding.mp3");
 * Player song = Audio.open("https://example.com/song.mp3");
 * song.play();
 * </pre>
 */
public final class Audio {
    private Audio() {}

    /** A short sound, such as a notice. It does not stop the music that the person was listening to. */
    public static void play(String source) {
        Services.platform().media().sound(source);
    }

    /** Something longer, which can be paused and followed. Close it when it is no longer needed. */
    public static Player open(String source) {
        return new Player(listener -> Services.platform().media().audio(source, listener));
    }
}
