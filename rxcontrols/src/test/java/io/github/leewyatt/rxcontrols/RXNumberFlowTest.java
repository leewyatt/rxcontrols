package io.github.leewyatt.rxcontrols;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Pos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.FieldPosition;
import java.text.NumberFormat;
import java.text.ParsePosition;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.stream.Collectors;

import static io.github.leewyatt.rxcontrols.PulseTestSupport.onFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.runFx;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.show;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.startToolkit;
import static io.github.leewyatt.rxcontrols.PulseTestSupport.waitPulses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests what {@link RXNumberFlow} shows for its value and format, at rest, while it is
 * moving and after it was interrupted.
 */
public class RXNumberFlowTest {

    @BeforeAll
    static void start() throws InterruptedException {
        startToolkit();
    }

    // ==================== Value and text ====================

    @Test
    void showsTheFormattedValue() throws Exception {
        runFx(() -> {
            RXNumberFlow flow = new RXNumberFlow(1234.5);
            flow.setNumberFormat(NumberFormat.getCurrencyInstance(Locale.US));
            layout(flow);
            assertEquals("$1,234.50", flow.getText());
            assertEquals("$1,234.50", drawn(flow));

            flow.setNumberFormat(null);
            assertEquals("1234.5", drawn(flow));

            flow.setValue(null);
            assertEquals("", flow.getText());
            assertEquals("", drawn(flow));
        });
    }

    @Test
    void followsAnyNumericProperty() throws Exception {
        runFx(() -> {
            RXNumberFlow flow = new RXNumberFlow();
            flow.setNumberFormat(null);
            IntegerProperty count = new SimpleIntegerProperty(7);
            flow.valueProperty().bind(count);
            count.set(8);
            assertEquals("8", flow.getText());

            ObjectProperty<BigDecimal> price = new SimpleObjectProperty<>(new BigDecimal("0.10"));
            flow.valueProperty().bind(price);
            assertEquals("0.10", flow.getText());
        });
    }

