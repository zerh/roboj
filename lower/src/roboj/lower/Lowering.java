package roboj.lower;

import static java.lang.constant.ConstantDescs.CD_Object;
import static java.lang.constant.ConstantDescs.CD_String;
import static java.lang.constant.ConstantDescs.CD_boolean;
import static java.lang.constant.ConstantDescs.CD_int;

import java.io.InputStream;
import java.lang.classfile.ClassBuilder;
import java.lang.classfile.ClassElement;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassHierarchyResolver;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.CodeElement;
import java.lang.classfile.CodeModel;
import java.lang.classfile.Label;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.Superclass;
import java.lang.classfile.TypeKind;
import java.lang.classfile.ClassFileVersion;
import java.lang.classfile.attribute.PermittedSubclassesAttribute;
import java.lang.classfile.attribute.RecordAttribute;
import java.lang.classfile.instruction.ExceptionCatch;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.NewObjectInstruction;
import java.lang.classfile.instruction.TypeCheckInstruction;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDesc;
import java.lang.constant.DirectMethodHandleDesc;
import java.lang.constant.DynamicCallSiteDesc;
import java.lang.constant.DynamicConstantDesc;
import java.lang.constant.MethodHandleDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import roboj.rt.Backports;

/**
 * Convierte clases de Java 25 a un formato que aceptan D8 (Android) y MobiVM (iOS). Los records
 * pasan a ser clases normales y los switch con patrones, comparaciones directas: nada de esto
 * necesita apoyo del runtime del teléfono. Las lambdas y la concatenación de textos se dejan
 * igual, porque ambos compiladores ya las traducen.
 */
public final class Lowering {
    private static final ClassDesc RECORD = ClassDesc.of("java.lang.Record");
    private static final ClassDesc MATCH = ClassDesc.of("java.lang.MatchException"), OUR_MATCH = ClassDesc.of("roboj.rt.MatchException");
    private static final ClassDesc ENUM = ClassDesc.of("java.lang.Enum"), INTEGER = ClassDesc.of("java.lang.Integer");
    private static final ClassDesc CHARACTER = ClassDesc.of("java.lang.Character"), SB = ClassDesc.of("java.lang.StringBuilder");
    private static final ClassDesc OBJECTS = ClassDesc.of("java.util.Objects");
    private static final MethodTypeDesc SWITCH_TYPE = MethodTypeDesc.of(CD_int, CD_Object, CD_int);

    private final ClassFile classFile;

    /** {@code classes} busca los .class de la app y del framework, para calcular los tipos comunes. */
    public Lowering(ClassLoader classes) {
        ClassHierarchyResolver app = ClassHierarchyResolver.ofResourceParsing((ClassDesc d) -> resource(classes, d));
        classFile = ClassFile.of(
                ClassFile.ClassHierarchyResolverOption.of(app.orElse(ClassHierarchyResolver.defaultResolver()).cached()),
                ClassFile.StackMapsOption.GENERATE_STACK_MAPS);
    }

    private static InputStream resource(ClassLoader loader, ClassDesc d) {
        String s = d.descriptorString();
        return s.startsWith("L") ? loader.getResourceAsStream(s.substring(1, s.length() - 1) + ".class") : null;
    }

    private static final ClassDesc BACKPORTS = ClassDesc.of("roboj.rt.Backports");
    /** De "dueño.nombre(parámetros)" al tipo del reemplazo en {@link roboj.rt.Backports}. */
    private static final Map<String, MethodTypeDesc> REPLACEMENTS = replacements();

    private static Map<String, MethodTypeDesc> replacements() {
        Map<String, MethodTypeDesc> out = new HashMap<>();
        for (Method m : Backports.class.getDeclaredMethods()) {
            Backports.Replaces r = m.getAnnotation(Backports.Replaces.class);
            if (r == null) continue;
            MethodTypeDesc type = MethodType.methodType(m.getReturnType(), m.getParameterTypes()).describeConstable().orElseThrow();
            for (Class<?> owner : r.value()) {
                MethodTypeDesc original = r.isStatic() ? type : type.dropParameterTypes(0, 1);
                out.put(key(owner.describeConstable().orElseThrow(), m.getName(), original, r.isStatic()), type);
            }
        }
        return out;
    }

    private static String key(ClassDesc owner, String name, MethodTypeDesc type, boolean isStatic) {
        String d = type.descriptorString();
        return owner.descriptorString() + (isStatic ? "!" : ".") + name + d.substring(0, d.indexOf(')'));
    }

