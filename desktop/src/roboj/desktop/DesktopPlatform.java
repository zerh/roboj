package roboj.desktop;

import java.awt.Desktop;
import java.awt.FileDialog;
import java.awt.Frame;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import roboj.device.Answer;
import roboj.device.Camera;
import roboj.device.Clipboard;
import roboj.device.Gallery;
import roboj.device.Links;
import roboj.device.Location;
import roboj.device.Notifications;
import roboj.device.Photo;
import roboj.device.Position;
import roboj.device.Share;
import roboj.device.Storage;
import roboj.device.Vibration;
import roboj.platform.Editable;
import roboj.platform.Images;
import roboj.platform.Platform;
import roboj.platform.Resources;
import roboj.platform.TextInput;
import roboj.platform.Texts;
import roboj.platform.Window;

/**
 * El teléfono simulado: la cámara abre un archivo, las notificaciones salen en la ventana y los
 * permisos se preguntan igual que en un teléfono, para poder probar qué pasa si los niegan.
 */
final class DesktopPlatform implements Platform {
    private final Phone phone;
    private final Project project;
    private final Map<String, Boolean> permissions = new HashMap<>();
    private final List<Timer> scheduled = new ArrayList<>();

    DesktopPlatform(Phone phone, Project project) {
        this.phone = phone;
        this.project = project;
    }

    @Override
    public Kind kind() {
        return Kind.DESKTOP;
    }

    @Override
    public boolean cupertino() {
        return phone.device.cupertino;
    }

    /** En el escritorio, "los ajustes" vuelven a preguntar por los permisos. */
    @Override
    public void openSettings() {
        permissions.clear();
        phone.note("Permisos reiniciados: se volverán a preguntar");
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
                return false; // El simulador usa la edición propia de RoboJ.
            }

            @Override public void update(Editable field) {}
            @Override public void end() {}
        };
    }

    // ---- teléfono ----

    private <T> void withPermission(String what, Answer<T> answer, Runnable action) {
        SwingUtilities.invokeLater(() -> {
            Boolean allowed = permissions.computeIfAbsent(what, k -> JOptionPane.showOptionDialog(phone,
                    "\"" + project.name() + "\" quiere usar " + what + ".", "Permiso (simulado)", JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE, null, new Object[] {"Permitir", "No permitir"}, "Permitir") == 0);
            if (allowed) action.run();
            else answer.denied();
        });
    }

    private void pick(String title, Answer<Photo> answer) {
        // simulator.photo=archivo en roboj.properties evita la ventana, para probar más rápido.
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
            answer.failed("No pude leer " + file.getFileName());
        }
    }

    @Override
    public Camera camera() {
        return answer -> withPermission("la cámara", answer, () -> pick("Cámara simulada: elige una foto", answer));
    }

    @Override
    public Gallery gallery() {
        return answer -> SwingUtilities.invokeLater(() -> pick("Elige una foto", answer));
    }

    @Override
    public Notifications notifications() {
        return new Notifications() {
            @Override
            public void post(String title, String body, long delayMillis, Answer<Void> answer) {
                withPermission("las notificaciones", answer, () -> {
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
        // Se cambia en roboj.properties con simulator.location=latitud,longitud
        return answer -> withPermission("tu ubicación", answer, () -> {
            String[] p = project.settings.getProperty("simulator.location", "18.4861,-69.9312").split("\\s*,\\s*");
            try {
                answer.ok(new Position(Double.parseDouble(p[0]), Double.parseDouble(p[1]), 10));
            } catch (RuntimeException e) {
                answer.failed("simulator.location debe ser latitud,longitud");
            }
        });
    }

    @Override
    public Storage storage() {
        Path dir = project.dir.resolve("build/datos");
        return new Storage() {
            private Path file(String name) {
                return dir.resolve(URLEncoder.encode(name, StandardCharsets.UTF_8));
            }

            @Override
            public byte[] load(String name) {
                try {
                    return Files.exists(file(name)) ? Files.readAllBytes(file(name)) : null;
                } catch (IOException e) {
                    return null;
                }
            }

            @Override
            public void store(String name, byte[] data) {
                try {
                    Files.createDirectories(dir);
                    if (data == null) Files.deleteIfExists(file(name));
                    else Files.write(file(name), data);
                } catch (IOException e) {
                    System.err.println("No pude guardar " + name + ": " + e.getMessage());
                }
            }
        };
    }

    @Override
    public Share share() {
        return (text, photo) -> {
            if (text != null) clipboard().write(text);
            phone.note(text != null ? "Compartir (simulado): copiado al portapapeles" : "Compartir (simulado): una foto de " + photo.size() / 1024 + " KB");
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
    public Vibration vibration() {
        return () -> phone.note("Vibración");
    }
}
