package roboj.desktop;

import java.awt.Desktop;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import roboj.device.Answer;
import roboj.device.Background;
import roboj.device.Battery;
import roboj.device.Camera;
import roboj.device.Clipboard;
import roboj.device.Gallery;
import roboj.device.Links;
import roboj.device.Location;
import roboj.device.Notifications;
import roboj.device.Photo;
import roboj.device.Position;
import roboj.device.Share;
import roboj.device.Vibration;
import roboj.platform.Editable;
import roboj.jvm.JvmSqlEngine;
import roboj.platform.Disk;
import roboj.platform.FolderDisk;
import roboj.platform.Images;
import roboj.platform.Media;
import roboj.platform.Platform;
import roboj.platform.Resources;
import roboj.platform.SqlEngine;
import roboj.platform.TextInput;
import roboj.platform.Texts;
import roboj.platform.Window;

/**
 * The simulated phone: the camera opens a file, notifications appear in the window and
 * permissions are asked as on a phone, so you can try what happens when they are denied.
 */
final class DesktopPlatform implements Platform {
    private final Phone phone;
    private final Project project;
    private final Media media;
    private final List<Timer> scheduled = new ArrayList<>();

    DesktopPlatform(Phone phone, Project project) {
        this.phone = phone;
        this.project = project;
        media = new SimulatedMedia(project, phone::note);
    }

    @Override
    public Kind kind() {
        return Kind.DESKTOP;
    }

    @Override
    public boolean cupertino() {
        return phone.device.cupertino;
    }

    @Override
    public boolean reduceMotion() {
        return phone.reduceMotion;
    }

    @Override
    public void openSettings() {
        phone.openSettings();
    }

    @Override
    public Window window() {
        return phone;
    }

    @Override
    public Texts texts() {
        return Fonts::width;
    }

    @Override
    public Images images() {
        return AwtBitmap::decode;
    }

    @Override
    public Resources resources() {
        return name -> {
            Path p = project.resources().resolve(name).normalize();
            try {
                return p.startsWith(project.resources()) && Files.exists(p) ? Files.readAllBytes(p) : null;
            } catch (IOException e) {
                return null;
            }
        };
    }

    @Override
    public TextInput textInput() {
        return new TextInput() {
            @Override
            public boolean begin(Editable field) {
                return false; // The simulator uses RoboJ's built-in editing.
            }

            @Override public void update(Editable field) {}
            @Override public void end() {}
        };
    }

    // ---- phone ----

    private <T> void withPermission(String what, Answer<T> answer, Runnable action) {
        SwingUtilities.invokeLater(() -> {
            if (phone.conditions.rule(what) == Conditions.Rule.ASK) {
                boolean yes = GraphicsEnvironment.isHeadless() || JOptionPane.showOptionDialog(phone,
                        "\"" + project.name() + "\" wants to use " + what + ".", "Permission (simulated)", JOptionPane.YES_NO_OPTION,
                        JOptionPane.QUESTION_MESSAGE, null, new Object[] {"Allow", "Don't allow"}, "Allow") == 0;
                phone.conditions.rule(what, yes ? Conditions.Rule.ALLOW : Conditions.Rule.DENY);
            }
            if (phone.conditions.rule(what) == Conditions.Rule.ALLOW) action.run();
            else answer.denied();
        });
    }

    private void pick(String title, Answer<Photo> answer) {
        // simulator.photo=file in roboj.properties skips the dialog, to test faster.
        String fixed = project.settings.getProperty("simulator.photo");
        if (fixed != null) {
            read(project.dir.resolve(fixed), answer);
            return;
        }
        FileDialog d = new FileDialog((Frame) SwingUtilities.getWindowAncestor(phone), title, FileDialog.LOAD);
        d.setFilenameFilter((dir, name) -> name.toLowerCase().matches(".*\\.(jpe?g|png|gif)"));
        d.setVisible(true);
        if (d.getFile() == null) {
            answer.cancelled();
            return;
        }
        read(Path.of(d.getDirectory(), d.getFile()), answer);
    }

    private static void read(Path file, Answer<Photo> answer) {
        try {
            answer.ok(new Photo(Files.readAllBytes(file)));
        } catch (IOException e) {
            answer.failed("Could not read " + file.getFileName());
        }
    }

    @Override
    public Camera camera() {
        return answer -> withPermission(Conditions.CAMERA, answer, () -> pick("Simulated camera: choose a photo", answer));
    }

    @Override
    public Gallery gallery() {
        return answer -> SwingUtilities.invokeLater(() -> pick("Choose a photo", answer));
    }

    @Override
    public Notifications notifications() {
        return new Notifications() {
            @Override
            public void post(String title, String body, long delayMillis, Answer<Void> answer) {
                withPermission(Conditions.NOTIFICATIONS, answer, () -> {
                    if (delayMillis == 0) {
                        phone.banner(title, body);
                    } else {
                        Timer t = new Timer((int) Math.min(Integer.MAX_VALUE, delayMillis), e -> phone.banner(title, body));
                        t.setRepeats(false);
                        t.start();
                        scheduled.add(t);
                    }
                    answer.ok(null);
                });
            }

            @Override
            public void clearScheduled() {
                scheduled.forEach(Timer::stop);
                scheduled.clear();
            }
        };
    }

    @Override
    public Location location() {
        return new Location() {
            @Override
            public void locate(Answer<Position> answer) {
                withPlace(answer, () -> answer.ok(phone.conditions.place.position()));
            }

            @Override
            public Watch follow(Answer<Position> answer) {
                Watch[] watch = {null};
                boolean[] stopped = {false};
                withPlace(answer, () -> {
                    if (!stopped[0]) watch[0] = phone.conditions.place.follow(answer);
                });
                return () -> {
                    stopped[0] = true;
                    if (watch[0] != null) watch[0].stop();
                };
            }

            private void withPlace(Answer<Position> answer, Runnable action) {
                String bad = phone.conditions.badPlace;
                if (bad != null) answer.failed(bad);
                else withPermission(Conditions.LOCATION, answer, action);
            }
        };
    }

    @Override
    public Disk disk() {
        return new FolderDisk(project.dir.resolve("build/data").toFile());
    }

    @Override
    public Disk cache() {
        return new FolderDisk(project.dir.resolve("build/cache").toFile());
    }

    @Override
    public String appId() {
        return project.settings.getProperty("id", "com.example.app");
    }

    @Override
    public SqlEngine databases() {
        return new JvmSqlEngine(project.dir.resolve("build/data/databases"));
    }

    @Override
    public Share share() {
        return (text, photo) -> {
            if (text != null) clipboard().write(text);
            phone.note(text != null ? "Share (simulated): copied to the clipboard" : "Share (simulated): a photo of " + photo.size() / 1024 + " KB");
        };
    }

    @Override
    public Links links() {
        return url -> {
            try {
                Desktop.getDesktop().browse(URI.create(url));
                return true;
            } catch (Exception e) {
                return false;
            }
        };
    }

    @Override
    public Clipboard clipboard() {
        return new Clipboard() {
            @Override
            public String read() {
                try {
                    return (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
                } catch (Exception e) {
                    return null;
                }
            }

            @Override
            public void write(String text) {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
            }
        };
    }

    @Override
    public Media media() {
        return media;
    }

    @Override
    public Background background() {
        return name -> () -> {};
    }

    @Override
    public Battery battery() {
        return changed -> {
            changed.accept(phone.conditions.battery());
            phone.conditions.onChange(() -> changed.accept(phone.conditions.battery()));
        };
    }

    @Override
    public Vibration vibration() {
        return () -> phone.note("Vibration");
    }
}
