package roboj.lower;

import static org.objectweb.asm.Opcodes.*;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.ConstantDynamic;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.RecordComponentVisitor;
import org.objectweb.asm.Type;
import roboj.rt.Backports;

/**
 * Converts classes from up to Java 25 to a format that D8 (Android) and MobiVM (iOS) accept.
 * Records become plain classes and pattern switches become direct comparisons: none of this needs
 * support from the phone's runtime. Lambdas and string concatenation are left alone, because both
 * compilers already translate them.
 */
public final class Lowering {
    private static final int ASM = ASM9;
    private static final String RECORD = "java/lang/Record", OBJECT = "java/lang/Object", STRING = "java/lang/String";
    private static final String MATCH = "java/lang/MatchException", OUR_MATCH = "roboj/rt/MatchException";
    private static final String BACKPORTS = "roboj/rt/Backports", SB = "java/lang/StringBuilder", OBJECTS = "java/util/Objects";
    private static final String SWITCH_TYPE = "(Ljava/lang/Object;I)I";

    private final ClassLoader classes;

    /** {@code classes} finds the .class files of the app and the framework, to compute common types. */
    public Lowering(ClassLoader classes) {
        this.classes = classes;
    }

    /** From "owner.name(parameters)" to the type of the replacement in {@link roboj.rt.Backports}. */
    private static final Map<String, String> REPLACEMENTS = replacements();

    private static Map<String, String> replacements() {
        Map<String, String> out = new HashMap<>();
        for (Method m : Backports.class.getDeclaredMethods()) {
            Backports.Replaces r = m.getAnnotation(Backports.Replaces.class);
            if (r == null) continue;
            Type[] all = Type.getArgumentTypes(m);
            Type[] original = r.isStatic() ? all : java.util.Arrays.copyOfRange(all, 1, all.length);
            for (Class<?> owner : r.value()) {
                out.put(key(Type.getInternalName(owner), m.getName(), Type.getMethodDescriptor(Type.VOID_TYPE, original), r.isStatic()), Type.getMethodDescriptor(m));
            }
        }
        return out;
    }

    private static String key(String owner, String name, String type, boolean isStatic) {
        return owner + (isStatic ? "!" : ".") + name + type.substring(0, type.indexOf(')'));
    }

    /** A reference such as {@code String::isBlank} must also point to the replacement. */
    private static Object replaceHandle(Object c) {
        if (!(c instanceof Handle h) || h.getTag() == H_NEWINVOKESPECIAL || !h.getDesc().startsWith("(")) return c;
        String type = REPLACEMENTS.get(key(h.getOwner(), h.getName(), h.getDesc(), h.getTag() == H_INVOKESTATIC));
        return type == null ? c : new Handle(H_INVOKESTATIC, BACKPORTS, h.getName(), type, false);
    }

    public byte[] lower(byte[] original) {
        ClassReader reader = new ClassReader(original);
        ClassWriter writer = new Writer();
        reader.accept(new Lowered(writer), ClassReader.SKIP_FRAMES);
        return writer.toByteArray();
    }

    private static IllegalArgumentException unsupported(String self, String what) {
        return new IllegalArgumentException(self.substring(self.lastIndexOf('/') + 1) + ": " + what + " is not supported on phones");
    }

    private static String box(Type primitive) {
        return "java/lang/" + switch (primitive.getSort()) {
            case Type.INT -> "Integer";
            case Type.LONG -> "Long";
            case Type.BOOLEAN -> "Boolean";
            case Type.BYTE -> "Byte";
            case Type.SHORT -> "Short";
            case Type.CHAR -> "Character";
            case Type.FLOAT -> "Float";
            default -> "Double";
        };
    }

    private static boolean primitive(Type t) {
        return t.getSort() < Type.ARRAY;
    }

    private record Switch(String name, Object[] labels, boolean enums, Type target) {}

