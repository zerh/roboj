package roboj.desktop;

import static roboj.signal.Signal.listSignal;
import static roboj.signal.Signal.signal;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import roboj.data.DataTests;
import roboj.device.Position;
import roboj.map.Shape;
import roboj.map.Tiles;
import roboj.platform.Texts;
import roboj.scene.Box;
import roboj.scene.Compositor;
import roboj.scene.Layer;
import roboj.scene.Matrix;
import roboj.signal.ListSignal;
import roboj.testing.FakePlatform;
import roboj.ui.App;
import roboj.ui.Button;
import roboj.ui.Canvas;
import roboj.ui.Column;
import roboj.ui.Dialog;
import roboj.ui.Divider;
import roboj.ui.Icon;
import roboj.ui.IconView;
import roboj.ui.ListView;
import roboj.ui.MapView;
import roboj.ui.Page;
import roboj.ui.Row;
import roboj.ui.Screen;
import roboj.ui.ScrollView;
import roboj.ui.Spinner;
import roboj.ui.Switch;
import roboj.ui.Text;
import roboj.ui.TextField;
import roboj.ui.UI;

/** Draws the same frames directly and with layers, and compares the pixels. */
public final class LayerTests {
    private LayerTests() {}

    private static final int W = 390, H = 700, DENSITY = 2;

    /** What Core Animation does on the iPhone, done with images. */
    private static final class ImageLayer implements Layer {
        final List<ImageLayer> inside = new ArrayList<>();
        private Matrix matrix;
        private float alpha = 1, radius;
        private Box clip, box;
        private BufferedImage picture;
        private Color solid;

        @Override public Layer create() { return new ImageLayer(); }

        @Override
        public void insert(Layer child, int index) {
            inside.remove(child);
            inside.add(index, (ImageLayer) child);
        }

        @Override
        public void remove(Layer child) {
            if (!inside.remove(child)) throw new AssertionError("it was not inside");
        }

        @Override
        public void place(Matrix m, float a) {
            matrix = m;
            alpha = a;
        }

        @Override
        public void clip(Box b, float r) {
            clip = b;
            radius = r;
        }

