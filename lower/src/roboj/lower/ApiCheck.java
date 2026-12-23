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
 * Avisa cuando la app usa algo de Java que existe en el escritorio pero no en los teléfonos. La
 * lista sale del runtime de MobiVM 3.0.2 (libcore de Android 12).
 */
public final class ApiCheck {
    private record Type(String[] supers, Set<String> members) {}

    private static final Map<String, Type> TYPES = load();

    private static final Map<String, String> HINTS = Map.ofEntries(
            Map.entry("java/lang/Thread.ofVirtual", "usa Tasks.run(...)"),
            Map.entry("java/lang/Thread.startVirtualThread", "usa Tasks.run(...)"),
            Map.entry("java/util/concurrent/Executors.newVirtualThreadPerTaskExecutor", "usa Tasks.run(...)"),
            Map.entry("java/util/stream/Stream.mapMulti", "usa flatMap"),
            Map.entry("java/util/stream/Stream.gather", "todavía no hay Gatherers"),
            Map.entry("java/util/List.reversed", "usa Collections.reverse sobre una copia"),
            Map.entry("java/net/http/HttpClient", "usa HttpURLConnection dentro de Tasks.run"));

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
        // El índice supone que un nombre suelto es del mismo paquete; si no existe ahí, es de java.lang.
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

    /** Devuelve los problemas de una clase, uno por línea. */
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

    /** Lo que la conversión desde Java 25 elimina. */
    private static boolean lowered(String name) {
        return name.equals("java/lang/Record") || name.equals("java/lang/MatchException") || name.startsWith("java/lang/runtime/");
    }

    private void member(String owner, String name, String key) {
        if (!platform(owner) || lowered(owner) || !type(owner)) return;
        Boolean found = find(owner, key, new HashSet<>());
        if (Boolean.FALSE.equals(found)) report(owner + "." + name, owner.substring(owner.lastIndexOf('/') + 1).replace('$', '.') + "." + name + (key.contains("/") ? "()" : ""));
    }

    /** Nulo si no se puede saber, porque falta información de algún tipo superior. */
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
        problems.add(place + "  " + shown + " no está disponible en los teléfonos." + (hint == null ? "" : " " + Character.toUpperCase(hint.charAt(0)) + hint.substring(1) + "."));
    }
}
