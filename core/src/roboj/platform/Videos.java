package roboj.platform;

/** The player that {@link roboj.ui.Video} shows. It is the one of each phone, unless a plugin has this contract. */
public interface Videos {
    VideoBox video(String source, Playback.Listener listener);
}
