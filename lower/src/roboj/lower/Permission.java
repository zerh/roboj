package roboj.lower;

import java.io.IOException;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Permissions an app needs. They are not declared: they are deduced from the services its code
 * uses. The reason shown to the user can be written in roboj.properties with the permission's name.
 */
public enum Permission {
    CAMERA("camera", "roboj/device/Camera", List.of(), "NSCameraUsageDescription", "take photos"),
    LOCATION("location", "roboj/device/Location", List.of("ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION"), "NSLocationWhenInUseUsageDescription", "know where you are"),
    NOTIFICATIONS("notifications", "roboj/device/Notifications", List.of("POST_NOTIFICATIONS"), null, null),
    /** Sound that goes on outside of the app. iOS does not ask, but it has to be in Info.plist. */
    PLAYBACK("playback", "roboj/device/NowPlaying", List.of("FOREGROUND_SERVICE", "FOREGROUND_SERVICE_MEDIA_PLAYBACK", "WAKE_LOCK"), null, null);

    /** Name in roboj.properties. */
    public final String key;
    private final String service;
    public final List<String> android;
    /** Info.plist key, or null if iOS does not ask for a reason. */
    public final String ios;
    private final String purpose;

    Permission(String key, String service, List<String> android, String ios, String purpose) {
        this.key = key;
        this.service = service;
        this.android = android;
        this.ios = ios;
        this.purpose = purpose;
    }

    public String defaultReason(String app) {
        return app + " needs it to " + purpose + ".";
    }

    public static Set<Permission> usedBy(AppCode app) throws IOException {
        Set<Permission> out = EnumSet.noneOf(Permission.class);
        Set<String> types = PhoneBuild.uses(app);
        for (Permission x : values()) if (types.contains(x.service)) out.add(x);
        return out;
    }
}
