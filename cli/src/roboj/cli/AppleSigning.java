package roboj.cli;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import roboj.lower.PhoneBuild;

/**
 * Apple only installs apps signed by someone. Xcode gets the signature by itself if a project asks
 * for it, so this builds an empty one with the id of the app, and the app uses what Xcode got.
 */
final class AppleSigning {
    /** Who signs: a company, a person who pays, or a free Apple account. */
    record Team(String id, String name, boolean free) {
        @Override
        public String toString() {
            return id + "  " + name + (free ? " (free)" : "");
        }
    }

    static final String KEY = "apple.team";
    private static final String NO_ACCOUNT = """
            Xcode does not have your Apple account, and Apple asks for one to put an app in an iPhone. A free one is enough.
            Open Xcode > Settings > Accounts, press + and sign in with your Apple Account. It is only once. Then run this again.""";

    private final Shell shell;
    private final Path work;

    /** {@code work} is a folder that can be deleted. */
    AppleSigning(Shell shell, Path work) {
        this.shell = shell;
        this.work = work;
    }

    /** {@code chosen} is what roboj.properties says, or null. */
    Team team(String chosen) throws IOException, InterruptedException {
        List<Team> all = new ArrayList<>(teams(shell.ask("defaults", "export", "com.apple.dt.Xcode", "-").text()));
        for (Team t : certificates(shell.ask("security", "find-certificate", "-a", "-c", "Apple Development", "-p").text())) {
            if (all.stream().noneMatch(x -> x.id.equals(t.id))) all.add(t);
        }
        if (chosen != null && !chosen.isBlank()) {
            String id = chosen.strip();
            return all.stream().filter(t -> t.id.equals(id)).findFirst().orElse(new Team(id, id, false));
        }
        if (all.isEmpty()) throw new IOException(NO_ACCOUNT);
        if (all.size() == 1) return all.getFirst();
        // It registers the app and the phone in that account, so it is not something to guess.
        throw new IOException("Xcode has more than one team. Write in roboj.properties which one signs this app, such as " + KEY + "=" + all.getFirst().id + "\n\n  "
                + all.stream().map(Team::toString).collect(Collectors.joining("\n  ")));
    }

    /** Those that Xcode remembers of the accounts that have signed in. */
    static List<Team> teams(String preferences) {
        List<Team> out = new ArrayList<>();
        try {
            if (AppleData.plist(preferences) instanceof Map<?, ?> all) {
                all.forEach((key, value) -> {
                    if (key.toString().startsWith("IDEProvisioningTeam")) collect(value, out);
                });
            }
        } catch (IOException e) {
            // Xcode has never been opened.
        }
        return out;
    }

    private static void collect(Object data, List<Team> out) {
        if (data instanceof List<?> l) {
            l.forEach(x -> collect(x, out));
        } else if (data instanceof Map<?, ?> m) {
            String id = AppleData.text(m, "teamID");
            if (id.isEmpty()) m.values().forEach(x -> collect(x, out));
            else if (out.stream().noneMatch(t -> t.id.equals(id))) out.add(new Team(id, AppleData.text(m, "teamName"), free(m.get("isFreeProvisioningTeam"))));
        }
    }

    private static boolean free(Object value) {
        return Boolean.TRUE.equals(value) || "1".equals(value);
    }

