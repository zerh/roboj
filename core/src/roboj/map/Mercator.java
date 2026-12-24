package roboj.map;

import roboj.device.Position;

/** The projection of web maps: the world is a square from 0 to 1, with north at the top. */
final class Mercator {
    private Mercator() {}

    /** Beyond this the square ends: the poles are infinitely far. */
    private static final double LIMIT = 85.05112878;
    private static final double EQUATOR = 40_075_016.686;

    static double x(Position p) {
        return p.longitude() / 360 + 0.5;
    }

    static double y(Position p) {
        double sin = Math.sin(Math.toRadians(Math.max(-LIMIT, Math.min(LIMIT, p.latitude()))));
        return 0.5 - Math.log((1 + sin) / (1 - sin)) / (4 * Math.PI);
    }

    static Position position(double x, double y) {
        double latitude = Math.toDegrees(Math.atan(Math.sinh(Math.PI * (1 - 2 * y))));
        return new Position(latitude, (x - Math.floor(x)) * 360 - 180);
    }

    /** How much of the world's side a distance takes, at that latitude. */
    static double size(double meters, double latitude) {
        return meters / (EQUATOR * Math.cos(Math.toRadians(latitude)));
    }
}
