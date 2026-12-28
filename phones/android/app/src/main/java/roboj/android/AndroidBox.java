package roboj.android;

import android.view.View;
import android.widget.FrameLayout;
import java.util.Arrays;
import roboj.plugin.NativeBox;

/** A view of Android over what RoboJ draws, inside another one that cuts what a list hides. */
final class AndroidBox implements NativeBox {
    private final RobojView root;
    private final float density;
    private final FrameLayout window;
    private final View inside;
    private int[] placed = new int[8];

    AndroidBox(RobojView root, View inside) {
        this.root = root;
        this.inside = inside;
        density = root.getResources().getDisplayMetrics().density;
        window = new FrameLayout(root.getContext());
        window.addView(inside, new FrameLayout.LayoutParams(1, 1));
        window.setVisibility(View.INVISIBLE);
        root.addView(window, 0, new FrameLayout.LayoutParams(1, 1));
    }

    private int px(float points) {
        return Math.round(points * density);
    }

    @Override
    public void place(float x, float y, float w, float h, float left, float top, float right, float bottom) {
        int[] now = {px(x), px(y), px(w), px(h), px(left), px(top), px(right), px(bottom)};
        if (window.getVisibility() != View.VISIBLE) root.post(() -> window.setVisibility(View.VISIBLE));
        if (Arrays.equals(now, placed)) return;
        boolean resized = now[2] != placed[2] || now[3] != placed[3];
        boolean cut = now[6] - now[4] != placed[6] - placed[4] || now[7] - now[5] != placed[7] - placed[5];
        placed = now;
        window.setTranslationX(now[4]);
        window.setTranslationY(now[5]);
        inside.setTranslationX(now[0] - now[4]);
        inside.setTranslationY(now[1] - now[5]);
        // Not while Android is drawing.
        if (cut || resized) root.post(() -> {
            window.setLayoutParams(new FrameLayout.LayoutParams(now[6] - now[4], now[7] - now[5]));
            inside.setLayoutParams(new FrameLayout.LayoutParams(now[2], now[3]));
        });
    }

    @Override
    public void hide() {
        if (window.getVisibility() == View.VISIBLE) root.post(() -> window.setVisibility(View.INVISIBLE));
    }

    @Override
    public void close() {
        root.post(() -> {
            window.removeAllViews();
            root.removeView(window);
        });
    }
}
