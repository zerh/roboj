package roboj.desktop;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import roboj.ui.Inspector;

/** The component that was tapped: where it is, how much it takes and why it looks like that. */
@SuppressWarnings("serial")
final class InspectorPanel extends JPanel {
    private final Phone phone;
    private final JPanel rows = new JPanel();
    private Inspector.Node shown;

    InspectorPanel(Phone phone) {
        super(new BorderLayout());
        this.phone = phone;
        rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
        rows.setBorder(new EmptyBorder(10, 14, 14, 14));
        JPanel top = new JPanel(new BorderLayout());
        top.add(rows, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(top, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll);
        show(null);
    }

    void show(Inspector.Node node) {
        shown = node;
        rows.removeAll();
        if (node == null) {
            text("Tap something on the phone to see what it is.", true);
        } else {
            title("Component");
            List<Inspector.Node> path = node.path();
            for (int i = 0; i < path.size(); i++) step(path.get(i), i, i == path.size() - 1);
            if (!node.text().isEmpty()) {
                title("Text");
                text(node.text(), false);
            }
            float[] b = node.box();
            title("Size");
            text(number(b[2]) + " × " + number(b[3]) + ", at " + number(b[0]) + ", " + number(b[1]), false);
            title("Styles");
            for (Inspector.Property p : node.styles()) property(p);
        }
        rows.revalidate();
        rows.repaint();
    }

    /** The colors that it writes are of the theme. */
    void refresh() {
        show(shown);
    }

    private static String number(float n) {
        return Math.abs(n - Math.round(n)) < 0.05 ? "" + Math.round(n) : String.format(java.util.Locale.ROOT, "%.1f", n);
    }

    private void title(String text) {
        JLabel l = new JLabel(text);
        l.setFont(l.getFont().deriveFont(java.awt.Font.BOLD));
        l.setBorder(new EmptyBorder(rows.getComponentCount() == 0 ? 0 : 16, 0, 5, 0));
        put(l);
    }

    private void text(String text, boolean muted) {
        JLabel l = new JLabel(wrapped(html(text)));
        if (muted) l.setForeground(UIManager.getColor("RoboJ.muted"));
        put(l);
    }

    /** One of those that contain it, which can be chosen too. */
    private void step(Inspector.Node node, int depth, boolean last) {
        String type = node.type(), selector = node.selector(), name = type.substring(Math.max(type.lastIndexOf('.'), type.lastIndexOf('$')) + 1);
        // The class of the app says more than the name that it has in styles.css.
        String label = selector.startsWith(name) ? selector : name + " (" + selector + ")";
        JLabel l = new JLabel(last ? "<html><b>" + html(label) + "</b></html>" : label);
        l.setToolTipText(type);
        l.setBorder(new EmptyBorder(2, Math.min(depth, 10) * 10, 2, 0));
        if (!last) {
            l.setForeground(UIManager.getColor("Component.linkColor"));
            l.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            l.addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    phone.choose(node);
                }
            });
        }
        put(l);
    }

    private void property(Inspector.Property p) {
        String value = p.value().equals(p.written()) ? html(p.value()) : html(p.written()) + " = " + html(p.value());
        String where = p.where().startsWith("roboj.css") ? "RoboJ" : p.where().startsWith("style(") ? "style(...)" : p.where();
        java.awt.Color c = UIManager.getColor("RoboJ.muted");
        String muted = c == null ? "#808080" : String.format("#%06x", c.getRGB() & 0xFFFFFF);
        JLabel l = new JLabel(wrapped("<b>" + p.name() + "</b>: " + value + " <font color='" + muted + "'>" + html(where) + "</font>"));
        l.setBorder(new EmptyBorder(2, 0, 2, 0));
        put(l);
    }

    private static String html(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String wrapped(String html) {
        return "<html><body style='width: 195px'>" + html + "</body></html>";
    }

    private void put(JLabel l) {
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        rows.add(l);
        rows.add(Box.createRigidArea(new Dimension(0, 0)));
    }
}
