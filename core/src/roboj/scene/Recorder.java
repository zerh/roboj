package roboj.scene;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import roboj.platform.Bitmap;
import roboj.platform.Texts;
import roboj.scene.Picture.Op;
import roboj.ui.Canvas;
import roboj.ui.Font;
import roboj.ui.Path;

/** A canvas that draws nothing: it writes down the frame, separated into what moves by itself and what does not. */
final class Recorder implements Canvas {
    /** What a {@code restore} returns to. */
    private record State(int live, Matrix matrix, float alpha, int clips, Box limit) {}

    /** A state operation still in effect: if the picture is cut in two, the second one needs it too. */
    private record Live(Op op, float... values) {}

    private static final Box EVERYWHERE = new Box(-1e6f, -1e6f, 1e6f, 1e6f);

    /** The inside of a layer being drawn. */
    private static final class Pen {
        final Object owner;
        final List<Item> items = new ArrayList<>();
        final List<Live> live = new ArrayList<>();
        final List<Item.Clip> clips = new ArrayList<>();
        final Deque<State> saved = new ArrayDeque<>();
        Matrix matrix = Matrix.NONE;
        float alpha = 1;
        Box limit = EVERYWHERE;
        Picture picture;

        Pen(Object owner) {
            this.owner = owner;
        }

        void state(Op op, float... values) {
            live.add(new Live(op, values));
            if (picture != null) picture.state(op, values);
        }

        Picture picture() {
            if (picture == null) {
                picture = new Picture();
                for (Live l : live) picture.state(l.op, l.values);
            }
            return picture;
        }

        /** Ends the current picture: what comes next goes on top of something else. */
        void cut() {
            if (picture == null) return;
            picture.close();
            if (!picture.empty()) items.add(new Item.Drawn(picture));
            picture = null;
        }

        void add(Item.Moving m) {
            cut();
            List<Item> to = items;
            for (Item.Clip clip : clips) {
                Item last = to.isEmpty() ? null : to.get(to.size() - 1);
                if (last instanceof Item.Clipped c && c.clip().equals(clip)) {
                    to = c.items();
                    continue;
                }
                Item.Clipped c = new Item.Clipped(clip, new ArrayList<>());
                to.add(c);
                to = c.items();
            }
            to.add(m);
        }
    }

    private final Texts texts;
    private final Deque<Pen> outer = new ArrayDeque<>();
    private Pen pen = new Pen(null);

    Recorder(Texts texts) {
        this.texts = texts;
    }

    List<Item> finish() {
        pen.cut();
        return pen.items;
    }

    // ---- layers ----

    @Override
    public void beginLayer(Object owner) {
        outer.push(pen);
        pen = new Pen(owner);
    }

    @Override
    public void endLayer() {
        pen.cut();
        Pen done = pen;
        pen = outer.pop();
        if (!done.items.isEmpty()) pen.add(new Item.Moving(done.owner, pen.matrix, pen.alpha, done.items));
    }

    // ---- state ----

    @Override
    public void save() {
        pen.saved.push(new State(pen.live.size(), pen.matrix, pen.alpha, pen.clips.size(), pen.limit));
        pen.state(Op.SAVE);
    }

    @Override
    public void restore() {
        State s = pen.saved.pop();
        pen.live.subList(s.live, pen.live.size()).clear();
        pen.clips.subList(s.clips, pen.clips.size()).clear();
        pen.matrix = s.matrix;
        pen.alpha = s.alpha;
        pen.limit = s.limit;
        if (pen.picture != null) pen.picture.state(Op.RESTORE);
    }

    @Override
    public void translate(float x, float y) {
        pen.matrix = pen.matrix.translate(x, y);
        pen.state(Op.TRANSLATE, x, y);
    }

    @Override
    public void scale(float s) {
        pen.matrix = pen.matrix.scale(s);
        pen.state(Op.SCALE, s);
    }

    @Override
    public void rotate(float degrees) {
        pen.matrix = pen.matrix.rotate(degrees);
        pen.state(Op.ROTATE, degrees);
    }

    @Override
    public void alpha(float a) {
        pen.alpha *= a;
        pen.state(Op.ALPHA, a);
    }

