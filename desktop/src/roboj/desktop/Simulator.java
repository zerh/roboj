package roboj.desktop;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeMap;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.WindowConstants;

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
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            // Keep Java's default look.
        }
        JLabel status = new JLabel(" ");
        Phone phone = new Phone(project, status::setText);

        JFrame frame = new JFrame(project.name() + " · RoboJ");
        JComboBox<Device> devices = new JComboBox<>(Device.values());
        JToggleButton dark = new JToggleButton("Dark");
        JButton back = new JButton("Back"), restart = new JButton("Restart");
        devices.addActionListener(e -> {
            phone.setDevice((Device) devices.getSelectedItem());
            frame.pack();
            phone.requestFocusInWindow();
        });
        dark.addActionListener(e -> phone.setDark(dark.isSelected()));
        back.addActionListener(e -> phone.goBack());
        restart.addActionListener(e -> phone.reload(false));
        restart.setToolTipText("Starts over, without keeping state");
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 6));
        for (JComponent c : new JComponent[] {devices, dark, back, restart}) {
            bar.add(c);
            c.setFocusable(c == devices);
        }
        JPanel foot = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 4));
        foot.add(status);

        JPanel content = new JPanel(new BorderLayout());
        for (JPanel p : new JPanel[] {bar, foot, content}) p.setBackground(Phone.background());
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
        Thread.ofPlatform().daemon().name("roboj-archivos").start(() -> {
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
