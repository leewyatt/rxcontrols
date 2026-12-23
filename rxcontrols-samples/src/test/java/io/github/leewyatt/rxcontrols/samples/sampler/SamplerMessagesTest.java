package io.github.leewyatt.rxcontrols.samples.sampler;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Checks language selection and translations without the fallback of a parent resource bundle. */
class SamplerMessagesTest {

    private static final Pattern FORMAT = Pattern.compile("%[,0-9.]*[dfs%]");

    @Test
    void chineseLocalesUseSimplifiedChineseAndEverythingElseUsesEnglish() {
        assertEquals(Locale.SIMPLIFIED_CHINESE, Messages.language(Locale.CHINA));
        assertEquals(Locale.SIMPLIFIED_CHINESE, Messages.language(Locale.TAIWAN));
        assertEquals(Locale.SIMPLIFIED_CHINESE, Messages.language(Locale.forLanguageTag("zh-Hant-HK")));
        assertEquals(Locale.US, Messages.language(Locale.UK));
        assertEquals(Locale.US, Messages.language(Locale.JAPAN));
        assertEquals(Locale.US, Messages.language(Locale.ROOT));
    }

    @Test
    void translationsCoverTheSameKeysAndPreserveFormatArguments() throws IOException {
        for (String base : List.of("sampler", "examples", "controls")) {
            Properties english = read(base + ".properties");
            Properties chinese = read(base + "_zh.properties");
            assertEquals(english.stringPropertyNames(), chinese.stringPropertyNames(), base);
            for (String key : english.stringPropertyNames()) {
                String source = english.getProperty(key);
                String translation = chinese.getProperty(key);
                assertFalse(source.isBlank(), key);
                assertFalse(translation.isBlank(), key);
                assertEquals(formats(source), formats(translation), key);
            }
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
