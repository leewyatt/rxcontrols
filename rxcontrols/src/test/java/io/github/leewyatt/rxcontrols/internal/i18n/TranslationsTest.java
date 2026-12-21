package io.github.leewyatt.rxcontrols.internal.i18n;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks the translation files of {@link Translations}: each of JavaFX's ten languages has
 * exactly the keys of the English base file, every value is a valid MessageFormat pattern
 * with the base file's placeholders and no lone apostrophe, the files are UTF-8, the keys
 * match the ones the sources use, and the default locale picks the matching file.
 */
public class TranslationsTest {

    private static final List<String> SUFFIXES = List.of(
            "", "_de", "_es", "_fr", "_it", "_ja", "_ko", "_pt_BR", "_sv", "_zh_CN", "_zh_TW");

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)");
    private static final Pattern LONE_APOSTROPHE = Pattern.compile("(?<!')'(?!')");
    private static final Path MAIN_SOURCES = Path.of("src", "main", "java");
    private static final Pattern LOOKUP = Pattern.compile("Translations\\.(?:text|format)\\(\\s*\"([^\"]+)\"");
    private static final Pattern KEY_LITERAL = Pattern.compile("\"(RX[A-Za-z]+\\.[a-z][A-Za-z]*)\"");

    @Test
    public void everyFileIsUtf8() throws IOException {
        for (String suffix : SUFFIXES) {
            byte[] bytes = bytesOf(suffix);
            assertDoesNotThrow(() -> strictUtf8(bytes), fileName(suffix));
        }
    }

    @Test
    public void everyTranslationHasExactlyTheBaseKeys() throws IOException {
        Properties base = load("");
        for (String suffix : SUFFIXES) {
            assertEquals(base.stringPropertyNames(), load(suffix).stringPropertyNames(), fileName(suffix));
        }
    }

    @Test
    public void everyValueIsAPatternWithTheBasePlaceholders() throws IOException {
        Properties base = load("");
        for (String suffix : SUFFIXES) {
            Properties file = load(suffix);
            for (String key : file.stringPropertyNames()) {
                String value = file.getProperty(key);
                String where = fileName(suffix) + " " + key;
                assertDoesNotThrow(() -> new MessageFormat(value), where);
                assertFalse(LONE_APOSTROPHE.matcher(value).find(), where + ": write '' for an apostrophe");
                assertEquals(placeholders(base.getProperty(key)), placeholders(value), where);
            }
        }
    }

    @Test
    public void everyKeyTheSourcesLookUpExistsAndEveryKeyIsUsed() throws IOException {
        Set<String> baseKeys = load("").stringPropertyNames();
        Set<String> lookedUp = new TreeSet<>();
        Set<String> literals = new TreeSet<>();
        try (Stream<Path> files = Files.walk(MAIN_SOURCES)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).collect(Collectors.toList())) {
                String source = Files.readString(file);
                collect(LOOKUP, source, lookedUp);
                collect(KEY_LITERAL, source, literals);
            }
        }
        assertFalse(lookedUp.isEmpty(), "no lookups found under " + MAIN_SOURCES.toAbsolutePath());
        for (String key : lookedUp) {
            assertTrue(baseKeys.contains(key), key + " is looked up but missing from controls.properties");
        }
        for (String key : baseKeys) {
            assertTrue(literals.contains(key), key + " is in controls.properties but no source uses it");
        }
    }

    @Test
    public void defaultLocalePicksTheMatchingFile() throws IOException {
        Map<Locale, String> locales = new LinkedHashMap<>();
        locales.put(Locale.US, "");
        locales.put(Locale.GERMANY, "_de");
        locales.put(Locale.forLanguageTag("es-ES"), "_es");
        locales.put(Locale.FRANCE, "_fr");
        locales.put(Locale.ITALY, "_it");
        locales.put(Locale.JAPAN, "_ja");
        locales.put(Locale.KOREA, "_ko");
        locales.put(Locale.forLanguageTag("pt-BR"), "_pt_BR");
        locales.put(Locale.forLanguageTag("sv-SE"), "_sv");
        locales.put(Locale.SIMPLIFIED_CHINESE, "_zh_CN");
        locales.put(Locale.TRADITIONAL_CHINESE, "_zh_TW");
        Locale original = Locale.getDefault();
        try {
            for (Map.Entry<Locale, String> entry : locales.entrySet()) {
                Locale.setDefault(entry.getKey());
                Properties file = load(entry.getValue());
                for (String key : List.of("RXDatePicker.todayButton", "RXStatePane.errorTitle")) {
                    String expected = MessageFormat.format(file.getProperty(key), new Object[0]);
                    assertEquals(expected, Translations.text(key), entry.getKey() + " " + key);
                }
            }
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    public void localesWithoutAFileUseEnglish() {
        Locale original = Locale.getDefault();
        try {
            for (Locale locale : List.of(Locale.forLanguageTag("ru-RU"), Locale.forLanguageTag("zh-HK"),
                    Locale.forLanguageTag("zh-Hans-JP"), Locale.CHINESE)) {
                Locale.setDefault(locale);
                assertEquals("Today", Translations.text("RXDatePicker.todayButton"), locale.toString());
            }
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    public void textUnescapesApostrophesAndKeepsMissingArguments() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.FRANCE);
            assertEquals("Aujourd'hui", Translations.text("RXDatePicker.todayButton"));
            assertEquals("Aller à la page {0}", Translations.text("RXPagination.pageJumper"));
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    public void englishTotalHasPluralFormsAndGrouping() {
        assertEquals("Total 0 items", Translations.format("RXPagination.total", 0L));
        assertEquals("Total 1 item", Translations.format("RXPagination.total", 1L));
        assertEquals("Total 1,234 items", Translations.format("RXPagination.total", 1234L));
    }

    @Test
    public void argumentsAreInsertedVerbatim() {
        assertEquals("Remove it's {x}", Translations.format("RXChip.removeButton", "it's {x}"));
    }

    // ==================== Helpers ====================

    private static String fileName(String suffix) {
        return "controls" + suffix + ".properties";
    }

    private static byte[] bytesOf(String suffix) throws IOException {
        try (InputStream in = Translations.class.getResourceAsStream(fileName(suffix))) {
            assertNotNull(in, fileName(suffix));
            return in.readAllBytes();
        }
    }

    private static String strictUtf8(byte[] bytes) throws CharacterCodingException {
        return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString();
    }

    private static Properties load(String suffix) throws IOException {
        Properties properties = new Properties();
        properties.load(new StringReader(strictUtf8(bytesOf(suffix))));
        return properties;
    }

    private static void collect(Pattern pattern, String source, Set<String> into) {
        Matcher matcher = pattern.matcher(source);
        while (matcher.find()) {
            into.add(matcher.group(1));
        }
    }

    private static Set<String> placeholders(String value) {
        Set<String> found = new TreeSet<>();
        Matcher matcher = PLACEHOLDER.matcher(value);
        while (matcher.find()) {
            found.add(matcher.group(1));
        }
        return found;
    }
}
