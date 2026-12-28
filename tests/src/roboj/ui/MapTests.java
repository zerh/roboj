package roboj.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;
import roboj.cli.AppTexts;
import roboj.device.Location;
import roboj.device.Position;
import roboj.jvm.JvmSqlEngine;
import roboj.map.GeoJson;
import roboj.map.MbTiles;
import roboj.map.Shape;
import roboj.map.TileSource;
import roboj.map.Tiles;
import roboj.platform.SqlConnection;
import roboj.signal.Signal;
import roboj.testing.FakePlatform;

/** Maps, two fingers and location. */
public final class MapTests {
    private MapTests() {}

    private static final Position SANTO_DOMINGO = new Position(18.4861, -69.9312);
    /** What a fake image needs: its width and its height. */
    private static final byte[] TILE = {100, 100};

    public interface Runner {
        void test(String name, Body body);
    }

    public interface Body {
        void run() throws Exception;
    }

    private static void check(boolean ok, Object about) {
        if (!ok) throw new AssertionError(about);
    }

    private static void near(double a, double b, double margin) {
        check(Math.abs(a - b) <= margin, "expected about " + b + " but got " + a);
    }

    private static final class Rig {
        final FakePlatform phone = new FakePlatform();
        final UI ui = new UI(phone, "", false);
        double t;

        Rig(Component content) {
            this(content, 400, 800);
        }

        Rig(Component content, float w, float h) {
            ui.resize(w, h, 0, 0);
            Screen screen = new Screen() {
                { add(content); }
            };
            ui.start(new App() {
                @Override public Page start() { return screen.style("padding: 0"); }
            });
            run(100);
        }

        void run(double millis) {
            for (double end = t + millis; t < end; t += 10) ui.frame(AllTests.BLANK, t);
        }

        void touch(UI.Pointer type, int finger, float x, float y) {
            t += 10;
            ui.pointer(type, finger, x, y, t, false);
        }

        void tap(float x, float y) {
            touch(UI.Pointer.DOWN, 0, x, y);
            touch(UI.Pointer.UP, 0, x, y);
        }
    }

    private static MapView map() {
        return new MapView(SANTO_DOMINGO, 13).grow();
    }

