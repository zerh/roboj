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
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Path;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import roboj.jvm.SqliteLibrary;
import roboj.lower.AppCode;
import roboj.lower.PhoneBuild;
import roboj.lower.Plugin;
import roboj.platform.Window;
import roboj.platform.Key;
import roboj.device.Battery;
import roboj.device.Http;
import roboj.ui.App;
import roboj.ui.AppLayout;
import roboj.ui.AppState;
import roboj.ui.CssException;
import roboj.ui.Font;
import roboj.ui.Inspector;
import roboj.ui.Page;
import roboj.ui.UI;

/** The simulated phone: loads the app, draws it and passes it mouse and keyboard. */
@SuppressWarnings("serial")
final class Phone extends JComponent implements Window {
    private static final int BEZEL = Skin.EDGE;

    final Project project;
    private final Consumer<String> status;
    final Conditions conditions;
    final SimulatedServers servers;
    Device device = Device.IPHONE;
    private Skin skin = Skin.BLACK;
    private boolean landscape;
    private Screen screen = Screen.of(device, false);
    private float textScale = 1;
    /** What {@code bodyImage} was drawn for. */
    private Body body;
    private BufferedImage bodyImage;
    boolean dark, reduceMotion;
    /** Who looks at the components instead of using the app, or null. */
    private Consumer<Inspector.Node> inspecting;
    private Inspector.Node pointed, chosen;
    private Runnable settings = () -> {};
    private Boolean forced;
    private final DesktopPlatform platform;
    private UI ui;
    private ClassLoader loader;
    private String error;
    private boolean frameRequested = true;
    private final long epoch = System.nanoTime();
    /** What the app knows about whether it is in sight. */
    private AppState told = AppState.ACTIVE;

    private record Body(Skin skin, Screen screen, float corner, double scale) {}