    /** Those of the certificates of this Mac, which say their team. */
    static List<Team> certificates(String pem) {
        List<Team> out = new ArrayList<>();
        Matcher m = Pattern.compile("-----BEGIN CERTIFICATE-----.+?-----END CERTIFICATE-----", Pattern.DOTALL).matcher(pem);
        while (m.find()) {
            try {
                var c = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(m.group().getBytes(StandardCharsets.US_ASCII)));
                c.checkValidity();
                String who = c.getSubjectX500Principal().getName("RFC1779");
                Matcher id = Pattern.compile("OU=(\\w{10})\\b").matcher(who), name = Pattern.compile("\\bO=(\"[^\"]+\"|[^,]+)").matcher(who);
                if (id.find() && out.stream().noneMatch(t -> t.id.equals(id.group(1)))) out.add(new Team(id.group(1), name.find() ? name.group(1).replace("\"", "") : "", false));
            } catch (CertificateException e) {
                // Expired, or not one that signs apps.
            }
        }
        return out;
    }

    /** Asks for permission for this app, in this phone. Returns the name of that permission, for MobiVM. */
    String profile(String app, Team team, IPhone phone) throws IOException, InterruptedException {
        PhoneBuild.copyResources("roboj/signing", work, (name, bytes) -> bytes);
        Path profile = work.resolve("out/Build/Products/Debug-iphoneos/Signing.app/embedded.mobileprovision");
        Files.deleteIfExists(profile);
        Shell.Result r = shell.run(work, Map.of(), false, List.of("xcrun", "xcodebuild", "-project", "Signing.xcodeproj", "-scheme", "Signing", "-configuration", "Debug",
                "-destination", "id=" + phone.udid(), "-derivedDataPath", "out", "-allowProvisioningUpdates", "-allowProvisioningDeviceRegistration",
                "PRODUCT_BUNDLE_IDENTIFIER=" + app, "DEVELOPMENT_TEAM=" + team.id(), "build"));
        Files.writeString(work.resolve("xcodebuild.log"), r.text());
        if (!r.ok()) throw new IOException(explain(r.text(), app, team));
        String uuid = AppleData.text(AppleData.plist(shell.ask("security", "cms", "-D", "-i", profile.toString()).text()), "UUID");
        if (uuid.isEmpty()) throw new IOException("Xcode did not give permission to install the app. What it said is in " + work.resolve("xcodebuild.log"));
        return uuid;
    }

    /** What Xcode says, as something that a person can do. */
    static String explain(String said, String app, Team team) {
        if (has(said, "No Accounts", "No Account for Team", "No signing certificate \"iOS Development\" found: No")) {
            return has(said, "No Account for Team") ? "No account in Xcode belongs to the team " + team.id() + ". Sign in with it in Xcode > Settings > Accounts, or change " + KEY + " in roboj.properties." : NO_ACCOUNT;
        }
        if (has(said, "Unable to log in", "session has expired", "login details", "missing Xcode-Token")) return "Xcode needs you to sign in again. Open Xcode > Settings > Accounts, and look at the account that has a warning. Then run this again.";
        if (has(said, "Program License Agreement", "PLA Update")) return "Apple has changed its agreement and waits for you to accept it, in https://developer.apple.com/account. Then run this again.";
        if (has(said, "maximum App ID limit", "maximum number of App ID")) return "A free Apple account can only register 10 apps each week. Wait some days, or use the id of an app that you had already installed.";
        if (has(said, "cannot be registered to your development team", "is not available. Please enter a different string", "Failed Registering Bundle Identifier")) {
            return "Someone else already uses the id " + app + ". Choose another one, with your name or your domain, in roboj.properties (id) and in ios/robovm.properties (app.id).";
        }
        if (has(said, "is not installed. Please download and install the platform", "platform is not installed")) return "Xcode does not have what this version of iOS needs. Get it with:\n\n  xcodebuild -downloadPlatform iOS";
        if (has(said, "Unable to find a destination", "Unable to find a device", "is not available because it is", "device is locked", "Device is busy", "preparing")) {
            return "Xcode cannot use the iPhone yet. Unlock it, leave it connected for a minute and run this again.\n\n" + errors(said);
        }
        return "Xcode could not sign the app:\n\n" + errors(said);
    }

    private static boolean has(String said, String... any) {
        for (String x : any) if (said.contains(x)) return true;
        return false;
    }

    private static String errors(String said) {
        String found = said.lines().filter(l -> l.contains("error:")).map(String::strip).distinct().limit(8).collect(Collectors.joining("\n"));
        if (!found.isEmpty()) return found;
        List<String> all = said.lines().filter(l -> !l.isBlank()).toList();
        return String.join("\n", all.subList(Math.max(0, all.size() - 8), all.size()));
    }
}
