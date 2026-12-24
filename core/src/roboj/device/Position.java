package roboj.device;

/** A place in degrees. {@code accuracy} is the margin of error, in meters. */
public record Position(double latitude, double longitude, double accuracy) {
    /** An exact place, such as that of a shop. */
    public Position(double latitude, double longitude) {
        this(latitude, longitude, 0);
    }
}
