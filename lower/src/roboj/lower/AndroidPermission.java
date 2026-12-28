package roboj.lower;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A line of the manifest. It can be only for the old versions, written {@code NAME until 30}, or say that it is not used to
 * know where the person is, written {@code NAME neverForLocation}.
 */
public record AndroidPermission(String name, String last, boolean neverForLocation) {
    static AndroidPermission read(String text) {
        String[] p = text.strip().split("\\s+");
        String last = null;
        boolean never = false;
        for (int i = 1; i < p.length; i++) {
            if (p[i].equals("neverForLocation")) never = true;
            else if (p[i].equals("until") && i + 1 < p.length) last = p[++i];
            else throw new IllegalArgumentException("\"" + text + "\" is not a permission of Android");
        }
        return new AndroidPermission(p[0], last, never);
    }

    /** One for each name. If someone needs it without limits, it has none. */
    public static List<AndroidPermission> of(Collection<Reason> reasons) {
        Map<String, AndroidPermission> out = new LinkedHashMap<>();
        for (Reason r : reasons) for (String text : r.android()) {
            AndroidPermission p = read(text);
            out.merge(p.name, p, (a, b) -> new AndroidPermission(a.name, a.last == null || b.last == null ? null : a.last, a.neverForLocation && b.neverForLocation));
        }
        return new ArrayList<>(out.values());
    }

    public String line() {
        return "<uses-permission android:name=\"" + name + "\"" + (last == null ? "" : " android:maxSdkVersion=\"" + last + "\"") + (neverForLocation ? " android:usesPermissionFlags=\"neverForLocation\"" : "") + " />";
    }
}
