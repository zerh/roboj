package roboj.ui;

import roboj.device.Player;
import roboj.platform.Services;
import roboj.platform.VideoBox;
import roboj.platform.Videos;
import roboj.platform.Words;
import roboj.plugin.NativeBox;
import roboj.plugin.Plugins;

/**
 * A video inside the app, with the player and the controls of each phone.
 *
 * <pre>new Video("https://example.com/intro.mp4").style("border-radius: 0")</pre>
 *
 * The system draws it over everything else, so it hides by itself while there is a dialog or the
 * screen is changing. In the simulator, a tap opens it outside.
 */
public class Video extends NativeView<Video> {
    private static final float RATIO = 16 / 9f;

    private final String source;
    private boolean autoplay;
    private Player player;

    /** {@code source} is an {@code https://} address, a file in {@code res/} or one of {@code Files}. */
    public Video(String source) {
        this.source = source;
        label(Words.say("Video", "Video"));
    }

    /** Starts as soon as it is on screen. */
    public Video autoplay() {
        autoplay = true;
        return this;
    }

    /** To play it, pause it or follow it from your own buttons. Only while it is on screen. */
    public Player player() {
        if (player == null) throw new IllegalStateException("The video is not on screen yet");
        return player;
    }

    @Override
    protected NativeBox open() {
        VideoBox[] made = new VideoBox[1];
        player = new Player(listener -> {
            Videos players = Plugins.has(Videos.class) ? Plugins.get(Videos.class) : Services.platform().media();
            made[0] = players.video(source, listener);
            return made[0].playback();
        });
        return made[0];
    }

    @Override
    void mount(UI owner) {
        super.mount(owner);
        if (autoplay) player.play();
    }

    @Override
    protected void closed() {
        player.close();
        player = null;
    }

    @Override
    protected float shape() {
        return RATIO;
    }

    @Override
    String typeName() {
        return "Video";
    }

    @Override
    void paintContent(Canvas c) {
        c.fillRect(0, 0, w, h, 0xFF000000);
        if (tappable()) IconView.draw(c, Icon.PLAY, w / 2 - 20, h / 2 - 20, 40, 0xFFFFFFFF);
    }
}
