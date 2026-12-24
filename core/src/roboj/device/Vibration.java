package roboj.device;

import roboj.platform.Services;

/** Short vibration, to confirm an action. */
public interface Vibration {
    void pulse();

    static void tap() {
        Services.platform().vibration().pulse();
    }
}
