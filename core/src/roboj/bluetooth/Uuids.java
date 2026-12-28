package roboj.bluetooth;

import java.util.Locale;
import java.util.UUID;

/** The names of what a device has. Those of the standard have four digits, such as {@code 180d} for the heart rate. */
final class Uuids {
    private static final String REST = "-0000-1000-8000-00805f9b34fb";

    private Uuids() {}

    static UUID of(String text) {
        String clean = text.strip().toLowerCase(Locale.ROOT).replaceFirst("^0x", "");
        String whole = clean.length() == 4 ? "0000" + clean + REST : clean.length() == 8 ? clean + REST : clean;
        if (!whole.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")) throw new IllegalArgumentException("\"" + text + "\" is not the name of a service or a value. Use four digits, such as 180d, or the whole one");
        return UUID.fromString(whole);
    }

    /** As people write it. */
    static String text(UUID id) {
        String s = id.toString();
        return s.startsWith("0000") && s.endsWith(REST) ? s.substring(4, 8) : s;
    }
}
