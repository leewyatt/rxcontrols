package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.ripple.RippleLayer;
import io.github.leewyatt.rxcontrols.skins.RXColorPickerSkin;
import javafx.beans.property.SimpleObjectProperty;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.scene.AccessibleAttribute;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.PopupControl;
import javafx.scene.control.SkinBase;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import javafx.stage.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static io.github.leewyatt.rxcontrols.PickerTestSupport.hasPseudoClass;
import static io.github.leewyatt.rxcontrols.PickerTestSupport.runOnFx;
import static io.github.leewyatt.rxcontrols.PickerTestSupport.uncaughtDuring;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests {@link RXColorPicker} with its real popup: opening and closing by
 * pointer and keyboard, live edits written to the picker with one action per
 * edit, value and format kept in step with the popup's view, a bound value
 * locking input, keys routed away from the picker and dialogs, a close when the
 * focus of the window moves to another node, Escape dropping
 * unfinished text, reopening from a window-side close, actions deferred past
 * the close, skin replacement, and the nested format menu.
 */
public class RXColorPickerPopupTest {

    private Stage stage;
    private RXColorPicker picker;
    private final AtomicInteger actions = new AtomicInteger();

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        PickerTestSupport.startToolkit();
    }

    @AfterEach
    public void closeStage() throws InterruptedException {
        runOnFx(() -> {
            PickerTestSupport.hideAllPopups();
            if (stage != null) {
                stage.hide();
            }
        });
    }

    private void show(RXColorPicker colorPicker) {
        picker = colorPicker;
        picker.addEventHandler(ActionEvent.ACTION, event -> actions.incrementAndGet());
        StackPane root = new StackPane(picker);
        stage = new Stage();
        stage.setScene(new Scene(root, 600, 700));
        stage.show();
        root.applyCss();
        root.layout();
    }

    private static PopupControl popup(String styleClass) {
        for (Window window : Window.getWindows()) {
            if (window instanceof PopupControl && window.isShowing()
                    && ((PopupControl) window).getStyleClass().contains(styleClass)) {
                PopupControl popup = (PopupControl) window;
                popup.getScene().getRoot().applyCss();
                popup.getScene().getRoot().layout();
                return popup;
            }
        }
        return null;
    }

    private static RXColorView popupView() {
        PopupControl popup = popup("rx-color-picker-popup");
        assertNotNull(popup, "the picker popup is not showing");
        return (RXColorView) popup.getScene().getRoot().lookup(".rx-color-view");
    }

    private static void click(Node node) {
        node.fireEvent(new MouseEvent(MouseEvent.MOUSE_CLICKED, 0, 0, 0, 0, MouseButton.PRIMARY, 1,
                false, false, false, false, false, false, false, true, false, false, null));
    }

    private static void mouse(Region region, EventType<MouseEvent> type, double fx, double fy) {
        Point2D scene = region.localToScene(fx * region.getWidth(), fy * region.getHeight());
        region.fireEvent(new MouseEvent(type, scene.getX(), scene.getY(), scene.getX(), scene.getY(),
                MouseButton.PRIMARY, 1, false, false, false, false, type != MouseEvent.MOUSE_RELEASED,
                false, false, true, false, false, null));
    }

    private static void key(Node node, KeyCode code, boolean alt) {
        node.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, alt, false));
    }

    private void open() {
        click(picker.lookup(".display"));
        assertTrue(picker.isShowing());
    }

    private void relayout() {
        picker.getScene().getRoot().applyCss();
        picker.getScene().getRoot().layout();
    }

    // ==================== Focus ====================

    @Test
    public void movingTheFocusOfTheWindowElsewhereClosesThePopupAndLeavesTheFocusThere()
            throws InterruptedException {
        runOnFx(() -> {
            picker = new RXColorPicker();
            TextField field = new TextField();
            StackPane root = new StackPane(new VBox(picker, field));
            stage = new Stage();
            stage.setScene(new Scene(root, 600, 700));
            stage.show();
            root.applyCss();
            root.layout();

            open();
            field.requestFocus();
            assertFalse(picker.isShowing());
            assertNull(popup("rx-color-picker-popup"));
            assertSame(field, field.getScene().getFocusOwner());
        });
    }

    // ==================== Defaults ====================

    @Test
    public void defaultsToWhiteAndReadsTheColor() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            assertEquals(Color.WHITE, picker.getValue());
            assertEquals("#FFFFFF", picker.queryAccessibleAttribute(AccessibleAttribute.TEXT));
            assertFalse(picker.lookup(".rx-color-picker > .display > .label").isVisible());
            picker.setShowText(true);
            picker.setValue(Color.rgb(22, 119, 255, 128 / 255.0));
            assertEquals("#1677FF80", ((Label) picker.lookup(".rx-color-picker > .display > .label")).getText());
            picker.setFormat(RXColorFormat.RGB);
            assertEquals("rgba(22, 119, 255, 0.5)", ((Label) picker.lookup(".rx-color-picker > .display > .label")).getText());
            picker.setPromptText("No color");
            picker.setValue(null);
            assertTrue(hasPseudoClass(picker, "empty"));
            assertEquals("No color", ((Label) picker.lookup(".rx-color-picker > .display > .label")).getText());
            assertEquals("No color", picker.queryAccessibleAttribute(AccessibleAttribute.TEXT));
        });
    }

    @Test
    public void theTriggerKeepsItsWidthWhileTheValueChanges() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            picker.setShowText(true);
            picker.setPromptText("None");
            List<Color> values = List.of(Color.WHITE, Color.BLACK, Color.web("#1677FF"), Color.web("#DDDDDD"),
                    Color.web("#111111"), Color.rgb(22, 119, 255, 128 / 255.0), Color.rgb(0, 0, 0, 0.01),
                    Color.rgb(200, 200, 200, 254 / 255.0), Color.rgb(200, 200, 200, 1 / 255.0));
            for (RXColorFormat format : RXColorFormat.values()) {
                picker.setFormat(format);
                Double width = null;
                for (Color value : values) {
                    picker.setValue(value);
                    picker.applyCss();
                    double pref = picker.prefWidth(-1);
                    if (width == null) {
                        width = pref;
                    }
                    assertEquals(width, pref, 0.0, format + " " + value);
                }
                picker.setValue(null);
                picker.applyCss();
                assertEquals(width, picker.prefWidth(-1), 0.0, format + " prompt");
            }
        });
    }

    // The copy button sits at the right edge; a shorter text must still narrow the
    // laid-out picker, not just its preferred width.
    @Test
    public void thePickerNarrowsWhenItsTextGetsShorterBesideTheCopyButton() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker(Color.web("#1677FF")));
            picker.setCopyButtonVisible(true);
            picker.setShowText(true);
            picker.setFormat(RXColorFormat.RGB);
            relayout();
            double rgbWidth = picker.getWidth();

            picker.setFormat(RXColorFormat.HEX);
            relayout();
            assertTrue(picker.getWidth() < rgbWidth, "a shorter format narrows the picker");
            assertEquals(picker.prefWidth(-1), picker.getWidth(), 0.0);

            picker.setShowText(false);
            relayout();
            assertEquals(picker.prefWidth(-1), picker.getWidth(), 0.0, "without text only the swatch and the button");
        });
    }

    // As on the native ColorPicker: a size set on the picker, in code or CSS, sizes it,
    // while a picker left alone keeps to its content instead of filling its parent.
    @Test
    public void aPreferredSizeSetOnThePickerSizesIt() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker(Color.web("#1677FF")));
            double contentWidth = picker.getWidth();
            assertEquals(picker.prefWidth(-1), contentWidth, 0.0, "it does not fill its parent");
            assertTrue(contentWidth < 300.0 && picker.getHeight() < 40.0);

            picker.setPrefSize(300.0, 40.0);
            relayout();
            assertEquals(300.0, picker.getWidth(), 0.0);
            assertEquals(40.0, picker.getHeight(), 0.0);
            Node arrowButton = picker.lookup(".arrow-button");
            assertEquals(picker.getWidth() - picker.snappedRightInset(), arrowButton.getBoundsInParent().getMaxX(),
                    0.5, "the arrow stays at the end");

            picker.setPrefSize(Region.USE_COMPUTED_SIZE, Region.USE_COMPUTED_SIZE);
            picker.setStyle("-fx-pref-width: 260px;");
            relayout();
            assertEquals(260.0, picker.getWidth(), 0.0, "a width from CSS");
        });
    }

    // Beside a label in a baseline-aligned row the color text shares the label's baseline,
    // also with a height set on the picker.
    @Test
    public void theTextSitsOnTheBaselineOfTextBesideIt() throws InterruptedException {
        runOnFx(() -> {
            RXColorPicker withText = new RXColorPicker(Color.web("#1677FF"));
            withText.setShowText(true);
            assertEquals(0.0, BaselineTestSupport.textOffsetFromLabel(withText), 0.5);

            RXColorPicker tall = new RXColorPicker(Color.web("#1677FF"));
            tall.setShowText(true);
            tall.setPrefHeight(48.0);
            assertEquals(0.0, BaselineTestSupport.textOffsetFromLabel(tall), 0.5, "with a height set");
        });
    }

    // ==================== Arrow ====================

    @Test
    public void theArrowComesLastByDefaultStaysWhileOpenAndCanBeHidden() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            picker.setCopyButtonVisible(true);
            relayout();
            Region arrowButton = (Region) picker.lookup(".arrow-button");
            Node arrow = arrowButton.lookup(".arrow");
            Node copy = picker.lookup(".rx-color-picker > .rx-copy-button");
            double end = picker.getWidth() - picker.snappedRightInset();
            assertTrue(picker.isArrowVisible());
            assertTrue(arrowButton.isVisible() && arrowButton.isManaged());
            assertEquals(end, arrowButton.getBoundsInParent().getMaxX(), 0.5, "the arrow comes last");
            assertTrue(copy.getBoundsInParent().getMaxX() < arrowButton.getBoundsInParent().getMinX(),
                    "the copy button comes before it");
            assertEquals(0.0, arrow.getRotate(), 0.0);

            open();
            picker.applyCss();
            assertEquals(0.0, arrow.getRotate(), 0.0, "it keeps pointing down, as on a combo box");
            picker.hide();

            double withArrow = picker.getWidth();
            double arrowWidth = arrowButton.prefWidth(-1);
            picker.setArrowVisible(false);
            relayout();
            assertFalse(arrowButton.isVisible() || arrowButton.isManaged());
            assertEquals(withArrow - 4.0 - arrowWidth, picker.getWidth(), 0.5, "the arrow and its gap are gone");
            assertEquals(picker.getWidth() - picker.snappedRightInset(), copy.getBoundsInParent().getMaxX(), 0.5,
                    "the copy button takes the end");
        });
    }

    // ==================== Copy button ====================

    // The system clipboard is never written: the content is read from the factory,
    // and actions are fired only with no color, when there is nothing to copy.
    @Test
    public void theCopyButtonCopiesTheFormatTextAndNeverActs() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker(Color.rgb(22, 119, 255, 128 / 255.0)));
            RXCopyButton button = (RXCopyButton) picker.lookup(".rx-color-picker > .rx-copy-button");
            assertFalse(button.isVisible());
            assertFalse(button.isManaged());
            double hiddenWidth = picker.prefWidth(-1);
            KeyEvent copyKey = copyKey();
            picker.fireEvent(copyKey);

            picker.setCopyButtonVisible(true);
            picker.applyCss();
            assertTrue(button.isVisible());
            assertTrue(button.isManaged());
            assertFalse(button.isFocusTraversable());
            double shownWidth = picker.prefWidth(-1);
            assertTrue(shownWidth > hiddenWidth);
            picker.getParent().layout();
            assertTrue(button.getWidth() > 0.0);
            assertEquals(button.getWidth(), button.getHeight(), 0.0);
            assertEquals("#1677FF80", button.getContentFactory().get().getString());
            picker.setFormat(RXColorFormat.RGB);
            assertEquals("rgba(22, 119, 255, 0.5)", button.getContentFactory().get().getString());

            picker.setValue(null);
            assertFalse(button.isVisible());
            assertTrue(button.isManaged());
            assertEquals(shownWidth, picker.prefWidth(-1), 0.0);
            assertTrue(button.getContentFactory().get().isEmpty());
            button.fireEvent(new ActionEvent());
            picker.fireEvent(copyKey());
            assertEquals(0, actions.get());
            assertFalse(picker.isShowing());
            picker.setValue(Color.BLACK);
            assertTrue(button.isVisible());
        });
    }

    @Test
    public void clicksAnywhereButTheCopyButtonOpenThePopup() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            picker.setCopyButtonVisible(true);
            picker.getParent().layout();
            click(picker.lookup(".rx-color-picker > .rx-copy-button"));
            assertFalse(picker.isShowing());
            click(picker);
            assertTrue(picker.isShowing());
            click(picker);
            assertFalse(picker.isShowing());
        });
    }

    private static KeyEvent copyKey() {
        boolean mac = System.getProperty("os.name", "").toLowerCase().startsWith("mac");
        return new KeyEvent(KeyEvent.KEY_PRESSED, "c", "c", KeyCode.C, false, !mac, false, mac);
    }

    @Test
    public void triggerRulesStayOutOfThePopup() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
            RXColorView view = popupView();
            Region preview = (Region) view.lookup(".preview");
            Region trigger = (Region) picker.lookup(".display > .swatch");
            // The popup's view descends from the picker in the cascade; the trigger's
            // swatch size and corners must not reach the view's own swatches.
            assertEquals(4.0, preview.getBackground().getFills().get(0).getRadii().getTopLeftHorizontalRadius(), 0.0);
            assertTrue(preview.getHeight() != trigger.getHeight() || preview.getWidth() != trigger.getWidth());
        });
    }

    @Test
    public void swatchCopyButtonAndIconFollowTheFont() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            picker.setCopyButtonVisible(true);
            for (double fontSize : new double[]{10.0, 26.0}) {
                picker.setStyle("-fx-font-size: " + fontSize + "px;");
                picker.getParent().applyCss();
                picker.getParent().layout();
                Region swatch = (Region) picker.lookup(".display > .swatch");
                Region button = (Region) picker.lookup(".rx-color-picker > .rx-copy-button");
                Region icon = (Region) button.lookup(".copy-face > .indicator");
                Region text = (Region) picker.lookup(".rx-color-picker > .display > .label");
                assertEquals(text.prefHeight(-1), swatch.getHeight(), 1.0, "the swatch is a line of text at " + fontSize);
                assertEquals(swatch.getHeight(), button.getHeight(), 0.0, "the copy button matches the swatch at " + fontSize);
                assertEquals(fontSize * 14.0 / 13.0, icon.prefWidth(-1), 0.5, "the icon follows the font at " + fontSize);
                assertTrue(icon.prefHeight(-1) <= button.getHeight(), "the icon fits the button at " + fontSize);
            }
        });
    }

    // ==================== Ripple ====================

    @Test
    public void rippleStyleablesAreExposedAndStyledAsTheSelectionBox() throws InterruptedException {
        runOnFx(() -> {
            List<String> names = RXColorPicker.getClassCssMetaData().stream().map(CssMetaData::getProperty).toList();
            assertTrue(names.containsAll(List.of("-rx-ripple-fill", "-rx-ripple-opacity", "-rx-ripple-enabled",
                    "-rx-ripple-state-overlay-enabled")));
            show(new RXColorPicker());
            assertTrue(picker.isRippleEnabled());
            assertFalse(picker.isStateOverlayEnabled(), "hover is the frame's own lightening");
            assertEquals(0.12, picker.getRippleOpacity(), 1e-9);
        });
    }

    @Test
    public void aPressOnThePickerPlaysARippleButNotOnTheCopyButton() throws InterruptedException {
        runOnFx(() -> {
            RXColorPicker colorPicker = new RXColorPicker(Color.web("#1e88e5"));
            colorPicker.setCopyButtonVisible(true);
            show(colorPicker);
            RippleLayer layer = (RippleLayer) picker.getChildrenUnmodifiable().get(0);
            int idle = layer.getChildrenUnmodifiable().size();

            mouse((Region) picker.lookup(".rx-color-picker > .rx-copy-button"), MouseEvent.MOUSE_PRESSED, 0.5, 0.5);
            assertEquals(idle, layer.getChildrenUnmodifiable().size(), "the copy button has its own feedback");

            mouse((Region) picker.lookup(".display"), MouseEvent.MOUSE_PRESSED, 0.5, 0.5);
            assertTrue(layer.getChildrenUnmodifiable().size() > idle, "a press on the field plays a ripple");
        });
    }

    @Test
    public void openingFromTheKeyboardPlaysARippleUnlessTurnedOff() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            RippleLayer layer = (RippleLayer) picker.getChildrenUnmodifiable().get(0);
            int idle = layer.getChildrenUnmodifiable().size();
            picker.setRippleEnabled(false);
            key(picker, KeyCode.SPACE, false);
            assertTrue(picker.isShowing());
            assertEquals(idle, layer.getChildrenUnmodifiable().size(), "a turned-off ripple stays off");

            key(picker, KeyCode.ESCAPE, false);
            picker.setRippleEnabled(true);
            key(picker, KeyCode.SPACE, false);
            assertTrue(picker.isShowing());
            assertTrue(layer.getChildrenUnmodifiable().size() > idle, "opening from the keyboard plays a ripple");
        });
    }

    // ==================== Opening and closing ====================

    @Test
    public void clickingTheTriggerOpensAndClosesThePopup() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
            assertNotNull(popup("rx-color-picker-popup"));
            assertTrue(hasPseudoClass(picker, "showing"));
            click(picker.lookup(".display"));
            assertFalse(picker.isShowing());
            assertNull(popup("rx-color-picker-popup"));
        });
    }

    @Test
    public void spaceOpensAndEnterIsLeftToTheForm() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            KeyEvent enter = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ENTER, false, false, false, false);
            AtomicBoolean enterReachedRoot = new AtomicBoolean();
            picker.getParent().addEventHandler(KeyEvent.KEY_PRESSED, event -> {
                if (event.getCode() == KeyCode.ENTER) {
                    enterReachedRoot.set(true);
                }
            });
            picker.fireEvent(enter);
            assertFalse(picker.isShowing());
            assertTrue(enterReachedRoot.get());
            key(picker, KeyCode.SPACE, false);
            assertTrue(picker.isShowing());
            key(picker, KeyCode.ESCAPE, false);
            assertFalse(picker.isShowing());
            key(picker, KeyCode.DOWN, true);
            assertTrue(picker.isShowing());
        });
    }

    @Test
    public void disablingClosesThePopup() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
            picker.setDisable(true);
            assertFalse(picker.isShowing());
            picker.show();
            assertFalse(picker.isShowing());
        });
    }

    @Test
    public void openingMovesTheFocusToTheArea() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
        });
        runOnFx(() -> {
            RXColorView view = popupView();
            Node focused = view.getScene().getFocusOwner();
            assertNotNull(focused);
            assertTrue(focused.getStyleClass().contains("area"), String.valueOf(focused));
        });
    }

    // ==================== Value sync ====================

    @Test
    public void popupEditsWriteThePickerLiveWithOneAction() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker(Color.web("#1677ff")));
            open();
            RXColorView view = popupView();
            Region area = (Region) view.lookup(".area");
            mouse(area, MouseEvent.MOUSE_PRESSED, 0.5, 0.5);
            assertEquals(view.getValue(), picker.getValue());
            mouse(area, MouseEvent.MOUSE_DRAGGED, 0.6, 0.6);
            assertEquals(view.getValue(), picker.getValue());
            assertEquals(0, actions.get());
            mouse(area, MouseEvent.MOUSE_RELEASED, 0.6, 0.6);
            assertEquals(1, actions.get());
            assertTrue(picker.isShowing());

            picker.setValue(Color.RED);
            assertEquals(Color.RED, view.getValue());
            assertEquals(1, actions.get());
        });
    }

    @Test
    public void aBoundPickerLocksThePopupUntilUnbound() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            picker.valueProperty().bind(new SimpleObjectProperty<>(Color.BLUE));
            open();
            RXColorView view = popupView();
            Region area = (Region) view.lookup(".area");
            mouse(area, MouseEvent.MOUSE_PRESSED, 0.5, 0.5);
            mouse(area, MouseEvent.MOUSE_RELEASED, 0.5, 0.5);
            assertEquals(Color.BLUE, picker.getValue());
            assertEquals(Color.BLUE, view.getValue());
            assertEquals(0, actions.get());

            picker.valueProperty().unbind();
            mouse(area, MouseEvent.MOUSE_PRESSED, 0.5, 0.5);
            mouse(area, MouseEvent.MOUSE_RELEASED, 0.5, 0.5);
            assertEquals(view.getValue(), picker.getValue());
            assertFalse(Color.BLUE.equals(picker.getValue()));
            assertEquals(1, actions.get());
        });
    }

    @Test
    public void theFormatFollowsBothWaysAndABoundFormatWins() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
            RXColorView view = popupView();
            picker.setFormat(RXColorFormat.RGB);
            assertEquals(RXColorFormat.RGB, view.getFormat());
            view.setFormat(RXColorFormat.HSB);
            assertEquals(RXColorFormat.HSB, picker.getFormat());

            picker.formatProperty().bind(new SimpleObjectProperty<>(RXColorFormat.HEX));
            List<Throwable> errors = uncaughtDuring(() -> view.setFormat(RXColorFormat.RGB));
            assertTrue(errors.isEmpty(), errors.toString());
            assertEquals(RXColorFormat.HEX, view.getFormat());
        });
    }

    // ==================== Keys ====================

    // Binding to the value already there, and unbinding, send no notification.
    @Test
    public void aFieldFollowsTheLockAsItEngagesAndLifts() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker(Color.WHITE));
            open();
            TextField hex = (TextField) popupView().lookup(".hex-field");
            picker.valueProperty().bind(new SimpleObjectProperty<>(Color.WHITE));
            hex.selectAll();
            typeKeys(hex, "a");
            assertEquals("FFFFFF", hex.getText(), "a locked field takes no typing");

            picker.valueProperty().bind(new SimpleObjectProperty<>(Color.RED));
            picker.valueProperty().unbind();
            hex.selectAll();
            typeKeys(hex, "00ff00");
            assertEquals(Color.LIME, picker.getValue(), "unbound, the field takes typing again");
        });
    }

    private static void typeKeys(Node node, String text) {
        for (char c : text.toCharArray()) {
            node.fireEvent(new KeyEvent(KeyEvent.KEY_TYPED, String.valueOf(c), "", KeyCode.UNDEFINED,
                    false, false, false, false));
        }
    }

    @Test
    public void bindingThePickerMidDragEndsTheGesture() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker(Color.WHITE));
            open();
            RXColorView view = popupView();
            Region hue = (Region) view.lookup(".hue-slider");
            mouse(hue, MouseEvent.MOUSE_PRESSED, 0.2, 0.5);
            Object hueBefore = hue.queryAccessibleAttribute(AccessibleAttribute.TEXT);
            picker.valueProperty().bind(new SimpleObjectProperty<>(Color.WHITE));
            mouse(hue, MouseEvent.MOUSE_DRAGGED, 0.8, 0.5);
            assertEquals(hueBefore, hue.queryAccessibleAttribute(AccessibleAttribute.TEXT), "the hue holds");
            assertFalse(view.isValueChanging());
            mouse(hue, MouseEvent.MOUSE_RELEASED, 0.8, 0.5);
            assertEquals(0, actions.get());

            picker.valueProperty().unbind();
            mouse(hue, MouseEvent.MOUSE_PRESSED, 0.8, 0.5);
            assertTrue(view.isValueChanging(), "a new gesture starts once unbound");
            mouse(hue, MouseEvent.MOUSE_RELEASED, 0.8, 0.5);
        });
    }

    @Test
    public void aFormatSetByAValueListenerSurvivesThePopupEdit() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            picker.setClearable(true);
            open();
            RXColorView view = popupView();
            picker.valueProperty().addListener((obs, old, value) -> picker.setFormat(RXColorFormat.RGB));
            click(view.lookup(".clear-button"));
            assertNull(picker.getValue());
            assertEquals(RXColorFormat.RGB, picker.getFormat());
            assertEquals(RXColorFormat.RGB, view.getFormat());
            assertEquals(1, actions.get());
        });
    }

    @Test
    public void aValueSetByAFormatListenerReachesTheView() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
            RXColorView view = popupView();
            picker.formatProperty().addListener((obs, old, format) -> picker.setValue(Color.RED));
            // What a pick in the popup's format menu does.
            view.setFormat(RXColorFormat.RGB);
            assertEquals(RXColorFormat.RGB, picker.getFormat());
            assertEquals(Color.RED, picker.getValue());
            assertEquals(Color.RED, view.getValue());
        });
    }

    @Test
    public void aValueAListenerPutsBackReachesTheViewWithoutAnAction() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker(Color.WHITE));
            open();
            RXColorView view = popupView();
            picker.valueProperty().addListener((obs, old, value) -> picker.setValue(Color.WHITE));
            Region area = (Region) view.lookup(".area");
            mouse(area, MouseEvent.MOUSE_PRESSED, 0.5, 0.5);
            mouse(area, MouseEvent.MOUSE_RELEASED, 0.5, 0.5);
            assertEquals(Color.WHITE, picker.getValue());
            assertEquals(Color.WHITE, view.getValue());
            assertEquals(0, actions.get());
        });
    }

    @Test
    public void escapeInAFieldClosesAndDropsTheUnfinishedText() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
            RXColorView view = popupView();
            TextField hex = (TextField) view.lookup(".hex-field");
            hex.replaceText(0, hex.getLength(), "abc");
            key(hex, KeyCode.ESCAPE, false);
            assertFalse(picker.isShowing());
            assertEquals(Color.WHITE, picker.getValue());
            assertEquals("FFFFFF", hex.getText());
        });
    }

    @Test
    public void keysThePopupDoesNotUseNeverLeaveIt() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
            RXColorView view = popupView();
            AtomicInteger leaked = new AtomicInteger();
            view.getParent().addEventHandler(KeyEvent.KEY_PRESSED, event -> leaked.incrementAndGet());
            key(view.lookup(".area"), KeyCode.SPACE, false);
            key(view.lookup(".area"), KeyCode.ENTER, false);
            key(view.lookup(".hex-field"), KeyCode.ENTER, false);
            assertEquals(0, leaked.get());
            assertTrue(picker.isShowing());
        });
    }

    // ==================== Window-side close ====================

    @Test
    public void reopeningWhenTheWindowClosesThePopupWorks() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            AtomicBoolean reopened = new AtomicBoolean();
            picker.showingProperty().addListener((obs, was, is) -> {
                if (!is && !reopened.get()) {
                    reopened.set(true);
                    picker.show();
                }
            });
            open();
            List<Throwable> errors = uncaughtDuring(() -> popup("rx-color-picker-popup").hide());
            assertTrue(errors.isEmpty(), errors.toString());
        });
        runOnFx(() -> {
            assertTrue(picker.isShowing());
            assertNotNull(popup("rx-color-picker-popup"));
            List<Throwable> errors = uncaughtDuring(() -> popup("rx-color-picker-popup").hide());
            assertTrue(errors.isEmpty(), errors.toString());
            assertFalse(picker.isShowing());
        });
    }

    @Test
    public void anEditEndedByTheCloseActsAfterItAndMayReopen() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            picker.setOnAction(event -> picker.show());
            open();
            Region area = (Region) popupView().lookup(".area");
            mouse(area, MouseEvent.MOUSE_PRESSED, 0.5, 0.5);
            List<Throwable> errors = uncaughtDuring(() -> popup("rx-color-picker-popup").hide());
            assertTrue(errors.isEmpty(), errors.toString());
            assertFalse(picker.isShowing());
            assertEquals(0, actions.get());
        });
        runOnFx(() -> {
            assertEquals(1, actions.get());
        });
        runOnFx(() -> {
            assertTrue(picker.isShowing());
            assertNotNull(popup("rx-color-picker-popup"));
        });
    }

    // ==================== Skin ====================

    @Test
    public void aSkinRemovedByAValueListenerStopsAfterThePopupEdit() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            picker.setClearable(true);
            open();
            Node clear = popupView().lookup(".clear-button");
            picker.valueProperty().addListener((obs, old, value) -> picker.setSkin(null));
            List<Throwable> errors = uncaughtDuring(() -> click(clear));
            assertTrue(errors.isEmpty(), errors.toString());
            assertNull(picker.getValue());
        });
    }

    @Test
    public void aSkinRemovedWhenThePopupOpensStopsBeforeItsRipple() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            picker.showingProperty().addListener((obs, was, is) -> {
                if (is) {
                    picker.setSkin(null);
                }
            });
            List<Throwable> errors = uncaughtDuring(() -> key(picker, KeyCode.SPACE, false));
            assertTrue(errors.isEmpty(), errors.toString());
            assertNull(picker.getSkin());
        });
    }

    @Test
    public void aSkinOfAnotherClassFindsOnlyItsOwnNodes() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            picker.setCopyButtonVisible(true);
            Label other = new Label("other");
            picker.setSkin(new SkinBase<RXColorPicker>(picker) {
                {
                    getChildren().add(other);
                }
            });
            assertEquals(List.of(other), picker.getChildrenUnmodifiable());
        });
    }

    @Test
    public void aReplacedSkinReopensThePopup() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
            picker.setSkin(new RXColorPickerSkin(picker));
            assertTrue(picker.isShowing());
            assertNotNull(popup("rx-color-picker-popup"));
            long shown = Window.getWindows().stream()
                    .filter(window -> window instanceof PopupControl && window.isShowing()
                            && ((PopupControl) window).getStyleClass().contains("rx-color-picker-popup"))
                    .count();
            assertEquals(1, shown);
        });
    }

    // ==================== Nested format menu ====================

    @Test
    public void theFormatMenuClosesAloneAndItsPickKeepsThePopupOpen() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
            RXColorView view = popupView();
            click(view.lookup(".format-button"));
            PopupControl menu = popup("rx-menu-popup");
            assertNotNull(menu);
            RXMenuList list = (RXMenuList) menu.getScene().getRoot().lookup(".rx-menu-list");
            key(list, KeyCode.ESCAPE, false);
            assertNull(popup("rx-menu-popup"));
            assertTrue(picker.isShowing());

            click(view.lookup(".format-button"));
            menu = popup("rx-menu-popup");
            list = (RXMenuList) menu.getScene().getRoot().lookup(".rx-menu-list");
            list.activate(list.getItems().get(1));
            assertEquals(RXColorFormat.RGB, picker.getFormat());
            assertTrue(picker.isShowing());
            assertNotNull(popup("rx-color-picker-popup"));
        });
    }

    @Test
    public void theFormatMenuKeepsAComfortableWidth() throws InterruptedException {
        runOnFx(() -> {
            show(new RXColorPicker());
            open();
            click(popupView().lookup(".format-button"));
            PopupControl menu = popup("rx-menu-popup");
            assertNotNull(menu);
            RXMenuList list = (RXMenuList) menu.getScene().getRoot().lookup(".rx-menu-list");
            // Three-letter rows alone would make a sliver of a menu.
            // The menu is in the default font; its rows use a smaller one.
            double em = Font.getDefault().getSize();
            assertEquals(4.0 * em, list.getMinWidth(), 0.5);
            assertTrue(list.getWidth() >= 4.0 * em - 0.5);
        });
    }
}
