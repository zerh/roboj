package roboj.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** What building for iOS needs from this Mac. */
final class Xcode {
    private Xcode() {}

    /** Says what to do if it cannot be used, before building for minutes. */
    static void ready(Shell shell) throws IOException, InterruptedException {
        Shell.Result r = shell.ask("xcrun", "xcodebuild", "-version");
        if (r.ok()) return;
        if (r.text().contains("license")) throw new IOException("Accept the license of Xcode, only once, and run this again:\n\n  sudo xcodebuild -license accept");
        if (r.text().contains("CommandLineTools") && Files.exists(Path.of("/Applications/Xcode.app"))) throw new IOException("Tell the Mac to use Xcode, only once, and run this again:\n\n  sudo xcode-select -s /Applications/Xcode.app");
        throw new IOException("Install Xcode from the App Store and open it once. Then run this again.");
    }
}
