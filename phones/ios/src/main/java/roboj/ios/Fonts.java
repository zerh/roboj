package roboj.ios;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import org.robovm.apple.foundation.NSString;
import org.robovm.apple.uikit.NSAttributedStringAttributes;
import org.robovm.apple.uikit.UIColor;
import org.robovm.apple.uikit.UIFont;
import roboj.ui.Font;

/** Inter, the same font as the simulator. Info.plist.xml declares it in UIAppFonts. */
final class Fonts {
    private final Map<Font, UIFont> fonts = new HashMap<>();
    private final Map<String, Float> widths = new LinkedHashMap<String, Float>(512, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Float> e) {
            return size() > 6000;
        }
    };


    UIFont font(Font f) {
        UIFont u = fonts.get(f);
        if (u == null) {
            u = UIFont.getFont(f.weight() >= 650 ? "Inter-Bold" : f.weight() >= 550 ? "Inter-SemiBold" : "Inter-Regular", f.size());
            if (u == null) u = UIFont.getSystemFont(f.size(), org.robovm.apple.uikit.UIFontWeight.Regular);
            fonts.put(f, u);
        }
        return u;
    }

    float ascender(Font f) {
        return (float) font(f).getAscender();
    }

    NSAttributedStringAttributes attributes(Font f, int argb) {
        return new NSAttributedStringAttributes().setFont(font(f)).setForegroundColor(color(argb)).setKerning(0);
    }

    static UIColor color(int argb) {
        return UIColor.fromRGBA((argb >> 16 & 255) / 255.0, (argb >> 8 & 255) / 255.0, (argb & 255) / 255.0, (argb >>> 24) / 255.0);
    }

    float width(String text, Font f) {
        if (text.isEmpty()) return 0;
        String key = f.size() + "/" + f.weight() + "/" + text;
        Float w = widths.get(key);
        if (w == null) {
            w = (float) NSString.getSize(text, attributes(f, 0xFF000000)).getWidth();
            widths.put(key, w);
        }
        return w;
    }
}
