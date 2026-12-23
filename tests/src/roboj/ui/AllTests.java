package roboj.ui;

import static roboj.signal.Signal.computed;
import static roboj.signal.Signal.listSignal;
import static roboj.signal.Signal.signal;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import javax.tools.ToolProvider;
import roboj.anim.Physics;
import roboj.lower.PhoneBuild;
import roboj.signal.Effect;
import roboj.signal.Reactive;
import roboj.testing.FakePlatform;

/** Pruebas de RoboJ, sin librerías externas. */
public final class AllTests {
    private interface Test {
        void run() throws Exception;
    }

    private static int failed, passed;

    private static void test(String name, Test t) {
        try {
            t.run();
            passed++;
        } catch (Throwable e) {
            failed++;
            System.out.println("FALLA  " + name);
            e.printStackTrace(System.out);
        }
    }

    private static void eq(Object actual, Object expected) {
        if (!expected.equals(actual)) throw new AssertionError("esperaba " + expected + " y salió " + actual);
    }

    private static void near(double actual, double expected, double tolerance) {
        if (Math.abs(actual - expected) > tolerance) throw new AssertionError("esperaba cerca de " + expected + " y salió " + actual);
    }

    private static String cssError(String css) {
        try {
            new Theme(css, false);
        } catch (CssException e) {
            return e.getMessage();
        }
        throw new AssertionError("debió fallar: " + css);
    }

    private static final class Rig {
        final FakePlatform host;
        final UI ui;
        double t;

        Rig(String css, Screen screen) {
            this(css, screen, new FakePlatform());
        }

        Rig(String css, Screen screen, FakePlatform platform) {
            host = platform;
            ui = new UI(host, css, false);
            ui.resize(400, 800, 0, 0);
            ui.start(new App() {
                @Override
                public Screen start() {
                    return screen;
                }
            });
            run(20);
        }

        void run(double millis) {
            for (double end = t + millis; t < end; t += 10) ui.advance(t);
        }

        void tap(float x, float y) {
            ui.pointer(UI.Pointer.DOWN, x, y, t, false);
            run(30);
            ui.pointer(UI.Pointer.UP, x, y, t, false);
            run(200);
        }

        void tap(Component c) {
            float[] p = c.windowPosition();
            tap(p[0] + c.w / 2, p[1] + c.h / 2);
        }

        void drag(float x1, float y1, float x2, float y2, int steps) {
            ui.pointer(UI.Pointer.DOWN, x1, y1, t, false);
            for (int i = 1; i <= steps; i++) {
                t += 10;
                ui.pointer(UI.Pointer.MOVE, x1 + (x2 - x1) * i / steps, y1 + (y2 - y1) * i / steps, t, false);
                ui.advance(t);
            }
        }

        void lift(float x, float y) {
            ui.pointer(UI.Pointer.UP, x, y, t, false);
        }
    }

    private static final class TestScreen extends Screen {
        TestScreen(Component... items) {
            add(items);
        }
    }

