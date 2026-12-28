package roboj.ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import roboj.bluetooth.Bluetooth;
import roboj.bluetooth.Device;
import roboj.bluetooth.FakeDevice;
import roboj.bluetooth.FakeRadio;
import roboj.bluetooth.Link;
import roboj.bluetooth.Problem;
import roboj.bluetooth.Radio;
import roboj.device.Background;
import roboj.device.Battery;
import roboj.device.Http;
import roboj.plugin.Plugins;
import roboj.signal.Signal;
import roboj.testing.AppTester;
import roboj.testing.FakePlatform;
import roboj.testing.Responses;

/** The battery, the time in the background, the answers of the servers and the Bluetooth. */
final class PhoneTests {
    private static final String HEART = "180d", BEATS = "2a37";

    private PhoneTests() {}

    private static void check(boolean ok, Object about) {
        if (!ok) throw new AssertionError(about);
    }

    private static AppTester open(Component... content) {
        Screen screen = new Screen() {{ add(content); }};
        return new AppTester(new App() {
            @Override public Page start() { return screen; }
        });
    }

    private static FakeRadio radio() {
        FakeRadio r = new FakeRadio();
        Plugins.offer(Radio.class, () -> r);
        return r;
    }

    private static String failure(MapTests.Body action) throws Exception {
        try {
            action.run();
        } catch (IOException | RuntimeException e) {
            return e.getMessage();
        }
        throw new AssertionError("it should have failed");
    }

