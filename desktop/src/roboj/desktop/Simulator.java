package roboj.desktop;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Taskbar;
import java.awt.TexturePaint;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import javax.imageio.ImageIO;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.border.EmptyBorder;
import roboj.ui.Icon;

/** The simulator window. Watches the app's files and reloads it on save. */
public final class Simulator {
    /** A phone with the arrow of turning it, and a target. */
    private static final roboj.ui.Path TURN = roboj.ui.Path.svg("M6 3h7a2 2 0 0 1 2 2v14a2 2 0 0 1 -2 2h-7a2 2 0 0 1 -2 -2v-14a2 2 0 0 1 2 -2z M19 7a9 9 0 0 1 0 10 M22 15l-3 2-1-3.4"),
            INSPECT = roboj.ui.Path.svg("M5 12a7 7 0 1 0 14 0a7 7 0 1 0 -14 0 M12 2v5 M12 17v5 M2 12h5 M17 12h5");

    private Simulator() {}

    public static void main(String[] args) throws Exception {
        open(new Project(Path.of(args.length > 0 ? args[0] : ".")));
    }

    public static void open(Project project) throws IOException {
        if (GraphicsEnvironment.isHeadless()) throw new IOException("The simulator needs a display.");
        System.setProperty("apple.awt.application.name", project.name());
        SwingUtilities.invokeLater(() -> show(project));
    }

    private static void show(Project project) {
        // The app changes that of the process when its language changes.
        Locale computer = Locale.getDefault();
        Look.use(false);
        JLabel status = new JLabel(" ");
        status.setForeground(UIManager.getColor("RoboJ.muted"));
        Phone phone = new Phone(project, status::setText);

        JFrame frame = new JFrame(project.name() + " · RoboJ");
        JComboBox<Device> devices = new JComboBox<>(Device.values());
        JToggleButton dark = tool(new JToggleButton(), Look.glyph(Icon.MOON), "Dark mode", "D"), turned = tool(new JToggleButton(), Look.glyph(TURN), "Turn the phone", "T");
        JToggleButton inspect = tool(new JToggleButton(), Look.glyph(INSPECT), "Inspect components", "I"), settings = tool(new JToggleButton(), Look.glyph(Icon.SETTINGS), "Phone settings", ",");
        JButton back = tool(new JButton(), Look.glyph(Icon.BACK), "Back", null), restart = tool(new JButton(), Look.glyph(Icon.REFRESH), "Start over, without keeping state", "R");
        devices.addActionListener(e -> {
            phone.setDevice((Device) devices.getSelectedItem());
            fit(frame);
            phone.requestFocusInWindow();
        });
        turned.addActionListener(e -> {
            phone.turn(turned.isSelected());
            fit(frame);
        });
        // Only one of the two at the side of the phone.
        PhoneSettings settingsPanel = new PhoneSettings(phone, computer);
        InspectorPanel inspector = new InspectorPanel(phone);
        dark.addActionListener(e -> {
            phone.setDark(dark.isSelected());
            Look.use(dark.isSelected());
            status.setForeground(UIManager.getColor("RoboJ.muted"));
            // The one that is not on the window does not hear about it.
            SwingUtilities.updateComponentTreeUI(settingsPanel);
            SwingUtilities.updateComponentTreeUI(inspector);
            inspector.refresh();
        });
        back.addActionListener(e -> phone.goBack());
        restart.addActionListener(e -> phone.reload(false));

        JPanel side = new JPanel(new BorderLayout());
        side.setPreferredSize(new Dimension(290, 0));
        side.setVisible(false);
        Runnable arrange = () -> {
            side.removeAll();
            side.add(inspect.isSelected() ? inspector : settingsPanel);
            boolean before = side.isVisible(), now = inspect.isSelected() || settings.isSelected();
            side.setVisible(now);
            phone.inspect(inspect.isSelected() ? inspector::show : null);
            inspector.show(null);
            side.revalidate();
            side.repaint();
            if (before != now) fit(frame);
        };
        inspect.addActionListener(e -> {
            settings.setSelected(false);
            arrange.run();
        });
        settings.addActionListener(e -> {
            inspect.setSelected(false);
            arrange.run();
        });
        phone.onSettings(() -> {
            if (!settings.isSelected()) settings.doClick();
            phone.note("Here are the permissions: change them and go back to the app");
        });

        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.setBorder(new EmptyBorder(6, 10, 6, 10));
        devices.setMaximumSize(devices.getPreferredSize());
        bar.add(devices);
        bar.add(Box.createHorizontalGlue());
        for (JComponent c : new JComponent[] {back, restart, turned, dark, inspect, settings}) bar.add(c);
        JPanel foot = new JPanel(new BorderLayout());
        foot.setBorder(new EmptyBorder(5, 14, 6, 14));
        foot.add(status);

        JPanel content = new JPanel(new BorderLayout());
        content.add(bar, BorderLayout.NORTH);
        content.add(phone, BorderLayout.CENTER);
        content.add(side, BorderLayout.EAST);
        content.add(foot, BorderLayout.SOUTH);
        shortcut(content, KeyEvent.VK_R, () -> phone.reload(false));
        shortcut(content, KeyEvent.VK_D, dark::doClick);
        shortcut(content, KeyEvent.VK_T, turned::doClick);
        shortcut(content, KeyEvent.VK_I, inspect::doClick);
        shortcut(content, KeyEvent.VK_COMMA, settings::doClick);
        shortcut(content, KeyEvent.VK_M, phone::toggleMotion);
        shortcut(content, KeyEvent.VK_B, phone::leave);

        logo(frame);
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setContentPane(content);
        frame.pack();
        frame.setMinimumSize(new Dimension(300, 420));
        frame.setLocationRelativeTo(null);
        phone.conditions.network.install();
        phone.reload(false);
        frame.setVisible(true);
        phone.requestFocusInWindow();
        watch(project, phone);
    }

