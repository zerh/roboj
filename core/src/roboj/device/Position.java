package roboj.device;

/** Lugar en grados. {@code accuracy} es el margen de error, en metros. */
public record Position(double latitude, double longitude, double accuracy) {}
