package roboj.lower;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A library that also has code of each phone. {@code roboj-plugin.properties} says which interface
 * the app uses and which class implements it in each place. That of the phones travels as .java
 * files, and is compiled with the app: whoever writes it does not need the tools of both.
 */
public record Plugin(String name, Properties says, Map<String, byte[]> files) {
    public static final String FILE = "roboj-plugin.properties";
    private static final Pattern PERMISSION = Pattern.compile("permission\\.(\\w+)\\.(?:android|ios|purpose)");
    private static final String PLIST = "ios.plist.";

    /** Where the app runs. The names are the ones of the file. */
    public enum Place {
        ANDROID, IOS, SIMULATOR, TEST;

        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** Null if this library is not a plugin. */
    public static Plugin read(Path jar) throws IOException {
        try (FileSystem fs = FileSystems.newFileSystem(jar)) {
            Path file = fs.getPath("/", FILE);
            if (!Files.exists(file)) return null;
            Map<String, byte[]> sources = new TreeMap<>();
            AppCode.read(fs.getPath("/"), (name, bytes) -> {
                if (name.endsWith(".java")) sources.put(name, bytes);
            });
            return of(jar.getFileName().toString(), Files.readString(file, StandardCharsets.UTF_8), sources);
        }
    }

    /** {@code where} is only for the errors. */
    public static Plugin of(String where, String text, Map<String, byte[]> files) throws IOException {
        Properties says = new Properties();
        try (Reader in = new StringReader(text)) {
            says.load(in);
        }
        for (String needed : List.of("name", "contract")) if (says.getProperty(needed, "").isBlank()) throw new IOException(where + ": " + FILE + " does not say \"" + needed + "\"");
        return new Plugin(says.getProperty("name").strip(), says, files);
    }

    public static List<Plugin> in(List<Path> libraries) throws IOException {
        List<Plugin> out = new ArrayList<>();
        for (Path p : libraries) {
            Plugin x = read(p);
            if (x != null) out.add(x);
        }
        return out;
    }

    /** The interface that the app uses. */
    public String contract() {
        return says.getProperty("contract").strip();
    }

    /** The class, or null if it does not work there. Tests use that of the simulator unless there is one for them. */
    public String implementation(Place place) {
        String c = says.getProperty(place.key(), "").strip();
        if (c.isEmpty()) return place == Place.TEST ? implementation(Place.SIMULATOR) : null;
        return c;
    }

    /** Whether a file of the .jar has nothing to do on a phone. */
    boolean stays(String file) {
        if (file.equals(FILE) || file.startsWith("android/") || file.startsWith("ios/")) return true;
        for (Place p : List.of(Place.SIMULATOR, Place.TEST)) {
            String c = says.getProperty(p.key(), "").strip().replace('.', '/');
            if (!c.isEmpty() && (file.equals(c + ".class") || file.startsWith(c + "$"))) return true;
        }
        return false;
    }

    /** The .java files for a phone, by their path from the root of the sources. */
    public Map<String, byte[]> sources(Place place) {
        String folder = place.key() + "/";
        Map<String, byte[]> out = new TreeMap<>();
        files.forEach((name, bytes) -> {
            if (name.startsWith(folder)) out.put(name.substring(folder.length()), bytes);
        });
        return out;
    }

    /** What the part that the app uses needs from Maven. It goes to lib/, like any library. */
    public List<String> dependencies() {
        return list("dependencies");
    }

    /** What it needs from Maven only on that phone. */
    public List<String> dependencies(Place place) {
        return list(place.key() + ".dependencies");
    }

    private List<String> list(String key) {
        return Arrays.stream(says.getProperty(key, "").split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    public List<Reason> permissions() {
        TreeSet<String> keys = new TreeSet<>();
        for (String k : says.stringPropertyNames()) {
            Matcher m = PERMISSION.matcher(k);
            if (m.matches()) keys.add(m.group(1));
        }
        List<Reason> out = new ArrayList<>();
        for (String k : keys) {
            String start = "permission." + k + ".", ios = says.getProperty(start + "ios");
            out.add(new Reason(k, list(start + "android").stream().map(n -> n.contains(".") ? n : Reason.ANDROID + n).toList(), ios == null ? null : ios.strip(), says.getProperty(start + "purpose", "work")));
        }
        return out;
    }

    /** Other lines for Info.plist: a text, or true or false. */
    public Map<String, String> plist() {
        Map<String, String> out = new TreeMap<>();
        for (String k : says.stringPropertyNames()) if (k.startsWith(PLIST)) out.put(k.substring(PLIST.length()), says.getProperty(k).strip());
        return out;
    }

    /**
     * Who implements each contract in a place. If there is more than one, the app chooses in
     * roboj.properties: {@code plugin.com.company.Contract=name}.
     */
    public static Map<String, Plugin> choose(List<Plugin> all, Properties app, Place place) throws IOException {
        Map<String, List<Plugin>> offers = new LinkedHashMap<>();
        for (Plugin p : all) if (p.implementation(place) != null) offers.computeIfAbsent(p.contract(), k -> new ArrayList<>()).add(p);
        Map<String, Plugin> out = new LinkedHashMap<>();
        for (var e : offers.entrySet()) {
            String key = "plugin." + e.getKey(), wanted = app.getProperty(key, "").strip();
            List<Plugin> who = e.getValue();
            // The one that was chosen may leave a place to another.
            List<Plugin> chosen = who.stream().filter(p -> p.name.equals(wanted)).toList();
            if (chosen.isEmpty() && who.size() == 1) chosen = who;
            if (chosen.size() != 1) throw new IOException("More than one plugin implements " + e.getKey() + ": " + String.join(", ", who.stream().map(Plugin::name).toList()) + ". Choose in roboj.properties: " + key + "=" + who.getFirst().name);
            out.put(e.getKey(), chosen.getFirst());
        }
        return out;
    }
}
