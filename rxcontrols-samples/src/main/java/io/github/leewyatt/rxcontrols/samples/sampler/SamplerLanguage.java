package io.github.leewyatt.rxcontrols.samples.sampler;

import java.util.List;
import java.util.Locale;

/** Menu labels stay in their own language so users can always find their way back. */
enum SamplerLanguage {

    ENGLISH(Locale.US, "English", "EN"),
    SIMPLIFIED_CHINESE(Locale.SIMPLIFIED_CHINESE, "简体中文", "简中"),
    TRADITIONAL_CHINESE(Locale.TRADITIONAL_CHINESE, "繁體中文", "繁中"),
    JAPANESE(Locale.JAPAN, "日本語", "JA"),
    KOREAN(Locale.KOREA, "한국어", "KO"),
    GERMAN(Locale.GERMANY, "Deutsch", "DE"),
    SPANISH(Locale.forLanguageTag("es-ES"), "Español", "ES"),
    FRENCH(Locale.FRANCE, "Français", "FR"),
    ITALIAN(Locale.ITALY, "Italiano", "IT"),
    PORTUGUESE(Locale.forLanguageTag("pt-BR"), "Português (Brasil)", "PT"),
    SWEDISH(Locale.forLanguageTag("sv-SE"), "Svenska", "SV");

    static final List<SamplerLanguage> ALL = List.of(values());

    final Locale locale;
    final String label;
    final String caption;

    SamplerLanguage(Locale locale, String label, String caption) {
        this.locale = locale;
        this.label = label;
        this.caption = caption;
    }

    static SamplerLanguage current() {
        return from(Locale.getDefault());
    }

    static SamplerLanguage from(Locale locale) {
        if ("zh".equals(locale.getLanguage())) {
            return switch (locale.getScript()) {
                case "Hant" -> TRADITIONAL_CHINESE;
                case "Hans" -> SIMPLIFIED_CHINESE;
                default -> switch (locale.getCountry()) {
                    case "TW", "HK", "MO" -> TRADITIONAL_CHINESE;
                    default -> SIMPLIFIED_CHINESE;
                };
            };
        }
        for (SamplerLanguage language : ALL) {
            if (language.locale.getLanguage().equals(locale.getLanguage())) {
                return language;
            }
        }
        return ENGLISH;
    }
}
