package roboj.platform;

import java.util.Locale;

/** RoboJ's own texts, in Spanish or English depending on the phone. */
public final class Words {
    private Words() {}

    public static String say(String spanish, String english) {
        return Locale.getDefault().getLanguage().equals("es") ? spanish : english;
    }
}
