package roboj.lower;

import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;

/** What a .class file says without running it. */
final class ClassFile {
    private ClassFile() {}

    /** Tag of a class name in the constant pool. */
    private static final int CLASS_CONSTANT = 7;

    /** The classes it mentions, written as {@code java/util/List}. */
    static Set<String> references(byte[] classFile) {
        Set<String> out = new HashSet<>();
        ClassReader r = new ClassReader(classFile);
        char[] buffer = new char[r.getMaxStringLength()];
        for (int i = 1; i < r.getItemCount(); i++) {
            int at = r.getItem(i);
            if (at == 0 || r.readByte(at - 1) != CLASS_CONSTANT) continue;
            String name = r.readUTF8(at, buffer);
            if (name.startsWith("[")) {
                Type element = Type.getType(name).getElementType();
                if (element.getSort() == Type.OBJECT) out.add(element.getInternalName());
            } else {
                out.add(name);
            }
        }
        return out;
    }
}
