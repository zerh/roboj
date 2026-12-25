package roboj.desktop;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import roboj.signal.ListSignal;
import roboj.signal.Signal;

/**
 * Moves state from the old version of a class to the newly compiled one: signals and simple fields
 * with the same name. The app's records are rebuilt with the new class.
 */
final class StateTransfer {
    private StateTransfer() {}

    @SuppressWarnings("serial")
    private static final class Incompatible extends Exception {}

    static void copy(Object from, Object to) {
        for (Class<?> c = to.getClass(); c != null && c.getClassLoader() == to.getClass().getClassLoader(); c = c.getSuperclass()) {
            Class<?> old = find(from.getClass(), c.getName());
            if (old != null) fields(old, c, from, to);
        }
    }

    static void copyStatics(Class<?> from, Class<?> to) {
        fields(from, to, null, null);
    }

    private static Class<?> find(Class<?> start, String name) {
        for (Class<?> c = start; c != null; c = c.getSuperclass()) if (c.getName().equals(name)) return c;
        return null;
    }

    private static void fields(Class<?> oldClass, Class<?> newClass, Object from, Object to) {
        for (Field target : newClass.getDeclaredFields()) {
            if (Modifier.isStatic(target.getModifiers()) != (to == null) || target.isSynthetic()) continue;
            try {
                Field source = oldClass.getDeclaredField(target.getName());
                if (!source.getType().getName().equals(target.getType().getName())) continue;
                if (Modifier.isStatic(source.getModifiers()) != (from == null)) continue;
                source.setAccessible(true);
                target.setAccessible(true);
                transfer(source, target, from, to, newClass.getClassLoader());
            } catch (ReflectiveOperationException | Incompatible | RuntimeException e) {
                // That field changed shape: start from its initial value.
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void transfer(Field source, Field target, Object from, Object to, ClassLoader loader)
            throws ReflectiveOperationException, Incompatible {
        Object old = source.get(from);
        if (old instanceof Signal<?> s && target.get(to) instanceof Signal fresh) {
            Object value = convert(s.peek(), loader);
            if (fresh.peek() == null || value == null || fresh.peek().getClass() == value.getClass() || !isSimple(value)) fresh.set(value);
        } else if (old instanceof ListSignal<?> s && target.get(to) instanceof ListSignal fresh) {
            fresh.set((List) convert(s.peek(), loader));
        } else if (!Modifier.isFinal(target.getModifiers()) && isSimple(old)) {
            target.set(to, old);
        }
    }

    private static boolean isSimple(Object v) {
        return v instanceof String || v instanceof Number || v instanceof Boolean || v instanceof Character;
    }

    private static Object convert(Object v, ClassLoader loader) throws ReflectiveOperationException, Incompatible {
        if (v == null) return null;
        if (v instanceof List<?> list) {
            List<Object> out = new ArrayList<>();
            for (Object o : list) out.add(convert(o, loader));
            return out;
        }
        Class<?> type = v.getClass();
        if (type.getClassLoader() == null || type.getClassLoader() == StateTransfer.class.getClassLoader()) return v;
        Class<?> fresh = Class.forName(type.getName(), true, loader);
        if (fresh == type) return v; // From a library.
        if (v instanceof Enum<?> e) {
            for (Object constant : fresh.getEnumConstants()) if (((Enum<?>) constant).name().equals(e.name())) return constant;
        }
        if (type.isRecord() && fresh.isRecord()) {
            RecordComponent[] a = type.getRecordComponents(), b = fresh.getRecordComponents();
            if (a.length != b.length) throw new Incompatible();
            Object[] args = new Object[a.length];
            Class<?>[] types = new Class<?>[a.length];
            for (int i = 0; i < a.length; i++) {
                if (!a[i].getName().equals(b[i].getName()) || !a[i].getType().getName().equals(b[i].getType().getName())) throw new Incompatible();
                a[i].getAccessor().setAccessible(true);
                args[i] = convert(a[i].getAccessor().invoke(v), loader);
                types[i] = b[i].getType();
            }
            Constructor<?> make = fresh.getDeclaredConstructor(types);
            make.setAccessible(true);
            return make.newInstance(args);
        }
        throw new Incompatible();
    }
}
