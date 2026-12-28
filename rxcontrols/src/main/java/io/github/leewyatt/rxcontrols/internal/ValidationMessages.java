package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import javafx.css.PseudoClass;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The messages of a field as validation feedback shows them, in the hint card,
 * in the tooltip of the field's icon and under the content of a form item: one
 * line per message, an icon for its kind before the text. The lines are kept
 * and reused as the messages change. It brings the library's style sheet
 * itself, since a tooltip is a window of its own with no node of this library
 * around the messages.
 */
public final class ValidationMessages extends VBox {

    /**
     * What a line is.
     */
    public enum Kind {

        /** An error. */
        ERROR,

        /** A warning. */
        WARNING,

        /** The text shown while a check waits for an answer. */
        PENDING
    }

    /**
     * One line.
     *
     * @param text the text
     * @param kind what the line is
     */
    public record Line(String text, Kind kind) {

        /**
         * Creates a line.
         *
         * @param text the text
         * @param kind what the line is
         * @throws NullPointerException if an argument is {@code null}
         */
        public Line {
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(kind, "kind");
        }

        /**
         * Returns the line for a message.
         *
         * @param message the message
         * @return the line
         */
        public static Line of(RXValidationMessage message) {
            return new Line(message.text(), message.isError() ? Kind.ERROR : Kind.WARNING);
        }
    }

    // ==================== Constants ====================

    private static final PseudoClass ERROR = PseudoClass.getPseudoClass("error");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("warning");
    private static final PseudoClass PENDING = PseudoClass.getPseudoClass("pending");

    // ==================== Internal State ====================

    private final List<MessageLine> rows = new ArrayList<>();

    // ==================== Constructors ====================

    /**
     * Creates an empty list of messages.
     */
    public ValidationMessages() {
        getStyleClass().add("validation-messages");
    }

    // ==================== Showing ====================

    /**
     * Shows the given lines.
     *
     * @param lines the lines
     */
    public void show(List<Line> lines) {
        while (rows.size() < lines.size()) {
            rows.add(new MessageLine());
        }
        for (int i = 0; i < lines.size(); i++) {
            rows.get(i).show(lines.get(i));
        }
        if (getChildren().size() != lines.size()) {
            getChildren().setAll(rows.subList(0, lines.size()));
        }
    }

    // ==================== Size ====================

    // A Labeled asks its graphic's height for its own width less its insets,
    // which is negative while it has no width yet (JFX LabeledSkinBase), and
    // the wrapping text then breaks after every word: a tooltip several times
    // too tall. A negative width means no width here.

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinHeight(double width) {
        return super.computeMinHeight(width < 0 ? -1 : width);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefHeight(double width) {
        return super.computePrefHeight(width < 0 ? -1 : width);
    }

    // ==================== CSS ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * One line: an icon for its kind and the text.
     */
    private static final class MessageLine extends HBox {

        private final Label message = new Label();

        private MessageLine() {
            getStyleClass().add("message-line");
            Region icon = new Region();
            icon.getStyleClass().add("icon");
            RXSizing.lockToPrefSize(icon);
            message.getStyleClass().add("message");
            message.setWrapText(true);
            getChildren().addAll(icon, message);
        }

        private void show(Line line) {
            message.setText(line.text());
            pseudoClassStateChanged(ERROR, line.kind() == Kind.ERROR);
            pseudoClassStateChanged(WARNING, line.kind() == Kind.WARNING);
            pseudoClassStateChanged(PENDING, line.kind() == Kind.PENDING);
        }
    }
}
