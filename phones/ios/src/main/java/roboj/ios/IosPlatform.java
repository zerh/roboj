package roboj.ios;

import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.dispatch.DispatchQueue;
import org.robovm.apple.foundation.NSArray;
import org.robovm.apple.foundation.NSBundle;
import org.robovm.apple.foundation.NSData;
import org.robovm.apple.foundation.NSObject;
import org.robovm.apple.foundation.NSPathUtilities;
import org.robovm.apple.foundation.NSString;
import org.robovm.apple.foundation.NSThread;
import org.robovm.apple.foundation.NSURL;
import org.robovm.apple.uikit.UIAccessibilityGlobals;
import org.robovm.apple.uikit.UIActivityViewController;
import org.robovm.apple.uikit.UIApplication;
import org.robovm.apple.uikit.UIDevice;
import org.robovm.apple.uikit.UIDeviceBatteryState;
import org.robovm.apple.uikit.UIImage;
import org.robovm.apple.uikit.UIImagePickerController;
import org.robovm.apple.uikit.UIImagePickerControllerDelegateAdapter;
import org.robovm.apple.uikit.UIImagePickerControllerEditingInfo;
import org.robovm.apple.uikit.UIImagePickerControllerSourceType;
import org.robovm.apple.uikit.UIImpactFeedbackGenerator;
import org.robovm.apple.uikit.UIPasteboard;
import org.robovm.apple.uikit.UIViewController;
import org.robovm.apple.usernotifications.UNAuthorizationOptions;
import org.robovm.apple.usernotifications.UNMutableNotificationContent;
import org.robovm.apple.usernotifications.UNNotification;
import org.robovm.apple.usernotifications.UNNotificationPresentationOptions;
import org.robovm.apple.usernotifications.UNNotificationRequest;
import org.robovm.apple.usernotifications.UNNotificationSound;
import org.robovm.apple.usernotifications.UNTimeIntervalNotificationTrigger;
import org.robovm.apple.usernotifications.UNUserNotificationCenter;
import org.robovm.apple.usernotifications.UNUserNotificationCenterDelegateAdapter;
import org.robovm.objc.block.VoidBlock1;
import roboj.device.Answer;
import roboj.device.Background;
import roboj.device.Battery;
import roboj.device.Camera;
import roboj.device.Clipboard;
import roboj.device.Gallery;
import roboj.device.Links;
import roboj.device.Location;
import roboj.device.Notifications;
import roboj.device.Photo;
import roboj.device.Share;
import roboj.device.Vibration;
import roboj.platform.Disk;
import roboj.platform.FolderDisk;
import roboj.platform.Images;
import roboj.platform.Media;
import roboj.platform.Platform;
import roboj.platform.Resources;
import roboj.platform.SqlEngine;
import roboj.platform.TextInput;
import roboj.platform.Texts;
import roboj.platform.Window;
import roboj.platform.Words;

/** {@link Platform} for iOS. */
final class IosPlatform implements Platform {
    private final RobojView view;
    private final Fonts fonts;
    private final TextInput editor;
    /** iOS does not retain delegates: they must be kept while they work. */
    private NSObject pickerDelegate, notificationDelegate;
    private final List<NSObject> batteryObservers = new ArrayList<>();
    private final Location location = new IosLocation();
    private final Media media;

    /**
     * What background threads use from iOS. MobiVM 3.0.2 prepares each class the first time, and if two
     * threads get there together, each one waits for the other forever. So it is done here, while
     * there is only one.
     */
    private static final Class<?>[] SHARED = {NSObject.class, NSString.class, NSData.class, NSBundle.class, NSThread.class, UIImage.class};

