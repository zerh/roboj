package roboj.platform;

import roboj.device.NowPlaying;

/** A sound or a video that the platform is playing. It is used from the UI thread. */
public interface Playback {
    /** What happens without RoboJ asking for it. Can be called from any thread. */
    interface Listener {
        /** Someone paused it or resumed it from outside: the lock screen, a phone call, its own controls. */
        void playing(boolean on);

        void ended();

        void failed(String reason);
    }

    void play();

    void pause();

    void seek(double seconds);

    /** In seconds. */
    double position();

    /** In seconds, or 0 while it is not known, as in a live broadcast. */
    double duration();

    /** From 0 to 1. */
    void volume(double level);

    /** Goes on when the person leaves the app, with these texts and controls on the lock screen. */
    void background(NowPlaying info);

    void close();
}
