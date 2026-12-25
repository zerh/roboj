package roboj.cli;

import java.math.BigInteger;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A library as Maven names them: {@code com.google.code.gson:gson:2.11.0}. */
record Library(String group, String name, String version) {
    /** The same library, whatever its version. */
    String id() {
        return group + ":" + name;
    }

    String fileName() {
        return name + "-" + version + ".jar";
    }

    /** Where it is in a repository. */
    String path(String extension) {
        return folder() + version + "/" + name + "-" + version + "." + extension;
    }

    String folder() {
        return group.replace('.', '/') + "/" + name + "/";
    }

    Library withVersion(String other) {
        return new Library(group, name, other);
    }

    @Override
    public String toString() {
        return id() + ":" + version;
    }

    // ---- versions ----

    private static final Pattern PIECE = Pattern.compile("\\d+|[a-z]+");
    /** From the least finished to the most. Nothing at all is a finished one. */
    private static final List<String> STAGES = List.of("alpha", "beta", "milestone", "rc", "snapshot", "", "sp");

    /** Positive if {@code a} is newer: 2.10 is newer than 2.9, and 2.0 than 2.0-rc1. */
    static int compareVersions(String a, String b) {
        Matcher x = PIECE.matcher(a.toLowerCase(java.util.Locale.ROOT)), y = PIECE.matcher(b.toLowerCase(java.util.Locale.ROOT));
        while (true) {
            String p = x.find() ? x.group() : null, q = y.find() ? y.group() : null;
            if (p == null && q == null) return 0;
            int order = comparePieces(p, q);
            if (order != 0) return order;
        }
    }

    private static int comparePieces(String p, String q) {
        boolean first = p != null && Character.isDigit(p.charAt(0)), second = q != null && Character.isDigit(q.charAt(0));
        if (first || second) {
            // 1.0.1 is newer than 1.0, and that one than 1.0-beta. 1.0.0 is the same as 1.0.
            if (first && second) return new BigInteger(p).compareTo(new BigInteger(q));
            String other = first ? q : p;
            int order = other != null ? 1 : new BigInteger(first ? p : q).signum();
            return first ? order : -order;
        }
        int a = stage(p), b = stage(q);
        return a != b ? Integer.compare(a, b) : a < STAGES.size() ? 0 : p.compareTo(q);
    }

    private static int stage(String piece) {
        if (piece == null) return STAGES.indexOf("");
        int i = switch (piece) {
            case "a" -> 0;
            case "b" -> 1;
            case "m" -> 2;
            case "cr" -> 3;
            case "final", "ga", "release" -> STAGES.indexOf("");
            default -> STAGES.indexOf(piece);
        };
        return i < 0 ? STAGES.size() : i;
    }
}
