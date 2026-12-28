package roboj.cli;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;
import roboj.desktop.Project;
import roboj.lower.PhoneBuild;
import roboj.lower.Plugin;
import roboj.lower.Plugin.Place;
import roboj.lower.AndroidPermission;
import roboj.lower.Permission;
import roboj.lower.Reason;
import roboj.plugin.Plugins;

/** Plugins: from the folder of who writes one to the project of each phone. */
public final class PluginTests {
    /** An app that uses nothing. */
    private static final String EMPTY = "package app; public class Main extends roboj.ui.App { public roboj.ui.Page start() { return null; } }";

    private PluginTests() {}

    private static void eq(Object actual, Object expected) {
        if (!actual.equals(expected)) throw new AssertionError("expected " + expected + " but got " + actual);
    }

    private static void has(String text, String part) {
        if (!text.contains(part)) throw new AssertionError("\"" + part + "\" is not in:\n" + text);
    }

    private static String fails(java.util.concurrent.Callable<?> what) throws Exception {
        try {
            return "no error: " + what.call();
        } catch (IOException | IllegalStateException e) {
            return e.getMessage();
        }
    }

    private static Path write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text);
    }

    /** An app with a plugin next to it, both on disk. */
    private static final class Example {
        final Path home = Files.createTempDirectory("roboj"), app = home.resolve("app"), plugin = home.resolve("torch");

        Example() throws IOException {
            write(app.resolve("roboj.properties"), "name=App\nid=com.example.app\nmain=app.Main\n");
            write(app.resolve("src/app/Main.java"), """
                    package app;
                    public class Main extends roboj.ui.App {
                        public roboj.ui.Page start() { roboj.plugin.Plugins.get(torch.Torch.class).on(); return null; }
                    }""");
            write(plugin.resolve("roboj-plugin.properties"), """
                    name=torch
                    contract=torch.Torch
                    android=torch.AndroidTorch
                    simulator=torch.Drawn
                    android.dependencies=androidx.core:core:1.13.0
                    permission.light.android=FLASHLIGHT, com.maker.LIGHT
                    permission.light.ios=NSLightUsageDescription
                    permission.light.purpose=see in the dark
                    ios.plist.LightAlways=true
                    ios.plist.LightName=Bright & clear
                    """);
            write(plugin.resolve("src/torch/Torch.java"), "package torch; public interface Torch { String on(); }");
            write(plugin.resolve("src/torch/Drawn.java"), "package torch; class Drawn implements Torch { public String on() { return \"drawn\"; } }");
            write(plugin.resolve("android/torch/AndroidTorch.java"), "package torch; public class AndroidTorch {}");
        }

        Libraries libraries() throws IOException {
            return new Libraries(app.resolve("lib"), wanted -> {
                throw new IOException("Maven was asked for " + wanted);
            }, new Locals(app, app.resolve("build/plugins")));
        }

        String list() throws IOException {
            return Files.readString(app.resolve("lib/libraries.txt"));
        }

        Project project() throws IOException {
            return new Project(app);
        }

        /** Which of these files go on the phone, as ones and zeros. */
        String inside(String... files) throws Exception {
            Project p = project();
            Path jar = home.resolve("app.jar");
            PhoneBuild.jar(p.code(p.compile()), jar);
            try (var fs = java.nio.file.FileSystems.newFileSystem(jar)) {
                StringBuilder found = new StringBuilder();
                for (String f : files) found.append(Files.exists(fs.getPath(f)) ? 1 : 0);
                return found.toString();
            }
        }

        PhonePlugins on(Place phone) throws Exception {
            Project p = project();
            return new PhonePlugins(p.code(p.compile()), p.settings, phone);
        }
    }

    public static void all(LibraryTests.Runner on) {
        on.test("plugin: a folder is compiled, added, remembered from the app and renewed", () -> {
            Example x = new Example();
            has(String.join("\n", x.libraries().add(List.of(x.plugin.toString()))), "+ torch.jar");
            has(x.list(), "\n../torch\n");
            eq(x.libraries().renew(), List.of());
            write(x.plugin.resolve("src/torch/Drawn.java"), "package torch; class Drawn implements Torch { public String on() { return \"new\"; } }");
            eq(x.libraries().renew(), List.of("lib/: torch is up to date."));
            write(x.plugin.resolve("src/torch/Drawn.java"), "package torch; class Drawn implements Torch {}");
            has(fails(x.libraries()::renew), "The plugin torch does not compile:");
            // Another computer, where the folder is not.
            Files.move(x.plugin, x.home.resolve("away"));
            eq(x.libraries().renew(), List.of("Tip: ../torch is not in this computer. The app uses the copy in lib/."));
            has(String.join("\n", x.libraries().remove("torch")), "- torch.jar");
            eq(Files.exists(x.app.resolve("lib/libraries.txt")), false);
        });
        on.test("plugin: a .jar goes by its path", () -> {
            Example x = new Example();
            x.libraries().add(List.of(x.plugin.toString()));
            Path jar = Files.copy(x.app.resolve("lib/torch.jar"), x.home.resolve("mine.jar"));
            x.libraries().remove("torch");
            x.libraries().add(List.of(jar.toString()));
            eq(Files.exists(x.app.resolve("lib/mine.jar")) + " " + Files.exists(x.app.resolve("lib/torch.jar")), "true false");
            has(x.list(), "\n../mine.jar\n");
            has(fails(() -> x.libraries().add(List.of(x.app.toString()))), "is not the folder of a plugin");
        });
        on.test("part of RoboJ: it goes on the phone only if the app uses it, with nothing to add", () -> {
            Example x = new Example();
            write(x.app.resolve("src/app/Main.java"), EMPTY);
            eq(x.on(Place.ANDROID).code(), "// None.");
            eq(x.inside("roboj/web/WebView.class", "roboj/camera/CameraView.class"), "00");
            write(x.app.resolve("src/app/Scan.java"), "package app; class Scan { Object o = new roboj.camera.CameraView(); }");
            PhonePlugins android = x.on(Place.ANDROID), ios = x.on(Place.IOS);
            eq(android.code(), "roboj.plugin.Plugins.offer(roboj.camera.Lens.class, () -> new roboj.camera.AndroidLens(host));");
            eq(ios.code(), "roboj.plugin.Plugins.offer(roboj.camera.Lens.class, () -> new roboj.camera.IosLens(host));");
            eq(android.permissions().stream().map(r -> r.key() + r.android()).toList(), List.of("camera[android.permission.CAMERA]"));
            Path module = x.app.resolve("android/app");
            android.write(module);
            has(Files.readString(module.resolve("roboj.gradle")), "implementation 'com.google.zxing:core:");
            eq(Files.exists(module.resolve("src/plugins/java/roboj/camera/AndroidLens.java")), true);
            // What is for the tests does not go.
            eq(x.inside("roboj/web/WebView.class", "roboj/camera/CameraView.class", "roboj/camera/Lens.class", "roboj/camera/FakeLens.class", "roboj/camera/FakeLens$Seeing.class"), "01100");
        });
        on.test("part of RoboJ: Bluetooth, with permissions that depend on the version of Android", () -> {
            Example x = new Example();
            write(x.app.resolve("src/app/Main.java"), EMPTY);
            write(x.app.resolve("src/app/Band.java"), "package app; class Band { Object o = roboj.bluetooth.Bluetooth.scan(d -> {}); }");
            PhonePlugins android = x.on(Place.ANDROID);
            List<String> lines = AndroidPermission.of(android.permissions()).stream().map(AndroidPermission::line).toList();
            eq(lines.get(0), "<uses-permission android:name=\"android.permission.BLUETOOTH_SCAN\" android:usesPermissionFlags=\"neverForLocation\" />");
            eq(lines.contains("<uses-permission android:name=\"android.permission.ACCESS_FINE_LOCATION\" android:maxSdkVersion=\"30\" />"), true);
            // An app that also uses the location needs it in all of them.
            List<Reason> both = new ArrayList<>(android.permissions());
            both.add(Permission.LOCATION.reason());
            eq(AndroidPermission.of(both).stream().filter(p -> p.name().endsWith("FINE_LOCATION")).map(AndroidPermission::line).toList(), List.of("<uses-permission android:name=\"android.permission.ACCESS_FINE_LOCATION\" />"));
            eq(x.inside("roboj/bluetooth/Link.class", "roboj/bluetooth/Radio.class", "roboj/bluetooth/FakeRadio.class", "roboj/bluetooth/FakeDevice.class"), "1100");
        });
        on.test("part of RoboJ: a plugin can take its place", () -> {
            Example x = new Example();
            write(x.app.resolve("src/app/Main.java"), EMPTY);
            Path other = x.home.resolve("other");
            write(other.resolve("roboj-plugin.properties"), "name=other\ncontract=roboj.web.Web\nandroid=other.Mine\n");
            write(other.resolve("src/other/Nothing.java"), "package other; class Nothing {}");
            x.libraries().add(List.of(other.toString()));
            eq(x.on(Place.ANDROID).code(), "// None.");
            write(x.app.resolve("src/app/Help.java"), "package app; class Help { Object o = new roboj.web.WebView(\"a.html\"); }");
            has(x.on(Place.ANDROID).code(), "new other.Mine(host)");
            has(x.on(Place.IOS).code(), "new roboj.web.IosWeb(host)");
        });
        on.test("part of RoboJ: an app of 0.15 that had it as a plugin goes on without it", () -> {
            Example x = new Example();
            write(x.app.resolve("src/app/Main.java"), EMPTY);
            write(x.app.resolve("lib/roboj-webview.jar"), "old");
            write(x.app.resolve("lib/libraries.txt"), "# The libraries\nwebview\n\n# The files:\nroboj-webview.jar\n");
            Project p = x.project();
            p.follow(x.libraries());
            p.compile();
            eq(Files.exists(x.app.resolve("lib/roboj-webview.jar")) + " " + Files.exists(x.app.resolve("lib/libraries.txt")), "false false");
            has(fails(() -> x.libraries().add(List.of("webview"))), "WebView is already in RoboJ");
            has(fails(() -> x.libraries().add(List.of("nothing"))), "nothing");
        });
        on.test("plugin: its code, dependencies and permissions reach the phone", () -> {
            Example x = new Example();
            x.libraries().add(List.of(x.plugin.toString()));
            PhonePlugins android = x.on(Place.ANDROID);
            eq(android.code(), "roboj.plugin.Plugins.offer(torch.Torch.class, () -> new torch.AndroidTorch(host));");
            Path module = x.app.resolve("android/app");
            write(module.resolve("build.gradle"), "// mine");
            write(module.resolve("src/plugins/java/old/Old.java"), "");
            android.write(module);
            android.write(module);
            eq(Files.exists(module.resolve("src/plugins/java/torch/AndroidTorch.java")) + " " + Files.exists(module.resolve("src/plugins/java/old")), "true false");
            eq(Files.readString(module.resolve("build.gradle")), "// mine\n\n// What RoboJ and the plugins of the app need.\napply from: 'roboj.gradle'\n");
            has(Files.readString(module.resolve("roboj.gradle")), "implementation 'androidx.core:core:1.13.0'");
            eq(android.permissions().getFirst().android(), List.of("android.permission.FLASHLIGHT", "com.maker.LIGHT"));
            eq(android.permissions().getFirst().text("App"), "App needs it to see in the dark.");
            eq(android.plist(), Map.of("LightAlways", "true", "LightName", "Bright & clear"));
            // Nobody implements it there, so it does not ask for anything either.
            PhonePlugins ios = x.on(Place.IOS);
            eq(ios.code() + ios.permissions(), "// None.[]");
        });
        on.test("plugin: what is only for the simulator does not go to the phone", () -> {
            Example x = new Example();
            x.libraries().add(List.of(x.plugin.toString()));
            eq(x.inside("torch/Torch.class", "torch/Drawn.class", "android/torch/AndroidTorch.java", "roboj-plugin.properties", "roboj/plugin/Plugins.class"), "10001");
        });
        on.test("plugin: while someone writes it, the app is compiled with what it says now", () -> {
            Example x = new Example();
            x.libraries().add(List.of(x.plugin.toString()));
            Project p = x.project();
            Libraries lib = x.libraries();
            p.follow(lib);
            eq(lib.writes(x.app.resolve("lib/torch.jar")) + " " + lib.writes(x.app.resolve("lib/other.jar")), "true false");
            eq(lib.watched().contains(x.plugin.resolve("src")), true);
            write(x.plugin.resolve("src/torch/Torch.java"), "package torch; public interface Torch { String on(); default void off() {} }");
            write(x.app.resolve("src/app/Off.java"), "package app; class Off { Off(torch.Torch t) { t.off(); } }");
            p.compile();
            write(x.plugin.resolve("src/torch/Torch.java"), "package torch; public interface Torch { nothing }");
            try {
                p.compile();
                throw new AssertionError("it compiled");
            } catch (Project.CompileError e) {
                has(e.getMessage().replace('\\', '/'), "The plugin torch does not compile:\n\ntorch/Torch.java:1");
            }
        });
        on.test("plugin: another player for Video, which the app does not mention", () -> {
            Example x = new Example();
            Path player = x.home.resolve("player");
            write(player.resolve("roboj-plugin.properties"), "name=player\ncontract=roboj.platform.Videos\nandroid=player.Mine\n");
            write(player.resolve("src/player/Nothing.java"), "package player; class Nothing {}");
            write(x.app.resolve("src/app/Main.java"), EMPTY);
            x.libraries().add(List.of(player.toString()));
            has(x.on(Place.ANDROID).code(), "offer(roboj.platform.Videos.class, () -> new player.Mine(host));");
        });
        on.test("plugin: one that the app does not use changes nothing", () -> {
            Example x = new Example();
            x.libraries().add(List.of(x.plugin.toString()));
            write(x.app.resolve("src/app/Main.java"), EMPTY);
            eq(x.on(Place.ANDROID).code(), "// None.");
        });
        on.test("plugin: with two for the same, the app chooses", () -> {
            Plugin one = Plugin.of("one", "name=one\ncontract=a.B\nandroid=a.One\nios=a.One", Map.of()), two = Plugin.of("two", "name=two\ncontract=a.B\nandroid=a.Two", Map.of());
            Properties app = new Properties();
            eq(fails(() -> Plugin.choose(List.of(one, two), List.of(), app, Place.ANDROID)), "More than one plugin implements a.B: one, two. Choose in roboj.properties: plugin.a.B=one");
            app.setProperty("plugin.a.B", "two");
            eq(Plugin.choose(List.of(one, two), List.of(), app, Place.ANDROID).get("a.B").name(), "two");
            eq(Plugin.choose(List.of(one, two), List.of(), app, Place.IOS).get("a.B").name(), "one");
            has(fails(() -> Plugin.of("x.jar", "name=x", Map.of())), "does not say \"contract\"");
        });
        on.test("plugin: the simulator and the tests get theirs, made only once", () -> {
            Example x = new Example();
            x.libraries().add(List.of(x.plugin.toString()));
            Project p = x.project();
            Path classes = p.compile();
            try (URLClassLoader loader = new URLClassLoader(new URL[] {classes.toUri().toURL(), p.libraries().getFirst().toUri().toURL()}, PluginTests.class.getClassLoader())) {
                Class<?> contract = loader.loadClass("torch.Torch");
                for (Place place : List.of(Place.SIMULATOR, Place.TEST)) {
                    Plugins.clear();
                    eq(Plugins.has(contract), false);
                    has(fails(() -> Plugins.get(contract)), "No plugin implements torch.Torch here");
                    p.offerPlugins(place, loader);
                    Object made = Plugins.get(contract);
                    eq(made.getClass().getName() + (made == Plugins.get(contract)), "torch.Drawntrue");
                }
            } finally {
                Plugins.clear();
            }
        });
    }
}
