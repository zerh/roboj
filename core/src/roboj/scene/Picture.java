package roboj.scene;

import java.util.Arrays;
import roboj.platform.Bitmap;
import roboj.ui.Canvas;
import roboj.ui.Font;
import roboj.ui.Path;

/** What was drawn, written down: it can be compared with that of another frame, and drawn later. */
final class Picture {
    enum Op { SAVE, RESTORE, TRANSLATE, SCALE, ROTATE, ALPHA, CLIP, FILL, STROKE, LINE, POLYLINE, ARC, SHADOW, TEXT, IMAGE, PATH, AREA }

    private static final Op[] OPS = Op.values();

    private byte[] ops = new byte[32];
    private float[] numbers = new float[128];
    private int[] colors = new int[16];
    private Object[] objects = new Object[16];
    private int opCount, numberCount, colorCount, objectCount, drawn;
    /** Where the last thing drawn ends, and how many saves are open there. */
    private int endOp, endNumber, endDepth, depth;
    private Box bounds = Box.NONE;

    // ---- writing ----

    void state(Op op, float... values) {
        write(op, values);
        if (op == Op.SAVE) depth++;
        else if (op == Op.RESTORE) depth--;
    }

    void draw(Op op, Box where, int color, float... values) {
        write(op, values);
        if (colorCount == colors.length) colors = Arrays.copyOf(colors, colorCount * 2);
        colors[colorCount++] = color;
        drawn++;
        endOp = opCount;
        endNumber = numberCount;
        endDepth = depth;
        if (!where.empty()) bounds = bounds.with(where);
    }

    /** Forgets the state left ready for something that was not drawn here, which would make it look different. */
    void close() {
        opCount = endOp;
        numberCount = endNumber;
        for (int i = 0; i < endDepth; i++) write(Op.RESTORE, new float[0]);
    }

    void object(Object o) {
        if (objectCount == objects.length) objects = Arrays.copyOf(objects, objectCount * 2);
        objects[objectCount++] = o;
    }

    private void write(Op op, float[] values) {
        if (opCount == ops.length) ops = Arrays.copyOf(ops, opCount * 2);
        ops[opCount++] = (byte) op.ordinal();
        while (numberCount + values.length > numbers.length) numbers = Arrays.copyOf(numbers, numbers.length * 2);
        System.arraycopy(values, 0, numbers, numberCount, values.length);
        numberCount += values.length;
    }

    // ---- reading ----

    /** Nothing visible is drawn outside. */
    Box bounds() {
        return bounds;
    }

    boolean empty() {
        return drawn == 0 || bounds.empty();
    }

    /** The color, if it is only a rectangle that fills its bounds. */
    Integer solid() {
        if (drawn != 1) return null;
        for (int i = 0; i < opCount; i++) {
            Op op = OPS[ops[i]];
            if (op != Op.SAVE && op != Op.RESTORE && op != Op.TRANSLATE && op != Op.FILL) return null;
        }
        // The last four numbers and the radius belong to the rectangle, because no other operation follows it with numbers.
        return numbers[numberCount - 1] == 0 && bounds.equals(bounds.whole()) ? colors[0] : null;
    }

    void replay(Canvas c) {
        int n = 0, color = 0, o = 0;
        float[] v = numbers;
        for (int i = 0; i < opCount; i++) {
            switch (OPS[ops[i]]) {
                case SAVE -> c.save();
                case RESTORE -> c.restore();
                case TRANSLATE -> c.translate(v[n++], v[n++]);
                case SCALE -> c.scale(v[n++]);
                case ROTATE -> c.rotate(v[n++]);
                case ALPHA -> c.alpha(v[n++]);
                case CLIP -> c.clipRoundRect(v[n++], v[n++], v[n++], v[n++], v[n++]);
                case FILL -> c.fillRoundRect(v[n++], v[n++], v[n++], v[n++], v[n++], colors[color++]);
                case STROKE -> c.strokeRoundRect(v[n++], v[n++], v[n++], v[n++], v[n++], v[n++], colors[color++]);
                case LINE -> c.line(v[n++], v[n++], v[n++], v[n++], v[n++], colors[color++]);
                case POLYLINE -> c.polyline((float[]) objects[o++], v[n++], colors[color++]);
                case ARC -> c.arc(v[n++], v[n++], v[n++], v[n++], v[n++], v[n++], colors[color++]);
                case SHADOW -> c.shadow(v[n++], v[n++], v[n++], v[n++], v[n++], v[n++], colors[color++]);
                case TEXT -> c.text((String) objects[o++], v[n++], v[n++], (Font) objects[o++], colors[color++]);
                case IMAGE -> {
                    c.image((Bitmap) objects[o++], v[n++], v[n++], v[n++], v[n++]);
                    color++;
                }
                case PATH -> c.path((Path) objects[o++], v[n++], colors[color++]);
                case AREA -> c.fillPath((Path) objects[o++], colors[color++]);
            }
        }
    }

    boolean same(Picture p) {
        if (opCount != p.opCount || numberCount != p.numberCount || colorCount != p.colorCount || objectCount != p.objectCount) return false;
        for (int i = 0; i < opCount; i++) if (ops[i] != p.ops[i]) return false;
        for (int i = 0; i < numberCount; i++) if (numbers[i] != p.numbers[i]) return false;
        for (int i = 0; i < colorCount; i++) if (colors[i] != p.colors[i]) return false;
        for (int i = 0; i < objectCount; i++) {
            Object a = objects[i], b = p.objects[i];
            if (a != b && !(a instanceof float[] x && b instanceof float[] y ? Arrays.equals(x, y) : a.equals(b))) return false;
        }
        return true;
    }
}