    /** The logo of RoboJ in the window and, on a Mac, in the Dock. */
    private static void logo(JFrame frame) {
        try (InputStream in = Simulator.class.getResourceAsStream("/roboj/icon.png")) {
            BufferedImage square = ImageIO.read(in);
            frame.setIconImages(List.of(rounded(square, 32, 0), rounded(square, 64, 0), rounded(square, 256, 0)));
            // The icons of the Dock leave some air around them.
            if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) Taskbar.getTaskbar().setIconImage(rounded(square, 512, 50));
        } catch (IOException | SecurityException e) {
            // The simulator works the same without it.
        }
    }

    private static Image rounded(BufferedImage square, int side, int air) {
        int s = side - 2 * air;
        BufferedImage small = new BufferedImage(s, s, BufferedImage.TYPE_INT_RGB), out = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = small.createGraphics();
        g.drawImage(square.getScaledInstance(s, s, Image.SCALE_SMOOTH), 0, 0, null);
        g.dispose();
        g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new TexturePaint(small, new Rectangle(air, air, s, s)));
        g.fill(new RoundRectangle2D.Double(air, air, s, s, s * .46, s * .46));
        g.dispose();
        return out;
    }

    /** As large as what it shows, without leaving the desk. */
    private static void fit(JFrame frame) {
        frame.pack();
        Rectangle desk = frame.getGraphicsConfiguration().getBounds();
        Insets bars = Toolkit.getDefaultToolkit().getScreenInsets(frame.getGraphicsConfiguration());
        int right = desk.x + desk.width - bars.right - frame.getWidth(), bottom = desk.y + desk.height - bars.bottom - frame.getHeight();
        frame.setLocation(Math.max(desk.x + bars.left, Math.min(right, frame.getX())), Math.max(desk.y + bars.top, Math.min(bottom, frame.getY())));
    }

    private static <B extends AbstractButton> B tool(B button, javax.swing.Icon icon, String what, String key) {
        button.setIcon(icon);
        String menu = System.getProperty("os.name").startsWith("Mac") ? "⌘" : "Ctrl+";
        button.setToolTipText(key == null ? what + " (Esc)" : what + " (" + menu + key + ")");
        button.getAccessibleContext().setAccessibleName(what);
        button.setFocusable(false);
        return button;
    }

    private static void shortcut(JComponent root, int key, Runnable action) {
        KeyStroke stroke = KeyStroke.getKeyStroke(key, Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(stroke, stroke);
        root.getActionMap().put(stroke, new AbstractAction() {
            private static final long serialVersionUID = 1;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                action.run();
            }
        });
    }

    private static void watch(Project project, Phone phone) {
        Thread.ofPlatform().daemon().name("roboj-files").start(() -> {
            TreeMap<Path, Long> before = project.snapshot();
            while (true) {
                try {
                    Thread.sleep(250);
                } catch (InterruptedException e) {
                    return;
                }
                TreeMap<Path, Long> now = project.snapshot();
                if (now.equals(before)) continue;
                Set<Path> changed = new HashSet<>();
                for (var e : now.entrySet()) if (!e.getValue().equals(before.get(e.getKey()))) changed.add(e.getKey());
                for (Path p : before.keySet()) if (!now.containsKey(p)) changed.add(p);
                before = now;
                boolean onlyCss = changed.stream().allMatch(p -> p.toString().endsWith(".css"));
                SwingUtilities.invokeLater(() -> {
                    if (onlyCss) phone.reloadCss();
                    else phone.reload(true);
                });
            }
        });
    }
}