    /** Una referencia como {@code String::isBlank} también debe apuntar al reemplazo. */
    private static ConstantDesc replaceHandle(ConstantDesc c) {
        if (!(c instanceof DirectMethodHandleDesc h) || h.kind() == DirectMethodHandleDesc.Kind.CONSTRUCTOR) return c;
        boolean isStatic = h.refKind() == java.lang.invoke.MethodHandleInfo.REF_invokeStatic;
        if (!h.lookupDescriptor().startsWith("(")) return c;
        MethodTypeDesc type = REPLACEMENTS.get(key(h.owner(), h.methodName(), MethodTypeDesc.ofDescriptor(h.lookupDescriptor()), isStatic));
        return type == null ? c : MethodHandleDesc.ofMethod(DirectMethodHandleDesc.Kind.STATIC, BACKPORTS, h.methodName(), type);
    }

    private record Helper(String name, List<ConstantDesc> labels, boolean enums, ClassDesc target) {}

    public byte[] lower(byte[] original) {
        ClassModel model = classFile.parse(original);
        ClassDesc self = model.thisClass().asSymbol();
        if (self.equals(BACKPORTS)) return classFile.transformClass(model, (out, e) -> {
            if (e instanceof ClassFileVersion) out.withVersion(ClassFile.JAVA_11_VERSION, 0);
            else out.with(e);
        });
        List<Helper> helpers = new ArrayList<>();
        return classFile.build(self, out -> {
            for (ClassElement e : model) {
                switch (e) {
                    case ClassFileVersion _ -> out.withVersion(ClassFile.JAVA_11_VERSION, 0);
                    case Superclass s -> out.withSuperclass(s.superclassEntry().asSymbol().equals(RECORD) ? CD_Object : s.superclassEntry().asSymbol());
                    case RecordAttribute _, PermittedSubclassesAttribute _ -> {}
                    case MethodModel m -> method(self, m, out, helpers, model.flags().has(java.lang.reflect.AccessFlag.INTERFACE));
                    default -> out.with(e);
                }
            }
            for (Helper h : helpers) helper(self, h, out);
        });
    }

    private void method(ClassDesc self, MethodModel m, ClassBuilder out, List<Helper> helpers, boolean isInterface) {
        out.transformMethod(m, (mb, me) -> {
            if (me instanceof CodeModel code) mb.transformCode(code, (cb, ce) -> code(self, cb, ce, helpers, isInterface));
            else mb.with(me);
        });
    }

    private void code(ClassDesc self, CodeBuilder cb, CodeElement e, List<Helper> helpers, boolean isInterface) {
        switch (e) {
            case InvokeDynamicInstruction indy when owner(indy).equals("ObjectMethods") -> recordMethod(self, cb, indy);
            case InvokeDynamicInstruction indy when owner(indy).equals("SwitchBootstraps") -> {
                Helper h = new Helper("$switch$" + helpers.size(), indy.bootstrapArgs(), indy.bootstrapMethod().methodName().equals("enumSwitch"),
                        indy.typeSymbol().parameterType(0));
                helpers.add(h);
                if (h.target.isPrimitive()) {
                    int start = cb.allocateLocal(TypeKind.INT);
                    ClassDesc boxed = box(h.target);
                    cb.istore(start).invokestatic(boxed, "valueOf", MethodTypeDesc.of(boxed, h.target)).iload(start);
                }
                cb.invokestatic(self, h.name, SWITCH_TYPE, isInterface);
            }
            case InvokeDynamicInstruction indy when owner(indy).equals("LambdaMetafactory") -> {
                ConstantDesc[] args = indy.bootstrapArgs().stream().map(Lowering::replaceHandle).toArray(ConstantDesc[]::new);
                cb.invokedynamic(DynamicCallSiteDesc.of(indy.bootstrapMethod(), indy.name().stringValue(), indy.typeSymbol(), args));
            }
            case InvokeInstruction i when REPLACEMENTS.get(key(i.owner().asSymbol(), i.name().stringValue(), i.typeSymbol(), i.opcode() == Opcode.INVOKESTATIC)) instanceof MethodTypeDesc type -> {
                cb.invokestatic(BACKPORTS, i.name().stringValue(), type);
                ClassDesc returns = i.typeSymbol().returnType();
                if (!returns.isPrimitive() && !returns.equals(type.returnType())) cb.checkcast(returns);
            }
            case InvokeDynamicInstruction indy when !owner(indy).equals("LambdaMetafactory") && !owner(indy).equals("StringConcatFactory") ->
                    throw unsupported(self, "invokedynamic hacia " + indy.bootstrapMethod().owner().displayName());
            case InvokeInstruction i when i.owner().asSymbol().equals(RECORD) && i.name().equalsString("<init>") ->
                    cb.invokespecial(CD_Object, "<init>", MethodTypeDesc.ofDescriptor("()V"));
            case InvokeInstruction i when i.owner().asSymbol().equals(MATCH) ->
                    cb.invoke(i.opcode(), OUR_MATCH, i.name().stringValue(), i.typeSymbol(), false);
            case NewObjectInstruction n when n.className().asSymbol().equals(MATCH) -> cb.new_(OUR_MATCH);
            case TypeCheckInstruction t when t.type().asSymbol().equals(MATCH) -> {
                if (t.opcode() == Opcode.CHECKCAST) cb.checkcast(OUR_MATCH);
                else cb.instanceOf(OUR_MATCH);
            }
            case ExceptionCatch c when c.catchType().isPresent() && c.catchType().get().asSymbol().equals(MATCH) ->
                    cb.exceptionCatch(c.tryStart(), c.tryEnd(), c.handler(), OUR_MATCH);
            default -> cb.with(e);
        }
    }

