package roboj.cli;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import roboj.desktop.Project;
import roboj.desktop.Simulator;
import roboj.lower.Permission;
import roboj.lower.PhoneBuild;

/** El comando {@code roboj}. */
public final class Main {
    private Main() {}

    private static final class Stop extends RuntimeException {
        private static final long serialVersionUID = 1;

        Stop(String message) {
            super(message);
        }
    }

    private static final String HELP = java.util.Locale.getDefault().getLanguage().equals("es") ? """
            RoboJ: apps para iOS y Android en Java 25

              roboj create <carpeta>          crea una app nueva
              roboj dev [carpeta]             abre el simulador y recarga al guardar
              roboj check [carpeta]           busca errores y API que no existen en los teléfonos
              roboj test [carpeta]            corre las pruebas de test/
              roboj run android [carpeta]     instala la app en un teléfono o emulador
              roboj run ios [carpeta]         abre la app en el simulador de iPhone (solo Mac)
              roboj prepare android|ios       solo genera el proyecto, sin compilarlo
            """ : """
            RoboJ: iOS and Android apps in Java 25

              roboj create <folder>           create a new app
              roboj dev [folder]              open the simulator and reload on save
              roboj check [folder]            find errors and APIs that phones do not have
              roboj test [folder]             run the tests in test/
              roboj run android [folder]      install the app on a phone or emulator
              roboj run ios [folder]          open the app in the iPhone simulator (Mac only)
              roboj prepare android|ios       only generate the project, without building it
            """;

    public static void main(String[] args) {
        try {
            run(args);
        } catch (Stop | Project.CompileError | IOException e) {
            System.err.println(e.getMessage());
            System.exit(1);
        } catch (InterruptedException e) {
            System.exit(130);
        }
    }

    private static void run(String[] args) throws IOException, Project.CompileError, InterruptedException {
        String command = args.length == 0 ? "help" : args[0];
        switch (command) {
            case "dev" -> Simulator.open(project(args, 1));
            case "create" -> create(args);
            case "check" -> check(project(args, 1));
            case "test" -> test(project(args, 1));
            case "prepare", "run" -> {
                String platform = args.length > 1 ? args[1] : "";
                if (!platform.equals("android") && !platform.equals("ios")) throw new Stop("Indica la plataforma: roboj " + command + " android, o roboj " + command + " ios");
                Path dir = prepare(project(args, 2), platform);
                if (command.equals("run")) launch(project(args, 2), platform, dir);
                else System.out.println("Proyecto listo en " + dir);
            }
            case "help", "--help", "-h" -> System.out.print(HELP);
            default -> throw new Stop("No conozco \"" + command + "\".\n\n" + HELP);
        }
    }

    private static Project project(String[] args, int index) throws IOException {
        return new Project(Path.of(args.length > index ? args[index] : "."));
    }

    // ---- check ----

    private static Path check(Project project) throws IOException, Project.CompileError {
        Path classes = project.compile();
        Set<String> warnings = PhoneBuild.warnings(classes);
        warnings.forEach(System.out::println);
        if (!warnings.isEmpty()) throw new Stop("\n" + warnings.size() + " problema(s) para los teléfonos.");
        System.out.println("Todo bien: la app solo usa lo que existe en Android e iOS.");
        return classes;
    }

    // ---- test ----

