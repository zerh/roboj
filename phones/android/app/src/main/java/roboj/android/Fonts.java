package roboj.android;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.util.HashMap;
import java.util.Map;
import roboj.ui.Font;

/** Inter, la misma fuente del simulador. */
final class Fonts {
    private final Map<Font, Paint> paints = new HashMap<>();
    private final Typeface regular, semibold, bold;

    Fonts(Context context) {
        regular = load(context, "Regular");
        semibold = load(context, "SemiBold");
        bold = load(context, "Bold");
    }

    private static Typeface load(Context context, String name) {
        return Typeface.createFromAsset(context.getAssets(), "roboj/Inter-" + name + ".otf");
    }

    Typeface typeface(int weight) {
        return weight >= 650 ? bold : weight >= 550 ? semibold : regular;
    }

    Paint paint(Font f) {
        Paint p = paints.get(f);
        if (p == null) {
            p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
            p.setTypeface(typeface(f.weight()));
            p.setTextSize(f.size());
            p.setFontFeatureSettings("'kern' 0"); // Igual que en el simulador, para cortar las líneas en el mismo sitio.
            paints.put(f, p);
        }
        return p;
    }
}
