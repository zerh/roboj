package roboj.cli;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Puts a library in {@code lib/}, with the ones that it needs. That folder is all there is: nobody
 * else keeps a list, and to remove a library its file is deleted.
 */
final class LibraryInstaller {
    private static final Pattern VERSION = Pattern.compile("<version>([^<]+)</version>"), RELEASE = Pattern.compile("<release>([^<]+)</release>");

    private final Repository repository;
    private final Pom.Reader poms;

    LibraryInstaller(Repository repository) {
        this.repository = repository;
        poms = new Pom.Reader(repository);
    }

    /** A library that has to be there, and who asked for it: null if it was the person. */
    private record Found(Library library, Library by) {}

    /**
     * {@code what} is {@code group:name:version}, or without the version to get the latest. Returns
     * what to tell the person.
     */
    List<String> add(String what, Path lib) throws IOException {
        Library asked = parse(what);
        List<String> notes = new ArrayList<>();
        Map<String, Found> all = resolve(asked, notes);

        // First everything is downloaded, so that an error does not leave half of them.
        record Change(Found found, Path old, byte[] data) {}
        List<Change> changes = new ArrayList<>();
        List<String> kept = new ArrayList<>();
        for (Found f : all.values()) {
            Library l = f.library;
            Path old = installed(lib, l.name());
            if (old != null) {
                int order = Library.compareVersions(version(old, l.name()), l.version());
                if (order == 0 || order > 0 && f.by != null) {
                    kept.add("  " + old.getFileName());
                    continue;
                }
            }
            byte[] data = repository.read(l.path("jar"));
            if (data == null) throw new IOException("Maven Central does not have the .jar of " + l);
            changes.add(new Change(f, old, data));
        }

        Files.createDirectories(lib);
        List<String> lines = new ArrayList<>();
        long total = 0;
        for (Change c : changes) {
            Library l = c.found.library;
            Files.write(lib.resolve(l.fileName()), c.data);
            if (c.old != null && !c.old.getFileName().toString().equals(l.fileName())) Files.delete(c.old);
            total += c.data.length;
            lines.add(String.format("  %-44s %6s", l.fileName(), size(c.data.length)) + (c.old == null ? "" : "   instead of " + version(c.old, l.name())) + (c.found.by == null ? "" : "   needed by " + c.found.by.name()));
        }
        if (!changes.isEmpty()) lines.addFirst("Added to lib/:");
        if (!kept.isEmpty()) {
            lines.add("Already in lib/:");
            lines.addAll(kept);
        }
        lines.addAll(notes);
        if (!changes.isEmpty()) lines.add(size(total) + " in total. To remove a library, delete its file.");
        return lines;
    }

    private Library parse(String what) throws IOException {
        String[] p = what.strip().split(":");
        if (p.length < 2 || p.length > 3 || !what.strip().matches("[\\w.:+-]+")) throw new IOException("\"" + what + "\" is not the name of a library. Write it as com.google.code.gson:gson, or with the version, com.google.code.gson:gson:2.11.0");
        Library l = new Library(p[0], p[1], p.length == 3 ? p[2] : "");
        return p.length == 3 ? l : l.withVersion(latest(l));
    }

    /** The newest that is finished. */
    private String latest(Library l) throws IOException {
        byte[] data = repository.read(l.folder() + "maven-metadata.xml");
        if (data == null) throw new IOException("Maven Central does not have " + l.id() + ". Look for its exact name in https://central.sonatype.com");
        String xml = new String(data, StandardCharsets.UTF_8), best = null;
        for (Matcher m = VERSION.matcher(xml); m.find(); ) {
            String v = m.group(1).strip();
            if (v.matches("(?i).*(alpha|beta|snapshot|preview|[-.](m|rc|cr|ea|dev)[-.]?\\d*).*")) continue;
            if (best == null || Library.compareVersions(v, best) > 0) best = v;
        }
        if (best != null) return best;
        Matcher release = RELEASE.matcher(xml);
        if (release.find()) return release.group(1).strip();
        throw new IOException("Write the version of " + l.id() + ": all of them are unfinished");
    }

    // ---- what is needed ----

    /** Of each library only one version fits in an app, and it is the newest that someone asks for. */
    private Map<String, Found> resolve(Library asked, List<String> notes) throws IOException {
        Map<String, String> newest = new HashMap<>(Map.of(asked.id(), asked.version()));
        while (true) {
            notes.clear();
            Map<String, Found> all = walk(asked, newest, notes);
            // A newer version may need other things, so it starts again until nothing changes.
            if (all != null) return all;
        }
    }

