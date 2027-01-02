package io.github.leewyatt.rxcontrols.theme;

import atlantafx.base.theme.CupertinoDark;
import atlantafx.base.theme.CupertinoLight;
import atlantafx.base.theme.Dracula;
import atlantafx.base.theme.NordDark;
import atlantafx.base.theme.NordLight;
import atlantafx.base.theme.PrimerDark;
import atlantafx.base.theme.PrimerLight;
import atlantafx.base.theme.Theme;
import io.github.leewyatt.rxcontrols.RXBBCodeView;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.text.Text;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that every part of an RXBBCodeView resolves its colors and can be read under Modena, a dark
 * Modena and every other supported theme.
 */
public class RXBBCodeViewThemeTest {

    /** Held strongly: the log manager keeps loggers weakly, and a fresh one would drop the handler. */
    private static final Logger CSS_LOGGER = Logger.getLogger("javafx.css");

    private static final String CONTENT = """
            [h1]Title[/h1]
            [h6]Small title[/h6]
            Plain [b]bold[/b] [url=https://a.org]link[/url] [mark]marked[/mark] \
            [icode]code[/icode] [ispoiler]hidden[/ispoiler]
            [quote=Ada]quoted [url=https://a.org]link[/url][/quote]
            [list=1][*]first[/list]
            [list][*]item[/list]
            [code=java]int x;[/code]
            [table][tr][th]head[/th][/tr][tr][td]cell[/td][/tr][/table]
            [spoiler=More]inside[/spoiler]
            [hr]""";

    @BeforeAll
    public static void startToolkit() throws InterruptedException {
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

    @AfterAll
    public static void restoreModena() throws Exception {
        runOnFx(() -> Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA));
    }

    static Stream<Arguments> themes() {
        return Stream.concat(
                Stream.of(Arguments.of("Modena", null, ""), Arguments.of("Modena dark", null, "-fx-base: #2b2b2b;")),
                Stream.of(new PrimerLight(), new PrimerDark(), new NordLight(), new NordDark(), new CupertinoLight(),
                        new CupertinoDark(), new Dracula()).map(theme -> Arguments.of(theme.getName(), theme, "")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("themes")
    public void everyPartCanBeRead(String name, Theme theme, String rootStyle) throws Exception {
        List<String> warnings = new CopyOnWriteArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                warnings.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        CSS_LOGGER.addHandler(handler);
        try {
            runOnFx(() -> {
                Application.setUserAgentStylesheet(theme == null ? Application.STYLESHEET_MODENA
                        : theme.getUserAgentStylesheet());
                RXBBCodeView view = new RXBBCodeView(CONTENT);
                StackPane root = new StackPane(view);
                root.setStyle(rootStyle);
                Scene scene = new Scene(root, 400, 800);
                if (theme != null) {
                    RXAtlantaFXThemeBridge.install(scene);
                }
                for (int i = 0; i < 3; i++) {
                    root.applyCss();
                    root.layout();
                }
                Color surface = (Color) root.getBackground().getFills().get(0).getFill();
                assertNull(view.getBackground());
                checkContrast(view, ".h1", surface, 4.5);
                checkContrast(view, ".h6", surface, 3.0);
                checkContrast(view, ".paragraph", surface, 4.5);
                // The themes choose the color of their links themselves
                checkContrast(view, ".link", surface, theme == null ? 4.5 : 4.0);
                checkContrast(view, ".quote > .author", surface, 3.0);
                checkContrast(view, ".quote .paragraph", surface, 4.5);
                checkContrast(view, ".list > .number", surface, 3.0);
                checkContrast(view, ".code", surface, 4.5);
                checkContrast(view, ".language", surface, 3.0);
                checkContrast(view, ".table .paragraph", surface, 4.5);
            });
        } finally {
            CSS_LOGGER.removeHandler(handler);
        }
        assertEquals(List.of(), warnings);
    }

    /** One color on the view changes the text of all blocks, also of those with rules of their own. */
    @Test
    public void redefinedTextColorReachesEveryBlock() throws Exception {
        runOnFx(() -> {
            Application.setUserAgentStylesheet(Application.STYLESHEET_MODENA);
            RXBBCodeView view = new RXBBCodeView(CONTENT);
            view.setStyle("-rx-on-surface: #123456;");
            StackPane root = new StackPane(view);
            new Scene(root, 400, 800);
            root.applyCss();
            root.layout();
            root.applyCss();
            for (String selector : List.of(".h1", ".paragraph", ".quote .paragraph", ".list .paragraph", ".code",
                    ".table .paragraph")) {
                assertEquals(Color.web("#123456"), textFill(view, selector), selector);
            }
        });
    }

    private static void checkContrast(RXBBCodeView view, String selector, Color surface, double expected) {
        double contrast = contrast(textFill(view, selector), surface);
        assertTrue(contrast >= expected, selector + ": " + contrast);
    }

    private static Paint textFill(RXBBCodeView view, String selector) {
        Node node = view.lookup(selector);
        if (node instanceof Labeled label) {
            return label.getTextFill();
        }
        Node text = node instanceof Text ? node : ((Parent) node).getChildrenUnmodifiable().stream()
                .filter(Text.class::isInstance).findFirst().orElseThrow();
        return ((Text) text).getFill();
    }

    private static double contrast(Paint text, Color surface) {
        Color color = (Color) text;
        double alpha = color.getOpacity();
        double first = luminance(surface.interpolate(Color.color(color.getRed(), color.getGreen(), color.getBlue()),
                alpha));
        double second = luminance(surface);
        return (Math.max(first, second) + 0.05) / (Math.min(first, second) + 0.05);
    }

    private static double luminance(Color color) {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
    }

    private static double linear(double channel) {
        return channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    private static void runOnFx(Runnable action) throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable error) {
                failure.set(error);
            } finally {
                latch.countDown();
            }
        });
        assertTrue(latch.await(10, TimeUnit.SECONDS), "FX action timed out");
        if (failure.get() != null) {
            throw new AssertionError(failure.get());
        }
    }
}
