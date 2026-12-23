package io.github.leewyatt.rxcontrols.samples.sampler;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks language selection and translations without the fallback of a parent resource bundle. */
class SamplerMessagesTest {

    private static final Pattern FORMAT = Pattern.compile("%[-+,0-9.]*[dfs%]");

    @Test
    void systemLanguageUsesTheClosestSupportedVariant() {
        for (SamplerLanguage language : SamplerLanguage.ALL) {
            assertEquals(language, SamplerLanguage.from(language.locale));
        }
        assertEquals(SamplerLanguage.SIMPLIFIED_CHINESE, SamplerLanguage.from(Locale.CHINESE));
        assertEquals(SamplerLanguage.SIMPLIFIED_CHINESE, SamplerLanguage.from(Locale.forLanguageTag("zh-Hans-HK")));
        assertEquals(SamplerLanguage.TRADITIONAL_CHINESE, SamplerLanguage.from(Locale.forLanguageTag("zh-Hant")));
        assertEquals(SamplerLanguage.TRADITIONAL_CHINESE, SamplerLanguage.from(Locale.forLanguageTag("zh-HK")));
        assertEquals(SamplerLanguage.TRADITIONAL_CHINESE, SamplerLanguage.from(Locale.forLanguageTag("zh-MO")));
        assertEquals(SamplerLanguage.PORTUGUESE, SamplerLanguage.from(Locale.forLanguageTag("pt-PT")));
        assertEquals(SamplerLanguage.FRENCH, SamplerLanguage.from(Locale.CANADA_FRENCH));
        assertEquals(SamplerLanguage.ENGLISH, SamplerLanguage.from(Locale.UK));
        assertEquals(SamplerLanguage.ENGLISH, SamplerLanguage.from(Locale.ROOT));
        assertEquals(SamplerLanguage.ENGLISH, SamplerLanguage.from(Locale.forLanguageTag("nl-NL")));
    }

    @Test
    void changingLanguageSelectsTheRightUnitsAndKeepsEnglishSearchAliases() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            assertEquals("1 Tag", Messages.count("common.day", 1));
            assertEquals("2 Tage", Messages.count("common.day", 2));
            assertEquals("Overview", Messages.in(Locale.US, "page.overview"));
            Locale.setDefault(Locale.FRANCE);
            assertEquals("0 jour", Messages.count("common.day", 0));
            assertEquals("il y a 1 h", Messages.ui("RXTimelineView.ago").formatted(Messages.ui("common.1H")));
            Locale.setDefault(Locale.SIMPLIFIED_CHINESE);
            assertEquals("1 小时前", Messages.ui("RXTimelineView.ago").formatted(Messages.ui("common.1H")));
            Locale.setDefault(Locale.JAPAN);
            assertEquals("2日", Messages.count("common.day", 2));
            assertEquals("2025年4月～2026年3月", Messages.ui("RXYear.fiscalPeriod").formatted(2025, 2026));
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void eachWeekdayHasADistinctCaptionInBothExamples() {
        List<String> weekdays = List.of("mon", "tue", "wed", "thu", "fri", "sat", "sun");
        Locale original = Locale.getDefault();
        try {
            for (SamplerLanguage language : SamplerLanguage.ALL) {
                Locale.setDefault(language.locale);
                for (String prefix : List.of("common.", "RXDigit.")) {
                    long captions = weekdays.stream().map(day -> Messages.ui(prefix + day)).distinct().count();
                    assertEquals(weekdays.size(), captions, language.label + " / " + prefix);
                }
            }
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void localizedWeekPatternsRoundTrip() {
        Locale original = Locale.getDefault();
        try {
            LocalDate date = LocalDate.of(2024, 2, 29);
            for (SamplerLanguage language : SamplerLanguage.ALL) {
                Locale.setDefault(language.locale);
                DateTimeFormatter week = DateTimeFormatter.ofPattern(Messages.ui("RXWeek.weekPattern"), Locale.ENGLISH);
                assertEquals(date, LocalDate.parse(week.format(date), week), language.label);
            }
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void translatedTextStillMatchesTheHighlightExamples() {
        Pattern date = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
        Pattern price = Pattern.compile("\\$[\\d,]+\\.\\d{2}");
        Locale original = Locale.getDefault();
        try {
            for (SamplerLanguage language : SamplerLanguage.ALL) {
                Locale.setDefault(language.locale);
                String invoice = Messages.ui("RXHighlightTextView.invoiceSentOn20260314");
                assertEquals(3, date.matcher(invoice).results().count(), language.label);
                assertEquals(3, price.matcher(invoice).results().count(), language.label);
                String notes = Messages.ui("RXHighlightTextView.thisReleaseMakesTheListView").toLowerCase(Locale.ROOT);
                String query = Messages.ui("RXHighlightTextView.viewRows").toLowerCase(Locale.ROOT);
                for (String word : query.split("\\s+")) {
                    assertTrue(notes.contains(word), language.label + " / " + word);
                }
            }
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    void translationsCoverTheSameKeysAndPreserveFormatArguments() throws IOException {
        Locale original = Locale.getDefault();
        try {
            for (SamplerLanguage language : SamplerLanguage.ALL) {
                Locale.setDefault(language.locale);
                String suffix = switch (language) {
                    case ENGLISH -> "";
                    case PORTUGUESE, TRADITIONAL_CHINESE -> "_" + language.locale;
                    default -> "_" + language.locale.getLanguage();
                };
                verify("sampler", suffix, Messages::msg);
                verify("examples", suffix, Messages::example);
                verify("controls", suffix, Messages::ui);
            }
        } finally {
            Locale.setDefault(original);
        }
    }

    private static void verify(String base, String suffix, Function<String, String> lookup) throws IOException {
        Properties english = read(base + ".properties");
        String name = base + suffix + ".properties";
        Properties localized = read(name);
        assertEquals(english.stringPropertyNames(), localized.stringPropertyNames(), name);
        for (String key : english.stringPropertyNames()) {
            String translation = localized.getProperty(key);
            String location = name + " / " + key;
            assertFalse(translation.isBlank(), location);
            assertFalse(translation.contains("\uFFFD"), location);
            assertEquals(formats(english.getProperty(key)), formats(translation), location);
            assertEquals(translation, lookup.apply(key), location);
        }
    }

    private static List<String> formats(String text) {
        return FORMAT.matcher(text).results().map(MatchResult::group).toList();
    }

    private static Properties read(String name) throws IOException {
        Properties properties = new Properties();
        try (InputStream input = Messages.class.getResourceAsStream(name)) {
            assertNotNull(input, name);
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
