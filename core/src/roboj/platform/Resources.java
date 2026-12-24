package roboj.platform;

/** Files from the app's {@code res/} folder. */
public interface Resources {
    /** Null if it does not exist. */
    byte[] read(String name);
}
