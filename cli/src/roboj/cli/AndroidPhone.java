package roboj.cli;

import java.io.IOException;
import java.util.List;

/** A phone or emulator that adb sees. */
record AndroidPhone(String serial, String state) {
    boolean emulator() {
        return serial.startsWith("emulator-");
    }

    static List<AndroidPhone> read(String said) {
        return said.lines().map(l -> l.split("\t")).filter(p -> p.length == 2).map(p -> new AndroidPhone(p[0], p[1].strip())).toList();
    }

    /** With several, the one in the hand goes before the emulator. */
    static AndroidPhone choose(List<AndroidPhone> all) throws IOException {
        for (boolean emulator : new boolean[] {false, true}) {
            for (AndroidPhone p : all) if (p.emulator() == emulator && p.state.equals("device")) return p;
        }
        for (AndroidPhone p : all) if (p.state.equals("unauthorized")) throw new IOException("The phone is asking if it can trust this computer. Unlock it, accept, and run this again.");
        if (!all.isEmpty()) throw new IOException("The phone is connected but does not answer (" + all.getFirst().state + "). Unlock it, or connect it again.");
        throw new IOException("There is no phone. Connect one with a cable that carries data and with USB debugging on, or open an emulator. How: https://zerh.github.io/roboj/guide/#on-a-phone");
    }
}
