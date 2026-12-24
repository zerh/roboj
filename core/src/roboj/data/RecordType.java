package roboj.data;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The components of a record and how to create one. Phones do not know what a record is: there,
 * they are listed by a method that RoboJ adds when it converts the class.
 */
record RecordType<T>(String name, List<String> names, List<Class<?>> types, Constructor<T> constructor) {
    /** Written by {@code roboj.lower.Lowering}. */
    private static final String LISTED = "$record$components";

    static <T> RecordType<T> of(Class<T> type) {
        try {
            List<String> names = names(type);
            List<Class<?>> types = new ArrayList<>();
            for (String n : names) types.add(type.getDeclaredField(n).getType());
            Constructor<T> c = type.getDeclaredConstructor(types.toArray(new Class<?>[0]));
            c.setAccessible(true);
            return new RecordType<>(type.getSimpleName(), names, types, c);
        } catch (ReflectiveOperationException e) {
            throw new DatabaseException(type.getSimpleName() + " is not a record. Use a record, or the type of a single column", e);
        }
    }

    private static List<String> names(Class<?> type) throws ReflectiveOperationException {
        for (Method m : type.getDeclaredMethods()) {
            if (!m.getName().equals(LISTED)) continue;
            m.setAccessible(true);
            String all = (String) m.invoke(null);
            return all.isEmpty() ? List.of() : Arrays.asList(all.split(","));
        }
        // By reflection, because this code also goes to the phones, where the method does not exist.
        Object[] components = (Object[]) Class.class.getMethod("getRecordComponents").invoke(type);
        if (components == null) throw new NoSuchMethodException(LISTED);
        List<String> out = new ArrayList<>();
        for (Object c : components) out.add((String) c.getClass().getMethod("getName").invoke(c));
        return out;
    }

    T create(Object[] values) {
        try {
            return constructor.newInstance(values);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof RuntimeException own) throw own;
            throw new DatabaseException("Could not create " + name, e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new DatabaseException("Could not create " + name, e);
        }
    }
}
