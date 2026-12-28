package roboj.desktop;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import roboj.device.Battery;
import roboj.ui.AppState;

/** What surrounds the app and it cannot decide: the internet, the permissions, where the phone is and whether the person has left. */
final class Conditions {
    /** What the phone does when the app asks for a permission. */
    enum Rule {
        ASK("Ask"), ALLOW("Allow"), DENY("Deny");

        private final String label;

        Rule(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    static final String CAMERA = "the camera", LOCATION = "your location", NOTIFICATIONS = "notifications";

    final SimulatedNetwork network;
    final SimulatedPlace place;
    /** Why {@code simulator.location} could not be read, or null. */
    final String badPlace;
    private final Map<String, Rule> rules = new LinkedHashMap<>();
    private AppState state = AppState.ACTIVE;
    private Battery.Charge battery = new Battery.Charge(80, false);
    private final List<Runnable> listeners = new ArrayList<>();

    Conditions(Project project) {
        try {
            network = new SimulatedNetwork();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String start = "18.4861,-69.9312", written = project.settings.getProperty("simulator.location", start), bad = null;
        SimulatedPlace p;
        try {
            p = new SimulatedPlace(written, this::changed);
        } catch (IllegalArgumentException e) {
            bad = "simulator.location: " + e.getMessage();
            p = new SimulatedPlace(start, this::changed);
        }
        place = p;
        badPlace = bad;
        for (String what : List.of(CAMERA, LOCATION, NOTIFICATIONS)) rules.put(what, Rule.ASK);
    }

    Rule rule(String permission) {
        return rules.get(permission);
    }

    void rule(String permission, Rule rule) {
        if (rules.put(permission, rule) != rule) changed();
    }

    AppState state() {
        return state;
    }

    void state(AppState next) {
        if (state == next) return;
        state = next;
        changed();
    }

    Battery.Charge battery() {
        return battery;
    }

    void battery(Battery.Charge next) {
        if (next.equals(battery)) return;
        battery = next;
        changed();
    }

    /** Runs each time something changes, whoever changed it. */
    void onChange(Runnable action) {
        listeners.add(action);
    }

    private void changed() {
        listeners.forEach(Runnable::run);
    }
}
