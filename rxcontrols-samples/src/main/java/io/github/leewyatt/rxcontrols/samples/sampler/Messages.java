package io.github.leewyatt.rxcontrols.samples.sampler;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/** Looks up the sampler's interface and example text in English or simplified Chinese. */
public final class Messages {

    private static final String BASE = Messages.class.getPackageName() + ".";
    private static final String SHELL = BASE + "sampler";
    private static final String EXAMPLES = BASE + "examples";

    private static final ResourceBundle ENGLISH = bundle(BASE + "controls", Locale.US);
    private static final ResourceBundle CHINESE = bundle(BASE + "controls", Locale.CHINESE);

    private Messages() {
    }

    static Locale language(Locale locale) {
        return Locale.CHINESE.getLanguage().equals(locale.getLanguage()) ? Locale.SIMPLIFIED_CHINESE : Locale.US;
    }

    /**
     * Checks the language used for the sampler's unit and plural forms.
     *
     * @return whether the sampler uses Chinese
     */
    public static boolean isChinese() {
        return language(Locale.getDefault()).equals(Locale.SIMPLIFIED_CHINESE);
    }

    static String otherLanguage(Locale locale, String key) {
        return in(language(locale).equals(Locale.US) ? Locale.SIMPLIFIED_CHINESE : Locale.US, key);
    }

    static String in(Locale locale, String key) {
        return bundle(SHELL, locale).getString(key);
    }

    private static ResourceBundle bundle(String name, Locale locale) {
        Locale target = language(locale).equals(Locale.US) ? Locale.ROOT : Locale.CHINESE;
        return ResourceBundle.getBundle(name, target);
    }

    /**
     * Looks up the text displayed inside an embedded example.
     *
     * @param key the resource key
     * @return the translated text
     * @throws MissingResourceException if the key is missing
     */
    public static String ui(String key) {
        return (isChinese() ? CHINESE : ENGLISH).getString(key);
    }

    /**
     * Looks up the description, usage notes or card captions of an example.
     *
     * @param key the resource key
     * @return the translated text
     * @throws MissingResourceException if the key is missing
     */
    public static String example(String key) {
        return bundle(EXAMPLES, Locale.getDefault()).getString(key);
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
