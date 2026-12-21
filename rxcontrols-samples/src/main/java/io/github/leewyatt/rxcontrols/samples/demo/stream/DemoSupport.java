package io.github.leewyatt.rxcontrols.samples.demo.stream;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Helpers shared by the RXStreams demos: a pretend network and the common page chrome.
 */
final class DemoSupport {

    private DemoSupport() {
    }

    /**
     * Blocks the calling background thread for a random time, to imitate a network call.
     *
     * @param minMillis the shortest delay
     * @param maxMillis the longest delay
     */
    static void sleep(long minMillis, long maxMillis) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(minMillis, maxMillis + 1));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        }
    }

    /**
     * Decides at random whether a pretend network call fails.
     *
     * @param rate the probability of a failure, from 0 to 1
     * @return whether the call fails
     */
    static boolean fails(double rate) {
        return ThreadLocalRandom.current().nextDouble() < rate;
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
        // A list below may ask for more height than the window has; the explanation keeps all its lines.
        descriptionLabel.setMinHeight(Region.USE_PREF_SIZE);
        VBox header = new VBox(4.0, titleLabel, descriptionLabel);
        header.getStyleClass().add("header");
        return header;
    }

    /**
     * Creates the scene of a demo with the shared stylesheet.
     *
     * @param root   the root node
     * @param width  the scene width
     * @param height the scene height
     * @return the scene
     */
    static Scene scene(Parent root, double width, double height) {
        Scene scene = new Scene(root, width, height);
        scene.getStylesheets().add(DemoSupport.class.getResource("stream-demo.css").toExternalForm());
        return scene;
    }
}
