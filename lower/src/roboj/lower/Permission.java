package roboj.lower;

import java.io.IOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.ClassEntry;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Permissions an app needs. They are not declared: they are deduced from the services its code
 * uses. The reason shown to the user can be written in roboj.properties with the permission's name.
 */
public enum Permission {
    CAMERA("camera", "roboj/device/Camera", List.of(), "NSCameraUsageDescription", "take photos"),
    LOCATION("location", "roboj/device/Location", List.of("ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION"), "NSLocationWhenInUseUsageDescription", "know where you are"),
    NOTIFICATIONS("notifications", "roboj/device/Notifications", List.of("POST_NOTIFICATIONS"), null, null);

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
                for (var entry : ClassFile.of().parse(p).constantPool()) {
                    if (!(entry instanceof ClassEntry c)) continue;
                    for (Permission x : values()) if (c.asInternalName().equals(x.service)) out.add(x);
                }
            }
        }
        return out;
    }
}
