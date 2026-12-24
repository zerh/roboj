package roboj.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Supplier;
import roboj.anim.Curve;
import roboj.anim.Physics;
import roboj.device.Links;
import roboj.device.Position;
import roboj.map.Camera;
import roboj.map.Shape;
import roboj.map.TileBoard;
import roboj.map.Tiles;
import roboj.platform.Words;
import roboj.signal.Signal;

/**
 * A map that moves with one finger and zooms with two.
 *
 * <pre>
 * new MapView(new Position(18.4861, -69.9312), 13)
 *     .add(new Tiles("https://tile.openstreetmap.org/{z}/{x}/{y}.png", "© OpenStreetMap contributors"))
 *     .marker(shop, new IconView(Icon.PIN))
 *     .grow()
 * </pre>
 */
public class MapView extends Fluent<MapView> implements Movable {
    private static final ScheduledExecutorService LATER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "roboj-map");
        t.setDaemon(true);
        return t;
    });

    private static final class Marker {
        final Component view;
        Position place;
        boolean centered;

        Marker(Component view, Position place, boolean centered) {
            this.view = view;
            this.place = place;
            this.centered = centered;
        }
    }

    private final Camera camera;
    private final List<TileBoard> boards = new ArrayList<>();
    private final List<Shape> shapes = new ArrayList<>();
    private List<Shape> live = List.of();
    private final List<Marker> markers = new ArrayList<>();
    private final Row credits = new Row().addClass("map-credits");
    private final Text offline = new Text(Words.say("Sin conexión", "No connection")).addClass("map-offline");
    private Consumer<Position> tapped;
    private Runnable moved;
    private Animation moving;
    private Runnable whenPlaced;
    private boolean retrying;
    private final Signal<Boolean> problem = Signal.signal(false);

    public MapView(Position center, double zoom) {
        camera = new Camera(center, zoom);
        addChild(0, credits);
        addChild(1, offline);
        offline.visible(problem::get);
    }

    // ---- what it shows ----

    /** Tiles go below, in the order they are added. */
    public MapView add(Tiles tiles) {
        boards.add(new TileBoard(tiles, this::repaint));
        Text who = new Text(tiles.attribution()).addClass("map-credit");
        if (tiles.link() != null) who.onTap(() -> Links.open(tiles.link()));
        credits.add(who);
        return this;
    }

    public MapView add(Shape shape) {
        shapes.add(shape);
        repaint();
        return this;
    }

    public MapView remove(Shape shape) {
        shapes.remove(shape);
        repaint();
        return this;
    }

    /** Shapes that change with the signals they read. */
    public MapView shapes(Supplier<List<Shape>> which) {
        bind(() -> {
            live = List.copyOf(which.get());
            repaint();
        });
        return this;
    }

    /** Any component, with the middle of its bottom edge on the place, like a pin. */
    public MapView marker(Position place, Component view) {
        return put(new Marker(view, place, false));
    }

    /** A marker that moves with the signals it reads. Without a place, it is not seen. */
    public MapView marker(Supplier<Position> place, Component view) {
        return follow(new Marker(view, null, false), place);
    }

    /** The blue dot, with its margin of error. {@code place} usually comes from {@code Location.watch}. */
    public MapView location(Supplier<Position> place) {
        shapes(() -> {
            Position p = place.get();
            return p == null || p.accuracy() <= 0 ? List.of() : List.of(Shape.circle(p, p.accuracy()).fill("rgba(0, 106, 245, 0.15)").stroke("rgba(0, 106, 245, 0.35)", 1));
        });
        Component dot = new Row().addClass("map-location").label(Words.say("Tu ubicación", "Your location"));
        return follow(new Marker(dot, null, true), place);
    }

    public MapView removeMarker(Component view) {
        markers.removeIf(m -> m.view == view);
        removeChild(view);
        return this;
    }

    private MapView put(Marker m) {
        markers.add(m);
        addChild(children.size() - 2, m.view); // The credits stay on top.
        return this;
    }

    private MapView follow(Marker m, Supplier<Position> place) {
        put(m);
        bind(() -> {
            m.place = place.get();
            arrangeMarkers();
            repaint();
        });
        return this;
    }

    // ---- where it looks ----

    public Position center() {
        return camera.center();
    }

    public double zoom() {
        return camera.zoom();
    }

    /** The least and the most that people can zoom. By default, 0 and 20. */
    public MapView zooms(double min, double max) {
        camera.limits(min, max);
        return this;
    }

    /** Goes to a place without changing the zoom. */
    public MapView moveTo(Position place) {
        return moveTo(place, camera.zoom());
    }

    public MapView moveTo(Position place, double zoom) {
        if (w <= 0 || ui == null || ui.lessMotion()) {
            stop();
            camera.look(place, zoom);
            changed();
            return this;
        }
        stop();
        double from = camera.zoom();
        float[] away = camera.project(place);
        // Far away there is nothing to see on the way: it goes straight there.
        if (Math.hypot(away[0] - w / 2, away[1] - h / 2) > Math.max(w, h) * 4) {
            camera.look(place, zoom);
            changed();
            return this;
        }
        moving = ui.animate(420, 0, Curve.EASE_OUT, v -> {
            // Where the place should be at this moment: from where it was to the center.
            camera.look(place, from + (zoom - from) * v);
            camera.drag((float) ((away[0] - w / 2) * (1 - v)), (float) ((away[1] - h / 2) * (1 - v)));
            changed();
        }, () -> moving = null);
        return this;
    }

    /** Shows all the places at once. */
    public MapView fit(List<Position> places) {
        if (w <= 0) {
            whenPlaced = () -> camera.look(Camera.middle(places), camera.zoomFor(places, 56));
            return this;
        }
        return moveTo(Camera.middle(places), camera.zoomFor(places, 56));
    }

    /** Runs with the place that was tapped, unless a marker or a shape was there. */
    public MapView onTap(Consumer<Position> action) {
        tapped = action;
        return this;
    }

    /** Runs each time the map moves. */
    public MapView onMove(Runnable action) {
        moved = action;
        return this;
    }

    private void stop() {
        if (moving != null) moving.cancel();
        moving = null;
    }

    private void changed() {
        arrangeMarkers();
        if (moved != null) moved.run();
        repaint();
    }

    // ---- fingers ----

    @Override
    public void grab() {
        stop();
    }

    @Override
    public void drag(float dx, float dy) {
        camera.drag(dx, dy);
        changed();
    }

    @Override
    public void pinch(float factor, float px, float py) {
        camera.zoomAt(camera.zoom() + Math.log(factor) / Math.log(2), px, py);
        changed();
    }

    @Override
    public void release(float vx, float vy) {
        double speed = Math.hypot(vx, vy);
        if (speed < 80) return;
        double top = Math.min(1, 4000 / speed);
        Physics.Friction x = new Physics.Friction(0.05, 0, vx * top), y = new Physics.Friction(0.05, 0, vy * top);
        double seconds = 1.6;
        float[] last = {0, 0};
        moving = ui.animate(seconds * 1000, 0, Curve.LINEAR, v -> {
            float nx = (float) x.x(v * seconds), ny = (float) y.x(v * seconds);
            camera.drag(nx - last[0], ny - last[1]);
            last[0] = nx;
            last[1] = ny;
            changed();
        }, () -> moving = null);
    }

    @Override
    public void doubleTap(float px, float py) {
        stop();
        double from = camera.zoom();
        moving = ui.animate(260, 0, Curve.EASE_OUT, v -> {
            camera.zoomAt(from + v, px, py);
            changed();
        }, () -> moving = null);
    }

    @Override
    public void wheel(float px, float py, float dy) {
        stop();
        camera.zoomAt(camera.zoom() - dy / 240, px, py);
        changed();
    }

    @Override
    boolean tappable() {
        return true;
    }

    @Override
    void tapped(float px, float py) {
        List<Shape> all = all();
        for (int i = all.size() - 1; i >= 0; i--) {
            Shape s = all.get(i);
            float[] o = s.origin(camera);
            if (s.tap() == null || !s.touches(px - o[0], py - o[1])) continue;
            s.tap().run();
            return;
        }
        if (tapped != null) tapped.accept(camera.at(px, py));
        super.tapped(px, py);
    }

    // ---- layout ----

    @Override
    void unmount() {
        stop();
        super.unmount();
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        for (Marker m : markers) m.view.layout(INF, false, INF, false);
        credits.layout(availW, false, INF, false);
        offline.layout(availW, false, INF, false);
        contentW = availW;
        contentH = availH >= INF ? 240 : availH;
    }

    @Override
    void arrange() {
        camera.resize(w, h);
        if (whenPlaced != null && w > 0) {
            whenPlaced.run();
            whenPlaced = null;
        }
        credits.x = w - credits.w;
        credits.y = h - credits.h;
        offline.x = (w - offline.w) / 2;
        offline.y = 12;
        arrangeMarkers();
    }

    private void arrangeMarkers() {
        for (Marker m : markers) {
            Component c = m.view;
            float[] p = m.place == null ? null : camera.project(m.place);
            // Without a place, far from where anyone can see or touch it.
            c.x = p == null ? -INF : p[0] - c.w / 2;
            c.y = p == null ? -INF : p[1] - (m.centered ? c.h / 2 : c.h);
        }
    }

    // ---- drawing ----

    private List<Shape> all() {
        List<Shape> out = new ArrayList<>(shapes);
        out.addAll(live);
        return out;
    }

    private int color(String css) {
        return ui.theme.written(css);
    }

    @Override
    void paintContent(Canvas c) {
        c.save();
        c.clipRoundRect(0, 0, w, h, visual(Prop.BORDER_RADIUS, 0f));
        boolean missing = false;
        for (TileBoard b : boards) {
            b.paint(c, camera, ui.theme.dark());
            missing |= b.missing();
        }
        for (Shape s : all()) paint(c, s);
        c.restore();
        if (missing) retry();
        if (missing != problem.peek()) {
            boolean now = missing;
            ui.platform.window().run(() -> problem.set(now)); // Not in the middle of a frame.
        }
    }

    private void paint(Canvas c, Shape s) {
        Path path = s.path(camera);
        float[] o = s.origin(camera);
        c.save();
        c.translate(o[0], o[1]);
        c.beginLayer(s);
        if (s.fill() != null) c.fillPath(path, color(s.fill()));
        if (s.stroke() != null && s.width() > 0) c.path(path, s.width(), color(s.stroke()));
        c.endLayer();
        c.restore();
    }

    @Override
    void paintChildren(Canvas c) {
        c.save();
        c.clipRoundRect(0, 0, w, h, visual(Prop.BORDER_RADIUS, 0f));
        for (Marker m : markers) {
            Component v = m.view;
            if (v.x + v.w > -40 && v.y + v.h > -40 && v.x < w + 40 && v.y < h + 40) v.paint(c);
        }
        credits.paint(c);
        offline.paint(c);
        c.restore();
    }

    /** Without connection nothing else would make it try again. */
    private void retry() {
        if (retrying) return;
        retrying = true;
        var window = ui.platform.window();
        LATER.schedule(() -> window.run(() -> {
            retrying = false;
            repaint();
        }), boards.get(0).retryIn() + 100, TimeUnit.MILLISECONDS);
    }

    @Override
    String role() {
        return null;
    }
}
