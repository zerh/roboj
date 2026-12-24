"""Only for the automatic build: makes the generated iOS project use the app by itself, because the
iPhone simulator has no command to tap the screen. Each step taps the element with that text."""
import sys

STEPS = [(8, 'Add product', None), (16, 'Name', None), (22, None, 'Rice'), (34, 'Back', None), (42, 'Orders', None)]

code = ''
for seconds, tap, text in STEPS:
    action = f'walkTap("{tap}")' if tap else f'ui.type("{text}")'
    code += f'        org.robovm.apple.dispatch.DispatchQueue.getMainQueue().after({seconds}, java.util.concurrent.TimeUnit.SECONDS, () -> {action});\n'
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

def trace(before, text):
    change(before, f'        System.err.println("trace: {text}");\n' + before)


trace('        clock = new CADisplayLink', 'before clock')
trace('        UIWindow.Notifications.observeKeyboardWillShow', 'after clock')
trace('        ui.start(app);', 'before start')
change('        ui.start(app);\n', '        ui.start(app);\n        System.err.println("trace: started");\n')
change('        CATransaction.begin();\n', '        if (draws < 5) System.err.println("trace: frame " + draws + " " + b.getWidth());\n        CATransaction.begin();\n')
change('        draws++;\n', '        if (draws < 5) System.err.println("trace: shown " + compositor.drawn());\n        draws++;\n')
open(path, 'w').write(source)
layer = path.replace('RobojView', 'IosLayer')
text = open(layer).read()
for old, new in [('        UIGraphics.beginImageContext(', '        if (LOG-- > 0) System.err.println("trace: picture " + b);\n        UIGraphics.beginImageContext('),
                 ('        frame(b, 0, 0);\n        layer.setBackgroundColor(null);\n', '        if (LOG > 0) System.err.println("trace: drawn");\n        frame(b, 0, 0);\n        layer.setBackgroundColor(null);\n        if (LOG > 0) System.err.println("trace: framed");\n'),
                 ('        image.dispose();\n', '        if (LOG > 0) System.err.println("trace: contents");\n        image.dispose();\n        if (LOG > 0) System.err.println("trace: disposed");\n'),
                 ('    final CALayer layer', '    private static int LOG = 40;\n    final CALayer layer')]:
    assert text.count(old) == 1, old
    text = text.replace(old, new)
open(layer, 'w').write(text)
