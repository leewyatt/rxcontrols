package io.github.leewyatt.rxcontrols.layout;

import io.github.leewyatt.rxcontrols.RXCascader;
import io.github.leewyatt.rxcontrols.RXColorPicker;
import io.github.leewyatt.rxcontrols.RXDatePicker;
import io.github.leewyatt.rxcontrols.RXFileUploadView;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.layout.RXFormPane.LabelPlacement;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXMLLoader;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Separator;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.bottom;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.help;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.label;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.layout;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.left;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.mark;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.messages;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.middle;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.right;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.runOnFx;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.textBaseline;
import static io.github.leewyatt.rxcontrols.layout.FormTestSupport.top;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests how {@link RXFormPane} lines up the labels and inputs of its items, and how it
 * adapts to its width, its labels and the messages under the inputs.
 */
public class RXFormPaneTest {

    private static final double EPSILON = 1.0e-6;
    private static final double PIXEL = 1.0;

    // Coordinates in the scene go through single precision.
    private static final double SCENE_EPSILON = 1.0e-4;

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        FormTestSupport.startToolkit();
    }

    @Test
    public void defaults() {
        RXFormPane form = new RXFormPane();

        assertTrue(form.getStyleClass().contains("rx-form-pane"));
        assertEquals(LabelPlacement.AUTO, form.getLabelPlacement());
        assertEquals(HPos.RIGHT, form.getLabelHalignment());
        assertEquals(Region.USE_COMPUTED_SIZE, form.getPrefLabelWidth());
        assertEquals(160.0, form.getMaxLabelWidth());
        assertEquals(160.0, form.getMinContentWidth());
        assertEquals(12.0, form.getLabelGap());
        assertEquals(24.0, form.getHgap());
        assertEquals(20.0, form.getVgap());
        assertEquals(1, form.getMaxColumns());
        assertTrue(form.isFocusTraversable() == new Pane().isFocusTraversable());
    }

    @Test
    public void theThemeKeepsTheDefaultsAtAFontSizeOfTwelve() throws Exception {
        runOnFx(() -> {
            RXFormPane form = new RXFormPane(item("Name"));
            layout(form, 500.0);

            assertEquals(160.0, form.getMaxLabelWidth(), 1.0e-3);
            assertEquals(160.0, form.getMinContentWidth(), 1.0e-3);
            assertEquals(12.0, form.getLabelGap(), 1.0e-3);
            assertEquals(24.0, form.getHgap(), 1.0e-3);
            assertEquals(20.0, form.getVgap(), 1.0e-3);
        });
    }

    @Test
    public void columnSpanConstraint() {
        Region child = new Region();
        assertNull(RXFormPane.getColumnSpan(child));
        RXFormPane.setColumnSpan(child, 2);
        assertEquals(2, RXFormPane.getColumnSpan(child));
        assertThrows(IllegalArgumentException.class, () -> RXFormPane.setColumnSpan(child, 0));
        assertEquals(2, RXFormPane.getColumnSpan(child));
        RXFormPane.clearConstraints(child);
        assertNull(RXFormPane.getColumnSpan(child));
        assertThrows(NullPointerException.class, () -> RXFormPane.setColumnSpan(null, 1));
    }

    // ==================== Label Column ====================

    @Test
    public void inputsStartAfterTheWidestLabel() throws Exception {
        runOnFx(() -> {
            RXFormItem name = item("Name");
            RXFormItem birth = item("Date of birth");
            RXFormItem buttons = item(null);
            RXFormPane form = new RXFormPane(name, birth, buttons);
            layout(form, 600.0);

            double start = left(birth.getContent());
            assertEquals(right(label(birth)) + 12.0, start, EPSILON);
            assertEquals(start, left(name.getContent()), EPSILON);
            assertEquals(start, left(buttons.getContent()), EPSILON);
            assertEquals(right(label(birth)), right(label(name)), EPSILON);
            assertEquals(0.0, left(label(birth)), EPSILON);
            assertEquals(600.0, right(name.getContent()), EPSILON);
        });
    }

    @Test
    public void theColumnFollowsTheLabels() throws Exception {
        runOnFx(() -> {
            RXFormItem name = item("Name");
            RXFormItem birth = item("Date of birth");
            RXFormPane form = new RXFormPane(name, birth);
            layout(form, 600.0);
            double wide = left(name.getContent());

            birth.setManaged(false);
            layout(form, 600.0);
            double narrow = left(name.getContent());
            assertTrue(narrow < wide, narrow + " < " + wide);
            assertEquals(right(label(name)) + 12.0, narrow, EPSILON);

            birth.setManaged(true);
            layout(form, 600.0);
            assertEquals(wide, left(name.getContent()), EPSILON);

            form.getChildren().remove(birth);
            layout(form, 600.0);
            assertEquals(narrow, left(name.getContent()), EPSILON);

            name.setLabel("Vollständiger Name");
            layout(form, 600.0);
            double german = left(name.getContent());
            assertTrue(german > narrow);
            assertEquals(right(label(name)) + 12.0, german, EPSILON);
        });
    }

    @Test
    public void anInputThatKeepsItsSizeMovesWithTheColumn() throws Exception {
        runOnFx(() -> {
            RXFormItem check = new RXFormItem("Check", new CheckBox("text"));
            RXFormItem birth = item("Date of birth");
            RXFormPane form = new RXFormPane(check, birth);
            // The first layout leaves controls that ask for another one.
            layout(form, 600.0);
            layout(form, 600.0);

            // Without another CSS pass, which would lay every control out again.
            birth.setLabel("Born");
            form.resize(600.0, form.prefHeight(600.0));
            form.layout();
            assertEquals(left(birth.getContent()), left(check.getContent()), EPSILON);
            assertEquals(right(label(birth)), right(label(check)), EPSILON);
        });
    }

    @Test
    public void aLongLabelWrapsAtTheMaximumWidth() throws Exception {
        runOnFx(() -> {
            RXFormItem name = item("Name");
            RXFormItem address = item("The address where the invoice is to be sent");
            RXFormPane form = new RXFormPane(address, name);
            layout(form, 600.0);

            assertEquals(172.0, left(name.getContent()), PIXEL);
            assertTrue(label(address).getHeight() > 1.8 * lineHeight(label(name)));
            assertTrue(top(name.getContent()) >= bottom(label(address)) - label(address).snappedBottomInset());

            form.setMaxLabelWidth(80.0);
            layout(form, 600.0);
            assertEquals(92.0, left(name.getContent()), PIXEL);

            form.setPrefLabelWidth(200.0);
            layout(form, 600.0);
            assertEquals(212.0, left(name.getContent()), PIXEL);
        });
    }

    @Test
    public void aFormWithoutLabelsHasNoLabelColumn() throws Exception {
        runOnFx(() -> {
            RXFormItem item = item(null);
            layout(new RXFormPane(item), 600.0);

            assertEquals(0.0, left(item.getContent()), EPSILON);
        });
    }

    @Test
    public void aGivenLabelWidthLinesUpAFormWithoutLabels() throws Exception {
        runOnFx(() -> {
            RXFormItem name = item("Name");
            RXFormPane first = new RXFormPane(name);
            RXFormItem buttons = item(null);
            RXFormPane second = new RXFormPane(buttons);
            first.setPrefLabelWidth(100.0);
            second.setPrefLabelWidth(100.0);
            layout(first, 600.0);
            layout(second, 600.0);
            assertEquals(112.0, left(name.getContent()), EPSILON);
            assertEquals(112.0, left(buttons.getContent()), EPSILON);

            layout(first, 200.0);
            layout(second, 200.0);
            assertEquals(0.0, left(name.getContent()), EPSILON);
            assertEquals(0.0, left(buttons.getContent()), EPSILON);

            RXFormPane heading = new RXFormPane(new Region());
            heading.setPrefLabelWidth(100.0);
            layout(heading, 600.0);
            assertEquals(160.0, heading.prefWidth(-1.0), EPSILON, "no item, no label column");
        });
    }

    @Test
    public void labelsAlignedAwayFromTheInputs() throws Exception {
        runOnFx(() -> {
            RXFormItem name = item("Name");
            name.setRequired(true);
            RXFormItem birth = item("Date of birth");
            birth.setRequired(true);
            RXFormPane form = new RXFormPane(name, birth);
            layout(form, 600.0);
            assertTrue(right(mark(name)) < left(label(name)));
            assertEquals(right(label(birth)), right(label(name)), EPSILON);
            double start = left(name.getContent());

            form.setLabelHalignment(HPos.LEFT);
            layout(form, 600.0);
            assertEquals(0.0, left(label(name)), EPSILON);
            assertTrue(left(mark(name)) > right(label(name)));
            assertTrue(right(mark(birth)) <= start - 12.0 + EPSILON);
            assertEquals(start, left(name.getContent()), EPSILON);

            form.setLabelHalignment(null);
            layout(form, 600.0);
            assertTrue(right(mark(name)) < left(label(name)));
        });
    }

    @Test
    public void rightToLeft() throws Exception {
        runOnFx(() -> {
            RXFormItem name = item("Name");
            RXFormItem birth = item("Date of birth");
            RXFormPane form = new RXFormPane(name, birth);
            form.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
            layout(form, 600.0);

            assertEquals(600.0, right(label(birth)), PIXEL);
            assertEquals(left(label(birth)), left(label(name)), PIXEL);
            assertEquals(left(label(birth)) - 12.0, right(name.getContent()), PIXEL);
            assertEquals(0.0, left(name.getContent()), PIXEL);
        });
    }

    // ==================== Adapting to the Width ====================

    @Test
    public void labelsGoAboveTheInputsWhereTheInputsWouldGetTooNarrow() throws Exception {
        runOnFx(() -> {
            RXFormItem name = item("Name");
            RXFormItem birth = item("Date of birth");
            RXFormPane form = new RXFormPane(name, birth);
            layout(form, 600.0);
            double threshold = left(name.getContent()) + 160.0;

            for (double width : new double[] {840.0, threshold, threshold - 1.0, 120.0, threshold - 1.0, threshold}) {
                layout(form, width);
                boolean beside = width >= threshold;
                assertEquals(beside, left(name.getContent()) > 0.0, "at " + width);
                assertEquals(!beside, bottom(label(name)) <= top(name.getContent()) + EPSILON, "at " + width);
                assertEquals(width, right(name.getContent()), PIXEL, "at " + width);
            }

            // Languages with shorter labels keep them beside the inputs at the same width.
            layout(form, threshold - 1.0);
            birth.setLabel("Born");
            layout(form, threshold - 1.0);
            assertTrue(left(name.getContent()) > 0.0);
        });
    }

    @Test
    public void theLabelPlacementCanBeFixed() throws Exception {
        runOnFx(() -> {
            RXFormItem name = item("Name");
            RXFormPane form = new RXFormPane(name);
            form.setLabelPlacement(LabelPlacement.START);
            layout(form, 100.0);
            assertTrue(left(name.getContent()) > 0.0);

            form.setLabelPlacement(LabelPlacement.TOP);
            layout(form, 900.0);
            assertEquals(0.0, left(name.getContent()), EPSILON);
            assertEquals(0.0, left(label(name)), EPSILON);

            form.setLabelPlacement(null);
            layout(form, 900.0);
            assertTrue(left(name.getContent()) > 0.0);
        });
    }

    @Test
    public void columnsGoBeforeTheLabelsMove() throws Exception {
        runOnFx(() -> {
            RXFormItem a = item("A");
            RXFormItem b = item("B");
            RXFormItem c = item("C");
            RXFormPane form = new RXFormPane(a, b, c);
            form.setMaxColumns(3);
            form.setPrefLabelWidth(60.0);
            // A column needs 60 + 12 + 160; three of them and two gaps 744, two 488.
            layout(form, 1100.0);
            assertEquals(top(a), top(c), EPSILON);
            layout(form, 744.0);
            assertEquals(top(a), top(c), EPSILON);
            assertEquals(256.0, left(b), EPSILON);
            assertEquals(512.0, left(c), EPSILON);
            assertEquals(744.0, right(c), EPSILON);
            layout(form, 743.0);
            assertEquals(top(a), top(b), EPSILON);
            assertTrue(top(c) > bottom(a));
            layout(form, 487.0);
            assertTrue(top(b) > bottom(a));
            assertEquals(72.0, left(b.getContent()), EPSILON);
            layout(form, 231.0);
            assertEquals(0.0, left(b.getContent()), EPSILON);
        });
    }

    @Test
    public void aContentThatCannotGetNarrowerCountsWithItsMinimumWidth() throws Exception {
        runOnFx(() -> {
            RXFormItem name = item("Name");
            RXFormItem code = item("Code");
            ((TextField) name.getContent()).setMinWidth(260.0);
            RXFormPane form = new RXFormPane(name, code);
            form.setPrefLabelWidth(50.0);
            form.setMaxColumns(2);

            // Two columns take 2 * (50 + 12 + 260) + 24.
            layout(form, 668.0);
            assertEquals(top(name), top(code), EPSILON);
            assertTrue(right(name.getContent()) <= left(code));
            layout(form, 667.0);
            assertTrue(top(code) > top(name), "one column");
            assertEquals(62.0, left(name.getContent()), EPSILON);
            layout(form, 321.0);
            assertEquals(0.0, left(name.getContent()), EPSILON, "the label is above");
            assertTrue(right(name.getContent()) <= 321.0);
        });
    }

    @Test
    public void thePaddingOfAnItemIsNotTakenFromItsInput() throws Exception {
        runOnFx(() -> {
            RXFormItem name = item("Name");
            RXFormItem code = item("Code");
            name.setPadding(new Insets(0.0, 12.0, 0.0, 12.0));
            RXFormPane form = new RXFormPane(name, code);
            form.setPrefLabelWidth(60.0);
            form.setMaxColumns(2);

            // Two columns take 2 * (12 + 60 + 12 + 160 + 12) + 24.
            assertEquals(536.0, form.prefWidth(-1.0), EPSILON);
            layout(form, 536.0);
            assertEquals(top(name), top(code), EPSILON);
            assertEquals(160.0, ((TextField) name.getContent()).getWidth(), EPSILON);
            layout(form, 535.0);
            assertTrue(top(code) > top(name), "one column");
            layout(form, 256.0);
            assertEquals(84.0, left(name.getContent()), EPSILON, "the label is beside");
            layout(form, 255.0);
            assertEquals(12.0, left(name.getContent()), EPSILON, "the label is above");
        });
    }

    @Test
    public void theInputsKeepNoMoreThanTheirWidthBetweenPixels() throws Exception {
        runOnFx(() -> {
            RXFormPane form = new RXFormPane(item("A"), item("B"));
            form.setMaxColumns(2);
            form.setMinContentWidth(150.0);
            Stage stage = new Stage();
            stage.setScene(new Scene(new Pane(form)));
            stage.setRenderScaleX(2.25);
            layout(form, 900.0);
            for (int i = 50; i < 150; i++) {
                form.setPrefLabelWidth(i / 2.25);
                double column = form.snapSizeX(i / 2.25) + form.snapSpaceX(12.0) + form.snapSizeX(150.0);
                assertEquals(2.0 * column + form.snapSpaceX(24.0), form.prefWidth(-1.0), EPSILON, "label of " + i);
            }
            stage.setScene(null);
        });
    }

    @Test
    public void anyOtherChildOfOneColumnCountsWithItsMinimumWidth() throws Exception {
        runOnFx(() -> {
            TextField search = new TextField();
            search.setMinWidth(300.0);
            RXFormPane.setColumnSpan(search, 1);
            RXFormItem name = item("Name");
            RXFormPane form = new RXFormPane(search, name);
            form.setPrefLabelWidth(60.0);
            form.setMaxColumns(2);

            assertEquals(300.0, form.prefWidth(-1.0), EPSILON);
            layout(form, 624.0);
            assertEquals(top(search), top(name), EPSILON);
            assertTrue(right(search) <= left(name));
            layout(form, 623.0);
            assertTrue(top(name) > bottom(search), "one column");
            assertEquals(72.0, left(name.getContent()), EPSILON, "the label is beside");
        });
    }

    @Test
    public void aContentOverAllColumnsDoesNotCountForOneOfThem() throws Exception {
        runOnFx(() -> {
            RXFormItem address = item("Address");
            ((TextField) address.getContent()).setMinWidth(400.0);
            RXFormPane.setColumnSpan(address, 2);
            RXFormItem name = item("Name");
            RXFormItem code = item("Code");
            RXFormPane form = new RXFormPane(address, name, code);
            form.setPrefLabelWidth(50.0);
            form.setMaxColumns(2);

            // Two columns take 2 * (50 + 12 + 160) + 24.
            layout(form, 468.0);
            assertEquals(top(name), top(code), EPSILON);
            layout(form, 467.0);
            assertTrue(top(code) > top(name), "one column");
            assertEquals(62.0, left(name.getContent()), EPSILON);
            layout(form, 461.0);
            assertEquals(0.0, left(name.getContent()), EPSILON, "the labels are above");
        });
    }

    @Test
    public void aContentOverSeveralColumnsStaysInsideTheForm() throws Exception {
        runOnFx(() -> {
            RXFormItem days = item("Days");
            ((TextField) days.getContent()).setMinWidth(500.0);
            RXFormPane.setColumnSpan(days, 2);
            RXFormItem name = item("Name");
            RXFormItem code = item("Code");
            RXFormPane form = new RXFormPane(days, name, code);
            form.setPrefLabelWidth(50.0);

            form.setMaxColumns(2);
            layout(form, 562.0);
            assertEquals(top(name), top(code), EPSILON);
            assertEquals(562.0, right(days.getContent()), EPSILON);
            layout(form, 561.0);
            assertEquals(0.0, left(days.getContent()), EPSILON, "the labels are above");
            assertEquals(561.0, right(days.getContent()), EPSILON);

            // Two of three columns: 3 * (562 - 24) / 2 + 2 * 24.
            form.setMaxColumns(3);
            layout(form, 855.0);
            assertEquals(top(days), top(name), EPSILON);
            assertEquals(500.0, days.getContent().getLayoutBounds().getWidth(), EPSILON);
            layout(form, 854.0);
            assertTrue(top(name) > top(days), "two columns");
            assertEquals(top(name), top(code), EPSILON);
            assertEquals(854.0, right(days.getContent()), EPSILON);
        });
    }

    @Test
    public void thePreferredWidthHoldsAContentWithAGreaterMinimumWidth() throws Exception {
        runOnFx(() -> {
            RXFormItem number = item("Number");
            ((TextField) number.getContent()).setMinWidth(260.0);
            RXFormItem name = item("Name");
            RXFormPane form = new RXFormPane(number, name);
            form.setPrefLabelWidth(50.0);
            assertEquals(322.0, form.prefWidth(-1.0), EPSILON);
            layout(form, form.prefWidth(-1.0));
            assertEquals(62.0, left(number.getContent()), EPSILON, "the label is beside");

            form.setMaxColumns(2);
            assertEquals(668.0, form.prefWidth(-1.0), EPSILON);
            layout(form, form.prefWidth(-1.0));
            assertEquals(top(number), top(name), EPSILON);
        });
    }

    @Test
    public void aColumnThatFitsExactlyIsUsed() throws Exception {
        runOnFx(() -> {
            RXFormPane form = new RXFormPane(item("A"), item("B"), item("C"));
            form.setMaxColumns(3);
            Stage stage = new Stage();
            stage.setScene(new Scene(new Pane(form)));
            stage.setRenderScaleX(1.25);
            layout(form, 900.0);
            for (int i = 50; i < 150; i++) {
                form.setPrefLabelWidth(0.8 * i);
                double column = form.snapSizeX(0.8 * i) + form.snapSpaceX(12.0) + form.snapSizeX(160.0);
                layout(form, 3.0 * column + 2.0 * form.snapSpaceX(24.0));
                assertEquals(top(form.getChildren().get(0)), top(form.getChildren().get(2)), EPSILON, "column " + column);
            }
            stage.setScene(null);
        });
    }

    @Test
    public void spansAndWholeRows() throws Exception {
        runOnFx(() -> {
            RXFormItem a = item("A");
            Separator separator = new Separator();
            RXFormItem b = item("B");
            RXFormItem wide = item("Wide");
            RXFormPane.setColumnSpan(wide, 2);
            RXFormItem c = item("C");
            RXFormPane form = new RXFormPane(a, separator, b, wide, c);
            form.setMaxColumns(2);
            layout(form, 800.0);

            assertEquals(0.0, left(separator), EPSILON);
            assertEquals(800.0, right(separator), EPSILON);
            assertTrue(top(separator) > bottom(a));
            assertTrue(top(b) > bottom(separator));
            // The wide item does not fit beside B, so it starts a row.
            assertTrue(top(wide) > bottom(b));
            assertEquals(800.0, right(wide), EPSILON);
            assertTrue(top(c) > bottom(wide));

            // In one column every span is one.
            layout(form, 300.0);
            assertEquals(300.0, right(wide), EPSILON);

            RXFormPane.setColumnSpan(separator, 1);
            layout(form, 800.0);
            assertEquals(top(a), top(separator), EPSILON);
        });
    }

    @Test
    public void aChildThatIsNotManagedLeavesNoGap() throws Exception {
        runOnFx(() -> {
            RXFormItem a = item("A");
            RXFormItem b = item("B");
            RXFormItem c = item("C");
            RXFormPane form = new RXFormPane(a, b, c);
            layout(form, 400.0);
            double second = top(b);
            double height = form.getHeight();

            SimpleBooleanProperty shown = new SimpleBooleanProperty(false);
            b.visibleProperty().bind(shown);
            b.managedProperty().bind(b.visibleProperty());
            layout(form, 400.0);
            assertEquals(second, top(c), EPSILON);
            assertTrue(form.getHeight() < height);

            shown.set(true);
            layout(form, 400.0);
            assertEquals(second, top(b), EPSILON);
            assertEquals(height, form.getHeight(), EPSILON);
        });
    }

    @Test
    public void thePreferredAndMinimumWidthDoNotDependOnTheCurrentOne() throws Exception {
        runOnFx(() -> {
            RXFormPane form = new RXFormPane(item("Name"), item("Date of birth"), item("City"));
            form.setMaxColumns(2);
            layout(form, 900.0);
            double pref = form.prefWidth(-1.0);
            double min = form.minWidth(-1.0);
            assertTrue(min < pref);

            layout(form, 200.0);
            assertEquals(pref, form.prefWidth(-1.0), EPSILON);
            assertEquals(min, form.minWidth(-1.0), EPSILON);

            // At its preferred width a form has all its columns.
            layout(form, pref);
            assertEquals(top(form.getChildren().get(0)), top(form.getChildren().get(1)), EPSILON);
        });
    }

    @Test
    public void moreColumnsThanItemsAskForNoMoreWidth() throws Exception {
        runOnFx(() -> {
            RXFormPane form = new RXFormPane(item("Name"), item("City"));
            form.setMaxColumns(2);
            layout(form, 900.0);
            double pref = form.prefWidth(-1.0);

            form.setMaxColumns(Integer.MAX_VALUE);
            assertEquals(pref, form.prefWidth(-1.0), EPSILON);
            layout(form, 900.0);
            assertEquals(top(form.getChildren().get(0)), top(form.getChildren().get(1)), EPSILON);
        });
    }

    // ==================== Lines ====================

    @Test
    public void aLabelStandsOnTheLineOfItsInput() throws Exception {
        runOnFx(() -> {
            RXFormItem field = new RXFormItem("Field", new TextField("text"));
            RXFormItem area = new RXFormItem("Area", new TextArea("first\nsecond\nthird"));
            RXFormItem check = new RXFormItem("Check", new CheckBox("check"));
            TextField big = new TextField("big");
            big.setStyle("-fx-font-size: 24px;");
            RXFormItem large = new RXFormItem("Large", big);
            RXFormPane form = new RXFormPane(field, area, check, large);
            form.setMaxColumns(4);
            for (double width : new double[] {1190.0, 400.0}) {
                layout(form, width);
                for (Node child : form.getChildren()) {
                    RXFormItem item = (RXFormItem) child;
                    assertEquals(textBaseline(item.getContent()), textBaseline(label(item)), PIXEL,
                            item.getLabel() + " at " + width);
                }
            }
            layout(form, 1190.0);
            assertEquals(textBaseline(big), textBaseline(field.getContent()), PIXEL);
        });
    }

    @Test
    public void anInputWithoutALineOfTextIsCentered() throws Exception {
        runOnFx(() -> {
            RXFormItem volume = new RXFormItem("Volume", new Slider());
            RXFormItem period = new RXFormItem("Period", new HBox(8.0, new DatePicker(), new DatePicker()));
            Region tall = new Region();
            tall.setPrefHeight(200.0);
            RXFormItem picture = new RXFormItem("Picture", tall);
            RXFormItem files = new RXFormItem("Files", new RXFileUploadView());
            layout(new RXFormPane(volume, period, picture, files), 600.0);

            assertEquals(middle(volume.getContent()), textMiddle(volume), 1.5);
            assertEquals(middle(period.getContent()), textMiddle(period), 1.5);
            assertEquals(top(tall) + 12.0, textMiddle(picture), 1.5);
            // The text in the middle of the drop zone is not its first line.
            assertEquals(top(files.getContent()) + 12.0, textMiddle(files), 1.5);
        });
    }

    @Test
    public void aLabelStandsOnTheFirstRowOfItsContent() throws Exception {
        runOnFx(() -> {
            Slider slider = new Slider();
            VBox rows = new VBox(4.0, slider, new Label("Quiet at night"));
            rows.setPadding(new Insets(6.0));
            RXFormItem volume = new RXFormItem("Volume", rows);
            HBox days = new HBox(8.0, new CheckBox("Mon"), new CheckBox("Tue"));
            RXFormItem repeat = new RXFormItem("Repeat", new VBox(4.0, days, new Label("Every week")));
            // In one row: the text beside the small mark is on the first row.
            Region mark = new Region();
            mark.setPrefSize(8.0, 8.0);
            GridPane.setValignment(mark, VPos.TOP);
            mark.setMaxHeight(8.0);
            TextField amount = new TextField("12");
            GridPane row = new GridPane();
            row.addRow(0, mark, amount);
            RXFormItem price = new RXFormItem("Price", row);
            layout(new RXFormPane(volume, repeat, price), 500.0);

            assertEquals(middle(slider), textMiddle(volume), 1.5);
            assertEquals(middle(days), textMiddle(repeat), 1.5);
            assertEquals(textBaseline(amount), textBaseline(label(price)), PIXEL);
        });
    }

    @Test
    public void anEmptyRowOfAContentDoesNotCountAsItsFirst() throws Exception {
        runOnFx(() -> {
            FlowPane tags = new FlowPane();
            TextField field = new TextField("Garden");
            RXFormItem item = new RXFormItem("Tags", new VBox(8.0, tags, field));
            RXFormPane form = new RXFormPane(item);
            layout(form, 500.0);
            assertEquals(textBaseline(field), textBaseline(label(item)), PIXEL);

            tags.getChildren().add(new CheckBox("New"));
            layout(form, 500.0);
            assertEquals(textBaseline(tags.getChildren().get(0)), textBaseline(label(item)), PIXEL);
        });
    }

    @Test
    public void theHeightBeforeTheFirstLayoutIsRight() throws Exception {
        runOnFx(() -> {
            RXFormItem names = new RXFormItem("Names", new VBox(4.0, new TextField(), new TextField()));
            RXFormItem tags = new RXFormItem("Tags", new FlowPane(new CheckBox("New"), new CheckBox("Known")));
            RXFormPane form = new RXFormPane(names, tags);
            // Resizes the form to the height it asks for before its contents have a place.
            layout(form, 500.0);
            double height = form.getHeight();
            layout(form, 500.0);
            assertEquals(form.getHeight(), height, EPSILON);
        });
    }

    @Test
    public void aLineThatMovesInTheLayoutOfTheInputIsFollowed() throws Exception {
        runOnFx(() -> {
            RXMaterialTextField field = new RXMaterialTextField();
            field.setText("text");
            RXFormItem item = new RXFormItem("Name", field);
            RXFormPane form = new RXFormPane(item, item("City"));
            layout(form, 500.0);
            assertEquals(textBaseline(label(item)), textBaseline(field.lookup(".text")), PIXEL);
            assertEquals(0.0, top(field), PIXEL);

            form.setStyle("-fx-font-size: 20px;");
            layout(form, 700.0);
            assertEquals(textBaseline(label(item)), textBaseline(field.lookup(".text")), PIXEL);
            assertEquals(0.0, top(field), PIXEL);
        });
    }

    // ==================== Widths of Inputs ====================

    @Test
    public void boxesFillTheColumnUnlessTheyAreGivenAMaximumWidth() throws Exception {
        runOnFx(() -> {
            List<Control> boxes = List.of(new ComboBox<String>(), new ChoiceBox<String>(), new DatePicker(),
                    new Spinner<Integer>(0, 9, 0), new RXDatePicker(), new RXSelectBox<String>(),
                    new RXCascader<String>(), new RXColorPicker());
            RXFormPane form = new RXFormPane();
            for (Control box : boxes) {
                form.getChildren().add(new RXFormItem("Box", box));
            }
            layout(form, 600.0);
            for (Control box : boxes) {
                assertEquals(600.0, right(box), EPSILON, box.toString());
            }

            ComboBox<String> bounded = new ComboBox<>();
            bounded.setMaxWidth(150.0);
            RXFormItem limited = new RXFormItem("Limited", bounded);
            ComboBox<String> hugging = new ComboBox<>();
            hugging.setMaxWidth(Region.USE_PREF_SIZE);
            RXFormItem kept = new RXFormItem("Kept", hugging);
            RXFormItem check = new RXFormItem("Check", new CheckBox("text"));
            layout(new RXFormPane(limited, kept, check), 600.0);

            assertEquals(150.0, bounded.getWidth(), EPSILON);
            assertEquals(hugging.prefWidth(-1.0), hugging.getWidth(), PIXEL);
            assertTrue(((Region) check.getContent()).getWidth() < 200.0);
        });
    }

    // ==================== Help Texts and Messages ====================

    @Test
    public void aMessageOfOneLineMovesNothing() throws Exception {
        runOnFx(() -> {
            RXFormItem first = item("First");
            RXFormItem second = item("Second");
            RXFormPane form = new RXFormPane(first, second);
            layout(form, 400.0);
            double next = top(second);
            double height = form.getHeight();

            first.getMessages().add(RXValidationMessage.error("Required"));
            layout(form, 400.0);
            assertEquals(next, top(second), EPSILON);
            assertEquals(height, form.getHeight(), EPSILON);
            assertTrue(messages(first).isVisible());
            assertTrue(top(messages(first)) >= bottom(first.getContent()) - EPSILON);
            assertTrue(bottom(messages(first)) <= top(second.getContent()) + EPSILON);

            first.getMessages().add(RXValidationMessage.warning("Unusual"));
            layout(form, 400.0);
            assertTrue(top(second) > next);
            assertTrue(top(second.getContent()) - bottom(messages(first)) >= 7.0);

            first.getMessages().clear();
            layout(form, 400.0);
            assertEquals(next, top(second), EPSILON);
            assertEquals(height, form.getHeight(), EPSILON);

            second.getMessages().add(RXValidationMessage.error("Required"));
            layout(form, 400.0);
            assertEquals(next, top(second), EPSILON);
            assertTrue(form.getHeight() > height);
        });
    }

    @Test
    public void aMessageMakesRoomInASmallGap() throws Exception {
        runOnFx(() -> {
            RXFormItem first = item("First");
            RXFormItem second = item("Second");
            RXFormPane form = new RXFormPane(first, second);
            form.setVgap(4.0);
            layout(form, 400.0);
            first.getMessages().add(RXValidationMessage.error("Required"));
            layout(form, 400.0);

            assertEquals(4.0, top(second) - bottom(messages(first)), PIXEL);
        });
    }

    @Test
    public void aHelpTextStaysAboveTheMessages() throws Exception {
        runOnFx(() -> {
            RXFormItem first = item("First");
            first.setHelpText("As in the passport");
            RXFormItem second = item("Second");
            RXFormPane form = new RXFormPane(first, second);
            layout(form, 400.0);
            double next = top(second);
            assertEquals(bottom(first.getContent()), top(help(first)), EPSILON);
            assertEquals(left(first.getContent()), left(help(first)), EPSILON);

            first.getMessages().add(RXValidationMessage.error("Required"));
            layout(form, 400.0);
            assertTrue(help(first).isVisible());
            assertEquals(bottom(help(first)), top(messages(first)), PIXEL);
            assertEquals(next, top(second), EPSILON);
        });
    }

    // ==================== Pixels, CSS and FXML ====================

    @Test
    public void nothingStandsBetweenPixels() throws Exception {
        runOnFx(() -> {
            for (double scale : new double[] {1.0, 1.25, 1.5, 1.75, 2.0}) {
                RXFormItem first = item("First name");
                first.setRequired(true);
                first.getMessages().add(RXValidationMessage.error("Required"));
                RXFormItem area = new RXFormItem("Notes", new TextArea());
                RXFormPane form = new RXFormPane(first, item("Date of birth"), area, item("City"));
                form.setMaxColumns(3);
                form.setPadding(new Insets(3.3, 5.1, 7.7, 2.9));
                Stage stage = new Stage();
                stage.setScene(new Scene(new Pane(form)));
                stage.setRenderScaleX(scale);
                stage.setRenderScaleY(scale);
                for (double width : new double[] {301.3, 640.0, 777.7, 1001.1}) {
                    layout(form, width);
                    double end = width - form.snappedRightInset();
                    for (Node child : form.getChildren()) {
                        RXFormItem item = (RXFormItem) child;
                        String message = item.getLabel() + " at " + width + " x " + scale;
                        assertOnGrid(left(item), scale, message);
                        assertOnGrid(top(item), scale, message);
                        assertOnGrid(left(item.getContent()), scale, message);
                        assertOnGrid(top(item.getContent()), scale, message);
                        assertOnGrid(top(label(item)), scale, message);
                        assertTrue(right(item.getContent()) <= end + SCENE_EPSILON, message);
                        assertTrue(label(item).getWidth() >= label(item).prefWidth(-1.0) - EPSILON, message);
                        assertTrue(bottom(item) <= form.getHeight() - form.snappedBottomInset() + SCENE_EPSILON,
                                message);
                    }
                }
                stage.setScene(null);
            }
        });
    }

    @Test
    public void anotherRenderScaleLaysTheFormOutAgain() throws Exception {
        runOnFx(() -> {
            RXFormPane form = new RXFormPane(item("Name"), item("City"));
            form.setMaxColumns(2);
            Stage stage = new Stage();
            stage.setScene(new Scene(new Pane(form)));
            layout(form, 700.5);
            layout(form, 700.5);
            assertFalse(form.isNeedsLayout());

            stage.setRenderScaleX(1.5);
            stage.setRenderScaleY(1.5);
            assertTrue(form.isNeedsLayout());
            layout(form, 700.5);
            assertOnGrid(left(form.getChildren().get(1)), 1.5, "second column");
            assertOnGrid(right(form.getChildren().get(1)), 1.5, "right edge");
            stage.setScene(null);
        });
    }

    @Test
    public void styledFromCss() throws Exception {
        runOnFx(() -> {
            RXFormPane form = new RXFormPane();
            form.setStyle("-rx-label-placement: top; -rx-label-halignment: left; -rx-pref-label-width: 90px;"
                    + "-rx-max-label-width: 91px; -rx-min-content-width: 92px; -rx-label-gap: 9px;"
                    + "-fx-hgap: 10px; -fx-vgap: 11px; -rx-max-columns: 3;");
            new Scene(form);
            form.applyCss();

            assertEquals(LabelPlacement.TOP, form.getLabelPlacement());
            assertEquals(HPos.LEFT, form.getLabelHalignment());
            assertEquals(90.0, form.getPrefLabelWidth());
            assertEquals(91.0, form.getMaxLabelWidth());
            assertEquals(92.0, form.getMinContentWidth());
            assertEquals(9.0, form.getLabelGap());
            assertEquals(10.0, form.getHgap());
            assertEquals(11.0, form.getVgap());
            assertEquals(3, form.getMaxColumns());
        });
    }

    @Test
    public void loadedFromFxml() throws Exception {
        runOnFx(() -> {
            String fxml = """
                    <?import io.github.leewyatt.rxcontrols.layout.RXFormItem?>
                    <?import io.github.leewyatt.rxcontrols.layout.RXFormPane?>
                    <?import javafx.scene.control.Separator?>
                    <?import javafx.scene.control.TextField?>
                    <RXFormPane xmlns:fx="http://javafx.com/fxml" maxColumns="2" labelPlacement="TOP">
                        <RXFormItem label="Name" required="true" helpText="As in the passport">
                            <TextField fx:id="name"/>
                        </RXFormItem>
                        <Separator/>
                        <RXFormItem label="Address" RXFormPane.columnSpan="2"><TextField/></RXFormItem>
                    </RXFormPane>
                    """;
            RXFormPane form;
            try {
                form = new FXMLLoader().load(new ByteArrayInputStream(fxml.getBytes(StandardCharsets.UTF_8)));
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
            RXFormItem name = (RXFormItem) form.getChildren().get(0);

            assertEquals(2, form.getMaxColumns());
            assertEquals(LabelPlacement.TOP, form.getLabelPlacement());
            assertEquals("Name", name.getLabel());
            assertTrue(name.isRequired());
            assertEquals("As in the passport", name.getHelpText());
            assertEquals("name", name.getContent().getId());
            assertEquals(2, RXFormPane.getColumnSpan(form.getChildren().get(2)));
        });
    }

    private static RXFormItem item(String label) {
        return new RXFormItem(label, new TextField());
    }

    private static double lineHeight(Region label) {
        return label.getHeight() - label.snappedBottomInset();
    }

    private static double textMiddle(RXFormItem item) {
        return textBaseline(label(item)) - 0.35 * 12.0;
    }

    private static void assertOnGrid(double value, double scale, String message) {
        assertEquals(Math.rint(value * scale), value * scale, SCENE_EPSILON, message);
    }
}
