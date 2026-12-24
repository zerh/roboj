package roboj.cli;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;
import java.util.stream.Stream;

/** Looks at {@code res/texts.properties} and its translations. */
public final class TextFiles {
    private TextFiles() {}

    /** What is not translated, or is only in a translation. */
    public static List<String> problems(Path resources) throws IOException {
        List<String> out = new ArrayList<>();
        if (!Files.isDirectory(resources)) return out;
        List<Path> translations;
        try (Stream<Path> s = Files.list(resources)) {
            translations = s.filter(p -> p.getFileName().toString().matches("texts\\..+\\.properties")).sorted().toList();
        }
        Path first = resources.resolve("texts.properties");
        if (!Files.exists(first)) {
            if (!translations.isEmpty()) out.add("res/texts.properties is missing: it has the texts for whoever speaks none of the other languages");
            return out;
        }
        TreeSet<String> all = names(first);
        for (Path p : translations) {
            String file = "res/" + p.getFileName(), code = p.getFileName().toString().replaceAll("^texts\\.|\\.properties$", "");
            if (!code.matches("[a-z]{2,3}(-[A-Z][a-z]{3})?(-[A-Z]{2})?")) {
                out.add(file + ": \"" + code + "\" is not a language. Write it as es, or as pt-BR");
                continue;
            }
            TreeSet<String> here = names(p), without = new TreeSet<>(all), extra = new TreeSet<>(here);
            without.removeAll(here);
            extra.removeAll(all);
            // pt-BR only needs what changes from pt.
            if (code.contains("-") && Files.exists(resources.resolve("texts." + code.substring(0, code.indexOf('-')) + ".properties"))) without.clear();
            if (!without.isEmpty()) out.add(file + " does not translate " + String.join(", ", without));
            if (!extra.isEmpty()) out.add(file + " has " + String.join(", ", extra) + ", which is not in texts.properties");
        }
        return out;
    }

    private static TreeSet<String> names(Path file) throws IOException {
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file)) {
            p.load(in);
        } catch (IllegalArgumentException e) {
            throw new IOException("Could not read " + file.getFileName() + ": " + e.getMessage());
        }
        return new TreeSet<>(p.stringPropertyNames());
    }
}
