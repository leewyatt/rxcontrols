package io.github.leewyatt.rxcontrols;

import atlantafx.base.theme.CupertinoDark;
import atlantafx.base.theme.CupertinoLight;
import atlantafx.base.theme.Dracula;
import atlantafx.base.theme.NordDark;
import atlantafx.base.theme.NordLight;
import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import atlantafx.base.theme.Theme;
import io.github.leewyatt.rxcontrols.theme.RXAtlantaFXThemeBridge;
import javafx.application.Application;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Labeled;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Rectangle;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The sizes and colors {@link RXCommandPalette} gets from its stylesheet: a card that
 * keeps its place whatever is found, parts that grow with the font, rows that wrap in a
 * narrow window, and texts that can be read on the active row in every theme.
 */
class RXCommandPaletteStyleTest {

    private static final double SMALL_FONT = 12.0;
    private static final double LARGE_FONT = 22.0;
    // WCAG AA for normal text. The marked part of a title is a few letters of it, on the
    // highlight of the theme on top of its selection.
    private static final double TEXT_CONTRAST = 4.5;
    private static final double MARKED_CONTRAST = 3.0;
    // Enough to tell the row from the card without seeing colors.
    private static final double ROW_CONTRAST = 1.25;

    @BeforeAll
    static void start() throws InterruptedException {
        PulseTestSupport.startToolkit();
        Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
    }