    Phone(Project project, Consumer<String> status) {
        this.project = project;
        this.status = status;
        conditions = new Conditions(project);
        servers = new SimulatedServers(project.dir, conditions.network, text -> SwingUtilities.invokeLater(() -> note(text)));
        Http.through(servers);
        SimulatedRadio.in(project.dir);
        platform = new DesktopPlatform(this, project);
        conditions.onChange(() -> {
            if (told == conditions.state()) return;
            // A phone also covers the app before hiding it.
            if (conditions.state() == AppState.HIDDEN) guard(() -> ui.appState(AppState.COVERED));
            told = conditions.state();
            guard(() -> ui.appState(told));
            requestFrame();
        });
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);
        enableInputMethods(true);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                if (inspecting != null) {
                    choose(e);
                    return;
                }
                if (SwingUtilities.isLeftMouseButton(e)) pointer(UI.Pointer.DOWN, e);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                if (inspecting == null && SwingUtilities.isLeftMouseButton(e)) pointer(UI.Pointer.MOVE, e);
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                if (inspecting == null) return;
                float[] p = toPhone(e);
                guard(() -> point(Inspector.at(ui, p[0], p[1])));
            }

            @Override
            public void mouseExited(MouseEvent e) {
                point(null);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (inspecting == null && SwingUtilities.isLeftMouseButton(e)) pointer(UI.Pointer.UP, e);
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
            project.offerPlugins(Plugin.Place.SIMULATOR, fresh);
            Class<?> main = Class.forName(project.mainClass(), true, fresh);
            Constructor<?> make = main.getDeclaredConstructor();
            make.setAccessible(true);
            if (!(make.newInstance() instanceof App app)) throw new IOException(project.mainClass() + " must extend App");
            forced = null;
            conditions.place.forget();
            UI next = new UI(platform, project.css(), dark);
            next.textScale(textScale);
            applySize(next);
            next.appState(told);
            if (keepState && ui != null) copyStatics(classes, fresh);
            List<Page> screens = new ArrayList<>();
            screens.add(app.start());
            if (keepState && ui != null) restoreScreens(ui.pages(), screens, fresh);
            if (ui != null) ui.dispose();
            ui = next;
            loader = fresh;
            next.restore(app, screens);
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
        turn(landscape);
    }

    boolean landscape() {
        return landscape;
    }

    UI ui() {
        return ui;
    }

    Screen screen() {
        return screen;
    }

    /** Held upright or on its side. */
    void turn(boolean landscape) {
        this.landscape = landscape;
        screen = Screen.of(device, landscape);
        if (ui != null) applySize(ui);
        // What was measured is no longer so.
        if (chosen != null) SwingUtilities.invokeLater(() -> choose(chosen));
        revalidate();
        requestFrame();
    }

    void setDark(boolean on) {
        dark = on;
        guard(() -> ui.dark(on));
        repaint();
    }

    void setSkin(Skin next) {
        skin = next;
        repaint();
    }

    /** The size of the letters in the phone's settings. */
    void setTextScale(float scale) {
        textScale = scale;
        guard(() -> ui.textScale(scale));
        repaint();
    }

    /** The language in the phone's settings. A phone starts its apps again when it changes, and so does this. */
    void setLanguage(Locale language) {
        Locale.setDefault(language);
        reload(true);
    }

    /** What to do when the app asks for the phone's settings. */
    void onSettings(Runnable open) {
        settings = open;
    }

    void openSettings() {
        settings.run();
    }

    // ---- inspector ----

    /** While someone looks, touches do not reach the app. Null to use it again. */
    void inspect(Consumer<Inspector.Node> who) {
        inspecting = who;
        pointed = chosen = null;
        repaint();
    }

    /** Marks a component, as if it had been tapped. */
    void choose(Inspector.Node node) {
        chosen = node;
        if (inspecting != null) inspecting.accept(node);
        repaint();
    }

    private void choose(MouseEvent e) {
        float[] p = toPhone(e);
        guard(() -> choose(Inspector.at(ui, p[0], p[1])));
    }

    private void point(Inspector.Node node) {
        if (Objects.equals(node, pointed)) return;
        pointed = node;
        repaint();
    }

    private void paintInspected(AwtCanvas c) {
        // The app may have closed that screen, or started again.
        if (chosen != null && !chosen.onScreen()) choose((Inspector.Node) null);
        if (pointed != null && !pointed.onScreen()) pointed = null;
        if (pointed != null && !pointed.equals(chosen)) mark(c, pointed, 0x22006AF5, 0x99006AF5);
        if (chosen != null) mark(c, chosen, 0x33006AF5, 0xFF006AF5);
    }

    private void mark(AwtCanvas c, Inspector.Node node, int fill, int line) {
        float[] b = node.box();
        c.fillRect(b[0], b[1], b[2], b[3], fill);
        c.strokeRoundRect(b[0], b[1], b[2], b[3], 0, 1.5f, line);
        Font f = new Font(12, 600);
        String size = Math.round(b[2]) + " × " + Math.round(b[3]);
        float w = Fonts.width(size, f) + 12, x = Math.max(0, Math.min(screen.width() - w, b[0])), y = b[1] >= 22 ? b[1] - 20 : Math.min(screen.height() - 20, b[1] + b[3] + 2);
        c.fillRoundRect(x, y, w, 18, 5, 0xFF006AF5);
        c.text(size, x + 6, y + 13, f, 0xFFFFFFFF);
    }

    /** As if the person had asked the phone for less motion. */
    void toggleMotion() {
        reduceMotion = !reduceMotion;
        note(reduceMotion ? "Less motion: animations do not play" : "Animations play again");
        repaint();
    }

    /** To another app, or back to this one. */
    void leave() {
        conditions.state(away() ? AppState.ACTIVE : AppState.HIDDEN);
    }

    private boolean away() {
        return told != AppState.ACTIVE;
    }

    void goBack() {
        if (away()) {
            conditions.state(AppState.ACTIVE);
            return;
        }
        guard(() -> {
            if (ui.editing()) ui.blur();
            else ui.back();
        });
    }

    private void applySize(UI target) {
        target.resize(screen.width(), screen.height(), screen.top(), screen.bottom(), screen.left(), screen.right());
    }

    // ---- input ----

    private float scale() {
        return Math.min((getWidth() - BEZEL * 2f - 16) / screen.width(), (getHeight() - BEZEL * 2f - 16) / screen.height());
    }

    private float left() {
        return (getWidth() - screen.width() * scale()) / 2;
    }

    private float top() {
        return (getHeight() - screen.height() * scale()) / 2;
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
        if (away()) {
            if (type == UI.Pointer.DOWN) conditions.state(AppState.ACTIVE);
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
        if (ui == null || away()) return;
        if (!ui.editing()) {
            walk(e);
            return;
        }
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

    /** The arrows move the phone 10 meters, or 100 with Shift, if the app wants to know where it is. */
    private void walk(KeyEvent e) {
        if (!conditions.place.followed()) return;
        int step = e.isShiftDown() ? 100 : 10;
        switch (e.getKeyCode()) {
            case KeyEvent.VK_LEFT -> conditions.place.move(-step, 0);
            case KeyEvent.VK_RIGHT -> conditions.place.move(step, 0);
            case KeyEvent.VK_UP -> conditions.place.move(0, step);
            case KeyEvent.VK_DOWN -> conditions.place.move(0, -step);
            default -> {
                return;
            }
        }
        note("Location: " + conditions.place);
        e.consume();
    }

    // ---- drawing ----

    @Override
    public Dimension getPreferredSize() {
        Dimension desk = Toolkit.getDefaultToolkit().getScreenSize();
        float w = screen.width() + BEZEL * 2 + 16, h = screen.height() + BEZEL * 2 + 16;
        float s = Math.min(1, Math.min((desk.height - 190f) / h, (desk.width - 420f) / w));
        return new Dimension(Math.round(w * s) + 24, Math.round(h * s));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        float s = scale();
        g.translate(left(), top());
        g.scale(s, s);
        AwtCanvas c = new AwtCanvas(g);
        float w = screen.width(), h = screen.height(), corner = device.corner;
        paintBody(g, w, h, corner);
        c.save();
        // A little larger, because the glass covers the edge better than a clip, which leaves steps.
        c.clipRoundRect(-1, -1, w + 2, h + 2, corner);
        c.fillRect(0, 0, w, h, night() ? 0xFF101721 : 0xFFF5F7FA);
        // Out of sight, a phone does not draw the app.
        if (told == AppState.HIDDEN) paintHome(c, w, h);
        else if (ui != null) guard(() -> ui.frame(new AwtCanvas((Graphics2D) g.create()), clock()));
        if (told == AppState.COVERED) paintCover(c, w, h);
        statusBar(c, w, h);
        paintBanner(c, w);
        if (error != null) paintError(c, w, h);
        else if (inspecting != null) paintInspected(c);
        c.restore();
        Skin.glass(g, w, h, corner);
        g.dispose();
    }

    /** The phone around the app does not change from one frame to the next, so it is drawn once. */
    private void paintBody(Graphics2D g, float w, float h, float corner) {
        AffineTransform now = g.getTransform();
        double s = now.getScaleX();
        Body wanted = new Body(skin, screen, corner, s);
        int margin = BEZEL + 34;
        if (!wanted.equals(body)) {
            body = wanted;
            bodyImage = new BufferedImage((int) Math.ceil((w + margin * 2) * s), (int) Math.ceil((h + margin * 2) * s), BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D once = bodyImage.createGraphics();
            once.scale(s, s);
            once.translate(margin, margin);
            skin.paint(once, new AwtCanvas(once), w, h, corner, landscape);
            once.dispose();
        }
        // Pixel by pixel, without stretching it.
        g.setTransform(AffineTransform.getTranslateInstance(Math.round(now.getTranslateX() - margin * s), Math.round(now.getTranslateY() - margin * s)));
        g.drawImage(bodyImage, 0, 0, null);
        g.setTransform(now);
    }

    private void statusBar(AwtCanvas c, float w, float h) {
        int ink = night() ? 0xFFFFFFFF : 0xFF111827;
        boolean tall = screen.top() > 40;
        if (screen.top() > 0) {
            float mid = screen.top() / 2f + (tall ? 4 : 0), side = tall ? 34 : landscape && device.top > 25 ? 30 : 16;
            Font f = new Font(tall ? 15 : 12, 600);
            c.text(LocalTime.now().format(DateTimeFormatter.ofPattern("H:mm")), side, mid + f.size() * 0.36f, f, ink);
            float bx = w - side - 24;
            c.strokeRoundRect(bx, mid - 5.5f, 23, 11, 3.5f, 1, ink & 0xFFFFFF | 0x80000000);
            battery(c, bx + 2, mid - 3.5f, ink);
            signal(c, bx - 22, mid, ink);
        }
        // The camera is where it was before turning the phone to the left.
        if (device == Device.IPHONE) {
            if (landscape) c.fillRoundRect(12, h / 2 - 60, 34, 120, 17, 0xFF000000);
            else c.fillRoundRect(w / 2 - 60, 12, 120, 34, 17, 0xFF000000);
        }
        if (device == Device.ANDROID) c.fillCircle(landscape ? 17 : w / 2, landscape ? h / 2 : 17, 7, 0xFF000000);
        if (screen.bottom() > 0) c.fillRoundRect(w / 2 - 67, h - 9, 134, 5, 2.5f, ink & 0xFFFFFF | 0xB0000000);
    }

    /** As full as the settings say: green if it charges, and red if there is little left. */
    private void battery(AwtCanvas c, float x, float y, int ink) {
        Battery.Charge now = conditions.battery();
        float full = Math.max(2, 19 * now.percent() / 100f);
        c.fillRoundRect(x, y, full, 7, Math.min(2, full / 2), now.charging() ? 0xFF34C759 : now.percent() <= 20 ? 0xFFE02424 : ink);
    }

    /** The bars of the signal: all, one if it is slow, and crossed out without internet. */
    private void signal(AwtCanvas c, float x, float mid, int ink) {
        SimulatedNetwork.Speed speed = conditions.network.speed();
        int off = ink & 0xFFFFFF | 0x50000000;
        for (int i = 0; i < 4; i++) {
            float height = 4 + i * 2.3f;
            boolean on = speed == SimulatedNetwork.Speed.NORMAL || speed == SimulatedNetwork.Speed.SLOW && i == 0;
            c.fillRoundRect(x + i * 4, mid + 5.5f - height, 3, height, 1, on ? ink : off);
        }
        if (speed == SimulatedNetwork.Speed.OFF) c.polyline(new float[] {x - 1, mid - 6, x + 16, mid + 7}, 1.8f, 0xFFE02424);
    }

    /** The phone without the app, which is waiting behind its icon. */
    private void paintHome(AwtCanvas c, float w, float h) {
        float side = 64, x = (w - side) / 2, y = h * 0.4f;
        c.fillRoundRect(x, y, side, side, 15, 0xFF006AF5);
        centered(c, project.name().substring(0, 1).toUpperCase(), w, y + 44, new Font(32, 700), 0xFFFFFFFF);
        int ink = night() ? 0xFFF3F4F6 : 0xFF111827;
        centered(c, project.name(), w, y + side + 22, new Font(13, 500), ink);
        centered(c, "Tap to go back to the app", w, y + side + 60, new Font(14, 400), ink & 0xFFFFFF | 0xB0000000);
    }

    /** Something of the system, over the app. */
    private void paintCover(AwtCanvas c, float w, float h) {
        c.fillRect(0, 0, w, h, 0x73000000);
        float y = screen.top() + 12, x = Math.max(12, (w - 420) / 2);
        c.fillRoundRect(x, y, w - x * 2, 76, 22, night() ? 0xFF2A303A : 0xFFFFFFFF);
        int ink = night() ? 0xFFF3F4F6 : 0xFF111827;
        centered(c, "Something covers the app", w, y + 33, new Font(15, 600), ink);
        centered(c, "Tap to take it away", w, y + 55, new Font(14, 400), ink & 0xFFFFFF | 0xB0000000);
    }

    private static void centered(AwtCanvas c, String text, float w, float y, Font f, int color) {
        c.text(text, (w - Fonts.width(text, f)) / 2, y, f, color);
    }

    private void paintError(AwtCanvas c, float w, float h) {
        c.fillRect(0, 0, w, h, 0xF01B1012);
        float y = screen.top() + 34;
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

    /** As if it were tapped in a web page. */
    void open(String link) {
        String kind = link.replaceAll(":.*", "").strip().toLowerCase(java.util.Locale.ROOT);
        if (!List.of(project.settings.getProperty("links", "").toLowerCase(java.util.Locale.ROOT).split("[,\\s]+")).contains(kind)) {
            note("No phone would open the app with it. Write links=" + (kind.isEmpty() ? "shop" : kind) + " in roboj.properties, and open the simulator again");
            return;
        }
        guard(() -> {
            if (!ui.link(link)) note("That is not a link");
        });
        requestFrame();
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
        float y = -80 + in * (90 + screen.top() * 0.6f);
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