    private static IllegalArgumentException unsupported(ClassDesc self, String what) {
        return new IllegalArgumentException(self.displayName() + ": " + what + " no está soportado en los teléfonos");
    }

    private static String owner(InvokeDynamicInstruction i) {
        return i.bootstrapMethod().owner().displayName();
    }

    // ---- records ----

    private static void recordMethod(ClassDesc self, CodeBuilder cb, InvokeDynamicInstruction indy) {
        List<ConstantDesc> args = indy.bootstrapArgs();
        List<DirectMethodHandleDesc> fields = new ArrayList<>();
        for (ConstantDesc a : args.subList(2, args.size())) fields.add((DirectMethodHandleDesc) a);
        switch (indy.name().stringValue()) {
            case "toString" -> {
                int me = cb.allocateLocal(TypeKind.REFERENCE);
                cb.astore(me).new_(SB).dup().invokespecial(SB, "<init>", MethodTypeDesc.ofDescriptor("()V"));
                String prefix = self.displayName().substring(self.displayName().lastIndexOf('$') + 1) + "[";
                for (DirectMethodHandleDesc f : fields) {
                    append(cb, prefix + f.methodName() + "=");
                    prefix = ", ";
                    ClassDesc type = f.invocationType().returnType();
                    cb.aload(me).getfield(self, f.methodName(), type);
                    ClassDesc as = type.isPrimitive() ? (type.descriptorString().matches("[BS]") ? CD_int : type) : CD_Object;
                    cb.invokevirtual(SB, "append", MethodTypeDesc.of(SB, as));
                }
                append(cb, fields.isEmpty() ? prefix + "]" : "]");
                cb.invokevirtual(SB, "toString", MethodTypeDesc.of(CD_String));
            }
            case "hashCode" -> {
                int me = cb.allocateLocal(TypeKind.REFERENCE);
                cb.astore(me).iconst_0();
                for (DirectMethodHandleDesc f : fields) {
                    ClassDesc type = f.invocationType().returnType();
                    cb.bipush(31).imul().aload(me).getfield(self, f.methodName(), type);
                    if (type.isPrimitive()) cb.invokestatic(box(type), "hashCode", MethodTypeDesc.of(CD_int, type));
                    else cb.invokestatic(OBJECTS, "hashCode", MethodTypeDesc.of(CD_int, CD_Object));
                    cb.iadd();
                }
            }
            case "equals" -> {
                int other = cb.allocateLocal(TypeKind.REFERENCE), me = cb.allocateLocal(TypeKind.REFERENCE);
                Label no = cb.newLabel(), end = cb.newLabel();
                cb.astore(other).astore(me).aload(other).instanceOf(self).ifeq(no);
                for (DirectMethodHandleDesc f : fields) {
                    ClassDesc type = f.invocationType().returnType();
                    cb.aload(me).getfield(self, f.methodName(), type).aload(other).checkcast(self).getfield(self, f.methodName(), type);
                    switch (type.descriptorString()) {
                        case "J" -> cb.lcmp().ifne(no);
                        case "F", "D" -> cb.invokestatic(box(type), "compare", MethodTypeDesc.of(CD_int, type, type)).ifne(no);
                        case "I", "S", "B", "C", "Z" -> cb.if_icmpne(no);
                        default -> cb.invokestatic(OBJECTS, "equals", MethodTypeDesc.of(CD_boolean, CD_Object, CD_Object)).ifeq(no);
                    }
                }
                cb.iconst_1().goto_(end).labelBinding(no).iconst_0().labelBinding(end);
            }
            default -> throw new IllegalStateException(indy.name().stringValue());
        }
    }

