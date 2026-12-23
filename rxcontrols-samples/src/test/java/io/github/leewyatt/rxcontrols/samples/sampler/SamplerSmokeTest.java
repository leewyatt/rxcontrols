package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSidebar;
import io.github.leewyatt.rxcontrols.RXSidebarItem;
import io.github.leewyatt.rxcontrols.RXTitledPane;
import io.github.leewyatt.rxcontrols.samples.demo.RXSpeedDialDemo;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSpeedDialShowcase;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.application.Platform;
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
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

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

    /** The home entry comes first and no two entries share a name. */
    @Test
    public void catalogStartsWithHomeAndHasUniqueNames() {
        List<SamplerEntry> entries = SamplerCatalog.entries();
        assertTrue(entries.get(0).isHome());
        Set<String> names = new HashSet<>();
        for (SamplerEntry entry : entries) {
            assertTrue(names.add(entry.name()), "duplicate entry " + entry.name());
            assertTrue(entry.isHome() || !entry.variants().isEmpty());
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
            SamplerPage single = new SamplerPage(entry("RXBox"));
            assertEquals(Button.class, demoLauncher(single).getClass());
            single.dispose();

            SamplerEntry listView = entry("RXListView");
            SamplerPage several = new SamplerPage(listView);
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
            Locale original = Locale.getDefault();
            try {
                for (Locale locale : List.of(Locale.US, Locale.SIMPLIFIED_CHINESE, Locale.US)) {
                    Locale.setDefault(locale);
                    boolean english = locale.equals(Locale.US);
                    assertSegment("RXStreams", 1, english ? "1 s" : "1 秒");
                    assertSegment("RXTreeShowingProperty", 0, english ? "Live chart" : "实时图表");
                    SamplerPage page = new SamplerPage(entry("RXAccordion"));
                    try {
                        mount(page);
                        String question = english ? "How do I reset my password?" : "如何重置密码？";
                        assertTrue(page.lookupAll(".rx-titled-pane").stream()
                                .map(RXTitledPane.class::cast).anyMatch(pane -> question.equals(pane.getText())));
                    } finally {
                        page.dispose();
                    }
                }
            } finally {
                Locale.setDefault(original);
            }
        });
    }

    private static void assertSegment(String name, int index, String expected) {
        SamplerPage page = new SamplerPage(entry(name));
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
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.SIMPLIFIED_CHINESE);
            for (SamplerEntry entry : SamplerCatalog.entries()) {
                if (entry.isHome()) {
                    continue;
                }
                runOnFx(() -> {
                    SamplerPage page = new SamplerPage(entry);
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
        } finally {
            Locale.setDefault(original);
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
                        mount(new SamplerPage(entry));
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
            SamplerPage page = new SamplerPage(entry);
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
