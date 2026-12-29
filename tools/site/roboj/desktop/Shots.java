package roboj.desktop;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/**
 * Draws a project with the simulator, without a window, and saves what is seen.
 * Usage: Shots folder (device:TABLET | turn | skin:BLUE | text:1.6 | language:es | internet:OFF | dark | light | inspect | tap:x,y | hold:x1,y1,x2,y2 | type:text | link:shop://product/7 | wait:ms | film:folder,ms | save:file.png)...
 */
public final class Shots {
    private static final int SCALE = 2;
    private static BufferedImage image;
    private static Phone phone;

    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                phone = new Phone(new Project(Path.of(args[0])), s -> { if (s.contains("compile")) System.exit(1); if (!s.startsWith("Ready")) System.out.println(s); });
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            phone.reload(false);
        });
        use(Device.IPHONE);
        pause(400);
        for (int i = 1; i < args.length; i++) {
            String[] step = args[i].split(":", 2);
            switch (step[0]) {
                case "device" -> { use(Device.valueOf(step[1])); pause(500); }
                case "dark", "light" -> { SwingUtilities.invokeAndWait(() -> phone.setDark(step[0].equals("dark"))); pause(500); }
                case "turn" -> { SwingUtilities.invokeAndWait(() -> phone.turn(!phone.landscape())); fit(); pause(500); }
                case "skin" -> SwingUtilities.invokeAndWait(() -> phone.setSkin(Skin.valueOf(step[1])));
                case "text" -> { SwingUtilities.invokeAndWait(() -> phone.setTextScale(Float.parseFloat(step[1]))); pause(300); }
                case "language" -> { SwingUtilities.invokeAndWait(() -> phone.setLanguage(java.util.Locale.forLanguageTag(step[1]))); pause(500); }
                case "internet" -> phone.conditions.network.speed(SimulatedNetwork.Speed.valueOf(step[1]));
                case "inspect" -> SwingUtilities.invokeAndWait(() -> phone.inspect(n -> {}));
                case "link" -> { SwingUtilities.invokeAndWait(() -> phone.open(step[1])); pause(700); }
                case "wait" -> pause(Integer.parseInt(step[1]));
                case "tap", "touch" -> {
                    String[] p = step[1].split(",");
                    int x = Integer.parseInt(p[0]) + 20, y = Integer.parseInt(p[1]) + 20;
                    mouse(MouseEvent.MOUSE_PRESSED, x, y);
                    pause(60);
                    mouse(MouseEvent.MOUSE_RELEASED, x, y);
                    // touch: what comes next is seen from its beginning.
                    if (step[0].equals("tap")) pause(700);
                }
                case "hold" -> {
                    // hold:x1,y1,x2,y2: drags and does not let go.
                    String[] p = step[1].split(",");
                    int x = Integer.parseInt(p[0]) + 20, y = Integer.parseInt(p[1]) + 20, toX = Integer.parseInt(p[2]) + 20, toY = Integer.parseInt(p[3]) + 20;
                    mouse(MouseEvent.MOUSE_PRESSED, x, y);
                    for (int n = 1; n <= 10; n++) {
                        mouse(MouseEvent.MOUSE_DRAGGED, x + (toX - x) * n / 10, y + (toY - y) * n / 10);
                        pause(20);
                    }
                }
                case "type" -> {
                    for (char c : step[1].toCharArray()) key(KeyEvent.KEY_TYPED, KeyEvent.VK_UNDEFINED, c);
                    pause(100);
                }
                case "film" -> {
                    // film:folder,milliseconds: as many frames as this computer can draw, each named after its moment.
                    String[] p = step[1].split(",");
                    new File(p[0]).mkdirs();
                    long begin = System.nanoTime();
                    double length = Double.parseDouble(p[1]);
                    for (int n = 0; ; n++) {
                        double at = (System.nanoTime() - begin) / 1e6;
                        if (at >= length) break;
                        pause(0);
                        BufferedImage half = new BufferedImage(image.getWidth() / 2, image.getHeight() / 2, BufferedImage.TYPE_INT_ARGB);
                        Graphics2D g = half.createGraphics();
                        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                        g.drawImage(image, 0, 0, half.getWidth(), half.getHeight(), null);
                        g.dispose();
                        ImageIO.write(half, "png", new File(p[0], String.format("%06d.png", Math.round(at))));
                    }
                }
                case "save" -> { pause(100); ImageIO.write(image, "png", new File(step[1])); }
                default -> throw new IllegalArgumentException(args[i]);
            }
        }
        System.exit(0);
    }

    private static void use(Device device) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            phone.setDevice(device);
        });
        fit();
    }

    private static void fit() throws Exception {
        SwingUtilities.invokeAndWait(() -> phone.setSize(phone.screen().width() + 40, phone.screen().height() + 40));
        image = new BufferedImage(phone.getWidth() * SCALE, phone.getHeight() * SCALE, BufferedImage.TYPE_INT_ARGB);
    }

    private static void mouse(int type, int x, int y) throws Exception {
        SwingUtilities.invokeAndWait(() -> phone.dispatchEvent(new MouseEvent(phone, type, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1)));
    }

    private static void key(int type, int code, char c) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            KeyEvent e = new KeyEvent(phone, type, System.currentTimeMillis(), 0, code, c);
            for (var l : phone.getKeyListeners()) l.keyTyped(e);
        });
    }

    /** Lets animations and tasks run while drawing. */
    private static void pause(int millis) throws Exception {
        long end = System.currentTimeMillis() + millis;
        do {
            SwingUtilities.invokeAndWait(() -> {
                Graphics2D g = image.createGraphics();
                g.setBackground(new java.awt.Color(0, true));
                g.clearRect(0, 0, image.getWidth(), image.getHeight());
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.scale(SCALE, SCALE);
                phone.paintComponent(g);
                g.dispose();
            });
            Thread.sleep(16);
        } while (System.currentTimeMillis() < end);
    }
}