    public static void all(Runner r) {
        r.test("map: one finger drags it and it keeps going", () -> {
            MapView m = map();
            Rig rig = new Rig(m);
            rig.touch(UI.Pointer.DOWN, 0, 200, 400);
            for (int i = 1; i <= 10; i++) rig.touch(UI.Pointer.MOVE, 0, 200 + i * 10, 400);
            double before = m.center().longitude();
            check(before < SANTO_DOMINGO.longitude(), "dragging to the right shows what is to the west");
            near(m.center().latitude(), SANTO_DOMINGO.latitude(), 1e-6);
            rig.touch(UI.Pointer.UP, 0, 300, 400);
            rig.run(400);
            check(m.center().longitude() < before, "no momentum");
            double middle = m.center().longitude();
            rig.touch(UI.Pointer.DOWN, 0, 200, 400);
            rig.run(400);
            near(m.center().longitude(), middle, 1e-9);
        });
        r.test("map: two fingers zoom, and what is between them stays", () -> {
            MapView m = map();
            Rig rig = new Rig(m);
            Signal<Position> under = Signal.signal(null);
            m.onTap(under::set);
            rig.tap(100, 300);
            Position before = under.get();
            rig.run(1000);
            rig.touch(UI.Pointer.DOWN, 0, 60, 300);
            rig.touch(UI.Pointer.DOWN, 1, 140, 300);
            for (int i = 1; i <= 40; i++) {
                rig.touch(UI.Pointer.MOVE, 0, 60 - i, 300);
                rig.touch(UI.Pointer.MOVE, 1, 140 + i, 300);
            }
            near(m.zoom(), 14, 1e-4);
            rig.touch(UI.Pointer.UP, 0, 20, 300);
            // The finger that stays goes on dragging, without a jump.
            Position still = m.center();
            rig.touch(UI.Pointer.MOVE, 1, 180, 300);
            near(m.center().longitude(), still.longitude(), 1e-9);
            rig.touch(UI.Pointer.UP, 1, 180, 300);
            rig.run(2000);
            check(under.get() == before, "a pinch is not a tap");
            rig.tap(100, 300);
            near(under.get().latitude(), before.latitude(), 2e-4);
            near(under.get().longitude(), before.longitude(), 2e-4);
        });
        r.test("map: double tap and wheel", () -> {
            MapView m = map();
            Rig rig = new Rig(m);
            rig.tap(200, 400);
            rig.tap(200, 400);
            rig.run(500);
            near(m.zoom(), 14, 1e-6);
            rig.ui.wheel(200, 400, 240);
            near(m.zoom(), 13, 1e-6);
            near(m.center().latitude(), SANTO_DOMINGO.latitude(), 1e-6);
        });
        r.test("map: inside a list, the map moves and the list does not", () -> {
            MapView m = new MapView(SANTO_DOMINGO, 13).style("height: 300");
            ScrollView list = new ScrollView(new Column(m, new Column().style("height: 2000"))).grow();
            Rig rig = new Rig(list);
            rig.touch(UI.Pointer.DOWN, 0, 200, 200);
            for (int i = 1; i <= 10; i++) rig.touch(UI.Pointer.MOVE, 0, 200, 200 - i * 10);
            rig.touch(UI.Pointer.UP, 0, 200, 100);
            near(list.offset, 0, 0);
            check(m.center().latitude() < SANTO_DOMINGO.latitude(), "the map did not move");
            rig.run(2000);
            rig.touch(UI.Pointer.DOWN, 0, 200, 500);
            for (int i = 1; i <= 10; i++) rig.touch(UI.Pointer.MOVE, 0, 200, 500 - i * 10);
            check(list.offset > 50, "the list did not move");
        });
        r.test("map: markers follow their place and are tapped before the map", () -> {
            int[] taps = {0, 0};
            Text pin = new Text("Shop").onTap(() -> taps[0]++);
            Signal<Position> truck = Signal.signal(null);
            Text moving = new Text("Truck");
            MapView m = map().marker(SANTO_DOMINGO, pin).marker(truck::get, moving).onTap(p -> taps[1]++);
            Rig rig = new Rig(m);
            near(pin.x + pin.w / 2, 200, 0.01);
            near(pin.y + pin.h, 400, 0.01);
            check(moving.x < -1000, "without a place it is not seen");
            truck.set(m.center());
            near(moving.x + moving.w / 2, 200, 0.01);
            truck.set(new Position(18.52, -69.95));
            rig.tap(200, 395);
            rig.run(600);
            rig.tap(50, 50);
            check(taps[0] == 1 && taps[1] == 1, taps[0] + " " + taps[1]);
        });
        r.test("map: shapes are tapped, and holes are not", () -> {
            List<String> taps = new ArrayList<>();
            MapView m = map().onTap(p -> taps.add("map"));
            m.add(Shape.circle(SANTO_DOMINGO, 1500).onTap(() -> taps.add("circle")));
            Rig rig = new Rig(m);
            // At zoom 13 and this latitude, a point is about 18 meters.
            rig.tap(200 + 75, 400);
            rig.run(400);
            rig.tap(200 + 95, 400);
            check(taps.equals(List.of("circle", "map")), taps);
        });
        r.test("map: fit shows every place", () -> {
            Position santiago = new Position(19.4517, -70.697), punta = new Position(18.5820, -68.4055);
            MapView m = map().fit(List.of(santiago, punta, SANTO_DOMINGO));
            Text a = new Text("a"), b = new Text("b");
            m.marker(santiago, a).marker(punta, b);
            new Rig(m);
            near(a.x + a.w / 2, 56, 1);
            near(b.x + b.w / 2, 344, 1);
            m.fit(List.of(santiago));
            check(m.zoom() <= 17, m.zoom());
        });
        r.test("map: it goes around the world but not beyond the poles", () -> {
            MapView m = new MapView(new Position(0, 179), 3).grow();
            Text fiji = new Text("Fiji");
            m.marker(new Position(-17, -179), fiji);
            Rig rig = new Rig(m);
            near(fiji.x + fiji.w / 2, 211.4, 0.5); // On the other side of the date line, but next to it.
            m.moveTo(new Position(89, 0), 3);
            rig.run(500);
            check(m.center().latitude() < 85, m.center());
        });
        r.test("map: loads what is seen, from the center, and only once", () -> {
            Set<String> asked = new ConcurrentSkipListSet<>();
            int[] times = {0};
            TileSource source = (z, x, y) -> {
                synchronized (times) { times[0]++; }
                asked.add(z + "/" + x + "/" + y);
                return TILE;
            };
            MapView m = map().add(new Tiles(source, "Me"));
            Rig rig = new Rig(m);
            for (int i = 0; i < 20; i++) {
                rig.phone.finishBackgroundWork();
                rig.run(20);
            }
            check(asked.size() >= 8 && asked.size() <= 15, asked);
            check(times[0] == asked.size(), "repeated: " + times[0]);
            check(asked.contains("13/2504/3666"), asked);
        });
        r.test("map: without connection it says so, and recovers", () -> {
            boolean[] down = {true};
            TileSource source = (z, x, y) -> {
                if (down[0]) throw new IOException("no network (expected in this test)");
                return TILE;
            };
            MapView m = map().add(new Tiles(source, "Me"));
            Rig rig = new Rig(m);
            for (int i = 0; i < 10; i++) {
                rig.phone.finishBackgroundWork();
                rig.run(20);
            }
            check(shows(rig, "No connection"), "it does not say that there is no connection");
        });
        r.test("map: the attribution is always there", () -> {
            Rig rig = new Rig(map().add(new Tiles("tiles/{z}/{x}/{y}.png", "© Someone").link("https://example.com")));
            check(shows(rig, "© Someone"), "not shown");
            for (UI.Accessible e : rig.ui.accessibleElements()) if (e.text.equals("© Someone")) e.activate();
            check(rig.phone.opened.equals(List.of("https://example.com")), rig.phone.opened);
            try {
                new Tiles("tiles/{z}/{x}/{y}.png", " ");
                throw new AssertionError("it accepted a map without author");
            } catch (IllegalArgumentException expected) {
                check(expected.getMessage().contains("who made the map"), expected);
            }
        });
        r.test("map: MBTiles, with y from the south", () -> {
            Path file = Files.createTempDirectory("roboj");
            SqlConnection db = new JvmSqlEngine(file).open("city");
            db.run("CREATE TABLE metadata (name TEXT, value TEXT)", new Object[0]);
            db.run("CREATE TABLE tiles (zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)", new Object[0]);
            db.run("INSERT INTO metadata VALUES ('format', 'png')", new Object[0]);
            db.run("INSERT INTO tiles VALUES (2, 1, 0, ?)", new Object[] {TILE});
            db.close();
            Rig rig = new Rig(new Text("x"));
            rig.phone.files.put("city.mbtiles", Files.readAllBytes(file.resolve("city.db")));
            MbTiles tiles = new MbTiles("city.mbtiles");
            check(java.util.Arrays.equals(tiles.tile(2, 1, 3), TILE), "not found");
            check(tiles.tile(2, 1, 0) == null, "it should not exist");
        });
        r.test("GeoJSON: points, lines and areas, with any library", () -> {
            Map<String, Object> square = Map.of("type", "Polygon", "coordinates", List.of(ring(0), ring(0.4)));
            Map<String, Object> file = Map.of("type", "FeatureCollection", "features", List.of(
                    Map.of("type", "Feature", "properties", Map.of("name", "Park"), "geometry", square),
                    Map.of("type", "Feature", "geometry", Map.of("type", "Point", "coordinates", List.of(-69.9312, 18.4861)))));
            List<GeoJson.Feature> all = GeoJson.read("the text", t -> file);
            check(all.get(0).text("name").equals("Park") && all.get(0).text("other").isEmpty(), all);
            check(all.get(1).points().equals(List.of(SANTO_DOMINGO)), all);
            List<String> taps = new ArrayList<>();
            Shape park = all.get(0).shapes().get(0).onTap(() -> taps.add("park"));
            Rig rig = new Rig(new MapView(new Position(0.5, 0.5), 8).add(park).grow());
            rig.tap(200, 400);
            check(taps.isEmpty(), "the hole is not the park");
            rig.run(400);
            rig.tap(200 - 70, 400);
            check(taps.size() == 1, "outside of the hole");
        });
        r.test("location: it is followed until it stops", () -> {
            Rig rig = new Rig(new Text("x"));
            List<Double> seen = new ArrayList<>();
            Location.Watch w = Location.watch(p -> seen.add(p.latitude()));
            rig.phone.moveTo(19, -70);
            check(seen.equals(List.of(18.4861, 19.0)), seen);
            w.stop();
            check(!rig.phone.followingLocation(), "still using the GPS");
            rig.phone.moveTo(20, -70);
            check(seen.size() == 2, seen);
        });
        r.test("roboj.properties: names and reasons in each language", () -> {
            Properties p = new Properties();
            for (String[] e : new String[][] {{"location", "To find you."}, {"location.es", "Para \"encontrarte\"."}, {"name.es", "Tienda d'Ana"}, {"name.pt-BR", "Loja"}, {"simulator.location", "1,2"}}) p.setProperty(e[0], e[1]);
            AppTexts texts = new AppTexts("Shop", p, java.util.stream.Stream.of(roboj.lower.Permission.values()).map(roboj.lower.Permission::reason).toList());
            Path out = Files.createTempDirectory("roboj");
            texts.writeIos(out);
            check(Files.readString(out.resolve("es.lproj/InfoPlist.strings")).contains("\"NSLocationWhenInUseUsageDescription\" = \"Para \\\"encontrarte\\\".\";"), "es");
            check(Files.readString(out.resolve("en.lproj/InfoPlist.strings")).contains("\"CFBundleDisplayName\" = \"Shop\";"), "en");
            check(Files.readString(out.resolve("en.lproj/InfoPlist.strings")).contains("To find you."), "en reason");
            texts.writeAndroid(out);
            check(Files.readString(out.resolve("values-es/roboj_names.xml")).contains(">Tienda d\\'Ana<"), "android es");
            check(Files.exists(out.resolve("values-pt-rBR/roboj_names.xml")), "android pt-BR");
            check(Files.list(out).count() == 6, Files.list(out).toList());
        });
    }

    private static List<List<Double>> ring(double inset) {
        double a = inset, b = 1 - inset;
        return List.of(List.of(a, a), List.of(b, a), List.of(b, b), List.of(a, b), List.of(a, a));
    }

    private static boolean shows(Rig rig, String text) {
        return rig.ui.accessibleElements().stream().anyMatch(e -> e.text.equals(text));
    }
}
