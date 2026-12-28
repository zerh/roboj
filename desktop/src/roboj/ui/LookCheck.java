package roboj.ui;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Looks at the styles and the drawings of an app without opening it. */
public final class LookCheck {
    private LookCheck() {}

    /** What would not let the app start, or null. */
    public static String styles(String css) {
        for (boolean dark : new boolean[] {false, true}) {
            try {
                new StyleSheet(css, dark);
            } catch (CssException e) {
                return e.getMessage();
            }
        }
        return null;
    }

    /** What the .svg files of {@code res/} have that will not be seen. */
    public static List<String> drawings(Path resources) throws IOException {
        List<String> out = new ArrayList<>();
        if (!Files.isDirectory(resources)) return out;
        try (Stream<Path> all = Files.walk(resources)) {
            for (Path p : all.filter(f -> f.toString().endsWith(".svg")).sorted().toList()) {
                String name = resources.relativize(p).toString().replace('\\', '/');
                try {
                    List<String> problems = Svg.read(Files.readString(p, StandardCharsets.UTF_8)).problems();
                    if (!problems.isEmpty()) out.add(name + " has what Svg does not draw: " + String.join(", ", problems));
                } catch (IllegalArgumentException e) {
                    out.add(name + ", " + e.getMessage());
                }
            }
        }
        return out;
    }
}
