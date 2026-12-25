package roboj.cli;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import roboj.lower.PhoneBuild;

/** Asks Gradle, with the same copy that builds the Android app. It only runs when the libraries change. */
final class GradleResolver implements LibraryResolver {
    private static final Pattern MISSING = Pattern.compile("Could not find (?:any (?:matches for|version that matches) )?([\\w.-]+:[\\w.-]+(?::[\\w.+-]+?)?)[.]?\\s");
    private static final Pattern ANDROID_ONLY = Pattern.compile("No matching variant of ([\\w.-]+:[\\w.-]+:[\\w.+-]+)");
    private static final Pattern REQUIRED_BY = Pattern.compile("Required by:\\s+([^\\n]+)");
    private static final Pattern NETWORK = Pattern.compile("Could not (?:GET|HEAD|get resource) '([^']+)'|UnknownHostException|ConnectException");

    private final Path work;

    /** {@code work} is a folder that can be deleted. */
    GradleResolver(Path work) {
        this.work = work;
    }

    @Override
    public List<Found> resolve(List<Library> wanted) throws IOException, InterruptedException {
        PhoneBuild.copyResources("roboj/templates/android", work, (name, bytes) -> name.startsWith("gradle") && !name.equals("gradle.properties") ? bytes : null);
        PhoneBuild.copyResources("roboj/libraries", work, (name, bytes) -> bytes);
        Path found = work.resolve("found.txt");
        Files.deleteIfExists(found);
        Files.write(work.resolve("wanted.txt"), wanted.stream().map(Library::toString).toList());
        String said = run();
        if (!Files.exists(found)) throw new IOException(explain(said));
        List<Found> out = new ArrayList<>();
        for (String line : Files.readAllLines(found)) {
            if (line.isEmpty()) continue;
            String[] p = line.split("\t");
            Library l = new Library(p[0], p[1], p[2]);
            if (!p[4].endsWith(".jar")) throw new IOException(onlyAndroid(l.toString()));
            out.add(new Found(l, p[3], Path.of(p[4])));
        }
        return out;
    }

    private String run() throws IOException, InterruptedException {
        System.out.println(downloaded() ? "Looking for the libraries..." : "Downloading Gradle, only this first time. It also builds the app for Android...");
        work.resolve("gradlew").toFile().setExecutable(true);
        Path log = work.resolve("gradle.log");
        ProcessBuilder b = new ProcessBuilder(Main.gradleCommand("find", "-q", "--no-daemon", "--console=plain")).directory(work.toFile())
                .redirectErrorStream(true).redirectOutput(log.toFile());
        b.environment().put("JAVA_HOME", System.getProperty("java.home"));
        b.start().waitFor();
        return Files.readString(log, StandardCharsets.ISO_8859_1);
    }

    /** Whether this computer already has the version of Gradle that the project says. */
    private boolean downloaded() throws IOException {
        Matcher m = Pattern.compile("/(gradle-[^/]+)\\.zip").matcher(Files.readString(work.resolve("gradle/wrapper/gradle-wrapper.properties")));
        String home = System.getenv("GRADLE_USER_HOME");
        Path dists = (home == null ? Path.of(System.getProperty("user.home"), ".gradle") : Path.of(home)).resolve("wrapper/dists");
        return m.find() && Files.isDirectory(dists.resolve(m.group(1)));
    }

    /** What Gradle says, in one line that a person can act on. */
    static String explain(String said) {
        Matcher m = NETWORK.matcher(said);
        if (m.find()) return "Could not reach Maven Central. Is there internet? " + (m.group(1) == null ? "" : m.group(1));
        m = MISSING.matcher(said);
        if (m.find()) {
            String name = m.group(1).replace(":+", "");
            if (said.contains("rejected by component selection rules")) return "Write the version of " + name + ", because all of them are unfinished.";
            // The path from the project to it. The last step is who asked.
            Matcher path = REQUIRED_BY.matcher(said.substring(m.end()));
            String[] steps = path.find() ? path.group(1).strip().split("\\s*>\\s*") : new String[1];
            return "Maven Central does not have " + name + (steps.length > 1 ? ", which " + steps[steps.length - 1] + " needs" : "") + ". Look for its exact name in https://central.sonatype.com";
        }
        m = ANDROID_ONLY.matcher(said);
        if (m.find()) return onlyAndroid(m.group(1));
        return "Gradle could not find the libraries. This is what it said:\n\n" + said.lines().filter(l -> !l.isBlank()).limit(20).collect(Collectors.joining("\n"));
    }

    private static String onlyAndroid(String library) {
        return library + " has no .jar that works on both phones. It is probably only for Android.";
    }
}