    private static void prepareShared() {
        try {
            for (Class<?> c : SHARED) Class.forName(c.getName(), true, IosPlatform.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    IosPlatform(RobojView view, Fonts fonts, TextInput editor) {
        prepareShared();
        this.view = view;
        this.fonts = fonts;
        this.editor = editor;
        media = new IosMedia(view, new File(folder(), "files"));
    }

    @Override public Kind kind() { return Kind.IOS; }
    @Override public boolean cupertino() { return true; }
    @Override public boolean reduceMotion() { return UIAccessibilityGlobals.isReduceMotionEnabled(); }
    @Override public Texts texts() { return fonts::width; }
    @Override public TextInput textInput() { return editor; }

    @Override
    public void openSettings() {
        UIApplication.getSharedApplication().openURL(new NSURL("app-settings:"), null, null);
    }

    @Override
    public Window window() {
        return new Window() {
            @Override public boolean isUiThread() { return NSThread.isCurrentThreadMainThread(); }
            @Override public void appearance(Boolean dark) { view.appearance(dark); }
            @Override public void requestFrame() { view.requestFrame(); }
            @Override public void run(Runnable task) { DispatchQueue.getMainQueue().async(task); }
        };
    }

    @Override
    public Images images() {
        return (data, maxSide) -> {
            try {
                return new IosBitmap(new UIImage(new NSData(data)));
            } catch (RuntimeException e) {
                return null;
            }
        };
    }

    @Override
    public Resources resources() {
        return name -> {
            try {
                Path p = Paths.get(NSBundle.getMainBundle().getResourcePath(), name);
                return Files.exists(p) ? Files.readAllBytes(p) : null;
            } catch (IOException e) {
                return null;
            }
        };
    }

    private UIViewController controller() {
        return view.controller;
    }

    // ---- photos ----

    private void pick(UIImagePickerControllerSourceType source, Answer<Photo> answer) {
        UIImagePickerController picker = new UIImagePickerController();
        picker.setSourceType(source);
        UIImagePickerControllerDelegateAdapter delegate = new UIImagePickerControllerDelegateAdapter() {
            @Override
            public void didFinishPickingMedia(UIImagePickerController p, UIImagePickerControllerEditingInfo info) {
                byte[] jpeg = info.getOriginalImage().toJPEGData(0.85).getBytes();
                p.dismissViewController(true, null);
                answer.ok(new Photo(jpeg));
            }

            @Override
            public void didCancel(UIImagePickerController p) {
                p.dismissViewController(true, null);
                answer.cancelled();
            }
        };
        pickerDelegate = delegate;
        picker.setDelegate(delegate);
        controller().presentViewController(picker, true, null);
    }

    @Override
    public Camera camera() {
        return answer -> {
            // iOS asks for the permission when the camera opens, with the reason in Info.plist.xml.
            if (UIImagePickerController.isSourceTypeAvailable(UIImagePickerControllerSourceType.Camera)) pick(UIImagePickerControllerSourceType.Camera, answer);
            else pick(UIImagePickerControllerSourceType.PhotoLibrary, answer); // The iPhone simulator has no camera.
        };
    }

    @Override
    public Gallery gallery() {
        return answer -> pick(UIImagePickerControllerSourceType.PhotoLibrary, answer);
    }

    // ---- notifications ----

    @Override
    public Notifications notifications() {
        UNUserNotificationCenter center = UNUserNotificationCenter.currentNotificationCenter();
        if (notificationDelegate == null) {
            UNUserNotificationCenterDelegateAdapter delegate = new UNUserNotificationCenterDelegateAdapter() {
                @Override
                public void willPresentNotification(UNUserNotificationCenter c, UNNotification n, VoidBlock1<UNNotificationPresentationOptions> show) {
                    // Without this, iOS does not show them while the app is open.
                    show.invoke(new UNNotificationPresentationOptions(16L | 8L | 2L));
                }
            };
            notificationDelegate = delegate;
            center.setDelegate(delegate);
        }
        return new Notifications() {
            @Override
            public void post(String title, String body, long delay, Answer<Void> answer) {
                center.requestAuthorization(new UNAuthorizationOptions(4L | 2L | 1L), (granted, error) -> {
                    if (!granted) {
                        answer.denied();
                        return;
                    }
                    UNMutableNotificationContent content = new UNMutableNotificationContent();
                    content.setTitle(title);
                    content.setBody(body);
                    content.setSound(UNNotificationSound.getDefaultSound());
                    UNTimeIntervalNotificationTrigger when = delay <= 0 ? null : new UNTimeIntervalNotificationTrigger(Math.max(0.1, delay / 1000.0), false);
                    center.addNotificationRequest(new UNNotificationRequest(java.util.UUID.randomUUID().toString(), content, when), failure -> {
                        if (failure == null) answer.ok(null);
                        else answer.failed(failure.getLocalizedDescription());
                    });
                });
            }

            @Override
            public void clearScheduled() {
                center.removeAllPendingNotificationRequests();
            }
        };
    }

    // ---- everything else ----

    private static File folder() {
        return new File(NSPathUtilities.getHomeDirectory(), "Library/Application Support/roboj");
    }

    @Override public Location location() { return location; }
    @Override public Media media() { return media; }

    /** iOS gives about 30 seconds, and closes the app if it does not say that it finished. */
    @Override
    public Background background() {
        return name -> {
            UIApplication app = UIApplication.getSharedApplication();
            long[] id = new long[1];
            boolean[] ended = {false};
            Runnable end = () -> {
                synchronized (ended) {
                    if (ended[0]) return;
                    ended[0] = true;
                }
                app.endBackgroundTask(id[0]);
            };
            id[0] = app.beginBackgroundTask(name, end);
            return end;
        };
    }

    @Override
    public Battery battery() {
        return changed -> {
            UIDevice phone = UIDevice.getCurrentDevice();
            phone.setBatteryMonitoringEnabled(true);
            Runnable tell = () -> {
                float level = phone.getBatteryLevel();
                UIDeviceBatteryState state = phone.getBatteryState();
                changed.accept(new Battery.Charge(level < 0 ? Battery.UNKNOWN : Math.round(level * 100), state == UIDeviceBatteryState.Charging || state == UIDeviceBatteryState.Full));
            };
            batteryObservers.add(UIDevice.Notifications.observeBatteryLevelDidChange(tell));
            batteryObservers.add(UIDevice.Notifications.observeBatteryStateDidChange(tell));
            tell.run();
        };
    }

    @Override public Disk disk() { return new FolderDisk(folder()); }
    @Override public Disk cache() { return new FolderDisk(new File(NSPathUtilities.getHomeDirectory(), "Library/Caches/roboj")); }
    @Override public String appId() { return NSBundle.getMainBundle().getBundleIdentifier(); }
    @Override public SqlEngine databases() { return new IosSqlEngine(new File(folder(), "databases")); }

    @Override
    public Share share() {
        return (text, photo) -> {
            List<NSObject> items = new ArrayList<>();
            if (text != null) items.add(new NSString(text));
            if (photo != null) items.add(new UIImage(new NSData(photo.data())));
            UIActivityViewController sheet = new UIActivityViewController(new NSArray<NSObject>(items), null);
            if (sheet.getPopoverPresentationController() != null) {
                CGRect b = view.getBounds();
                sheet.getPopoverPresentationController().setSourceView(view);
                sheet.getPopoverPresentationController().setSourceRect(new CGRect(b.getWidth() / 2, b.getHeight(), 1, 1));
            }
            controller().presentViewController(sheet, true, null);
        };
    }

    @Override
    public Links links() {
        return url -> {
            NSURL target = new NSURL(url);
            if (target.getScheme() == null) return false;
            UIApplication.getSharedApplication().openURL(target, null, null);
            return true;
        };
    }

    @Override
    public Clipboard clipboard() {
        return new Clipboard() {
            @Override public String read() { return UIPasteboard.getGeneralPasteboard().getString(); }
            @Override public void write(String text) { UIPasteboard.getGeneralPasteboard().setString(text); }
        };
    }

    @Override
    public Vibration vibration() {
        return () -> new UIImpactFeedbackGenerator().impactOccurred();
    }
}
