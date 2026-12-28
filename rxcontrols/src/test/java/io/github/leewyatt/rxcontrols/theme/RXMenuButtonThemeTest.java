package io.github.leewyatt.rxcontrols.theme;

import atlantafx.base.theme.CupertinoDark;
import atlantafx.base.theme.CupertinoLight;
import atlantafx.base.theme.Dracula;
import atlantafx.base.theme.NordDark;
import atlantafx.base.theme.NordLight;
import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import atlantafx.base.theme.Theme;
import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Labeled;
import javafx.scene.control.MenuButton;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Effect;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests that {@link RXMenuButton} takes its body from the theme as JavaFX's {@link MenuButton} does: under
 * Modena and every AtlantaFX theme, in each interaction state and style class variant, its background, shadow,
 * opacity, text color and arrow color resolve as on a menu button.
 */
public class RXMenuButtonThemeTest {

    private static final List<String> INTERACTIONS = List.of("", "hover", "focused", "armed", "focused+armed");
    private static final List<Theme> THEMES = List.of(new PrimerLight(), new PrimerDark(), new NordLight(),
            new NordDark(), new CupertinoLight(), new CupertinoDark(), new Dracula());
    private static final List<List<String>> VARIANTS = List.of(List.of(), List.of("accent"),
            List.of("accent", "button-outlined"), List.of("flat"), List.of("danger"));

    /**
     * Starts the JavaFX toolkit.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
    @BeforeAll
    public static void setup() throws InterruptedException {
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

    /** Restores the shared-JVM default so later CSS tests that expect Modena pass. */
    @AfterAll
    public static void restore() {
        Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
    }

    @Test
    public void bodyAndTextMatchAMenuButtonUnderModena() throws InterruptedException {
        onFx(() -> {
            Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            Pair pair = new Pair(false);
            for (String interaction : INTERACTIONS) {
                pair.interact(interaction);
                // Modena draws its own arrow on a menu button, so only the body and the text are compared.
                assertEquals(look(pair.menuButton, pair.menuButtonText(), null),
                        look(pair.button, pair.button, null), "Modena " + interaction);
            }
        });
    }

    @Test
    public void bodyTextAndArrowMatchAMenuButtonInEveryAtlantaFXTheme() throws InterruptedException {
        onFx(() -> {
            try {
                for (Theme theme : THEMES) {
                    Application.setUserAgentStylesheet(theme.getUserAgentStylesheet());
                    for (List<String> variant : VARIANTS) {
                        Pair pair = new Pair(true, variant.toArray(new String[0]));
                        for (String interaction : INTERACTIONS) {
                            pair.interact(interaction);
                            assertEquals(look(pair.menuButton, pair.menuButtonText(), pair.menuButtonArrow()),
                                    look(pair.button, pair.button, pair.buttonArrow()),
                                    theme.getName() + " " + variant + " " + interaction);
                        }
                    }
                }
            } finally {
                Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            }
        });
    }

    // ==================== Helpers ====================

    /** An RXMenuButton next to a JavaFX MenuButton with the same text and style classes. */
    private static final class Pair {

        final RXMenuButton button = new RXMenuButton("Open");
        final MenuButton menuButton = new MenuButton("Open");
        final HBox root = new HBox(button, menuButton);

        Pair(boolean bridged, String... styleClasses) {
            button.getItems().add(new RXMenuItem("One"));
            button.getStyleClass().addAll(styleClasses);
            menuButton.getStyleClass().addAll(styleClasses);
            Scene scene = new Scene(root, 300.0, 120.0);
            if (bridged) {
                RXAtlantaFXThemeBridge.install(scene);
            }
            root.applyCss();
        }

        void interact(String states) {
            List<String> active = List.of(states.split("\\+"));
            for (ButtonBase each : List.of(button, menuButton)) {
                for (String state : List.of("hover", "focused", "armed")) {
                    each.pseudoClassStateChanged(PseudoClass.getPseudoClass(state), active.contains(state));
                }
            }
            root.applyCss();
        }

        Labeled menuButtonText() {
            return (Labeled) menuButton.lookup(".label");
        }

        Region menuButtonArrow() {
            return (Region) menuButton.lookup(".arrow-button > .arrow");
        }

        Region buttonArrow() {
            return (Region) button.lookup(".arrow");
        }
    }

    private static List<Object> look(Region body, Labeled text, Region arrow) {
        List<Object> look = new ArrayList<>();
        if (body.getBackground() != null) {
            for (BackgroundFill fill : body.getBackground().getFills()) {
                look.add(List.of(fill.getFill(), fill.getRadii(), fill.getInsets()));
            }
        }
        look.add(effect(body.getEffect()));
        look.add(body.getOpacity());
        look.add(text.getTextFill());
        if (arrow != null) {
            look.add(arrow.getBackground().getFills().get(0).getFill());
        }
        return look;
    }

    private static Object effect(Effect effect) {
        if (effect instanceof DropShadow shadow) {
            return List.of(shadow.getBlurType(), shadow.getColor(), shadow.getRadius(), shadow.getSpread(),
                    shadow.getOffsetX(), shadow.getOffsetY());
        }
        return effect == null ? "none" : effect.getClass().getSimpleName();
    }

    private static void onFx(Runnable body) throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                body.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                latch.countDown();
            }
        });
        if (!latch.await(60, TimeUnit.SECONDS)) {
            throw new AssertionError("FX task timed out");
        }
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }
}
