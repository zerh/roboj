package roboj.lower;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Stream;

/** Everything an app brings: its own classes, in a folder, and the .jar files of its libraries. */
public record AppCode(Path classes, List<Path> libraries) {
    /** An app without libraries. */
    public AppCode(Path classes) {
        this(classes, List.of());
    }

    interface Sink {
        void accept(String name, byte[] bytes) throws IOException;
    }

    /** To look at the classes, not to run them. Close it: on Windows it does not let the files be deleted. */
    URLClassLoader loader() throws IOException {
        List<URL> all = new ArrayList<>();
        all.add(classes.toUri().toURL());
        for (Path p : libraries) all.add(p.toUri().toURL());
        return new URLClassLoader(all.toArray(URL[]::new), AppCode.class.getClassLoader());
    }

    void ownClasses(Sink sink) throws IOException {
        read(classes, (name, bytes) -> {
            if (name.endsWith(".class")) sink.accept(name, bytes);
        });
    }

    /** Classes and resources of a library, without what only matters to the .jar it came in. */
    static void library(Path jar, Sink sink) throws IOException {
        try (FileSystem fs = FileSystems.newFileSystem(jar)) {
            read(fs.getPath("/"), (name, bytes) -> {
                boolean useless = name.endsWith("module-info.class") || name.startsWith("META-INF/versions/") || name.startsWith("META-INF/maven/")
                        || name.matches("META-INF/(MANIFEST\\.MF|INDEX\\.LIST|[^/]+\\.(SF|RSA|DSA|EC))");
                if (!useless) sink.accept(name, bytes);
            });
        }
    }

    /** The files of a folder, in order. */
    static void read(Path root, Sink sink) throws IOException {
        TreeMap<String, Path> files = new TreeMap<>();
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) files.put(root.relativize(p).toString().replace('\\', '/'), p);
        }
        for (var e : files.entrySet()) sink.accept(e.getKey(), Files.readAllBytes(e.getValue()));
    }
}
