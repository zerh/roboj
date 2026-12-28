package roboj.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import roboj.lower.Reason;

/**
 * What people read about the app outside of it, in each language: {@code name}, and why it needs each
 * permission. In roboj.properties, {@code name.es} is the {@code name} for those who have the phone
 * in Spanish.
 */
public final class AppTexts {
    private static final Pattern TRANSLATED = Pattern.compile("(\\w+)\\.([a-z]{2,3})(?:-([A-Z][a-z]{3}|[A-Z]{2}))?");
    /** The language of Info.plist.xml. */
    private static final String FIRST = "en";

    private final String name;
    private final List<Reason> reasons;
    /** By language, what each key says. */
    private final Map<String, Map<String, String>> translated = new TreeMap<>();
    private final Map<String, String> plain = new TreeMap<>();

    /** {@code reasons} are the permissions that can have a text. */
    public AppTexts(String name, Properties settings, List<Reason> reasons) {
        this.name = name;
        this.reasons = reasons;
        plain.put("name", name);
        for (Reason r : reasons) if (settings.getProperty(r.key()) != null) plain.put(r.key(), settings.getProperty(r.key()));
        for (String key : settings.stringPropertyNames()) {
            Matcher m = TRANSLATED.matcher(key);
            if (!m.matches() || !known(m.group(1))) continue;
            String language = m.group(2) + (m.group(3) == null ? "" : "-" + m.group(3));
            translated.computeIfAbsent(language, l -> new TreeMap<>()).put(m.group(1), settings.getProperty(key));
        }
    }

    private boolean known(String key) {
        for (Reason r : reasons) if (r.key().equals(key) && r.ios() != null) return true;
        return key.equals("name");
    }

    public boolean translatesName() {
        return translated.values().stream().anyMatch(t -> t.containsKey("name"));
    }

    // ---- iOS ----

    /** Writes a folder for each language, next to the app's resources. */
    public void writeIos(Path resources) throws IOException {
        if (translated.isEmpty()) return;
        Map<String, Map<String, String>> all = new TreeMap<>(translated);
        // Without the first language, iOS would show one of the others to whoever speaks neither.
        Map<String, String> first = new TreeMap<>(plain);
        first.putAll(translated.getOrDefault(FIRST, Map.of()));
        all.put(FIRST, first);
        for (var e : all.entrySet()) {
            StringBuilder b = new StringBuilder();
            e.getValue().forEach((key, text) -> {
                for (String k : iosKeys(key)) b.append('"').append(k).append("\" = \"").append(text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")).append("\";\n");
            });
            Path file = resources.resolve(e.getKey() + ".lproj/InfoPlist.strings");
            Files.createDirectories(file.getParent());
            Files.writeString(file, b);
        }
    }

    private List<String> iosKeys(String key) {
        if (key.equals("name")) return List.of("CFBundleDisplayName", "CFBundleName");
        List<String> out = new ArrayList<>();
        for (Reason r : reasons) if (r.key().equals(key) && r.ios() != null) out.add(r.ios());
        return out;
    }

    // ---- Android ----

    private static final String ANDROID_FILE = "roboj_names.xml";

    /** Android does not show reasons: only the name is translated. */
    public void writeAndroid(Path res) throws IOException {
        if (Files.exists(res)) {
            // The ones from before, in case a language was removed.
            try (Stream<Path> s = Files.walk(res)) {
                for (Path p : s.filter(f -> f.endsWith(ANDROID_FILE)).toList()) Files.delete(p);
            }
        }
        android(res.resolve("values"), name);
        for (var e : translated.entrySet()) {
            String text = e.getValue().get("name");
            if (text != null) android(res.resolve("values-" + qualifier(e.getKey())), text);
        }
    }

    /** {@code pt-BR} is written {@code pt-rBR}, and {@code zh-Hant}, {@code b+zh+Hant}. */
    private static String qualifier(String language) {
        int at = language.indexOf('-');
        if (at < 0) return language;
        String rest = language.substring(at + 1);
        return rest.length() == 2 ? language.substring(0, at) + "-r" + rest : "b+" + language.replace('-', '+');
    }

    private static void android(Path folder, String name) throws IOException {
        Files.createDirectories(folder);
        String text = name.replace("&", "&amp;").replace("<", "&lt;").replace("\\", "\\\\").replace("'", "\\'").replace("\"", "\\\"");
        if (text.startsWith("@") || text.startsWith("?")) text = "\\" + text;
        Files.writeString(folder.resolve(ANDROID_FILE), """
                <?xml version="1.0" encoding="utf-8"?>
                <!-- Written by RoboJ from roboj.properties each time you build. -->
                <resources>
                    <string name="app_name">%s</string>
                </resources>
                """.formatted(text));
    }
}