    private record RecordMethod(String name, String type, Object[] bootstrap) {}

    private static final class Lowered extends ClassVisitor {
        private final List<Switch> switches = new ArrayList<>();
        private final List<RecordMethod> recordMethods = new ArrayList<>();
        private String self;
        private boolean isInterface, isRecord;
        private final List<String> components = new ArrayList<>();

        Lowered(ClassVisitor out) {
            super(ASM, out);
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            self = name;
            isInterface = (access & ACC_INTERFACE) != 0;
            isRecord = RECORD.equals(superName);
            super.visit(V11, access & ~ACC_RECORD, name, signature, isRecord ? OBJECT : superName, interfaces);
        }

        @Override
        public RecordComponentVisitor visitRecordComponent(String name, String descriptor, String signature) {
            components.add(name);
            return null;
        }

        @Override
        public void visitPermittedSubclass(String name) {}

        @Override
        public MethodVisitor visitMethod(int access, String name, String type, String signature, String[] exceptions) {
            MethodVisitor out = super.visitMethod(access, name, type, signature, exceptions);
            return self.equals(BACKPORTS) ? out : new Code(out);
        }

        @Override
        public void visitEnd() {
            for (Switch s : switches) switchMethod(s);
            for (RecordMethod m : recordMethods) recordMethod(m);
            if (isRecord) listComponents();
            super.visitEnd();
        }

        private MethodVisitor helper(String name, String type) {
            MethodVisitor m = cv.visitMethod(ACC_PRIVATE | ACC_STATIC | ACC_SYNTHETIC, name, type, null, null);
            m.visitCode();
            return m;
        }

        private static void end(MethodVisitor m) {
            m.visitMaxs(0, 0);
            m.visitEnd();
        }

        // ---- instructions ----

        private final class Code extends MethodVisitor {
            Code(MethodVisitor out) {
                super(ASM, out);
            }

            @Override
            public void visitInvokeDynamicInsn(String name, String type, Handle bootstrap, Object... args) {
                String owner = bootstrap.getOwner();
                switch (owner) {
                    case "java/lang/runtime/ObjectMethods" -> {
                        RecordMethod m = new RecordMethod("$record$" + name, type, args);
                        recordMethods.add(m);
                        super.visitMethodInsn(INVOKESTATIC, self, m.name, type, false);
                    }
                    case "java/lang/runtime/SwitchBootstraps" -> {
                        Switch s = new Switch("$switch$" + switches.size(), args, bootstrap.getName().equals("enumSwitch"), Type.getArgumentTypes(type)[0]);
                        switches.add(s);
                        if (primitive(s.target)) box(s.target);
                        super.visitMethodInsn(INVOKESTATIC, self, s.name, SWITCH_TYPE, isInterface);
                    }
                    case "java/lang/invoke/LambdaMetafactory" -> {
                        Object[] replaced = new Object[args.length];
                        for (int i = 0; i < args.length; i++) replaced[i] = replaceHandle(args[i]);
                        super.visitInvokeDynamicInsn(name, type, bootstrap, replaced);
                    }
                    case "java/lang/invoke/StringConcatFactory" -> super.visitInvokeDynamicInsn(name, type, bootstrap, args);
                    default -> throw unsupported(self, "invokedynamic to " + owner.substring(owner.lastIndexOf('/') + 1));
                }
            }

            /** Boxes the value that is under the int at the top of the stack. */
            private void box(Type t) {
                if (t.getSize() == 1) {
                    super.visitInsn(SWAP);
                } else {
                    super.visitInsn(DUP_X2);
                    super.visitInsn(POP);
                }
                String boxed = Lowering.box(t);
                super.visitMethodInsn(INVOKESTATIC, boxed, "valueOf", "(" + t + ")L" + boxed + ";", false);
                super.visitInsn(SWAP);
            }

