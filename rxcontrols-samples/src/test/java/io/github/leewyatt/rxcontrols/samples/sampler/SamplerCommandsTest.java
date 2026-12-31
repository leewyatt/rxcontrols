package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.RXCommand;
import io.github.leewyatt.rxcontrols.RXCommandPalette;
import io.github.leewyatt.rxcontrols.RXHighlightTextView;
import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXTransitionPane;
import io.github.leewyatt.rxcontrols.animation.page.AnimCards;
import io.github.leewyatt.rxcontrols.animation.page.AnimFade;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Region;
import javafx.stage.PopupWindow;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The commands of the sampler window: what the catalog, the themes and the transitions
 * become, what a search lists first, and that running one does the same as the controls of
 * the window do, with its keys and its navigation search left as they were.
 */
public class SamplerCommandsTest {

    private static final KeyCombination COMMAND_KEYS =
            new KeyCodeCombination(KeyCode.P, KeyCombination.SHORTCUT_DOWN, KeyCombination.SHIFT_DOWN);
    private static final KeyCombination SEARCH_KEYS =
            new KeyCodeCombination(KeyCode.K, KeyCombination.SHORTCUT_DOWN);

    private static ShowcaseThemes.ThemeChoice themeBefore;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        // Closing a sampler window must not end the toolkit for the next test.
        Platform.setImplicitExit(false);
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException alreadyRunning) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        themeBefore = ShowcaseThemes.getCurrent();
    }

    @AfterEach
    public void restoreTheme() throws Exception {
        runOnFx(() -> ShowcaseThemes.apply(themeBefore));
    }

    // ==================== Catalog ====================

    /** The two appearance commands come first, followed by every page in navigation order. */
    @Test
    public void everyPageThemeAndTransitionIsACommand() {
        List<String> selected = new ArrayList<>();
        Map<String, Runnable> transitions = new LinkedHashMap<>();
        for (String key : List.of("transition.cards", "transition.fade", "transition.none")) {
            transitions.put(key, () -> selected.add(key));
        }
        List<SamplerEntry> opened = new ArrayList<>();
        List<SamplerEntry> entries = SamplerCatalog.entries();
        List<RXCommand> commands = SamplerCommands.create(entries, opened::add, ShowcaseThemes::apply, transitions);

        RXCommand theme = commands.get(0);
        RXCommand transition = commands.get(1);
        assertEquals("Appearance", theme.getSection());
        assertEquals("Appearance", transition.getSection());
        List<RXCommand> pages = commands.subList(2, commands.size());
        assertEquals(entries.size(), pages.size());
        for (int i = 0; i < entries.size(); i++) {
            RXCommand page = pages.get(i);
            assertEquals(entries.get(i).name(), page.getText());
            assertEquals("Navigation", page.getSection());
            assertTrue(page.getKeywords().contains(entries.get(i).category().title()));
            for (SamplerVariant variant : entries.get(i).variants()) {
                assertTrue(page.getKeywords().contains(variant.typeName()));
            }
        }
        pages.get(3).getOnAction().handle(null);
        assertEquals(List.of(entries.get(3)), opened);

        assertEquals(ShowcaseThemes.all().size(), theme.getChildren().size());
        assertEquals(List.of("Switch to Primer Dark", "Switch to Nord Dark", "Switch to Cupertino Dark"),
                theme.getChildren().stream().filter(command -> command.getKeywords().contains("night"))
                        .map(RXCommand::getText).toList());

        assertEquals(List.of("Cards", "Fade", "None"),
                transition.getChildren().stream().map(RXCommand::getText).toList());
        transition.getChildren().get(1).getOnAction().handle(null);
        assertEquals(List.of("transition.fade"), selected);
    }

    /** The first letters of the words of a name, where it has several. */
    @Test
    public void aPageIsFoundByItsInitials() {
        Map<String, List<String>> keywords = new LinkedHashMap<>();
        for (RXCommand command : SamplerCommands.create(SamplerCatalog.entries(), entry -> { }, ShowcaseThemes::apply, Map.of())) {
            keywords.put(command.getText(), command.getKeywords());
        }
        assertTrue(keywords.get("RXSegmentedStepIndicator").contains("ssi"));
        assertTrue(keywords.get("RXSwitchButton").contains("sb"));
        assertFalse(keywords.get("RXButton").contains("b"));
        assertFalse(keywords.get("Overview").contains("o"));
    }

    // ==================== Searching ====================

    @Test
    public void appearanceFollowsOnlyRecentCommands() throws Exception {
        runOnFx(() -> withSampler(sampler -> {
            sampler.openPalette();
            assertEquals(List.of("Appearance", "Navigation"), sampler.headings());
            sampler.type("theme");
            assertTrue(sampler.headings().isEmpty());
            sampler.type("");
            assertEquals(List.of("Appearance", "Navigation"), sampler.headings());
            sampler.key(KeyCode.ESCAPE);
            sampler.run("fade");
            sampler.openPalette();
            assertEquals(List.of("Recent", "Appearance", "Navigation"), sampler.headings());
        }));
    }

    /** The queries the palette is meant to be good at, with the real catalog. */
    @Test
    public void aSearchListsWhatIsMeantFirst() throws Exception {
        runOnFx(() -> withSampler(sampler -> {
            sampler.openPalette();
            Map<String, String> first = new LinkedHashMap<>();
            first.put("switch", "RXSwitchButton");
            first.put("swb", "RXSwitchButton");
            first.put("开关", "RXSwitchButton");
            first.put("sb", "RXSwitchButton");
            first.put("看板", "RXDashboardPane");
            first.put("筛选", "RXFilterField");
            first.put("RXColorPicker", "RXColor");
            first.put("RXCalendarView", "RXDate");
            first.put("ssi", "RXSegmentedStepIndicator");
            first.put("dark", "Switch to Primer Dark");
            first.put("night", "Switch to Primer Dark");
            first.put("theme", "Change theme");
            first.put("主题", "Change theme");
            first.put("fade", "Fade");
            first.put("淡入淡出", "Fade");
            first.put("动画", "Change page transition");
            Map<String, String> found = new LinkedHashMap<>();
            first.forEach((query, title) -> {
                sampler.type(query);
                found.put(query, sampler.titles().get(0));
            });
            assertEquals(first, found);
            sampler.type("文本");
            assertTrue(sampler.titles().contains("RXTextView"));
            sampler.type("数字输入");
            assertTrue(sampler.titles().containsAll(List.of("Number fields", "Material number fields")));
            sampler.type("媒体");
            assertTrue(sampler.titles().contains("RXImageView"));
        }));
    }

    // ==================== Running ====================

    /** A page, a theme and a transition one after the other, each as with its own control. */
    @Test
    public void runningACommandDoesWhatTheWindowDoes() throws Exception {
        runOnFx(() -> withSampler(sampler -> {
            ShowcaseThemes.apply(ShowcaseThemes.all().get(1));
            sampler.run("cards");
            assertInstanceOf(AnimCards.class, sampler.host.getAnimation());
            Button transitionButton = (Button) sampler.root.lookup(".transition-button");
            assertEquals("Page transition · Cards", transitionButton.getAccessibleText());
            Duration effect = sampler.host.getAnimationDuration();
            sampler.host.setAnimated(false);

            sampler.run("switch");
            SamplerEntry page = entry("RXSwitchButton");
            assertSame(page, sampler.nav.currentProperty().get());
            assertEquals("RXSwitchButton", sampler.nav.getSelectedItem().getText());
            assertTrue(sampler.position().startsWith((SamplerCatalog.entries().indexOf(page) + 1) + " / "));
            Node content = sampler.host.getContent();

            sampler.run("dark");
            assertEquals("AtlantaFX — Primer Dark", ShowcaseThemes.getCurrent().label());
            assertSame(content, sampler.host.getContent());

            sampler.run("fade");
            assertInstanceOf(AnimFade.class, sampler.host.getAnimation());
            assertTrue(sampler.host.getAnimationDuration().lessThan(effect));
            assertEquals("Page transition · Fade", transitionButton.getAccessibleText());
            assertEquals("Page transition · Fade", transitionButton.getTooltip().getText());

            sampler.run("看板");
            assertSame(entry("RXDashboardPane"), sampler.nav.currentProperty().get());

            sampler.openPalette();
            assertEquals(List.of("RXDashboardPane", "Fade", "Switch to Primer Dark"),
                    sampler.palette().getRecentCommands().stream().map(RXCommand::getText).toList());
        }));
    }

    /** Only a page that the navigation search leaves out clears that search. */
    @Test
    public void theNavigationSearchIsClearedOnlyForAPageItHides() throws Exception {
        runOnFx(() -> withSampler(sampler -> {
            sampler.host.setAnimated(false);
            TextField search = (TextField) sampler.nav.lookup(".rx-text-field");
            search.setText("button");
            sampler.run("dark");
            assertEquals("button", search.getText());
            sampler.run("switch");
            assertEquals("button", search.getText());
            sampler.openPalette();
            sampler.type("badge");
            sampler.key(KeyCode.ESCAPE);
            assertEquals("button", search.getText());

            sampler.run("badge");
            assertEquals("", search.getText());
            assertNull(sampler.nav.getFilter());
            assertSame(entry("RXBadge"), sampler.nav.currentProperty().get());

            // Already the current page, but not to be seen in the navigation.
            search.setText("button");
            sampler.run("badge");
            assertEquals("", search.getText());
        }));
    }

    // ==================== Keys and window ====================

    /** The search of the navigation keeps its keys, except while the palette is open. */
    @Test
    public void theSearchKeysRestWhileThePaletteIsOpen() throws Exception {
        runOnFx(() -> withSampler(sampler -> {
            Scene scene = sampler.stage.getScene();
            Label keys = (Label) sampler.root.lookup(".commands-button .keys");
            assertTrue(keys.isVisible());
            assertEquals(COMMAND_KEYS.getDisplayText(), keys.getText());

            sampler.openPalette();
            Node field = scene.getFocusOwner();
            scene.getAccelerators().get(SEARCH_KEYS).run();
            assertSame(field, scene.getFocusOwner());
            sampler.key(KeyCode.ESCAPE);

            scene.getAccelerators().get(SEARCH_KEYS).run();
            assertSame(sampler.nav.lookup(".rx-text-field"), scene.getFocusOwner());
            ((Button) sampler.root.lookup(".commands-button")).fire();
            assertTrue(sampler.palette().isShowing());
        }));
    }

    @Test
    public void languageSwitchRebuildsTheCurrentPageAndItsCommands() throws Exception {
        try (SamplerLocale ignored = new SamplerLocale()) {
            runOnFx(() -> withSampler(sampler -> {
                sampler.run("cards");
                sampler.run("RXDateRange");
                String selected = sampler.nav.currentProperty().get().name();
                ((TextField) sampler.nav.lookup(".rx-text-field")).setText("date");
                ShowcaseThemes.ThemeChoice theme = ShowcaseThemes.getCurrent();
                Scene scene = sampler.stage.getScene();
                Runnable shortcut = scene.getAccelerators().get(COMMAND_KEYS);
                assertFalse(sampler.languageHost.isTransitioning());
                sampler.chooseLanguage(SamplerLanguage.ENGLISH);
                assertSame(sampler.root, sampler.languageHost.getContent());
                sampler.chooseLanguage(SamplerLanguage.SIMPLIFIED_CHINESE);

                RunningSampler chinese = new RunningSampler(sampler.stage);
                assertSame(scene, sampler.stage.getScene());
                assertSame(shortcut, scene.getAccelerators().get(COMMAND_KEYS));
                assertTrue(chinese.languageHost.isTransitioning());
                assertSame(scene, sampler.root.getScene());
                assertTrue(sampler.root.isMouseTransparent());
                assertSame(chinese.root.lookup(".language-button"), scene.getFocusOwner());
                assertEquals(Locale.SIMPLIFIED_CHINESE, Locale.getDefault());
                assertEquals(selected, chinese.nav.currentProperty().get().name());
                assertInstanceOf(AnimCards.class, chinese.host.getAnimation());
                assertSame(theme, ShowcaseThemes.getCurrent());
                assertEquals("搜索组件", ((TextField) chinese.nav.lookup(".rx-text-field")).getPromptText());
                assertEquals("date", chinese.nav.query());
                assertTrue(chinese.nav.currentProperty().get().matches("date"));
                chinese.openPalette();
                assertEquals(List.of("外观", "导航"), chinese.headings());
                chinese.type("switch");
                assertEquals("RXSwitchButton", chinese.titles().get(0));
                chinese.type("dark");
                assertEquals("切换到 Primer Dark", chinese.titles().get(0));
                chinese.type("fade");
                assertEquals("淡入淡出", chinese.titles().get(0));
                chinese.key(KeyCode.ESCAPE);
                chinese.run("数字输入框");
                assertEquals("数字输入框", chinese.nav.currentProperty().get().name());

                chinese.chooseLanguage(SamplerLanguage.ENGLISH);
                RunningSampler english = new RunningSampler(sampler.stage);
                assertNull(sampler.root.getScene());
                assertTrue(english.languageHost.isTransitioning());
                assertSame(entry("Number fields"), english.nav.currentProperty().get());
                assertEquals(Locale.US, Locale.getDefault());
                english.openPalette();
                assertEquals(List.of("Appearance", "Navigation"), english.headings());
                sampler.stage.hide();
                assertFalse(english.languageHost.isTransitioning());
                assertNull(chinese.root.getScene());
                assertNull(english.root.getScene());
            }));
        }
    }

    @Test
    public void noAnimationAlsoSkipsTheLanguageFade() throws Exception {
        try (SamplerLocale ignored = new SamplerLocale()) {
            runOnFx(() -> withSampler(sampler -> {
                sampler.run("none");
                sampler.chooseLanguage(SamplerLanguage.GERMAN);

                RunningSampler german = new RunningSampler(sampler.stage);
                assertNull(german.host.getAnimation());
                assertFalse(german.languageHost.isTransitioning());
                assertNull(sampler.root.getScene());
                assertEquals(Locale.GERMANY, Locale.getDefault());
                assertEquals("Übersicht", german.nav.currentProperty().get().name());
                german.run("Number fields");
                assertEquals("Zahlenfelder", german.nav.currentProperty().get().name());
            }));
        }
    }

    /** Closing the window closes the palette and gives its keys back. */
    @Test
    public void closingTheWindowEndsThePalette() throws Exception {
        runOnFx(() -> withSampler(sampler -> {
            sampler.openPalette();
            RXCommandPalette palette = sampler.palette();
            sampler.stage.hide();
            assertFalse(palette.isShowing());
            assertTrue(palette.getCommands().isEmpty());
            assertNull(sampler.stage.getScene().getAccelerators().get(COMMAND_KEYS));
            assertNotNull(sampler.stage.getScene().getAccelerators().get(SEARCH_KEYS));
        }));
    }

    // ==================== Preferences ====================

    @Test
    public void startupAndExternalThemeChangesDoNotCreatePreferences() throws Exception {
        SamplerPreferenceStore store = new SamplerPreferenceStore();
        runOnFx(() -> withSampler(store, sampler -> {
            assertEquals("AtlantaFX — Primer Dark", ShowcaseThemes.getCurrent().label());
            assertInstanceOf(AnimFade.class, sampler.host.getAnimation());
            ShowcaseThemes.apply(ShowcaseThemes.all().get(0));
        }));
        assertEquals(0, store.keys().length);
    }

    @Test
    public void choosingAThemeInThePanelSavesItWhenThePanelCloses() throws Exception {
        SamplerPreferenceStore store = new SamplerPreferenceStore();
        runOnFx(() -> withSampler(store, sampler -> {
            ((Button) sampler.root.lookup(".family-button")).fire();
            PopupWindow panel = Window.getWindows().stream()
                    .filter(PopupWindow.class::isInstance).map(PopupWindow.class::cast)
                    .filter(window -> window.getOwnerWindow() == sampler.stage
                            && window.getScene().lookup(".theme-panel") != null)
                    .findFirst().orElseThrow();
            Button tile = panel.getScene().getRoot().lookupAll(".theme-tile").stream()
                    .filter(Button.class::isInstance).map(Button.class::cast)
                    .filter(button -> button.getUserData() != ShowcaseThemes.getCurrent())
                    .findFirst().orElseThrow();
            ShowcaseThemes.ThemeChoice choice = (ShowcaseThemes.ThemeChoice) tile.getUserData();
            tile.fire();
            assertFalse(panel.isShowing());
            assertSame(choice, ShowcaseThemes.getCurrent());
            assertEquals(choice.userAgentStylesheet(), store.get("theme", null));
        }));
    }

    @Test
    public void reselectingTheCurrentLanguageSavesItWithoutRebuilding() throws Exception {
        SamplerPreferenceStore store = new SamplerPreferenceStore();
        runOnFx(() -> withSampler(store, sampler -> {
            SamplerLanguage current = SamplerLanguage.current();
            assertNull(store.get("language", null));
            sampler.chooseLanguage(current);
            assertSame(sampler.root, sampler.languageHost.getContent());
            assertEquals(current.locale.toLanguageTag(), store.get("language", null));
        }));
    }

    @Test
    public void commandsAndLanguageSelectionSurviveRestart() throws Exception {
        SamplerPreferenceStore store = new SamplerPreferenceStore();
        runOnFx(() -> {
            withSampler(store, sampler -> {
                sampler.run("Nord Dark");
                sampler.run("none");
                sampler.chooseLanguage(SamplerLanguage.TRADITIONAL_CHINESE);
                assertEquals("zh-TW", store.get("language", null));
                assertEquals(ShowcaseThemes.getCurrent().userAgentStylesheet(), store.get("theme", null));
                assertEquals("transition.none", store.get("transition", null));
            });
            withSampler(store, sampler -> {
                assertSame(SamplerLanguage.TRADITIONAL_CHINESE, SamplerLanguage.current());
                assertEquals("AtlantaFX — Nord Dark", ShowcaseThemes.getCurrent().label());
                assertNull(sampler.host.getAnimation());
                assertFalse(sampler.languageHost.isAnimated());
                assertEquals(Messages.msg("app.title"), sampler.stage.getTitle());
            });
        });
    }

    @Test
    public void modeSwitchPersistsTheVariantAcrossALanguageRebuild() throws Exception {
        SamplerPreferenceStore store = new SamplerPreferenceStore();
        runOnFx(() -> {
            withSampler(store, sampler -> {
                sampler.run("cards");
                sampler.chooseLanguage(SamplerLanguage.GERMAN);
                RunningSampler german = new RunningSampler(sampler.stage);
                RXSegmentedControl<?> mode = (RXSegmentedControl<?>) german.root.lookup(".theme-switcher > .rx-segmented-control");
                mode.selectIndex(0);
                assertEquals("AtlantaFX — Primer Light", ShowcaseThemes.getCurrent().label());
            });
            withSampler(store, sampler -> {
                assertSame(SamplerLanguage.GERMAN, SamplerLanguage.current());
                assertEquals("AtlantaFX — Primer Light", ShowcaseThemes.getCurrent().label());
                assertInstanceOf(AnimCards.class, sampler.host.getAnimation());
            });
        });
    }

    @Test
    public void staleKeysFallBackIndependently() throws Exception {
        SamplerPreferenceStore store = new SamplerPreferenceStore();
        store.put("language", "zh-TW");
        store.put("theme", "unlisted.css");
        store.put("transition", "transition.retired");
        runOnFx(() -> withSampler(store, sampler -> {
            assertSame(SamplerLanguage.TRADITIONAL_CHINESE, SamplerLanguage.current());
            assertEquals("AtlantaFX — Primer Dark", ShowcaseThemes.getCurrent().label());
            assertInstanceOf(AnimFade.class, sampler.host.getAnimation());
            assertEquals(Messages.msg("transition.tooltip", Messages.msg("transition.fade")),
                    ((Button) sampler.root.lookup(".transition-button")).getTooltip().getText());
        }));
    }

    // ==================== Helpers ====================

    private static SamplerEntry entry(String name) {
        return SamplerCatalog.entries().stream().filter(entry -> entry.name().equals(name)).findFirst().orElseThrow();
    }

    private static void withSampler(Consumer<RunningSampler> action) {
        withSampler(new SamplerPreferenceStore(), action);
    }

    private static void withSampler(SamplerPreferenceStore store, Consumer<RunningSampler> action) {
        try (SamplerLocale ignored = new SamplerLocale()) {
            RXSampler app = new RXSampler(new SamplerPreferences(store));
            app.init();
            Stage stage = new Stage();
            stage.setOpacity(0.0);
            try {
                app.start(stage);
                action.accept(new RunningSampler(stage));
            } finally {
                stage.hide();
            }
        }
    }

    /** Drives the palette of a started sampler with its keys. */
    private static final class RunningSampler {

        private final Stage stage;
        private final RXTransitionPane languageHost;
        private final RXOverlayPane root;
        private final SamplerNav nav;
        private final RXTransitionPane host;
        private RXCommandPalette palette;

        private RunningSampler(Stage stage) {
            this.stage = stage;
            languageHost = (RXTransitionPane) stage.getScene().getRoot();
            root = (RXOverlayPane) languageHost.getContent();
            BorderPane page = (BorderPane) root.getContent();
            nav = (SamplerNav) page.getLeft();
            host = (RXTransitionPane) page.lookup(".page-host");
            layout();
        }

        private void layout() {
            languageHost.applyCss();
            languageHost.layout();
        }

        private RXCommandPalette palette() {
            return palette;
        }

        private void chooseLanguage(SamplerLanguage language) {
            RXMenuButton menu = (RXMenuButton) root.lookup(".language-button");
            assertEquals(SamplerLanguage.ALL.stream().map(item -> item.label).toList(),
                    menu.getItems().stream().map(RXMenuItem::getText).toList());
            assertEquals(List.of(SamplerLanguage.current().label), menu.getItems().stream()
                    .filter(RXMenuItem::isSelected).map(RXMenuItem::getText).toList());
            menu.requestFocus();
            RXMenuItem option = menu.getItems().get(SamplerLanguage.ALL.indexOf(language));
            assertFalse(option.isKeepOpen());
            option.fire();
        }

        private void openPalette() {
            stage.getScene().getAccelerators().get(COMMAND_KEYS).run();
            layout();
            palette = (RXCommandPalette) root.lookup(".rx-command-palette");
            assertTrue(palette.isShowing());
        }

        private void type(String text) {
            ((TextField) palette.lookup(".query-field")).setText(text);
            layout();
        }

        private void key(KeyCode code) {
            stage.getScene().getFocusOwner().fireEvent(
                    new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false));
            layout();
        }

        private void run(String query) {
            openPalette();
            type(query);
            key(KeyCode.ENTER);
            assertFalse(palette.isShowing(), query);
        }

        private List<String> headings() {
            return palette.lookupAll(".rx-list-section-header-cell").stream()
                    .filter(Node::isVisible)
                    .sorted(Comparator.comparingDouble(cell -> cell.localToScene(0.0, 0.0).getY()))
                    .map(cell -> {
                        Region icon = assertInstanceOf(Region.class, cell.lookup(".command-heading > .icon"));
                        assertNotNull(icon.getShape());
                        return assertInstanceOf(Label.class, cell.lookup(".command-heading > .title")).getText();
                    })
                    .toList();
        }

        private List<String> titles() {
            return palette.lookupAll(".rx-list-cell").stream()
                    .filter(Node::isVisible)
                    .sorted(Comparator.comparingDouble(cell -> cell.localToScene(0.0, 0.0).getY()))
                    .map(cell -> cell.lookup(".title"))
                    .filter(RXHighlightTextView.class::isInstance)
                    .map(title -> ((RXHighlightTextView) title).getText())
                    .toList();
        }

        private String position() {
            return ((Label) root.lookup(".pager-position")).getText();
        }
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
        if (!latch.await(60, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (error[0] != null) {
            throw new AssertionError(error[0]);
        }
    }
}
