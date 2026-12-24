package roboj.ios;

import java.util.ArrayList;
import java.util.List;
import org.robovm.apple.avfoundation.AVAudioSession;
import org.robovm.apple.avfoundation.AVAudioSessionCategory;
import org.robovm.apple.avfoundation.AVPlayer;
import org.robovm.apple.avfoundation.AVPlayerItem;
import org.robovm.apple.avfoundation.AVPlayerItemStatus;
import org.robovm.apple.coremedia.CMTime;
import org.robovm.apple.foundation.NSErrorException;
import org.robovm.apple.foundation.NSNotificationCenter;
import org.robovm.apple.foundation.NSObject;
import org.robovm.apple.foundation.NSURL;
import org.robovm.apple.mediaplayer.MPChangePlaybackPositionCommandEvent;
import org.robovm.apple.mediaplayer.MPNowPlayingInfo;
import org.robovm.apple.mediaplayer.MPNowPlayingInfoCenter;
import org.robovm.apple.mediaplayer.MPRemoteCommand;
import org.robovm.apple.mediaplayer.MPRemoteCommandCenter;
import org.robovm.apple.mediaplayer.MPRemoteCommandHandlerStatus;
import org.robovm.apple.uikit.UIApplication;
import roboj.device.NowPlaying;
import roboj.platform.Playback;

/** {@link Playback} with AVPlayer. */
final class IosPlayback implements Playback {
    final AVPlayer player;
    private final String source;
    private final AVPlayerItem item;
    private final Listener listener;
    private final List<NSObject> observers = new ArrayList<>();
    /** The buttons of the lock screen, with what each one runs. */
    private final List<MPRemoteCommand> commands = new ArrayList<>();
    private final List<NSObject> targets = new ArrayList<>();
    private NowPlaying info;
    private double told;
    private boolean playing, failed, closed;

    /** {@code url} is null if there is no such file. */
    IosPlayback(NSURL url, String source, Listener listener) {
        this.source = source;
        this.listener = listener;
        item = url == null ? null : new AVPlayerItem(url);
        player = item == null ? new AVPlayer() : new AVPlayer(item);
        if (item == null) {
            failed = true;
            listener.failed("there is no " + source + " in res/ or in Files");
            return;
        }
        observers.add(AVPlayerItem.Notifications.observeDidPlayToEndTime(item, i -> {
            playing = false;
            tellSystem();
            listener.ended();
        }));
        // A call, an alarm, another app.
        observers.add(AVAudioSession.Notifications.observeInterruption(i -> outside(false)));
        observers.add(UIApplication.Notifications.observeDidEnterBackground(() -> {
            if (info == null) outside(false);
        }));
    }

    /** What the person listens to, even with the silent switch on. */
    private static void session() {
        try {
            AVAudioSession.getSharedInstance().setCategory(AVAudioSessionCategory.Playback);
            AVAudioSession.getSharedInstance().setActive(true);
        } catch (NSErrorException e) {
            System.err.println("RoboJ: iOS did not allow the sound: " + e.getMessage());
        }
    }

    @Override
    public void play() {
        if (closed || failed) return;
        session();
        playing = true;
        player.play();
        tellSystem();
    }

    @Override
    public void pause() {
        if (closed) return;
        playing = false;
        player.pause();
        tellSystem();
    }

    @Override
    public void seek(double seconds) {
        if (closed || failed) return;
        CMTime exact = CMTime.create(0.0, 600);
        player.seekToTime(CMTime.create(seconds, 600), exact, exact);
        tellSystem();
    }

    private static double seconds(CMTime t) {
        double s = t.getSeconds();
        return Double.isNaN(s) || Double.isInfinite(s) ? 0 : Math.max(0, s);
    }

    @Override
    public double position() {
        return closed || failed ? 0 : seconds(player.getCurrentTime());
    }

    @Override
    public double duration() {
        if (closed || failed) return 0;
        AVPlayerItemStatus status = item.getStatus();
        if (status == AVPlayerItemStatus.Failed) {
            failed = true;
            playing = false;
            listener.failed(source + (item.getError() == null ? "" : ": " + item.getError().getLocalizedDescription()));
            return 0;
        }
        if (status != AVPlayerItemStatus.ReadyToPlay) return 0;
        double length = seconds(item.getDuration());
        if (length != told) {
            told = length;
            tellSystem();
        }
        return length;
    }

    @Override
    public void volume(double level) {
        player.setVolume((float) level);
    }

    /** Paused or resumed by something that is not the app. */
    private void outside(boolean on) {
        if (closed || failed || on == playing) return;
        if (on) play();
        else pause();
        listener.playing(on);
    }

    // ---- lock screen ----

    @Override
    public void background(NowPlaying what) {
        if (closed || failed) return;
        boolean first = info == null;
        info = what;
        if (first) {
            MPRemoteCommandCenter center = MPRemoteCommandCenter.getSharedCommandCenter();
            on(center.getPlayCommand(), () -> outside(true));
            on(center.getPauseCommand(), () -> outside(false));
            on(center.getTogglePlayPauseCommand(), () -> outside(!playing));
            MPRemoteCommand move = center.getChangePlaybackPositionCommand();
            commands.add(move);
            targets.add(move.addTarget(event -> {
                if (event instanceof MPChangePlaybackPositionCommandEvent) seek(((MPChangePlaybackPositionCommandEvent) event).getPositionTime());
                return MPRemoteCommandHandlerStatus.Success;
            }));
        }
        tellSystem();
    }

    private void on(MPRemoteCommand command, Runnable action) {
        commands.add(command);
        targets.add(command.addTarget(event -> {
            action.run();
            return MPRemoteCommandHandlerStatus.Success;
        }));
    }

    private void tellSystem() {
        if (info == null || closed) return;
        MPNowPlayingInfo now = new MPNowPlayingInfo();
        now.setTitle(info.title());
        now.setArtist(info.artist());
        now.setElapsedPlaybackTime(position());
        now.setPlaybackRate(playing ? 1 : 0);
        if (told > 0) now.setPlaybackDuration(told);
        MPNowPlayingInfoCenter.getDefaultCenter().setNowPlayingInfo(now);
    }

    @Override
    public void close() {
        if (closed) return;
        player.pause();
        closed = true;
        for (NSObject o : observers) NSNotificationCenter.getDefaultCenter().removeObserver(o);
        for (int i = 0; i < targets.size(); i++) commands.get(i).removeTarget(targets.get(i));
        if (info != null) MPNowPlayingInfoCenter.getDefaultCenter().setNowPlayingInfo(null);
    }
}