            @Override
            public void visitMethodInsn(int opcode, String owner, String name, String type, boolean ofInterface) {
                String replacement = REPLACEMENTS.get(key(owner, name, type, opcode == INVOKESTATIC));
                if (replacement != null) {
                    super.visitMethodInsn(INVOKESTATIC, BACKPORTS, name, replacement, false);
                    Type returns = Type.getReturnType(type);
                    if (!primitive(returns) && !returns.equals(Type.getReturnType(replacement))) super.visitTypeInsn(CHECKCAST, returns.getInternalName());
                } else {
                    super.visitMethodInsn(opcode, owner.equals(RECORD) && name.equals("<init>") ? OBJECT : ours(owner), name, type, ofInterface);
                }
            }

            @Override
            public void visitTypeInsn(int opcode, String type) {
                super.visitTypeInsn(opcode, ours(type));
            }

            @Override
            public void visitTryCatchBlock(Label start, Label end, Label handler, String type) {
                super.visitTryCatchBlock(start, end, handler, type == null ? null : ours(type));
            }

            private String ours(String type) {
                return type.equals(MATCH) ? OUR_MATCH : type;
            }
        }

        // ---- records ----

        /** So that {@code roboj.data} can create records: phones do not keep the order of the fields. */
        private void listComponents() {
            MethodVisitor m = helper("$record$components", "()Ljava/lang/String;");
            m.visitLdcInsn(String.join(",", components));
            m.visitInsn(ARETURN);
            end(m);
        }

        private void recordMethod(RecordMethod r) {
            MethodVisitor m = helper(r.name, r.type);
            Handle[] fields = new Handle[r.bootstrap.length - 2];
            for (int i = 0; i < fields.length; i++) fields[i] = (Handle) r.bootstrap[i + 2];
            switch (r.name) {
                case "$record$toString" -> {
                    m.visitTypeInsn(NEW, SB);
                    m.visitInsn(DUP);
                    m.visitMethodInsn(INVOKESPECIAL, SB, "<init>", "()V", false);
                    String prefix = self.substring(Math.max(self.lastIndexOf('/'), self.lastIndexOf('$')) + 1) + "[";
                    for (Handle f : fields) {
                        append(m, prefix + f.getName() + "=");
                        prefix = ", ";
                        field(m, 0, f);
                        Type t = Type.getType(f.getDesc());
                        String as = !primitive(t) ? "Ljava/lang/Object;" : t.getSort() == Type.BYTE || t.getSort() == Type.SHORT ? "I" : t.getDescriptor();
                        m.visitMethodInsn(INVOKEVIRTUAL, SB, "append", "(" + as + ")L" + SB + ";", false);
                    }
                    append(m, fields.length == 0 ? prefix + "]" : "]");
                    m.visitMethodInsn(INVOKEVIRTUAL, SB, "toString", "()Ljava/lang/String;", false);
                    m.visitInsn(ARETURN);
                }
                case "$record$hashCode" -> {
                    m.visitInsn(ICONST_0);
                    for (Handle f : fields) {
                        Type t = Type.getType(f.getDesc());
                        m.visitIntInsn(BIPUSH, 31);
                        m.visitInsn(IMUL);
                        field(m, 0, f);
                        m.visitMethodInsn(INVOKESTATIC, primitive(t) ? box(t) : OBJECTS, "hashCode", primitive(t) ? "(" + t + ")I" : "(Ljava/lang/Object;)I", false);
                        m.visitInsn(IADD);
                    }
                    m.visitInsn(IRETURN);
                }
                case "$record$equals" -> {
                    Label no = new Label();
                    m.visitVarInsn(ALOAD, 1);
                    m.visitTypeInsn(INSTANCEOF, self);
                    m.visitJumpInsn(IFEQ, no);
                    for (Handle f : fields) {
                        Type t = Type.getType(f.getDesc());
                        field(m, 0, f);
                        m.visitVarInsn(ALOAD, 1);
                        m.visitTypeInsn(CHECKCAST, self);
                        m.visitFieldInsn(GETFIELD, self, f.getName(), f.getDesc());
                        switch (t.getSort()) {
                            case Type.LONG -> {
                                m.visitInsn(LCMP);
                                m.visitJumpInsn(IFNE, no);
                            }
                            case Type.FLOAT, Type.DOUBLE -> {
                                m.visitMethodInsn(INVOKESTATIC, box(t), "compare", "(" + t + t + ")I", false);
                                m.visitJumpInsn(IFNE, no);
                            }
                            case Type.ARRAY, Type.OBJECT -> {
                                m.visitMethodInsn(INVOKESTATIC, OBJECTS, "equals", "(Ljava/lang/Object;Ljava/lang/Object;)Z", false);
                                m.visitJumpInsn(IFEQ, no);
                            }
                            default -> m.visitJumpInsn(IF_ICMPNE, no);
                        }
                    }
                    m.visitInsn(ICONST_1);
                    m.visitInsn(IRETURN);
                    m.visitLabel(no);
                    m.visitInsn(ICONST_0);
                    m.visitInsn(IRETURN);
                }
                default -> throw new IllegalStateException(r.name);
            }
            end(m);
        }

