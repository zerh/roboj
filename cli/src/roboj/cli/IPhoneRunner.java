package roboj.cli;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Puts the app in a real iPhone. Everything that can be missing is looked at before building,
 * because building takes minutes.
 */
final class IPhoneRunner {
    private final Shell shell;
    private final AppleSigning signing;

    IPhoneRunner(Shell shell, AppleSigning signing) {
        this.shell = shell;
        this.signing = signing;
    }

    /** {@code ios} is the project for iPhone, already prepared. {@code team} is what roboj.properties says, or null. */
    void run(Path ios, String team) throws IOException, InterruptedException {
        xcode();
        IPhone phone = phone();
        AppleSigning.Team signs = signing.team(team);
        System.out.println("iPhone: " + phone.name() + ", iOS " + phone.version() + ". Signed by " + (signs.name().isEmpty() ? signs.id() : signs.name()) + (signs.free() ? ", with a free account" : ""));
        System.out.println("Asking Apple for permission to install it...");
        String profile = signing.profile(id(ios), signs, phone);
        System.out.println("Building. The first time takes several minutes; the next ones, much less. Keep the iPhone unlocked.");
        List<String> command = new ArrayList<>(Main.gradleCommand("launchIOSDevice", "--console=plain", "-Probovm.device.udid=" + phone.udid(), "-Probovm.iosProvisioningProfile=" + profile));
        Shell.Result r = shell.run(ios, Map.of(), true, command);
        String why = explain(r.text(), signs);
        if (why != null) throw new IOException("\n" + why);
        if (!r.ok()) throw new IOException("Failed: " + String.join(" ", command));
        if (signs.free()) System.out.println("With a free account the app opens for 7 days. After that, run this again.");
    }

    private void xcode() throws IOException, InterruptedException {
        Shell.Result r = shell.ask("xcrun", "xcodebuild", "-version");
        if (r.ok()) return;
        if (r.text().contains("license")) throw new IOException("Accept the license of Xcode, only once, and run this again:\n\n  sudo xcodebuild -license accept");
        if (r.text().contains("CommandLineTools") && Files.exists(Path.of("/Applications/Xcode.app"))) throw new IOException("Tell the Mac to use Xcode, only once, and run this again:\n\n  sudo xcode-select -s /Applications/Xcode.app");
        throw new IOException("Install Xcode from the App Store and open it once. Then run this again.");
    }

    private IPhone phone() throws IOException, InterruptedException {
        List<IPhone> all = IPhone.connected(shell);
        if (all.isEmpty()) throw new IOException("There is no iPhone. Connect it with the cable, unlock it and tap \"Trust\". To use the simulator instead: roboj run ios");
        IPhone phone = all.getFirst();
        String missing = phone.missing();
        if (missing != null) throw new IOException(missing);
        return phone;
    }

    /** That of the project for iPhone, which the person may have changed. */
    private static String id(Path ios) throws IOException {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(ios.resolve("robovm.properties"))) {
            p.load(in);
        }
        return p.getProperty("app.id").strip();
    }

    /** The two things that the iPhone can say when the app is already in it, or null. */
    static String explain(String said, AppleSigning.Team team) {
        if (said.contains("explicitly trusted") || said.contains("invalid code signature")) {
            return "The app is in the iPhone, but it does not trust you yet. In the iPhone: Settings > General > VPN & Device Management > "
                    + (team.name().isEmpty() ? "your account" : team.name()) + " > Trust. It is only once. Then open the app, or run this again.";
        }
        if (said.contains("could not be, unlocked") || said.contains("device is locked")) return "The app is in the iPhone, but it is locked. Unlock it and open the app.";
        return null;
    }
}
