package roboj.cli;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** An iPhone of the simulator of Xcode. */
record Simulated(String name, String udid, String version, boolean open) {
    private static final Pattern SYSTEM = Pattern.compile("-- (.+?) --"), PHONE = Pattern.compile("(iPhone.*?) \\(([0-9A-Fa-f-]{36})\\) \\((\\w+)\\).*");

    /** The ones of {@code simctl list devices available}. */
    static List<Simulated> read(String said) {
        List<Simulated> out = new ArrayList<>();
        String system = "";
        for (String line : said.split("\n")) {
            Matcher s = SYSTEM.matcher(line.strip()), p = PHONE.matcher(line.strip());
            if (s.matches()) system = s.group(1);
            else if (system.startsWith("iOS ") && p.matches()) out.add(new Simulated(p.group(1), p.group(2), system.substring(4), p.group(3).equals("Booted")));
        }
        return out;
    }

    /** The one that is open. If there is none, one with the newest iOS, and better if it is not the small one. */
    static Simulated choose(List<Simulated> all) throws IOException {
        return all.stream().max(Comparator.comparing(Simulated::open).thenComparing(Simulated::newness).thenComparing(s -> !s.name.contains("SE")))
                .orElseThrow(() -> new IOException("The simulator of Xcode has no iPhone. Download one, which takes several gigabytes, and run this again:\n\n  xcodebuild -downloadPlatform iOS"));
    }

    private int newness() {
        String[] parts = version.split("\\.");
        return Integer.parseInt(parts[0]) * 1000 + (parts.length > 1 ? Integer.parseInt(parts[1]) : 0);
    }
}