        private void field(MethodVisitor m, int variable, Handle f) {
            m.visitVarInsn(ALOAD, variable);
            m.visitFieldInsn(GETFIELD, self, f.getName(), f.getDesc());
        }

        private static void append(MethodVisitor m, String s) {
            m.visitLdcInsn(s);
            m.visitMethodInsn(INVOKEVIRTUAL, SB, "append", "(Ljava/lang/String;)L" + SB + ";", false);
        }

        // ---- switch ----

        /** Generates the method that decides which branch applies, starting from the given index. */
        private void switchMethod(Switch s) {
            MethodVisitor m = helper(s.name, SWITCH_TYPE);
            Label notNull = new Label();
            m.visitVarInsn(ALOAD, 0);
            m.visitJumpInsn(IFNONNULL, notNull);
            m.visitInsn(ICONST_M1);
            m.visitInsn(IRETURN);
            m.visitLabel(notNull);
            for (int i = 0; i < s.labels.length; i++) {
                Label next = new Label();
                m.visitVarInsn(ILOAD, 1);
                m.visitLdcInsn(i);
                m.visitJumpInsn(IF_ICMPGT, next);
                match(s, s.labels[i], m, next);
                m.visitLdcInsn(i);
                m.visitInsn(IRETURN);
                m.visitLabel(next);
            }
            m.visitLdcInsn(s.labels.length);
            m.visitInsn(IRETURN);
            end(m);
        }

