package io.github.leewyatt.rxcontrols.utils.validation;

import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.internal.DialogLayer;
import io.github.leewyatt.rxcontrols.internal.ValidationHintLayer;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.PickResult;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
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
 * The icons of {@link RXValidationFeedback} on a form shown in a real window
 * with real pulses: a revealed field that reports an error or a warning
 * carries an icon of that kind on its point, which follows the field and
 * hides while the point is out of sight; the tooltip lists the messages
 * except on the field the hint card shows; pressing the icon focuses the
 * field; fields in a dialog have their icons above it; icons can be turned
 * off and are not shown for fields with a label; leaving the scene or
 * disposing takes them away; without an overlay pane the form logs its
 * warning once; the theme colors them by kind, and reaches the
 * tooltip's window, where the messages have the tooltip's font size and are as
 * tall as their lines.
 */
class RXValidationIconTest {

    private static final long TIMEOUT_SECONDS = 10;
    // The JavaFX key under which Tooltip.install keeps a node's tooltip.
    private static final String TOOLTIP_KEY = "javafx.scene.control.Tooltip";
    private static final String NAME_SHORT = "Use at least 3 characters";
    private static final String EXAMPLE_ADDRESS = "Example addresses receive no mail";
    private static final Color DANGER = Color.web("#f56c6c");
    private static final Color WARNING = Color.web("#e6a23c");

    private final List<Stage> stages = new ArrayList<>();
    private Form form;

