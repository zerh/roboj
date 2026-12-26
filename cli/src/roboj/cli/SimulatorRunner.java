package roboj.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import roboj.desktop.Project;

/**
 * Opens the app in the iPhone simulator. RoboVM can also do it, but with an Xcode that does not say the processor of each
 * simulator, such as 15.3, it does not find any. So it only builds, and the rest is asked to Xcode.
 */
final class SimulatorRunner {
    private final Shell shell;

    SimulatorRunner(Shell shell) {
        this.shell = shell;
    }

    /** {@code ios} is the project for iPhone, already prepared. It ends when the app closes. */
    void run(Path ios) throws IOException, InterruptedException {
        Xcode.ready(shell);
        Simulated phone = Simulated.choose(Simulated.read(shell.ask("xcrun", "simctl", "list", "devices", "available").text()));
        System.out.println("Simulator: " + phone.name() + ", iOS " + phone.version());
        System.out.println("Building. The first time takes several minutes; the next ones, much less.");
        String processor = System.getProperty("os.arch").matches("aarch64|arm64") ? "arm64" : "x86_64";
        does(ios, Main.gradleCommand("robovmInstall", "--console=plain", "-Probovm.archs=" + processor + "-simulator", "-Probovm.iosSkipSigning=true"));
        Path app = named(ios);
        if (!phone.open()) does(ios, List.of("xcrun", "simctl", "boot", phone.udid()));
        // It waits until it can receive apps.
        shell.ask("xcrun", "simctl", "bootstatus", phone.udid(), "-b");
        // Its window. Since Xcode 27 it is another program.
        if (!shell.ask("open", "-a", "Simulator").ok()) shell.ask("open", "-a", "DeviceHub");
        does(ios, List.of("xcrun", "simctl", "install", phone.udid(), app.toString()));
        System.out.println("The app is open. What it writes appears here, and Ctrl+C closes it.");
        Shell.Result end = shell.run(ios, Map.of(), true, List.of("xcrun", "simctl", "launch", "--console-pty", "--terminate-running-process", phone.udid(), IPhoneRunner.setting(ios, "app.id")));
        // Closing it is not a failure, but not having opened it is.
        if (!end.ok() && end.text().contains("An error was encountered")) throw new IOException("The simulator could not open the app.");
    }

    /** RoboVM leaves what the app has inside in a folder, and the simulator wants it to be called .app. */
    private Path named(Path ios) throws IOException, InterruptedException {
        Path built = ios.resolve("build/robovm-build/robovm"), app = ios.resolve("build").resolve(IPhoneRunner.setting(ios, "app.executable") + ".app");
        if (Files.exists(app)) Project.delete(app);
        // As it is, with its links and permissions.
        does(ios, List.of("cp", "-R", built.toString(), app.toString()));
        return app;
    }

    private void does(Path where, List<String> command) throws IOException, InterruptedException {
        if (!shell.run(where, Map.of(), true, command).ok()) throw new IOException("Failed: " + String.join(" ", command));
    }
}
