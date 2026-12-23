package roboj.ui;

import java.util.Locale;

/** Textos propios de RoboJ, en español o inglés según el teléfono. */
final class Words {
    private Words() {}

    static String say(String spanish, String english) {
        return Locale.getDefault().getLanguage().equals("es") ? spanish : english;
    }
}