    @BeforeAll
    static void startToolkit() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        try {
            Platform.startup(started::countDown);
        } catch (IllegalStateException alreadyRunning) {
            started.countDown();
        }
        if (!started.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("JavaFX toolkit did not start");
        }
        Platform.setImplicitExit(false);
    }

    @AfterEach
    void closeWindows() {
        fx(() -> {
            if (form != null) {
                form.feedback.dispose();
                form.validator.dispose();
            }
            stages.forEach(Stage::close);
        });
    }

    // ==================== Marking ====================

    @Test
    void aRevealedFieldThatReportsCarriesAnIconOfItsKindUntilItIsFixed() {
        open();
        fx(() -> assertTrue(icons(form.root).isEmpty(), "an untouched form has no icons"));

        fx(() -> {
            form.validator.validate();
            form.button.requestFocus();
        });
        waitFor("two icons", () -> icons(form.root).size() == 2);
        fx(() -> {
            assertFalse(isWarning(iconOf(form.name)), "an error");
            assertTrue(isWarning(iconOf(form.email)), "a warning");
            assertNull(iconOf(form.city), "a field that passes has none");
        });

        fx(() -> form.name.setText("Ann"));
        waitFor("the fixed field loses its icon", () -> icons(form.root).size() == 1);
        fx(() -> assertNull(iconOf(form.name)));
    }

    @Test
    void theIconIsCenteredOnItsPointPlusTheOffset() {
        open();
        fx(() -> {
            form.validator.validate();
            form.button.requestFocus();
        });
        pulses();
        Region icon = call(() -> iconOf(form.name));
        fx(() -> {
            Bounds field = inLayer(form.name);
            assertCenter(icon, field.getMaxX(), field.getMinY(), "the top right corner by default");
            form.feedback.iconPosition(Pos.BOTTOM_LEFT).iconOffset(4.0, -2.0);
            assertCenter(icon, field.getMinX() + 4.0, field.getMaxY() - 2.0, "moved by the offset");
            form.name.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        });
        pulses();
        fx(() -> assertCenterOnScreen(icon, form.name,
                "a field from right to left: left and right swap, the offset with them"));

        fx(() -> {
            form.name.setNodeOrientation(NodeOrientation.INHERIT);
            form.root.setNodeOrientation(NodeOrientation.RIGHT_TO_LEFT);
        });
        pulses();
        fx(() -> assertCenterOnScreen(icon, form.name, "a whole page from right to left: the same"));
    }

    // The icon at BOTTOM_LEFT moved by (4, -2), from right to left: on the
    // field's right edge on the screen, 4 toward its left.
    private static void assertCenterOnScreen(Region icon, Node field, String message) {
        Bounds box = field.localToScene(field.getLayoutBounds());
        Bounds disc = icon.localToScene(icon.getLayoutBounds());
        assertEquals(box.getMaxX() - 4.0, disc.getCenterX(), 1.0, message + " (x)");
        assertEquals(box.getMaxY() - 2.0, disc.getCenterY(), 1.0, message + " (y)");
    }

    @Test
    void theIconFollowsItsFieldAndHidesWhileItsPointIsOutOfSight() {
        RXValidator validator = new RXValidator();
        RXValidationFeedback feedback = new RXValidationFeedback();
        List<TextField> fields = new ArrayList<>();
        AtomicReference<ScrollPane> scroll = new AtomicReference<>();
        AtomicReference<RXOverlayPane> root = new AtomicReference<>();
        fx(() -> {
            VBox box = new VBox(18.0);
            box.setPadding(new Insets(12.0));
            for (int i = 0; i < 12; i++) {
                TextField field = new TextField();
                RXCheck check = validator.check(field.textProperty()).rule(text -> !text.isBlank(), "Fill it in");
                feedback.show(check, field);
                fields.add(field);
                box.getChildren().add(field);
            }
            scroll.set(new ScrollPane(box));
            scroll.get().setFitToWidth(true);
            scroll.get().setPrefViewportHeight(160.0);
            root.set(new RXOverlayPane(new VBox(scroll.get())));
            show(root.get(), 320.0, 300.0);
            validator.validate();
        });
        pulses();
        TextField third = fields.get(2);
        Region icon = call(() -> iconIn(root.get(), third));
        double before = call(icon::getLayoutY);

        fx(() -> scroll.get().setVvalue(0.05));
        pulses();
        fx(() -> {
            assertTrue(icon.isVisible());
            Bounds field = layerOf(root.get()).sceneToLocal(third.localToScene(third.getLayoutBounds()));
            assertEquals(field.getMinY(), icon.getLayoutY() + icon.getHeight() / 2.0, 1.0, "still on its corner");
            assertTrue(icon.getLayoutY() < before, "moved up with the field");
        });

        fx(() -> scroll.get().setVvalue(0.3));
        pulses();
        fx(() -> assertFalse(icon.isVisible(), "its corner is scrolled out of sight"));

        fx(() -> scroll.get().setVvalue(0.0));
        pulses();
        fx(() -> assertTrue(icon.isVisible(), "back in sight"));
        fx(() -> {
            feedback.dispose();
            validator.dispose();
        });
    }

    // ==================== Tooltip and press ====================

    @Test
    void theTooltipListsTheMessagesExceptOnTheFieldTheCardShows() {
        open();
        fx(() -> {
            form.validator.validate();
            form.button.requestFocus();
        });
        pulses();
        fx(() -> {
            assertEquals(List.of(NAME_SHORT), tooltipLines(iconOf(form.name)));
            assertEquals(List.of(EXAMPLE_ADDRESS), tooltipLines(iconOf(form.email)));
        });

        Region name = call(() -> iconOf(form.name));
        Region email = call(() -> iconOf(form.email));
        fx(form.name::requestFocus);
        waitFor("the card shows the name, which says it", () -> tooltipOf(name) == null);
        fx(() -> assertNotNull(tooltipOf(email)));

        fx(form.button::requestFocus);
        waitFor("the name gets its tooltip back", () -> tooltipOf(name) != null);
    }

    @Test
    void pressingAnIconGivesItsFieldTheFocus() {
        open();
        fx(() -> {
            form.validator.validate();
            form.button.requestFocus();
        });
        pulses();
        fx(() -> {
            Region icon = iconOf(form.email);
            Point2D center = icon.localToScene(icon.getWidth() / 2.0, icon.getHeight() / 2.0);
            Event.fireEvent(icon, new MouseEvent(MouseEvent.MOUSE_PRESSED, center.getX(), center.getY(), 0, 0,
                    MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, true, false, false,
                    new PickResult(icon, center.getX(), center.getY())));
            assertSame(form.email, form.root.getScene().getFocusOwner());
        });
    }

    // ==================== Where icons are and are not ====================

    @Test
    void aFieldInADialogHasItsIconAboveTheDialog() {
        open();
        TextField code = new TextField();
        RXValidator validator = new RXValidator();
        RXValidationFeedback feedback = new RXValidationFeedback();
        fx(() -> {
            feedback.show(validator.check(code.textProperty()).rule(text -> !text.isBlank(), "Enter the code"), code);
            form.validator.validate();
            RXDialog<ButtonType> dialog = new RXDialog<>();
            dialog.setAnimated(false);
            dialog.getButtonTypes().setAll(ButtonType.OK);
            dialog.setContent(new VBox(code));
            dialog.show(form.button);
            validator.validate();
        });
        pulses();
        fx(() -> {
            List<Node> children = form.root.getChildrenUnmodifiable();
            int dialogs = indexOf(children, DialogLayer.class);
            int below = 0;
            int above = 0;
            for (Region icon : icons(form.root)) {
                if (children.indexOf(icon.getParent()) < dialogs) {
                    below++;
                } else {
                    above++;
                }
            }
            assertEquals(2, below, "the page fields: below the dialog");
            assertEquals(1, above, "the dialog field: above it");
        });
        fx(() -> {
            feedback.dispose();
            validator.dispose();
        });
    }

    @Test
    void iconsCanBeTurnedOffAndAFieldWithALabelHasNone() {
        open();
        Label message = new Label();
        fx(() -> {
            form.feedback.iconVisible(false);
            form.validator.validate();
        });
        pulses();
        fx(() -> assertTrue(icons(form.root).isEmpty(), "turned off"));

        fx(() -> {
            form.feedback.iconVisible(true);
            form.feedback.show(form.emailCheck, form.email, message);
        });
        pulses();
        fx(() -> {
            assertNotNull(iconOf(form.name), "turned on again");
            assertNull(iconOf(form.email), "its messages are in the label");
        });
    }

    @Test
    void aFieldThatLeavesTheSceneOrADisposeTakesTheIconsAway() {
        open();
        fx(() -> {
            form.validator.validate();
            form.button.requestFocus();
        });
        pulses();
        fx(() -> form.box.getChildren().remove(form.email));
        pulses();
        fx(() -> {
            assertNull(iconOf(form.email));
            assertEquals(1, icons(form.root).size(), "only the name's icon is left");
            form.feedback.dispose();
            assertTrue(icons(form.root).isEmpty());
        });
    }

    @Test
    void iconsWithoutAPaneLogTheWarningOnce() {
        List<LogRecord> records = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                records.add(record);
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        Logger logger = Logger.getLogger(RXValidationFeedback.class.getName());
        logger.addHandler(handler);
        RXValidator validator = new RXValidator();
        RXValidationFeedback feedback = new RXValidationFeedback().hintCardVisible(false);
        try {
            VBox root = new VBox(12.0);
            fx(() -> {
                for (int i = 0; i < 2; i++) {
                    TextField field = new TextField();
                    feedback.show(validator.check(field.textProperty()).rule(text -> !text.isBlank(), "Fill it in"),
                            field);
                    root.getChildren().add(field);
                }
                show(root, 320.0, 200.0);
                validator.validate();
            });
            pulses();
            fx(() -> assertNull(root.lookup(".validation-icon"), "no icon anywhere"));
            List<LogRecord> warnings = records.stream().filter(r -> r.getLevel() == Level.WARNING).toList();
            assertEquals(1, warnings.size(), "logged once for the form");
            assertTrue(warnings.get(0).getMessage().contains("No hint card or icon is shown"));
        } finally {
            logger.removeHandler(handler);
            fx(() -> {
                feedback.dispose();
                validator.dispose();
            });
        }
    }

    // ==================== Theme ====================

    @Test
    void theThemeColorsTheIconByItsKindAndReachesTheTooltip() {
        open();
        fx(() -> {
            form.validator.validate();
            form.button.requestFocus();
        });
        pulses();
        fx(() -> {
            assertEquals(DANGER, disc(iconOf(form.name)));
            assertEquals(WARNING, disc(iconOf(form.email)));
            Region icon = iconOf(form.name);
            Bounds screen = icon.localToScreen(icon.getLayoutBounds());
            tooltipOf(icon).show(icon, screen.getMaxX(), screen.getMaxY());
        });
        pulses();
        fx(() -> {
            Tooltip tooltip = tooltipOf(iconOf(form.name));
            Node graphic = tooltip.getGraphic();
            HBox line = (HBox) graphic.lookup(".validation-messages > .message-line");
            Region lineIcon = (Region) line.getChildren().get(0);
            Label text = (Label) line.getChildren().get(1);
            assertEquals(DANGER, lineIcon.getBackground().getFills().get(0).getFill(), "the line icon is themed");
            Color fill = (Color) text.getTextFill();
            assertTrue(fill.getBrightness() > 0.8, "light text on the dark tooltip of Modena: " + fill);
            assertEquals(tooltip.getFont().getSize(), text.getFont().getSize(), 0.01,
                    "the size of a tooltip's own text");
            Region messages = (Region) graphic;
            assertTrue(messages.getHeight() < 2.0 * messages.prefHeight(-1),
                    "as tall as its lines, not wrapped after every word: " + messages.getHeight());
            tooltip.hide();
        });
    }

    // ==================== Form ====================

    private static final class Form {

        private final RXValidator validator = new RXValidator();
        private final RXValidationFeedback feedback = new RXValidationFeedback();
        private final TextField name = new TextField();
        private final TextField email = new TextField();
        private final TextField city = new TextField();
        private final Button button = new Button("Create");
        private final RXCheck emailCheck;
        private final VBox box;
        private final RXOverlayPane root;

        private Form() {
            RXCheck nameCheck = validator.check(name.textProperty())
                    .rule(text -> text.strip().length() >= 3, NAME_SHORT);
            emailCheck = validator.check(email.textProperty())
                    .rule(text -> text.endsWith("@example.com") ? RXValidationMessage.warning(EXAMPLE_ADDRESS) : null);
            RXCheck cityCheck = validator.check(city.textProperty()).rule(text -> !text.isBlank(), "Enter a city");
            feedback.show(nameCheck, name).show(emailCheck, email).show(cityCheck, city);
            name.setText("1");
            email.setText("ann@example.com");
            city.setText("Paris");
            box = new VBox(30.0, name, email, city, button);
            box.setPadding(new Insets(24.0, 32.0, 24.0, 32.0));
            root = new RXOverlayPane(box);
        }
    }

    private void open() {
        fx(() -> {
            form = new Form();
            show(form.root, 360.0, 320.0);
        });
        pulses();
    }

    // ==================== Helpers ====================

    private static List<Region> icons(Parent root) {
        List<Region> icons = new ArrayList<>();
        for (Node node : root.lookupAll(".validation-hint-layer > .validation-icon")) {
            icons.add((Region) node);
        }
        return icons;
    }

    private Region iconOf(Node field) {
        return iconIn(form.root, field);
    }

    // The icon nearest the field's top right corner, or the one placed at its
    // configured point: each test knows which icons it has.
    private static Region iconIn(RXOverlayPane root, Node field) {
        Region found = null;
        double best = Double.MAX_VALUE;
        for (Region icon : icons(root)) {
            Bounds bounds = icon.getParent().sceneToLocal(field.localToScene(field.getLayoutBounds()));
            double x = icon.getLayoutX() + icon.getWidth() / 2.0;
            double y = icon.getLayoutY() + icon.getHeight() / 2.0;
            double distance = Math.min(Math.hypot(x - bounds.getMaxX(), y - bounds.getMinY()),
                    Math.min(Math.hypot(x - bounds.getMinX(), y - bounds.getMaxY()),
                            Math.hypot(x - bounds.getMaxX(), y - bounds.getMaxY())));
            if (distance < 12.0 && distance < best) {
                best = distance;
                found = icon;
            }
        }
        return found;
    }

    private static boolean isWarning(Node icon) {
        return icon.getPseudoClassStates().stream().anyMatch(pc -> pc.getPseudoClassName().equals("warning"));
    }

    private static Tooltip tooltipOf(Node icon) {
        return (Tooltip) icon.getProperties().get(TOOLTIP_KEY);
    }

    private static List<String> tooltipLines(Node icon) {
        List<String> lines = new ArrayList<>();
        for (Node node : tooltipOf(icon).getGraphic().lookupAll(".validation-messages > .message-line > .message")) {
            lines.add(((Label) node).getText());
        }
        return lines;
    }

    private static Color disc(Region icon) {
        return (Color) icon.getBackground().getFills().get(1).getFill();
    }

    private static void assertCenter(Region icon, double x, double y, String message) {
        assertEquals(x, icon.getLayoutX() + icon.getWidth() / 2.0, 1.0, message + " (x)");
        assertEquals(y, icon.getLayoutY() + icon.getHeight() / 2.0, 1.0, message + " (y)");
    }

    private Bounds inLayer(Node node) {
        return layerOf(form.root).sceneToLocal(node.localToScene(node.getLayoutBounds()));
    }

    private static ValidationHintLayer layerOf(RXOverlayPane root) {
        for (Node child : root.getChildrenUnmodifiable()) {
            if (child instanceof ValidationHintLayer layer) {
                return layer;
            }
        }
        throw new AssertionError("no hint layer");
    }

    private static int indexOf(List<Node> children, Class<?> kind) {
        for (int i = 0; i < children.size(); i++) {
            if (kind.isInstance(children.get(i))) {
                return i;
            }
        }
        return -1;
    }

    private void show(Parent root, double width, double height) {
        Stage stage = new Stage();
        stage.setScene(new Scene(root, width, height));
        stages.add(stage);
        stage.show();
        stage.toFront();
    }

    private static void pulses() {
        sleep(150);
    }

    private static void fx(Runnable action) {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                done.countDown();
            }
        });
        try {
            if (!done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new AssertionError("The FX thread did not respond");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
        Throwable thrown = failure.get();
        if (thrown instanceof Error error) {
            throw error;
        }
        if (thrown instanceof RuntimeException runtime) {
            throw runtime;
        }
    }

    private static <T> T call(Supplier<T> supplier) {
        AtomicReference<T> result = new AtomicReference<>();
        fx(() -> result.set(supplier.get()));
        return result.get();
    }

    private static void waitFor(String what, BooleanSupplier condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        while (System.nanoTime() < deadline) {
            if (call(condition::getAsBoolean)) {
                return;
            }
            sleep(10);
        }
        throw new AssertionError("Not reached within " + TIMEOUT_SECONDS + " s: " + what);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
