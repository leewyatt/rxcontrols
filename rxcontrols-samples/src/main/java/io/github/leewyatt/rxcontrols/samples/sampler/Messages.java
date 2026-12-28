package io.github.leewyatt.rxcontrols.samples.sampler;

import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/** Looks up the sampler's interface and example text in the active language. */
public final class Messages {

    private static final String BASE = Messages.class.getPackageName() + ".";
    private static final String SHELL = BASE + "sampler";
    private static final String EXAMPLES = BASE + "examples";
    private static final String CONTROLS = BASE + "controls";

    private Messages() {
    }

    static List<String> translations(String key) {
        return SamplerLanguage.ALL.stream().map(language -> in(language.locale, key)).distinct().toList();
    }

    static String in(Locale locale, String key) {
        return bundle(SHELL, locale).getString(key);
    }

    private static ResourceBundle bundle(String name, Locale locale) {
        SamplerLanguage language = SamplerLanguage.from(locale);
        // English lives in the root bundle. Requesting en_US would let the JVM
        // fall back to the active language first when building search aliases.
        return ResourceBundle.getBundle(name, language == SamplerLanguage.ENGLISH ? Locale.ROOT : language.locale);
    }

    /**
     * Formats a count with the singular or plural wording of the active language.
     *
     * @param key the base key for the two forms
     * @param value the non-negative count
     * @return the number and localized unit
     * @throws MissingResourceException if the selected form is missing
     */
    public static String count(String key, long value) {
        boolean singular = value == 1 || value == 0 && switch (SamplerLanguage.current()) {
            case FRENCH, PORTUGUESE -> true;
            default -> false;
        };
        return ui(key + (singular ? ".one" : ".other")).formatted(value);
    }

    /**
     * Looks up the text displayed inside an embedded example.
     *
     * @param key the resource key
     * @return the translated text
     * @throws MissingResourceException if the key is missing
     */
    public static String ui(String key) {
        return bundle(CONTROLS, Locale.getDefault()).getString(key);
    }

    /**
     * Looks up the description, the short phrase or the card captions of an example.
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
