package roboj.lower;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * Something of the phone that the person has to allow, and why. {@code key} is how roboj.properties
 * calls it. {@code android} has the whole names. {@code ios} is the key of Info.plist, or null if iOS does not ask for a reason.
 */
public record Reason(String key, List<String> android, String ios, String purpose) {
    static final String ANDROID = "android.permission.";

    /** What it says if the app does not say anything. */
    public String text(String app) {
        return app + " needs it to " + purpose + ".";
    }

    /** One for each key: a service of RoboJ and a plugin can need the same. */
    public static List<Reason> together(Collection<Reason> all) {
        Map<String, Reason> out = new LinkedHashMap<>();
        for (Reason r : all) {
            out.merge(r.key, r, (a, b) -> {
                LinkedHashSet<String> names = new LinkedHashSet<>(a.android);
                names.addAll(b.android);
                return new Reason(a.key, new ArrayList<>(names), a.ios != null ? a.ios : b.ios, a.purpose != null ? a.purpose : b.purpose);
            });
        }
        return new ArrayList<>(out.values());
    }
}