    @Test
    void isOneTextForAssistiveTechnology() throws Exception {
        runFx(() -> {
            RXNumberFlow flow = new RXNumberFlow(42);
            layout(flow);
            flow.setValue(43);
            assertEquals("43", flow.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            flow.setAccessibleText("43 visitors");
            assertEquals("43 visitors", flow.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            for (Node text : flow.lookupAll(".text")) {
                assertEquals(AccessibleRole.NODE, text.getAccessibleRole(), "a digit is not read on its own");
            }
        });
    }

    // ==================== Layout ====================

    @Test
    void takesTheHeightAndBaselineOfALabel() throws Exception {
        runFx(() -> {
            RXNumberFlow flow = new RXNumberFlow(100);
            Label label = new Label("100");
            HBox row = new HBox(flow, label);
            row.setAlignment(Pos.BASELINE_LEFT);
            row.setStyle("-fx-font-size: 30;");
            layout(row);
            assertEquals(label.getHeight(), flow.getHeight(), 0.01);
            assertEquals(label.getBaselineOffset(), flow.getBaselineOffset(), 0.01);
            assertEquals(label.getLayoutY(), flow.getLayoutY(), 0.01);
        });
    }

    @Test
    void sameDigitsTakeTheSameRoomForEveryNumber() throws Exception {
        runFx(() -> {
            RXNumberFlow flow = new RXNumberFlow(111);
            HBox row = new HBox(flow);
            layout(row);
            double width = flow.getWidth();
            flow.setValue(888);
            row.layout();
            assertEquals(width, flow.getWidth(), 0.001);
        });
    }

    @Test
    void placesTheNumberByItsAlignment() throws Exception {
        runFx(() -> {
            RXNumberFlow flow = new RXNumberFlow(5);
            flow.setPrefSize(200.0, 100.0);
            flow.setAlignment(Pos.BOTTOM_RIGHT);
            HBox row = new HBox(flow);
            layout(row);
            Node content = flow.getChildrenUnmodifiable().get(0);
            assertEquals(200.0, content.getBoundsInParent().getMaxX(), 1.0);
            assertEquals(100.0, content.getLayoutY() + content.getLayoutBounds().getHeight(), 1.0);

            flow.setAlignment(null);
            row.layout();
            assertEquals(0.0, content.getLayoutX(), 1.0);
        });
    }

    @Test
    void aNewFontMeasuresTheNumberAgain() throws Exception {
        runFx(() -> {
            RXNumberFlow flow = new RXNumberFlow(55);
            Label label = new Label("55");
            HBox row = new HBox(flow, label);
            layout(row);
            double width = flow.getWidth();
            flow.setFont(Font.font(30.0));
            label.setFont(Font.font(30.0));
            row.applyCss();
            row.autosize();
            row.layout();
            assertTrue(flow.getWidth() > width * 1.5, "from " + width + " to " + flow.getWidth());
            assertEquals(label.getHeight(), flow.getHeight(), 0.01);
            assertEquals("55", drawn(flow));
        });
    }

    // ==================== Animation ====================

    @Test
    void appliesAChangeAtOnceWhenItIsNotAnimated() throws Exception {
        List<RXNumberFlow> flows = onFx(() -> {
            List<RXNumberFlow> list = new ArrayList<>();
            for (Duration duration : Arrays.asList(null, Duration.ZERO, Duration.millis(-5.0),
                    Duration.INDEFINITE, Duration.UNKNOWN)) {
                RXNumberFlow flow = new RXNumberFlow(1);
                flow.setAnimationDuration(duration);
                list.add(flow);
            }
            RXNumberFlow still = new RXNumberFlow(1);
            still.setAnimated(false);
            list.add(still);
            return list;
        });
        Stage stage = onFx(() -> show(new HBox(flows.toArray(new Node[0]))));
        waitPulses(100);
        runFx(() -> {
            for (RXNumberFlow flow : flows) {
                flow.setValue(9);
                assertEquals("9", drawn(flow), "duration " + flow.getAnimationDuration());
            }
            stage.hide();
        });
    }

    @Test
    void rollsInAWindowAndMovesTheNeighborAlong() throws Exception {
        RXNumberFlow flow = onFx(() -> new RXNumberFlow(99));
        Label neighbor = onFx(() -> new Label("next"));
        Stage stage = onFx(() -> {
            flow.setAnimationDuration(Duration.millis(300.0));
            return show(new HBox(flow, neighbor));
        });
        waitPulses(100);
        double from = onFx(neighbor::getLayoutX);
        runFx(() -> flow.setValue(1000));
        List<Double> positions = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            positions.add(onFx(neighbor::getLayoutX));
            waitPulses(15);
        }
        waitPulses(400);
        double to = onFx(neighbor::getLayoutX);
        assertTrue(to > from + 10.0, from + " to " + to);
        assertTrue(positions.stream().anyMatch(x -> x > from + 1.0 && x < to - 1.0),
                "no position on the way: " + positions);
        for (int i = 1; i < positions.size(); i++) {
            assertTrue(positions.get(i) >= positions.get(i - 1), "goes back: " + positions);
        }
        runFx(() -> {
            assertEquals("1,000", drawn(flow).replaceAll("\\D", ","), "in a locale with separators");
            stage.hide();
        });
    }

    @Test
    void endsOnTheLastNumberHoweverItIsInterrupted() throws Exception {
        List<NumberFormat> formats = List.of(NumberFormat.getInstance(Locale.US),
                NumberFormat.getCurrencyInstance(Locale.GERMANY),
                new DecimalFormat("+0.##%;-0.##%"),
                NumberFormat.getCompactNumberInstance(Locale.US, NumberFormat.Style.SHORT),
                NumberFormat.getCurrencyInstance(Locale.forLanguageTag("ar-EG")));
        List<RXNumberFlow> flows = onFx(() -> formats.stream().map(format -> {
            RXNumberFlow flow = new RXNumberFlow(0);
            flow.setNumberFormat(format);
            flow.setAnimationDuration(Duration.millis(200.0));
            return flow;
        }).collect(Collectors.toList()));
        Stage stage = onFx(() -> show(new HBox(flows.toArray(new Node[0]))));
        Random random = new Random(7);
        for (int i = 0; i < 60; i++) {
            double value = Math.round((random.nextDouble() - 0.5) * Math.pow(10.0, random.nextInt(8))) / 100.0;
            runFx(() -> flows.forEach(flow -> flow.setValue(value)));
            waitPulses(random.nextInt(40));
        }
        waitPulses(400);
        runFx(() -> {
            for (RXNumberFlow flow : flows) {
                RXNumberFlow fresh = new RXNumberFlow(flow.getValue());
                fresh.setNumberFormat(flow.getNumberFormat());
                layout(fresh);
                assertEquals(drawn(fresh), drawn(flow), flow.getText());
                assertEquals(fresh.prefWidth(-1.0), flow.prefWidth(-1.0), 0.001, flow.getText());
            }
            stage.hide();
        });
    }

    @Test
    void keepsRollingWhenItsStyleChanges() throws Exception {
        RXNumberFlow flow = onFx(() -> new RXNumberFlow(1));
        HBox row = onFx(() -> new HBox(flow));
        Stage stage = onFx(() -> show(row));
        runFx(() -> stage.getScene().getStylesheets().add(
                "data:text/css,.rx-number-flow{-fx-font-size:26px;} .up{-fx-text-fill:green;}"));
        waitPulses(100);
        List<Runnable> changes = List.of(() -> flow.getStyleClass().add("up"),
                () -> flow.setStyle("-fx-text-fill: red;"), () -> row.setStyle("-fx-background-color: beige;"));
        for (int i = 0; i < changes.size(); i++) {
            int value = 555 * (i + 1);
            Runnable change = changes.get(i);
            runFx(() -> {
                flow.setValue(value);
                change.run();
            });
            waitPulses(100);
            assertTrue(onFx(() -> isRolling(flow)), "change " + i);
            assertEquals(26.0, onFx(() -> flow.getFont().getSize()));
        }
        runFx(stage::hide);
    }

    @Test
    void doesNotCollectTextsThatFadedOut() throws Exception {
        RXNumberFlow flow = onFx(() -> new RXNumberFlow(0));
        Stage stage = onFx(() -> {
            // Tells nothing about its digits, so every text is new.
            flow.setNumberFormat(new NumberFormat() {
                @Override
                public StringBuffer format(double number, StringBuffer to, FieldPosition position) {
                    return to.append(number).append(" MB");
                }

                @Override
                public StringBuffer format(long number, StringBuffer to, FieldPosition position) {
                    return to.append(number).append(" MB");
                }

                @Override
                public Number parse(String source, ParsePosition position) {
                    return null;
                }
            });
            flow.setAnimationDuration(Duration.millis(200.0));
            return show(new StackPane(flow));
        });
        waitPulses(100);
        for (int i = 1; i <= 50; i++) {
            int value = i;
            runFx(() -> flow.setValue(value));
            waitPulses(20);
        }
        runFx(() -> {
            int texts = flow.lookupAll(".text").size();
            assertTrue(texts < 25, texts + " texts after 50 changes");
            stage.hide();
        });
    }

    @Test
    void theSameNumberAgainStartsNothing() throws Exception {
        RXNumberFlow flow = onFx(() -> new RXNumberFlow(1000.5));
        Stage stage = onFx(() -> show(new StackPane(flow)));
        waitPulses(100);
        runFx(() -> {
            Node digits = ((Parent) flow.getChildrenUnmodifiable().get(0)).getChildrenUnmodifiable().get(0);
            flow.setValue(new BigDecimal("1000.50"));
            assertNull(digits.getClip(), "digits are cut off only while they roll");
            flow.setValue(1000.6);
            assertNotNull(digits.getClip());
            stage.hide();
        });
    }

    @Test
    void theSameNumberAgainDoesNotProlongTheAnimation() throws Exception {
        RXNumberFlow flow = onFx(() -> new RXNumberFlow(1000.5));
        Stage stage = onFx(() -> {
            flow.setAnimationDuration(Duration.millis(300.0));
            return show(new StackPane(flow));
        });
        waitPulses(100);
        runFx(() -> flow.setValue(2000.5));
        for (int i = 0; i < 10; i++) {
            runFx(() -> flow.setValue(new BigDecimal("2000.5")));
            waitPulses(60);
        }
        runFx(() -> {
            Node digits = ((Parent) flow.getChildrenUnmodifiable().get(0)).getChildrenUnmodifiable().get(0);
            assertNull(digits.getClip(), "still rolling");
            stage.hide();
        });
    }

    @Test
    void aHiddenNumberDoesNotKeepRolling() throws Exception {
        RXNumberFlow flow = onFx(() -> new RXNumberFlow(1));
        Stage stage = onFx(() -> show(new StackPane(flow)));
        waitPulses(100);
        runFx(() -> {
            flow.setValue(5000);
            flow.setVisible(false);
            assertEquals(flow.getText(), drawn(flow), "the rest is done at once");
            flow.setValue(3);
            assertEquals("3", drawn(flow));
            stage.hide();
        });
    }

    @Test
    void aWrappingNumberStillShowsAValueOutOfItsRange() throws Exception {
        runFx(() -> {
            RXNumberFlow flow = new RXNumberFlow(59);
            flow.setWrapAt(60);
            layout(flow);
            flow.setValue(75);
            assertEquals("75", drawn(flow));
            flow.setValue(0);
            assertEquals("0", drawn(flow));
        });
    }

    // ==================== Orientation ====================

    @Test
    void readsTheSameInARightToLeftScene() throws Exception {
        runFx(() -> {
            RXNumberFlow flow = new RXNumberFlow(-1234);
            flow.setNumberFormat(NumberFormat.getInstance(Locale.US));
            HBox row = new HBox(flow);
            row.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            layout(row);
            assertEquals("-1,234", drawn(flow));
        });
    }

    // ==================== Skin ====================

    @Test
    void theSkinTakesItsNodesAway() throws Exception {
        runFx(() -> {
            RXNumberFlow flow = new RXNumberFlow(12);
            layout(flow);
            assertFalse(flow.getChildrenUnmodifiable().isEmpty());
            flow.setSkin(null);
            assertTrue(flow.getChildrenUnmodifiable().isEmpty());
            flow.setValue(13);
            assertEquals("13", flow.getText());
        });
    }

    // ==================== Helpers ====================

    private static void layout(Node node) {
        HBox root = node instanceof HBox box ? box : new HBox(node);
        new Scene(root);
        root.applyCss();
        root.autosize();
        root.layout();
    }

    private static boolean isRolling(RXNumberFlow flow) {
        return flow.lookupAll(".text").stream().anyMatch(text -> text.isVisible() && text.getTranslateY() != 0.0);
    }

    /** What a reader sees, from left to right. */
    private static String drawn(RXNumberFlow flow) {
        return flow.lookupAll(".text").stream()
                .filter(node -> node.isVisible() && node.getOpacity() > 0.0)
                .map(Text.class::cast)
                .sorted(Comparator.comparingDouble(text -> text.localToScene(text.getLayoutBounds()).getMinX()))
                .map(Text::getText)
                .collect(Collectors.joining())
                .replaceAll("\\p{Cf}", "");
    }
}
