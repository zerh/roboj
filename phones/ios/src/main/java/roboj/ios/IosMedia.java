package roboj.ios;

import java.io.File;
import java.util.HashSet;
import java.util.Set;
import org.robovm.apple.avfoundation.AVAudioSession;
import org.robovm.apple.avfoundation.AVAudioSessionCategory;
import org.robovm.apple.avfoundation.AVPlayer;
import org.robovm.apple.avfoundation.AVPlayerItem;
import org.robovm.apple.avkit.AVPlayerViewController;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.foundation.NSBundle;
import org.robovm.apple.foundation.NSErrorException;
import org.robovm.apple.foundation.NSNotificationCenter;
import org.robovm.apple.foundation.NSObject;
import org.robovm.apple.foundation.NSURL;
import org.robovm.apple.uikit.UIView;
import org.robovm.apple.uikit.UIViewController;
import roboj.platform.Media;
import roboj.platform.Playback;
import roboj.platform.VideoBox;

/** {@link Media} with AVFoundation and the player of AVKit. */
final class IosMedia implements Media {
    private final RobojView root;
    private final File files;
    /** Short sounds: they stop if nobody keeps them. */
    private final Set<AVPlayer> sounding = new HashSet<>();

    IosMedia(RobojView root, File files) {
        this.root = root;
        this.files = files;
    }

    /** Null if there is no such file. */
    private NSURL url(String source) {
        if (source.startsWith("http")) return new NSURL(source);
        File inApp = new File(NSBundle.getMainBundle().getResourcePath(), source), saved = new File(files, source);
        return inApp.exists() ? new NSURL(inApp) : saved.exists() ? new NSURL(saved) : null;
    }

    @Override
    public Playback audio(String source, Playback.Listener listener) {
        return new IosPlayback(url(source), source, listener);
    }

    @Override
    public void sound(String source) {
        NSURL url = url(source);
        if (url == null) {
            System.err.println("RoboJ: there is no " + source + " in res/ or in Files");
            return;
        }
        try {
            // Whoever is listening to music goes on listening, and the silent switch is respected.
            AVAudioSession session = AVAudioSession.getSharedInstance();
            if (session.getCategory() != AVAudioSessionCategory.Playback) session.setCategory(AVAudioSessionCategory.Ambient);
        } catch (NSErrorException e) {
            // It sounds with the category there was.
        }
        AVPlayerItem item = new AVPlayerItem(url);
        AVPlayer player = new AVPlayer(item);
        sounding.add(player);
        NSObject[] end = new NSObject[1];
        end[0] = AVPlayerItem.Notifications.observeDidPlayToEndTime(item, i -> {
            sounding.remove(player);
            NSNotificationCenter.getDefaultCenter().removeObserver(end[0]);
        });
        player.play();
    }

    @Override
    public VideoBox video(String source, Playback.Listener listener) {
        return new Box(new IosPlayback(url(source), source, listener));
    }

    /** The player of the system, inside a view that cuts what a list hides. */
    private final class Box implements VideoBox {
        private final IosPlayback playback;
        private final UIView window = new UIView(new CGRect(0, 0, 1, 1));
        private final AVPlayerViewController controller = new AVPlayerViewController();
        private float[] placed = {};

        Box(IosPlayback playback) {
            this.playback = playback;
            controller.setPlayer(playback.player);
            // The lock screen is RoboJ's business, and only if the app asks for it.
            controller.setUpdatesNowPlayingInfoCenter(false);
            window.setClipsToBounds(true);
            window.setHidden(true);
            UIViewController parent = root.controller;
            parent.addChildViewController(controller);
            window.addSubview(controller.getView());
            root.addSubview(window);
            controller.didMoveToParentViewController(parent);
        }

        @Override
        public Playback playback() {
            return new Playback() {
                @Override public void play() { playback.play(); }
                @Override public void pause() { playback.pause(); }
                @Override public void seek(double seconds) { playback.seek(seconds); }
                @Override public double position() { return playback.position(); }
                @Override public double duration() { return playback.duration(); }
                @Override public void volume(double level) { playback.volume(level); }
                @Override public void background(roboj.device.NowPlaying info) { playback.background(info); }

                @Override
                public void close() {
                    playback.close();
                    controller.willMoveToParentViewController(null);
                    window.removeFromSuperview();
                    controller.removeFromParentViewController();
                }
            };
        }

        @Override
        public void place(float x, float y, float w, float h, float left, float top, float right, float bottom) {
            if (window.isHidden()) window.setHidden(false);
            float[] now = {x, y, w, h, left, top, right, bottom};
            if (java.util.Arrays.equals(now, placed)) return;
            placed = now;
            window.setFrame(new CGRect(left, top, right - left, bottom - top));
            controller.getView().setFrame(new CGRect(x - left, y - top, w, h));
        }

        @Override
        public void hide() {
            if (!window.isHidden()) window.setHidden(true);
        }

        @Override public boolean embedded() { return true; }
        @Override public void openOutside() {}
    }
}
