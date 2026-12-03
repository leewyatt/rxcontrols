package io.github.leewyatt.rxcontrols.samples.test;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCascader;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXColorPicker;
import io.github.leewyatt.rxcontrols.RXDatePicker;
import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXRadioButton;
import io.github.leewyatt.rxcontrols.RXSelectionBox;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.samples.support.ShowcaseThemes;
import javafx.application.Application;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.List;

/**
 * Manual check of baseline alignment. Every row is an {@code HBox} with
 * {@code Pos.BASELINE_LEFT}: a caption, the control, and trailing text. The red line runs
 * through the caption's baseline, so text in a control that reports its baseline correctly
 * sits on the line; {@code Δ} is how far the control's first text lies below (+) or above (−)
 * it. The first group holds the RX controls suspected of misreporting their baseline, the
 * second native and RX controls that line up, for comparison.
 */
public class BaselineAlignmentVerification extends Application {

    private static final String SAMPLE = "Agy text";

    private final List<BaselineRow> rows = new ArrayList<>();

    /** {@inheritDoc} */
    @Override
    public void start(Stage primaryStage) {
        Label steps = new Label("""
                Each row aligns its children by baseline. The red line is the baseline of the caption \
                on the left: the text inside the control and the trailing "Agy text" should sit on it. \
                Δ is the control text's offset from the line in pixels (red when more than 2 px off). \
                Switch themes to check each theme's padding.""");
        steps.setWrapText(true);

        ComboBox<ShowcaseThemes.ThemeChoice> themes = new ComboBox<>();
        ShowcaseThemes.bindPicker(themes);

        VBox suspected = group("Suspected",
                row("RXSelectionBox", selectionBox(false)),
                row("RXSelectionBox + graphic", selectionBox(true)),
                row("RXCascader", cascader()),
                row("RXColorPicker (colorLabelVisible)", colorPicker()),
                row("RXCheckBox", new RXCheckBox(SAMPLE)),
                row("RXRadioButton", new RXRadioButton(SAMPLE)),
                row("RXSwitchButton", switchButton()));
        VBox reference = group("Reference",
                row("ComboBox", comboBox()),
                row("ColorPicker", new ColorPicker(Color.web("#1677FF"))),
                row("CheckBox", new CheckBox(SAMPLE)),
                row("RadioButton", new RadioButton(SAMPLE)),
                row("TextField", new TextField(SAMPLE)),
                row("RXTextField", new RXTextField(SAMPLE)),
                row("RXDatePicker", datePicker()),
                row("RXMenuButton", new RXMenuButton(SAMPLE)),
                row("RXButton", new RXButton(SAMPLE)));

        VBox content = new VBox(16.0, steps, new HBox(10.0, new Label("Theme"), themes), suspected, reference);
        content.setPadding(new Insets(16.0));

        ScrollPane scroller = new ScrollPane(content);
        scroller.setFitToWidth(true);
        // A plain root carries the theme's background; a ScrollPane root would stay transparent.
        Scene scene = new Scene(new BorderPane(scroller), 760.0, 860.0);
        scene.getStylesheets().add(RXShowcaseApplication.shellStylesheet());
        ShowcaseThemes.register(scene);
        // The control's inner text is placed in the same pulse after its row, so measure afterwards.
        scene.addPostLayoutPulseListener(() -> rows.forEach(BaselineRow::measure));
        primaryStage.setScene(scene);
        primaryStage.setTitle("Baseline alignment");
        primaryStage.show();
    }

    // ==================== Controls ====================

    private static RXSelectionBox<String> selectionBox(boolean graphic) {
        RXSelectionBox<String> box = new RXSelectionBox<>(FXCollections.observableArrayList(SAMPLE, "Kotlin"));
        box.getSelectionModel().select(0);
        if (graphic) {
            box.setGraphic(new Circle(8.0, Color.web("#1677FF")));
        }
        return box;
    }

