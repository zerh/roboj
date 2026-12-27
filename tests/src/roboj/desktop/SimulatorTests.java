package roboj.desktop;

import com.sun.net.httpserver.HttpServer;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import javax.swing.SwingUtilities;
import roboj.device.Http;
import roboj.ui.Inspector;

/** What the simulator pretends: the internet, the permissions, the place, the language and how it is held. */
public final class SimulatorTests {
    public interface Body {
        void run() throws Exception;
    }

    public interface Runner {
        void test(String name, Body body);
    }

    private static final String APP = """
            import roboj.device.Location;
            import roboj.ui.*;
            import roboj.signal.Signal;

            public class Main extends App {
                private final Signal<String> here = Signal.signal("nowhere");

                public Page start() {
                    return new Screen() {{
                        title(() -> Language.say("title"));
                        bind(AppState.now(), s -> System.setProperty("app.states", System.getProperty("app.states", "") + s + " "));
                        add(new Text(here).addClass("place"), new Button("Follow", () ->
                                Location.watch(p -> here.set(p.latitude() + " " + p.longitude()))).style("margin: 4 0"));
                    }};
                }
            }
            """;

    private SimulatorTests() {}

    private static void check(boolean ok, Object about) {
        if (!ok) throw new AssertionError(about);
    }

    /** Runs with a phone that has an app, in the thread of the interface, which rests between one step and the next. */
    @SafeVarargs
    private static void with(Consumer<Phone>... steps) throws Exception {
        Path dir = Files.createTempDirectory("roboj");
        Files.createDirectories(dir.resolve("src"));
        Files.createDirectories(dir.resolve("res"));
        Files.writeString(dir.resolve("roboj.properties"), "main=Main\nid=app.test\nsimulator.location=10, 20");
        Files.writeString(dir.resolve("src/Main.java"), APP);
        Files.writeString(dir.resolve("res/texts.properties"), "title=Where am I");
        Files.writeString(dir.resolve("res/texts.es.properties"), "title=Dónde estoy");
        Files.writeString(dir.resolve("res/styles.css"), ":root { --big: 20px; }\n.place {\n  font-size: var(--big);\n}\n");
        Project project = new Project(dir);
        Locale before = Locale.getDefault();
        Phone[] made = {null};
        try {
            SwingUtilities.invokeAndWait(() -> {
                Phone phone = new Phone(project, s -> {});
                phone.setLanguage(Locale.US);
                phone.setSize(450, 900);
                made[0] = phone;
            });
            for (Consumer<Phone> step : steps) {
                SwingUtilities.invokeAndWait(() -> step.accept(made[0]));
                // The answers of the phone take some turns to arrive.
                for (int i = 0; i < 10; i++) SwingUtilities.invokeAndWait(() -> {});
            }
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new AssertionError(e.getCause());
        } finally {
            Locale.setDefault(before);
        }
    }