    private static void append(CodeBuilder cb, String s) {
        cb.loadConstant(s).invokevirtual(SB, "append", MethodTypeDesc.of(SB, CD_String));
    }

    private static ClassDesc box(ClassDesc primitive) {
        return ClassDesc.of("java.lang." + switch (primitive.descriptorString()) {
            case "I" -> "Integer";
            case "J" -> "Long";
            case "Z" -> "Boolean";
            case "B" -> "Byte";
            case "S" -> "Short";
            case "C" -> "Character";
            case "F" -> "Float";
            default -> "Double";
        });
    }

    // ---- switch ----

    /** Genera el método que decide qué rama toca, empezando desde el índice dado. */
    private static void helper(ClassDesc self, Helper h, ClassBuilder out) {
        int flags = ClassFile.ACC_STATIC | ClassFile.ACC_SYNTHETIC | ClassFile.ACC_PRIVATE;
        out.withMethodBody(h.name, SWITCH_TYPE, flags, cb -> {
            Label notNull = cb.newLabel();
            cb.aload(0).ifnonnull(notNull).iconst_m1().ireturn().labelBinding(notNull);
            for (int i = 0; i < h.labels.size(); i++) {
                Label next = cb.newLabel();
                cb.iload(1).loadConstant(i).if_icmpgt(next);
                match(self, h, h.labels.get(i), cb, next);
                cb.loadConstant(i).ireturn().labelBinding(next);
            }
            cb.loadConstant(h.labels.size()).ireturn();
        });
    }

    private static void match(ClassDesc self, Helper h, ConstantDesc label, CodeBuilder cb, Label next) {
        switch (label) {
            case ClassDesc type when type.isPrimitive() -> throw unsupported(self, "un patrón con tipo primitivo (es una función en vista previa)");
            case ClassDesc type -> cb.aload(0).instanceOf(type).ifeq(next);
            case String name when h.enums ->
                    cb.aload(0).checkcast(ENUM).invokevirtual(ENUM, "name", MethodTypeDesc.of(CD_String)).loadConstant(name)
                            .invokevirtual(CD_String, "equals", MethodTypeDesc.of(CD_boolean, CD_Object)).ifeq(next);
            case String text -> cb.loadConstant(text).aload(0).invokevirtual(CD_String, "equals", MethodTypeDesc.of(CD_boolean, CD_Object)).ifeq(next);
            case Integer number -> {
                Label isInteger = cb.newLabel(), compare = cb.newLabel();
                cb.aload(0).instanceOf(INTEGER).ifne(isInteger).aload(0).instanceOf(CHARACTER).ifeq(next)
                        .aload(0).checkcast(CHARACTER).invokevirtual(CHARACTER, "charValue", MethodTypeDesc.ofDescriptor("()C")).goto_(compare)
                        .labelBinding(isInteger).aload(0).checkcast(INTEGER).invokevirtual(INTEGER, "intValue", MethodTypeDesc.of(CD_int))
                        .labelBinding(compare).loadConstant(number).if_icmpne(next);
            }
            // Componente primitivo de un record, como Circle(double r): el tipo ya coincide siempre.
            case DynamicConstantDesc<?> constant when constant.bootstrapMethod().methodName().equals("primitiveClass") -> {
                if (!constant.constantName().equals(h.target.descriptorString())) throw unsupported(self, "un patrón que convierte tipos primitivos (es una función en vista previa)");
            }
            case DynamicConstantDesc<?> constant -> {
                String[] parts = enumConstant(constant);
                if (parts == null) throw unsupported(self, "una etiqueta de switch: " + constant);
                ClassDesc type = ClassDesc.of(parts[0]);
                cb.getstatic(type, parts[1], type).aload(0).if_acmpne(next);
            }
            default -> throw unsupported(self, "una etiqueta de switch: " + label);
        }
    }

    /** {@code EnumDesc.of(ClassDesc.of("Tipo"), "CONSTANTE")}, tal como lo escribe javac. */
    private static String[] enumConstant(DynamicConstantDesc<?> d) {
        List<ConstantDesc> args = d.bootstrapArgsList();
        if (args.size() == 3 && args.get(0) instanceof DirectMethodHandleDesc m && m.owner().displayName().contains("EnumDesc")
                && args.get(1) instanceof DynamicConstantDesc<?> type && args.get(2) instanceof String name) {
            List<ConstantDesc> inner = type.bootstrapArgsList();
            if (inner.getLast() instanceof String className) return new String[] {className, name};
        }
        return null;
    }
}
