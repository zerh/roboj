package roboj.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** An iPhone or iPad that this Mac can reach, by cable or by Wi-Fi. */
record IPhone(String name, String udid, String version, boolean cable, boolean trusted, boolean developer) {
    private static final Pattern OLD = Pattern.compile("(.+?) \\((\\d+[\\d.]*)\\) \\(([0-9A-Fa-f-]{25,40})\\)");

    static List<IPhone> connected(Shell shell) throws IOException, InterruptedException {
        List<IPhone> out = new ArrayList<>();
        Path answer = Files.createTempFile("roboj", ".json");
        try {
            if (shell.ask("xcrun", "devicectl", "list", "devices", "--json-output", answer.toString()).ok() && Files.size(answer) > 0) out.addAll(read(Files.readString(answer)));
        } finally {
            Files.deleteIfExists(answer);
        }
        // Before iOS 17 they only appear here.
        if (out.isEmpty()) out.addAll(readOld(shell.ask("xcrun", "xctrace", "list", "devices").text()));
        // First the one with the cable, which is the one in the hand.
        out.sort((a, b) -> Boolean.compare(b.cable, a.cable));
        return out;
    }

    static List<IPhone> read(String json) throws IOException {
        List<IPhone> out = new ArrayList<>();
        if (!(AppleData.at(AppleData.json(json), "result", "devices") instanceof List<?> all)) return out;
        for (Object d : all) {
            String type = AppleData.text(d, "hardwareProperties", "deviceType"), udid = AppleData.text(d, "hardwareProperties", "udid");
            if (udid.isEmpty() || !type.equals("iPhone") && !type.equals("iPad") || AppleData.text(d, "hardwareProperties", "reality").equals("simulated")) continue;
            String way = AppleData.text(d, "connectionProperties", "transportType");
            boolean trusted = !AppleData.text(d, "connectionProperties", "pairingState").equals("unpaired");
            // The Mac also remembers those that are not here.
            if (trusted && AppleData.text(d, "connectionProperties", "tunnelState").equals("unavailable")) continue;
            out.add(new IPhone(AppleData.text(d, "deviceProperties", "name"), udid, AppleData.text(d, "deviceProperties", "osVersionNumber"), way.equals("wired"), trusted,
                    !AppleData.text(d, "deviceProperties", "developerModeStatus").equals("disabled")));
        }
        return out;
    }

    static List<IPhone> readOld(String said) {
        List<IPhone> out = new ArrayList<>();
        boolean here = false;
        for (String line : said.split("\n")) {
            if (line.startsWith("==")) here = line.equals("== Devices ==");
            Matcher m = OLD.matcher(line.strip());
            if (here && m.matches()) out.add(new IPhone(m.group(1), m.group(3), m.group(2), true, true, true));
        }
        return out;
    }

    /** What the person has to do in the phone before an app can be installed, or null. */
    String missing() {
        if (!trusted) return name + " does not trust this Mac yet. Unlock it, tap \"Trust\" and write its code. Then run this again.";
        if (!developer) {
            return name + " has Developer Mode off, and Apple asks for it to install apps from a computer.\n"
                    + "In the iPhone: Settings > Privacy & Security > Developer Mode. It restarts. Then run this again.\n"
                    + "If that option is not there, open Xcode once with the iPhone connected.";
        }
        return null;
    }
}
