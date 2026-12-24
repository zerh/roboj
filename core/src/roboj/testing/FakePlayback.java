package roboj.testing;

import roboj.device.NowPlaying;
import roboj.platform.Playback;

/** A sound or a video on the fake phone. Move it with {@link #at} and {@link #end}. */
public final class FakePlayback implements Playback {
    public final String source;
    public boolean playing, closed;
    public double position, duration = 100, volume = 1;
    /** What it says on the lock screen, or null if it stops when the person leaves. */
    public NowPlaying background;
    /** Which part of the window a video takes: left, top, right and bottom. Null if it is hidden. */
    public float[] visible;
    private final Listener listener;

    FakePlayback(String source, Listener listener) {
        this.source = source;
        this.listener = listener;
    }

    /** It has reached this second. */
    public void at(double seconds) {
        position = seconds;
    }

    public void end() {
        playing = false;
        listener.ended();
    }

    /** As if it was paused or resumed from the lock screen. */
    public void outside(boolean on) {
        playing = on;
        listener.playing(on);
    }

    @Override public void play() { playing = true; }
    @Override public void pause() { playing = false; }
    @Override public void seek(double seconds) { position = seconds; }
    @Override public double position() { return position; }
    @Override public double duration() { return duration; }
    @Override public void volume(double level) { volume = level; }
    @Override public void background(NowPlaying info) { background = info; }

    @Override
    public void close() {
        playing = false;
        closed = true;
    }
}
