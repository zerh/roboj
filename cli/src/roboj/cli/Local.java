package roboj.cli;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** A library that does not come from Maven Central: a plugin that RoboJ brings, or something in this computer. */
interface Local {
    /** As libraries.txt says it. */
    String written();

    /** How a person calls it. */
    String name();

    /** False if it is in another computer. */
    default boolean exists() {
        return true;
    }

    /** Where its code is, if someone is writing it here. */
    default List<Path> sources() {
        return List.of();
    }

    /** What it needs from Maven Central. */
    List<Library> needs() throws IOException;

    /** The .jar, with the name that it will have in the app. {@code libraries} are the others of the app. */
    Path jar(List<Path> libraries) throws IOException;
}
