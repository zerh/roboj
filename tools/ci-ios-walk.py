"""Only for the automatic build: makes the generated iOS project use the app by itself, because the
iPhone simulator has no command to tap the screen. Each step taps the element with that text."""
import sys

STEPS = [(8, 'Add product', None), (16, 'Name', None), (22, None, 'Rice'), (34, 'Back', None), (42, 'Orders', None)]

code = ''
for seconds, tap, text in STEPS:
    action = f'walkTap("{tap}")' if tap else f'ui.type("{text}")'
    code += f'        org.robovm.apple.dispatch.DispatchQueue.getMainQueue().after({seconds}, java.util.concurrent.TimeUnit.SECONDS, () -> {action});\n'
METHOD = '''
    private int ticks, draws;
    private final int[] probe = new int[4];
    private org.robovm.apple.coreanimation.CADisplayLink a, b, c;

    private void walkTap(String text) {
        for (UI.Accessible item : ui.accessibleElements()) {
            if (!item.text.startsWith(text)) continue;
            System.err.println("walk: tap " + item.text + " (ticks " + ticks + ", draws " + draws + ")");
            ui.pointer(UI.Pointer.DOWN, item.x + item.w / 2, item.y + item.h / 2, clock(), false);
            ui.pointer(UI.Pointer.UP, item.x + item.w / 2, item.y + item.h / 2, clock() + 40, false);
            return;
        }
        System.err.println("walk: did not find " + text + " (ticks " + ticks + ", draws " + draws + ")");
    }

    void requestFrame() {'''
path = sys.argv[1]
source = open(path).read()
assert 'ui.start(app);' in source
source = source.replace('ui.start(app);\n', 'ui.start(app);\n' + code, 1).replace('\n    void requestFrame() {', METHOD, 1)
source = source.replace('            frameRequested = false;\n', '            frameRequested = false;\n            ticks++;\n').replace('        if (ui == null) return;\n        canvas', '        draws++;\n        if (ui == null) return;\n        canvas')
assert 'ticks++' in source and 'draws++' in source
# Which frame clocks work on this system? Printed with every step.
PROBE = '''        a = new org.robovm.apple.coreanimation.CADisplayLink(l -> probe[0]++);
        a.addToRunLoop(org.robovm.apple.foundation.NSRunLoop.getMain(), org.robovm.apple.foundation.NSRunLoopMode.Common);
        org.robovm.apple.dispatch.DispatchQueue.getMainQueue().after(2, java.util.concurrent.TimeUnit.SECONDS, () -> {
            b = new org.robovm.apple.coreanimation.CADisplayLink(l -> probe[1]++);
            b.addToRunLoop(org.robovm.apple.foundation.NSRunLoop.getMain(), org.robovm.apple.foundation.NSRunLoopMode.Common);
            c = new org.robovm.apple.coreanimation.CADisplayLink(l -> probe[2]++);
            c.addToRunLoop(org.robovm.apple.foundation.NSRunLoop.getMain(), org.robovm.apple.foundation.NSRunLoopMode.Default);
        });
'''
source = source.replace('ui.start(app);\n', 'ui.start(app);\n' + PROBE, 1).replace('", draws " + draws', '", draws " + draws + ", clocks " + java.util.Arrays.toString(probe)')
open(path, 'w').write(source)
