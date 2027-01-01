package io.github.leewyatt.rxcontrols.theme;

import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import atlantafx.base.theme.Theme;
import io.github.leewyatt.rxcontrols.RXAutoCompleteField;
import io.github.leewyatt.rxcontrols.RXCascader;
import io.github.leewyatt.rxcontrols.RXCascaderItem;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXChipInput;
import io.github.leewyatt.rxcontrols.RXColorPicker;
import io.github.leewyatt.rxcontrols.RXDatePicker;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXNumberSpinner;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.internal.popup.PopupSupport;
import io.github.leewyatt.rxcontrols.internal.popup.SuggestionListView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.stage.PopupWindow;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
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
 * the combo box family and the choice box, the RX input families, a material
 * field and a message label. The popups of marked controls, the scroll bars,
 * slot buttons and suggestion list of a marked text input keep their own
 * colors, and a warning does not cover a control's own error frame. Also pins
 * the documented limit that a JavaFX control outside every RX container gets
 * no frame color.
 */
class RXValidationStatesThemeTest {

    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("rx-invalid");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("rx-warning");
    private static final PseudoClass DANGER = PseudoClass.getPseudoClass("danger");
    private static final PseudoClass FOCUSED = PseudoClass.getPseudoClass("focused");
    private static final PseudoClass SHOWING = PseudoClass.getPseudoClass("showing");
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
        Platform.setImplicitExit(false);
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
            RXNumberSpinner spinner = marked(new RXNumberSpinner(), INVALID);
            styled(new VBox(field, picker, spinner));
            return List.of(edge(field), edge(picker), edge(spinner));
        });
        assertEquals(List.of(DANGER_COLOR, DANGER_COLOR, DANGER_COLOR), edges);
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
    void anInvalidMaterialFieldTakesTheDangerColorOnItsLineAndLabel() throws Exception {
        List<Paint> paints = onFx(() -> {
            RXMaterialTextField field = marked(new RXMaterialTextField(), INVALID);
            field.setPromptText("City");
            styled(new VBox(field));
            Region line = (Region) field.lookup(".activation-line");
            Label label = (Label) field.lookup(".rx-material-text-field > .label");
            return List.of(line.getBackground().getFills().get(0).getFill(), label.getTextFill());
        });
        assertEquals(List.of(DANGER_COLOR, DANGER_COLOR), paints);
    }

    @Test
    void theComboBoxFamilyAndTheChoiceBoxTakeTheMarkOnTheirFrame() throws Exception {
        List<Paint> frames = onFx(() -> {
            ComboBox<String> combo = marked(new ComboBox<>(), INVALID);
            ChoiceBox<String> choice = marked(new ChoiceBox<>(), WARNING);
            DatePicker date = marked(new DatePicker(), INVALID);
            ComboBox<String> editable = marked(new ComboBox<>(), WARNING);
            editable.setEditable(true);
            RXOverlayPane root = new RXOverlayPane(new VBox(combo, choice, date, editable));
            styled(root);
            // The editors are added in the first layout.
            root.applyCss();
            return List.of(frame(combo), frame(choice),
                    edge((Region) date.lookup(".text-field")), edge((Region) editable.lookup(".text-field")));
        });
        assertEquals(List.of(DANGER_COLOR, WARNING_COLOR, DANGER_COLOR, WARNING_COLOR), frames);
    }

    @Test
    void thePopupOfAnInvalidDatePickerKeepsItsOwnColors() throws Exception {
        List<List<Paint>> buttons = onFx(() -> {
            DatePicker plain = new DatePicker();
            DatePicker invalid = marked(new DatePicker(), INVALID);
            Stage stage = new Stage();
            stage.setScene(new Scene(new RXOverlayPane(new VBox(plain, invalid)), 300, 200));
            stage.show();
            try {
                return List.of(popupButtonFills(plain), popupButtonFills(invalid));
            } finally {
                stage.close();
            }
        });
        assertNotEquals(DANGER_COLOR, buttons.get(1).get(0));
        assertEquals(buttons.get(0), buttons.get(1));
    }

    @Test
    void theRxControlsWithAPopupTakeTheMarkOnTheirFrame() throws Exception {
        List<Color> edges = onFx(() -> {
            RXSelectBox<String> box = marked(new RXSelectBox<>(), INVALID);
            RXCascader<String> cascader = marked(new RXCascader<>(), INVALID);
            RXColorPicker colors = marked(new RXColorPicker(), WARNING);
            RXDatePicker date = marked(new RXDatePicker(), WARNING);
            RXSelectBox<String> focusedBox = marked(marked(new RXSelectBox<>(), INVALID), FOCUSED);
            RXCascader<String> focusedCascader = marked(marked(new RXCascader<>(), INVALID), FOCUSED);
            RXColorPicker focusedColors = marked(marked(new RXColorPicker(), WARNING), FOCUSED);
            RXDatePicker focusedDate = marked(marked(new RXDatePicker(), WARNING), FOCUSED);
            styled(new RXOverlayPane(new VBox(box, cascader, colors, date,
                    focusedBox, focusedCascader, focusedColors, focusedDate)));
            return List.of(
                    (Color) frame(display(box)), edge(display(cascader)), (Color) frame(colors), edge(date),
                    edge(display(focusedBox)), edge(display(focusedCascader)), edge(focusedColors), edge(focusedDate));
        });
        assertEquals(List.of(DANGER_COLOR, DANGER_COLOR, WARNING_COLOR, WARNING_COLOR,
                DANGER_COLOR, DANGER_COLOR, WARNING_COLOR, WARNING_COLOR), edges);
    }

    @Test
    void thePopupsOfInvalidRxControlsKeepTheirOwnColors() throws Exception {
        assertEquals(List.of(), onFx(() -> popupsThatDiffer(null)));
    }

    @Test
    void underAtlantaFxThePopupsOfInvalidRxControlsKeepTheThemesColors() throws Exception {
        assertEquals(List.of(), onFx(() -> popupsThatDiffer(new PrimerLight())));
        assertEquals(List.of(), onFx(() -> popupsThatDiffer(new PrimerDark())));
    }

    @Test
    void theScrollBarsSlotButtonsAndSuggestionsOfAnInvalidTextInputKeepTheirOwnColors() throws Exception {
        List<String> differ = onFx(() -> {
            Stage stage = new Stage();
            VBox content = new VBox();
            stage.setScene(new Scene(new RXOverlayPane(content), 400, 400));
            stage.show();
            try {
                TextArea plainArea = scrollingTextArea();
                TextArea invalidArea = marked(scrollingTextArea(), INVALID);
                RXTextField plainField = fieldWithAButton();
                RXTextField invalidField = marked(fieldWithAButton(), INVALID);
                RXAutoCompleteField plainSuggest = new RXAutoCompleteField();
                RXAutoCompleteField invalidSuggest = marked(new RXAutoCompleteField(), INVALID);
                content.getChildren().setAll(plainArea, invalidArea, plainField, invalidField,
                        plainSuggest, invalidSuggest);
                content.applyCss();
                content.layout();
                List<String> names = new ArrayList<>();
                if (!scrollBarFills(plainArea).equals(scrollBarFills(invalidArea))) {
                    names.add("scroll bars");
                }
                List<Paint> plainButton = new ArrayList<>();
                List<Paint> invalidButton = new ArrayList<>();
                collectFills(plainField.getTrailing(), plainButton);
                collectFills(invalidField.getTrailing(), invalidButton);
                if (!plainButton.equals(invalidButton)) {
                    names.add("slot button");
                }
                if (!suggestionFills(plainSuggest).equals(suggestionFills(invalidSuggest))) {
                    names.add("suggestions");
                }
                return names;
            } finally {
                stage.close();
            }
        });
        assertEquals(List.of(), differ);
    }

    @Test
    void aWarningDoesNotCoverTheOwnErrorOfAPickerOrAChipInput() throws Exception {
        List<Color> modena = onFx(() -> {
            List<Color> edges = new ArrayList<>();
            for (PseudoClass state : Arrays.asList(null, FOCUSED, SHOWING)) {
                edges.addAll(ownErrorEdges(state, false).subList(2, 4));
            }
            return edges;
        });
        assertEquals(Collections.nCopies(6, DANGER_COLOR), modena);
        List<Color> atlantaFx = onFx(() -> {
            Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
            try {
                return ownErrorEdges(null, true);
            } finally {
                Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            }
        });
        assertEquals(atlantaFx.subList(0, 2), atlantaFx.subList(2, 4));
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

    @Test
    void underAtlantaFxTheComboBoxFamilyTakesTheDangerColorAsItsOwnDangerStateDoes() throws Exception {
        List<Color> edges = onFx(() -> {
            Application.setUserAgentStylesheet(new PrimerLight().getUserAgentStylesheet());
            try {
                ComboBox<String> reference = marked(new ComboBox<>(), DANGER);
                ComboBox<String> invalid = marked(new ComboBox<>(), INVALID);
                ChoiceBox<String> choice = marked(new ChoiceBox<>(), INVALID);
                DatePicker date = marked(new DatePicker(), INVALID);
                RXOverlayPane root = new RXOverlayPane(new VBox(reference, invalid, choice, date));
                Scene scene = new Scene(root, 300, 300);
                RXAtlantaFXThemeBridge.install(scene);
                root.applyCss();
                root.layout();
                root.applyCss();
                return List.of(edge(reference), edge(invalid), edge(choice), edge(date),
                        edge((Region) date.lookup(".text-field")));
            } finally {
                Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            }
        });
        Color danger = edges.get(0);
        assertEquals(List.of(danger, danger, danger, danger, danger), edges);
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

    /** The layer Modena draws a button-like control's outer border with. */
    private static Paint frame(Region region) {
        return region.getBackground().getFills().get(1).getFill();
    }

    private static List<Paint> popupButtonFills(DatePicker picker) {
        picker.show();
        try {
            for (Window window : List.copyOf(Window.getWindows())) {
                if (window instanceof PopupWindow && window.isShowing()) {
                    Parent root = window.getScene().getRoot();
                    root.applyCss();
                    Region button = (Region) root.lookup(".date-picker-popup > * > .spinner > .button");
                    List<Paint> fills = new ArrayList<>();
                    button.getBackground().getFills().forEach(fill -> fills.add(fill.getFill()));
                    return fills;
                }
            }
            throw new AssertionError("The date popup did not open");
        } finally {
            picker.hide();
        }
    }

    /**
     * The RX controls whose popup differs between the plain and the invalid control,
     * under the given AtlantaFX theme with the bridge, or under Modena when it is null.
     */
    private static List<String> popupsThatDiffer(Theme theme) throws Exception {
        boolean atlantaFx = theme != null;
        if (atlantaFx) {
            Application.setUserAgentStylesheet(theme.getUserAgentStylesheet());
        }
        List<String> names = new ArrayList<>();
        Stage stage = new Stage();
        VBox content = new VBox();
        stage.setScene(new Scene(new RXOverlayPane(content), 400, 300));
        if (atlantaFx) {
            RXAtlantaFXThemeBridge.install(stage.getScene());
        }
        stage.show();
        try {
            for (Callable<Control> factory : List.<Callable<Control>>of(
                    RXValidationStatesThemeTest::multipleSelectBox,
                    RXValidationStatesThemeTest::multipleCascader,
                    RXColorPicker::new,
                    RXDatePicker::new)) {
                Control plain = factory.call();
                Control invalid = marked(factory.call(), INVALID);
                content.getChildren().setAll(plain, invalid);
                content.applyCss();
                content.layout();
                if (!controlPopupFills(plain).equals(controlPopupFills(invalid))) {
                    names.add(plain.getClass().getSimpleName());
                }
            }
            return names;
        } finally {
            stage.close();
            Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
        }
    }

    private static Region display(Control control) {
        return (Region) control.lookup(".display");
    }

    private static RXSelectBox<String> multipleSelectBox() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList("Red", "Green", "Blue"));
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.setSearchable(true);
        return box;
    }

    private static RXCascader<String> multipleCascader() {
        RXCascader<String> cascader = new RXCascader<>();
        RXCascaderItem<String> country = new RXCascaderItem<>("Canada");
        country.getChildren().add(new RXCascaderItem<>("Ontario"));
        cascader.getRootItems().add(country);
        cascader.setSelectionMode(SelectionMode.MULTIPLE);
        return cascader;
    }

    private static List<Paint> controlPopupFills(Control control) throws Exception {
        return popupFills(() -> control.getClass().getMethod("show").invoke(control),
                () -> control.getClass().getMethod("hide").invoke(control));
    }

    /** The popup the auto-completion of a field opens, anchored to it as the field's own is. */
    private static List<Paint> suggestionFills(TextField field) throws Exception {
        SuggestionListView<String> suggestions = new SuggestionListView<>();
        PopupSupport popup = new PopupSupport(suggestions);
        popup.setPopupStyleClass(SuggestionListView.POPUP_STYLE_CLASS);
        List<String> items = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            items.add("Item " + i);
        }
        suggestions.observeSuggestions(FXCollections.observableArrayList(items));
        try {
            return popupFills(() -> {
                popup.show(field);
                return null;
            }, () -> {
                popup.hide();
                return null;
            });
        } finally {
            suggestions.dispose();
            popup.dispose();
        }
    }

    /**
     * Opens a popup and lists the fills of every region in it, with every node that
     * takes the focus marked focused so that the focus rings count too.
     */
    private static List<Paint> popupFills(Callable<?> show, Callable<?> hide) throws Exception {
        show.call();
        try {
            for (Window window : List.copyOf(Window.getWindows())) {
                if (window instanceof PopupWindow && window.isShowing()) {
                    Parent root = window.getScene().getRoot();
                    root.applyCss();
                    root.layout();
                    markFocusable(root);
                    root.applyCss();
                    List<Paint> fills = new ArrayList<>();
                    collectFills(root, fills);
                    return fills;
                }
            }
            throw new AssertionError("The popup did not open");
        } finally {
            hide.call();
        }
    }

    private static TextArea scrollingTextArea() {
        TextArea area = new TextArea("line\n".repeat(40) + "x".repeat(400));
        area.setPrefRowCount(3);
        area.setPrefColumnCount(10);
        return area;
    }

    private static List<Paint> scrollBarFills(TextArea area) {
        List<Paint> fills = new ArrayList<>();
        for (Node bar : area.lookupAll(".scroll-bar")) {
            if (bar.isVisible()) {
                collectFills(bar, fills);
            }
        }
        if (fills.isEmpty()) {
            throw new AssertionError("The text area shows no scroll bar");
        }
        return fills;
    }

    private static RXTextField fieldWithAButton() {
        RXTextField field = new RXTextField();
        field.setTrailing(new Button("Send"));
        return field;
    }

    /**
     * A date picker whose value falls before its earliest date and a strict chip input
     * that rejected the typed text, both under a warning mark and the given state: their
     * frame edges before the mark, then after it. Under AtlantaFX when {@code atlantaFx}.
     */
    private static List<Color> ownErrorEdges(PseudoClass state, boolean atlantaFx) {
        RXDatePicker picker = new RXDatePicker();
        picker.setValue(LocalDate.of(2026, 12, 12));
        RXChipInput<String> chips = new RXChipInput<>();
        chips.setCustomInputPolicy(RXChipInput.CustomInputPolicy.STRICT);
        RXOverlayPane root = new RXOverlayPane(new VBox(picker, chips));
        Scene scene = new Scene(root, 300, 300);
        if (atlantaFx) {
            RXAtlantaFXThemeBridge.install(scene);
        }
        root.applyCss();
        root.layout();
        picker.setMinDate(LocalDate.of(2026, 12, 14));
        chips.setEditorText("unknown");
        chips.commitInput();
        if (state != null) {
            marked(picker, state);
            marked(chips, state == FOCUSED
                    ? PseudoClass.getPseudoClass("focus-within")
                    : PseudoClass.getPseudoClass("popup-showing"));
        }
        root.applyCss();
        List<Color> edges = new ArrayList<>(List.of(edge(picker), edge(chips)));
        marked(picker, WARNING);
        marked(chips, WARNING);
        root.applyCss();
        edges.add(edge(picker));
        edges.add(edge(chips));
        return edges;
    }

    private static void markFocusable(Node node) {
        if (node.isFocusTraversable()) {
            node.pseudoClassStateChanged(FOCUSED, true);
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                markFocusable(child);
            }
        }
    }

    private static void collectFills(Node node, List<Paint> fills) {
        if (node instanceof Region region && region.getBackground() != null) {
            region.getBackground().getFills().forEach(fill -> fills.add(fill.getFill()));
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                collectFills(child, fills);
            }
        }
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
