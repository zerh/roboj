package roboj.cli;

import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The links that open the app, {@code links=shop} in {@code roboj.properties}, as each phone wants to know them. */
final class AppLinks {
    private static final String FROM = "<!-- roboj:links -->", TO = "<!-- /roboj:links -->", FILTER = "</intent-filter>";
    /** The browser opens the first two, and the phone the others. */
    private static final List<String> TAKEN = List.of("http", "https", "tel", "mailto", "sms", "file", "content", "about", "javascript");

    private final List<String> kinds;

    AppLinks(Properties settings) {
        kinds = Stream.of(settings.getProperty("links", "").split(",")).map(s -> s.strip().toLowerCase(Locale.ROOT)).filter(s -> !s.isEmpty()).distinct().toList();
        for (String kind : kinds) {
            if (!kind.matches("[a-z][a-z0-9+.-]*")) throw new Main.Stop("\"" + kind + "\", in the links of roboj.properties, has to be only the beginning, such as shop for shop://product/7");
            if (TAKEN.contains(kind)) throw new Main.Stop("The links of roboj.properties cannot have \"" + kind + "\": they are not of one app");
        }
    }

    boolean isEmpty() {
        return kinds.isEmpty();
    }

    /** Rewrites the marked block of the activity. A project from before has no marks, and gets them after what opens the app. */
    String inManifest(String manifest) {
        int from = manifest.indexOf(FROM), to = manifest.indexOf(TO);
        if (from >= 0 && to > from) return manifest.substring(0, from) + block(indent(manifest, from)) + manifest.substring(to + TO.length());
        if (isEmpty()) return manifest;
        int filter = manifest.indexOf(FILTER, Math.max(0, manifest.indexOf("roboj.android.MainActivity")));
        if (filter < 0) throw new Main.Stop("AndroidManifest.xml does not have the activity of RoboJ, roboj.android.MainActivity");
        int end = filter + FILTER.length();
        String indent = indent(manifest, filter);
        return manifest.substring(0, end) + "\n" + indent + block(indent) + manifest.substring(end);
    }

    private static String indent(String text, int at) {
        return text.substring(text.lastIndexOf('\n', at) + 1, at);
    }

    private String block(String indent) {
        StringBuilder b = new StringBuilder(FROM).append('\n');
        if (!isEmpty()) {
            b.append(indent).append("<intent-filter>\n");
            for (String line : List.of("action android:name=\"android.intent.action.VIEW\"", "category android:name=\"android.intent.category.DEFAULT\"", "category android:name=\"android.intent.category.BROWSABLE\"")) {
                b.append(indent).append("    <").append(line).append(" />\n");
            }
            for (String kind : kinds) b.append(indent).append("    <data android:scheme=\"").append(kind).append("\" />\n");
            b.append(indent).append("</intent-filter>\n");
        }
        return b.append(indent).append(TO).toString();
    }

    /** The lines of Info.plist.xml. */
    String inPlist(String id, String indent) {
        if (isEmpty()) return "";
        String all = kinds.stream().map(k -> "<string>" + k + "</string>").collect(Collectors.joining());
        return indent + "<key>CFBundleURLTypes</key>\n"
                + indent + "<array><dict><key>CFBundleURLName</key><string>" + id + "</string><key>CFBundleURLSchemes</key><array>" + all + "</array></dict></array>\n";
    }
}
