package roboj.desktop;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatSystemProperties;
import com.formdev.flatlaf.themes.FlatMacDarkLaf;
import com.formdev.flatlaf.themes.FlatMacLightLaf;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Map;
import javax.swing.UIManager;
import roboj.ui.Icon;

/** How the simulator's window looks, in light and dark. The app inside has its own styles. */
final class Look {
    private Look() {}

    static {
        // RoboJ leaves out the native part of FlatLaf, which only decorates the window's title bar.
        System.setProperty(FlatSystemProperties.USE_NATIVE_LIBRARY, "false");
        FlatLaf.setGlobalExtraDefaults(Map.of(
                "@accentColor", "#006af5",
                "RoboJ.stage", "darken(@background,4%)",
                "RoboJ.muted", "$Label.disabledForeground"));
        UIManager.put("defaultFont", Fonts.awt(new roboj.ui.Font(13, 400)).deriveFont(Font.PLAIN, 13f));
    }

    /** Applies it to every open window too. */
    static void use(boolean dark) {
        if (dark) FlatMacDarkLaf.setup();
        else FlatMacLightLaf.setup();
        FlatLaf.updateUI();
    }

    /** What is around the phone. */
    static Color stage() {
        Color c = UIManager.getColor("RoboJ.stage");
        return c != null ? c : new Color(0xE9EBEF);
    }

    /** One of RoboJ's icons, in the color of the component that shows it. */
    record Glyph(Icon icon, int size) implements javax.swing.Icon {
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setStroke(new BasicStroke(2));
            g2.translate(x, y);
            g2.scale(size / 24.0, size / 24.0);
            new AwtCanvas(g2).path(icon.path(), 2, c.getForeground().getRGB());
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }
}
