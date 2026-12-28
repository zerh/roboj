package roboj.desktop;

import roboj.camera.Lens;
import roboj.device.Answer;
import roboj.device.Photo;
import roboj.platform.Services;
import roboj.platform.Words;
import roboj.plugin.NativeBox;
import roboj.ui.Dialog;
import roboj.ui.DrawnBox;
import roboj.ui.Icon;

/** In the simulator, a tap writes the code that the camera sees, and the photo is the one of the simulated camera. */
public final class SimulatedLens implements Lens {
    @Override
    public Engine open(Events events, boolean front, boolean codes) {
        // The component is not on screen until this ends.
        Services.platform().window().run(() -> events.ready(true));
        return new Engine() {
            private boolean selfie = front, light;

            @Override
            public NativeBox box() {
                return new DrawnBox(Icon.CAMERA, this::says, codes ? this::ask : null);
            }

            private String says() {
                if (codes) return Words.say("Toca para escribir un código", "Tap to write a code");
                return (selfie ? Words.say("Cámara delantera", "Front camera") : Words.say("Cámara", "Camera")) + (light ? Words.say(", con luz", ", with light") : "");
            }

            private void ask() {
                Dialog.prompt(Words.say("Código que ve la cámara", "Code that the camera sees"), "", text -> {
                    if (!text.isBlank()) events.code(text);
                });
            }

            private void again() {
                Services.platform().window().requestFrame();
            }

            @Override
            public void front(boolean yes) {
                selfie = yes;
                events.ready(!yes);
                again();
            }

            @Override
            public void torch(boolean on) {
                light = on;
                again();
            }

            @Override
            public void photo(Answer<Photo> answer) {
                Services.platform().camera().capture(answer);
            }

            @Override public void close() {}
        };
    }
}
