package roboj.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import roboj.cli.LibraryResolver.Found;
import roboj.desktop.Project;

/**
 * The {@code lib/} folder of an app. Its .jar files are what goes in the app; {@code libraries.txt}
 * only remembers which ones were asked for and which files came with them, so that they can be
 * updated and removed. A .jar that someone copied by hand is not there, and is never touched.
 */
final class Libraries implements Project.Companion {
    private static final String LIST = "libraries.txt";
    private static final String HEADER = "# The libraries of this app. \"roboj add\" and \"roboj remove\" write this file.\n", FILES = "\n# The files that were downloaded for them:\n";

    private final Path lib;
    private final LibraryResolver resolver;
    private final Locals locals;
    private final List<Library> asked = new ArrayList<>();
    private final List<Local> here = new ArrayList<>();
    /** What was a plugin and now is in RoboJ. */
    private final List<String> old = new ArrayList<>();
    private final Set<String> downloaded = new LinkedHashSet<>();

    Libraries(Path lib, LibraryResolver resolver, Locals locals) throws IOException {
        this.lib = lib;
        this.resolver = resolver;
        this.locals = locals;
        Path list = lib.resolve(LIST);
        if (!Files.exists(list)) return;
        for (String line : Files.readAllLines(list)) {
            String l = line.strip();
            if (l.isEmpty() || l.startsWith("#")) continue;
            if (Locals.OF_ROBOJ.containsKey(l)) {
                old.add(l);
            } else if (l.endsWith(".jar") && !l.contains(":") && !l.contains("/") && !l.contains("\\")) {
                downloaded.add(l);
            } else if (Library.looksLike(l)) {
                asked.add(Library.parse(l));
            } else {
                here.add(locals.remembered(l));
            }
        }
    }

    /** Adds them, or changes their version. With none, it only downloads again what is in the list. Returns what to tell the person. */
    List<String> add(List<String> names) throws IOException, InterruptedException {
        for (String name : names) {
            Local local = Library.looksLike(name) ? null : locals.asked(name);
            if (local != null) {
                here.removeIf(x -> x.name().equals(local.name()));
                here.add(local);
                continue;
            }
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
        if (asked.isEmpty() && here.isEmpty()) throw new IOException("Tell me the library, such as roboj add com.google.code.gson:gson");
        return update();
    }

    /** {@code name} can be only {@code gson}. What came with it goes too, unless another library needs it. */
    List<String> remove(String name) throws IOException, InterruptedException {
        if (here.removeIf(x -> x.name().equals(name) || x.written().equals(name))) return update();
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
        return "This app does not have " + name + ". " + (asked.isEmpty() && here.isEmpty() ? "It has no libraries." : "It has " + String.join(", ", Stream.concat(asked.stream().map(Library::id), here.stream().map(Local::name)).toList()) + ".");
    }

    private int indexOf(String id) {
        for (int i = 0; i < asked.size(); i++) if (asked.get(i).id().equals(id)) return i;
        return -1;
    }

    /** Leaves in the folder what the list says. Until everything has been downloaded, nothing changes. */
    private List<String> update() throws IOException, InterruptedException {
        Map<String, Library> wanted = new LinkedHashMap<>();
        Map<String, String> neededBy = new HashMap<>();
        for (Library l : asked) wanted.put(l.id(), l);
        for (Local x : here) for (Library l : x.needs()) if (wanted.putIfAbsent(l.id(), l) == null) neededBy.put(l.id(), x.name());
        List<Found> all = wanted.isEmpty() ? List.of() : resolver.resolve(List.copyOf(wanted.values()));
        // Where it said "the latest", now it says which one that is.
        for (Found f : all) {
            int i = indexOf(f.library().id());
            if (i >= 0) asked.set(i, f.library());
        }
        // By file, who needs it.
        Map<Path, String> files = new LinkedHashMap<>();
        for (Found f : all) files.put(f.file(), f.neededBy().isEmpty() ? neededBy.getOrDefault(f.library().id(), "") : f.neededBy());
        List<Path> downloads = List.copyOf(files.keySet());
        for (Local x : here) files.put(x.jar(downloads), "");
        Files.createDirectories(lib);
        List<String> lines = new ArrayList<>();
        Set<String> now = new LinkedHashSet<>();
        long total = 0;
        for (var e : files.entrySet()) {
            String name = e.getKey().getFileName().toString();
            long size = Files.size(e.getKey());
            total += size;
            boolean there = !copy(e.getKey());
            now.add(name);
            lines.add(String.format("%s %-44s %7s", there ? " " : "+", name, size(size)) + (e.getValue().isEmpty() ? "" : "   needed by " + e.getValue()));
        }
        for (String file : downloaded) {
            if (now.contains(file)) continue;
            delete(lib.resolve(file));
            lines.add("- " + file);
        }
        lines.addAll(repeated(all, now));
        old.clear();
        downloaded.clear();
        downloaded.addAll(now);
        save();
        lines.add(files.isEmpty() ? "No libraries left." : size(total) + " in total");
        return lines;
    }

    /** False if it was already there. */
    private boolean copy(Path file) throws IOException {
        Path target = lib.resolve(file.getFileName().toString());
        if (Files.exists(target) && Files.mismatch(target, file) < 0) return false;
        Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
        return true;
    }

    /** What is in this computer may have changed since it was added: a plugin that someone is writing, or what RoboJ has now. */
    List<String> renew() throws IOException {
        List<String> out = new ArrayList<>();
        for (String name : old) {
            // It would have the same classes as RoboJ, but older.
            String file = "roboj-" + name + ".jar";
            delete(lib.resolve(file));
            downloaded.remove(file);
            out.add("lib/: " + Locals.OF_ROBOJ.get(name) + " is now in RoboJ, so " + file + " is gone. The app does not change.");
        }
        if (!old.isEmpty()) {
            old.clear();
            save();
        }
        if (here.isEmpty()) return out;
        List<Path> libraries;
        try (Stream<Path> s = Files.list(lib)) {
            libraries = s.filter(p -> p.toString().endsWith(".jar") && !p.endsWith("roboj.jar")).toList();
        }
        for (Local x : here) {
            if (!x.exists()) out.add("Tip: " + x.written() + " is not in this computer. The app uses the copy in lib/.");
            else if (copy(x.jar(libraries))) out.add("lib/: " + x.name() + " is up to date.");
        }
        return out;
    }

    @Override
    public void refresh() throws IOException {
        renew().forEach(System.out::println);
    }

    @Override
    public List<Path> watched() {
        return here.stream().flatMap(x -> x.sources().stream()).toList();
    }

    @Override
    public boolean writes(Path file) {
        return here.stream().anyMatch(x -> !x.sources().isEmpty() && file.equals(lib.resolve(x.name() + ".jar")));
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
        if (asked.isEmpty() && here.isEmpty()) {
            Files.deleteIfExists(list);
            return;
        }
        StringBuilder b = new StringBuilder(HEADER);
        for (Library l : asked) b.append(l).append('\n');
        for (Local x : here) b.append(x.written()).append('\n');
        b.append(FILES);
        for (String f : downloaded) b.append(f).append('\n');
        Files.writeString(list, b);
    }

    private static String size(long bytes) {
        return bytes < 1_000_000 ? Math.max(1, Math.round(bytes / 1000.0)) + " KB" : String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1_000_000.0);
    }
}