    @Override
    public void clipRoundRect(float x, float y, float w, float h, float radius) {
        Box box = pen.matrix.box(Box.of(x, y, w, h));
        pen.clips.add(new Item.Clip(box, radius));
        pen.limit = pen.limit.and(box);
        pen.state(Op.CLIP, x, y, w, h, radius);
    }

    // ---- drawing ----

    private Box where(float x, float y, float w, float h, float around) {
        return pen.matrix.box(Box.of(x, y, w, h).grow(around, around)).and(pen.limit);
    }

    @Override
    public void fillRoundRect(float x, float y, float w, float h, float radius, int color) {
        if (color >>> 24 != 0) pen.picture().draw(Op.FILL, where(x, y, w, h, 0), color, x, y, w, h, radius);
    }

    @Override
    public void strokeRoundRect(float x, float y, float w, float h, float radius, float width, int color) {
        pen.picture().draw(Op.STROKE, where(x, y, w, h, width / 2), color, x, y, w, h, radius, width);
    }

    @Override
    public void line(float x1, float y1, float x2, float y2, float width, int color) {
        pen.picture().draw(Op.LINE, where(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x2 - x1), Math.abs(y2 - y1), width), color, x1, y1, x2, y2, width);
    }

    @Override
    public void polyline(float[] points, float width, int color) {
        Box b = null;
        for (int i = 0; i + 1 < points.length; i += 2) b = include(b, points[i], points[i + 1]);
        if (b == null) return;
        pen.picture().draw(Op.POLYLINE, where(b.left(), b.top(), b.width(), b.height(), width), color, width);
        pen.picture().object(points.clone());
    }

    @Override
    public void arc(float cx, float cy, float radius, float start, float sweep, float width, int color) {
        pen.picture().draw(Op.ARC, where(cx - radius, cy - radius, radius * 2, radius * 2, width), color, cx, cy, radius, start, sweep, width);
    }

    @Override
    public void shadow(float x, float y, float w, float h, float radius, float blur, int color) {
        pen.picture().draw(Op.SHADOW, where(x, y, w, h, blur * 2), color, x, y, w, h, radius, blur);
    }

    @Override
    public void text(String text, float x, float y, Font font, int color) {
        if (text.isEmpty()) return;
        float size = font.size();
        // Accents, tails and slanted letters go a little beyond what is measured.
        pen.picture().draw(Op.TEXT, where(x, y - size * 1.2f, texts.width(text, font), size * 1.7f, size * 0.3f), color, x, y);
        pen.picture().object(text);
        pen.picture().object(font);
    }

    @Override
    public void image(Bitmap bitmap, float x, float y, float w, float h) {
        pen.picture().draw(Op.IMAGE, where(x, y, w, h, 0), 0, x, y, w, h);
        pen.picture().object(bitmap);
    }

    @Override
    public void path(Path path, float width, int color) {
        Box b = around(path);
        if (b == null) return;
        pen.picture().draw(Op.PATH, where(b.left(), b.top(), b.width(), b.height(), width), color, width);
        pen.picture().object(path);
    }

    @Override
    public void fillPath(Path path, int color) {
        Box b = around(path);
        if (b == null || color >>> 24 == 0) return;
        pen.picture().draw(Op.AREA, where(b.left(), b.top(), b.width(), b.height(), 0), color);
        pen.picture().object(path);
    }

    /** Null if it has no points. */
    private static Box around(Path path) {
        Box[] b = new Box[1];
        path.replay(new Path.Sink() {
            @Override public void move(float x, float y) { b[0] = include(b[0], x, y); }
            @Override public void line(float x, float y) { b[0] = include(b[0], x, y); }
            @Override public void cubic(float x1, float y1, float x2, float y2, float x, float y) { b[0] = include(include(include(b[0], x1, y1), x2, y2), x, y); }
            @Override public void close() {}
        });
        return b[0];
    }

    private static Box include(Box b, float x, float y) {
        return b == null ? new Box(x, y, x, y) : new Box(Math.min(b.left(), x), Math.min(b.top(), y), Math.max(b.right(), x), Math.max(b.bottom(), y));
    }
}
