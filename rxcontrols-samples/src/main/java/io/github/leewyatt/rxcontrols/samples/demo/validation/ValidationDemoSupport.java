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
 * Helpers shared by the validation demos: the page chrome, a labeled field,
 * the scene with its overlay pane, and a pretend user name service.
 */
final class ValidationDemoSupport {

    /** The names the pretend service reports as taken. */
    static final Set<String> TAKEN_NAMES = Set.of("admin", "alice", "bob", "guest", "root", "test", "user");

    private ValidationDemoSupport() {
    }

    /**
     * Creates the title and the one-paragraph explanation at the top of a demo.
     *
     * @param title       the title
     * @param description what the demo shows and what to try
     * @return the header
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
     * Puts a caption above a field.
     *
     * @param caption the caption
     * @param field   the field
     * @return the row
     */
    static VBox row(String caption, Node field) {
        Label label = new Label(caption);
        label.setLabelFor(field);
        VBox row = new VBox(4.0, label, field);
        row.getStyleClass().add("field-row");
        return row;
    }

    /**
     * Creates the scene of a demo. The page sits in an overlay pane, which
     * carries the hint card and gives JavaFX controls their validation frame.
     *
     * @param page   the page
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
     * Asks a pretend server whether a user name is free. The answer takes
     * half a second to a second, or three seconds on a slow network.
     *
     * @param name the name
     * @param slow whether the network is slow
     * @return completes with {@code true} if the name is free
     */
    static CompletableFuture<Boolean> isFree(String name, boolean slow) {
        long delay = slow ? 3000 : ThreadLocalRandom.current().nextLong(500, 1001);
        return CompletableFuture.supplyAsync(
                () -> !TAKEN_NAMES.contains(name.toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS));
    }
}
