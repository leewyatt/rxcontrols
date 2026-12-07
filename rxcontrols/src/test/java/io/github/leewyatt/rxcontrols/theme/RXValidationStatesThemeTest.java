package io.github.leewyatt.rxcontrols.theme;

import atlantafx.base.theme.PrimerLight;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXChipInput;
import io.github.leewyatt.rxcontrols.RXDatePicker;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTextField;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * The "Validation states" section of the theme: the colors a field's frame
 * resolves to under {@code :rx-invalid} and {@code :rx-warning}, in Modena and
 * under the AtlantaFX bridge, for a JavaFX text field inside an RX container,
 * the RX input families and a message label. Also pins the documented limit
 * that a JavaFX control outside every RX container gets no frame color.
 */
class RXValidationStatesThemeTest {

    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("rx-invalid");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("rx-warning");
    private static final PseudoClass DANGER = PseudoClass.getPseudoClass("danger");
    private static final Color DANGER_COLOR = Color.web("#f56c6c");
    private static final Color WARNING_COLOR = Color.web("#e6a23c");

    @BeforeAll
    static void startToolkit() throws InterruptedException {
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

    @Test
    void aTextFieldInsideAnRxContainerTakesTheDangerAndWarningColors() throws Exception {
        List<Color> edges = onFx(() -> {
            TextField plain = new TextField();
            TextField invalid = marked(new TextField(), INVALID);
            TextField warning = marked(new TextField(), WARNING);
            styled(new RXOverlayPane(new VBox(plain, invalid, warning)));
            return List.of(edge(plain), edge(invalid), edge(warning));
        });
        assertNotEquals(DANGER_COLOR, edges.get(0));
        assertEquals(DANGER_COLOR, edges.get(1));
        assertEquals(WARNING_COLOR, edges.get(2));
    }

    @Test
    void aTextFieldOutsideEveryRxContainerKeepsItsOwnFrame() throws Exception {
        List<Color> edges = onFx(() -> {
            TextField plain = new TextField();
            TextField invalid = marked(new TextField(), INVALID);
            styled(new VBox(plain, invalid));
            return List.of(edge(plain), edge(invalid));
        });
        assertEquals(edges.get(0), edges.get(1));
    }

    @Test
    void rxInputsAnywhereTakeTheDangerColor() throws Exception {
        List<Color> edges = onFx(() -> {
            RXTextField field = marked(new RXTextField(), INVALID);
            RXDatePicker picker = marked(new RXDatePicker(), INVALID);
            styled(new VBox(field, picker));
            return List.of(edge(field), edge(picker));
        });
        assertEquals(List.of(DANGER_COLOR, DANGER_COLOR), edges);
    }

    @Test
    void theChipsOfAnInvalidChipInputKeepTheirOutline() throws Exception {
        List<Paint> paints = onFx(() -> {
            RXChipInput<String> plain = new RXChipInput<>();
            plain.getChips().add("java");
            RXChipInput<String> invalid = marked(new RXChipInput<>(), INVALID);
            invalid.getChips().add("java");
            styled(new VBox(plain, invalid));
            return List.of(edge(invalid), chipOutline(plain), chipOutline(invalid));
        });
        assertEquals(DANGER_COLOR, paints.get(0));
        assertEquals(paints.get(1), paints.get(2));
    }

    @Test
    void theMaterialCheckBoxOutlineAndTheMaterialFieldLinesFollowTheMarks() throws Exception {
        List<Paint> paints = onFx(() -> {
            RXCheckBox checkBox = marked(new RXCheckBox("Accept"), INVALID);
            RXMaterialTextField field = marked(new RXMaterialTextField(), WARNING);
            styled(new VBox(checkBox, field));
            Region box = (Region) checkBox.lookup(".box");
            Region line = (Region) field.lookup(".activation-line");
            return List.of(box.getBackground().getFills().get(1).getFill(),
                    line.getBackground().getFills().get(0).getFill());
        });
        assertEquals(List.of(DANGER_COLOR, WARNING_COLOR), paints);
    }

    @Test
    void aMessageLabelTakesTheTextColorOfItsMark() throws Exception {
        List<Paint> fills = onFx(() -> {
            Label error = marked(new Label("Enter a user name"), INVALID);
            Label warning = marked(new Label("Short"), WARNING);
            styled(new RXOverlayPane(new VBox(error, warning)));
            return List.of(error.getTextFill(), warning.getTextFill());
        });
        assertEquals(List.of(DANGER_COLOR, WARNING_COLOR), fills);
    }

    @Test
    void underAtlantaFxTheMarksUseTheThemesDangerColor() throws Exception {
        List<Color> edges = onFx(() -> {
            Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
            try {
                TextField reference = marked(new TextField(), DANGER);
                TextField plain = new TextField();
                TextField invalid = marked(new TextField(), INVALID);
                RXDatePicker picker = marked(new RXDatePicker(), INVALID);
                RXChipInput<String> chips = marked(new RXChipInput<>(), INVALID);
                RXOverlayPane root = new RXOverlayPane(new VBox(reference, plain, invalid, picker, chips));
                Scene scene = new Scene(root, 300, 300);
                RXAtlantaFXThemeBridge.install(scene);
                root.applyCss();
                root.layout();
                return List.of(edge(reference), edge(plain), edge(invalid), edge(picker), edge(chips));
            } finally {
                Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            }
        });
        Color danger = edges.get(0);
        assertNotEquals(danger, edges.get(1));
        assertEquals(List.of(danger, danger, danger), edges.subList(2, 5));
    }

    // ==================== Helpers ====================

    private static <T extends Node> T marked(T node, PseudoClass mark) {
        node.pseudoClassStateChanged(mark, true);
        return node;
    }

    private static void styled(Region root) {
        new Scene(root, 300, 300);
        root.applyCss();
        root.layout();
    }

    /** The outermost background layer's color, or the last stop of its gradient. */
    private static Color edge(Region region) {
        Paint fill = region.getBackground().getFills().get(0).getFill();
        if (fill instanceof LinearGradient gradient) {
            return gradient.getStops().get(gradient.getStops().size() - 1).getColor();
        }
        return (Color) fill;
    }

    private static Paint chipOutline(RXChipInput<?> input) {
        Region chip = (Region) input.lookup(".rx-chip");
        return chip.getBorder().getStrokes().get(0).getTopStroke();
    }

    private static <T> T onFx(Callable<T> task) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                result.set(task.call());
            } catch (Throwable t) {
                error.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(10, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (error.get() != null) {
            throw new AssertionError(error.get());
        }
        return result.get();
    }
}
