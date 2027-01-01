package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.RXCascaderView;
import io.github.leewyatt.rxcontrols.RXChipInput;
import io.github.leewyatt.rxcontrols.RXChipInput.CustomInputPolicy;
import io.github.leewyatt.rxcontrols.RXHighlightTextView;
import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import io.github.leewyatt.rxcontrols.RXPagedPane;
import io.github.leewyatt.rxcontrols.RXPlaceholder;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSidebar;
import io.github.leewyatt.rxcontrols.RXSidebarItem;
import io.github.leewyatt.rxcontrols.RXTextView;
import io.github.leewyatt.rxcontrols.RXTitledPane;
import io.github.leewyatt.rxcontrols.chart.RXDonutChart;
import io.github.leewyatt.rxcontrols.samples.demo.RXSpeedDialDemo;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleLifecycle;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSpeedDialShowcase;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Smoke tests for the sampler: the catalog, the navigation, and every page and variant.
 */
public class SamplerSmokeTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
    }

    /** The overview stands alone, and the catalog follows the category order used on the home page. */
    @Test
    public void catalogGroupsUniquePagesInNavigationOrder() {
        List<SamplerEntry> entries = SamplerCatalog.entries();
        assertTrue(entries.get(0).isHome());
        assertEquals(1, entries.stream().filter(SamplerEntry::isHome).count());
        List<SamplerCategory> categories = entries.stream().map(SamplerEntry::category).toList();
        assertEquals(List.of(SamplerCategory.values()), categories.stream().distinct().toList());
        assertEquals(categories.stream().sorted().toList(), categories);
        Set<String> keys = new HashSet<>();
        Set<String> names = new HashSet<>();
        for (SamplerEntry entry : entries) {
            assertTrue(keys.add(entry.key()), "duplicate key " + entry.key());
            assertTrue(names.add(entry.name()), "duplicate entry " + entry.name());
            assertEquals(entry.isHome(), entry.category() == SamplerCategory.START);
        }
    }

    /** A search finds a merged page by a member's type name and any page by its category. */
    @Test
    public void searchMatchesVariantTypeNamesAndCategory() {
        SamplerEntry week = SamplerCatalog.entries().stream()
                .filter(entry -> entry.name().equals("RXWeekRange")).findFirst().orElseThrow();
        assertTrue(week.matches("weekrangeview"));
        assertTrue(week.matches("date"));
        assertFalse(week.matches("monthpicker"));
    }

    /** Searching for a badge finds exactly the pages that carry it. */
    @Test
    public void searchFindsThePagesWithABadge() {
        List<SamplerEntry> entries = SamplerCatalog.entries();
        for (SamplerBadge badge : List.of(SamplerBadge.VIRTUALIZED, SamplerBadge.ASYNC_LOADING)) {
            String query = badge.title().toLowerCase(Locale.ROOT);
            List<SamplerEntry> marked = entries.stream().filter(entry -> entry.badges().contains(badge)).toList();
            assertFalse(marked.isEmpty());
            assertEquals(marked, entries.stream().filter(entry -> entry.matchesLocalOrEnglish(query)).toList());
        }
    }

    /** A variant's demos have distinct labels, and each has the constructor the sampler opens it with. */
    @Test
    public void demosHaveDistinctLabelsAndCanBeCreated() throws NoSuchMethodException {
        for (SamplerEntry entry : SamplerCatalog.entries()) {
            for (SamplerVariant variant : entry.variants()) {
                Set<String> labels = new HashSet<>();
                for (SamplerVariant.Demo demo : variant.demos()) {
                    assertFalse(demo.label().isBlank(), "blank demo label on " + entry.name());
                    assertTrue(labels.add(demo.label()), "duplicate label " + demo.label() + " on " + entry.name());
                    demo.type().getDeclaredConstructor();
                }
            }
        }
    }

    /** One demo opens from a plain button; several open from a menu that lists them in order. */
    @Test
    public void severalDemosOpenFromAMenu() throws Exception {
        runOnFx(() -> {
            SamplerPage single = page(entry("RXBox"));
            assertEquals(Button.class, demoLauncher(single).getClass());
            single.dispose();

            SamplerEntry listView = entry("RXListView");
            SamplerPage several = page(listView);
            RXMenuButton menu = (RXMenuButton) demoLauncher(several);
            List<String> items = menu.getItems().stream().map(RXMenuItem::getText).toList();
            List<String> labels = listView.variants().get(0).demos().stream()
                    .map(SamplerVariant.Demo::label).toList();
            assertTrue(labels.size() > 1);
            assertEquals(labels, items);
            several.dispose();
        });
    }

    @Test
    public void rebuildingExamplesPicksUpTheCurrentLanguage() throws Exception {
        runOnFx(() -> {
            try (SamplerLocale ignored = new SamplerLocale()) {
                for (Locale locale : List.of(Locale.US, Locale.SIMPLIFIED_CHINESE, Locale.US)) {
                    Locale.setDefault(locale);
                    boolean english = locale.equals(Locale.US);
                    assertSegment("RXStreams", 1, english ? "1 s" : "1 秒");
                    assertSegment("RXTreeShowingProperty", 0, english ? "Live chart" : "实时图表");
                    SamplerPage page = page(entry("RXAccordion"));
                    try {
                        mount(page);
                        String question = english ? "How do I reset my password?" : "如何重置密码？";
                        assertTrue(page.lookupAll(".rx-titled-pane").stream()
                                .map(RXTitledPane.class::cast).anyMatch(pane -> question.equals(pane.getText())));
                    } finally {
                        page.dispose();
                    }
                }
            }
        });
    }

    private static void assertSegment(String name, int index, String expected) {
        SamplerPage page = page(entry(name));
        try {
            mount(page);
            RXSegmentedControl<?> control = (RXSegmentedControl<?>) page.lookup(".rx-segmented-control");
            assertEquals(expected, control.getItems().get(index).getText(), name);
        } finally {
            page.dispose();
        }
    }

    @Test
    public void everyEmbeddedPageLoadsItsChineseDescription() throws Exception {
        try (SamplerLocale ignored = new SamplerLocale()) {
            Locale.setDefault(Locale.SIMPLIFIED_CHINESE);
            for (SamplerEntry entry : SamplerCatalog.entries()) {
                if (entry.isHome()) {
                    continue;
                }
                runOnFx(() -> {
                    SamplerPage page = page(entry);
                    try {
                        mount(page);
                        Labeled description = (Labeled) page.lookup(".page-description");
                        assertTrue(description.getText().codePoints().anyMatch(
                                code -> Character.UnicodeScript.of(code) == Character.UnicodeScript.HAN), entry.name());
                    } finally {
                        page.dispose();
                    }
                });
            }
        }
    }

    /** The standalone Speed Dial demo and playground both ship their stylesheets. */
    @Test
    public void speedDialSampleStylesheetsArePackaged() {
        assertNotNull(RXSpeedDialDemo.class.getResource("rx-speed-dial-demo.css"));
        assertNotNull(RXSpeedDialShowcase.class.getResource("rx-speed-dial-showcase.css"));
    }

    /** The current entry selects its page and opens its group; picking a page sets the current entry. */
    @Test
    public void navSelectionAndCurrentEntryFollowEachOther() throws Exception {
        runOnFx(() -> {
            List<SamplerEntry> entries = SamplerCatalog.entries();
            SamplerNav nav = new SamplerNav(entries);
            SamplerEntry last = entries.get(entries.size() - 1);
            nav.currentProperty().set(last);
            RXSidebarItem selected = nav.getSelectedItem();
            assertSame(last, selected.getUserData());
            assertTrue(selected.getParent().isExpanded());

            nav.selectItem((RXSidebarItem) nav.getItems().get(0));
            assertSame(entries.get(0), nav.currentProperty().get());
        });
    }

    @Test
    public void sidebarPrefersLocalAndEnglishMatchesBeforeOtherLanguages() throws Exception {
        runOnFx(() -> {
            try (SamplerLocale ignored = new SamplerLocale()) {
                Locale.setDefault(Locale.US);
                SamplerNav nav = new SamplerNav(SamplerCatalog.entries());
                checkCategory(nav, "date", SamplerCategory.DATE_TIME);
                nav.restoreQuery("date");
                nav.reveal(entry("RXListView"));
                assertEquals("", nav.query());
                checkCategory(nav, "data", SamplerCategory.DATA_VIEWS);
                checkCategory(nav, "日期", SamplerCategory.DATE_TIME);
                checkCategory(nav, "media", SamplerCategory.MEDIA);
                checkCategory(nav, "媒体", SamplerCategory.MEDIA);
                Locale.setDefault(Locale.JAPAN);
                SamplerNav japanese = new SamplerNav(SamplerCatalog.entries());
                checkCategory(japanese, "date", SamplerCategory.DATE_TIME);
                checkCategory(japanese, SamplerCategory.DATA_VIEWS.title(), SamplerCategory.DATA_VIEWS);
            }
        });
    }

    @Test
    public void sidebarFindsPagesByCategoryAliasAndVariant() throws Exception {
        runOnFx(() -> {
            try (SamplerLocale ignored = new SamplerLocale()) {
                Locale.setDefault(Locale.SIMPLIFIED_CHINESE);
                SamplerNav chinese = new SamplerNav(SamplerCatalog.entries());
                checkCategory(chinese, "文本展示", SamplerCategory.TEXT_DISPLAY);
                checkCategory(chinese, "搜索与补全", SamplerCategory.SEARCH);
                checkMatches(chinese, "文本", List.of("RXTextField", "RXMaterialTextField", "RXTextView",
                        "RXHighlightTextView", "RXBBCodeView", "RXTransitionLabel", "RXNumberFlow",
                        "RXFillLabel", "RXLineLabel", "RXDigit"));
                checkMatches(chinese, "数字输入", List.of("NumberField", "RXNumberSpinner", "MaterialNumberField"));
                checkMatches(chinese, "筛选", List.of("RXFilterField"));
                checkMatches(chinese, "自动完成", List.of("RXAutoCompleteField", "RXAutoCompletion"));
                checkMatches(chinese, "RXColorPicker", List.of("RXColor"));
                checkMatches(chinese, "RXCalendarView", List.of("RXDate"));
            }
        });
    }

    private static void checkCategory(SamplerNav nav, String text, SamplerCategory category) {
        checkMatches(nav, text, SamplerCatalog.entries().stream().filter(entry -> entry.category() == category)
                .map(SamplerEntry::key).toList());
    }

    private static void checkMatches(SamplerNav nav, String text, List<String> expected) {
        List<SamplerEntry> entries = SamplerCatalog.entries();
        List<SamplerEntry> matches = new ArrayList<>();
        nav.restoreQuery(text);
        for (SamplerEntry entry : entries) {
            nav.currentProperty().set(entry);
            if (nav.getFilter().test(nav.getSelectedItem())) {
                matches.add(entry);
            }
        }
        assertEquals(expected, matches.stream().map(SamplerEntry::key).toList(), text);
        String count = Messages.msg("nav.matches", expected.size(), entries.size());
        assertTrue(nav.getFooter().lookupAll(".label").stream()
                .anyMatch(label -> count.equals(((Labeled) label).getText())), count);
        nav.reveal(matches.get(0));
        assertEquals(text, nav.query());
        nav.reveal(entries.get(0));
        assertEquals("", nav.query());
    }

    @Test
    public void donutCenterFollowsTheLargestVisibleSlice() throws Exception {
        runOnFx(() -> {
            SampleLifecycle life = new SampleLifecycle();
            try {
                Node card = entry("RXDonutChart").samples().apply(life).cards().get(2);
                RXDonutChart chart = (RXDonutChart) card.lookup(".rx-donut-chart");
                assertEquals(Set.of("62%", Messages.ui("ChartKit.compute")), centerLabels(chart));
                chart.getData().get(0).setVisible(false);
                assertEquals(Set.of("65.8%", Messages.ui("ChartKit.memory")), centerLabels(chart));
                chart.getData().forEach(slice -> slice.setVisible(false));
                assertEquals(Set.of("—"), centerLabels(chart));
                chart.getData().get(2).setVisible(true);
                assertEquals(Set.of("100%", Messages.ui("common.storage")), centerLabels(chart));
            } finally {
                life.dispose();
            }
        });
    }

    private static Set<String> centerLabels(RXDonutChart chart) {
        return chart.getCenterContent().lookupAll(".label").stream().filter(Node::isManaged)
                .map(node -> ((Labeled) node).getText()).collect(Collectors.toSet());
    }

    @Test
    public void chipInputSuggestionsStayDistinctInEveryLanguage() throws Exception {
        checkPageTranslations("RXChipInput", page -> {
            List<RXChipInput<?>> inputs = new ArrayList<>();
            for (Node node : page.lookupAll(".rx-chip-input")) {
                inputs.add((RXChipInput<?>) node);
            }
            RXChipInput<?> topics = inputs.stream()
                    .filter(input -> input.getCustomInputPolicy() == CustomInputPolicy.CREATE)
                    .findFirst().orElseThrow();
            RXChipInput<?> labels = inputs.stream()
                    .filter(input -> input.getCustomInputPolicy() == CustomInputPolicy.STRICT
                            && Messages.ui("RXChipInput.addALabel").equals(input.getPromptText()))
                    .findFirst().orElseThrow();
            assertEquals(4, new HashSet<>(topics.getSuggestions()).size());
            assertEquals(5, new HashSet<>(labels.getSuggestions()).size());
        });
    }

    @Test
    public void categoryBrowserSelectsTheLaptopLeafInEveryLanguage() throws Exception {
        checkPageTranslations("RXCascaderView", page -> {
            RXCascaderView<?> browser = (RXCascaderView<?>) page.lookup(".rx-cascader-view");
            assertNotNull(browser.getSelectedPath());
            assertEquals(List.of(Messages.ui("common.electronics"), Messages.ui("CascaderData.computers"),
                    Messages.ui("common.laptops")), browser.getSelectedPath().getValues());
        });
    }

    @Test
    public void transferHintsDemonstrateFormatWarningAndBalanceErrors() throws Exception {
        checkPageTranslations("RXValidator", page -> {
            List<TextField> fields = page.lookupAll(".rx-text-field").stream().map(TextField.class::cast).toList();
            TextField amount = fields.stream().filter(field -> "0.00".equals(field.getPromptText()))
                    .findFirst().orElseThrow();
            Labeled help = (Labeled) amount.getParent().lookup(".help");
            String balance = help.getText();
            Button review = page.lookupAll(".rx-button").stream().map(Button.class::cast)
                    .filter(button -> Messages.ui("RXValidator.reviewTransfer").equals(button.getText()))
                    .findFirst().orElseThrow();
            // Keep the form open even for amounts that pass validation.
            String recipient = Messages.ui("RXValidator.nameOfTheAccountHolder");
            fields.stream().filter(field -> recipient.equals(field.getPromptText())).findFirst().orElseThrow().clear();
            Labeled hint = (Labeled) amount.getParent().getParent().lookup(".muted");
            List<String> examples = amountsIn(hint.getText());
            amount.setText("invalid");
            review.fire();
            List<String> formats = amountsIn(help.getText());
            assertEquals(2, formats.size(), help.getText());
            assertTrue(examples.size() >= 2, hint.getText());
            assertEquals(examples.get(0), formats.get(1));
            amount.setText(formats.get(0));
            review.fire();
            assertEquals(balance, help.getText());
            amount.setText(examples.get(0));
            review.fire();
            assertTrue(amount.getPseudoClassStates().contains(PseudoClass.getPseudoClass("rx-warning")),
                    help.getText());
            amount.setText(examples.get(1));
            review.fire();
            assertTrue(amount.getPseudoClassStates().contains(PseudoClass.getPseudoClass("rx-invalid")),
                    help.getText());
            assertTrue(help.getText().contains("1,240.00 EUR"), help.getText());
        });
    }

    private static List<String> amountsIn(String text) {
        return Pattern.compile("[0-9]+(?:[.,\\p{Zs}][0-9]+)*").matcher(text).results().map(MatchResult::group).toList();
    }

    @Test
    public void timeZoneHintsKeepSearchableCityNames() throws Exception {
        checkPageTranslations("RXPagedPane", page -> {
            assertTrue(page.lookupAll(".rx-text-field").stream().map(TextField.class::cast)
                    .map(field -> field.getPromptText().toLowerCase(Locale.ROOT))
                    .anyMatch(text -> text.contains("paris") && text.contains("new york")));
            assertTrue(page.lookupAll(".rx-paged-pane").stream()
                    .map(node -> ((RXPagedPane<?>) node).getStatePane().getEmptyContent())
                    .filter(RXPlaceholder.class::isInstance).map(RXPlaceholder.class::cast)
                    .map(empty -> empty.getDescription().toLowerCase(Locale.ROOT))
                    .anyMatch(text -> text.contains("paris") && text.contains("lima")));
        });
    }

    @Test
    public void translatedColorExamplesSelectTheirText() throws Exception {
        checkPageTranslations("RXTextView", page -> {
            List<String> selected = page.lookupAll(".rx-text-view").stream().map(RXTextView.class::cast)
                    .map(RXTextView::getSelectedText).toList();
            assertTrue(selected.contains(Messages.ui("RXTextView.pinkSelection")));
            assertTrue(selected.contains(Messages.ui("RXTextView.softAmber")));
        });
    }

    @Test
    public void translatedColorExamplesHighlightTheirText() throws Exception {
        checkPageTranslations("RXHighlightTextView", page -> {
            List<String> lines = List.of("theDefaultMarkerTakesItsColor", "aPinkMarkerDrawsTheEye",
                    "aSkyBlueMarkerFeelsCalm");
            for (String key : lines) {
                String line = Messages.ui("RXHighlightTextView." + key);
                RXHighlightTextView marker = page.lookupAll(".rx-highlight-text-view").stream()
                        .map(RXHighlightTextView.class::cast).filter(view -> line.equals(view.getText()))
                        .findFirst().orElseThrow();
                assertTrue(marker.isMatched(), line);
            }
        });
    }

    private static void checkPageTranslations(String name, Consumer<SamplerPage> check) throws Exception {
        runOnFx(() -> {
            try (SamplerLocale ignored = new SamplerLocale()) {
                for (SamplerLanguage language : SamplerLanguage.ALL) {
                    Locale.setDefault(language.locale);
                    SamplerPage page = page(entry(name));
                    try {
                        mount(page);
                        check.accept(page);
                    } catch (AssertionError | RuntimeException failure) {
                        throw new AssertionError(name + " / " + language.label, failure);
                    } finally {
                        page.dispose();
                    }
                }
            }
        });
    }

    /** Collapsing to the rail clears the search, and with it the filter. */
    @Test
    public void collapsingNavClearsSearch() throws Exception {
        runOnFx(() -> {
            SamplerNav nav = new SamplerNav(SamplerCatalog.entries());
            mount(nav);
            TextField search = (TextField) nav.lookup(".rx-text-field");
            search.setText("week");
            assertNotNull(nav.getFilter());

            nav.setMode(RXSidebar.Mode.MINI);
            assertEquals("", search.getText());
            assertNull(nav.getFilter());
        });
    }

    /** Every page and every variant's playground build without error. */
    @Test
    public void everyPageAndVariantBuilds() throws Exception {
        List<String> failures = new ArrayList<>();
        List<String> cssWarnings = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                if (record.getLevel().intValue() >= Level.WARNING.intValue()) {
                    cssWarnings.add(record.getMessage());
                }
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger cssLogger = Logger.getLogger("javafx.css");
        cssLogger.addHandler(handler);
        try {
            for (SamplerEntry entry : SamplerCatalog.entries()) {
                if (entry.isHome()) {
                    continue;
                }
                runOnFx(() -> {
                    try {
                        mount(page(entry));
                        for (SamplerVariant variant : entry.variants()) {
                            Node playground = variant.showcase() == null
                                    ? SamplerInstances.create(variant.type())
                                    : variant.showcase().get().createEmbeddedContent();
                            if (playground != null) {
                                mount(playground);
                            }
                        }
                    } catch (RuntimeException e) {
                        failures.add(entry.name() + ": " + e);
                    }
                });
            }
        } finally {
            cssLogger.removeHandler(handler);
        }
        assertEquals(List.of(), failures);
        cssWarnings.forEach(message -> System.out.println("CSS warning: " + message));
    }

    /**
     * A card that takes the page's spare height reaches the bottom of a tall page, and on a
     * short page keeps the height of its content while the page scrolls.
     */
    @Test
    public void aCardThatFillsThePageGrowsWithThePage() throws Exception {
        SamplerEntry tour = SamplerCatalog.entries().stream()
                .filter(entry -> "RXTour".equals(entry.name())).findFirst().orElseThrow();
        double[] tall = laidOut(tour, 1400.0);
        double[] small = laidOut(tour, 500.0);
        // { viewport height, content height, card height, frame height }
        assertEquals(tall[0], tall[1], 1.0, "the content reaches the bottom of a tall page");
        assertTrue(small[1] > small[0], "a short page scrolls");
        assertTrue(tall[2] > small[2], "the card grows with the page");
        assertTrue(small[3] >= 360.0 - 0.5, "the workspace keeps its minimum height: " + small[3]);
    }

    private static double[] laidOut(SamplerEntry entry, double height) throws Exception {
        double[] sizes = new double[4];
        runOnFx(() -> {
            SamplerPage page = page(entry);
            StackPane root = new StackPane(page);
            Scene scene = new Scene(root, 1200, height);
            scene.getStylesheets().addAll(RXShowcaseApplication.shellStylesheet(),
                    RXSampler.class.getResource("rx-sampler.css").toExternalForm());
            root.applyCss();
            root.layout();
            root.layout();
            ScrollPane examples = (ScrollPane) page.lookup(".examples-scroll");
            sizes[0] = examples.getViewportBounds().getHeight();
            sizes[1] = ((Region) examples.getContent()).getHeight();
            sizes[2] = ((Region) page.lookup(".example-card")).getHeight();
            sizes[3] = ((Region) page.lookup(".example-card .frame")).getHeight();
            root.getChildren().clear();
            page.dispose();
        });
        return sizes;
    }

    private static SamplerEntry entry(String name) {
        return SamplerCatalog.entries().stream().filter(entry -> entry.name().equals(name)).findFirst().orElseThrow();
    }

    // The visible launcher that opens the demo; the page keeps a button and a menu and shows one of them.
    private static Labeled demoLauncher(SamplerPage page) {
        List<Labeled> visible = new ArrayList<>();
        for (Node node : page.lookupAll(".demo-button")) {
            Labeled launcher = (Labeled) node;
            if (launcher.isVisible() && "Open demo".equals(launcher.getText())) {
                visible.add(launcher);
            }
        }
        assertEquals(1, visible.size());
        return visible.get(0);
    }

    private static SamplerPage page(SamplerEntry entry) {
        return new SamplerPage(entry, SamplerCatalog.entries(), opened -> {
        });
    }

    private static void mount(Node node) {
        StackPane root = new StackPane(node);
        Scene scene = new Scene(root, 1200, 800);
        scene.getStylesheets().addAll(RXShowcaseApplication.shellStylesheet(),
                RXSampler.class.getResource("rx-sampler.css").toExternalForm());
        root.applyCss();
        root.layout();
        root.getChildren().clear();
    }

    private static void runOnFx(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Throwable[] error = new Throwable[1];
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                error[0] = throwable;
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(30, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (error[0] != null) {
            throw new AssertionError(error[0]);
        }
    }
}