        private void match(Switch s, Object label, MethodVisitor m, Label next) {
            if (label instanceof Type type) {
                if (primitive(type)) throw unsupported(self, "a pattern with a primitive type (it is a preview feature)");
                m.visitVarInsn(ALOAD, 0);
                m.visitTypeInsn(INSTANCEOF, type.getInternalName());
                m.visitJumpInsn(IFEQ, next);
            } else if (label instanceof String text) {
                m.visitLdcInsn(text);
                m.visitVarInsn(ALOAD, 0);
                if (s.enums) {
                    m.visitTypeInsn(CHECKCAST, "java/lang/Enum");
                    m.visitMethodInsn(INVOKEVIRTUAL, "java/lang/Enum", "name", "()Ljava/lang/String;", false);
                }
                m.visitMethodInsn(INVOKEVIRTUAL, STRING, "equals", "(Ljava/lang/Object;)Z", false);
                m.visitJumpInsn(IFEQ, next);
            } else if (label instanceof Integer number) {
                Label isInteger = new Label(), compare = new Label();
                m.visitVarInsn(ALOAD, 0);
                m.visitTypeInsn(INSTANCEOF, "java/lang/Integer");
                m.visitJumpInsn(IFNE, isInteger);
                m.visitVarInsn(ALOAD, 0);
                m.visitTypeInsn(INSTANCEOF, "java/lang/Character");
                m.visitJumpInsn(IFEQ, next);
                m.visitVarInsn(ALOAD, 0);
                m.visitTypeInsn(CHECKCAST, "java/lang/Character");
                m.visitMethodInsn(INVOKEVIRTUAL, "java/lang/Character", "charValue", "()C", false);
                m.visitJumpInsn(GOTO, compare);
                m.visitLabel(isInteger);
                m.visitVarInsn(ALOAD, 0);
                m.visitTypeInsn(CHECKCAST, "java/lang/Integer");
                m.visitMethodInsn(INVOKEVIRTUAL, "java/lang/Integer", "intValue", "()I", false);
                m.visitLabel(compare);
                m.visitLdcInsn(number);
                m.visitJumpInsn(IF_ICMPNE, next);
            } else if (label instanceof ConstantDynamic c && c.getBootstrapMethod().getName().equals("primitiveClass")) {
                // Primitive component of a record, such as Circle(double r): the type always matches.
                if (!c.getName().equals(s.target.getDescriptor())) throw unsupported(self, "a pattern that converts primitive types (it is a preview feature)");
            } else if (label instanceof ConstantDynamic c && enumConstant(c) instanceof String[] constant) {
                m.visitFieldInsn(GETSTATIC, constant[0], constant[1], "L" + constant[0] + ";");
                m.visitVarInsn(ALOAD, 0);
                m.visitJumpInsn(IF_ACMPNE, next);
            } else {
                throw unsupported(self, "a switch label: " + label);
            }
        }

        /** {@code EnumDesc.of(ClassDesc.of("Type"), "CONSTANT")}, exactly as javac writes it. */
        private static String[] enumConstant(ConstantDynamic d) {
            if (d.getBootstrapMethodArgumentCount() == 3 && d.getBootstrapMethodArgument(0) instanceof Handle h && h.getOwner().contains("EnumDesc")
                    && d.getBootstrapMethodArgument(1) instanceof ConstantDynamic type && d.getBootstrapMethodArgument(2) instanceof String name
                    && type.getBootstrapMethodArgument(type.getBootstrapMethodArgumentCount() - 1) instanceof String className) {
                return new String[] {className.replace('.', '/'), name};
            }
            return null;
        }
    }

    // ---- types ----

    /** Finds common supertypes without loading the app's classes. */
    private final class Writer extends ClassWriter {
        Writer() {
            super(COMPUTE_FRAMES);
        }

        @Override
        protected String getCommonSuperClass(String a, String b) {
            if (a.equals(b)) return a;
            Set<String> above = new HashSet<>();
            for (String t = a; t != null; t = superOf(t)) above.add(t);
            for (String t = b; t != null; t = superOf(t)) if (above.contains(t)) return t;
            return OBJECT;
        }
    }

    private final Map<String, String> supers = new HashMap<>();

    /** The superclass; Object for interfaces, as the verifier treats them; null for Object. */
    private String superOf(String type) {
        if (type.equals(OBJECT)) return null;
        return supers.computeIfAbsent(type, t -> {
            if (t.startsWith("java/")) {
                try {
                    Class<?> c = Class.forName(t.replace('/', '.'), false, null);
                    return c.getSuperclass() == null || c.getSuperclass() == Record.class ? OBJECT : Type.getInternalName(c.getSuperclass());
                } catch (ClassNotFoundException e) {
                    return OBJECT;
                }
            }
            try (InputStream in = classes.getResourceAsStream(t + ".class")) {
                if (in == null) return OBJECT;
                ClassReader r = new ClassReader(in);
                return (r.getAccess() & ACC_INTERFACE) != 0 || RECORD.equals(r.getSuperName()) ? OBJECT : r.getSuperName();
            } catch (IOException e) {
                return OBJECT;
            }
        });
    }
}
