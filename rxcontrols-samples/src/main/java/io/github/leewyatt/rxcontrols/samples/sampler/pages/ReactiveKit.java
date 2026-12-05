package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * Text helpers, icons, the tally counter and the stylesheet shared by the reactive utility pages. Each icon is a
 * shape-backed region whose shape comes from its style class in the stylesheet.
 */
final class ReactiveKit {

    static final String STYLESHEET =
            ReactiveKit.class.getResource("rx-reactive-samples.css").toExternalForm();

    private ReactiveKit() {
    }

    static Region icon(String styleClass) {
        Region icon = new Region();
        icon.getStyleClass().addAll("symbol", styleClass);
        RXSizing.lockToPrefSize(icon);
        return icon;
    }

    static Label text(String value, String styleClass) {
        Label label = new Label(value);
        label.getStyleClass().add(styleClass);
        return label;
    }

    static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    /**
     * A number over a short name, for the tallies of an example.
     */
    static final class Counter extends VBox {

        private final Label value = new Label("0");
        private int count;

        Counter(String name) {
            super(1.0);
            getStyleClass().add("counter");
            value.getStyleClass().add("value");
            Label nameLabel = new Label(name);
            nameLabel.getStyleClass().add("name");
            getChildren().addAll(value, nameLabel);
        }

        int get() {
            return count;
        }

        void set(int newCount) {
            count = newCount;
            value.setText(String.valueOf(newCount));
        }
    }
}
