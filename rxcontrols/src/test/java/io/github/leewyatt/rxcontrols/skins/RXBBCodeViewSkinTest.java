package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXBBCodeView;
import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.RXTitledPane;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeParser;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeTagContext;
import io.github.leewyatt.rxcontrols.utils.RXOS;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TitledPane;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Callback;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests what {@link RXBBCodeViewSkin} shows and how it reacts to the mouse and the keyboard: the nodes
 * of the blocks, which of them stay when the text changes, the selection across blocks, links,
 * concealed text, images, tags of the application, and what is left after the skin is gone.
 */
public class RXBBCodeViewSkinTest {

    private static final PseudoClass HOVER = PseudoClass.getPseudoClass("hover");
    private static final PseudoClass FAILED = PseudoClass.getPseudoClass("failed");
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");

    /**
     * Starts the JavaFX toolkit.
     *
     * @throws InterruptedException if the wait is interrupted
     */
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
        Platform.setImplicitExit(false);
    }

    // ==================== Support ====================

    private interface FxTask {
        void run() throws Exception;
    }

    private static void onFx(FxTask task) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                task.run();
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(20, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
    }

    private static RXBBCodeView show(RXBBCodeView view, double width) {
        VBox root = new VBox(view);
        root.setStyle("-fx-font-family: Arial;");
        new Scene(root, width, 600);
        layout(view);
        return view;
    }

    private static RXBBCodeView show(String content) {
        return show(new RXBBCodeView(content), 400);
    }

    private static void layout(Node node) {
        Parent root = node.getScene().getRoot();
        root.applyCss();
        root.layout();
    }

    private static List<Node> blocks(RXBBCodeView view) {
        return List.copyOf(((Parent) view.lookup(".blocks")).getChildrenUnmodifiable());
    }

    private static List<BBCodeFlow> flows(Node node) {
        List<BBCodeFlow> flows = new ArrayList<>();
        collectFlows(node, flows);
        return flows;
    }

    private static void collectFlows(Node node, List<BBCodeFlow> flows) {
        if (node instanceof BBCodeFlow flow) {
            flows.add(flow);
        }
        if (node instanceof Parent parent) {
            parent.getChildrenUnmodifiable().forEach(child -> collectFlows(child, flows));
        }
    }

    private static List<Text> runs(BBCodeFlow flow) {
        return flow.getChildren().stream().filter(Text.class::isInstance).map(Text.class::cast).toList();
    }

    private static String textOf(BBCodeFlow flow) {
        StringBuilder text = new StringBuilder();
        runs(flow).forEach(run -> text.append(run.getText()));
        return text.toString();
    }

    private static BBCodeFlow flowWith(RXBBCodeView view, String text) {
        return flows(view).stream().filter(flow -> textOf(flow).contains(text)).findFirst().orElseThrow();
    }

    /** Returns the middle of some text. */
    private static Point2D sceneMidOf(RXBBCodeView view, String text) {
        return scenePointOf(view, text, 0, text.length(), 0.5);
    }

    /** Returns the place in front of a character of some text; its length for the end. Left to right only. */
    private static Point2D sceneEdgeOf(RXBBCodeView view, String text, int offset) {
        return offset < text.length() ? scenePointOf(view, text, offset, offset + 1, 0)
                : scenePointOf(view, text, offset - 1, offset, 1);
    }

    private static Point2D scenePointOf(RXBBCodeView view, String text, int start, int end, double part) {
        BBCodeFlow flow = flowWith(view, text);
        int index = layoutIndexOf(flow, text);
        double minX = Double.MAX_VALUE;
        double maxX = 0;
        double minY = Double.MAX_VALUE;
        double maxY = 0;
        for (PathElement element : flow.rangeShape(index + start, index + end)) {
            if (element instanceof MoveTo move) {
                minX = Math.min(minX, move.getX());
                maxX = Math.max(maxX, move.getX());
                minY = Math.min(minY, move.getY());
                maxY = Math.max(maxY, move.getY());
            } else if (element instanceof LineTo line) {
                minX = Math.min(minX, line.getX());
                maxX = Math.max(maxX, line.getX());
                minY = Math.min(minY, line.getY());
                maxY = Math.max(maxY, line.getY());
            }
        }
        double x = minX + part * (maxX - minX);
        if (flow.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT) {
            // The shape counts from the right then
            x = flow.getWidth() - flow.getInsets().getRight() - x;
        } else {
            x += flow.getInsets().getLeft();
        }
        return flow.localToScene(x, flow.getInsets().getTop() + (minY + maxY) / 2);
    }

    // For the layout, a node that is not text is one character
    private static int layoutIndexOf(BBCodeFlow flow, String text) {
        StringBuilder all = new StringBuilder();
        for (Node child : flow.getChildren().stream().filter(Node::isManaged).toList()) {
            all.append(child instanceof Text run ? run.getText() : "\uFFFC");
        }
        return all.indexOf(text);
    }

    private static void mouse(EventType<MouseEvent> type, Node target, Point2D scene, int clicks, boolean shift,
                              boolean still) {
        Event.fireEvent(target, new MouseEvent(type, scene.getX(), scene.getY(), scene.getX(), scene.getY(),
                type == MouseEvent.MOUSE_MOVED ? MouseButton.NONE : MouseButton.PRIMARY, clicks, shift, false,
                false, false, type != MouseEvent.MOUSE_MOVED, false, false, false, false, still, null));
    }

    private static void press(Node target, Point2D scene, int clicks, boolean shift) {
        mouse(MouseEvent.MOUSE_PRESSED, target, scene, clicks, shift, true);
    }

    private static void click(Node target, Point2D scene) {
        press(target, scene, 1, false);
        mouse(MouseEvent.MOUSE_RELEASED, target, scene, 1, false, true);
        mouse(MouseEvent.MOUSE_CLICKED, target, scene, 1, false, true);
    }

    private static void drag(Node target, Point2D from, Point2D to) {
        press(target, from, 1, false);
        mouse(MouseEvent.MOUSE_DRAGGED, target, to, 1, false, false);
        mouse(MouseEvent.MOUSE_RELEASED, target, to, 1, false, false);
        mouse(MouseEvent.MOUSE_CLICKED, target, to, 1, false, false);
    }

    private static void key(Node target, KeyCode code, boolean shortcut) {
        boolean mac = RXOS.isMacOS();
        Event.fireEvent(target, new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, shortcut && !mac, false,
                shortcut && mac));
    }

    /** Returns the text that is drawn as selected, passage by passage. */
    private static List<Boolean> selected(RXBBCodeView view) {
        return flows(view).stream()
                .map(flow -> flow.lookup(".selection") instanceof Path path && !path.getElements().isEmpty())
                .toList();
    }

    // ==================== Blocks ====================

    @Test
    public void everyBlockHasItsNode() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("""
                    text
                    [h2]title[/h2]
                    [quote=Ada]said[/quote]
                    [code=java]int i;[/code]
                    [spoiler=End]secret[/spoiler]
                    [indent]deeper[/indent]
                    [list][*]a[*]b[/list]
                    [table][tr][th]h[/th][td colspan=2]c[/td][/tr][/table]
                    [hr]""");
            List<Node> blocks = blocks(view);
            assertEquals(9, blocks.size());
            assertTrue(blocks.get(0).getStyleClass().contains("paragraph"));
            assertTrue(blocks.get(1).getStyleClass().containsAll(List.of("heading", "h2")));
            assertTrue(blocks.get(2).getStyleClass().contains("quote"));
            assertEquals("Ada", textOf((BBCodeFlow) blocks.get(2).lookup(".author")));
            assertTrue(blocks.get(3).getStyleClass().contains("code-block"));
            assertEquals("java", ((Label) blocks.get(3).lookup(".language")).getText());
            assertEquals("End", ((RXTitledPane) blocks.get(4)).getText());
            assertTrue(blocks.get(5).getStyleClass().contains("indent"));
            assertEquals(2, blocks.get(6).lookupAll(".bullet").size());
            assertEquals(2, blocks.get(7).lookupAll(".cell").size());
            assertEquals(1, blocks.get(7).lookupAll(".cell.header").size());
            assertTrue(blocks.get(8).getStyleClass().contains("rule"));
            for (Node block : blocks) {
                assertTrue(block.getLayoutBounds().getHeight() > 0, block.getStyleClass().toString());
            }
        });
    }

    @Test
    public void formatsAreOnTheRuns() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("a[b]b[/b][i]c[/i][u]d[/u][s]e[/s][color=red]f[/color][size=20px]g[/size]"
                    + "[icode]h[/icode][mark=black]i[/mark]");
            view.setCodeFontFamily("Courier New");
            layout(view);
            List<Text> runs = runs(flows(view).get(0));
            double size = runs.get(0).getFont().getSize();
            assertEquals("Arial", runs.get(0).getFont().getFamily());
            assertEquals("Bold", runs.get(1).getFont().getStyle());
            assertEquals("Italic", runs.get(2).getFont().getStyle());
            assertTrue(runs.get(3).isUnderline());
            assertTrue(runs.get(4).isStrikethrough());
            assertEquals(Color.RED, runs.get(5).getFill());
            assertEquals(20, runs.get(6).getFont().getSize());
            assertEquals("Courier New", runs.get(7).getFont().getFamily());
            assertTrue(runs.get(7).getFont().getSize() < size);
            assertEquals(Color.WHITE, runs.get(8).getFill());
        });
    }

    private static RXBBCodeView showStyled(String content, String... rules) {
        RXBBCodeView view = new RXBBCodeView();
        view.setParser(BBCodeParser.builder().styleClasses(true).inlineStyles(true)
                .linkTag("user", "user", id -> "app:" + id).build());
        view.setContent(content);
        show(view, 400);
        setRules(view, rules);
        return view;
    }

    private static void setRules(RXBBCodeView view, String... rules) {
        view.getScene().getStylesheets().setAll("data:text/css;base64,"
                + Base64.getEncoder().encodeToString(String.join("\n", rules).getBytes(StandardCharsets.UTF_8)));
        layout(view);
    }

    @Test
    public void stylesOfTheTextAreCombinedWithItsFormats() throws Exception {
        onFx(() -> {
            RXBBCodeView view = showStyled("a[i][span=warn]b[/span][/i][span=warn]c[color=blue]d[/color][/span]"
                            + "[span=big]e[/span][span style=\"-fx-fill: green; -fx-underline: true\"]f[/span]"
                            + "[mark=yellow][span=warn]g[/span][/mark][sub][span=big]h[/span][/sub]",
                    ".warn { -fx-fill: red; -fx-font-weight: bold; } .big { -fx-font-size: 2em; }");
            BBCodeFlow flow = flows(view).get(0);
            // Not only when the rules are found for the first time
            for (String style : List.of("", "-fx-font-size: 20px;", "")) {
                view.setStyle(style);
                layout(view);
                List<Text> runs = runs(flow);
                double size = runs.get(0).getFont().getSize();
                assertEquals(List.of("Regular", "Bold Italic", "Bold", "Bold", "Regular", "Regular", "Bold", "Regular"),
                        runs.stream().map(run -> run.getFont().getStyle()).toList());
                assertEquals(List.of(Color.RED, Color.RED, Color.BLUE),
                        runs.subList(1, 4).stream().map(Text::getFill).toList());
                assertEquals(2 * size, runs.get(4).getFont().getSize(), 0.01);
                assertEquals(Color.GREEN, runs.get(5).getFill());
                assertTrue(runs.get(5).isUnderline());
                assertEquals(Color.RED, runs.get(6).getFill());
                assertTrue(runs.get(7).getFont().getSize() > size && runs.get(7).getTranslateY() > 0);
            }
            setRules(view, ".warn { -fx-strikethrough: true; }");
            assertEquals("Italic", runs(flow).get(1).getFont().getStyle());
            assertEquals(runs(flow).get(0).getFill(), runs(flow).get(1).getFill());
            assertTrue(runs(flow).get(1).isStrikethrough());
        });
    }

    @Test
    public void textWithAStyleWrapsAndIsSelectedLikeOther() throws Exception {
        onFx(() -> {
            RXBBCodeView view = showStyled("Before [span=warn]" + "word ".repeat(40) + "end[/span] after",
                    ".warn { -fx-font-weight: bold; }");
            BBCodeFlow flow = flows(view).get(0);
            assertTrue(flow.getHeight() > 3 * flow.firstLineHeight());
            assertTrue(flow.getWidth() <= 400);
            view.selectAll();
            assertEquals(view.getDocument().toPlainText(), view.getSelectedText());
        });
    }

    @Test
    public void linksCanHaveAStyleOfTheirOwn() throws Exception {
        onFx(() -> {
            RXBBCodeView view = showStyled("[user=1]Ada[/user] [url=http://a.org]b[/url] [url=http://a.org class=x]c[/url]",
                    ".user { -fx-fill: purple; } .user:hover { -fx-fill: red; } .x { -fx-font-weight: bold; }");
            view.setStyle("-rx-bbcode-link-color: lime;");
            layout(view);
            BBCodeFlow flow = flows(view).get(0);
            List<Text> links = runs(flow).stream().filter(run -> run.getStyleClass().contains("link")).toList();
            assertEquals(List.of(Color.PURPLE, Color.LIME, Color.LIME), links.stream().map(Text::getFill).toList());
            assertEquals("Bold", links.get(2).getFont().getStyle());
            mouse(MouseEvent.MOUSE_MOVED, flow, sceneMidOf(view, "Ada"), 0, false, true);
            layout(view);
            assertEquals(Color.RED, links.get(0).getFill());
            assertTrue(links.get(0).isUnderline());
        });
    }

    @Test
    public void aBlockWithALookIsAroundItsContent() throws Exception {
        onFx(() -> {
            RXBBCodeView view = showStyled("a[div=note]b\n\nc[/div][div style=\"-fx-padding: 30\"]d[/div]",
                    ".note { -fx-padding: 20px; -rx-on-surface: red; }");
            List<Node> blocks = blocks(view);
            assertEquals(20, ((Region) blocks.get(1)).getInsets().getLeft());
            assertEquals(30, ((Region) blocks.get(2)).getInsets().getLeft());
            assertEquals(2, flows(blocks.get(1)).size());
            assertEquals(Color.RED, runs(flowWith(view, "c")).get(0).getFill());
            assertEquals(runs(flowWith(view, "a")).get(0).getFill(), runs(flowWith(view, "d")).get(0).getFill());
            view.selectAll();
            assertEquals("a\n\nb\n\nc\n\nd", view.getSelectedText());
        });
    }

    @Test
    public void textWithCssThatMakesNoSenseIsShown() throws Exception {
        onFx(() -> {
            for (String css : List.of("}{", "-fx-fill", "-fx-fill: 3px", "-fx-font-size: x", "-fx-fill: -no-color", "/*")) {
                for (String tag : List.of("span", "div")) {
                    RXBBCodeView view = showStyled("[" + tag + " style=\"" + css + "\"]word[/" + tag + "]", "");
                    assertEquals("word", textOf(flows(view).get(0)), css);
                    assertTrue(view.getHeight() > 0);
                }
            }
        });
    }

    @Test
    public void theCopyButtonOfCodeHasRoomForItsIcons() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[code]a[/code][code=java]b[/code]");
            Set<Node> buttons = view.lookupAll(".rx-copy-button");
            assertEquals(2, buttons.size());
            for (int size = 10; size <= 24; size++) {
                view.setStyle("-fx-font-size: " + size + "px;");
                layout(view);
                for (Node node : buttons) {
                    Region button = (Region) node;
                    double inner = button.getWidth() - button.getInsets().getLeft() - button.getInsets().getRight();
                    for (String face : List.of(".copy-face", ".copied-face")) {
                        assertTrue(((Region) button.lookup(face)).prefWidth(-1) <= inner, face + " at " + size);
                    }
                    assertEquals("Copy", button.queryAccessibleAttribute(AccessibleAttribute.TEXT));
                }
            }
        });
    }

    @Test
    public void anIndentMovesTheTextInByItsLevel() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("a\n\n[indent]b[/indent][indent=3]c[/indent]");
            for (String style : List.of("", "-fx-font-size: 20px;")) {
                view.setStyle(style);
                layout(view);
                double[] x = flows(view).stream()
                        .mapToDouble(flow -> flow.localToScene(0, 0).getX() - view.localToScene(0, 0).getX()).toArray();
                assertTrue(x[1] > x[0]);
                assertEquals(3 * (x[1] - x[0]), x[2] - x[0], 1);
            }
        });
    }

    @Test
    public void whatIsBehindTheTextEndsWithTheLine() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[icode]" + "word ".repeat(40) + "end[/icode]");
            for (NodeOrientation orientation : NodeOrientation.values()) {
                view.setNodeOrientation(orientation);
                for (int width = 100; width < 200; width++) {
                    view.setMaxWidth(width);
                    layout(view);
                    BBCodeFlow flow = flows(view).get(0);
                    Bounds background = flow.lookup(".code-background").getBoundsInParent();
                    assertTrue(background.getMinX() >= -3 && background.getMaxX() <= width + 3, "at " + width);
                }
            }
        });
    }

    @Test
    public void textFollowsTheFontAndColorOfTheTheme() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("one\n[quote]two [b]three[/b][/quote]");
            view.setStyle("-fx-font: 20px Arial; -rx-on-surface: #123456;");
            layout(view);
            for (BBCodeFlow flow : flows(view)) {
                for (Text run : runs(flow)) {
                    assertEquals(20, run.getFont().getSize());
                    assertEquals(Color.web("#123456"), run.getFill());
                }
            }
        });
    }

    @Test
    public void markersAreRightAlignedOnTheFirstLine() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[list=1 start=9][*]nine[*][h1]ten[/h1][/list]");
            List<BBCodeFlow> flows = flows(blocks(view).get(0));
            assertEquals(List.of("9.", "10.", "nine", "ten"),
                    flows.stream().map(RXBBCodeViewSkinTest::textOf).toList());
            assertEquals(flows.get(1).getBoundsInParent().getMaxX(), flows.get(0).getBoundsInParent().getMaxX(), 0.01);
            Bounds ten = flows.get(3).localToScene(flows.get(3).getLayoutBounds());
            Bounds marker = flows.get(1).localToScene(flows.get(1).getLayoutBounds());
            assertTrue(marker.getMinY() > ten.getMinY() && marker.getMaxY() < ten.getMaxY());
        });
    }

    @Test
    public void itemsAreAsHighAsTheirTextAtEveryWidth() throws Exception {
        onFx(() -> {
            String words = "Some text that is long enough to wrap to more than one line in most places.";
            RXBBCodeView view = show("[quote=Ada][list=1][*][list][*]" + words + "[/list][/list][/quote]");
            for (int width = 120; width < 320; width++) {
                view.setMaxWidth(width);
                layout(view);
                BBCodeFlow flow = flowWith(view, "Some text");
                double bottom = flow.localToScene(flow.getLayoutBounds()).getMaxY();
                assertEquals(flow.prefHeight(flow.getWidth()), flow.getHeight(), 1, "at " + width);
                assertTrue(bottom <= view.localToScene(view.getLayoutBounds()).getMaxY() + 0.5, "at " + width);
            }
        });
    }

    @Test
    public void columnsShareTheWidthAndScrollWhenTheyCannot() throws Exception {
        onFx(() -> {
            String words = "many words that can wrap ".repeat(5);
            RXBBCodeView view = show("[table][tr][td]a[/td][td]" + words + "[/td][/tr][tr][td]b[/td][/tr][/table]");
            HorizontalScroller scroller = (HorizontalScroller) blocks(view).get(0);
            BBCodeTable table = (BBCodeTable) scroller.lookup(".table");
            ScrollBar scrollBar = (ScrollBar) scroller.lookup(".scroll-bar");
            assertFalse(scrollBar.isVisible());
            assertEquals(400, table.getWidth(), 0.01);
            assertEquals(4, table.getChildrenUnmodifiable().size());
            Region first = (Region) table.getChildrenUnmodifiable().get(0);
            Region second = (Region) table.getChildrenUnmodifiable().get(1);
            assertEquals(first.prefWidth(-1), first.getWidth(), 1);
            assertEquals(400, first.getWidth() + second.getWidth() + table.getInsets().getLeft(), 0.01);

            view.setPrefWidth(60);
            view.setMaxWidth(60);
            layout(view);
            assertTrue(scrollBar.isVisible());
            assertTrue(table.getWidth() > 60);
            assertTrue(scroller.getHeight() >= table.getHeight() + scrollBar.getHeight());
            assertTrue(scroller.scrollBy(10));
            assertEquals(-10, table.getTranslateX(), 0.01);
            assertFalse(view.getScene().getRoot().isNeedsLayout());
            assertEquals(Cursor.DEFAULT, scrollBar.getCursor());
            assertFalse(scroller.scrollBy(-20) && scroller.scrollBy(-20));
        });
    }

    @Test
    public void aCellIsNotWiderThanTheTable() throws Exception {
        onFx(() -> {
            String rows = "[tr][td]a[/td][td]b[/td][/tr][/table]";
            Region two = (Region) show("[table][tr][td colspan=2]title[/td][/tr]" + rows).lookup(".table");
            Region many = (Region) show("[table][tr][td colspan=100]title[/td][/tr]" + rows).lookup(".table");
            assertEquals(two.getWidth(), many.getWidth(), 0.01);
            assertEquals(3, many.getChildrenUnmodifiable().size());
        });
    }

    @Test
    public void shortRowsAreFilledWithOneCell() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[table][tr]" + "[td]a[/td]".repeat(6) + "[/tr]" + "[tr][td]b[/td][/tr]".repeat(9)
                    + "[/table]");
            Region table = (Region) view.lookup(".table");
            assertEquals(6 + 9 * 2, table.getChildrenUnmodifiable().size());
            Node filler = table.getChildrenUnmodifiable().get(7);
            assertEquals(table.getWidth(), filler.getBoundsInParent().getMaxX(), 0.01);
        });
    }

    @ParameterizedTest
    // Not all as deep as they can be: if each level doubles the time again, the test still ends
    @CsvSource(delimiter = '|', value = {"50|[quote]a", "50|[indent]a", "50|[div=x]a", "50|[table][tr][td]a",
            "20|[list][*]a", "21|[list][*][img]http://a.org/i.png[/img] [x]", "9|[list][*]a [quote=b]c",
            "8|[list][*]a [table][tr][td]b [quote]c"})
    public void blocksInBlocksAreLaidOutInTime(int count, String opening) throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView(opening.repeat(count));
            view.setParser(BBCodeParser.builder().inlineTag("x", BBCodeParser.Content.NONE).build());
            view.setImageFactory(source -> new WritableImage(30, 30));
            view.setTagFactory(context -> new Label("x"));
            assertTimeout(Duration.ofSeconds(1), () -> show(view, 400));
        });
    }

    @Test
    public void aListGrowsWithAnImageThatArrivesLater() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[list][*]a[list][*][x] b[/list][*]c[/list]");
            view.setParser(BBCodeParser.builder().inlineTag("x", BBCodeParser.Content.NONE).build());
            ImageView image = new ImageView();
            view.setTagFactory(context -> image);
            show(view, 400);
            double before = view.getHeight();
            image.setImage(new WritableImage(80, 80));
            layout(view);
            assertEquals(80, view.getHeight() - before, 20);
            assertTrue(sceneMidOf(view, "c").getY() > image.localToScene(image.getLayoutBounds()).getMaxY());
        });
    }

    @Test
    public void aTableGrowsWithItsContent() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[table][tr][td]a[/td][td][box][/td][/tr][/table]");
            Region box = new Region();
            view.setParser(BBCodeParser.builder().inlineTag("box", BBCodeParser.Content.NONE).build());
            view.setTagFactory(context -> box);
            show(view, 400);
            double before = view.getHeight();
            box.setMinHeight(100);
            layout(view);
            assertEquals(100, view.getHeight() - before, 20);
            Bounds bounds = box.localToScene(box.getLayoutBounds());
            assertTrue(view.localToScene(view.getLayoutBounds()).contains(bounds));
        });
    }

    @Test
    public void narrowTableStaysNarrow() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[table][tr][td]a[/td][td]b[/td][/tr][/table]");
            assertTrue(((Region) view.lookup(".table")).getWidth() < 100);
        });
    }

    @Test
    public void codeIsCopiedAsItIs() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[code]\nif (a[i]) {\n\treturn;\n}\n[/code]");
            RXCopyButton button = (RXCopyButton) view.lookup(".rx-copy-button");
            assertEquals("if (a[i]) {\n\treturn;\n}", button.getContentFactory().get().getString());
        });
    }

    @Test
    public void codeDoesNotWrap() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[code]\n" + "word ".repeat(100) + "\n[/code]");
            BBCodeFlow code = flows(view).get(0);
            assertTrue(code.getWidth() > 400);
            assertTrue(code.getHeight() < 2 * code.firstLineHeight() + 4);
        });
    }

    @Test
    public void placeholderIsShownWithoutContent() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView();
            Label placeholder = new Label("Nothing here");
            view.setPlaceholder(placeholder);
            show(view, 400);
            assertSame(view, placeholder.getParent());
            assertTrue(view.getHeight() >= placeholder.getHeight());
            view.setContent("text");
            assertNull(placeholder.getParent());
            assertFalse(placeholder.getStyleClass().contains("placeholder"));
            view.setContent("");
            assertSame(view, placeholder.getParent());
        });
    }

    // ==================== Updates ====================

    @Test
    public void onlyChangedBlocksGetNewNodes() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("one\n\ntwo\n\nthree");
            List<Node> before = blocks(view);

            view.setContent("one\n\ntwo\n\nthree and more");
            List<Node> appended = blocks(view);
            assertSame(before.get(0), appended.get(0));
            assertSame(before.get(1), appended.get(1));
            assertNotSame(before.get(2), appended.get(2));

            view.setContent("one\n\ninserted\n\ntwo\n\nthree and more");
            List<Node> inserted = blocks(view);
            assertEquals(4, inserted.size());
            assertSame(before.get(0), inserted.get(0));
            assertSame(before.get(1), inserted.get(2));
            assertSame(appended.get(2), inserted.get(3));

            view.setContent("two\n\nthree and more");
            assertEquals(List.of(before.get(1), appended.get(2)), blocks(view));
        });
    }

    @Test
    public void blocksBetweenTwoChangesKeepTheirNodes() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("one\n[spoiler=a]x[/spoiler]\nsame\n\nsame\n\nlast");
            List<Node> before = blocks(view);
            ((RXTitledPane) before.get(1)).setExpanded(true);
            layout(view);
            view.setContent("1\n[spoiler=a]x[/spoiler]\nsame\n\nsame\n\nsame\n\nend");
            layout(view);
            List<Node> after = blocks(view);
            assertEquals(6, after.size());
            assertEquals(before.subList(1, 4), after.subList(1, 4));
            assertTrue(((RXTitledPane) after.get(1)).isExpanded());
            press(after.get(4), after.get(4).localToScene(3, 5), 2, false);
            assertEquals("same", view.getSelectedText());
            assertEquals(1, selected(view).stream().filter(isSelected -> isSelected).count());
        });
    }

    @Test
    public void reusedBlocksKnowWhereTheyAreInTheText() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("two\n\nthree");
            view.setContent("one\n\ntwo\n\nthree");
            layout(view);
            press(flowWith(view, "three"), sceneMidOf(view, "three"), 2, false);
            assertEquals("three", view.getSelectedText());
            assertEquals(List.of(false, false, true), selected(view));
        });
    }

    @Test
    public void propertiesOfTheViewReachTheBlocks() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("one\n\n[spoiler]\nsecret\n[/spoiler]");
            view.setParagraphSpacing(30);
            view.setSpoilerTitle("Hidden");
            layout(view);
            List<Node> blocks = blocks(view);
            assertEquals(30, blocks.get(1).getLayoutY() - blocks.get(0).getLayoutY()
                    - ((Region) blocks.get(0)).getHeight(), 0.01);
            assertEquals("Hidden", ((RXTitledPane) blocks.get(1)).getText());
        });
    }

    // ==================== Selection ====================

    @Test
    public void selectionIsDrawnInEveryPassageItTouches() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("one\n\n[quote=Ada]two[/quote]\n[list][*]three[*]four[/list]");
            String text = view.getDocument().toPlainText();
            view.selectRange(1, text.indexOf("three") + 2);
            assertEquals(List.of(true, true, true, true, false), selected(view));
            view.deselect();
            assertEquals(List.of(false, false, false, false, false), selected(view));
        });
    }

    @Test
    public void draggingSelectsAcrossBlocks() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("first words\n\n[quote]quoted text[/quote]\nlast");
            BBCodeFlow flow = flowWith(view, "first");
            drag(flow, sceneEdgeOf(view, "words", 0).add(0, 1), sceneEdgeOf(view, "text", 0).add(0, 1));
            assertEquals("words\n\nquoted ", view.getSelectedText());
            drag(flowWith(view, "last"), sceneEdgeOf(view, "last", 4), sceneEdgeOf(view, "text", 0));
            assertEquals("text\n\nlast", view.getSelectedText());
            assertTrue(view.getAnchor() > view.getCaretPosition());
        });
    }

    @Test
    public void pressBetweenBlocksCountsForTheCloserOne() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("one\n\n[hr]\ntwo");
            view.setParagraphSpacing(40);
            show(view, 400);
            Node area = view.lookup(".blocks");
            Bounds one = flowWith(view, "one").localToScene(flowWith(view, "one").getLayoutBounds());
            press(area, new Point2D(390, one.getMaxY() + 5), 1, false);
            assertEquals(3, view.getCaretPosition());
            Bounds two = flowWith(view, "two").localToScene(flowWith(view, "two").getLayoutBounds());
            press(area, new Point2D(1, two.getMinY() - 5), 1, false);
            assertEquals(view.getLength() - 3, view.getCaretPosition());
            press(area, new Point2D(390, 590), 1, false);
            assertEquals(view.getLength(), view.getCaretPosition());
        });
    }

    @Test
    public void multipleClicksSelectAWordAndALine() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("one two[br]three [b]fo[/b]ur\n\nfive");
            BBCodeFlow flow = flowWith(view, "three");
            press(flow, sceneMidOf(view, "four"), 2, false);
            assertEquals("four", view.getSelectedText());
            press(flow, sceneMidOf(view, "four"), 3, false);
            assertEquals("three four", view.getSelectedText());
        });
    }

    @Test
    public void shiftClickExtendsTheSelection() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("one two three");
            BBCodeFlow flow = flows(view).get(0);
            press(flow, sceneEdgeOf(view, "two", 0), 1, false);
            press(flow, sceneEdgeOf(view, "three", 0), 1, true);
            assertEquals("two ", view.getSelectedText());
        });
    }

    @Test
    public void shortcutsSelectAndDeselect() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("one\n\ntwo");
            AtomicInteger escapes = new AtomicInteger();
            view.getParent().addEventHandler(KeyEvent.KEY_PRESSED, event -> escapes.incrementAndGet());
            key(view, KeyCode.A, true);
            assertEquals("one\n\ntwo", view.getSelectedText());
            key(view, KeyCode.ESCAPE, false);
            assertEquals("", view.getSelectedText());
            assertEquals(0, escapes.get());
            key(view, KeyCode.ESCAPE, false);
            assertEquals(1, escapes.get());
        });
    }

    @Test
    public void nothingIsSelectedWhenTheViewIsNotSelectable() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("one [url=https://a.org]two[/url]");
            view.setSelectable(false);
            show(view, 400);
            AtomicInteger presses = new AtomicInteger();
            AtomicInteger links = new AtomicInteger();
            view.getParent().addEventHandler(MouseEvent.MOUSE_PRESSED, event -> presses.incrementAndGet());
            view.setOnLinkActivated(event -> links.incrementAndGet());
            BBCodeFlow flow = flows(view).get(0);
            press(flow, sceneMidOf(view, "one"), 2, false);
            assertEquals("", view.getSelectedText());
            assertEquals(1, presses.get());
            key(view, KeyCode.A, true);
            assertEquals("", view.getSelectedText());
            assertNull(view.lookup(".blocks").getCursor());
            click(flow, sceneMidOf(view, "two"));
            assertEquals(1, links.get());
        });
    }

    @Test
    public void selectionWorksFromRightToLeft() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView(
                    "[b]one[/b] two \u05d0\u05d1\u05d2 three [url=https://a.org]four[/url]");
            view.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            show(view, 400);
            AtomicReference<String> link = new AtomicReference<>();
            view.setOnLinkActivated(event -> link.set(event.getHref()));
            BBCodeFlow flow = flows(view).get(0);
            for (String word : List.of("one", "two", "\u05d0\u05d1\u05d2", "three", "four")) {
                press(flow, sceneMidOf(view, word), 2, false);
                assertEquals(word, view.getSelectedText());
            }
            click(flow, sceneMidOf(view, "three"));
            assertNull(link.get());
            click(flow, sceneMidOf(view, "four"));
            assertEquals("https://a.org", link.get());
        });
    }

    @Test
    public void draggingBelowTheScrollPaneScrolls() throws Exception {
        AtomicReference<ScrollPane> pane = new AtomicReference<>();
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("line\n\n".repeat(100));
            ScrollPane scrollPane = new ScrollPane(view);
            scrollPane.setFitToWidth(true);
            pane.set(scrollPane);
            new Scene(new StackPane(scrollPane), 300, 200);
            layout(scrollPane);
            BBCodeFlow flow = flows(view).get(0);
            press(flow, sceneMidOf(view, "line"), 1, false);
            mouse(MouseEvent.MOUSE_DRAGGED, flow, new Point2D(100, 260), 1, false, false);
        });
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        AtomicReference<Double> value = new AtomicReference<>(0.0);
        while (value.get() == 0 && System.nanoTime() < deadline) {
            Thread.sleep(50);
            onFx(() -> value.set(pane.get().getVvalue()));
        }
        assertTrue(value.get() > 0);
        onFx(() -> {
            RXBBCodeView view = (RXBBCodeView) pane.get().getContent();
            assertTrue(view.getSelection().getLength() > 50);
            mouse(MouseEvent.MOUSE_RELEASED, flows(view).get(0), new Point2D(100, 260), 1, false, false);
        });
    }

    // ==================== Links and concealed text ====================

    @Test
    public void clickOnALinkActivatesIt() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("See [url=https://a.org]this [b]page[/b][/url] now");
            List<String> links = new ArrayList<>();
            view.setOnLinkActivated(event -> {
                assertSame(view, event.getView());
                links.add(event.getHref());
            });
            BBCodeFlow flow = flows(view).get(0);
            click(flow, sceneMidOf(view, "See"));
            assertEquals(List.of(), links);
            click(flow, sceneMidOf(view, "page"));
            assertEquals(List.of("https://a.org"), links);
            drag(flow, sceneEdgeOf(view, "this", 0), sceneMidOf(view, "page"));
            assertEquals(1, links.size());
            click(flow, new Point2D(390, sceneMidOf(view, "now").getY()));
            assertEquals(1, links.size());
        });
    }

    @Test
    public void aLinkInTextThatGrowsCanBeClicked() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[url=https://a.org]first[/url] and");
            List<String> links = new ArrayList<>();
            view.setOnLinkActivated(event -> links.add(event.getHref()));
            Point2D point = sceneMidOf(view, "first");
            press(flows(view).get(0), point, 1, false);
            view.setContent("[url=https://a.org]first[/url] and more");
            layout(view);
            clickedAround(view, point);
            assertEquals(List.of("https://a.org"), links);

            press(flows(view).get(0), point, 1, false);
            view.setContent("[url=https://b.org]other[/url] and more");
            layout(view);
            clickedAround(view, point);
            assertEquals(1, links.size());
        });
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "[ispoiler]Paris[/ispoiler]. More | 1",
            "[ispoiler]Tokyo[/ispoiler] | 0",
            "[ispoiler]Tokyo[/ispoiler]\\n\\n[ispoiler]Paris[/ispoiler] | 0",
            "[url=https://a.org]Paris[/url] | 0"})
    public void aClickShowsOnlyTheTextThatWasPressed(String newContent, int shown) throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[ispoiler]Paris[/ispoiler]");
            List<String> links = new ArrayList<>();
            view.setOnLinkActivated(event -> links.add(event.getHref()));
            Point2D point = sceneMidOf(view, "Paris");
            press(flows(view).get(0), point, 1, false);
            view.setContent(newContent.replace("\\n", "\n"));
            layout(view);
            int covers = view.lookupAll(".cover").size();
            clickedAround(view, point);
            assertEquals(shown, covers - view.lookupAll(".cover").size());
            assertEquals(List.of(), links);
        });
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "[img]https://a.org/1/p.png[/img] | [img]https://a.org/2/p.png[/img]",
            "Winner: [user]Alice[/user] | Winner: [user]Bruno[/user]",
            "[card=1][/card] | [card=2][/card]"})
    public void aClickShowsOnlyTheImageOrTagThatWasPressed(String content, String other) throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView();
            view.setParser(BBCodeParser.builder().inlineTag("user", BBCodeParser.Content.TEXT)
                    .inlineTag("card", BBCodeParser.Content.TEXT).build());
            view.setTagFactory(context -> new Label("Somebody"));
            view.setImageFactory(source -> new WritableImage(40, 20));
            show(view, 400);
            for (String next : List.of(content + "[/ispoiler]. More", other + "[/ispoiler]")) {
                view.setContent("[ispoiler]" + content + "[/ispoiler]");
                layout(view);
                BBCodeFlow flow = flows(view).get(0);
                Point2D point = flow.localToScene(8, flow.getHeight() / 2);
                press(flow, point, 1, false);
                view.setContent("[ispoiler]" + next);
                layout(view);
                clickedAround(view, point);
                assertEquals(next.contains("More") ? 0 : 1, view.lookupAll(".cover").size(), next);
            }
        });
    }

    // What JavaFX sends if the node of the press is gone: the event is for what is around both nodes
    private static void clickedAround(RXBBCodeView view, Point2D point) {
        Node target = view.lookup(".blocks");
        PickResult pick = new PickResult(flows(view).get(0), point.getX(), point.getY());
        Event.fireEvent(target, new MouseEvent(MouseEvent.MOUSE_CLICKED, point.getX(), point.getY(), point.getX(),
                point.getY(), MouseButton.PRIMARY, 1, false, false, false, false, false, false, false, false, false,
                true, pick));
    }

    @Test
    public void theViewKeepsTheFocusOfTextThatIsReplaced() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[spoiler=a]x[/spoiler]\n[url=https://a.org]link[/url]");
            show(view, 400);
            Button other = new Button("Stop");
            ((Pane) view.getParent()).getChildren().add(other);
            layout(view);
            Scene scene = view.getScene();
            runs(flowWith(view, "link")).get(0).requestFocus();
            view.setContent("[spoiler=a]x[/spoiler]\n[url=https://a.org]link[/url] and");
            assertSame(view, scene.getFocusOwner());

            Node title = view.lookupAll("*").stream().filter(Node::isFocusTraversable)
                    .filter(node -> !(node instanceof Text)).findFirst().orElseThrow();
            title.requestFocus();
            view.setContent("new\n[spoiler=a]x[/spoiler]\n[url=https://a.org]link[/url]");
            assertSame(title, scene.getFocusOwner());
            assertSame(scene, title.getScene());
            view.setSpoilerTitle("Other");
            assertSame(view, scene.getFocusOwner());

            other.requestFocus();
            view.setContent("text");
            assertSame(other, scene.getFocusOwner());
        });
    }

    @Test
    public void aDragEndsWhenTheTextBeforeItChanges() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("first\n\nthe [b]fast path is used");
            press(flows(view).get(1), sceneEdgeOf(view, "path", 0), 1, false);
            mouse(MouseEvent.MOUSE_DRAGGED, flows(view).get(1), sceneEdgeOf(view, "used", 0), 1, false, false);
            assertEquals("path is ", view.getSelectedText());
            view.setContent("first\n\nthe [b]fast[/b] path is used");
            layout(view);
            assertEquals("", view.getSelectedText());
            mouse(MouseEvent.MOUSE_DRAGGED, flows(view).get(1), sceneEdgeOf(view, "used", 3), 1, false, false);
            assertEquals("", view.getSelectedText());
        });
    }

    @Test
    public void aDragFromTheBeginningEndsWhenItsTextChanges() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("Tom: noon");
            press(flows(view).get(0), sceneEdgeOf(view, "Tom", 0), 1, false);
            mouse(MouseEvent.MOUSE_DRAGGED, flows(view).get(0), sceneEdgeOf(view, "noon", 0), 1, false, false);
            view.setContent("Tom: noon or later");
            layout(view);
            mouse(MouseEvent.MOUSE_DRAGGED, flows(view).get(0), sceneEdgeOf(view, "or", 0), 1, false, false);
            assertEquals("Tom: noon ", view.getSelectedText());
            view.setContent("Amy: ready\n\nTom: noon or later");
            layout(view);
            mouse(MouseEvent.MOUSE_DRAGGED, flows(view).get(0), sceneEdgeOf(view, "ready", 0), 1, false, false);
            assertEquals("", view.getSelectedText());
        });
    }

    @Test
    public void hoverStaysWhenOtherTextChanges() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[url=https://a.org]link[/url]\n\ntext");
            BBCodeFlow flow = flows(view).get(0);
            mouse(MouseEvent.MOUSE_MOVED, flow, sceneMidOf(view, "link"), 0, false, true);
            view.setContent("[url=https://a.org]link[/url]\n\ntext and more");
            assertEquals(Cursor.HAND, flow.getCursor());
            assertTrue(runs(flow).get(0).getPseudoClassStates().contains(HOVER));
        });
    }

    @Test
    public void hoverMarksTheWholeLink() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("See [url=https://a.org]this [b]page[/b][/url] now");
            BBCodeFlow flow = flows(view).get(0);
            List<Text> runs = runs(flow);
            mouse(MouseEvent.MOUSE_MOVED, flow, sceneMidOf(view, "page"), 0, false, true);
            assertEquals(Cursor.HAND, flow.getCursor());
            assertEquals(List.of(false, true, true, false),
                    runs.stream().map(run -> run.getPseudoClassStates().contains(HOVER)).toList());
            mouse(MouseEvent.MOUSE_MOVED, flow, sceneMidOf(view, "now"), 0, false, true);
            assertNull(flow.getCursor());
            assertTrue(runs.stream().noneMatch(run -> run.getPseudoClassStates().contains(HOVER)));
        });
    }

    @Test
    public void textLinksAreUnderlinedByDefault() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[h2][url=https://a.org]Heading[/url][/h2]\n"
                    + "See [url=https://a.org]this [b]page[/b][/url] or https://b.org");
            List<String> underlined = flows(view).stream().flatMap(flow -> runs(flow).stream())
                    .filter(Text::isUnderline).map(Text::getText).toList();
            assertEquals(List.of("Heading", "this ", "page", "https://b.org"), underlined);
        });
    }

    @Test
    public void aLinkWithItsOwnFormatLeavesOthersAlone() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[url=https://a.org][color=red][u]red[/u][/color][/url] "
                    + "[url=https://b.org]plain[/url]");
            setRules(view, ".link { -fx-underline: false; } .link:hover { -fx-underline: true; }");
            view.setStyle("-rx-bbcode-link-color: lime;");
            layout(view);
            BBCodeFlow flow = flows(view).get(0);
            Text red = runs(flow).get(0);
            Text plain = runs(flow).get(2);
            assertEquals(Color.RED, red.getFill());
            assertEquals(Color.LIME, plain.getFill());
            for (String text : List.of("red", "plain")) {
                mouse(MouseEvent.MOUSE_MOVED, flow, sceneMidOf(view, text), 0, false, true);
                layout(view);
                assertTrue(red.isUnderline());
                assertEquals(text.equals("plain"), plain.isUnderline());
            }
        });
    }

    @Test
    public void linksAreTabStopsThatReactToKeys() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("See [url=https://a.org]this [b]page[/b][/url] and https://b.org");
            List<String> links = new ArrayList<>();
            view.setOnLinkActivated(event -> links.add(event.getHref()));
            List<Text> stops = runs(flows(view).get(0)).stream().filter(Node::isFocusTraversable).toList();
            assertEquals(List.of("this ", "https://b.org"), stops.stream().map(Text::getText).toList());
            assertEquals("this page", stops.get(0).getAccessibleText());
            key(stops.get(0), KeyCode.ENTER, false);
            key(stops.get(1), KeyCode.SPACE, false);
            assertEquals(List.of("https://a.org", "https://b.org"), links);
        });
    }

    @Test
    public void concealedTextIsShownByTheFirstClick() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("It was [ispoiler]the [url=https://a.org]butler[/url][/ispoiler].");
            AtomicInteger links = new AtomicInteger();
            view.setOnLinkActivated(event -> links.incrementAndGet());
            BBCodeFlow flow = flows(view).get(0);
            assertNotNull(flow.lookup(".cover"));
            assertEquals(List.of(true, false, false, true), drawnRuns(flow));
            click(flow, sceneMidOf(view, "butler"));
            assertNull(flow.lookup(".cover"));
            assertEquals(List.of(true, true, true, true), drawnRuns(flow));
            assertEquals(0, links.get());
            click(flow, sceneMidOf(view, "butler"));
            assertEquals(1, links.get());
        });
    }

    private static List<Boolean> drawnRuns(BBCodeFlow flow) {
        return runs(flow).stream().map(RXBBCodeViewSkinTest::isDrawn).toList();
    }

    private static boolean isDrawn(Node node) {
        return node.getClip() == null;
    }

    @Test
    public void aConcealedLinkIsNoTabStop() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("It was [ispoiler]the [url=https://a.org]butler[/url][/ispoiler].");
            AtomicInteger links = new AtomicInteger();
            view.setOnLinkActivated(event -> links.incrementAndGet());
            BBCodeFlow flow = flows(view).get(0);
            assertEquals(List.of("the "), tabStops(flow));
            key(runs(flow).get(1), KeyCode.ENTER, false);
            assertEquals(List.of("butler"), tabStops(flow));
            assertEquals(AccessibleRole.HYPERLINK, runs(flow).get(2).getAccessibleRole());
            assertEquals(0, links.get());
            key(runs(flow).get(2), KeyCode.ENTER, false);
            assertEquals(1, links.get());
        });
    }

    @Test
    public void aLinkAtTheBeginningOfConcealedTextIsForTheSecondKey() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[ispoiler][url=https://a.org]butler[/url][/ispoiler].");
            AtomicInteger links = new AtomicInteger();
            view.setOnLinkActivated(event -> links.incrementAndGet());
            Text run = runs(flows(view).get(0)).get(0);
            assertEquals(AccessibleRole.BUTTON, run.getAccessibleRole());
            key(run, KeyCode.ENTER, false);
            assertTrue(isDrawn(run));
            assertEquals(0, links.get());
            assertEquals(AccessibleRole.HYPERLINK, run.getAccessibleRole());
            key(run, KeyCode.ENTER, false);
            assertEquals(1, links.get());
        });
    }

    @Test
    public void aConcealedNodeOfTheApplicationIsShownWithItsLink() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[ispoiler]see [url=https://a.org][x][/url][/ispoiler]");
            view.setParser(BBCodeParser.builder().inlineTag("x", BBCodeParser.Content.NONE).build());
            Label label = new Label("x");
            view.setTagFactory(context -> label);
            List<String> links = new ArrayList<>();
            view.setOnLinkActivated(event -> links.add(event.getHref()));
            show(view, 400);
            assertFalse(label.isVisible());
            for (int i = 0; i < 2; i++) {
                assertEquals(List.of(), links);
                click(label, label.localToScene(3, 5));
                assertTrue(label.isVisible());
            }
            assertEquals(List.of("https://a.org"), links);
        });
    }

    @Test
    public void aLinkIsATabStopWhereItCanBeSeen() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[url=https://a.org][ispoiler]Rosebud[/ispoiler] read[/url]");
            AtomicInteger links = new AtomicInteger();
            view.setOnLinkActivated(event -> links.incrementAndGet());
            BBCodeFlow flow = flows(view).get(0);
            assertEquals(List.of("Rosebud", " read"), tabStops(flow));
            Text link = runs(flow).get(1);
            assertEquals(" read", link.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            key(link, KeyCode.ENTER, false);
            assertEquals(1, links.get());
            assertNotNull(flow.lookup(".cover"));
            key(runs(flow).get(0), KeyCode.ENTER, false);
            assertNull(flow.lookup(".cover"));
            assertEquals(List.of(" read"), tabStops(flow));
            assertEquals("Rosebud read", link.queryAccessibleAttribute(AccessibleAttribute.TEXT));
        });
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "[ispoiler]Rosebud[/ispoiler]&#32;",
            "[ispoiler]Rosebud[/ispoiler]&nbsp;",
            "[ispoiler]Rosebud[/ispoiler] [ispoiler]Kane[/ispoiler]",
            "[ispoiler][user]Kane[/user][/ispoiler] [ispoiler]Rosebud[/ispoiler]"})
    public void aSpaceIsNotEnoughToSeeALink(String content) throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[url=https://a.org]" + content.replace("&#32;", " ")
                    .replace("&nbsp;", "\u00a0") + "[/url] end");
            view.setParser(BBCodeParser.builder().inlineTag("user", BBCodeParser.Content.TEXT).build());
            view.setTagFactory(context -> new Label(context.getTag().text()));
            show(view, 400);
            BBCodeFlow flow = flows(view).get(0);
            assertEquals(List.of(), linkStops(flow));
            while (flow.lookup(".cover") != null) {
                Bounds cover = flow.lookup(".cover").localToScene(flow.lookup(".cover").getLayoutBounds());
                click(flow, new Point2D(cover.getCenterX(), cover.getCenterY()));
                layout(view);
            }
            assertEquals(1, linkStops(flow).size());
        });
    }

    private static List<Node> linkStops(BBCodeFlow flow) {
        return flow.getChildren().stream().filter(Node::isFocusTraversable)
                .filter(node -> node.getAccessibleRole() == AccessibleRole.HYPERLINK).toList();
    }

    @Test
    public void theContentOfATagIsConcealedOnce() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("It was [ispoiler][user]the [b]butler[/b][/user][/ispoiler]"
                    + "[user] or [ispoiler]Bob[/ispoiler][/user]");
            view.setParser(BBCodeParser.builder().inlineTag("user", BBCodeParser.Content.MARKUP).build());
            view.setTagFactory(BBCodeTagContext::getContent);
            show(view, 400);
            BBCodeFlow flow = flows(view).get(0);
            assertEquals(2, view.lookupAll(".cover").size());
            // Not the one in the second tag
            Node path = flow.getChildren().stream().filter(node -> node.getStyleClass().contains("cover"))
                    .findFirst().orElseThrow();
            Bounds cover = path.localToScene(path.getLayoutBounds());
            click(flow, new Point2D(cover.getMinX() + 3, cover.getCenterY()));
            assertEquals(1, view.lookupAll(".cover").size());
            assertTrue(isDrawn(runs(flowWith(view, "butler")).get(1)));
            assertFalse(isDrawn(runs(flowWith(view, "Bob")).get(1)));
        });
    }

    @Test
    public void theNodesOfTheApplicationTellTheirName() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("Due [abbr]ETA[/abbr], by [ispoiler][abbr]Bob[/abbr][/ispoiler]");
            view.setParser(BBCodeParser.builder().inlineTag("abbr", BBCodeParser.Content.TEXT).build());
            view.setTagFactory(context -> {
                if (context.getTag().text().equals("ETA")) {
                    context.getContent().setAccessibleText("time of arrival");
                }
                return context.getContent();
            });
            view.setSpoilerTitle("Hidden");
            show(view, 400);
            BBCodeFlow flow = flows(view).get(0);
            assertEquals("Due time of arrival, by Hidden", flow.queryAccessibleAttribute(AccessibleAttribute.TEXT));
        });
    }

    @Test
    public void assistiveTechnologiesDoNotTellWhatIsConcealed() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("It was [ispoiler]the [b]butler[/b] [x] "
                    + "[img alt=Map]https://a.org/1.png[/img][/ispoiler] [url=https://a.org]see [b]more[/b][/url]");
            view.setParser(BBCodeParser.builder().inlineTag("x", BBCodeParser.Content.NONE).build());
            view.setTagFactory(context -> new Label("Bob"));
            view.setImageFactory(source -> new WritableImage(20, 20));
            view.setSpoilerTitle("Hidden");
            show(view, 600);
            BBCodeFlow flow = flows(view).get(0);
            assertEquals("It was Hidden see more", flow.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals("Hidden", runs(flow).get(1).queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals("", runs(flow).get(2).queryAccessibleAttribute(AccessibleAttribute.TEXT));
            key(runs(flow).get(1), KeyCode.ENTER, false);
            assertEquals("It was the butler Bob Map see more", flow.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertEquals("the ", runs(flow).get(1).queryAccessibleAttribute(AccessibleAttribute.TEXT));
        });
    }

    private static List<String> tabStops(BBCodeFlow flow) {
        return runs(flow).stream().filter(Node::isFocusTraversable).map(Text::getText).toList();
    }

    @Test
    public void theOpacityOfAStyleIsNotThatOfTheCover() throws Exception {
        onFx(() -> {
            RXBBCodeView view = showStyled("[ispoiler][span=hint]hidden[/span][/ispoiler]", ".hint{-fx-opacity:0.6;}");
            BBCodeFlow flow = flows(view).get(0);
            assertFalse(isDrawn(runs(flow).get(0)));
            click(flow, sceneMidOf(view, "hidden"));
            layout(view);
            assertTrue(isDrawn(runs(flow).get(0)));
            assertEquals(0.6, runs(flow).get(0).getOpacity(), 0.001);
        });
    }

    @Test
    public void anImageCanBeALinkForTheKeyboard() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("a [url=https://b.org][img alt=Map]https://a.org/1.png[/img][/url]"
                    + " [ispoiler][img alt=End]https://a.org/2.png[/img][/ispoiler]");
            view.setImageFactory(source -> new WritableImage(20, 20));
            List<String> links = new ArrayList<>();
            view.setOnLinkActivated(event -> links.add(event.getHref()));
            show(view, 400);
            List<Node> images = flows(view).get(0).getChildren().stream().filter(BBCodeImage.class::isInstance).toList();
            Node link = images.get(0);
            assertTrue(link.isFocusTraversable());
            assertEquals(AccessibleRole.HYPERLINK, link.getAccessibleRole());
            assertEquals("Map", link.getAccessibleText());
            key(link, KeyCode.ENTER, false);
            link.executeAccessibleAction(AccessibleAction.FIRE);
            assertEquals(List.of("https://b.org", "https://b.org"), links);

            Node concealed = images.get(1);
            assertFalse(isDrawn(concealed));
            key(concealed, KeyCode.ENTER, false);
            assertTrue(isDrawn(concealed));
            assertFalse(concealed.isFocusTraversable());
            press(link, link.localToScene(18, 10), 1, false);
            assertEquals("a Map".length(), view.getCaretPosition());
        });
    }

    @Test
    public void aLinkCanReplaceTheContent() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[url=https://a.org]next[/url]");
            view.setOnLinkActivated(event -> view.setContent("page two"));
            click(flows(view).get(0), sceneMidOf(view, "next"));
            layout(view);
            assertEquals("page two", textOf(flows(view).get(0)));
        });
    }

    // ==================== Context menu ====================

    @Test
    public void contextMenuKnowsTheLink() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("some text and [url=https://a.org]link[/url]");
            Stage stage = new Stage();
            stage.setScene(new Scene(new StackPane(view), 400, 200));
            stage.show();
            try {
                layout(view);
                requestContextMenu(view, sceneMidOf(view, "some"));
                ContextMenu menu = shownMenu();
                assertEquals(List.of(true, false, true), menu.getItems().stream().map(MenuItem::isVisible).toList());
                assertTrue(menu.getItems().get(0).isDisable());
                menu.getItems().get(2).fire();
                assertEquals("some text and link", view.getSelectedText());

                requestContextMenu(view, sceneMidOf(view, "link"));
                assertEquals(List.of(true, true, true), menu.getItems().stream().map(MenuItem::isVisible).toList());
                assertFalse(menu.getItems().get(0).isDisable());
                press(flows(view).get(0), sceneMidOf(view, "some"), 1, false);
                assertFalse(menu.isShowing());
            } finally {
                stage.hide();
            }
        });
    }

    private static void requestContextMenu(RXBBCodeView view, Point2D scene) {
        BBCodeFlow flow = flows(view).get(0);
        Point2D local = flow.sceneToLocal(scene);
        Point2D screen = flow.localToScreen(local);
        Event.fireEvent(flow, new ContextMenuEvent(ContextMenuEvent.CONTEXT_MENU_REQUESTED, scene.getX(),
                scene.getY(), screen.getX(), screen.getY(), false, null));
    }

    private static ContextMenu shownMenu() {
        return Window.getWindows().stream().filter(ContextMenu.class::isInstance).map(ContextMenu.class::cast)
                .findFirst().orElseThrow();
    }

    // ==================== Spoilers ====================

    @Test
    public void spoilerIsFilledWhenItIsOpened() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("one\n\n[spoiler=End]\ntwo [img]https://a.org/b.png[/img]\n[/spoiler]\nthree");
            AtomicInteger loads = new AtomicInteger();
            view.setImageFactory(source -> {
                loads.incrementAndGet();
                return new WritableImage(10, 10);
            });
            layout(view);
            assertEquals(2, flows(view).size());
            assertEquals(0, loads.get());
            view.selectAll();
            RXTitledPane pane = (RXTitledPane) blocks(view).get(1);
            pane.setAnimated(false);
            pane.setExpanded(true);
            layout(view);
            assertEquals(1, loads.get());
            assertEquals(List.of(true, true, true), selected(view));
            press(flowWith(view, "two"), sceneMidOf(view, "two"), 2, false);
            assertEquals("two", view.getSelectedText());
            press(flowWith(view, "three"), sceneMidOf(view, "three"), 2, false);
            assertEquals("three", view.getSelectedText());
        });
    }

    @Test
    public void pressOnTheTitleOfASpoilerIsNotForTheSelection() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("one\n\n[spoiler=End]\ntwo\n[/spoiler]");
            view.selectRange(0, 3);
            Node header = view.lookup(".spoiler > .header");
            press(header, header.localToScene(5, 5), 1, false);
            assertEquals("one", view.getSelectedText());
        });
    }

    // ==================== Images ====================

    @Test
    public void imagesFitTheTextAndTheLimits() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[img]https://a.org/wide.png[/img]");
            view.setImageFactory(source -> new WritableImage(800, 200));
            show(view, 400);
            Region image = (Region) view.lookup(".image");
            assertEquals(400, image.getWidth(), 0.5);
            assertEquals(100, image.getHeight(), 0.5);
            view.setMaxImageHeight(50);
            layout(view);
            image = (Region) view.lookup(".image");
            assertEquals(200, image.getWidth(), 0.5);
            assertEquals(50, image.getHeight(), 0.5);
            view.setContent("[img=100x40]https://a.org/wide.png[/img]");
            layout(view);
            image = (Region) view.lookup(".image");
            assertEquals(100, image.getWidth(), 0.5);
            assertEquals(40, image.getHeight(), 0.5);
        });
    }

    @Test
    public void nodesOfAnotherSizeStayOnTheirLine() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("above\n\n[img]https://a.org/wide.png[/img]\n\n[box]");
            Region box = new Region();
            box.setMinSize(10, 10);
            view.setImageFactory(source -> new WritableImage(800, 200));
            view.setParser(BBCodeParser.builder().inlineTag("box", BBCodeParser.Content.NONE).build());
            view.setTagFactory(context -> box);
            show(view, 400);
            view.setMaxWidth(200);
            box.setMinSize(50, 50);
            layout(view);
            Node image = view.lookup(".image");
            assertEquals(50, image.getLayoutBounds().getHeight(), 0.5);
            assertEquals(0, image.getBoundsInParent().getMinY(), 0.5);
            assertEquals(0, box.getBoundsInParent().getMinY(), 0.5);
        });
    }

    @Test
    public void aWideImageInAScrollPaneNeedsNoMoreLayoutInTheEnd() throws Exception {
        onFx(() -> {
            for (String content : List.of("%s", "[list][*]%s[/list]", "[quote]%s[/quote]",
                    "[table][tr][td]%s[/table]")) {
                RXBBCodeView view = new RXBBCodeView("line\n\n".repeat(20)
                        + content.formatted("[img]https://a.org/wide.png[/img]"));
                view.setImageFactory(source -> new WritableImage(800, 200));
                ScrollPane scrollPane = new ScrollPane(view);
                scrollPane.setFitToWidth(true);
                new Scene(scrollPane, 420, 300);
                for (int i = 0; i < 4; i++) {
                    layout(scrollPane);
                }
                assertFalse(scrollPane.isNeedsLayout(), content);
                assertTrue(view.lookup(".image").getLayoutBounds().getWidth() <= view.getWidth(), content);
            }
        });
    }

    @Test
    public void aMissingImageInATagOfATableShowsItsDescription() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[table][tr][td][badge][img]https://a.org/some-cat.png[/img][/badge]"
                    + "[/td][td]second[/td][/tr][/table]");
            view.setImageFactory(source -> null);
            view.setParser(BBCodeParser.builder().inlineTag("badge", BBCodeParser.Content.MARKUP).build());
            view.setTagFactory(context -> new StackPane(context.getContent()));
            show(view, 400);
            Label label = (Label) view.lookup(".image > .label");
            assertEquals("some-cat.png", label.getText());
            assertTrue(label.getWidth() >= label.prefWidth(-1) - 0.5);
        });
    }

    @Test
    public void aMissingImageShowsItsDescription() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[img alt=\"A cat\"]https://a.org/1.png[/img] "
                    + "[img]https://a.org/x/dog.png?s=1[/img]");
            view.setImageFactory(source -> null);
            show(view, 400);
            Set<Node> images = view.lookupAll(".image");
            assertEquals(2, images.size());
            assertTrue(images.stream().allMatch(image -> image.getPseudoClassStates().contains(FAILED)));
            assertEquals(List.of("A cat", "dog.png"),
                    images.stream().map(image -> ((Label) image.lookup(".label")).getText()).toList());
            // The image itself has it as its name
            assertTrue(images.stream().allMatch(image ->
                    ((List<?>) image.queryAccessibleAttribute(AccessibleAttribute.CHILDREN)).isEmpty()));
        });
    }

    @Test
    public void anImageIsLoadedOnceWhileTheTextContainsIt() throws Exception {
        onFx(() -> {
            List<String> loads = new ArrayList<>();
            RXBBCodeView view = new RXBBCodeView("a [img]https://a.org/1.png[/img]");
            view.setImageFactory(source -> {
                loads.add(source);
                return new WritableImage(10, 10);
            });
            show(view, 400);
            view.setContent("a [img]https://a.org/1.png[/img] and [img]https://a.org/1.png[/img] more");
            assertEquals(1, loads.size());
            view.setContent("a");
            view.setContent("a [img]https://a.org/1.png[/img]");
            assertEquals(2, loads.size());
        });
    }

    @Test
    public void anImageIsOneStepOfTheSelection() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("ab[img alt=smile]https://a.org/1.png[/img]cd");
            view.setImageFactory(source -> new WritableImage(16, 16));
            show(view, 400);
            assertEquals("absmilecd", view.getDocument().toPlainText());
            BBCodeFlow flow = flows(view).get(0);
            Node image = view.lookup(".image");
            Bounds bounds = image.localToScene(image.getLayoutBounds());
            drag(flow, new Point2D(bounds.getMinX() + 1, bounds.getCenterY()),
                    new Point2D(bounds.getMaxX() - 1, bounds.getCenterY()));
            assertEquals("smile", view.getSelectedText());
            assertTrue(image.getPseudoClassStates().contains(SELECTED));
            press(flow, sceneEdgeOf(view, "cd", 1), 1, false);
            assertEquals(8, view.getCaretPosition());
            assertFalse(image.getPseudoClassStates().contains(SELECTED));
        });
    }

    @Test
    public void aSmileyIsInTheMiddleOfTheLine() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("ab [img]https://a.org/1.png[/img]");
            view.setImageFactory(source -> new WritableImage(16, 16));
            show(view, 400);
            Region image = (Region) view.lookup(".image");
            Text text = runs(flows(view).get(0)).get(0);
            assertEquals(VPos.BASELINE, text.getTextOrigin());
            double baseline = text.getBoundsInParent().getMinY() + text.getBaselineOffset();
            assertTrue(image.getBoundsInParent().getMaxY() > baseline);
        });
    }

    // ==================== Tags of the application ====================

    @Test
    public void tagFactoryCreatesTheNodesOfOwnTags() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("Hi [emoji=tada] there\n[note]\nsome [b]bold[/b] text\n[/note]");
            view.setParser(BBCodeParser.builder().inlineTag("emoji", BBCodeParser.Content.NONE)
                    .blockTag("note", BBCodeParser.Content.MARKUP).build());
            view.setTagFactory(context -> {
                if (context.getTag().name().equals("emoji")) {
                    Label label = new Label(context.getTag().value());
                    label.getStyleClass().add("emoji");
                    return label;
                }
                StackPane note = new StackPane(context.getContent());
                note.getStyleClass().add("note");
                return note;
            });
            show(view, 400);
            assertEquals("tada", ((Label) blocks(view).get(0).lookup(".emoji")).getText());
            Node note = blocks(view).get(1);
            assertTrue(note.getStyleClass().contains("note"));
            press(flowWith(view, "bold"), sceneMidOf(view, "bold"), 2, false);
            assertEquals("bold", view.getSelectedText());
        });
    }

    @Test
    public void tagsWithAFactoryOfTheirOwnNeedNoTagFactory() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("Hi [emoji=tada] [smiley=wave]\n[note]some [b]bold[/b] text[/note]");
            view.setParser(BBCodeParser.builder()
                    .inlineTag("emoji", BBCodeParser.Content.NONE, context -> new Label(context.getTag().value()))
                    .alias("smiley", "emoji")
                    .blockTag("note", BBCodeParser.Content.MARKUP, context -> new StackPane(context.getContent()))
                    .build());
            show(view, 400);
            assertEquals(List.of("tada", "wave"), labels(view));
            assertTrue(blocks(view).get(1) instanceof StackPane);
            press(flowWith(view, "bold"), sceneMidOf(view, "bold"), 2, false);
            assertEquals("bold", view.getSelectedText());
        });
    }

    @Test
    public void theFactoryOfATagGoesBeforeTheTagFactory() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[own] [other] [none]text[/none]");
            List<String> asked = new ArrayList<>();
            view.setTagFactory(context -> {
                asked.add(context.getTag().name());
                return new Label("from the view");
            });
            BBCodeParser.Builder builder = BBCodeParser.builder()
                    .inlineTag("own", BBCodeParser.Content.NONE, context -> new Label("from the tag"))
                    .inlineTag("other", BBCodeParser.Content.NONE)
                    .inlineTag("none", BBCodeParser.Content.TEXT, context -> null);
            view.setParser(builder.build());
            show(view, 400);
            assertEquals(List.of("from the tag", "from the view"), labels(view));
            assertEquals(List.of("other"), asked);
            assertTrue(textOf(flows(view).get(0)).endsWith("text"));

            // Added again, a tag has nothing left of the one before, not even through its alias
            view.setParser(builder.alias("mine", "own").inlineTag("own", BBCodeParser.Content.NONE).build());
            layout(view);
            assertEquals(List.of("from the view", "from the view"), labels(view));
        });
    }

    @Test
    public void onlyOtherFactoriesCreateTheNodesAnew() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[x]\n[spoiler]text[/spoiler]");
            Callback<BBCodeTagContext, Node> first = context -> new Label("first");
            view.setParser(BBCodeParser.builder().inlineTag("x", BBCodeParser.Content.NONE, first).build());
            show(view, 400);
            ((RXTitledPane) blocks(view).get(1)).setExpanded(true);
            List<Node> before = blocks(view);

            view.setParser(BBCodeParser.builder().inlineTag("x", BBCodeParser.Content.NONE, first)
                    .autoLinks(false).build());
            layout(view);
            assertEquals(before, blocks(view));
            assertTrue(((RXTitledPane) blocks(view).get(1)).isExpanded());

            view.setParser(BBCodeParser.builder()
                    .inlineTag("x", BBCodeParser.Content.NONE, context -> new Label("second")).build());
            layout(view);
            assertEquals(List.of("second"), labels(view));

            view.setParser(BBCodeParser.builder().inlineTag("x", BBCodeParser.Content.NONE).build());
            layout(view);
            assertEquals(List.of(), labels(view));
        });
    }

    @Test
    public void aParserThatAddsTagsCreatesEachNodeOnce() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[own] [other]\n[note]text[/note]");
            List<String> created = new ArrayList<>();
            Callback<BBCodeTagContext, Node> factory = context -> {
                created.add(context.getTag().name());
                return new Label();
            };
            view.setTagFactory(factory);
            show(view, 400);
            view.setParser(BBCodeParser.builder().inlineTag("own", BBCodeParser.Content.NONE, factory)
                    .inlineTag("other", BBCodeParser.Content.NONE)
                    .blockTag("note", BBCodeParser.Content.MARKUP, factory).build());
            assertEquals(List.of("own", "other", "note"), created);
        });
    }

    @Test
    public void otherFactoriesAlsoReplaceTheNodesOfBlocksThatStayTheSame() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[same]\n\n[added]");
            view.setParser(BBCodeParser.builder()
                    .inlineTag("same", BBCodeParser.Content.NONE, context -> new Label("first")).build());
            show(view, 400);
            assertEquals(List.of("first"), labels(view));

            List<String> created = new ArrayList<>();
            Callback<BBCodeTagContext, Node> second = context -> {
                created.add(context.getTag().name());
                return new Label("second");
            };
            view.setParser(BBCodeParser.builder().inlineTag("same", BBCodeParser.Content.NONE, second)
                    .inlineTag("added", BBCodeParser.Content.NONE, second).build());
            layout(view);
            assertEquals(List.of("second", "second"), labels(view));
            assertEquals(List.of("same", "added"), created);
        });
    }

    private static List<String> labels(RXBBCodeView view) {
        return flows(view).stream().flatMap(flow -> flow.getChildren().stream()).filter(Label.class::isInstance)
                .map(node -> ((Label) node).getText()).toList();
    }

    @Test
    public void aTextOfTheApplicationMovesTheLinkBehindIt() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[user]7[/user] [url=https://a.org]link[/url]");
            view.setParser(BBCodeParser.builder().inlineTag("user", BBCodeParser.Content.TEXT).build());
            Text name = new Text("Contributor");
            view.setTagFactory(context -> name);
            List<String> links = new ArrayList<>();
            view.setOnLinkActivated(event -> links.add(event.getHref()));
            show(view, 400);
            BBCodeFlow flow = flows(view).get(0);
            for (String value : List.of("Contributor", "", "Ada")) {
                links.clear();
                name.setText(value);
                layout(view);
                if (!value.isEmpty()) {
                    click(flow, sceneMidOf(view, value));
                }
                assertEquals(List.of(), links);
                click(flow, sceneMidOf(view, "link"));
                assertEquals(List.of("https://a.org"), links);
            }
            press(flow, sceneMidOf(view, "link"), 2, false);
            assertEquals("link", view.getSelectedText());
            name.setManaged(false);
            layout(view);
            click(flow, sceneEdgeOf(view, "link", 0).add(1, 0));
            assertEquals(2, links.size());
        });
    }

    @Test
    public void plainTextOfABlockTagIsSelected() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("above\n[raw]some [b]text[/raw]\nbelow");
            view.setParser(BBCodeParser.builder().blockTag("raw", BBCodeParser.Content.TEXT).build());
            show(view, 400);
            press(flowWith(view, "some"), sceneMidOf(view, "some"), 2, false);
            assertEquals("some", view.getSelectedText());
            press(flowWith(view, "below"), sceneMidOf(view, "below"), 2, false);
            assertEquals("below", view.getSelectedText());
            view.selectAll();
            assertEquals(List.of(true, true, true), selected(view));

            view.setTagFactory(context -> new Label(context.getTag().text()));
            layout(view);
            press(flowWith(view, "below"), sceneMidOf(view, "below"), 2, false);
            assertEquals("below", view.getSelectedText());
        });
    }

    @Test
    public void ownTagsWithoutANodeShowTheirContent() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("a [x]b [i]c[/i][/x] d\n[note]\nblock\n[/note]");
            view.setParser(BBCodeParser.builder().inlineTag("x", BBCodeParser.Content.MARKUP)
                    .blockTag("note", BBCodeParser.Content.MARKUP).build());
            show(view, 400);
            assertEquals("a b c d", textOf(flows(view).get(0)));
            assertEquals("block", textOf(flows(view).get(1)));
        });
    }

    @Test
    public void aFocusableNodeOfTheApplicationGetsItsOwnPresses() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("some text [ask]");
            Button button = new Button("Answer");
            view.setParser(BBCodeParser.builder().inlineTag("ask", BBCodeParser.Content.NONE).build());
            view.setTagFactory(context -> button);
            show(view, 400);
            view.selectRange(0, 4);
            // The filter of a node that does not consume what it handles
            StackPane child = new StackPane();
            button.setGraphic(child);
            press(button, button.localToScene(3, 3), 1, false);
            assertEquals("some", view.getSelectedText());
        });
    }

    @Test
    public void textInAPaneOfTheApplicationIsSelectedButNotInAButton() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[pane]\ninside\n[/pane]\n[button]\npress\n[/button]");
            view.setParser(BBCodeParser.builder().blockTag("pane", BBCodeParser.Content.MARKUP)
                    .blockTag("button", BBCodeParser.Content.MARKUP).build());
            view.setTagFactory(context -> context.getTag().name().equals("pane")
                    ? new TitledPane("Title", context.getContent()) : new Button("", context.getContent()));
            show(view, 400);
            press(flowWith(view, "inside"), sceneMidOf(view, "inside"), 2, false);
            assertEquals("inside", view.getSelectedText());
            press(flowWith(view, "press"), sceneMidOf(view, "press"), 2, false);
            assertEquals("inside", view.getSelectedText());
        });
    }

    @Test
    public void aTagThatIsAPathCanBeSelected() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("[star]five[/star]");
            view.setParser(BBCodeParser.builder().inlineTag("star", BBCodeParser.Content.TEXT).build());
            view.setTagFactory(context -> new Path(new MoveTo(0, 0), new LineTo(10, 10)));
            show(view, 400);
            view.selectAll();
            assertEquals(List.of(true), selected(view));
        });
    }

    // ==================== Life cycle ====================

    @Test
    public void aRemovedSkinLeavesNothingBehind() throws Exception {
        onFx(() -> {
            RXBBCodeView view = new RXBBCodeView("one [url=https://a.org]two[/url]");
            Label placeholder = new Label("Nothing");
            view.setPlaceholder(placeholder);
            show(view, 400);
            BBCodeFlow flow = flows(view).get(0);
            Point2D link = sceneMidOf(view, "two");
            AtomicInteger links = new AtomicInteger();
            view.setOnLinkActivated(event -> links.incrementAndGet());
            view.setSkin(null);
            assertTrue(view.getChildrenUnmodifiable().isEmpty());
            click(flow, link);
            assertEquals(0, links.get());
            view.setContent("");
            view.setContent("three");
            key(view, KeyCode.A, true);
            assertEquals("", view.getSelectedText());

            view.selectAll();
            view.setSkin(new RXBBCodeViewSkin(view));
            layout(view);
            assertEquals("three", textOf(flows(view).get(0)));
            assertEquals(List.of(true), selected(view));
        });
    }

    @Test
    public void fontOfCodeCanBeChanged() throws Exception {
        onFx(() -> {
            RXBBCodeView view = show("[code]a[/code]");
            Font platform = runs(flows(view).get(0)).get(0).getFont();
            assertFalse(platform.getFamily().equals("Arial"));
            view.setCodeFontFamily("Arial");
            layout(view);
            assertEquals("Arial", runs(flows(view).get(0)).get(0).getFont().getFamily());
        });
    }
}
