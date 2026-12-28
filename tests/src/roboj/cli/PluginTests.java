package roboj.cli;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;
import roboj.desktop.Project;
import roboj.lower.PhoneBuild;
import roboj.lower.Plugin;
import roboj.lower.Plugin.Place;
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
        on.test("plugin: those of RoboJ go by their name, and a .jar by its path", () -> {
            Example x = new Example();
            eq(Locals.bundled(), List.of("biometrics", "camera", "webview"));
            x.libraries().add(List.of("webview", "biometrics"));
            has(x.list(), "\nwebview\nbiometrics\n");
            Path jar = Files.copy(x.app.resolve("lib/roboj-webview.jar"), x.home.resolve("mine.jar"));
            x.libraries().remove("webview");
            x.libraries().add(List.of(jar.toString()));
            eq(Files.exists(x.app.resolve("lib/mine.jar")) + " " + Files.exists(x.app.resolve("lib/roboj-webview.jar")), "true false");
            has(x.list(), "\nbiometrics\n../mine.jar\n");
            has(fails(() -> x.libraries().add(List.of("nothing"))), "The plugins of RoboJ are biometrics, camera, webview");
            has(fails(() -> x.libraries().add(List.of(x.app.toString()))), "is not the folder of a plugin");
        });
        on.test("plugin: a version of RoboJ with a newer one renews it", () -> {
            Example x = new Example();
            x.libraries().add(List.of("webview"));
            Files.copy(x.app.resolve("lib/roboj-webview.jar"), x.home.resolve("good.jar"));
            LibraryTests.library("roboj-webview.jar", Map.of("web/Old.java", "package web; class Old {}"), Map.of());
            Files.writeString(x.app.resolve("lib/roboj-webview.jar"), "old", StandardCharsets.UTF_8);
            eq(x.libraries().renew(), List.of("lib/: webview is up to date."));
            eq(Files.mismatch(x.app.resolve("lib/roboj-webview.jar"), x.home.resolve("good.jar")), -1L);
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
            eq(Files.readString(module.resolve("build.gradle")), "// mine\n\n// The plugins of the app.\napply from: 'roboj.gradle'\n");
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
            Project p = x.project();
            Path jar = x.home.resolve("app.jar");
            PhoneBuild.jar(p.code(p.compile()), jar);
            try (var fs = java.nio.file.FileSystems.newFileSystem(jar)) {
                StringBuilder found = new StringBuilder();
                for (String f : List.of("torch/Torch.class", "torch/Drawn.class", "android/torch/AndroidTorch.java", "roboj-plugin.properties", "roboj/plugin/Plugins.class")) found.append(Files.exists(fs.getPath(f)) ? 1 : 0);
                eq(found.toString(), "10001");
            }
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
                has(e.getMessage(), "The plugin torch does not compile:\n\ntorch/Torch.java:1");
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
            eq(fails(() -> Plugin.choose(List.of(one, two), app, Place.ANDROID)), "More than one plugin implements a.B: one, two. Choose in roboj.properties: plugin.a.B=one");
            app.setProperty("plugin.a.B", "two");
            eq(Plugin.choose(List.of(one, two), app, Place.ANDROID).get("a.B").name(), "two");
            eq(Plugin.choose(List.of(one, two), app, Place.IOS).get("a.B").name(), "one");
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
