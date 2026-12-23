package io.github.leewyatt.rxcontrols.samples.sampler;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/** Looks up the sampler's interface and example text in English or simplified Chinese. */
public final class Messages {

    private static final String BASE = Messages.class.getPackageName() + ".sampler";

    private Messages() {
    }

    static Locale language(Locale locale) {
        return Locale.CHINESE.getLanguage().equals(locale.getLanguage()) ? Locale.SIMPLIFIED_CHINESE : Locale.US;
    }

    static boolean isChinese() {
        return language(Locale.getDefault()).equals(Locale.SIMPLIFIED_CHINESE);
    }

    static String in(Locale locale, String key) {
        Locale target = language(locale).equals(Locale.US) ? Locale.ROOT : Locale.CHINESE;
        return ResourceBundle.getBundle(BASE, target).getString(key);
    }

    /**
     * Returns the current translation, substituting arguments only for formatted messages.
     *
     * @param key the resource key
     * @param args the values for the format specifiers, if any
     * @return the translated text
     * @throws MissingResourceException if the key is missing
     */
    public static String msg(String key, Object... args) {
        String text = in(Locale.getDefault(), key);
        return args.length == 0 ? text : text.formatted(args);
    }
}