    private static RXCascader<String> cascader() {
        RXCascader<String> cascader = new RXCascader<>();
        cascader.setPromptText(SAMPLE);
        return cascader;
    }

    private static RXColorPicker colorPicker() {
        RXColorPicker picker = new RXColorPicker(Color.web("#1677FF"));
        picker.setColorLabelVisible(true);
        return picker;
    }

    private static RXSwitchButton switchButton() {
        RXSwitchButton button = new RXSwitchButton();
        button.setText(SAMPLE);
        return button;
    }

    private static ComboBox<String> comboBox() {
        ComboBox<String> combo = new ComboBox<>(FXCollections.observableArrayList(SAMPLE, "Kotlin"));
        combo.setValue(SAMPLE);
        return combo;
    }

    private static RXDatePicker datePicker() {
        RXDatePicker picker = new RXDatePicker();
        picker.setPromptText(SAMPLE);
        return picker;
    }

    // ==================== Layout ====================

    private BaselineRow row(String caption, Region control) {
        BaselineRow row = new BaselineRow(caption, control);
        rows.add(row);
        return row;
    }

    private static VBox group(String title, Node... rows) {
        Label header = new Label(title);
        header.setStyle("-fx-font-weight: bold;");
        VBox group = new VBox(14.0, header);
        group.getChildren().addAll(rows);
        return group;
    }

    /** One baseline-aligned row with a guide line through the caption's baseline. */
    private static final class BaselineRow extends Region {

        private final Label caption;
        private final Region control;
        private final Label delta = new Label();
        private final HBox row;
        private final Line guide = new Line();

        BaselineRow(String title, Region control) {
            this.control = control;
            caption = new Label(title);
            caption.setMinWidth(Region.USE_PREF_SIZE);
            caption.setPrefWidth(190.0);
            delta.setMinWidth(Region.USE_PREF_SIZE);
            row = new HBox(12.0, caption, control, new Label(SAMPLE), delta);
            row.setAlignment(Pos.BASELINE_LEFT);
            guide.setStroke(Color.RED);
            guide.setManaged(false);
            guide.setMouseTransparent(true);
            getChildren().addAll(row, guide);
        }

        @Override
        protected double computePrefWidth(double height) {
            return row.prefWidth(height);
        }

        @Override
        protected double computePrefHeight(double width) {
            return row.prefHeight(width);
        }

        @Override
        protected void layoutChildren() {
            row.resizeRelocate(0.0, 0.0, getWidth(), getHeight());
            // Half a pixel down so the 1 px line covers one device row instead of two.
            double y = snapPositionY(captionBaseline()) + 0.5;
            guide.setStartX(0.0);
            guide.setEndX(getWidth());
            guide.setStartY(y);
            guide.setEndY(y);
        }

        void measure() {
            Text text = firstText(control);
            if (text == null) {
                delta.setText("Δ –");
                return;
            }
            double textBaseline = sceneToLocal(text.localToScene(0.0,
                    text.getLayoutBounds().getMinY() + text.getBaselineOffset())).getY();
            double offset = textBaseline - captionBaseline();
            delta.setText(String.format("Δ %+.1f px", offset));
            delta.setStyle(Math.abs(offset) > 2.0 ? "-fx-text-fill: red;" : "");
        }

        private double captionBaseline() {
            return row.getLayoutY() + caption.getLayoutY() + caption.getBaselineOffset();
        }

        private static Text firstText(Node node) {
            if (!node.isVisible()) {
                return null;
            }
            if (node instanceof Text text) {
                return text.getText() == null || text.getText().isEmpty() ? null : text;
            }
            if (node instanceof Parent parent) {
                for (Node child : parent.getChildrenUnmodifiable()) {
                    Text found = firstText(child);
                    if (found != null) {
                        return found;
                    }
                }
            }
            return null;
        }
    }

    /**
     * Launches the verification window.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
