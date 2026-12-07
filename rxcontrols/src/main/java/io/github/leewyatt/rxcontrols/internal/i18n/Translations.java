package io.github.leewyatt.rxcontrols.internal.i18n;

import java.text.MessageFormat;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * Looks up the translated default texts of the controls in {@code controls.properties}
 * and its translations, for the default locale at the time of the call.
 *
 * <p>Every value is a {@link MessageFormat} pattern, also those without arguments, so
 * an apostrophe is always written {@code ''}. A pattern argument that is not passed
 * stays as written: {@code text} returns {@code "Go to {0}"} for that pattern.</p>
 */
public final class Translations {

    private static final String BASE_NAME = "io.github.leewyatt.rxcontrols.internal.i18n.controls";

    private Translations() {
    }

    /**
     * Returns the text for the key in the default locale.
     *
     * @param key the key
     * @return the text
     * @throws MissingResourceException if the key is not in the base file
     */
    public static String text(String key) {
        return format(key);
    }

    /**
     * Returns the text for the key in the default locale, with the arguments filled in.
     *
     * @param key       the key
     * @param arguments the pattern arguments
     * @return the text
     * @throws MissingResourceException if the key is not in the base file
     */
    public static String format(String key, Object... arguments) {
        // Not cached here: ResourceBundle caches each locale, and the default locale may change.
        return MessageFormat.format(ResourceBundle.getBundle(BASE_NAME).getString(key), arguments);
    }
}