    /** All that is on screen, by looking at every point. */
    private static List<Inspector.Node> nodes(Phone phone) {
        List<Inspector.Node> out = new ArrayList<>();
        Graphics2D g = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB).createGraphics();
        phone.paintComponent(g);
        g.dispose();
        for (int y = 0; y < phone.screen().height(); y += 4) {
            for (int x = 0; x < phone.screen().width(); x += 8) {
                Inspector.Node n = Inspector.at(phone.ui(), x, y);
                if (n != null && !out.contains(n)) out.add(n);
            }
        }
        return out;
    }

    private static Inspector.Node find(Phone phone, String text) {
        List<Inspector.Node> all = nodes(phone);
        return all.stream().filter(n -> n.text().equals(text)).findFirst()
                .orElseThrow(() -> new AssertionError(text + " is not in " + all.stream().map(Inspector.Node::text).toList()));
    }

    private static void follow(Phone phone) {
        float[] b = find(phone, "Follow").box();
        phone.ui().pointer(roboj.ui.UI.Pointer.DOWN, b[0] + 5, b[1] + 5, 0, false);
        phone.ui().pointer(roboj.ui.UI.Pointer.UP, b[0] + 5, b[1] + 5, 50, false);
    }

    private static void key(Phone phone, int code, boolean shift) {
        KeyEvent e = new KeyEvent(phone, KeyEvent.KEY_PRESSED, 0, shift ? KeyEvent.SHIFT_DOWN_MASK : 0, code, KeyEvent.CHAR_UNDEFINED);
        for (var l : phone.getKeyListeners()) l.keyPressed(e);
    }

    public static void all(Runner on) {
        on.test("simulator: the arrow keys move the phone while the app follows it", () -> with(phone -> {
            key(phone, KeyEvent.VK_UP, false);
            check(phone.conditions.place.toString().equals("10.00000, 20.00000"), "it moved with nobody following");
            phone.conditions.rule(Conditions.LOCATION, Conditions.Rule.ALLOW);
            follow(phone);
        }, phone -> {
            find(phone, "10.0 20.0");
            key(phone, KeyEvent.VK_UP, false);
            check(phone.conditions.place.toString().equals("10.00009, 20.00000"), phone.conditions.place);
            key(phone, KeyEvent.VK_LEFT, true);
            check(phone.conditions.place.toString().equals("10.00009, 19.99909"), phone.conditions.place);
            phone.conditions.place.set("-33.5 -70.25");
        }, phone -> {
            find(phone, "-33.5 -70.25");
            for (String bad : List.of("here", "1", "91, 0", "1, 2, 3")) {
                try {
                    phone.conditions.place.set(bad);
                    throw new AssertionError(bad);
                } catch (IllegalArgumentException expected) {
                    check(expected.getMessage().contains("latitude, longitude"), expected.getMessage());
                }
            }
        }));
        on.test("simulator: a denied permission does not reach the app, and settings opens the panel", () -> with(phone -> {
            phone.conditions.rule(Conditions.LOCATION, Conditions.Rule.DENY);
            follow(phone);
        }, phone -> {
            check(!phone.conditions.place.followed(), "it answered anyway");
            boolean[] opened = {false};
            phone.onSettings(() -> opened[0] = true);
            phone.openSettings();
            check(opened[0], "the panel did not open");
        }));
        on.test("simulator: the language and the text size are those of the phone", () -> with(phone -> {
            find(phone, "Where am I");
            float normal = find(phone, "nowhere").box()[3];
            phone.setTextScale(1.6f);
            float large = find(phone, "nowhere").box()[3];
            check(large > normal * 1.4, normal + " " + large);
            phone.setLanguage(Locale.forLanguageTag("es"));
            find(phone, "Dónde estoy");
            check(find(phone, "nowhere").box()[3] == large, "the size was lost when starting again");
        }));
        on.test("simulator: turned, the content avoids the camera", () -> with(phone -> {
            phone.turn(true);
            check(phone.screen().width() == Device.IPHONE.height && phone.screen().height() == Device.IPHONE.width, phone.screen());
            check(find(phone, "nowhere").box()[0] >= Device.IPHONE.top, find(phone, "nowhere").box()[0]);
            phone.setDevice(Device.ANDROID);
            check(phone.landscape() && phone.screen().width() == Device.ANDROID.height, phone.screen());
            phone.turn(false);
            check(phone.screen().width() == Device.ANDROID.width, phone.screen());
        }));
        on.test("simulator: the inspector says what it is and why it looks like that", () -> with(phone -> {
            Inspector.Node text = find(phone, "nowhere");
            check(text.selector().equals("Text.place"), text.selector());
            Inspector.Property size = text.styles().get(0);
            check(size.name().equals("font-size") && size.written().equals("var(--big)") && size.value().equals("20px") && size.where().equals("styles.css:3"), size);
            String button = find(phone, "Follow").styles().stream().map(p -> p.name() + "=" + p.value() + "@" + p.where()).collect(Collectors.joining("\\n"));
            check(button.contains("margin=4 0 4 0@style(") && button.contains("@roboj.css"), button);
            check(text.path().size() > 1 && text.path().getLast().equals(text), text.path());
            phone.reload(false);
            check(!text.onScreen(), "it is of the previous app");
        }));
        on.test("simulator: leaving the app, coming back with a tap, and covering it", () -> {
            System.clearProperty("app.states");
            with(phone -> {
                phone.leave();
                nodes(phone);
                key(phone, KeyEvent.VK_ESCAPE, false);
                phone.conditions.state(roboj.ui.AppState.COVERED);
                nodes(phone);
                phone.reload(false);
                phone.leave();
            });
            String heard = System.clearProperty("app.states");
            check(heard.equals("ACTIVE COVERED HIDDEN ACTIVE COVERED COVERED ACTIVE "), heard);
        });
        on.test("simulator: slow internet, and none", SimulatorTests::internet);
    }

    private static void internet() throws Exception {
        ProxySelector before = ProxySelector.getDefault();
        SimulatedNetwork network = new SimulatedNetwork();
        HttpServer web = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        web.createContext("/", x -> {
            byte[] page = new byte[20_000];
            x.sendResponseHeaders(200, page.length);
            x.getResponseBody().write(page);
            x.close();
        });
        web.start();
        try (ServerSocket server = new ServerSocket(0, 5, InetAddress.getLoopbackAddress())) {
            network.install();
            String url = "http://localhost:" + web.getAddress().getPort() + "/";
            check(Http.send("GET", url, null).length == 20_000, "normal");
            network.speed(SimulatedNetwork.Speed.SLOW);
            long begin = System.nanoTime();
            check(Http.send("GET", url, null).length == 20_000, "slow");
            long millis = (System.nanoTime() - begin) / 1_000_000;
            check(millis > 900, "too fast: " + millis);
            network.speed(SimulatedNetwork.Speed.OFF);
            try {
                Http.send("GET", url, null);
                throw new AssertionError("there was internet");
            } catch (IOException expected) {
                // As on a phone.
            }
            network.speed(SimulatedNetwork.Speed.NORMAL);
            check(Http.send("GET", url, null).length == 20_000, "it did not come back");
            // A chat that was open is cut.
            try (Socket chat = new Socket("localhost", server.getLocalPort()); Socket other = server.accept()) {
                chat.getOutputStream().write(7);
                check(other.getInputStream().read() == 7, "it does not pass");
                CompletableFuture<Integer> read = CompletableFuture.supplyAsync(() -> read(chat));
                network.speed(SimulatedNetwork.Speed.OFF);
                check(read.get(5, TimeUnit.SECONDS) == -1, "still open");
            }
        } finally {
            ProxySelector.setDefault(before);
            web.stop(0);
        }
    }

    private static int read(Socket s) {
        try {
            InputStream in = s.getInputStream();
            return in.read();
        } catch (IOException e) {
            return -1;
        }
    }
}
