package roboj.ui;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import roboj.platform.Services;

/**
 * A drawing of {@code res/}, in SVG. It is read once, and is sharp at any size:
 *
 * <pre>new SvgView("logo.svg").style("width: 120");</pre>
 *
 * It draws shapes, outlines, groups, plain colors and opacity. {@link #problems} says what a file has that it does not
 * draw, such as gradients or text, and {@code roboj check} looks at all of them.
 */
public final class Svg {
    /** An outline with its colors. Zero draws nothing. {@code ids} are those of the groups where it is and its own. */
    record Shape(Path path, int fill, float width, int stroke, boolean currentFill, boolean currentStroke, List<String> ids) {}

    private static final Map<String, Svg> READ = new HashMap<>();

    static {
        Services.onInstall(READ::clear);
    }

    private final float[] box;
    private final List<Shape> shapes;
    private final List<String> problems;

    Svg(float[] box, List<Shape> shapes, List<String> problems) {
        this.box = box;
        this.shapes = shapes;
        this.problems = problems;
    }

    /** The simulator reads them again on reload. */
    static void clearCache() {
        READ.clear();
    }

    /** {@code name} is a file of {@code res/}. */
    public static Svg of(String name) {
        Svg ready = READ.get(name);
        if (ready != null) return ready;
        byte[] data = Services.platform().resources().read(name);
        if (data == null) throw new IllegalArgumentException("There is no " + name + " in res/");
        try {
            Svg made = read(new String(data, StandardCharsets.UTF_8));
            READ.put(name, made);
            return made;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(name + ", " + e.getMessage(), e);
        }
    }

    /** From the text of a file, such as one that came from the internet. */
    public static Svg read(String text) {
        return new SvgReader(text).read();
    }

    /** The size that it was drawn with. */
    public float width() {
        return box[2];
    }

    public float height() {
        return box[3];
    }

    /** What the file has that is not drawn. */
    public List<String> problems() {
        return problems;
    }

    /** As large as it fits, in the middle. {@code color} is the one of what the file draws with {@code currentColor}. */
    public void draw(Canvas c, float w, float h, int color) {
        float scale = Math.min(w / box[2], h / box[3]);
        c.save();
        c.translate((w - box[2] * scale) / 2, (h - box[3] * scale) / 2);
        c.scale(scale);
        c.translate(-box[0], -box[1]);
        for (Shape s : shapes) {
            int fill = s.currentFill ? with(color, s.fill) : s.fill, stroke = s.currentStroke ? with(color, s.stroke) : s.stroke;
            if (fill >>> 24 != 0) c.fillPath(s.path, fill);
            if (stroke >>> 24 != 0) c.path(s.path, s.width, stroke);
        }
        c.restore();
    }

    /** That color, with the opacity that the file asks for. */
    private static int with(int color, int opacity) {
        return Math.round((color >>> 24) * (opacity >>> 24) / 255f) << 24 | color & 0xFFFFFF;
    }

    List<Shape> shapes() {
        return shapes;
    }
}