    private record Step(Library library, Library by, Set<String> without) {}

    /** Null if a newer version of something already seen appeared, which is left in {@code newest}. */
    private Map<String, Found> walk(Library asked, Map<String, String> newest, List<String> notes) throws IOException {
        Map<String, Found> out = new LinkedHashMap<>();
        Map<String, List<Set<String>>> seen = new HashMap<>();
        Deque<Step> pending = new ArrayDeque<>(List.of(new Step(asked.withVersion(newest.get(asked.id())), null, Set.of())));
        while (!pending.isEmpty()) {
            Step s = pending.poll();
            Library l = s.library;
            // It is looked at again only if this time it can bring something that was left out before.
            List<Set<String>> before = seen.computeIfAbsent(l.id(), k -> new ArrayList<>());
            if (before.stream().anyMatch(s.without::containsAll)) continue;
            before.add(s.without);

            Pom pom = poms.read(l);
            if (pom == null) throw new IOException("Maven Central does not have " + l + (s.by == null ? "" : ", which " + s.by.name() + " needs") + ". Look for its exact name in https://central.sonatype.com");
            if (pom.movedTo() != null) {
                pending.addFirst(new Step(pom.movedTo().withVersion(newest.merge(pom.movedTo().id(), pom.movedTo().version(), LibraryInstaller::newer)), s.by, s.without));
                continue;
            }
            if (pom.packaging().equals("aar")) throw new IOException(l + " is only for Android, and RoboJ apps are for both phones");
            if (!pom.packaging().equals("pom")) out.putIfAbsent(l.id(), new Found(l, s.by));

            for (Pom.Need n : pom.needs()) {
                if (!n.goesInApp() || excluded(n, s.without)) continue;
                if (n.classifier() != null || !n.type().matches("jar|bundle")) {
                    notes.add("Not added: " + n.id() + " (" + (n.classifier() != null ? n.classifier() : n.type()) + "), which " + l.name() + " mentions");
                    continue;
                }
                if (n.version() == null) throw new IOException(l + " does not say which version of " + n.id() + " it needs");
                String wanted = exact(n.version()), had = newest.get(n.id()), now = newer(had, wanted);
                newest.put(n.id(), now);
                if (had != null && !had.equals(now) && seen.containsKey(n.id())) return null;
                Set<String> without = new HashSet<>(s.without);
                without.addAll(n.without());
                pending.add(new Step(new Library(n.group(), n.name(), now), l, without));
            }
        }
        // Something could have been put in line before a newer one appeared.
        for (Found f : out.values()) if (!newest.get(f.library.id()).equals(f.library.version())) return null;
        return out;
    }

    private static boolean excluded(Pom.Need n, Set<String> without) {
        return without.contains(n.id()) || without.contains(n.group() + ":*") || without.contains("*:" + n.name()) || without.contains("*:*");
    }

    private static String newer(String a, String b) {
        return a == null || Library.compareVersions(b, a) > 0 ? b : a;
    }

    /** {@code [1.2,2.0)} means any between them: the first is the one it was surely tried with. */
    private static String exact(String version) {
        if (!version.matches("[\\[(].*")) return version;
        String[] ends = version.replaceAll("[\\[\\]()]", "").split(",");
        return ends[0].isBlank() ? ends[1].strip() : ends[0].strip();
    }

    // ---- lib/ ----

    private static Path installed(Path lib, String name) throws IOException {
        if (!Files.exists(lib)) return null;
        try (Stream<Path> s = Files.list(lib)) {
            return s.filter(p -> version(p, name) != null).findFirst().orElse(null);
        }
    }

    /** Of a file such as {@code gson-2.11.0.jar}, or null if it is another library. */
    private static String version(Path file, String name) {
        Matcher m = Pattern.compile(Pattern.quote(name) + "-(\\d.*)\\.jar").matcher(file.getFileName().toString());
        return m.matches() ? m.group(1) : null;
    }

    private static String size(long bytes) {
        return bytes < 1_000_000 ? Math.max(1, Math.round(bytes / 1000.0)) + " KB" : String.format(java.util.Locale.ROOT, "%.1f MB", bytes / 1_000_000.0);
    }
}
