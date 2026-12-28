package roboj.cli;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import roboj.desktop.Project;
import roboj.lower.AppCode;
import roboj.lower.PhoneBuild;
import roboj.lower.Plugin;
import roboj.lower.Plugin.Place;
import roboj.lower.Reason;

/** The plugins that an app uses, and the parts of RoboJ that work like one, connected to the project of one phone. */
final class PhonePlugins {
    private static final String SOURCES = "src/plugins/java", GRADLE = "roboj.gradle";

    private final Place phone;
    /** By contract. Only those that the code of the app gets to. */
    private final Map<String, Plugin> chosen = new TreeMap<>();
    /** Those that did not come with RoboJ. */
    private final List<String> added = new ArrayList<>();
    /** What the app uses and has nobody behind on this phone. */
    private final List<String> missing = new ArrayList<>();

    PhonePlugins(AppCode app, Properties settings, Place phone) throws IOException {
        this.phone = phone;
        List<Plugin> all = Plugin.in(app.libraries());
        Set<String> used = PhoneBuild.uses(app);
        chosen.putAll(Plugin.needed(all, used, settings, phone));
        for (Plugin p : all) {
            if (chosen.containsValue(p)) added.add(p.name());
            else if (p.isNeeded(used) && !chosen.containsKey(p.contract())) missing.add(p.name());
        }
    }

    private Set<Plugin> all() {
        return new LinkedHashSet<>(chosen.values());
    }

    List<Reason> permissions() {
        return all().stream().flatMap(p -> p.permissions().stream()).toList();
    }

    Map<String, String> plist() {
        Map<String, String> out = new TreeMap<>();
        for (Plugin p : all()) out.putAll(p.plist());
        return out;
    }

    /** What goes in AppPlugins.java. */
    String code() {
        StringBuilder b = new StringBuilder();
        chosen.forEach((contract, p) -> b.append(b.isEmpty() ? "" : "\n        ")
                .append("roboj.plugin.Plugins.offer(").append(contract).append(".class, () -> new ").append(p.implementation(phone)).append("(host));"));
        return b.isEmpty() ? "// None." : b.toString();
    }

    /** Puts their code in the project, where Gradle compiles it with the rest. {@code module} is the folder with build.gradle. */
    void write(Path module) throws IOException {
        Path sources = module.resolve(SOURCES);
        Project.delete(sources);
        Files.createDirectories(sources);
        Map<String, String> from = new TreeMap<>();
        Set<String> dependencies = new LinkedHashSet<>();
        for (Plugin p : all()) {
            for (var e : p.sources(phone).entrySet()) {
                String other = from.put(e.getKey(), p.name());
                if (other != null) throw new IOException("The plugins " + other + " and " + p.name() + " both have " + e.getKey());
                Path to = sources.resolve(e.getKey()).normalize();
                if (!to.startsWith(sources)) throw new IOException("The plugin " + p.name() + " has a file outside of its folder: " + e.getKey());
                Files.createDirectories(to.getParent());
                Files.write(to, e.getValue());
            }
            for (String d : p.dependencies(phone)) {
                if (!Library.looksLike(d)) throw new IOException("The plugin " + p.name() + " asks for \"" + d + "\", which is not the name of a library");
                dependencies.add(d);
            }
        }
        StringBuilder b = new StringBuilder("// What this app needs on this phone, from RoboJ and from its plugins. RoboJ writes this file each time it builds.\n");
        b.append(phone == Place.ANDROID ? "android.sourceSets.main.java.srcDir '" : "sourceSets.main.java.srcDir '").append(SOURCES).append("'\n");
        if (!dependencies.isEmpty()) {
            b.append("\ndependencies {\n");
            for (String d : dependencies) b.append("    implementation '").append(d).append("'\n");
            b.append("}\n");
        }
        Files.writeString(module.resolve(GRADLE), b);
        apply(module.resolve("build.gradle"));
        for (String name : missing) System.out.println("Warning: the plugin " + name + " does not work on " + (phone == Place.ANDROID ? "Android" : "iOS") + ". Ask with Plugins.has(...) before using it there.");
        if (!added.isEmpty()) System.out.println("Plugins: " + String.join(", ", added));
    }

    /** Projects from before 0.15 do not mention it. */
    private void apply(Path build) throws IOException {
        if (chosen.isEmpty()) return;
        String text = Files.exists(build) ? Files.readString(build) : "";
        if (text.contains(GRADLE)) return;
        if (text.isEmpty()) {
            System.out.println("Warning: there is no " + build.getFileName() + ". Apply " + GRADLE + " from yours, or a part of the app will be missing.");
            return;
        }
        Files.writeString(build, text + (text.endsWith("\n") ? "" : "\n") + "\n// What RoboJ and the plugins of the app need.\napply from: '" + GRADLE + "'\n");
        System.out.println("Added " + GRADLE + " to " + build.getParent().getFileName() + "/build.gradle, at the end.");
    }
}
