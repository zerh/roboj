"""Only for the automatic build: makes the generated iOS project use the app by itself, because the
iPhone simulator has no command to tap the screen. Each step taps the element with that text."""
import sys

STEPS = [(8, 'Add product', None), (16, 'Name', None), (22, None, 'Rice'), (34, 'Back', None), (42, 'Orders', None), (52, 'Settings', None), (64, 'Products', None)]

code = ''
for seconds, tap, text in STEPS:
    action = f'walkTap("{tap}")' if tap else f'ui.type("{text}")'
    code += f'        org.robovm.apple.dispatch.DispatchQueue.getMainQueue().after({seconds}, java.util.concurrent.TimeUnit.SECONDS, () -> {action});\n'
# Two fingers on the map of the Orders screen (tools/ci-data.py puts it there).
code += '        org.robovm.apple.dispatch.DispatchQueue.getMainQueue().after(46, java.util.concurrent.TimeUnit.SECONDS, () -> walkPinch());\n'
# The app turns dark by itself, with another color, and the pixels are compared again before the last tap.
code += '        org.robovm.apple.dispatch.DispatchQueue.getMainQueue().after(57, java.util.concurrent.TimeUnit.SECONDS, () -> { roboj.ui.Theme.dark(true); roboj.ui.Theme.set("--primary", "#e11d62"); });\n'
# iOS takes a moment to tell the views.
code += '        org.robovm.apple.dispatch.DispatchQueue.getMainQueue().after(60, java.util.concurrent.TimeUnit.SECONDS, () -> { System.err.println("walk: theme " + roboj.ui.Theme.isDark() + " " + isDark()); roboj.ui.Language.set("es"); System.err.println("walk: language " + roboj.ui.Language.current() + " " + java.time.LocalDate.of(2026, 3, 9).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG)) + ", " + java.text.NumberFormat.getCurrencyInstance(java.util.Locale.forLanguageTag("es-DO")).format(1234.5)); roboj.ui.Language.followPhone(); });\n'
METHOD = '''
    private int draws;

    private void walkTap(String text) {
        compare(text);
        for (UI.Accessible item : ui.accessibleElements()) {
            if (!item.text.startsWith(text)) continue;
            System.err.println("walk: tap " + item.text + " (frames " + draws + ")");
            ui.pointer(UI.Pointer.DOWN, item.x + item.w / 2, item.y + item.h / 2, now(), false);
            ui.pointer(UI.Pointer.UP, item.x + item.w / 2, item.y + item.h / 2, now() + 40, false);
            return;
        }
        System.err.println("walk: did not find " + text + " (frames " + draws + ")");
    }

    private void walkPinch() {
        float x = (float) getBounds().getWidth() / 2, y = 220;
        ui.pointer(UI.Pointer.DOWN, 0, x - 40, y, now(), false);
        ui.pointer(UI.Pointer.DOWN, 1, x + 40, y, now(), false);
        for (int i = 1; i <= 20; i++) ui.pointer(UI.Pointer.MOVE, 1, x + 40 + i, y, now(), false);
        ui.pointer(UI.Pointer.UP, 1, x + 60, y, now(), false);
        ui.pointer(UI.Pointer.UP, 0, x - 40, y, now(), false);
        System.err.println("walk: pinch");
    }

    /** Draws the screen without layers, asks iOS for what the layers show, and counts the pixels that are different. */
    private void compare(String when) {
        CGRect b = getBounds();
        int w = (int) b.getWidth(), h = (int) b.getHeight();
        byte[] direct = pixels(w, h, () -> {
            IosCanvas c = new IosCanvas(fonts);
            c.begin(org.robovm.apple.uikit.UIGraphics.getCurrentContext());
            ui.frame(c, now());
        });
        byte[] layers = pixels(w, h, () -> rootLayer.render(org.robovm.apple.uikit.UIGraphics.getCurrentContext()));
        int different = 0;
        for (int i = 0; i < direct.length; i += 4) {
            int worst = 0;
            for (int k = 0; k < 3; k++) worst = Math.max(worst, Math.abs((direct[i + k] & 255) - (layers[i + k] & 255)));
            if (worst > 40) different++;
        }
        double percent = different * 400.0 / direct.length;
        System.err.println("layers: " + (percent < 1 ? "same" : "DIFFERENT") + " before " + when + ", " + percent + "% (frames " + draws + ", pictures " + pictures + ")");
    }

    private static byte[] pixels(int w, int h, Runnable draw) {
        byte[] data = new byte[w * h * 4];
        org.robovm.apple.coregraphics.CGBitmapContext c = org.robovm.apple.coregraphics.CGBitmapContext.create(data, w, h, 8, w * 4,
                org.robovm.apple.coregraphics.CGColorSpace.createDeviceRGB(), org.robovm.apple.coregraphics.CGImageAlphaInfo.PremultipliedLast);
        c.translateCTM(0, h);
        c.scaleCTM(1, -1);
        org.robovm.apple.uikit.UIGraphics.pushContext(c);
        draw.run();
        org.robovm.apple.uikit.UIGraphics.popContext();
        return data;
    }

    void requestFrame() {'''
path = sys.argv[1]
source = open(path).read()


def change(old, new):
    global source
    assert source.count(old) == 1, old
    source = source.replace(old, new)


change('ui.start(app);\n', 'ui.start(app);\n' + code)
change('\n    void requestFrame() {', METHOD)
change('    private boolean frameRequested;\n', '    private boolean frameRequested;\n    private int pictures;\n    private Fonts fonts;\n    private org.robovm.apple.coreanimation.CALayer rootLayer;\n')
change('        clock = new CADisplayLink', '        this.fonts = fonts;\n        rootLayer = root.layer;\n        clock = new CADisplayLink')
change('        CATransaction.commit();\n', '        CATransaction.commit();\n        draws++;\n        pictures += compositor.drawn();\n')
open(path, 'w').write(source)
