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
    void startupKeepsRegionalFormatsOnlyForTheSameLanguageAndScript() {
        try (SamplerLocale ignored = new SamplerLocale()) {
            checkStartup(Locale.US, Locale.UK, Locale.UK);
            checkStartup(Locale.US, Locale.CHINA, Locale.US);
            checkStartup(Locale.US, Locale.forLanguageTag("nl-NL"), Locale.US);
            checkStartup(Locale.CHINA, Locale.forLanguageTag("zh-HK"), Locale.CHINA);
            checkStartup(Locale.TAIWAN, Locale.forLanguageTag("zh-HK"), Locale.forLanguageTag("zh-HK"));
            checkStartup(Locale.FRANCE, Locale.CANADA_FRENCH, Locale.CANADA_FRENCH);
        }
    }

    @Test
    void savedLanguageOverridesTheSystemButKeepsCompatibleRegionalFormats() {
        try (SamplerLocale ignored = new SamplerLocale()) {
            SamplerPreferenceStore store = new SamplerPreferenceStore();
            for (SamplerLanguage language : SamplerLanguage.ALL) {
                Locale.setDefault(Locale.FRANCE);
                new SamplerPreferences(store).saveLanguage(language);
                new RXSampler(new SamplerPreferences(store)).init();
                assertEquals(language.locale, Locale.getDefault());
            }
            store.put("language", "zh-TW");
            Locale.setDefault(Locale.US);
            Locale hongKong = Locale.forLanguageTag("zh-HK");
            Locale.setDefault(Locale.Category.FORMAT, hongKong);
            new RXSampler(new SamplerPreferences(store)).init();
            assertEquals(hongKong, Locale.getDefault(Locale.Category.FORMAT));

            store.put("language", "unknown");
            Locale.setDefault(Locale.JAPAN);
            new RXSampler(new SamplerPreferences(store)).init();
            assertEquals(Locale.JAPAN, Locale.getDefault());
        }
    }

    private static void checkStartup(Locale language, Locale format, Locale expected) {
        Locale.setDefault(language);
        Locale.setDefault(Locale.Category.FORMAT, format);
        new RXSampler(new SamplerPreferences(new SamplerPreferenceStore())).init();
        assertEquals(language, Locale.getDefault());
        assertEquals(expected, Locale.getDefault(Locale.Category.FORMAT), language + " / " + format);
    }

    @Test
    void translatedExamplesKeepDistinctOptionsAndSearchableHints() {
        try (SamplerLocale ignored = new SamplerLocale()) {
            for (SamplerLanguage language : SamplerLanguage.ALL) {
                Locale.setDefault(language.locale);
                assertEquals(3, List.of("morning", "afternoon", "evening").stream()
                        .map(key -> Messages.ui("RXChipSet." + key)).distinct().count(), language.label);
                checkHint("RXCommandPalette.mailClient", "urgent", Messages.ui("RXCommandPalette.flagMessage"),
                        Messages.ui("common.moveToFolder"));
                checkHint("RXCommandPalette.switchProject", "wr");
                String menu = Messages.example("RXSidebar.searchTheMenu.hint").toLowerCase(Locale.ROOT);
                assertTrue(menu.contains(Messages.ui("RXSidebar.invoice").toLowerCase(Locale.ROOT)), language.label);
                String actions = Messages.ui("RXSidebar.clickNewNoteOrImport");
                assertTrue(actions.contains(Messages.ui("common.newNote")), language.label);
                assertTrue(actions.contains(Messages.ui("RXSidebar.import")), language.label);
                assertTrue(Messages.ui("RXSearchField.searchSampleFilesEGCheck").contains("check"), language.label);
                assertTrue(Messages.ui("RXFilterField.filterEGJava").contains("java"), language.label);
            }
        }
    }

    @Test
    void translatedInstructionsPreserveTheControlsAndApiNamesTheyReferTo() {
        try (SamplerLocale ignored = new SamplerLocale()) {
            for (SamplerLanguage language : SamplerLanguage.ALL) {
                Locale.setDefault(language.locale);
                checkHint("RXAccordion.shopFilters", "expandMode", "MULTIPLE", "expandAll", "collapseAll");
                checkHint("RXAudioSpectrum.mirroredBars", "VisBarsMirror", "-rx-bar-fill");
                checkHint("RXAudioSpectrum.corona", "VisRadial", "CENTER_FOLD", "glow");
                checkHint("RXHoldButton.holdDuration", "holdDuration");
                checkHint("RXRating.aFaceForEachScore", ".item1", ".item5");
                checkHint("RXRating.ratingsThatCannotBeCleared", "clearable");
                checkHint("RXReveal.oneAfterTheOther", "playEntrance()", Messages.ui("RXReveal.reverse"));
                checkHint("RXReveal.behindAButton", "RXTitledPane");
                checkHint("RXReveal.onScroll", "While In View");
                checkHint("RXReveal.groupOrSingle", "RXReveal");
                checkHint("RXRipplePane.quickActions", "rippleFill", "rippleOpacity");
                checkHint("RXTimeRange.nightShift", "ordered");
                checkHint("RXBursts.clickAnywhere", "RXBursts.playAt");
                checkHint("RXDateTime.businessHours", "dateFilter", "timeFilter");
                checkHint("RXDateTimeRange.carRental", "minDateTime", "timeFilter");
                checkHint("RXPopover.confirmInPlace", "Escape", Messages.ui("common.cancel"), Messages.ui("common.delete"));
                checkHint("RXTaskButton.progress", "Task", Messages.ui("common.upload"), Messages.ui("RXTaskButton.export"));
                checkHint("RXTime.appointmentSlots", "minTime", "maxTime", "minuteStep", "timeFilter");
                checkHint("RXWeek.everyOtherWeek", "weekFilter");
                checkHint("RXWeekRange.planAhead", "monthCount", "minWeek");
                checkHint("RXButton.filledButtons", "-rx-ripple-fill");
                checkHint("RXFillButton.fillAnimations", "fillAnimation");
                checkHint("RXLineButton.articleActions", Messages.ui("RXLineButton.continueReading"));
                checkHint("RXLineButton.lineStyle", "-rx-line-color", "-rx-line-thickness", "lineGap");
                checkHint("RXCopyButton.textAndIcon", "copiedText", "null");
                checkHint("RXTransitionButton.pressToSwap", "PRESSED");
                checkHint("RXFillLabel.flashFromCode", "NONE", "playAnimation()");
                checkHint("RXLineLabel.lineAnimations", "lineAnimation", "UNDERLINE_CENTER_OUT");
                checkHint("RXTransitionLabel.saveStatus", "AnimFade", Messages.ui("common.save"),
                        Messages.ui("common.savingProgress"), Messages.ui("RXTransitionLabel.savedJustNow"));
                checkHint("RXChipSet.requiredChoice", "SINGLE", "allowEmptySelection");
                checkHint("RXChipSet.filterBar", "MULTIPLE");
                checkHint("RXRadioButton.radioOnTheRight", "radioPosition", "RIGHT");
                checkHint("RXStepper.checkout", "previous()", "next()", "reset()",
                        Messages.ui("RXStepper.back"), Messages.ui("RXStepper.next"));
                checkHint("RXStepper.validatedSteps", "RXValidator", "RXStep.Validation.of", "design", "validating");
                checkHint("RXStepper.inADialog", "preserveContent", Messages.ui("RXStepper.back"),
                        Messages.ui("RXStepper.next"));
                checkHint("RXFileUploadView.singleFile", "maxFiles", "maxFileSize", "acceptedExtensions", "uploadHandler");
                checkHint("RXFileUploadView.avatar", "dropContent", "fileListVisible", "SUCCEEDED", "upload(item)",
                        Messages.ui("common.retry"));
                checkHint("RXFileUploadView.form", "autoUpload", "RXTaskButton", "uploadAll()", "RXValidator",
                        "RXFileItem.uploaded(...)", Messages.ui("RXFileUploadView.submit"));
                checkHint("RXFileUploadView.batch", "dropTarget", "folderDropEnabled", "maxFiles", "reorderable",
                        "maxConcurrentUploads", "progress", "FAILED", Messages.ui("RXFileUploadView.retryFailed"),
                        Messages.ui("RXFileUploadView.stop"));
                checkHint("RXTabPane.editorTabs", "SCROLLABLE", "tabClosingPolicy", "ALL_TABS");
                checkHint("RXTabPane.iconsAboveText", "TOP", "FULL_WIDTH", "AnimParallax");
                checkHint("RXToggleButton.joinedGroup", "ToggleGroup");
                checkHint("RXCheckBox.boxOnTheRight", "boxPosition", "RIGHT");
                checkHint("RXSwitchButton.switchFirst", "switchPosition", "LEFT", "RIGHT");
                checkHint("RXChip.removableTags", "removable", "onRemoveRequest");
                checkHint("RXChipInput.pickFromAList", "STRICT");
                checkHint("RXChipInput.createNewOptions", "CREATE");
                checkHint("RXSearchField.retryAfterAFailure", "errorContent", Messages.ui("common.retry"));
                checkHint("RXSegmentedControl.optionalAndDisabled", "allowEmptySelection", "XL",
                        Messages.ui("RXSegmentedControl.red"));
                checkHint("RXImagePane.videoThumbnail", "setAlignment", "setMargin");
                checkHint("RXTextView.markedFromCode", "selectable", "selectRange");
                checkHint("RXHighlightTextView.filterQuestions", "matched");
                checkHint("RXHighlightTextView.selectAndCopy", "setSelectable(true)", "setFocusTraversable(true)");
                checkHint("RXSidebar.nestedFolders", "indent", "14");
                checkHint("RXDashboardPane.liveBoard", Messages.ui("RXDashboardPane.editLayout"));
                checkHint("RXDashboardPane.numberedCards", Messages.ui("common.save"),
                        Messages.ui("RXDashboardPane.restore"));
            }
        }
    }

    private static void checkHint(String example, String... references) {
        String hint = Messages.example(example + ".hint");
        for (String reference : references) {
            assertTrue(hint.contains(reference), Locale.getDefault() + " / " + example + " / " + reference);
        }
    }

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
        try (SamplerLocale ignored = new SamplerLocale()) {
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
        }
    }

    @Test
    void eachWeekdayHasADistinctCaptionInBothExamples() {
        List<String> weekdays = List.of("mon", "tue", "wed", "thu", "fri", "sat", "sun");
        try (SamplerLocale ignored = new SamplerLocale()) {
            for (SamplerLanguage language : SamplerLanguage.ALL) {
                Locale.setDefault(language.locale);
                for (String prefix : List.of("common.", "RXDigit.")) {
                    long captions = weekdays.stream().map(day -> Messages.ui(prefix + day)).distinct().count();
                    assertEquals(weekdays.size(), captions, language.label + " / " + prefix);
                }
            }
        }
    }

    @Test
    void localizedWeekPatternsRoundTrip() {
        try (SamplerLocale ignored = new SamplerLocale()) {
            LocalDate date = LocalDate.of(2024, 2, 29);
            for (SamplerLanguage language : SamplerLanguage.ALL) {
                Locale.setDefault(language.locale);
                DateTimeFormatter week = DateTimeFormatter.ofPattern(Messages.ui("RXWeek.weekPattern"), Locale.ENGLISH);
                assertEquals(date, LocalDate.parse(week.format(date), week), language.label);
            }
        }
    }

    @Test
    void translatedTextStillMatchesTheHighlightExamples() {
        Pattern date = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
        Pattern price = Pattern.compile("\\$[\\d,]+\\.\\d{2}");
        try (SamplerLocale ignored = new SamplerLocale()) {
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
        }
    }

    @Test
    void translationsCoverTheSameKeysAndPreserveFormatArguments() throws IOException {
        try (SamplerLocale ignored = new SamplerLocale()) {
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
