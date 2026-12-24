package roboj.desktop;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;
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
        Look.use(false);
        JLabel status = new JLabel(" ");
        status.setForeground(UIManager.getColor("RoboJ.muted"));
        Phone phone = new Phone(project, status::setText);

        JFrame frame = new JFrame(project.name() + " · RoboJ");
        JComboBox<Device> devices = new JComboBox<>(Device.values());
        JToggleButton dark = tool(new JToggleButton(), Icon.MOON, "Dark mode", "D");
        JButton back = tool(new JButton(), Icon.BACK, "Back", null), restart = tool(new JButton(), Icon.REFRESH, "Start over, without keeping state", "R");
        devices.addActionListener(e -> {
            phone.setDevice((Device) devices.getSelectedItem());
            frame.pack();
            phone.requestFocusInWindow();
        });
        dark.addActionListener(e -> {
            phone.setDark(dark.isSelected());
            Look.use(dark.isSelected());
            status.setForeground(UIManager.getColor("RoboJ.muted"));
        });
        back.addActionListener(e -> phone.goBack());
        restart.addActionListener(e -> phone.reload(false));

        JToolBar bar = new JToolBar();
        bar.setFloatable(false);
        bar.setBorder(new EmptyBorder(6, 10, 6, 10));
        devices.setMaximumSize(devices.getPreferredSize());
        bar.add(devices);
        bar.add(Box.createHorizontalGlue());
        for (JComponent c : new JComponent[] {back, restart, dark}) bar.add(c);
        JPanel foot = new JPanel(new BorderLayout());
        foot.setBorder(new EmptyBorder(5, 14, 6, 14));
        foot.add(status);

        JPanel content = new JPanel(new BorderLayout());
        content.add(bar, BorderLayout.NORTH);
        content.add(phone, BorderLayout.CENTER);
        content.add(foot, BorderLayout.SOUTH);
        shortcut(content, KeyEvent.VK_R, () -> phone.reload(false));
        shortcut(content, KeyEvent.VK_D, dark::doClick);
        shortcut(content, KeyEvent.VK_M, phone::toggleMotion);

        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setContentPane(content);
        frame.pack();
        frame.setMinimumSize(new Dimension(300, 420));
        frame.setLocationRelativeTo(null);
        phone.reload(false);
        frame.setVisible(true);
        phone.requestFocusInWindow();
        watch(project, phone);
    }

    private static <B extends AbstractButton> B tool(B button, Icon icon, String what, String key) {
        button.setIcon(new Look.Glyph(icon, 18));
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