        @Override
        public void picture(Box b, Consumer<Canvas> content) {
            box = b;
            solid = null;
            picture = new BufferedImage((int) (b.width() * DENSITY), (int) (b.height() * DENSITY), BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = picture.createGraphics();
            g.scale(DENSITY, DENSITY);
            g.translate(-b.left(), -b.top());
            content.accept(new AwtCanvas(g));
            g.dispose();
        }

        @Override
        public void solid(Box b, int color) {
            box = b;
            picture = null;
            solid = new Color(color, true);
        }

        @Override
        public void clear() {
            picture = null;
            solid = null;
        }

        int count() {
            int n = 1;
            for (ImageLayer l : inside) n += l.count();
            return n;
        }

        long pixels() {
            long n = picture == null ? 0 : (long) picture.getWidth() * picture.getHeight();
            for (ImageLayer l : inside) n += l.pixels();
            return n;
        }

        void paint(Graphics2D g, float above) {
            AffineTransform t = g.getTransform();
            var shape = g.getClip();
            if (matrix != null) g.transform(new AffineTransform(matrix.a(), matrix.b(), matrix.c(), matrix.d(), matrix.tx(), matrix.ty()));
            if (clip != null) {
                g.clip(radius <= 0 ? new Rectangle2D.Float(clip.left(), clip.top(), clip.width(), clip.height())
                        : new RoundRectangle2D.Float(clip.left(), clip.top(), clip.width(), clip.height(), radius * 2, radius * 2));
            }
            float a = above * alpha;
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1, a)));
            if (solid != null) {
                g.setColor(solid);
                g.fill(new Rectangle2D.Float(box.left(), box.top(), box.width(), box.height()));
            }
            if (picture != null) {
                AffineTransform place = AffineTransform.getTranslateInstance(box.left(), box.top());
                place.scale(1.0 / DENSITY, 1.0 / DENSITY);
                g.drawImage(picture, place, null);
            }
            for (ImageLayer l : inside) l.paint(g, a);
            g.setTransform(t);
            g.setClip(shape);
        }
    }

    /** A phone seen both ways at once. */
    private static final class Both {
        final FakePlatform phone;
        final UI ui;
        final ImageLayer root = new ImageLayer();
        final Compositor compositor;
        double now;

        Both(boolean ios, String css, Page first) {
            Texts real = Fonts::width;
            phone = new FakePlatform() {
                @Override
                public Texts texts() {
                    return real;
                }

                @Override
                public roboj.platform.Images images() {
                    return AwtBitmap::decode;
                }
            };
            phone.ios = ios;
            ui = new UI(phone, css, false);
            ui.resize(W, H, 20, 10);
            ui.start(new App() {
                @Override
                public Page start() {
                    return first;
                }
            });
            compositor = new Compositor(root, real, DENSITY);
            for (int i = 0; i < 40; i++) frame(10);
        }

        void frame(double millis) {
            now += millis;
            compositor.show(W, H, c -> ui.frame(c, now));
        }

        /** Until everything that was loading has arrived. */
        void settle() {
            for (int i = 0; i < 15; i++) {
                phone.finishBackgroundWork();
                frame(16);
            }
        }

        /** Percentage of pixels that are clearly different. */
        double difference(String name) throws Exception {
            BufferedImage a = image(), b = image();
            Graphics2D g = a.createGraphics();
            g.scale(DENSITY, DENSITY);
            ui.frame(new AwtCanvas(g), now);
            Graphics2D h = b.createGraphics();
            h.scale(DENSITY, DENSITY);
            AwtCanvas.hints(h);
            root.paint(h, 1);
            int[] x = a.getRGB(0, 0, a.getWidth(), a.getHeight(), null, 0, a.getWidth()), y = b.getRGB(0, 0, a.getWidth(), a.getHeight(), null, 0, a.getWidth());
            int different = 0;
            for (int i = 0; i < x.length; i++) {
                int worst = 0;
                for (int s = 0; s <= 16; s += 8) worst = Math.max(worst, Math.abs((x[i] >> s & 255) - (y[i] >> s & 255)));
                if (worst > 24) different++;
            }
            String folder = System.getProperty("roboj.layers");
            if (folder != null) {
                ImageIO.write(a, "png", new File(folder, name + "-direct.png"));
                ImageIO.write(b, "png", new File(folder, name + "-layers.png"));
            }
            return different * 100.0 / x.length;
        }

        private static BufferedImage image() {
            return new BufferedImage(W * DENSITY, H * DENSITY, BufferedImage.TYPE_INT_RGB);
        }

        void same(String name, double limit) throws Exception {
            double d = difference(name);
            if (d > limit) throw new AssertionError(name + ": " + d + "% of the pixels are different");
        }

        void tap(float x, float y) {
            ui.pointer(UI.Pointer.DOWN, x, y, now, false);
            ui.pointer(UI.Pointer.UP, x, y, now + 30, false);
        }
    }

    private static final String CSS = """
        .bar { padding: 12 16; background: var(--surface); box-shadow: 0 4 16 rgb(0 0 0 / 0.2); }
        ListView { padding: 12 16; gap: 8; border-radius: 24; }
        .card { padding: 14; background: var(--surface); border: 1px solid var(--border); border-radius: 12; transition: transform 200ms linear; }
        .card:active { transform: scale(0.9); }
        .half { opacity: 0.5; } .turn { transform: rotate(8deg); width: 200; }
        .page { padding: 16; gap: 12; }
        .loop { width: 60; height: 60; background: red; animation: go 400ms linear infinite alternate; }
        @keyframes go { from { transform: translateX(0) } to { transform: translateX(120); opacity: 0.2 } }
        """;

    private static final class Rows extends Screen {
        final ListSignal<Integer> rows = listSignal(IntStream.range(0, 200).boxed().toArray(Integer[]::new));

        Rows() {
            title("Products");
            add(new Row(new Text("Header"), new Button("Open", () -> {})).addClass("bar"),
                    new ListView<>(rows, i -> i, i -> new Row(new IconView(Icon.CART), new Text("Row number " + i).grow(), new Text("" + i * 7)).addClass("card").onTap(() -> {})),
                    new Row(new Text("Footer"), new Spinner()).addClass("bar"));
        }
    }

    private static final class Opener extends Screen {
        Opener() {
            title("First");
            add(new Row(new Text("Go"), new Button("Open", () -> navigate(new Mixed()))).addClass("bar"), new Row(new Text("Footer"), new Spinner()).addClass("bar"));
        }
    }

    private static final class Mixed extends Screen {
        Mixed() {
            title("Mixed");
            Column tall = new Column();
            tall.addClass("page");
            tall.add(new Text("Half").addClass("card").addClass("half"), new Text("Turned").addClass("card").addClass("turn"), new Column().addClass("loop"),
                    new Column(new Row(new Text("Inside")).addClass("half")).addClass("card").addClass("half"), new TextField("Name"), new Switch("On").bind(signal(true)));
            for (int i = 0; i < 120; i++) tall.add(new Row(new Text("Line " + i).grow(), new IconView(Icon.HEART)), new Divider());
            add(new ScrollView(tall));
        }
    }

    private static void eq(Object actual, Object expected) {
        if (!actual.equals(expected)) throw new AssertionError("expected " + expected + " but got " + actual);
    }

    public static void all(DataTests.Runner on) {
        on.test("layers: a list looks the same while it scrolls, and only new rows are drawn", () -> {
            Both b = new Both(true, CSS, new Rows());
            b.same("list", 0.02);
            int drawn = 0, frames = 0;
            for (int i = 0; i < 60; i++) {
                b.ui.wheel(200, 400, 11);
                b.frame(16);
                // The spinner turns, and that is one picture in each frame.
                drawn += b.compositor.drawn() - 1;
                frames++;
                if (i % 12 == 0) b.same("list-" + i, 0.02);
            }
            if (drawn > 15) throw new AssertionError(drawn + " pictures in " + frames + " frames");
            if (b.root.count() > 60) throw new AssertionError(b.root.count() + " layers");
            for (int i = 0; i < 100; i++) b.frame(16);
            b.same("list-end", 0.02);
        });
        on.test("layers: pressing, transforms, opacity and keyframes look the same", () -> {
            Both b = new Both(false, CSS, new Mixed());
            for (int i = 0; i < 5; i++) {
                b.frame(70);
                // Turned and scaled pictures are resampled, so their edges are a little softer.
                b.same("mixed-" + i, 0.35);
            }
            for (int i = 0; i < 40; i++) {
                b.ui.wheel(200, 400, 93);
                b.frame(16);
            }
            b.same("mixed-scrolled", 0.35);
            if (b.root.pixels() > 4L * W * H * DENSITY * DENSITY) throw new AssertionError("too much memory: " + b.root.pixels());
            Both list = new Both(true, CSS, new Rows());
            list.ui.pointer(UI.Pointer.DOWN, 150, 250, list.now, false);
            for (int i = 0; i < 12; i++) list.frame(16);
            list.same("pressed", 0.35);
        });
        on.test("layers: changing screens and dialogs look the same, and are drawn once", () -> {
            for (boolean ios : new boolean[] {true, false}) {
                Both p = new Both(ios, CSS, new Opener());
                p.tap(120, 100);
                p.frame(16);
                int drawn = 0;
                for (int i = 0; i < 30; i++) {
                    p.frame(16);
                    if (i > 0 && p.ui.pages().size() == 2) drawn += p.compositor.drawn();
                    if (i % 6 == 0) p.same("push-" + ios + i, 1.2);
                }
                // The spinner of the page behind in each frame, and a switch that settles.
                if (drawn > 40) throw new AssertionError(drawn + " pictures in a change of screen");
                p.ui.back();
                for (int i = 0; i < 60; i++) p.frame(16);
                p.same("back-" + ios, 0.02);
                Dialog.confirm("Delete this?", () -> {});
                for (int i = 0; i < 30; i++) {
                    p.frame(16);
                    if (i % 5 == 0) p.same("dialog-" + ios + i, 1.2);
                }
                int layers = p.root.count();
                p.ui.back();
                for (int i = 0; i < 40; i++) p.frame(16);
                p.same("closed-" + ios, 0.02);
                if (p.root.count() >= layers) throw new AssertionError("the dialog left layers behind");
            }
        });
        on.test("layers: a still screen draws nothing again", () -> {
            Both b = new Both(true, CSS, new Screen() {{
                title("Still");
                add(new Text("One"), new Button("Two", () -> {}));
            }});
            b.frame(16);
            eq(b.compositor.drawn(), 0);
            b.ui.dark(true);
            b.frame(16);
            if (b.compositor.drawn() == 0) throw new AssertionError("the dark theme was not drawn");
            // The button is changing color, so it has its own layer, moved to exact pixels.
            b.same("dark", 0.2);
        });
        on.test("layers: a map looks the same while it moves, and is not drawn again", () -> {
            Position center = new Position(18.4861, -69.9312);
            MapView map = new MapView(center, 14).add(new Tiles(LayerTests::tile, "Test").zooms(0, 16))
                    .add(Shape.circle(center, 700)).add(Shape.line(List.of(center, new Position(18.5, -69.92), new Position(18.49, -69.9))).stroke("red", 6))
                    .marker(center, new IconView(Icon.PIN).style("color: #006af5; width: 40; height: 40")).grow();
            Both b = new Both(true, CSS, new Screen() {{
                title("Map");
                add(map);
            }});
            b.settle();
            b.same("map", 0.6);
            b.ui.pointer(UI.Pointer.DOWN, 200, 400, b.now, false);
            for (int i = 1; i < 10; i++) {
                b.ui.pointer(UI.Pointer.MOVE, 200 + i * 7.3f, 400 + i * 3.1f, b.now, false);
                b.frame(16);
            }
            b.settle();
            int drawn = 0;
            for (int i = 10; i < 20; i++) {
                b.ui.pointer(UI.Pointer.MOVE, 200 + i * 1.3f, 400 + i * 1.1f, b.now, false);
                b.frame(16);
                drawn += b.compositor.drawn();
            }
            b.same("map-moved", 0.6);
            if (drawn > 12) throw new AssertionError(drawn + " pictures in 10 frames");
            // Between two zooms, the tiles are resampled in both ways and differ a little in their edges.
            b.ui.pointer(UI.Pointer.DOWN, 1, 300, 400, b.now, false);
            for (int i = 1; i < 12; i++) {
                b.ui.pointer(UI.Pointer.MOVE, 1, 300 + i * 3, 400, b.now, false);
                b.frame(16);
            }
            b.settle();
            b.same("map-zoomed", 2);
        });
    }

    /** A square with its border and its numbers, to notice if one is out of place. */
    private static byte[] tile(int z, int x, int y) throws java.io.IOException {
        BufferedImage i = new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = i.createGraphics();
        g.setColor(new Color(210 + (x * 7 + y * 13) % 40, 225, 200 + (x * 11 + y * 5) % 50));
        g.fillRect(0, 0, 256, 256);
        g.setColor(Color.GRAY);
        g.drawRect(0, 0, 255, 255);
        g.drawString(z + "/" + x + "/" + y, 90, 130);
        var out = new java.io.ByteArrayOutputStream();
        ImageIO.write(i, "png", out);
        return out.toByteArray();
    }
}
