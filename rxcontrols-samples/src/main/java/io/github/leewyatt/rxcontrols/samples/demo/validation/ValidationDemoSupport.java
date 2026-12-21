package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * Shared presentation and sample data for the validation demos: page headings, labeled
 * fields, an {@code RXOverlayPane} scene and a simulated user-name lookup service.
 *
 * <p>Each demo defines its own validation rules. {@link #scene(Parent, double, double)}
 * provides the overlay pane that hosts the validation hint card and field icons.</p>
 */
final class ValidationDemoSupport {

    /**
     * Names the simulated service reports as taken.
     */
    static final Set<String> TAKEN_NAMES = Set.of("admin", "alice", "bob", "guest", "root", "test", "user");

    private ValidationDemoSupport() {
    }

    /**
     * Creates the title and introductory text at the top of a demo.
     *
     * @param title       the page title
     * @param description what the demo shows and what to try
     * @return the page header
     */
    static VBox header(String title, String description) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("title");
        Label descriptionLabel = new Label(description);
        descriptionLabel.getStyleClass().add("description");
        descriptionLabel.setWrapText(true);
        descriptionLabel.setMinHeight(Region.USE_PREF_SIZE);
        VBox header = new VBox(4.0, titleLabel, descriptionLabel);
        header.getStyleClass().add("header");
        return header;
    }

    /**
     * Places a caption above a field.
     *
     * @param caption the caption text
     * @param field   the input field
     * @return the field and its caption
     */
    static VBox row(String caption, Node field) {
        Label label = new Label(caption);
        label.setLabelFor(field);
        VBox row = new VBox(4.0, label, field);
        row.getStyleClass().add("field-row");
        return row;
    }

    /**
     * Creates a scene with the page inside an {@code RXOverlayPane}.
     * <ul>
     *   <li>The overlay pane hosts the validation hint card and field icons. Without a host,
     *       the feedback logs a warning once and leaves them hidden.</li>
     *   <li>The pane supplies the library stylesheet so standard JavaFX controls such as
     *       {@code TextField} and {@code ComboBox} can show their error borders.</li>
     * </ul>
     *
     * @param page   the page to display
     * @param width  the scene width
     * @param height the scene height
     * @return the scene
     */
    static Scene scene(Parent page, double width, double height) {
        page.getStyleClass().add("validation-demo");
        Scene scene = new Scene(new RXOverlayPane(page), width, height);
        scene.getStylesheets().add(ValidationDemoSupport.class.getResource("validation-demo.css").toExternalForm());
        return scene;
    }

    /**
     * Simulates a user-name lookup. A normal reply takes half a second to a second;
     * a slow connection takes three seconds.
     *
     * <p>The {@link CompletableFuture} is returned immediately and completed later on a
     * different thread, as expected by an asynchronous validation rule.</p>
     *
     * @param name the user name to check
     * @param slow whether to simulate a slow connection
     * @return a future that completes with {@code true} if the name is available
     */
    static CompletableFuture<Boolean> isFree(String name, boolean slow) {
        long delay = slow ? 3000 : ThreadLocalRandom.current().nextLong(500, 1001);
        return CompletableFuture.supplyAsync(
                () -> !TAKEN_NAMES.contains(name.toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS));
    }
}
