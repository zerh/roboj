package roboj.ui;

import java.util.HashMap;
import java.util.Map;

/** The colors of an SVG file. Those with a name are the ones of the standard, which are not the soft ones of styles.css. */
final class SvgColors {
    private static final Map<String, Integer> NAMES = new HashMap<>();

    static {
        String all = """
                aqua 00ffff beige f5f5dc black 000000 blue 0000ff brown a52a2a chocolate d2691e coral ff7f50 crimson dc143c cyan 00ffff darkblue 00008b \
                darkgray a9a9a9 darkgreen 006400 darkgrey a9a9a9 darkorange ff8c00 darkred 8b0000 deeppink ff1493 dodgerblue 1e90ff firebrick b22222 \
                fuchsia ff00ff gold ffd700 gray 808080 green 008000 grey 808080 hotpink ff69b4 indigo 4b0082 ivory fffff0 khaki f0e68c lavender e6e6fa \
                lightblue add8e6 lightgray d3d3d3 lightgreen 90ee90 lightgrey d3d3d3 lime 00ff00 magenta ff00ff maroon 800000 navy 000080 olive 808000 \
                orange ffa500 orchid da70d6 pink ffc0cb plum dda0dd purple 800080 red ff0000 royalblue 4169e1 salmon fa8072 silver c0c0c0 skyblue 87ceeb \
                slategray 708090 steelblue 4682b4 tan d2b48c teal 008080 tomato ff6347 turquoise 40e0d0 violet ee82ee white ffffff yellow ffff00""";
        String[] p = all.split("\\s+");
        for (int i = 0; i < p.length; i += 2) NAMES.put(p[i], 0xFF000000 | Integer.parseInt(p[i + 1], 16));
    }

    private SvgColors() {}

    static int read(String value) {
        Integer named = NAMES.get(value);
        return named != null ? named : Css.color(value);
    }
}
