package roboj.desktop;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import roboj.device.Answer;
import roboj.device.Location;
import roboj.device.Position;

/** Where the simulated phone is. It moves when someone writes another place, or with the arrow keys. */
final class SimulatedPlace {
    /** Meters in one degree of latitude. */
    private static final double DEGREE = 111_320;

    private final List<Answer<Position>> followers = new CopyOnWriteArrayList<>();
    private final Runnable changed;
    private double latitude, longitude;

    SimulatedPlace(String start, Runnable changed) {
        this.changed = changed;
        double[] p = read(start);
        latitude = p[0];
        longitude = p[1];
    }

    /** Throws {@link IllegalArgumentException} with what is wrong. */
    private static double[] read(String text) {
        String[] p = text.strip().split("\\s*,\\s*|\\s+");
        try {
            double lat = Double.parseDouble(p[0]), lon = Double.parseDouble(p[1]);
            if (p.length == 2 && Math.abs(lat) <= 90 && Math.abs(lon) <= 180) return new double[] {lat, lon};
        } catch (RuntimeException e) {
            // Said below.
        }
        throw new IllegalArgumentException("Write the location as latitude, longitude: 18.4861, -69.9312");
    }

    void set(String text) {
        double[] p = read(text);
        latitude = p[0];
        longitude = p[1];
        moved();
    }

    void move(double east, double north) {
        latitude = Math.max(-90, Math.min(90, latitude + north / DEGREE));
        longitude += east / (DEGREE * Math.max(0.01, Math.cos(Math.toRadians(latitude))));
        longitude = (longitude + 540) % 360 - 180;
        moved();
    }

    private void moved() {
        for (Answer<Position> a : followers) a.ok(position());
        changed.run();
    }

    Position position() {
        return new Position(latitude, longitude, 10);
    }

    boolean followed() {
        return !followers.isEmpty();
    }

    Location.Watch follow(Answer<Position> answer) {
        followers.add(answer);
        answer.ok(position());
        return () -> followers.remove(answer);
    }

    /** The app starts again: nobody is waiting any more. */
    void forget() {
        followers.clear();
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "%.5f, %.5f", latitude, longitude);
    }
}
