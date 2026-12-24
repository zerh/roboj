package roboj.android;

import android.app.Activity;
import android.app.Application;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.Bundle;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import roboj.platform.Media;
import roboj.platform.Playback;
import roboj.platform.VideoBox;

/** {@link Media} with what every Android has. */
final class AndroidMedia implements Media {
    private final Activity activity;
    private final RobojView root;
    private final List<AndroidPlayback> open = new ArrayList<>();
    /** Short sounds: without this, Android can throw them away in the middle. */
    private final Set<MediaPlayer> sounding = new HashSet<>();

    AndroidMedia(Activity activity, RobojView root) {
        this.activity = activity;
        this.root = root;
        activity.getApplication().registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            /** Outside of the app, only what asked for it goes on. */
            @Override
            public void onActivityStopped(Activity a) {
                if (a != activity) return;
                for (AndroidPlayback p : new ArrayList<>(open)) if (!p.inBackground()) p.outside(false);
            }

            @Override
            public void onActivityDestroyed(Activity a) {
                if (a != activity) return;
                activity.getApplication().unregisterActivityLifecycleCallbacks(this);
                for (AndroidPlayback p : new ArrayList<>(open)) p.close();
                open.clear();
            }

            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityResumed(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
        });
    }

    @Override
    public Playback audio(String source, Playback.Listener listener) {
        AndroidPlayback p = new AndroidPlayback(activity.getApplicationContext(), source, listener);
        open.add(p);
        return p;
    }

    @Override
    public VideoBox video(String source, Playback.Listener listener) {
        AndroidVideo v = new AndroidVideo(root, activity.getResources().getDisplayMetrics().density, source, listener);
        open.add(v.raw());
        return v;
    }

    @Override
    public void sound(String source) {
        MediaPlayer p = new MediaPlayer();
        sounding.add(p);
        p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        p.setOnPreparedListener(MediaPlayer::start);
        p.setOnCompletionListener(this::done);
        p.setOnErrorListener((m, what, extra) -> {
            done(m);
            return true;
        });
        try {
            AndroidPlayback.open(activity, p, source);
            p.prepareAsync();
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("RoboJ: there is no " + source + " in res/ or in Files");
            done(p);
        }
    }

    private void done(MediaPlayer p) {
        sounding.remove(p);
        p.release();
    }
}
