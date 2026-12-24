package roboj.android;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaMetadata;
import android.media.MediaPlayer;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.PowerManager;
import android.view.Surface;
import java.io.File;
import java.io.IOException;
import roboj.device.NowPlaying;
import roboj.platform.Playback;

/** {@link Playback} with Android's own player. */
final class AndroidPlayback implements Playback {
    private static final AudioAttributes MUSIC = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build();

    private final Context context;
    private final AudioManager audio;
    private final Listener listener;
    private final MediaPlayer player = new MediaPlayer();
    private final AudioFocusRequest focus;
    private boolean ready, playing, resume, closed;
    private double waiting = -1;
    private MediaSession session;
    private NowPlaying info;

    /** Headphones that are unplugged: nobody wants the whole bus to listen. */
    private final BroadcastReceiver unplugged = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            outside(false);
        }
    };

    AndroidPlayback(Context context, String source, Listener listener) {
        this.context = context;
        this.listener = listener;
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(MUSIC).setOnAudioFocusChangeListener(this::focused).build();
        player.setAudioAttributes(MUSIC);
        player.setOnPreparedListener(p -> {
            ready = true;
            if (waiting >= 0) p.seekTo((int) (waiting * 1000));
            if (playing) p.start();
            tellSystem();
        });
        player.setOnCompletionListener(p -> {
            // It also arrives after an error.
            if (!ready || !playing) return;
            playing = false;
            tellSystem();
            listener.ended();
        });
        player.setOnErrorListener((p, what, extra) -> {
            ready = false;
            playing = false;
            listener.failed(source + " (" + what + ", " + extra + ")");
            return true;
        });
        context.registerReceiver(unplugged, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
        try {
            open(context, player, source);
            player.prepareAsync();
        } catch (IOException | IllegalArgumentException e) {
            listener.failed("there is no " + source + " in res/ or in Files");
        }
    }

    static void open(Context c, MediaPlayer p, String source) throws IOException {
        if (source.startsWith("http")) {
            p.setDataSource(source);
            return;
        }
        try (AssetFileDescriptor f = c.getAssets().openFd(source)) {
            p.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength());
        } catch (IOException e) {
            p.setDataSource(new File(c.getFilesDir(), "roboj/files/" + source).getPath());
        }
    }

    void surface(Surface s) {
        if (!closed) player.setSurface(s);
    }

    void onSize(MediaPlayer.OnVideoSizeChangedListener l) {
        player.setOnVideoSizeChangedListener(l);
    }

    boolean playing() {
        return playing;
    }

    boolean inBackground() {
        return info != null;
    }

    // ---- controls ----

    @Override
    public void play() {
        if (closed) return;
        audio.requestAudioFocus(focus);
        playing = true;
        resume = false;
        if (ready) player.start();
        tellSystem();
    }

    @Override
    public void pause() {
        if (closed) return;
        playing = false;
        if (ready && player.isPlaying()) player.pause();
        tellSystem();
    }

    @Override
    public void seek(double seconds) {
        waiting = seconds;
        if (ready) player.seekTo((int) (seconds * 1000));
        tellSystem();
    }

    @Override
    public double position() {
        return ready ? player.getCurrentPosition() / 1000.0 : Math.max(0, waiting);
    }

    @Override
    public double duration() {
        return ready ? Math.max(0, player.getDuration() / 1000.0) : 0;
    }

    @Override
    public void volume(double level) {
        if (!closed) player.setVolume((float) level, (float) level);
    }

    /** Paused or resumed by something that is not the app. */
    void outside(boolean on) {
        if (closed || on == playing) return;
        if (on) play();
        else pause();
        listener.playing(on);
    }

    /** A call, or another app that wants to sound. */
    private void focused(int change) {
        if (change == AudioManager.AUDIOFOCUS_GAIN) {
            if (resume) outside(true);
        } else if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            boolean was = playing;
            outside(false);
            resume = was && change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT;
        }
    }

    // ---- lock screen ----

    @Override
    public void background(NowPlaying what) {
        if (closed) return;
        info = what;
        if (session == null) {
            session = new MediaSession(context, "roboj");
            session.setCallback(new MediaSession.Callback() {
                @Override public void onPlay() { outside(true); }
                @Override public void onPause() { outside(false); }
                @Override public void onStop() { outside(false); }
                @Override public void onSeekTo(long millis) { seek(millis / 1000.0); }
            });
            session.setActive(true);
            player.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK);
        }
        tellSystem();
    }

    MediaSession.Token token() {
        return session.getSessionToken();
    }

    NowPlaying info() {
        return info;
    }

    private void tellSystem() {
        if (session == null || closed) return;
        session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, info.title()).putString(MediaMetadata.METADATA_KEY_ARTIST, info.artist())
                .putLong(MediaMetadata.METADATA_KEY_DURATION, duration() > 0 ? (long) (duration() * 1000) : -1).build());
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE | PlaybackState.ACTION_SEEK_TO)
                .setState(playing ? PlaybackState.STATE_PLAYING : PlaybackState.STATE_PAUSED, (long) (position() * 1000), playing ? 1 : 0).build());
        PlayerService.show(context, this);
    }

    @Override
    public void close() {
        if (closed) return;
        PlayerService.hide(context, this);
        closed = true;
        ready = playing = false;
        context.unregisterReceiver(unplugged);
        audio.abandonAudioFocusRequest(focus);
        if (session != null) session.release();
        player.release();
    }
}
