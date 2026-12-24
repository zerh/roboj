package roboj.ui;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import roboj.platform.Disk;
import roboj.platform.Services;
import roboj.platform.Words;
import roboj.signal.Signal;

/**
 * The language of the app: that of the phone, until someone chooses another one. Whatever is written
 * with a lambda changes at once, and so do dates and RoboJ's own texts.
 *
 * <pre>
 * new Text(() -> Language.is("es") ? "Tu carrito" : "Your cart")
 * new Text(() -> Language.say("cart.title"))   // from res/texts.properties
 * new Button("Español", () -> Language.set("es"))
 * </pre>
 */
public final class Language {
    private Language() {}

    private static final String SAVED = "roboj/language";
    /** That of the phone, and the last one that RoboJ put in its place. */
    private static Locale phone = Locale.getDefault(), ours;
    private static final Signal<String> current = Signal.signal(phone.toLanguageTag());
    private static final Map<String, Properties> files = new HashMap<>();
    private static final Set<String> missing = new HashSet<>();

    // ---- choosing ----

    /** Changes it now, and remembers it: {@code es}, or with the country, {@code pt-BR}. */
    public static void set(String language) {
        Locale chosen = locale(language);
        disk().write(SAVED, chosen.toLanguageTag().getBytes(StandardCharsets.UTF_8));
        use(chosen);
    }

    /** That of the phone again, which is how every app starts. */
    public static void followPhone() {
        disk().delete(SAVED);
        use(null);
    }

    /** Such as {@code es} or {@code pt-BR}. It is read like a signal. */
    public static String current() {
        return current.get();
    }

    /** {@code is("es")} is true with the Spanish of any country. It is read like a signal. */
    public static boolean is(String language) {
        String now = current.get().toLowerCase(Locale.ROOT), asked = language.toLowerCase(Locale.ROOT);
        return now.equals(asked) || now.startsWith(asked + "-");
    }

    private static Locale locale(String language) {
        Locale l = Locale.forLanguageTag(language);
        if (l.getLanguage().isEmpty()) throw new IllegalArgumentException("\"" + language + "\" is not a language. Write it as es, en or pt-BR");
        // Whoever reads in another language still lives in the same place: the hours and the numbers are those of the country.
        if (!l.getCountry().isEmpty() || !l.getScript().isEmpty()) return l;
        return new Locale.Builder().setLanguage(l.getLanguage()).setRegion(phone.getCountry().length() == 2 ? phone.getCountry() : "").build();
    }

    private static void use(Locale chosen) {
        ours = chosen;
        Locale.setDefault(chosen == null ? phone : chosen);
        current.set(Locale.getDefault().toLanguageTag());
        if (UI.current() != null) UI.current().invalidateStyle();
    }

    /** Android puts the phone's language back when the screen turns or gets dark. */
    static void keep() {
        if (ours != null && !Locale.getDefault().equals(ours)) Locale.setDefault(ours);
    }

    private static Disk disk() {
        return Services.platform().disk();
    }

    /** The app starts: with the phone's language, or with the one that was chosen the last time. */
    static void start() {
        files.clear();
        missing.clear();
        // If nobody touched it, what there is now is ours; otherwise the phone has changed.
        if (!Locale.getDefault().equals(ours)) phone = Locale.getDefault();
        byte[] saved = disk().read(SAVED);
        use(saved == null ? null : Locale.forLanguageTag(new String(saved, StandardCharsets.UTF_8)));
    }

    // ---- texts ----

    /**
     * A text of {@code res/texts.properties}, or of {@code texts.es.properties} in Spanish. In it,
     * {@code {0}}, {@code {1}}... are the values that come after the name. What is not translated is
     * taken from the first file.
     */
    public static String say(String name, Object... values) {
        String text = find(name);
        for (int i = 0; i < values.length; i++) text = text.replace("{" + i + "}", String.valueOf(values[i]));
        return text;
    }

    private static String find(String name) {
        String tag = current.get();
        for (; !tag.isEmpty(); tag = tag.contains("-") ? tag.substring(0, tag.lastIndexOf('-')) : "") {
            String text = file("texts." + tag + ".properties").getProperty(name);
            if (text != null) return text;
        }
        String text = file("texts.properties").getProperty(name);
        if (text != null) return text;
        if (missing.add(name)) System.err.println("RoboJ: \"" + name + "\" is not in res/texts.properties");
        return name;
    }

    private static Properties file(String name) {
        return files.computeIfAbsent(name, n -> {
            Properties p = new Properties();
            byte[] data = Services.platform().resources().read(n);
            if (data == null) return p;
            try {
                p.load(new StringReader(new String(data, StandardCharsets.UTF_8)));
            } catch (IOException | IllegalArgumentException e) {
                System.err.println("RoboJ: could not read res/" + n + ": " + e.getMessage());
            }
            return p;
        });
    }

    /** One of RoboJ's own texts, which follows the language. */
    static String own(String spanish, String english) {
        current.get();
        return Words.say(spanish, english);
    }
}
