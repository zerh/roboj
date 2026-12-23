package roboj.ui;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import roboj.device.Http;
import roboj.device.Photo;
import roboj.platform.Bitmap;

/**
 * Imagen de {@code res/}, de internet o de la cámara. Con solo {@code width} o {@code height}
 * conserva su proporción; con ambos, {@code object-fit} decide si se recorta o se encaja.
 */
public class Image extends Component {
    private static final int MAX_SIDE = 1600;
    private static final Map<String, Bitmap> CACHE = new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
            return size() > 40;
        }
    };

    private Bitmap bitmap;
    private Object loading;
    private boolean missing;

    /** {@code source} es un archivo de {@code res/} o una dirección {@code https://}. */
    public Image(String source, String description) {
        label(description);
        bind(() -> load(source));
    }

    /** Una foto que puede cambiar. Con nulo no se dibuja nada. */
    public Image(Supplier<Photo> photo, String description) {
        label(description);
        bind(() -> load(photo.get()));
    }

    private void load(Object source) {
        loading = source;
        missing = false;
        if (source == null) {
            show(source, null);
            return;
        }
        Bitmap ready = source instanceof String s ? CACHE.get(s) : null;
        if (ready != null) {
            show(source, ready);
            return;
        }
        var platform = ui.platform;
        Tasks.background(() -> {
            Bitmap decoded = null;
            try {
                byte[] data = switch (source) {
                    case Photo p -> p.data();
                    case String s when s.startsWith("http") -> Http.send("GET", s, null);
                    case String s -> platform.resources().read(s);
                    default -> null;
                };
                if (data != null) decoded = platform.images().decode(data, MAX_SIDE);
            } catch (Exception e) {
                System.err.println("RoboJ: no pude cargar la imagen: " + e.getMessage());
            }
            Bitmap result = decoded;
            platform.window().run(() -> {
                if (result != null && source instanceof String s) CACHE.put(s, result);
                show(source, result);
            });
        });
    }

    private void show(Object source, Bitmap b) {
        if (loading != source) return; // Mientras cargaba se pidió otra.
        bitmap = b;
        missing = b == null && source != null;
        invalidate();
    }

    /** La recarga del simulador vuelve a leer las imágenes. */
    static void clearCache() {
        CACHE.clear();
    }

    @Override
    String typeName() {
        return "Image";
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        if (bitmap == null) {
            contentW = missing ? 48 : 0;
            contentH = missing ? 48 : 0;
            return;
        }
        float ratio = (float) bitmap.height() / bitmap.width();
        contentW = fillW ? availW : fillH && availH < INF ? Math.min(availW, availH / ratio) : Math.min(availW, bitmap.width());
        contentH = contentW * ratio;
    }

    @Override
    void paintContent(Canvas c) {
        float iw = innerW(), ih = innerH();
        if (bitmap == null) {
            if (missing && Math.min(iw, ih) > 20) IconView.draw(c, Icon.IMAGE, insetX() + iw / 2 - 12, insetY() + ih / 2 - 12, 24, ui.theme.color("--muted"));
            return;
        }
        float sx = iw / bitmap.width(), sy = ih / bitmap.height();
        float s = style.word(Prop.OBJECT_FIT, "cover").equals("cover") ? Math.max(sx, sy) : Math.min(sx, sy);
        float dw = bitmap.width() * s, dh = bitmap.height() * s;
        c.save();
        c.clipRoundRect(insetX(), insetY(), iw, ih, Math.min(visual(Prop.BORDER_RADIUS, 0f), Math.min(iw, ih) / 2));
        c.image(bitmap, insetX() + (iw - dw) / 2, insetY() + (ih - dh) / 2, dw, dh);
        c.restore();
    }

    @Override
    String role() {
        return tappable() ? "button" : accessibleText().isEmpty() ? null : "image";
    }
}
