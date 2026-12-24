package roboj.android;

import android.content.Context;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import roboj.platform.Playback;
import roboj.platform.VideoBox;
import roboj.platform.Words;

/** A video over what RoboJ draws, with a button and a bar that hide by themselves. */
final class AndroidVideo implements VideoBox {
    private final RobojView root;
    private final float density;
    private final AndroidPlayback playback;
    /** The part that can be seen, and inside it, the whole video. */
    private final FrameLayout window, box;
    private final TextureView picture;
    private final LinearLayout controls;
    private final ImageButton button;
    private final SeekBar bar;
    private final Runnable hideControls;
    private final Runnable refresh;
    private int[] placed = new int[8];
    private float ratio;
    private boolean dragging;

    AndroidVideo(RobojView root, float density, String source, Playback.Listener listener) {
        this.root = root;
        this.density = density;
        Context c = root.getContext();
        playback = new AndroidPlayback(c, source, listener);
        window = new FrameLayout(c);
        box = new FrameLayout(c);
        picture = new TextureView(c);
        controls = new LinearLayout(c);
        button = new ImageButton(c);
        bar = new SeekBar(c);
        hideControls = () -> {
            if (playback.playing() && !dragging) controls.setVisibility(View.GONE);
        };
        refresh = new Runnable() {
            @Override
            public void run() {
                if (window.getParent() == null) return;
                button.setImageResource(playback.playing() ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
                button.setContentDescription(playback.playing() ? Words.say("Pausar", "Pause") : Words.say("Reproducir", "Play"));
                if (!playback.playing()) controls.setVisibility(View.VISIBLE);
                if (!dragging && playback.duration() > 0) bar.setProgress((int) (1000 * playback.position() / playback.duration()));
                window.postDelayed(this, 250);
            }
        };
        box.setBackgroundColor(Color.BLACK);
        picture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            private Surface surface;

            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) {
                surface = new Surface(t);
                playback.surface(surface);
            }

            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) {}
            @Override public void onSurfaceTextureUpdated(SurfaceTexture t) {}

            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture t) {
                playback.surface(null);
                surface.release();
                return true;
            }
        });
        playback.onSize((p, w, h) -> {
            ratio = h == 0 ? 0 : (float) w / h;
            fit();
        });
        button.setBackground(null);
        button.setOnClickListener(v -> {
            playback.outside(!playback.playing());
            showControls();
        });
        bar.setMax(1000);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar s) { dragging = true; }

            @Override
            public void onProgressChanged(SeekBar s, int at, boolean person) {
                if (person) playback.seek(playback.duration() * at / 1000);
            }

            @Override
            public void onStopTrackingTouch(SeekBar s) {
                dragging = false;
                showControls();
            }
        });
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setBackgroundColor(0x80000000);
        controls.addView(button, new LinearLayout.LayoutParams(px(48), px(44)));
        controls.addView(bar, new LinearLayout.LayoutParams(0, px(44), 1));
        box.addView(picture, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
        box.addView(controls, new FrameLayout.LayoutParams(-1, px(44), Gravity.BOTTOM));
        box.setOnClickListener(v -> {
            if (controls.getVisibility() == View.VISIBLE) hideControls.run();
            else showControls();
        });
        window.addView(box, new FrameLayout.LayoutParams(1, 1));
        window.setVisibility(View.INVISIBLE);
        root.addView(window, 0, new FrameLayout.LayoutParams(1, 1));
        window.post(refresh);
    }

    private int px(float points) {
        return Math.round(points * density);
    }

    private void showControls() {
        controls.setVisibility(View.VISIBLE);
        window.removeCallbacks(hideControls);
        window.postDelayed(hideControls, 3000);
    }

    /** All of the video is seen, with black at the sides if the shape is another one. */
    private void fit() {
        int w = placed[2], h = placed[3];
        if (ratio <= 0 || w <= 0 || h <= 0) return;
        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) picture.getLayoutParams();
        p.width = (float) w / h > ratio ? Math.round(h * ratio) : w;
        p.height = (float) w / h > ratio ? h : Math.round(w / ratio);
        picture.setLayoutParams(p);
    }

    @Override
    public Playback playback() {
        return new Playback() {
            @Override public void play() { playback.play(); showControls(); }
            @Override public void pause() { playback.pause(); }
            @Override public void seek(double seconds) { playback.seek(seconds); }
            @Override public double position() { return playback.position(); }
            @Override public double duration() { return playback.duration(); }
            @Override public void volume(double level) { playback.volume(level); }
            @Override public void background(roboj.device.NowPlaying info) { playback.background(info); }

            @Override
            public void close() {
                root.post(() -> root.removeView(window));
                playback.close();
            }
        };
    }

    AndroidPlayback raw() {
        return playback;
    }

    @Override
    public void place(float x, float y, float w, float h, float left, float top, float right, float bottom) {
        int[] now = {px(x), px(y), px(w), px(h), px(left), px(top), px(right), px(bottom)};
        if (window.getVisibility() != View.VISIBLE) root.post(() -> window.setVisibility(View.VISIBLE));
        if (java.util.Arrays.equals(now, placed)) return;
        boolean resized = now[2] != placed[2] || now[3] != placed[3];
        boolean cut = now[6] - now[4] != placed[6] - placed[4] || now[7] - now[5] != placed[7] - placed[5];
        placed = now;
        window.setTranslationX(now[4]);
        window.setTranslationY(now[5]);
        box.setTranslationX(now[0] - now[4]);
        box.setTranslationY(now[1] - now[5]);
        // Not while Android is drawing.
        if (cut || resized) root.post(() -> {
            window.setLayoutParams(new FrameLayout.LayoutParams(now[6] - now[4], now[7] - now[5]));
            box.setLayoutParams(new FrameLayout.LayoutParams(now[2], now[3]));
            if (resized) fit();
        });
    }

    @Override
    public void hide() {
        if (window.getVisibility() == View.VISIBLE) root.post(() -> window.setVisibility(View.INVISIBLE));
    }

    @Override public boolean embedded() { return true; }
    @Override public void openOutside() {}
}
