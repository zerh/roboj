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
 * Permisos que necesita una app. No se declaran: se deducen de los servicios que usa su código.
 * El motivo que ve el usuario se puede escribir en roboj.properties con el nombre del permiso.
 */
public enum Permission {
    CAMERA("camera", "roboj/device/Camera", List.of(), "NSCameraUsageDescription", "tomar fotos"),
    LOCATION("location", "roboj/device/Location", List.of("ACCESS_COARSE_LOCATION", "ACCESS_FINE_LOCATION"), "NSLocationWhenInUseUsageDescription", "saber dónde estás"),
    NOTIFICATIONS("notifications", "roboj/device/Notifications", List.of("POST_NOTIFICATIONS"), null, null);

    /** Nombre en roboj.properties. */
    public final String key;
    private final String service;
    public final List<String> android;
    /** Clave de Info.plist, o nulo si iOS no pide un motivo. */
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
        return app + " lo necesita para " + purpose + ".";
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