    /** Cada método sin parámetros de las clases {@code *Test} es una prueba, con un objeto nuevo. */
    private static void test(Project p) throws IOException, Project.CompileError {
        Path app = p.compile(), out = p.compileTests(app);
        int passed = 0, failed = 0;
        URL[] where = {out.toUri().toURL(), app.toUri().toURL(), p.resources().toUri().toURL()};
        try (URLClassLoader loader = new URLClassLoader(where, Main.class.getClassLoader())) {
            loader.setDefaultAssertionStatus(true);
            List<Path> classes;
            try (Stream<Path> s = Files.walk(out)) {
                classes = s.filter(f -> f.toString().endsWith("Test.class")).sorted().toList();
            }
            for (Path file : classes) {
                Class<?> type = Class.forName(out.relativize(file).toString().replaceAll("\\.class$", "").replaceAll("[/\\\\]", "."), true, loader);
                for (Method m : type.getDeclaredMethods()) {
                    if (m.getParameterCount() > 0 || m.isSynthetic() || Modifier.isStatic(m.getModifiers()) || Modifier.isPrivate(m.getModifiers())) continue;
                    try {
                        var make = type.getDeclaredConstructor();
                        make.setAccessible(true);
                        m.setAccessible(true);
                        m.invoke(make.newInstance());
                        passed++;
                        System.out.println("  ok     " + type.getSimpleName() + "." + m.getName());
                    } catch (InvocationTargetException e) {
                        failed++;
                        Throwable cause = e.getCause();
                        System.out.println("  FALLA  " + type.getSimpleName() + "." + m.getName() + ": " + cause);
                        for (StackTraceElement at : cause.getStackTrace()) {
                            if (at.getClassName().startsWith(type.getName())) {
                                System.out.println("         " + at.getFileName() + ":" + at.getLineNumber());
                                break;
                            }
                        }
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new IOException(e);
        }
        System.out.println(passed + " bien, " + failed + " con fallas");
        if (failed > 0) throw new Stop("");
    }

    // ---- teléfonos ----

    private static Path prepare(Project p, String platform) throws IOException, Project.CompileError {
        Path classes = check(p), dir = p.dir.resolve(platform);
        boolean android = platform.equals("android");
        String id = p.settings.getProperty("id", "com.ejemplo.app");
        if (!id.matches("[a-zA-Z]\\w*(\\.[a-zA-Z]\\w*)+")) throw new Stop("El \"id\" de roboj.properties debe parecerse a com.miempresa.miapp");
        String slug = p.name().replaceAll("[^A-Za-z0-9]+", "");
        PhoneBuild.copyResources("roboj/templates/" + platform, dir, (name, bytes) -> {
            // Lo que ya existe es tuyo: puedes cambiar permisos, íconos y versiones sin perderlo.
            if (Files.exists(dir.resolve(name))) return null;
            if (name.endsWith(".jar")) return bytes;
            String text = new String(bytes, StandardCharsets.UTF_8);
            boolean properties = name.endsWith(".properties"), xml = name.endsWith(".xml");
            String shown = xml ? xml(p.name()) : properties ? escape(p.name()) : p.name();
            return text.replace("@NAME@", shown).replace("@ID@", id).replace("@SLUG@", slug.isEmpty() ? "App" : slug).replace("@EXEC@", slug.isEmpty() ? "App" : slug)
                    .replace("@VERSION@", p.settings.getProperty("version", "1.0")).replace("@MAIN@", p.mainClass()).getBytes(StandardCharsets.UTF_8);
        });
        declarePermissions(p, classes, dir, android);
        icon(p, dir, android);
        dir.resolve("gradlew").toFile().setExecutable(true);
        PhoneBuild.jar(classes, dir.resolve(android ? "app/libs/app.jar" : "libs/app.jar"));
        Path assets = dir.resolve(android ? "app/src/main/assets" : "resources");
        Project.delete(assets);
        Files.createDirectories(assets);
        PhoneBuild.copyResources("roboj/fonts", android ? assets.resolve("roboj") : assets, (name, bytes) -> bytes);
        if (Files.exists(p.resources())) {
            try (Stream<Path> s = Files.walk(p.resources())) {
                for (Path f : s.filter(Files::isRegularFile).toList()) {
                    Path to = assets.resolve(p.resources().relativize(f).toString());
                    Files.createDirectories(to.getParent());
                    Files.copy(f, to, StandardCopyOption.REPLACE_EXISTING);
                }
            }
        }
        return dir;
    }

    private static final String FROM = "<!-- roboj:permisos -->", TO = "<!-- /roboj:permisos -->";

    /** Reescribe el bloque marcado del manifiesto; el resto del archivo no se toca. */
    private static void declarePermissions(Project p, Path classes, Path dir, boolean android) throws IOException {
        Path file = dir.resolve(android ? "app/src/main/AndroidManifest.xml" : "Info.plist.xml");
        String text = Files.readString(file);
        int from = text.indexOf(FROM), to = text.indexOf(TO);
        Set<Permission> used = Permission.usedBy(classes);
        if (from < 0 || to < from) {
            if (!used.isEmpty()) System.out.println("Aviso: " + file.getFileName() + " no tiene el bloque " + FROM + "; declara tú los permisos.");
            return;
        }
        String indent = text.substring(text.lastIndexOf('\n', from) + 1, from);
        StringBuilder b = new StringBuilder(FROM).append('\n');
        for (Permission x : used) {
            if (android) {
                for (String name : x.android) b.append(indent).append("<uses-permission android:name=\"android.permission.").append(name).append("\" />\n");
            } else if (x.ios != null) {
                String reason = p.settings.getProperty(x.key);
                if (reason == null) {
                    reason = x.defaultReason(p.name());
                    System.out.println("Sugerencia: Apple revisa el motivo de cada permiso. Escríbelo en roboj.properties: " + x.key + "=...");
                }
                b.append(indent).append("<key>").append(x.ios).append("</key>\n").append(indent).append("<string>").append(xml(reason)).append("</string>\n");
            }
        }
        Files.writeString(file, text.substring(0, from) + b + indent + text.substring(to));
        if (!used.isEmpty()) System.out.println("Permisos detectados: " + used.stream().map(x -> x.key).collect(java.util.stream.Collectors.joining(", ")));
    }

    /** {@code res/icon.png}, cuadrado y de 1024 de lado, es el icono en ambas plataformas. */
    private static void icon(Project p, Path dir, boolean android) throws IOException {
        Path own = p.resources().resolve("icon.png");
        BufferedImage source;
        try (InputStream in = Files.exists(own) ? Files.newInputStream(own) : Main.class.getResourceAsStream("/roboj/icon.png")) {
            source = ImageIO.read(in);
        }
        if (source == null) throw new Stop("No pude leer res/icon.png");
        Path target = dir.resolve(android ? "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" : "resources/Images.xcassets/AppIcon.appiconset/icon.png");
        Files.createDirectories(target.getParent());
        int side = android ? 192 : 1024;
        // Sin transparencia: Apple la rechaza en los iconos.
        BufferedImage out = new BufferedImage(side, side, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, side, side);
        g.drawImage(source.getScaledInstance(side, side, Image.SCALE_SMOOTH), 0, 0, null);
        g.dispose();
        ImageIO.write(out, "png", target.toFile());
        if (!android) {
            Files.writeString(target.resolveSibling("Contents.json"), """
                    {
                      "images": [{ "idiom": "universal", "platform": "ios", "size": "1024x1024", "filename": "icon.png" }],
                      "info": { "author": "xcode", "version": 1 }
                    }
                    """);
        }
    }

    private static String xml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;");
    }

    private static String escape(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) b.append(c < 127 ? String.valueOf(c) : String.format("\\u%04x", (int) c));
        return b.toString();
    }

    private static boolean windows() {
        return System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
    }

    private static void launch(Project p, String platform, Path dir) throws IOException, InterruptedException {
        if (platform.equals("ios")) {
            if (!System.getProperty("os.name").startsWith("Mac")) throw new Stop("Compilar para iOS necesita una Mac con Xcode. El proyecto quedó listo en " + dir + "; también puedes compilarlo en GitHub Actions.");
            gradle(dir, "launchIPhoneSimulator");
            return;
        }
        Path sdk = androidSdk();
        if (sdk == null) throw new Stop("No encuentro el SDK de Android. Instala Android Studio o define ANDROID_HOME. El proyecto quedó listo en " + dir);
        if (!Files.exists(dir.resolve("local.properties"))) Files.writeString(dir.resolve("local.properties"), "sdk.dir=" + sdk.toString().replace("\\", "\\\\").replace(":", "\\:") + "\n");
        gradle(dir, "installDebug");
        String adb = sdk.resolve("platform-tools").resolve(windows() ? "adb.exe" : "adb").toString();
        execute(dir, List.of(adb, "shell", "am", "start", "-n", p.settings.getProperty("id") + "/roboj.android.MainActivity"));
    }

    private static Path androidSdk() {
        String home = System.getProperty("user.home");
        List<String> options = new ArrayList<>(Arrays.asList(System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"),
                home + "/Library/Android/sdk", home + "/Android/Sdk", home + "/AppData/Local/Android/Sdk"));
        for (String o : options) if (o != null && Files.isDirectory(Path.of(o))) return Path.of(o);
        return null;
    }

    private static void gradle(Path dir, String task) throws IOException, InterruptedException {
        execute(dir, windows() ? List.of("cmd", "/c", "gradlew.bat", task) : List.of("./gradlew", task));
    }

    private static void execute(Path dir, List<String> command) throws IOException, InterruptedException {
        ProcessBuilder b = new ProcessBuilder(command).directory(dir.toFile()).inheritIO();
        b.environment().put("JAVA_HOME", System.getProperty("java.home"));
        if (b.start().waitFor() != 0) throw new Stop("Falló: " + String.join(" ", command));
    }

    // ---- create ----

    private static void create(String[] args) throws IOException {
        if (args.length < 2) throw new Stop("Falta el nombre: roboj create mi-app");
        Path dir = Path.of(args[1]).toAbsolutePath().normalize();
        if (Files.exists(dir)) throw new Stop("Ya existe " + dir);
        if (!Files.isRegularFile(PhoneBuild.home())) throw new Stop("\"create\" necesita correr desde roboj.jar");
        String name = dir.getFileName().toString();
        PhoneBuild.copyResources("roboj/templates/app", dir, (file, bytes) -> file.endsWith(".jar") ? bytes
                : new String(bytes, StandardCharsets.UTF_8).replace("@NAME@", name).replace("@SLUG@", name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "")).getBytes(StandardCharsets.UTF_8));
        Files.createDirectories(dir.resolve("lib"));
        Files.copy(PhoneBuild.home(), dir.resolve("lib/roboj.jar"));
        Files.move(dir.resolve("gitignore"), dir.resolve(".gitignore"));
        dir.resolve("roboj").toFile().setExecutable(true);
        System.out.println("App creada en " + dir + "\n\n  cd " + args[1] + "\n  " + (windows() ? "roboj dev" : "./roboj dev"));
    }
}
