package roboj.ui;

import roboj.device.Player;
import roboj.platform.Services;
import roboj.platform.VideoBox;
import roboj.platform.Words;

/**
 * A video inside the app, with the player and the controls of each phone.
 *
 * <pre>new Video("https://example.com/intro.mp4").style("border-radius: 0")</pre>
 *
 * The system draws it over everything else, so it hides by itself while there is a dialog or the
 * screen is changing. In the simulator, a tap opens it outside.
 */
public class Video extends Fluent<Video> {
    private static final float RATIO = 16 / 9f;

    private final String source;
    private boolean autoplay;
    private VideoBox box;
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
    void mount(UI owner) {
        VideoBox[] made = new VideoBox[1];
        player = new Player(listener -> {
            made[0] = Services.platform().media().video(source, listener);
            return made[0].playback();
        });
        box = made[0];
        owner.videos.add(this);
        super.mount(owner);
        if (autoplay) player.play();
    }

    @Override
    void unmount() {
        ui.videos.remove(this);
        player.close();
        player = null;
        box = null;
        super.unmount();
    }

    @Override
    String typeName() {
        return "Video";
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = availW >= INF ? 320 : availW;
        contentH = contentW / RATIO;
    }

    /** In each frame: the native player goes where this is, or hides. */
    void follow(boolean free) {
        float[] p = windowPosition();
        float left = Math.max(0, p[0]), top = Math.max(0, p[1]), right = Math.min(ui.width, p[0] + w), bottom = Math.min(ui.height, p[1] + h);
        boolean seen = free && present();
        for (Component c = parent; c != null; c = c.parent) {
            seen &= c.present();
            if (!(c instanceof Scroller)) continue;
            float[] s = c.windowPosition();
            left = Math.max(left, s[0]);
            top = Math.max(top, s[1]);
            right = Math.min(right, s[0] + c.w);
            bottom = Math.min(bottom, s[1] + c.h);
        }
        if (seen && right > left && bottom > top) box.place(p[0], p[1], w, h, left, top, right, bottom);
        else box.hide();
    }

    @Override
    void paintContent(Canvas c) {
        c.fillRect(0, 0, w, h, 0xFF000000);
        if (box == null || box.embedded()) return;
        IconView.draw(c, Icon.PLAY, w / 2 - 20, h / 2 - 20, 40, 0xFFFFFFFF);
    }

    @Override
    boolean tappable() {
        return box != null && !box.embedded();
    }

    @Override
    void tapped(float px, float py) {
        box.openOutside();
    }

    @Override
    String role() {
        return tappable() ? "button" : "image";
    }
}