    static void all(MapTests.Runner on) {
        on.test("battery: what shows it changes with it", () -> {
            AppTester app = open(new Text(() -> Battery.percent() + "%" + (Battery.charging() ? " charging" : "")));
            check(app.shows("80%"), app.texts());
            app.phone.charge(15, true);
            app.settle(100);
            check(app.shows("15% charging"), app.texts());
            AppTester other = open(new Text(() -> Battery.percent() + "%"));
            check(other.shows("80%"), "it was still looking at the phone of before: " + other.texts());
        });

        on.test("background: the time is given back once", () -> {
            AppTester app = open(new Text("x"));
            Background.Time time = Background.begin("test");
            check(app.phone.stillWorking == 1, app.phone.stillWorking);
            time.end();
            time.end();
            check(app.phone.stillWorking == 0, app.phone.stillWorking);
        });

        on.test("responses: a file answers instead of the servers", () -> {
            Path dir = Files.createTempDirectory("roboj-responses");
            Files.writeString(dir.resolve("big.json"), "[1, 2]");
            Files.writeString(dir.resolve(Responses.FILE), """
                    # A note
                    GET https://api.test/products

                    [{"name": "Coffee"}]

                    ###
                    POST https://api.test/orders
                    status: 500
                    delay: 20

                    ### Of another file
                    get https://api.test/users/*/photos
                    file: big.json
                    """);
            Responses r = new Responses();
            r.read(dir.resolve(Responses.FILE));
            check(new String(r.send("GET", "https://api.test/products", null), StandardCharsets.UTF_8).equals("[{\"name\": \"Coffee\"}]"), "body");
            check(new String(r.send("GET", "https://api.test/users/7/photos", null), StandardCharsets.UTF_8).equals("[1, 2]"), "file");
            check(failure(() -> r.send("POST", "https://api.test/orders", new byte[0])).contains("500"), "status");
            r.on("GET", "https://api.test/products", "[]");
            check(r.send("GET", "https://api.test/products", null).length == 2, "the one of the test wins");
            check(r.asked.size() == 4 && r.asked.get(2).equals("POST https://api.test/orders"), r.asked);
            r.read(dir.resolve("nothing.http"));
            check(r.size() == 1, r.size());
        });

        on.test("responses: a mistake says its line", () -> {
            Path file = Files.createTempFile("roboj", ".http");
            for (String[] each : new String[][] {{"\nGET\n", ":2"}, {"GET https://a.b\nstatus: many\n", "\"many\""}, {"GET https://a.b\n[1]\n", ":2"}, {"GET /products\n", ":1"}}) {
                Files.writeString(file, each[0]);
                check(failure(() -> new Responses().read(file)).contains(each[1]), each[0]);
            }
        });

        on.test("responses: an app in a test uses them", () -> {
            Signal<String> said = Signal.signal("");
            AppTester app = open(new Text(said), new Button("Load", () -> Http.get("https://api.test/x", said::set, e -> said.set("no: " + e.getMessage()))));
            app.phone.responses.on("GET", "https://api.test/x", "Coffee").on("GET", "https://api.test/y", 404, "");
            app.tap("Load");
            app.settle(100);
            check(app.shows("Coffee"), app.texts());
        });

        on.test("bluetooth: it finds a device once, and follows its name and its strength", () -> {
            FakeRadio radio = radio();
            List<Device> found = new ArrayList<>();
            AppTester app = open(new Text(() -> found.isEmpty() ? "none" : found.get(0).name() + " " + found.get(0).strength()));
            FakeDevice band = new FakeDevice("Band").with(HEART, BEATS, (byte) 0, (byte) 72), lamp = new FakeDevice("Lamp").with("fff0", "fff1", (byte) 0);
            radio.add(lamp);
            Bluetooth.Scan scan = Bluetooth.scan(HEART, found::add);
            app.settle(50);
            radio.add(band);
            radio.add(band);
            app.settle(50);
            check(found.size() == 1 && found.get(0).name().equals("Band"), found);
            scan.stop();
            scan.stop();
            check(!radio.isScanning(), "it is still looking");
        });

        on.test("bluetooth: reads, writes and listens, one after another", () -> {
            FakeRadio radio = radio();
            AppTester app = open(new Text("x"));
            FakeDevice band = new FakeDevice("Band").with(HEART, BEATS, (byte) 0, (byte) 72).with("fff0", "fff1", (byte) 1);
            radio.add(band);
            List<String> log = new ArrayList<>();
            Link[] link = {null};
            Bluetooth.scan(HEART, d -> d.connect(l -> {
                link[0] = l;
                l.onProblem(why -> log.add("problem " + why)).onLost(() -> log.add("lost"));
                l.listen(HEART, BEATS, data -> log.add("beats " + data[1]));
                l.write("fff0", "fff1", new byte[] {9}, () -> log.add("written"));
                l.read("0000fff0-0000-1000-8000-00805f9b34fb", "0xFFF1", data -> log.add("read " + data[0]));
                l.read(HEART, "2a99", data -> log.add("impossible"));
            }));
            app.settle(200);
            band.says(HEART, BEATS, (byte) 0, (byte) 90);
            app.settle(50);
            check(log.equals(List.of("written", "read 9", "problem 2a99: the device does not have it", "beats 90")), log);
            check(link[0].isOpen() && band.isConnected() && band.value("fff0", "fff1")[0] == 9, "open");
            band.leave();
            app.settle(50);
            check(log.getLast().equals("lost") && !link[0].isOpen(), log);
        });

        on.test("bluetooth: after closing nothing arrives", () -> {
            FakeRadio radio = radio();
            AppTester app = open(new Text("x"));
            FakeDevice band = new FakeDevice("Band").with(HEART, BEATS, (byte) 0);
            radio.add(band);
            List<String> log = new ArrayList<>();
            Bluetooth.scan(d -> d.connect(l -> {
                l.onLost(() -> log.add("lost"));
                l.listen(HEART, BEATS, x -> log.add("heard"));
                l.close();
            }));
            app.settle(200);
            band.says(HEART, BEATS, (byte) 1);
            band.leave();
            app.settle(50);
            check(log.isEmpty() && !band.isConnected(), log);
        });

        on.test("bluetooth: it tries again, as Android needs, and gives up", () -> {
            FakeRadio radio = radio();
            AppTester app = open(new Text("x"));
            FakeDevice band = new FakeDevice("Band").with(HEART, BEATS, (byte) 0);
            band.refusals = 2;
            radio.add(band);
            List<String> log = new ArrayList<>();
            Bluetooth.scan(d -> d.connect(l -> log.add("yes"), log::add));
            waitFor(app, () -> !log.isEmpty());
            check(log.equals(List.of("yes")), log);
            band.leave();
            band.refusals = 3;
            log.clear();
            Device.connect("fake:Band", l -> log.add("yes"), log::add);
            waitFor(app, () -> !log.isEmpty());
            check(log.size() == 1 && log.get(0).contains("133"), log);
        });

        on.test("bluetooth: the person knows why there is none", () -> {
            FakeRadio radio = radio();
            AppTester app = open(new Text("x"));
            radio.problem = Problem.OFF;
            Bluetooth.scan(d -> {});
            app.settle(100);
            check(app.texts().stream().anyMatch(t -> t.contains("Bluetooth")), app.texts());
            List<Object> why = new ArrayList<>();
            radio.problem = Problem.DENIED;
            Bluetooth.scan(HEART, d -> {}, why::add);
            Device.connect("fake:Band", l -> {}, why::add);
            app.settle(50);
            check(why.get(0) == Problem.DENIED && why.size() == 2, why);
            check(failure(() -> Bluetooth.scan("heart", d -> {})).contains("180d"), "a bad name");
        });
    }

    private static void waitFor(AppTester app, java.util.function.BooleanSupplier what) throws InterruptedException {
        for (int i = 0; i < 300 && !what.getAsBoolean(); i++) {
            Thread.sleep(10);
            app.settle(16);
        }
    }
}
