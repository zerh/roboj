package roboj.cli;

import java.util.regex.Pattern;

/** A library as Maven names them: {@code com.google.code.gson:gson:2.11.0}. */
record Library(String group, String name, String version) {
    /** How Gradle writes the newest version. */
    private static final String LATEST = "+";
    private static final Pattern WRITTEN = Pattern.compile("[\\w.-]+:[\\w.-]+(:[\\w.+-]+)?");

    static boolean looksLike(String text) {
        return WRITTEN.matcher(text).matches();
    }

    /** Without the version, it is the latest. */
    static Library parse(String text) {
        if (!looksLike(text)) throw new IllegalArgumentException("\"" + text + "\" is not the name of a library. Write it as com.google.code.gson:gson, or with the version, com.google.code.gson:gson:2.11.0");
        String[] p = text.split(":");
        return new Library(p[0], p[1], p.length == 3 ? p[2] : LATEST);
    }

    /** The same library, whatever its version. */
    String id() {
        return group + ":" + name;
    }

    /** Whether someone who writes only {@code gson} means this one. */
    boolean isCalled(String text) {
        return text.equals(name) || text.equals(id()) || text.equals(toString());
    }

    @Override
    public String toString() {
        return id() + ":" + version;
    }
}