    public static void main(String[] args) {
        test("los efectos corren una vez por lote", () -> {
            var a = signal(1);
            var b = signal(2);
            int[] runs = {0};
            Effect e = Effect.of(() -> { runs[0]++; a.get(); b.get(); });
            Reactive.batch(() -> { a.set(5); b.set(6); });
            eq(runs[0], 2);
            a.set(5);
            eq(runs[0], 2);
            e.dispose();
            a.set(7);
            eq(runs[0], 2);
        });
        test("las dependencias son dinámicas", () -> {
            var which = signal(true);
            var a = signal("a");
            var b = signal("b");
            List<String> seen = new ArrayList<>();
            Effect.of(() -> seen.add(which.get() ? a.get() : b.get()));
            b.set("x");
            which.set(false);
            a.set("y");
            b.set("z");
            eq(seen, List.of("a", "x", "z"));
        });
        test("computed recalcula solo cuando hace falta", () -> {
            var n = signal(2);
            int[] runs = {0};
            var twice = computed(() -> { runs[0]++; return n.get() * 2; });
            eq(twice.get() + twice.get(), 8);
            eq(runs[0], 1);
            List<Integer> seen = new ArrayList<>();
            Effect.of(() -> seen.add(twice.get()));
            n.set(5);
            eq(seen, List.of(4, 10));
        });
        test("un ciclo de signals se detecta", () -> {
            var n = signal(0);
            try {
                Effect.of(() -> n.set(n.get() + 1));
                n.set(100);
            } catch (IllegalStateException e) {
                return;
            }
            throw new AssertionError("no detectó el ciclo");
        });

        test("errores de CSS con línea y sugerencia", () -> {
            eq(cssError(".a {\n  colr: red;\n}"), "styles.css:2  \"colr\" no está soportado. ¿Quisiste decir color?");
            eq(cssError(".a { display: grid }"), "styles.css:1  \"display\" no está soportado. Usa Row, Column o flex-wrap.");
            eq(cssError(".a .b { gap: 1 }").contains("anidados"), true);
            eq(cssError(".a { color: var(--primry) }").contains("--primary"), true);
            eq(cssError(".a { gap: mucho }").contains("valor inválido para gap"), true);
            eq(cssError(".a { gap: 1").contains("llave"), true);
            eq(cssError(".a { transition: width 1s }").contains("no se puede animar"), true);
        });
        test("orden de estilos: tipo, clase, estado, directo", () -> {
            Text t = new Text("x");
            Rig r = new Rig("Text { color: #010101; font-size: 10 } .c { color: #020202 } .c:disabled { color: #030303 }", new TestScreen(t));
            eq(t.style.color(Prop.COLOR, 0), 0xFF010101);
            t.addClass("c");
            r.run(10);
            eq(t.style.color(Prop.COLOR, 0), 0xFF020202);
            t.enabled(false);
            r.run(10);
            eq(t.style.color(Prop.COLOR, 0), 0xFF030303);
            t.style("color: #040404");
            r.run(10);
            eq(t.style.color(Prop.COLOR, 0), 0xFF040404);
            eq(t.style.num(Prop.FONT_SIZE, 0), 10f);
        });
        test("el modo oscuro cambia las variables", () -> {
            Text t = new Text("x");
            Rig r = new Rig(":root { --k: #111111 } @media (prefers-color-scheme: dark) { :root { --k: #eeeeee } } Text { color: var(--k) }", new TestScreen(t));
            r.ui.dark(true);
            r.run(10);
            eq(t.style.color(Prop.COLOR, 0), 0xFFEEEEEE);
        });

        test("flex: reparto, espacio y relleno", () -> {
            Component a = new Divider().style("width: 50; height: 10"), b = new Divider().style("height: 10; flex-grow: 1"), c = new Divider().style("height: 10; flex-grow: 3");
            Row row = new Row(a, b, c);
            new Rig("", new TestScreen(row.style("gap: 10; padding: 0 15")));
            eq(a.x, 15f);
            eq(a.w, 50f);
            near(b.w, 75, 0.01);
            near(c.w, 225, 0.01);
            near(c.x + c.w, 385, 0.01);
        });
        test("flex: justify, align y porcentajes", () -> {
            Component a = new Divider().style("width: 25%; height: 10"), b = new Divider().style("width: 100; height: 30");
            Component row = new Row(a, b).style("justify-content: space-between; gap: 0");
            new Rig("", new TestScreen(row));
            eq(a.w, 100f);
            eq(b.x, 300f);
            eq(a.y, 10f);
            eq(row.h, 30f);
        });
        test("flex-wrap pasa a otra línea", () -> {
            List<Component> chips = new ArrayList<>();
            for (int i = 0; i < 5; i++) chips.add(new Divider().style("width: 150; height: 20"));
            Component row = new Row(chips.toArray(Component[]::new)).style("flex-wrap: wrap; gap: 10");
            new Rig("", new TestScreen(row));
            eq(row.h, 80f);
            eq(chips.get(2).y, 30f);
        });
        test("el texto se parte y se encoge dentro de una fila", () -> {
            Text t = new Text("palabra ".repeat(20).strip());
            Component b = new Divider().style("width: 100; height: 10");
            new Rig("Text { line-height: 1 }", new TestScreen(new Row(t, b)));
            eq(t.w <= 292.01f, true);
            eq(b.x + b.w <= 400.01f, true);
            eq(t.h, 80f);
        });
        test("maxLines corta con puntos suspensivos", () -> {
            List<String> l = Text.breakLines(new FakePlatform().texts(), "uno dos tres cuatro", new Font(10, 400), 40, 2);
            eq(l.size(), 2);
            eq(l.get(1).endsWith("…"), true);
        });

        test("botones: toque, deshabilitado y soltar fuera", () -> {
            int[] taps = {0};
            Component on = new Button("a", () -> taps[0]++), off = new Button("b", () -> taps[0] += 100).enabled(false);
            Rig r = new Rig("", new TestScreen(on, off));
            r.tap(on);
            eq(taps[0], 1);
            r.tap(off);
            eq(taps[0], 1);
            r.drag(200, 20, 200, 300, 5);
            r.lift(200, 300);
            eq(taps[0], 1);
        });
        test("campo de texto: escribir, mover, seleccionar y pegar", () -> {
            var value = signal("");
            TextField f = new TextField("x").bind(value);
            Rig r = new Rig("", new TestScreen(f));
            r.tap(f);
            r.ui.type("hola mundo");
            r.ui.key(TextField.Key.WORD_BACKSPACE, false);
            eq(value.get(), "hola ");
            r.ui.key(TextField.Key.BACKSPACE, false);
            r.ui.key(TextField.Key.HOME, false);
            r.ui.key(TextField.Key.RIGHT, true);
            r.ui.key(TextField.Key.CUT, false);
            eq(value.get(), "ola");
            eq(r.host.clipboard, "h");
            r.ui.key(TextField.Key.END, false);
            r.ui.key(TextField.Key.PASTE, false);
            r.ui.type("😀");
            eq(value.get(), "olah😀");
            r.ui.key(TextField.Key.BACKSPACE, false);
            eq(value.get(), "olah");
            value.set("nuevo");
            r.ui.type("!");
            eq(value.get(), "nuevo!");
        });

        test("la lista solo crea las filas visibles y las recicla", () -> {
            var items = listSignal();
            items.set(IntStream.range(0, 1000).boxed().toList());
            int[] made = {0};
            var list = new ListView<>(items, i -> i, i -> { made[0]++; return new Text("fila " + i).style("height: 50"); });
            Rig r = new Rig("", new TestScreen(list));
            eq(list.children.size() < 25, true);
            eq(made[0] < 25, true);
            int before = made[0];
            items.add(1000);
            r.run(20);
            eq(made[0], before);
            list.scrollTo(500);
            r.run(20);
            eq(list.children.stream().anyMatch(c -> c.accessibleText().equals("fila 500")), true);
            eq(list.children.size() < 30, true);
        });
        test("scroll de iOS: rebota y vuelve al borde", () -> {
            ScrollView s = new ScrollView(new Divider().style("height: 3000"));
            Rig r = new Rig("", new TestScreen(s));
            r.drag(200, 100, 200, 500, 20);
            eq(s.offset < -50 && s.offset > -300, true);
            r.run(200);
            r.lift(200, 500);
            r.run(2000);
            eq(s.offset, 0f);
            r.drag(200, 700, 200, 300, 8);
            r.lift(200, 300);
            float atLift = s.offset;
            r.run(3000);
            eq(s.offset > atLift + 200, true);
            eq(s.moving(), false);
        });
        test("salir a mitad del rebote no deja la lista corrida", () -> {
            ScrollView s = new ScrollView(new Divider().style("height: 300"));
            Screen first = new TestScreen(s);
            Rig r = new Rig("", first);
            r.drag(200, 500, 200, 300, 10);
            r.lift(200, 300);
            r.run(30);
            eq(s.offset > 0, true);
            first.removeChild(s);
            r.run(500);
            first.addChild(0, s);
            r.run(20);
            eq(s.offset, 0f);
        });
        test("scroll de Android: no se pasa del borde", () -> {
            ScrollView s = new ScrollView(new Divider().style("height: 1500"));
            Rig r = new Rig("", new TestScreen(s));
            r.host.ios = false;
            r.drag(200, 100, 200, 500, 10);
            eq(s.offset, 0f);
            r.lift(200, 500);
            for (int i = 0; i < 4; i++) {
                r.drag(200, 700, 200, 100, 5);
                r.lift(200, 100);
                r.run(1500);
            }
            eq(s.offset, s.maxOffset());
        });
        test("deslizar una lista no activa sus botones", () -> {
            int[] taps = {0};
            ScrollView s = new ScrollView(new Column(new Button("a", () -> taps[0]++), new Divider().style("height: 2000")));
            Rig r = new Rig("", new TestScreen(s));
            r.drag(200, 23, 200, 10, 2);
            r.drag(200, 23, 200, -80, 6);
            r.lift(200, -80);
            eq(taps[0], 0);
        });
        test("física: la fricción frena donde predice", () -> {
            var f = new Physics.Friction(0.135, 0, 1000);
            near(f.x(10), f.finalX(), 0.01);
            near(f.x(f.timeAt(300)), 300, 0.01);
        });

        test("navegación: abrir, volver y gesto desde el borde", () -> {
            Screen first = new TestScreen(new Text("uno")), second = new TestScreen(new Text("dos")), third = new TestScreen(new Text("tres"));
            Rig r = new Rig("", first);
            r.ui.push(second);
            r.run(600);
            eq(r.ui.depth(), 2);
            r.drag(5, 400, 300, 400, 10);
            r.lift(300, 400);
            r.run(600);
            eq(r.ui.screens(), List.of(first));
            eq(second.ui == null, true);
            r.ui.push(third);
            r.run(600);
            r.drag(5, 400, 60, 400, 30);
            r.run(100);
            r.lift(60, 400);
            r.run(600);
            eq(r.ui.depth(), 2);
            eq(r.ui.back(), true);
            r.run(600);
            eq(r.ui.back(), false);
        });
        test("visible con animación ocupa lugar hasta desaparecer", () -> {
            var on = signal(true);
            Component a = new Divider().style("height: 100").visible(on::get, Component.Motion.SLIDE);
            Component b = new Text("b");
            Rig r = new Rig("Screen { gap: 0 }", new TestScreen(a, b));
            eq(b.y, 100f);
            on.set(false);
            r.run(100);
            eq(b.y > 0 && b.y < 100, true);
            r.run(300);
            eq(b.y, 0f);
        });
        test("las transiciones se interrumpen sin saltos", () -> {
            Component a = new Divider().style("height: 10");
            Rig r = new Rig("Divider { opacity: 0; transition: opacity 200ms linear } .on { opacity: 1 }", new TestScreen(a));
            a.addClass("on");
            r.run(120);
            float middle = a.<Float>visual(Prop.OPACITY, 0f);
            eq(middle > 0.3f && middle < 0.8f, true);
            a.removeClass("on");
            r.run(20);
            near(a.<Float>visual(Prop.OPACITY, 0f), middle, 0.2);
            r.run(400);
            eq(a.<Float>visual(Prop.OPACITY, 9f), 0f);
        });
        test("accesibilidad: roles y nombres", () -> {
            var on = signal(true);
            Rig r = new Rig("", new TestScreen(new Button("Guardar", () -> {}), new Checkbox("Acepto").bind(on), new Text("hola")));
            eq(r.ui.accessibleElements().stream().map(e -> e.role + ":" + e.text).toList(), List.of("button:Guardar", "checkbox:Acepto, activado", "text:hola"));
            r.ui.accessibleElements().get(1).activate();
            eq(on.get(), false);
        });

        test("área de texto: líneas, flechas y salto", () -> {
            var value = signal("");
            TextArea a = new TextArea("Notas").bind(value);
            Rig r = new Rig("TextArea { font-size: 10; line-height: 1; padding: 0; border: none; min-height: 0; width: 50 }", new TestScreen(new Row(a)));
            r.tap(a);
            r.ui.type("uno dos tres cuatro");
            r.run(20);
            eq(a.h, 30f);
            r.ui.key(Field.Key.UP, false);
            r.ui.key(Field.Key.HOME, false);
            r.ui.type("X");
            eq(value.get(), "uno dos Xtres cuatro");
            r.ui.key(Field.Key.ENTER, false);
            eq(value.get(), "uno dos X\ntres cuatro");
            r.ui.key(Field.Key.DOWN, false);
            r.ui.key(Field.Key.END, false);
            r.ui.type("!");
            eq(value.get().endsWith("cuatro!"), true);
        });
        test("el campo nativo recibe el foco y devuelve los cambios", () -> {
            var phone = new FakePlatform();
            phone.nativeText = true;
            var value = signal("a");
            TextField f = new TextField("x").bind(value);
            Rig r = new Rig("", new TestScreen(f), phone);
            r.tap(f);
            eq(phone.editing == f, true);
            phone.editing.nativeChange("abc");
            eq(value.get(), "abc");
            r.ui.blur();
            eq(phone.editing == null, true);
        });
        test("el teclado no tapa el campo activo", () -> {
            TextField f = new TextField("x");
            ScrollView s = new ScrollView(new Column(new Divider().style("height: 700"), f, new Divider().style("height: 300")));
            Rig r = new Rig("", new TestScreen(s));
            r.tap(f);
            r.ui.resize(400, 800, 0, 300);
            r.run(30);
            eq(f.windowPosition()[1] + f.h <= 500, true);
        });
        test("diálogo: aceptar, tocar fuera y botón atrás", () -> {
            int[] yes = {0};
            Rig r = new Rig("", new TestScreen(new Button("fondo", () -> yes[0] += 100)));
            Dialog.confirm("¿Seguro?", () -> yes[0]++);
            r.run(300);
            eq(r.ui.accessibleElements().stream().map(e -> e.text).toList().contains("fondo"), false);
            r.ui.accessibleElements().getLast().activate();
            r.run(300);
            eq(yes[0], 1);
            eq(r.ui.accessibleElements().size(), 1);
            Dialog.alert("hola");
            r.run(300);
            r.tap(5, 5);
            r.run(300);
            eq(r.ui.accessibleElements().size(), 1);
            Dialog.alert("hola");
            r.run(300);
            eq(r.ui.back(), true);
            r.run(300);
            eq(r.ui.back(), false);
            eq(yes[0], 1);
        });
        test("Select y DatePicker cambian su signal", () -> {
            var size = signal((String) null);
            var date = signal(java.time.LocalDate.of(2026, 2, 10));
            Component s = new Select<>("Talla", List.of("S", "M")).bind(size), d = new DatePicker("Fecha").bind(date);
            Rig r = new Rig("", new TestScreen(s, d));
            r.tap(s);
            r.run(400);
            r.ui.accessibleElements().stream().filter(e -> e.text.equals("M")).findFirst().orElseThrow().activate();
            r.run(400);
            eq(size.get(), "M");
            r.tap(d);
            r.run(400);
            r.ui.accessibleElements().stream().filter(e -> e.text.equals("28")).findFirst().orElseThrow().activate();
            eq(date.get(), java.time.LocalDate.of(2026, 2, 28));
        });
        test("imagen: proporción y foto que cambia", () -> {
            var phone = new FakePlatform();
            var photo = signal((roboj.device.Photo) null);
            Component i = new Image(photo::get, "Foto").style("width: 100");
            Rig r = new Rig("", new TestScreen(new Row(i)), phone);
            photo.set(new roboj.device.Photo(new byte[] {40, 20}));
            phone.finishBackgroundWork();
            r.run(20);
            eq(i.w, 100f);
            eq(i.h, 50f);
        });
        test("servicios: foto, permiso negado, avisos y datos guardados", () -> {
            var phone = new FakePlatform();
            Rig r = new Rig("", new TestScreen(new Text("x")), phone);
            var got = new ArrayList<Integer>();
            roboj.device.Camera.takePhoto(p -> got.add(p.size()));
            eq(got, List.of(1));
            phone.denied.add("camera");
            roboj.device.Camera.takePhoto(p -> got.add(p.size()));
            r.run(300);
            eq(got.size(), 1);
            r.ui.accessibleElements().getLast().activate();
            eq(phone.settingsOpened, 1);
            roboj.device.Notifications.after(java.time.Duration.ofMinutes(1), "a", "b");
            roboj.device.Notifications.show("c", "d");
            roboj.device.Notifications.cancelAll();
            eq(phone.notifications, List.of("c: d"));
            var name = roboj.device.Storage.signal("nombre", "");
            name.set("Ana");
            eq(roboj.device.Storage.signal("nombre", "").get(), "Ana");
            eq(roboj.device.Storage.signal("n", 3).get(), 3);
            var list = roboj.device.Storage.list("lista", (String x) -> x, x -> x);
            list.set(List.of("uno\ndos", "", "a\\n"));
            eq(roboj.device.Storage.list("lista", (String x) -> x, x -> x).get(), List.of("uno\ndos", "", "a\\n"));
        });
        test("AppLayout: pestañas, menú fijo y estado conservado", () -> {
            var text = signal("");
            class Main extends AppLayout {
                Main() {
                    title("App");
                    item("Uno", Icon.HOME, () -> new TestScreen(new TextField("campo").bind(text)));
                    item("Dos", Icon.USER, () -> new TestScreen(new Text("segunda")), () -> 4);
                }
            }
            Main m = new Main();
            Rig r = new Rig("", m);
            var tabs = r.ui.accessibleElements().stream().filter(e -> e.role.equals("tab")).toList();
            eq(tabs.stream().map(e -> e.text.split(",")[0]).toList(), List.of("Uno", "Dos"));
            eq(m.pages().get(1) == null, true);
            Screen first = m.page(0);
            r.tap(300, 785);
            eq(m.selected(), 1);
            eq(r.ui.accessibleElements().stream().anyMatch(e -> e.text.equals("segunda")), true);
            r.tap(100, 785);
            eq(m.page(0) == first, true);
            r.ui.resize(900, 700, 0, 0);
            r.run(20);
            eq(r.ui.accessibleElements().stream().noneMatch(e -> e.role.equals("tab")), true);
            eq(first.x, 250f);
            eq(first.w, 650f);
            r.tap(100, 130);
            eq(m.selected(), 1);
        });
        test("iconos de SVG", () -> {
            for (Icon i : Icon.values()) {
                float[] box = {99, 99, -99, -99};
                i.path().replay(new roboj.ui.Path.Sink() {
                    void see(float x, float y) {
                        box[0] = Math.min(box[0], x);
                        box[1] = Math.min(box[1], y);
                        box[2] = Math.max(box[2], x);
                        box[3] = Math.max(box[3], y);
                    }
                    @Override public void move(float x, float y) { see(x, y); }
                    @Override public void line(float x, float y) { see(x, y); }
                    @Override public void cubic(float a, float b, float c, float d, float x, float y) { see(x, y); }
                    @Override public void close() {}
                });
                if (box[0] < 0 || box[1] < 0 || box[2] > 24 || box[3] > 24 || box[2] < 10) throw new AssertionError(i + " " + java.util.Arrays.toString(box));
            }
        });
        test("permisos deducidos del código", () -> {
            Path dir = Files.createTempDirectory("roboj"), src = dir.resolve("P.java");
            Files.writeString(src, "class P { void f() { roboj.device.Camera.takePhoto(p -> {}); roboj.device.Share.text(\"x\"); } }");
            ToolProvider.getSystemJavaCompiler().run(null, null, null, "-cp", "build/classes", "-d", dir.resolve("out").toString(), src.toString());
            eq(roboj.lower.Permission.usedBy(dir.resolve("out")).toString(), "[CAMERA]");
        });

        test("Java 25 convertido se comporta igual", AllTests::java25);
        test("el verificador encuentra lo que no existe en el teléfono", () -> {
            Path dir = Files.createTempDirectory("roboj");
            Path src = dir.resolve("Bad.java");
            Files.writeString(src, "class Bad { void f() { Thread.ofVirtual(); \"a\".isBlank(); java.util.List.of(1).getFirst(); } }");
            ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", dir.resolve("out").toString(), src.toString());
            var w = PhoneBuild.warnings(dir.resolve("out"));
            eq(w.size(), 1);
            eq(w.iterator().next(), "Bad.java:1  Thread.ofVirtual() no está disponible en los teléfonos. Usa Tasks.run(...).");
        });

        System.out.println(passed + " pruebas bien" + (failed > 0 ? ", " + failed + " con fallas" : ""));
        System.exit(failed > 0 ? 1 : 0);
    }

    private static void java25() throws Exception {
        Path dir = Files.createTempDirectory("roboj"), classes = dir.resolve("out"), jar = dir.resolve("app.jar");
        eq(ToolProvider.getSystemJavaCompiler().run(null, null, null, "--release", "25", "-encoding", "UTF-8", "-d", classes.toString(), "tests/java25/Java25.java"), 0);
        PhoneBuild.jar(classes, jar);
        String before = output(classes.toUri().toURL()), after = output(jar.toUri().toURL());
        eq(before.lines().count() > 30, true);
        eq(after, before);
    }

    private static String output(URL where) throws Exception {
        PrintStream console = System.out;
        var bytes = new ByteArrayOutputStream();
        try (var loader = new URLClassLoader(new URL[] {where}, ClassLoader.getPlatformClassLoader())) {
            System.setOut(new PrintStream(bytes, true, StandardCharsets.UTF_8));
            var main = Class.forName("Java25", true, loader).getMethod("main", String[].class);
            main.invoke(null, (Object) new String[0]);
        } finally {
            System.setOut(console);
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
