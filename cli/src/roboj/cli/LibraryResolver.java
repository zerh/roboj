package roboj.cli;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Knows which .jar files some libraries need to work, and gets them. */
interface LibraryResolver {
    /** {@code neededBy} is empty if the person asked for it. The file is a copy that is not in the project. */
    record Found(Library library, String neededBy, Path file) {}

    /** All of them together, because an app has room for only one version of each library. */
    List<Found> resolve(List<Library> wanted) throws IOException, InterruptedException;
}
