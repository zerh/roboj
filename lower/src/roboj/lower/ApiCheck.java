package roboj.lower;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.attribute.SourceFileAttribute;
import java.lang.classfile.Attributes;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.LineNumber;
import java.lang.classfile.instruction.NewObjectInstruction;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.GZIPInputStream;

/**
 * Warns when the app uses something from Java that exists on the desktop but not on phones. The
 * list comes from the runtime of MobiVM 3.0.2 (Android 12's libcore).
 */
public final class ApiCheck {
    private record Type(String[] supers, Set<String> members) {}

    private static final Map<String, Type> TYPES = load();

    private static final Map<String, String> HINTS = Map.ofEntries(
            Map.entry("java/lang/Thread.ofVirtual", "use Tasks.run(...)"),
            Map.entry("java/lang/Thread.startVirtualThread", "use Tasks.run(...)"),
            Map.entry("java/util/concurrent/Executors.newVirtualThreadPerTaskExecutor", "use Tasks.run(...)"),
            Map.entry("java/util/stream/Stream.mapMulti", "use flatMap"),
            Map.entry("java/util/stream/Stream.gather", "Gatherers are not available yet"),
            Map.entry("java/util/List.reversed", "use Collections.reverse on a copy"),
            Map.entry("java/net/http/HttpClient", "use Http.get(...)"));

    private static Map<String, Type> load() {
        Map<String, Type> out = new HashMap<>();
        try (var in = new BufferedReader(new InputStreamReader(new GZIPInputStream(ApiCheck.class.getResourceAsStream("/roboj/api.txt.gz")), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                String[] p = line.split("\\|", -1);
                String supers = p[1].trim();
                out.put(p[0], new Type(supers.isEmpty() ? new String[0] : supers.replace('.', '/').split(" "), new HashSet<>(java.util.Arrays.asList(p[2].split(" ")))));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        // The index assumes a bare name is from the same package; if it does not exist there, it is from java.lang.
        for (Type t : out.values()) {
            for (int i = 0; i < t.supers.length; i++) {
                String lang = "java/lang/" + t.supers[i].substring(t.supers[i].lastIndexOf('/') + 1);
                if (!out.containsKey(t.supers[i]) && out.containsKey(lang)) t.supers[i] = lang;
            }
        }
        return out;
    }

    private final Set<String> problems = new TreeSet<>();
    private String place;

    /** Returns the problems of a class, one per line. */
    public static Set<String> check(byte[] classFile) {
        ApiCheck c = new ApiCheck();
        c.scan(ClassFile.of().parse(classFile));
        return c.problems;
    }

    private void scan(ClassModel model) {
        String file = model.findAttribute(Attributes.sourceFile()).map(SourceFileAttribute::sourceFile).map(Object::toString).orElse(model.thisClass().asInternalName());
        for (MethodModel m : model.methods()) {
            place = file;
            for (CodeModel code : m.code().stream().toList()) {
                for (CodeElement e : code) {
                    switch (e) {
                        case LineNumber n -> place = file + ":" + n.line();
                        case InvokeInstruction i -> member(i.owner().asInternalName(), i.name().stringValue(), i.name().stringValue() + "/" + i.typeSymbol().parameterCount());
                        case FieldInstruction f -> member(f.owner().asInternalName(), f.name().stringValue(), f.name().stringValue());
                        case NewObjectInstruction n -> type(n.className().asInternalName());
                        default -> {}
                    }
                }
            }
        }
    }

    private static boolean platform(String name) {
        return name.startsWith("java/") || name.startsWith("javax/");
    }

    private boolean type(String name) {
        if (!platform(name) || TYPES.containsKey(name) || lowered(name)) return true;
        report(name, name.substring(name.lastIndexOf('/') + 1).replace('$', '.'));
        return false;
    }

    /** What the conversion from Java 25 removes. */
    private static boolean lowered(String name) {
        return name.equals("java/lang/Record") || name.equals("java/lang/MatchException") || name.startsWith("java/lang/runtime/");
    }

    private void member(String owner, String name, String key) {
        if (!platform(owner) || lowered(owner) || !type(owner)) return;
        Boolean found = find(owner, key, new HashSet<>());
        if (Boolean.FALSE.equals(found)) report(owner + "." + name, owner.substring(owner.lastIndexOf('/') + 1).replace('$', '.') + "." + name + (key.contains("/") ? "()" : ""));
    }

    /** Null if it cannot be known, because information about a supertype is missing. */
    private static Boolean find(String type, String key, Set<String> seen) {
        if (!seen.add(type)) return false;
        Type t = TYPES.get(type);
        if (t == null) return null;
        if (t.members.contains(key)) return true;
        boolean unknown = false;
        for (String s : t.supers) {
            Boolean r = find(s, key, seen);
            if (Boolean.TRUE.equals(r)) return true;
            unknown |= r == null;
        }
        Boolean object = type.equals("java/lang/Object") ? Boolean.FALSE : find("java/lang/Object", key, seen);
        return Boolean.TRUE.equals(object) ? Boolean.TRUE : unknown ? null : Boolean.FALSE;
    }

    private void report(String key, String shown) {
        String hint = HINTS.get(key);
        if (hint == null) hint = HINTS.get(key.contains(".") ? key.substring(0, key.indexOf('.')) : key);
        problems.add(place + "  " + shown + " is not available on phones." + (hint == null ? "" : " " + Character.toUpperCase(hint.charAt(0)) + hint.substring(1) + "."));
    }
}
