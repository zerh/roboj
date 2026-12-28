package roboj.desktop;

import java.util.function.Consumer;
import roboj.biometrics.Biometrics;
import roboj.platform.Words;
import roboj.ui.Button;
import roboj.ui.Dialog;
import roboj.ui.Row;
import roboj.ui.Text;

/** In the simulator, a dialog where you say what happens. */
public final class SimulatedBiometrics implements Biometrics {
    @Override
    public boolean ready() {
        return true;
    }

    @Override
    public void ask(String reason, Consumer<Boolean> done) {
        boolean[] ok = new boolean[1];
        Dialog[] d = new Dialog[1];
        d[0] = new Dialog(Words.say("Huella o cara", "Fingerprint or face"), new Text(reason), new Row(
                new Button(Words.say("No reconocer", "Not recognized"), () -> d[0].close()).addClass("secondary").grow(),
                new Button(Words.say("Reconocer", "Recognized"), () -> {
                    ok[0] = true;
                    d[0].close();
                }).grow()).addClass("dialog-buttons"));
        d[0].onClose(() -> done.accept(ok[0]));
        d[0].open();
    }
}
