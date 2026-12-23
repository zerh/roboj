package roboj.device;

import roboj.ui.Device;

/** Vibración corta, para confirmar una acción. */
public interface Vibration {
    void pulse();

    static void tap() {
        Device.platform().vibration().pulse();
    }
}
