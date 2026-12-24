package roboj.device;

import roboj.ui.Device;

/** Short vibration, to confirm an action. */
public interface Vibration {
    void pulse();

    static void tap() {
        Device.platform().vibration().pulse();
    }
}
