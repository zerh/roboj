package roboj.platform;

/** Archivos de la carpeta {@code res/} de la app. */
public interface Resources {
    /** Nulo si no existe. */
    byte[] read(String name);
}
