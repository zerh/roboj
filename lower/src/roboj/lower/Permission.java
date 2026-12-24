package roboj.lower;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.objectweb.asm.ClassReader;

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

    /** Tag of a class name in the constant pool of a .class file. */
    private static final int CLASS_CONSTANT = 7;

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

    public static Set<Permission> usedBy(Path classes) throws IOException {
        Set<Permission> out = EnumSet.noneOf(Permission.class);
        try (Stream<Path> files = Files.walk(classes)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".class")).toList()) {
                byte[] code = Files.readAllBytes(p);
                for (Permission x : values()) if (mentions(code, x.service)) out.add(x);
            }
        }
        return out;
    }

    static boolean mentions(byte[] classFile, String type) {
        ClassReader r = new ClassReader(classFile);
        char[] buffer = new char[r.getMaxStringLength()];
        for (int i = 1; i < r.getItemCount(); i++) {
            int at = r.getItem(i);
            if (at != 0 && r.readByte(at - 1) == CLASS_CONSTANT && type.equals(r.readUTF8(at, buffer))) return true;
        }
        return false;
    }
}
