package roboj.lower;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.GZIPInputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * Warns when the app uses something from Java that exists on the desktop but not on phones. The
 * list comes from the runtime of MobiVM 3.0.2 (Android 12's libcore).
 */
public final class ApiCheck {
    private record Entry(String[] supers, Set<String> members) {}

    private static final Map<String, Entry> TYPES = load();

    private static final Map<String, String> HINTS = Map.ofEntries(
            Map.entry("java/lang/Thread.ofVirtual", "use Tasks.run(...)"),
            Map.entry("java/lang/Thread.startVirtualThread", "use Tasks.run(...)"),
            Map.entry("java/util/concurrent/Executors.newVirtualThreadPerTaskExecutor", "use Tasks.run(...)"),
            Map.entry("java/util/stream/Stream.mapMulti", "use flatMap"),
            Map.entry("java/util/stream/Stream.gather", "Gatherers are not available yet"),
            Map.entry("java/util/List.reversed", "use Collections.reverse on a copy"),
            Map.entry("java/net/http/HttpClient", "use Http.get(...)"));

    private static Map<String, Entry> load() {
        Map<String, Entry> out = new HashMap<>();
        try (var in = new BufferedReader(new InputStreamReader(new GZIPInputStream(ApiCheck.class.getResourceAsStream("/roboj/api.txt.gz")), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                String[] p = line.split("\\|", -1);
                String supers = p[1].trim();
                out.put(p[0], new Entry(supers.isEmpty() ? new String[0] : supers.replace('.', '/').split(" "), new HashSet<>(java.util.Arrays.asList(p[2].split(" ")))));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        // The index assumes a bare name is from the same package; if it does not exist there, it is from java.lang.
        for (Entry t : out.values()) {
            for (int i = 0; i < t.supers.length; i++) {
                String lang = "java/lang/" + t.supers[i].substring(t.supers[i].lastIndexOf('/') + 1);
                if (!out.containsKey(t.supers[i]) && out.containsKey(lang)) t.supers[i] = lang;
            }
        }
        return out;
    }

    private final Set<String> problems = new TreeSet<>(), names = new TreeSet<>();
    private String place;

    /** Returns the problems of a class, one per line. */
    public static Set<String> check(byte[] classFile) {
        ApiCheck c = new ApiCheck();
        new ClassReader(classFile).accept(c.new Scan(), ClassReader.SKIP_FRAMES);
        return c.problems;
    }

    /** Only what is missing, such as {@code Thread.ofVirtual()}. */
    static Set<String> missing(byte[] classFile) {
        ApiCheck c = new ApiCheck();
        new ClassReader(classFile).accept(c.new Scan(), ClassReader.SKIP_FRAMES);
        return c.names;
    }

    private final class Scan extends ClassVisitor {
        private String file;

        Scan() {
            super(Opcodes.ASM9);
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            file = name;
        }

        @Override
        public void visitSource(String source, String debug) {
            if (source != null) file = source;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            place = file;
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public void visitLineNumber(int line, Label start) {
                    place = file + ":" + line;
                }

                @Override
                public void visitMethodInsn(int opcode, String owner, String name, String type, boolean ofInterface) {
                    method(owner, name, type);
                }

                @Override
                public void visitFieldInsn(int opcode, String owner, String name, String type) {
                    member(owner, name, name);
                }

                @Override
                public void visitTypeInsn(int opcode, String type) {
                    if (opcode == Opcodes.NEW) type(type);
                }

                @Override
                public void visitInvokeDynamicInsn(String name, String type, Handle bootstrap, Object... args) {
                    for (Object a : args) if (a instanceof Handle h && h.getDesc().startsWith("(")) method(h.getOwner(), h.getName(), h.getDesc());
                }
            };
        }
    }

    private void method(String owner, String name, String type) {
        member(owner, name, name + "/" + Type.getArgumentTypes(type).length);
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
        Entry t = TYPES.get(type);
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
        names.add(shown);
        String hint = HINTS.get(key);
        if (hint == null) hint = HINTS.get(key.contains(".") ? key.substring(0, key.indexOf('.')) : key);
        problems.add(place + "  " + shown + " is not available on phones." + (hint == null ? "" : " " + Character.toUpperCase(hint.charAt(0)) + hint.substring(1) + "."));
    }
}
