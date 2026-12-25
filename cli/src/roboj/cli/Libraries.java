package roboj.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import roboj.cli.LibraryResolver.Found;

/**
 * The {@code lib/} folder of an app. Its .jar files are what goes in the app; {@code libraries.txt}
 * only remembers which ones were asked for and which files came with them, so that they can be
 * updated and removed. A .jar that someone copied by hand is not there, and is never touched.
 */
final class Libraries {
    private static final String LIST = "libraries.txt";
    private static final String HEADER = "# The libraries of this app. \"roboj add\" and \"roboj remove\" write this file.\n", FILES = "\n# The files that were downloaded for them:\n";

    private final Path lib;
    private final LibraryResolver resolver;
    private final List<Library> asked = new ArrayList<>();
    private final Set<String> downloaded = new LinkedHashSet<>();

    Libraries(Path lib, LibraryResolver resolver) throws IOException {
        this.lib = lib;
        this.resolver = resolver;
        Path list = lib.resolve(LIST);
        if (!Files.exists(list)) return;
        for (String line : Files.readAllLines(list)) {
            String l = line.strip();
            if (l.isEmpty() || l.startsWith("#")) continue;
            if (l.endsWith(".jar") && !l.contains(":") && !l.contains("/") && !l.contains("\\")) {
                downloaded.add(l);
            } else {
                try {
                    asked.add(Library.parse(l));
                } catch (IllegalArgumentException e) {
                    throw new IOException("lib/" + LIST + ": " + e.getMessage());
                }
            }
        }
    }

    /** Adds them, or changes their version. With none, it only downloads again what is in the list. Returns what to tell the person. */
    List<String> add(List<String> names) throws IOException, InterruptedException {
        for (String name : names) {
            Library l;
            try {
                l = Library.parse(name);
            } catch (IllegalArgumentException e) {
                throw new IOException(e.getMessage());
            }
            int before = indexOf(l.id());
            if (before < 0) asked.add(l);
            else asked.set(before, l);
        }
        if (asked.isEmpty()) throw new IOException("Tell me the library, such as roboj add com.google.code.gson:gson");
        return update();
    }

    /** {@code name} can be only {@code gson}. What came with it goes too, unless another library needs it. */
    List<String> remove(String name) throws IOException, InterruptedException {
        List<Library> called = asked.stream().filter(l -> l.isCalled(name)).toList();
        if (called.size() > 1) throw new IOException("There is more than one " + name + ". Write it whole: " + String.join(" or ", called.stream().map(Library::id).toList()));
        if (called.isEmpty()) throw new IOException(why(name));
        asked.remove(called.getFirst());
        return update();
    }

    private String why(String name) {
        String file = name.substring(name.indexOf(':') + 1);
        if (downloaded.stream().anyMatch(f -> f.startsWith(file + "-"))) return file + " is there because another library needs it. Remove that one.";
        if (Files.exists(lib.resolve(name)) || Files.exists(lib.resolve(name + ".jar"))) return "That file was copied by hand. Delete it from lib/.";
        return "This app does not have " + name + ". " + (asked.isEmpty() ? "It has no libraries." : "It has " + String.join(", ", asked.stream().map(Library::id).toList()) + ".");
    }

    private int indexOf(String id) {
        for (int i = 0; i < asked.size(); i++) if (asked.get(i).id().equals(id)) return i;
        return -1;
    }

    /** Leaves in the folder what the list says. Until everything has been downloaded, nothing changes. */
    private List<String> update() throws IOException, InterruptedException {
        List<Found> all = asked.isEmpty() ? List.of() : resolver.resolve(asked);
        // Where it said "the latest", now it says which one that is.
        for (Found f : all) {
            int i = indexOf(f.library().id());
            if (i >= 0) asked.set(i, f.library());
        }
        Files.createDirectories(lib);
        List<String> lines = new ArrayList<>();
        Set<String> now = new LinkedHashSet<>();
        long total = 0;
        for (Found f : all) {
            String name = f.file().getFileName().toString();
            Path target = lib.resolve(name);
            long size = Files.size(f.file());
            total += size;
            boolean there = Files.exists(target) && Files.mismatch(target, f.file()) < 0;
            if (!there) Files.copy(f.file(), target, StandardCopyOption.REPLACE_EXISTING);
            now.add(name);
            lines.add(String.format("%s %-44s %7s", there ? " " : "+", name, size(size)) + (f.neededBy().isEmpty() ? "" : "   needed by " + f.neededBy()));
        }
        for (String old : downloaded) {
            if (now.contains(old)) continue;
            delete(lib.resolve(old));
            lines.add("- " + old);
        }
        lines.addAll(repeated(all, now));
        downloaded.clear();
        downloaded.addAll(now);
        save();
        lines.add(all.isEmpty() ? "No libraries left." : size(total) + " in total");
        return lines;
    }

    private static void delete(Path file) throws IOException {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new IOException("Could not delete " + file.getFileName() + ". On Windows, close the simulator and try again.", e);
        }
    }

    /** The same library, also copied by hand with another version. Only one of them would be used. */
    private List<String> repeated(List<Found> all, Set<String> now) throws IOException {
        List<String> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(lib)) {
            for (Path p : s.sorted().toList()) {
                String file = p.getFileName().toString();
                if (now.contains(file) || downloaded.contains(file)) continue;
                for (Found f : all) {
                    if (file.matches(java.util.regex.Pattern.quote(f.library().name()) + "-\\d.*\\.jar")) out.add("Careful: " + file + " was copied by hand and is another version of " + f.library().name() + ". Delete it.");
                }
            }
        }
        return out;
    }

    private void save() throws IOException {
        Path list = lib.resolve(LIST);
        if (asked.isEmpty()) {
            Files.deleteIfExists(list);
            return;
        }
        StringBuilder b = new StringBuilder(HEADER);
        for (Library l : asked) b.append(l).append('\n');
        b.append(FILES);
        for (String f : downloaded) b.append(f).append('\n');
        Files.writeString(list, b);
    }

    private static String size(long bytes) {
        return bytes < 1_000_000 ? Math.max(1, Math.round(bytes / 1000.0)) + " KB" : String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1_000_000.0);
    }
}
