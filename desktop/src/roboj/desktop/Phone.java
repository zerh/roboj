package roboj.desktop;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.InputMethodEvent;
import java.awt.event.InputMethodListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import roboj.jvm.SqliteLibrary;
import roboj.lower.AppCode;
import roboj.lower.PhoneBuild;
import roboj.platform.Window;
import roboj.platform.Key;
import roboj.ui.App;
import roboj.ui.AppLayout;
import roboj.ui.CssException;
import roboj.ui.Font;
import roboj.ui.Page;
import roboj.ui.UI;

/** The simulated phone: loads the app, draws it and passes it mouse and keyboard. */
@SuppressWarnings("serial")
final class Phone extends JComponent implements Window {
    private static final int BEZEL = 12;

    final Project project;
    private final Consumer<String> status;
    Device device = Device.IPHONE;
    boolean dark, reduceMotion;
    private Boolean forced;
    private final DesktopPlatform platform;
    private UI ui;
    private ClassLoader loader;
    private String error;
    private boolean frameRequested = true;
    private final long epoch = System.nanoTime();

    Phone(Project project, Consumer<String> status) {
        this.project = project;
        this.status = status;
        platform = new DesktopPlatform(this, project);
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);
        enableInputMethods(true);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                if (SwingUtilities.isLeftMouseButton(e)) pointer(UI.Pointer.DOWN, e);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) pointer(UI.Pointer.MOVE, e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) pointer(UI.Pointer.UP, e);
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                float[] p = toPhone(e);
                float by = (float) e.getPreciseWheelRotation() * 48;
                // With Shift, or with two fingers to the sides on a trackpad.
                guard(() -> ui.wheel(p[0], p[1], e.isShiftDown() ? by : 0, e.isShiftDown() ? 0 : by));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                char c = e.getKeyChar();
                boolean command = e.isControlDown() != e.isAltGraphDown() && !e.isAltGraphDown() || e.isMetaDown();
                if (c != KeyEvent.CHAR_UNDEFINED && c >= 32 && c != 127 && !command) guard(() -> ui.type(String.valueOf(c)));
            }

            @Override
            public void keyPressed(KeyEvent e) {
                editKey(e);
            }
        });
        // Dead-key accents and other input methods.
        addInputMethodListener(new InputMethodListener() {
            @Override
            public void inputMethodTextChanged(InputMethodEvent e) {
                if (e.getText() == null) return;
                StringBuilder b = new StringBuilder();
                char c = e.getText().first();
                for (int i = 0; i < e.getCommittedCharacterCount(); i++, c = e.getText().next()) b.append(c);
                if (!b.isEmpty()) guard(() -> ui.type(b.toString()));
                e.consume();
            }

            @Override
            public void caretPositionChanged(InputMethodEvent e) {}
        });
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                repaint();
            }
        });
        new Timer(8, e -> {
            if (frameRequested) {
                frameRequested = false;
                repaint();
            }
        }).start();
        new Timer(20_000, e -> repaint()).start();
    }

    // ---- app ----

    /** Compiles and starts. If something fails, shows the error and keeps the previous version. */
    void reload(boolean keepState) {
        long begin = System.nanoTime();
        try {
            Path classes = project.compile();
            AppCode code = project.code(classes);
            if (!SqliteLibrary.ready() && !Collections.disjoint(PhoneBuild.uses(code), List.of("roboj/data/Database", "roboj/map/MbTiles"))) {
                download(keepState);
                return;
            }
            ClassLoader fresh = project.load(classes);
            Class<?> main = Class.forName(project.mainClass(), true, fresh);
            Constructor<?> make = main.getDeclaredConstructor();
            make.setAccessible(true);
            if (!(make.newInstance() instanceof App app)) throw new IOException(project.mainClass() + " must extend App");
            forced = null;
            UI next = new UI(platform, project.css(), dark);
            applySize(next);
            if (keepState && ui != null) copyStatics(classes, fresh);
            List<Page> screens = new ArrayList<>();
            screens.add(app.start());
            if (keepState && ui != null) restoreScreens(ui.pages(), screens, fresh);
            if (ui != null) ui.dispose();
            ui = next;
            loader = fresh;
            next.restore(screens);
            error = null;
            long millis = (System.nanoTime() - begin) / 1_000_000;
            Set<String> warnings = PhoneBuild.warnings(code);
            for (String w : warnings) System.out.println("Warning: " + w);
            status.accept("Ready in " + millis + " ms" + (warnings.isEmpty() ? "" : " · " + warnings.size() + " phone warning(s): see the console"));
        } catch (Project.CompileError e) {
            fail(e.getMessage(), "There are compile errors");
        } catch (Throwable e) {
            fail(describe(e), "The app failed to start");
        }
        requestFrame();
    }

    /** Gets SQLite without freezing the window, and tries again. */
    private void download(boolean keepState) {
        status.accept("Downloading SQLite for the simulator (12 MB), only this once...");
        Thread t = new Thread(() -> {
            String problem = null;
            try {
                SqliteLibrary.download();
            } catch (IOException e) {
                problem = e.getMessage();
            }
            String failed = problem;
            SwingUtilities.invokeLater(() -> {
                if (failed == null) reload(keepState);
                else fail(failed, "SQLite is missing");
                requestFrame();
            });
        });
        t.setDaemon(true);
        t.start();
    }

    private void copyStatics(Path classes, ClassLoader fresh) throws IOException {
        for (Path p : Project.files(classes, ".class")) {
            String name = classes.relativize(p).toString().replace('\\', '/').replaceAll("\\.class$", "").replace('/', '.');
            try {
                StateTransfer.copyStatics(Class.forName(name, true, loader), Class.forName(name, true, fresh));
            } catch (ReflectiveOperationException | LinkageError e) {
                // New class, or one that no longer exists.
            }
        }
    }

    private static void restoreScreens(List<Page> old, List<Page> fresh, ClassLoader loader) {
        for (int i = 0; i < old.size(); i++) {
            Page before = old.get(i);
            if (i > 0) {
                try {
                    Constructor<?> make = Class.forName(before.getClass().getName(), true, loader).getDeclaredConstructor();
                    make.setAccessible(true);
                    fresh.add((Page) make.newInstance());
                } catch (ReflectiveOperationException e) {
                    return; // Needs data to be created: go back to the previous screen.
                }
            }
            if (!fresh.get(i).getClass().getName().equals(before.getClass().getName())) return;
            StateTransfer.copy(before, fresh.get(i));
            if (before instanceof AppLayout was && fresh.get(i) instanceof AppLayout now) UI.restoreTabs(was, now, StateTransfer::copy);
        }
    }

    /** Only the CSS changed: no need to restart anything. */
    void reloadCss() {
        if (ui == null) {
            reload(false);
            return;
        }
        try {
            ui.css(project.css());
            error = null;
            status.accept("Styles updated");
        } catch (CssException e) {
            fail(e.getMessage(), "There is an error in the styles");
        } catch (IOException e) {
            fail(e.toString(), "Could not read the styles");
        }
        requestFrame();
    }

    private void fail(String detail, String summary) {
        error = detail;
        status.accept(summary);
        System.err.println(summary + "\n" + detail + "\n");
    }

    private static String describe(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null) root = root.getCause();
        if (root instanceof CssException) return root.getMessage();
        StringBuilder b = new StringBuilder(root.getClass().getSimpleName()).append(": ").append(root.getMessage());
        int shown = 0;
        for (StackTraceElement s : root.getStackTrace()) {
            if (s.getClassName().startsWith("java.") || s.getClassName().startsWith("jdk.")) continue;
            b.append("\n  ").append(s.getFileName()).append(':').append(s.getLineNumber()).append("  ").append(s.getMethodName());
            if (++shown == 6) break;
        }
        return b.toString();
    }

    /** Runs app code without letting an exception close the simulator. */
    private void guard(Runnable action) {
        if (ui == null) return;
        try {
            action.run();
        } catch (Throwable e) {
            fail(describe(e), "The app threw an error");
            requestFrame();
        }
    }

    void setDevice(Device d) {
        device = d;
        if (ui != null) applySize(ui);
        revalidate();
        requestFrame();
    }

    void setDark(boolean on) {
        dark = on;
        guard(() -> ui.dark(on));
        repaint();
    }

    /** As if the person had asked the phone for less motion. */
    void toggleMotion() {
        reduceMotion = !reduceMotion;
        note(reduceMotion ? "Less motion: animations do not play" : "Animations play again");
        repaint();
    }

    void goBack() {
        guard(() -> {
            if (ui.editing()) ui.blur();
            else ui.back();
        });
    }

    private void applySize(UI target) {
        target.resize(device.width, device.height, device.top, device.bottom);
    }

    // ---- input ----

    private float scale() {
        return Math.min((getWidth() - BEZEL * 2f - 16) / device.width, (getHeight() - BEZEL * 2f - 16) / device.height);
    }

    private float left() {
        return (getWidth() - device.width * scale()) / 2;
    }

    private float top() {
        return (getHeight() - device.height * scale()) / 2;
    }

    private float[] toPhone(MouseEvent e) {
        float s = scale();
        return new float[] {(e.getX() - left()) / s, (e.getY() - top()) / s};
    }

    private double clock() {
        return (System.nanoTime() - epoch) / 1e6;
    }

    private void pointer(UI.Pointer type, MouseEvent e) {
        if (type == UI.Pointer.DOWN && error != null) {
            error = null;
            repaint();
            return;
        }
        float[] p = toPhone(e);
        guard(() -> ui.pointer(type, p[0], p[1], clock(), true));
    }

    private void editKey(KeyEvent e) {
        if (e.getKeyCode() == KeyEvent.VK_ESCAPE) {
            goBack();
            return;
        }
        if (ui == null || !ui.editing()) return;
        boolean mac = System.getProperty("os.name").startsWith("Mac");
        boolean command = (e.getModifiersEx() & Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx()) != 0;
        boolean word = mac ? (e.getModifiersEx() & InputEvent.ALT_DOWN_MASK) != 0 : e.isControlDown();
        Key key = switch (e.getKeyCode()) {
            case KeyEvent.VK_LEFT -> mac && command ? Key.HOME : word ? Key.WORD_LEFT : Key.LEFT;
            case KeyEvent.VK_RIGHT -> mac && command ? Key.END : word ? Key.WORD_RIGHT : Key.RIGHT;
            case KeyEvent.VK_UP -> Key.UP;
            case KeyEvent.VK_DOWN -> Key.DOWN;
            case KeyEvent.VK_HOME -> Key.HOME;
            case KeyEvent.VK_END -> Key.END;
            case KeyEvent.VK_BACK_SPACE -> word ? Key.WORD_BACKSPACE : Key.BACKSPACE;
            case KeyEvent.VK_DELETE -> Key.DELETE;
            case KeyEvent.VK_ENTER -> Key.ENTER;
            case KeyEvent.VK_A -> command ? Key.SELECT_ALL : null;
            case KeyEvent.VK_C -> command ? Key.COPY : null;
            case KeyEvent.VK_X -> command ? Key.CUT : null;
            case KeyEvent.VK_V -> command ? Key.PASTE : null;
            default -> null;
        };
        if (key == null) return;
        guard(() -> ui.key(key, e.isShiftDown()));
        e.consume();
    }

    // ---- drawing ----

    @Override
    public Dimension getPreferredSize() {
        int screen = Toolkit.getDefaultToolkit().getScreenSize().height;
        float s = Math.min(1, (screen - 190f) / (device.height + BEZEL * 2 + 16));
        return new Dimension(Math.round((device.width + BEZEL * 2 + 16) * s) + 24, Math.round((device.height + BEZEL * 2 + 16) * s));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        float s = scale();
        g.translate(left(), top());
        g.scale(s, s);
        AwtCanvas c = new AwtCanvas(g);
        float w = device.width, h = device.height, corner = device.top > 25 ? 46 : 18;
        c.shadow(-BEZEL, -BEZEL + 6, w + BEZEL * 2, h + BEZEL * 2, corner + BEZEL, 8, 0x50000000);
        c.fillRoundRect(-BEZEL, -BEZEL, w + BEZEL * 2, h + BEZEL * 2, corner + BEZEL, 0xFF15171B);
        c.save();
        c.clipRoundRect(0, 0, w, h, corner);
        c.fillRect(0, 0, w, h, night() ? 0xFF101721 : 0xFFF5F7FA);
        if (ui != null) guard(() -> ui.frame(new AwtCanvas((Graphics2D) g.create()), clock()));
        statusBar(c, w, h);
        paintBanner(c, w);
        if (error != null) paintError(c, w, h);
        c.restore();
        g.dispose();
    }

    private void statusBar(AwtCanvas c, float w, float h) {
        int ink = night() ? 0xFFFFFFFF : 0xFF111827;
        float mid = device.top / 2f + (device.top > 40 ? 4 : 0);
        Font f = new Font(device.top > 40 ? 15 : 12, 600);
        c.text(LocalTime.now().format(DateTimeFormatter.ofPattern("H:mm")), device.top > 40 ? 34 : 16, mid + f.size() * 0.36f, f, ink);
        float bx = w - (device.top > 40 ? 58 : 40);
        c.strokeRoundRect(bx, mid - 5.5f, 23, 11, 3.5f, 1, ink & 0xFFFFFF | 0x80000000);
        c.fillRoundRect(bx + 2, mid - 3.5f, 16, 7, 2, ink);
        if (device == Device.IPHONE) c.fillRoundRect(w / 2 - 60, 12, 120, 34, 17, 0xFF000000);
        if (device == Device.ANDROID) c.fillCircle(w / 2, 17, 7, 0xFF000000);
        if (device.bottom > 0) c.fillRoundRect(w / 2 - 67, h - 9, 134, 5, 2.5f, ink & 0xFFFFFF | 0xB0000000);
    }

    private void paintError(AwtCanvas c, float w, float h) {
        c.fillRect(0, 0, w, h, 0xF01B1012);
        float y = device.top + 34;
        c.text("Something went wrong", 20, y, new Font(20, 700), 0xFFFCA5A5);
        y += 26;
        c.text("Fix it and save, or tap to hide.", 20, y, new Font(13, 400), 0xFFD1A5A8);
        y += 30;
        Font f = new Font(13, 400);
        for (String line : error.split("\n")) {
            String rest = line;
            do {
                int n = rest.length();
                while (n > 1 && Fonts.width(rest.substring(0, n), f) > w - 40) n--;
                // Break between words when possible.
                if (n < rest.length() && rest.lastIndexOf(' ', n) > n / 2) n = rest.lastIndexOf(' ', n) + 1;
                c.text(rest.substring(0, n), 20, y, f, 0xFFFFFFFF);
                rest = rest.substring(n);
                y += 19;
            } while (!rest.isEmpty() && y < h - 20);
            if (y >= h - 20) return;
        }
    }

    // ---- Window ----

    @Override
    public void appearance(Boolean on) {
        forced = on;
        repaint();
    }

    /** Whether what surrounds the app, like the clock, goes over something dark. */
    private boolean night() {
        return forced != null ? forced : dark;
    }

    @Override
    public void requestFrame() {
        frameRequested = true;
    }

    @Override
    public boolean isUiThread() {
        return SwingUtilities.isEventDispatchThread();
    }

    @Override
    public void run(Runnable task) {
        SwingUtilities.invokeLater(() -> guard(task));
    }

    /** Message in the window's bottom bar. */
    void note(String text) {
        status.accept(text);
    }

    // ---- simulated notifications ----

    private String bannerTitle, bannerBody;
    private double bannerFrom;

    void banner(String title, String body) {
        bannerTitle = title;
        bannerBody = body;
        bannerFrom = clock();
        requestFrame();
    }

    private void paintBanner(AwtCanvas c, float w) {
        if (bannerTitle == null) return;
        double t = clock() - bannerFrom;
        if (t > 4200) {
            bannerTitle = null;
            return;
        }
        float in = (float) Math.min(1, Math.min(t / 260, (4200 - t) / 260));
        float y = -80 + in * (90 + device.top * 0.6f);
        c.shadow(12, y + 4, w - 24, 66, 20, 18, 0x50000000);
        c.fillRoundRect(12, y, w - 24, 66, 20, night() ? 0xFF2A303A : 0xFFFFFFFF);
        int ink = night() ? 0xFFF3F4F6 : 0xFF111827;
        c.fillRoundRect(24, y + 14, 38, 38, 10, 0xFF006AF5);
        c.text(project.name().substring(0, 1).toUpperCase(), 36, y + 40, new Font(20, 700), 0xFFFFFFFF);
        c.save();
        c.clipRoundRect(72, y, w - 100, 66, 0);
        c.text(bannerTitle, 74, y + 29, new Font(15, 600), ink);
        c.text(bannerBody, 74, y + 49, new Font(14, 400), ink & 0xFFFFFF | 0xB0000000);
        c.restore();
        requestFrame();
    }
}
