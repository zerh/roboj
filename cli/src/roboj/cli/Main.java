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
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import javax.lang.model.SourceVersion;
import roboj.desktop.Project;
import roboj.desktop.Simulator;
import roboj.lower.AndroidPermission;
import roboj.lower.AppCode;
import roboj.ui.LookCheck;
import roboj.lower.Permission;
import roboj.lower.PhoneBuild;
import roboj.lower.Plugin;
import roboj.lower.Reason;

/** The {@code roboj} command. */
public final class Main {
    private Main() {}

    static final class Stop extends RuntimeException {
        private static final long serialVersionUID = 1;

        Stop(String message) {
            super(message);
        }
    }

    private static final String HELP = """
            RoboJ: iOS and Android apps in Java, up to 25

              roboj create <folder>           create a new app
              roboj create plugin <folder>    create a plugin, with an app to try it
              roboj dev [folder]              open the simulator and reload on save
              roboj check [folder]            find errors and APIs that phones do not have
              roboj test [folder]             run the tests in test/
              roboj add <library> [folder]    download a library to lib/, with what it needs:
                                              group:name, or group:name:version
              roboj add <plugin> [folder]     the same with a plugin: its folder or its .jar
              roboj remove <library> [folder] take it out, with what came with it
              roboj run android [folder]      install the app on a phone or emulator
              roboj run iphone [folder]       install the app on your iPhone (Mac only)
              roboj run ios [folder]          open the app in the iPhone simulator (Mac only)
              roboj pack [folder]             make the .jar of a plugin, to share it
              roboj prepare android|ios       only generate the project, without building it
              roboj update                    get the latest RoboJ
              roboj version                   show the version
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
            case "create" -> {
                if (args.length > 2 && args[1].equals("plugin")) createPlugin(args[2]);
                else create(args);
            }
            case "pack" -> pack(Path.of(args.length > 1 ? args[1] : "."));
            case "check" -> check(project(args, 1));
            case "test" -> test(project(args, 1));
            case "add", "remove" -> libraries(command, args);
            case "prepare", "run" -> {
                String platform = args.length > 1 ? args[1] : "";
                boolean iphone = command.equals("run") && platform.equals("iphone");
                if (!iphone && !platform.equals("android") && !platform.equals("ios")) {
                    throw new Stop("Tell me the platform: " + (command.equals("run") ? "roboj run android, roboj run iphone, or roboj run ios for the simulator" : "roboj prepare android, or roboj prepare ios"));
                }
                Project p = project(args, 2);
                Path dir = prepare(p, iphone ? "ios" : platform);
                if (iphone) runIPhone(p, dir);
                else if (command.equals("run")) launch(p, platform, dir);
                else System.out.println("Project ready in " + dir);
            }
            case "version", "--version", "-v" -> System.out.println("RoboJ " + Main.class.getPackage().getImplementationVersion());
            case "update" -> throw new Stop("This copy of RoboJ belongs to the project. Install RoboJ to update it: https://zerh.github.io/roboj/");
            case "help", "--help", "-h" -> System.out.print(HELP);
            default -> throw new Stop("Unknown command \"" + command + "\".\n\n" + HELP);
        }
    }

    private static Project project(String[] args, int index) throws IOException {
        Path dir = app(Path.of(args.length > index ? args[index] : "."));
        if (Boolean.getBoolean("roboj.installed")) renew(dir.resolve("lib/roboj.jar"));
        Project p = new Project(dir);
        p.follow(libraries(p));
        return p;
    }

    /** A plugin is tried with the app of its example. */
    private static Path app(Path dir) {
        return Files.exists(dir.resolve(Plugin.FILE)) && !Files.exists(dir.resolve("roboj.properties")) ? dir.resolve("example") : dir;
    }

    private static Libraries libraries(Project p) throws IOException {
        return new Libraries(p.dir.resolve("lib"), new GradleResolver(p.dir.resolve("build/libraries")), new Locals(p.dir, p.dir.resolve("build/plugins")));
    }

    /** The copy that the project has is what its editor reads, so it cannot stay behind the RoboJ that builds it. */
    private static void renew(Path copy) {
        String mine = Main.class.getPackage().getImplementationVersion();
        try {
            if (mine == null || !Files.isRegularFile(copy) || !older(versionOf(copy), mine)) return;
            Path next = copy.resolveSibling("roboj.jar.new");
            Files.copy(PhoneBuild.home(), next, StandardCopyOption.REPLACE_EXISTING);
            Files.move(next, copy, StandardCopyOption.REPLACE_EXISTING);
            System.out.println("lib/roboj.jar is now RoboJ " + mine + ", for your editor.");
        } catch (IOException e) {
            // The app is built without it, so this does not stop anything.
            System.out.println("Tip: lib/roboj.jar could not be updated (" + e.getMessage() + ")");
        }
    }

    /** Null if it does not say. */
    private static String versionOf(Path jar) throws IOException {
        try (JarFile file = new JarFile(jar.toFile())) {
            return file.getManifest() == null ? null : file.getManifest().getMainAttributes().getValue("Implementation-Version");
        }
    }

    static boolean older(String version, String than) {
        if (version == null || !version.matches("\\d+\\.\\d+\\.\\d+") || !than.matches("\\d+\\.\\d+\\.\\d+")) return false;
        int[] a = Arrays.stream(version.split("\\.")).mapToInt(Integer::parseInt).toArray(), b = Arrays.stream(than.split("\\.")).mapToInt(Integer::parseInt).toArray();
        return Arrays.compare(a, b) < 0;
    }

    // ---- check ----

    /** The app does not start with a mistake in its styles, and the tests do not read them. */
    private static void styles(Project project) throws IOException {
        String wrong = LookCheck.styles(project.css());
        if (wrong != null) throw new Stop(wrong);
    }

    private static AppCode check(Project project) throws IOException, Project.CompileError {
        styles(project);
        AppCode app = project.code(project.compile());
        Set<String> warnings = PhoneBuild.warnings(app);
        warnings.forEach(System.out::println);
        if (!warnings.isEmpty()) throw new Stop("\n" + warnings.size() + " problem(s) for phones.");
        // The app works without them, so they do not stop anything.
        for (String t : LookCheck.drawings(project.resources())) System.out.println("Tip: " + t);
        for (String t : TextFiles.problems(project.resources())) System.out.println("Tip: " + t);
        for (String t : PhoneBuild.libraryWarnings(app)) System.out.println("Tip: " + t);
        System.out.println("All good: the app only uses what exists on Android and iOS.");
        return app;
    }

    // ---- test ----

    /** Every method without parameters in a {@code *Test} class is a test, run on a new object. */
    private static void test(Project p) throws IOException, Project.CompileError {
        styles(p);
        Path app = p.compile(), out = p.compileTests(app);
        int passed = 0, failed = 0;
        // Where AppTester looks for responses.http.
        System.setProperty("roboj.project", p.dir.toString());
        List<URL> where = new ArrayList<>(List.of(out.toUri().toURL(), app.toUri().toURL(), p.resources().toUri().toURL()));
        for (Path library : p.libraries()) where.add(library.toUri().toURL());
        try (URLClassLoader loader = new URLClassLoader(where.toArray(URL[]::new), Main.class.getClassLoader())) {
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
                        // What a test did with one does not reach the next.
                        p.offerPlugins(Plugin.Place.TEST, loader);
                        var make = type.getDeclaredConstructor();
                        make.setAccessible(true);
                        m.setAccessible(true);
                        m.invoke(make.newInstance());
                        passed++;
                        System.out.println("  ok     " + type.getSimpleName() + "." + m.getName());
                    } catch (InvocationTargetException e) {
                        failed++;
                        Throwable cause = e.getCause();
                        System.out.println("  FAILED " + type.getSimpleName() + "." + m.getName() + ": " + cause);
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
        System.out.println(passed + " passed, " + failed + " failed");
        if (failed > 0) throw new Stop("");
    }

    // ---- libraries ----

    private static void libraries(String command, String[] args) throws IOException, InterruptedException {
        List<String> names = new ArrayList<>(Arrays.asList(args).subList(1, args.length));
        // The last one can be the folder of the app.
        Path dir = Path.of(".");
        if (!names.isEmpty() && !Library.looksLike(names.getLast()) && Files.exists(app(Path.of(names.getLast())).resolve("roboj.properties")) && (names.size() > 1 || !Files.exists(Path.of(names.getLast(), Plugin.FILE)))) dir = Path.of(names.removeLast());
        Project p = new Project(app(dir));
        Libraries libraries = libraries(p);
        List<String> said;
        if (command.equals("add")) {
            said = libraries.add(names);
        } else {
            if (names.size() != 1) throw new Stop("Tell me the library, such as roboj remove gson");
            said = libraries.remove(names.getFirst());
        }
        said.forEach(System.out::println);
    }

    // ---- phones ----

    private static Path prepare(Project p, String platform) throws IOException, Project.CompileError {
        AppCode app = check(p);
        Path dir = p.dir.resolve(platform);
        boolean android = platform.equals("android");
        String id = p.settings.getProperty("id", "com.example.app");
        if (!id.matches("[a-zA-Z]\\w*(\\.[a-zA-Z]\\w*)+")) throw new Stop("The \"id\" in roboj.properties must look like com.mycompany.myapp");
        String slug = p.name().replaceAll("[^A-Za-z0-9]+", "");
        PhonePlugins plugins = new PhonePlugins(app, p.settings, android ? Plugin.Place.ANDROID : Plugin.Place.IOS);
        PhoneBuild.copyResources("roboj/templates/" + platform, dir, (name, bytes) -> {
            // What already exists is yours: you can change permissions, icons and versions without losing them.
            if (Files.exists(dir.resolve(name)) && !name.contains("java/roboj/")) return null;
            if (name.endsWith(".jar")) return bytes;
            String text = new String(bytes, StandardCharsets.UTF_8);
            boolean properties = name.endsWith(".properties"), xml = name.endsWith(".xml");
            String shown = xml ? xml(p.name()) : properties ? escape(p.name()) : p.name();
            String filled = text.replace("@NAME@", shown).replace("@ID@", id).replace("@SLUG@", slug.isEmpty() ? "App" : slug).replace("@EXEC@", slug.isEmpty() ? "App" : slug)
                    .replace("@VERSION@", p.settings.getProperty("version", "1.0")).replace("@MAIN@", p.mainClass()).replace("@PLUGINS@", plugins.code());
            if (name.contains("java/roboj/")) keep(dir, name, filled);
            return filled.getBytes(StandardCharsets.UTF_8);
        });
        Files.writeString(dir.resolve(WRITTEN), WROTE.toString());
        WROTE.setLength(0);
        plugins.write(android ? dir.resolve("app") : dir);
        declareLinks(new AppLinks(p.settings), dir, android);
        declarePermissions(p, app, plugins, dir, android);
        dir.resolve("gradlew").toFile().setExecutable(true);
        PhoneBuild.jar(app, dir.resolve(android ? "app/libs/app.jar" : "libs/app.jar"));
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
        AppTexts texts = new AppTexts(p.name(), p.settings, Reason.together(Stream.concat(Stream.of(Permission.values()).map(Permission::reason), plugins.permissions().stream()).toList()));
        if (android) {
            texts.writeAndroid(dir.resolve("app/src/main/res"));
            // Projects from before 0.8 have the name written in the manifest.
            if (texts.translatesName() && !Files.readString(dir.resolve("app/src/main/AndroidManifest.xml")).contains("@string/app_name")) {
                System.out.println("Tip: to translate the app's name, write android:label=\"@string/app_name\" in android/app/src/main/AndroidManifest.xml");
            }
        } else {
            texts.writeIos(assets);
            // The Java of the iPhone only has the dates and numbers of English. It takes the others from here.
            PhoneBuild.copyResources("roboj/templates/languages", assets, (name, bytes) -> bytes);
        }
        icon(p, dir, android); // Last: on iOS it lives inside the resources, which were just rewritten.
        return dir;
    }

    /** Which files RoboJ wrote and what they said, to know whether someone changed them. */
    private static final String WRITTEN = ".roboj";
    private static final StringBuilder WROTE = new StringBuilder();

    /**
     * The code that connects RoboJ with the phone has to be the one of this version, so it is written
     * again. If someone had changed it, theirs is left next to it.
     */
    private static void keep(Path dir, String name, String next) {
        try {
            keepOld(dir, name, next);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private static void keepOld(Path dir, String name, String next) throws IOException {
        String mark = name + " " + Integer.toHexString(next.hashCode()) + "\n";
        WROTE.append(mark);
        Path file = dir.resolve(name);
        if (!Files.exists(file)) return;
        String now = Files.readString(file);
        if (now.equals(next)) return;
        String before = Files.exists(dir.resolve(WRITTEN)) ? Files.readString(dir.resolve(WRITTEN)) : "";
        if (before.contains(name + " " + Integer.toHexString(now.hashCode()) + "\n")) return;
        Files.writeString(file.resolveSibling(file.getFileName() + ".old"), now);
        System.out.println("Updated " + name + ". What it said before is in " + file.getFileName() + ".old");
    }

    /** On iOS they go with the permissions, in {@link #declarePermissions}. */
    private static void declareLinks(AppLinks links, Path dir, boolean android) throws IOException {
        if (!android) return;
        Path manifest = dir.resolve("app/src/main/AndroidManifest.xml");
        Files.writeString(manifest, links.inManifest(Files.readString(manifest)));
    }

    private static final String FROM = "<!-- roboj:permissions -->", TO = "<!-- /roboj:permissions -->";

    /** Rewrites the marked block of the manifest; the rest of the file is left alone. */
    private static void declarePermissions(Project p, AppCode app, PhonePlugins plugins, Path dir, boolean android) throws IOException {
        Path file = dir.resolve(android ? "app/src/main/AndroidManifest.xml" : "Info.plist.xml");
        String text = Files.readString(file);
        int from = text.indexOf(FROM), to = text.indexOf(TO);
        Set<Permission> services = Permission.usedBy(app);
        List<Reason> used = Reason.together(Stream.concat(services.stream().map(Permission::reason), plugins.permissions().stream()).toList());
        if (from < 0 || to < from) {
            if (!used.isEmpty() || !android && !new AppLinks(p.settings).isEmpty()) System.out.println("Warning: " + file.getFileName() + " does not have the block " + FROM + "; declare the permissions and links yourself.");
            return;
        }
        String indent = text.substring(text.lastIndexOf('\n', from) + 1, from);
        StringBuilder b = new StringBuilder(FROM).append('\n');
        if (android) for (AndroidPermission x : AndroidPermission.of(used)) b.append(indent).append(x.line()).append('\n');
        for (Reason x : used) {
            if (!android && x.ios() != null) {
                String reason = p.settings.getProperty(x.key());
                if (reason == null) {
                    reason = x.text(p.name());
                    System.out.println("Tip: Apple reviews the reason for each permission. Write it in roboj.properties: " + x.key() + "=...");
                }
                b.append(indent).append("<key>").append(x.ios()).append("</key>\n").append(indent).append("<string>").append(xml(reason)).append("</string>\n");
            }
        }
        if (!android) {
            if (services.contains(Permission.PLAYBACK)) b.append(indent).append("<key>UIBackgroundModes</key>\n").append(indent).append("<array><string>audio</string></array>\n");
            AppLinks links = new AppLinks(p.settings);
            if (text.substring(0, from).contains("CFBundleURLTypes") || text.substring(to).contains("CFBundleURLTypes")) {
                if (!links.isEmpty()) System.out.println("Warning: Info.plist.xml already has CFBundleURLTypes; add the links there yourself.");
            } else {
                b.append(links.inPlist(xml(p.settings.getProperty("id", "com.example.app")), indent));
            }
            plugins.plist().forEach((key, value) -> b.append(indent).append("<key>").append(xml(key)).append("</key>\n").append(indent)
                    .append(value.equals("true") || value.equals("false") ? "<" + value + "/>" : "<string>" + xml(value) + "</string>").append('\n'));
        }
        if (android && services.contains(Permission.PLAYBACK) && !text.contains("roboj.android.PlayerService")) {
            System.out.println("Tip: this project is from before 0.9. For the sound to go on outside of the app, copy the two <service> of a new project into AndroidManifest.xml.");
        }
        Files.writeString(file, text.substring(0, from) + b + indent + text.substring(to));
        if (!used.isEmpty()) System.out.println("Permissions found: " + used.stream().map(Reason::key).collect(java.util.stream.Collectors.joining(", ")));
    }

    /** {@code res/icon.png}, square and 1024 wide, is the icon on both platforms. */
    private static void icon(Project p, Path dir, boolean android) throws IOException {
        Path own = p.resources().resolve("icon.png");
        BufferedImage source;
        try (InputStream in = Files.exists(own) ? Files.newInputStream(own) : Main.class.getResourceAsStream("/roboj/icon.png")) {
            source = ImageIO.read(in);
        }
        if (source == null) throw new Stop("Could not read res/icon.png");
        Path target = dir.resolve(android ? "app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" : "resources/Images.xcassets/AppIcon.appiconset/icon.png");
        Files.createDirectories(target.getParent());
        int side = android ? 192 : 1024;
        // No transparency: Apple rejects it in icons.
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
            needsMac(dir);
            new SimulatorRunner(Shell.REAL).run(dir);
            return;
        }
        Path sdk = androidSdk();
        if (sdk == null) throw new Stop("Android SDK not found. Install Android Studio or set ANDROID_HOME. The project is ready in " + dir);
        if (!Files.exists(dir.resolve("local.properties"))) Files.writeString(dir.resolve("local.properties"), "sdk.dir=" + sdk.toString().replace("\\", "\\\\").replace(":", "\\:") + "\n");
        String adb = sdk.resolve("platform-tools").resolve(windows() ? "adb.exe" : "adb").toString();
        AndroidPhone phone = AndroidPhone.choose(AndroidPhone.read(Shell.REAL.ask(adb, "devices").text()));
        // Gradle and adb both read it. Without it they fail, or install it in all of them, when there are several.
        Map<String, String> only = Map.of("ANDROID_SERIAL", phone.serial());
        execute(dir, gradleCommand("installDebug"), only);
        execute(dir, List.of(adb, "shell", "am", "start", "-a", "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", "-n", p.settings.getProperty("id") + "/roboj.android.MainActivity"), only);
    }

    private static void runIPhone(Project p, Path dir) throws IOException, InterruptedException {
        needsMac(dir);
        new IPhoneRunner(Shell.REAL, new AppleSigning(Shell.REAL, p.dir.resolve("build/signing"))).run(dir, p.settings.getProperty(AppleSigning.KEY));
    }

    private static void needsMac(Path dir) {
        if (!System.getProperty("os.name").startsWith("Mac")) throw new Stop("Building for iOS needs a Mac with Xcode. The project is ready in " + dir + "; you can also build it on GitHub Actions.");
    }

    private static Path androidSdk() {
        String home = System.getProperty("user.home");
        List<String> options = new ArrayList<>(Arrays.asList(System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"),
                home + "/Library/Android/sdk", home + "/Android/Sdk", home + "/AppData/Local/Android/Sdk"));
        for (String o : options) if (o != null && Files.isDirectory(Path.of(o))) return Path.of(o);
        return null;
    }

    static List<String> gradleCommand(String... arguments) {
        List<String> out = new ArrayList<>(windows() ? List.of("cmd", "/c", "gradlew.bat") : List.of("./gradlew"));
        out.addAll(List.of(arguments));
        return out;
    }

    private static void execute(Path dir, List<String> command, Map<String, String> environment) throws IOException, InterruptedException {
        ProcessBuilder b = new ProcessBuilder(command).directory(dir.toFile()).inheritIO();
        b.environment().put("JAVA_HOME", System.getProperty("java.home"));
        b.environment().putAll(environment);
        if (b.start().waitFor() != 0) throw new Stop("Failed: " + String.join(" ", command));
    }

    // ---- create ----

    /** The files of a new project, with its name in them. */
    private static Path create(String template, String folder, UnaryOperator<String> fill) throws IOException {
        Path dir = Path.of(folder).toAbsolutePath().normalize();
        if (Files.exists(dir)) throw new Stop("Already exists: " + dir);
        if (!Files.isRegularFile(PhoneBuild.home())) throw new Stop("\"create\" must run from roboj.jar");
        PhoneBuild.copyResources("roboj/templates/" + template, dir, (file, bytes) -> file.endsWith(".jar") ? bytes : fill.apply(new String(bytes, StandardCharsets.UTF_8)).getBytes(StandardCharsets.UTF_8));
        Files.move(dir.resolve("gitignore"), dir.resolve(".gitignore"));
        return dir;
    }

    private static String command() {
        return windows() || Boolean.getBoolean("roboj.installed") ? "roboj" : "./roboj";
    }

    private static void createPlugin(String folder) throws IOException, InterruptedException {
        String name = Path.of(folder).toAbsolutePath().normalize().getFileName().toString().toLowerCase(Locale.ROOT);
        if (!name.matches("[a-z][a-z0-9]*(-[a-z0-9]+)*")) throw new Stop("The name of a plugin has lowercase letters, numbers and hyphens, such as card-reader");
        String slug = name.replace("-", "");
        if (SourceVersion.isKeyword(slug)) throw new Stop("\"" + slug + "\" is a word of Java. Choose another name.");
        String type = Stream.of(name.split("-")).map(w -> w.substring(0, 1).toUpperCase(Locale.ROOT) + w.substring(1)).collect(Collectors.joining());
        Path dir = create("plugin", folder, text -> text.replace("@NAME@", name).replace("@SLUG@", slug).replace("@TYPE@", type));
        for (String part : List.of("src", "android", "ios")) {
            Path from = dir.resolve(part).resolve("slug");
            try (Stream<Path> s = Files.list(from)) {
                for (Path p : s.toList()) Files.move(p, p.resolveSibling(p.getFileName().toString().replace("Type", type)));
            }
            Files.move(from, from.resolveSibling(slug));
        }
        Path app = dir.resolve("example");
        Files.createDirectories(app.resolve("lib"));
        Files.copy(PhoneBuild.home(), app.resolve("lib/roboj.jar"));
        libraries(new Project(app)).add(List.of(dir.toString()));
        System.out.println("Plugin created in " + dir + "\n\n  cd " + folder + "\n  roboj dev      its example, in the simulator\n  roboj test     the tests of the example");
    }

    /** The .jar of a plugin has everything, and any app can add it. */
    private static void pack(Path folder) throws IOException {
        Path dir = folder.toAbsolutePath().normalize();
        if (!Files.exists(dir.resolve(Plugin.FILE))) throw new Stop(dir + " is not the folder of a plugin: it does not have " + Plugin.FILE);
        Project example = Files.exists(dir.resolve("example/roboj.properties")) ? new Project(dir.resolve("example")) : null;
        Path work = dir.resolve("build");
        Files.createDirectories(work);
        Path jar = new PluginFolder(".", dir, work).jar(example == null ? List.of() : example.libraries());
        System.out.println(jar + "\n\nAn app adds it with: roboj add " + jar);
    }

    private static void create(String[] args) throws IOException {
        if (args.length < 2) throw new Stop("Missing the name: roboj create my-app");
        String name = Path.of(args[1]).toAbsolutePath().normalize().getFileName().toString();
        Path dir = create("app", args[1], text -> text.replace("@NAME@", name).replace("@SLUG@", name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "")));
        Files.createDirectories(dir.resolve("lib"));
        Files.copy(PhoneBuild.home(), dir.resolve("lib/roboj.jar"));
        dir.resolve("roboj").toFile().setExecutable(true);
        System.out.println("App created in " + dir + "\n\n  cd " + args[1] + "\n  " + command() + " dev");
    }
}
