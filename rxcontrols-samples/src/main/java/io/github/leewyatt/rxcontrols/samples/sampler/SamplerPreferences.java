package io.github.leewyatt.rxcontrols.samples.sampler;

import atlantafx.base.theme.PrimerDark;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes.ThemeChoice;

import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.prefs.Preferences;

/** Stores the sampler's explicit appearance choices independently of the display language. */
final class SamplerPreferences {

    private static final Logger LOG = Logger.getLogger(SamplerPreferences.class.getName());
    private static final String LANGUAGE = "language";
    private static final String THEME = "theme";
    private static final String TRANSITION = "transition";

    private final Preferences node;

    SamplerPreferences(Preferences node) {
        this.node = node;
    }

    static SamplerPreferences forUser() {
        try {
            return new SamplerPreferences(Preferences.userNodeForPackage(RXSampler.class));
        } catch (SecurityException | IllegalStateException e) {
            LOG.log(Level.WARNING, "Sampler preferences are unavailable", e);
            return new SamplerPreferences(null);
        }
    }

    SamplerLanguage language() {
        String tag = read(LANGUAGE);
        for (SamplerLanguage language : SamplerLanguage.ALL) {
            if (language.locale.toLanguageTag().equals(tag)) {
                return language;
            }
        }
        return SamplerLanguage.current();
    }

    void saveLanguage(SamplerLanguage language) {
        write(LANGUAGE, language.locale.toLanguageTag());
    }

    ThemeChoice theme() {
        String saved = read(THEME);
        String dark = new PrimerDark().getUserAgentStylesheet();
        ThemeChoice fallback = ShowcaseThemes.getCurrent();
        for (ThemeChoice choice : ShowcaseThemes.all()) {
            if (choice.userAgentStylesheet().equals(saved)) {
                return choice;
            }
            if (choice.userAgentStylesheet().equals(dark)) {
                fallback = choice;
            }
        }
        return fallback;
    }

    void saveTheme(ThemeChoice theme) {
        write(THEME, theme.userAgentStylesheet());
    }

    String transitionKey() {
        return read(TRANSITION);
    }

    void saveTransition(String key) {
        write(TRANSITION, key);
    }

    private String read(String key) {
        try {
            return node == null ? null : node.get(key, null);
        } catch (SecurityException | IllegalStateException e) {
            LOG.log(Level.WARNING, "Could not read sampler preference " + key, e);
            return null;
        }
    }

    private void write(String key, String value) {
        if (node != null) {
            try {
                node.put(key, value);
            } catch (SecurityException | IllegalStateException e) {
                LOG.log(Level.WARNING, "Could not save sampler preference " + key, e);
            }
        }
    }
}