    @AfterEach
    void restoreTheme() throws Exception {
        runFx(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    private static CommandPaletteTestSupport page(double fontSize) {
        CommandPaletteTestSupport page = new CommandPaletteTestSupport();
        page.root.setStyle("-fx-font-size: " + fontSize + "px;");
        RXCommand save = page.add("Save");
        save.setSection("File");
        save.setAccelerator(KeyCombination.valueOf("Ctrl+S"));
        save.setGraphic(new Rectangle(8, 8));
        RXCommand export = page.add("Export");
        export.setSection("File");
        export.setDisable(true);
        RXCommand theme = new RXCommand("Change theme", null);
        theme.setSection("View");
        theme.getChildren().addAll(page.command("Light"), page.command("Dark"));
        page.palette.getCommands().add(theme);
        return page;
    }

    // ==================== Sizes ====================

    @Test
    void paddingAndBorderIncreasePreferredSizeWithoutShrinkingTheList() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport plain = page(SMALL_FONT);
            plain.show();
            CommandPaletteTestSupport styled = page(SMALL_FONT);
            styled.palette.setStyle("-fx-padding: 12 18 16 24; -fx-border-color: black; -fx-border-width: 1;");
            styled.show();

            Insets insets = styled.palette.getInsets();
            assertAll(
                    () -> assertEquals(plain.palette.prefWidth(-1) + insets.getLeft() + insets.getRight(),
                            styled.palette.prefWidth(-1)),
                    () -> assertEquals(plain.palette.prefHeight(-1) + insets.getTop() + insets.getBottom(),
                            styled.palette.prefHeight(-1)),
                    () -> assertEquals(plain.list().getWidth(), styled.list().getWidth()),
                    () -> assertEquals(plain.list().getHeight(), styled.list().getHeight()));
        });
    }

    @Test
    void aListStylesheetGivesTheRowsNoCheckBoxes() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = page(SMALL_FONT);
            page.scene.getStylesheets().add("data:text/css,.rx-list-view { -rx-selection-visual-mode: checkbox; }");
            page.show();
            assertEquals(RXListView.SelectionVisualMode.ROW, page.list().getSelectionVisualMode());
            assertNull(page.list().lookup(".selection-indicator > .check-box"));
        });
    }

    @Test
    void theCardAndTheFieldStayInPlaceWhateverIsFound() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = page(SMALL_FONT);
            for (int i = 0; i < 40; i++) {
                page.add("Item " + i).setSection("File");
            }
            page.show();
            Bounds card = page.card().localToScene(page.card().getLayoutBounds());
            double fieldY = page.field().localToScene(0.0, 0.0).getY();
            for (String query : List.of("item 1", "save", "zzz")) {
                page.type(query);
                assertEquals(card, page.card().localToScene(page.card().getLayoutBounds()), query);
                assertEquals(fieldY, page.field().localToScene(0.0, 0.0).getY(), query);
            }
            page.type("theme");
            page.key(KeyCode.ENTER);
            assertEquals(card, page.card().localToScene(page.card().getLayoutBounds()));
            assertEquals(fieldY, page.field().localToScene(0.0, 0.0).getY(), 1.0);
        });
    }

    @Test
    void thePartsGrowWithTheFont() throws Exception {
        runFx(() -> {
            for (double font : List.of(SMALL_FONT, LARGE_FONT)) {
                CommandPaletteTestSupport page = page(font);
                page.show();
                assertSize(page.palette.lookup(".search-icon"), 1.166667 * font, 1.166667 * font);
                assertSize(page.cell("Change theme").lookup(".arrow"), 0.416667 * font, 0.666667 * font);
                assertEquals(28.0 * font, page.list().prefHeight(-1.0), 1.0);
                for (Node heading : page.list().lookupAll(".rx-list-section-header-cell")) {
                    if (heading.isVisible()) {
                        assertTrue(heading.getLayoutBounds().getHeight() >= heading.prefHeight(-1.0) - 1.0);
                    }
                }
                page.type("theme");
                page.key(KeyCode.ENTER);
                assertSize(page.backButton(), 2.0 * font, 2.0 * font);
                assertSize(page.backButton().getGraphic(), 0.583333 * font, 0.916667 * font);
            }
        });
    }

    private static void assertSize(Node node, double width, double height) {
        assertEquals(width, node.getLayoutBounds().getWidth(), 1.0, node.toString());
        assertEquals(height, node.getLayoutBounds().getHeight(), 1.0, node.toString());
    }

    @Test
    void aLongTextWrapsWhereTheWindowIsNarrow() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = page(SMALL_FONT);
            String text = "Reveal the file in the project tree of the window that had the focus before";
            page.palette.getCommands().get(0).setText(text);
            page.scene.getRoot().resize(300.0, 400.0);
            page.show();
            page.root.resize(300.0, 400.0);
            page.layout();
            Region title = (Region) page.cell(text).lookup(".title");
            assertTrue(title.getHeight() > 2.0 * SMALL_FONT);
            assertTrue(title.getHeight() >= title.prefHeight(title.getWidth()) - 1.0);
            assertTrue(page.cell(text).getHeight() >= title.getHeight());
            Node keys = page.cell(text).lookup(".accelerator");
            assertTrue(keys.getLayoutBounds().getWidth() >= keys.prefWidth(-1.0) - 1.0);
            assertTrue(page.card().getLayoutBounds().getWidth() <= 300.0);
        });
    }

    // ==================== Colors ====================

    @Test
    void theTextsOfTheActiveRowCanBeReadInEveryTheme() throws Exception {
        Map<String, Theme> themes = new LinkedHashMap<>();
        themes.put("Modena light", null);
        themes.put("Modena dark", null);
        for (Theme theme : List.of(new PrimerLight(), new PrimerDark(), new NordLight(), new NordDark(),
                new CupertinoLight(), new CupertinoDark(), new Dracula())) {
            themes.put(theme.getName(), theme);
        }
        List<String> problems = new ArrayList<>();
        runFx(() -> themes.forEach((name, theme) -> {
            Application.setUserAgentStylesheet(theme == null
                    ? Application.STYLESHEET_MODENA : theme.getUserAgentStylesheet());
            CommandPaletteTestSupport page = page(SMALL_FONT);
            if (name.equals("Modena dark")) {
                page.root.setStyle("-fx-base: #2b2b2b;");
            }
            if (theme != null) {
                RXAtlantaFXThemeBridge.install(page.scene);
            }
            page.show();
            page.type("dark");
            Color card = fill((Region) page.card(), Color.WHITE);
            Region cell = page.cell("Dark");
            Color active = fill(cell, card);
            RXHighlightTextView title = (RXHighlightTextView) cell.lookup(".title");
            Color titleFill = (Color) title.getTextFill();
            Color marked = over((Color) title.getHighlightFill(), active);
            check(problems, name + " active row", active, card, ROW_CONTRAST);
            check(problems, name + " title", over(titleFill, active), active, TEXT_CONTRAST);
            check(problems, name + " marked title", over(titleFill, marked), marked, MARKED_CONTRAST);
            check(problems, name + " path", over((Color) ((Labeled) cell.lookup(".path")).getTextFill(), active),
                    active, TEXT_CONTRAST);
        }));
        assertEquals(List.of(), problems);
    }

    private static void check(List<String> problems, String what, Color front, Color back, double least) {
        double contrast = contrast(front, back);
        if (contrast < least) {
            problems.add(what + ": " + contrast);
        }
    }

    private static Color fill(Region region, Color behind) {
        Color color = behind;
        for (BackgroundFill fill : region.getBackground().getFills()) {
            color = over(fill.getFill(), color);
        }
        return color;
    }

    private static Color over(Paint front, Color back) {
        Color color = (Color) front;
        return back.interpolate(Color.color(color.getRed(), color.getGreen(), color.getBlue()), color.getOpacity());
    }

    private static double contrast(Color a, Color b) {
        double first = luminance(a);
        double second = luminance(b);
        return (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
    }

    private static double luminance(Color color) {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
    }

    private static double linear(double channel) {
        return channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    @Test
    void onlyTheCardDrawsASurface() throws Exception {
        runFx(() -> {
            CommandPaletteTestSupport page = page(SMALL_FONT);
            page.show();
            for (String part : List.of(".query-field", ".rx-list-view", ".viewport", ".rx-list-section-header-cell")) {
                Region region = (Region) page.palette.lookup(part);
                assertTrue(region.getBackground().getFills().stream()
                        .allMatch(fill -> ((Color) fill.getFill()).getOpacity() == 0.0), part);
            }
            assertFalse(page.cell("Save").isRippleEnabled());
            assertFalse(page.cell("Save").isStateOverlayEnabled());
            // The word for why it cannot be chosen is not faded with the rest of the row.
            RXListCell<?> cell = page.cell("Export");
            assertEquals(1.0, cell.getOpacity());
            assertEquals(1.0, cell.lookup(".unavailable").getOpacity());
            assertTrue(cell.lookup(".title").getOpacity() < 1.0);
        });
    }
}
