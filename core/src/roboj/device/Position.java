package roboj.device;

/** A place in degrees. {@code accuracy} is the margin of error, in meters. */
public record Position(double latitude, double longitude, double accuracy) {}
