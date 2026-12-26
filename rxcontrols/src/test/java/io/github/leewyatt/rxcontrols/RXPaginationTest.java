package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import io.github.leewyatt.rxcontrols.RXPagination.ItemRange;
import javafx.application.Platform;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the {@link RXPagination} control on its own: defaults, the model property, loading from
 * FXML, the display mode pseudo-classes, the CSS metadata and the default texts.
 */
public class RXPaginationTest {

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        try {
            Platform.startup(latch::countDown);
        } catch (IllegalStateException ex) {
            latch.countDown();
        }
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
    }

    @Test
    public void defaults() throws Exception {
        runOnFx(() -> {
            RXPagination bar = new RXPagination();
            assertTrue(bar.getStyleClass().contains("rx-pagination"));
            assertNotNull(bar.getModel());
            assertEquals(DisplayMode.FULL, bar.getDisplayMode());
            assertEquals(1, bar.getSiblingCount());
            assertEquals(1, bar.getBoundaryCount());
            assertFalse(bar.isTotalVisible());
            assertFalse(bar.isPageSizeSelectorVisible());
            assertFalse(bar.isPageJumperVisible());
            assertEquals(List.of(10, 20, 50, 100), bar.getPageSizeOptions());
            assertEquals("Previous page", bar.getPreviousButtonText());
            assertEquals("Next page", bar.getNextButtonText());
            assertEquals("Go to {0}", bar.getPageJumperText());
            assertEquals("Page", bar.getPageFieldAccessibleText());
            assertSame(RXPagination.DEFAULT_TOTAL_TEXT_FACTORY, bar.getTotalTextFactory());
            assertSame(RXPagination.DEFAULT_PAGE_SIZE_TEXT_FACTORY, bar.getPageSizeTextFactory());
            assertSame(RXPagination.DEFAULT_PAGE_TEXT_FACTORY, bar.getPageTextFactory());
            assertEquals(Set.of("full"), modePseudoClasses(bar));
        });
    }

    @Test
    public void theModelIsAPropertyThatAcceptsNull() throws Exception {
        runOnFx(() -> {
            RXPagination bar = new RXPagination();
            RXPaginationModel own = bar.getModel();
            assertNotNull(own, "a bar created without a model has one of its own");
            assertSame(bar, bar.modelProperty().getBean());
            assertEquals("model", bar.modelProperty().getName());

            RXPaginationModel other = new RXPaginationModel();
            bar.setModel(other);
            assertSame(other, bar.getModel());
            bar.setModel(null);
            assertNull(bar.getModel());
            assertNull(new RXPagination(null).getModel());
        });
    }

    @Test
    public void barsGivenOneModelShareItButNotTheirDisplayMode() throws Exception {
        runOnFx(() -> {
            RXPaginationModel model = new RXPaginationModel();
            RXPagination top = new RXPagination(model);
            RXPagination bottom = new RXPagination(model);
            bottom.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            assertSame(model, top.getModel());
            assertSame(model, bottom.getModel());
            assertEquals(DisplayMode.FULL, top.getDisplayMode(), "each bar keeps its own display mode");
        });
    }

    @Test
    public void fxmlSharesADefinedModelOrSetsUpANestedOne() throws Exception {
        String fxml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <?import io.github.leewyatt.rxcontrols.RXPagination?>
                <?import io.github.leewyatt.rxcontrols.RXPaginationModel?>
                <?import javafx.scene.layout.VBox?>
                <VBox xmlns:fx="http://javafx.com/fxml">
                    <fx:define>
                        <RXPaginationModel fx:id="pages" pageSize="20" totalItems="200"/>
                    </fx:define>
                    <RXPagination fx:id="top" model="$pages" styleClass="a, b"/>
                    <RXPagination fx:id="bottom" model="$pages" displayMode="COMPACT"/>
                    <RXPagination fx:id="nested">
                        <model>
                            <RXPaginationModel pageSize="50" totalItems="120"/>
                        </model>
                    </RXPagination>
                    <RXPagination fx:id="own"/>
                </VBox>
                """;
        runOnFx(() -> {
            FXMLLoader loader = new FXMLLoader();
            try {
                loader.load(new ByteArrayInputStream(fxml.getBytes(StandardCharsets.UTF_8)));
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
            Map<String, Object> namespace = loader.getNamespace();
            RXPaginationModel pages = (RXPaginationModel) namespace.get("pages");
            RXPagination top = (RXPagination) namespace.get("top");
            RXPagination bottom = (RXPagination) namespace.get("bottom");
            assertSame(pages, top.getModel());
            assertSame(pages, bottom.getModel());
            assertEquals(new RXPaginationModel.Snapshot(200, 20, 10, 0), pages.getSnapshot());
            assertEquals(DisplayMode.COMPACT, bottom.getDisplayMode());
            assertEquals(List.of("rx-pagination", "a", "b"), top.getStyleClass(),
                    "built by the no-argument constructor and setters");

            RXPagination nested = (RXPagination) namespace.get("nested");
            assertEquals(new RXPaginationModel.Snapshot(120, 50, 3, 0), nested.getModel().getSnapshot());

            RXPagination own = (RXPagination) namespace.get("own");
            assertNotNull(own.getModel());
            assertNotSame(pages, own.getModel());
        });
    }

    @Test
    public void eachDisplayModeHasOnePseudoClass() throws Exception {
        runOnFx(() -> {
            RXPagination bar = new RXPagination();
            bar.setDisplayMode(DisplayMode.COMPACT);
            assertEquals(Set.of("compact"), modePseudoClasses(bar));
            bar.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
            assertEquals(Set.of("compact-editable"), modePseudoClasses(bar));
            bar.setDisplayMode(null);
            assertEquals(Set.of("full"), modePseudoClasses(bar), "null counts as the default");
        });
    }

    @Test
    public void styleablePropertiesAreSettableInCss() throws Exception {
        runOnFx(() -> {
            List<String> names = RXPagination.getClassCssMetaData().stream()
                    .map(CssMetaData::getProperty).collect(Collectors.toList());
            assertTrue(names.containsAll(List.of("-rx-display-mode", "-rx-sibling-count", "-rx-boundary-count",
                    "-rx-total-visible", "-rx-page-size-selector-visible", "-rx-page-jumper-visible")), names::toString);

            RXPagination bar = new RXPagination();
            bar.setStyle("-rx-display-mode: compact-editable; -rx-sibling-count: 2; -rx-boundary-count: 3;"
                    + " -rx-total-visible: true; -rx-page-size-selector-visible: true; -rx-page-jumper-visible: true;");
            new Scene(new StackPane(bar));
            bar.applyCss();
            assertEquals(DisplayMode.COMPACT_EDITABLE, bar.getDisplayMode());
            assertEquals(2, bar.getSiblingCount());
            assertEquals(3, bar.getBoundaryCount());
            assertTrue(bar.isTotalVisible());
            assertTrue(bar.isPageSizeSelectorVisible());
            assertTrue(bar.isPageJumperVisible());
            assertEquals(Set.of("compact-editable"), modePseudoClasses(bar));
            for (CssMetaData<? extends Styleable, ?> metaData : bar.getCssMetaData()) {
                assertNotNull(metaData.getProperty());
            }
        });
    }

    @Test
    public void defaultTexts() {
        assertEquals("Total 0 items", RXPagination.DEFAULT_TOTAL_TEXT_FACTORY.apply(new ItemRange(0, 0, 0)));
        assertEquals("Total 1 item", RXPagination.DEFAULT_TOTAL_TEXT_FACTORY.apply(new ItemRange(1, 1, 1)));
        assertEquals("Total " + String.format("%,d", 1234) + " items",
                RXPagination.DEFAULT_TOTAL_TEXT_FACTORY.apply(new ItemRange(11, 20, 1234)));
        assertEquals("20 / page", RXPagination.DEFAULT_PAGE_SIZE_TEXT_FACTORY.apply(20));
        assertEquals("Page 5", RXPagination.DEFAULT_PAGE_TEXT_FACTORY.apply(5));
    }

    @Test
    public void defaultTextsAreTranslatedWhenTheBarIsCreated() throws Exception {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.SIMPLIFIED_CHINESE);
            runOnFx(() -> {
                RXPagination bar = new RXPagination();
                assertEquals("上一页", bar.getPreviousButtonText());
                assertEquals("跳至 {0} 页", bar.getPageJumperText());
                assertEquals("共 1,234 条", bar.getTotalTextFactory().apply(new ItemRange(11, 20, 1234)));

                Locale.setDefault(Locale.US);
                assertEquals("上一页", bar.getPreviousButtonText(), "a created bar keeps its texts");
                assertEquals("Page 5", bar.getPageTextFactory().apply(5), "a default factory looks up each call");
            });
        } finally {
            Locale.setDefault(original);
        }
    }

    // ==================== Helpers ====================

    private static Set<String> modePseudoClasses(RXPagination bar) {
        Set<String> modes = Set.of("full", "compact", "compact-editable");
        return bar.getPseudoClassStates().stream()
                .map(PseudoClass::getPseudoClassName)
                .filter(modes::contains)
                .collect(Collectors.toSet());
    }

    private static void runOnFx(Runnable action) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable throwable) {
                error.set(throwable);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(30, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
    }
}
