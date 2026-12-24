package roboj.platform;

/** Sound and video. {@code source} is an {@code https://} address, a file in {@code res/} or one of {@link roboj.data.Files}. */
public interface Media {
    Playback audio(String source, Playback.Listener listener);

    VideoBox video(String source, Playback.Listener listener);

    /** A short sound over whatever else is sounding. It respects the silent switch. */
    void sound(String source);
}
