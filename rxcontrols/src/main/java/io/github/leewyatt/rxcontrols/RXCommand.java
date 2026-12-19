package io.github.leewyatt.rxcontrols;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.event.EventHandler;
import javafx.scene.Node;
import javafx.scene.input.KeyCombination;

/**
 * One command of an {@link RXCommandPalette}: something the user can find by its text
 * and run, or a group of further commands to choose from.
 *
 * <p>A command without {@link #getChildren() children} runs its
 * {@link #onActionProperty() onAction} handler. A command with children opens a second
 * level that lists them, and its own handler is not used. Children are always commands
 * to run: there is one level below the root, and a child that has children itself is not
 * shown.</p>
 *
 * <p>A palette tells commands apart by identity, not by their text, so two commands may
 * have the same text. Each instance belongs in one place of one palette; a second
 * occurrence in the same palette is ignored. A menu that offers the same action needs its
 * own {@link RXMenuItem} calling the same application method.</p>
 *
 * <p>This is a model object, not a {@link Node}. Change it on the JavaFX application
 * thread once it is in a palette.</p>
 *
 * <pre>{@code
 * RXCommand settings = new RXCommand("Open settings", event -> openSettings());
 * settings.getKeywords().addAll("preferences", "options");
 *
 * RXCommand theme = new RXCommand("Change theme");
 * theme.getChildren().addAll(
 *         new RXCommand("Light", event -> applyLight()),
 *         new RXCommand("Dark", event -> applyDark()));
 * }</pre>
 */
public class RXCommand {

    // ==================== Constructors ====================

    /**
     * Creates an empty command. It is not shown until it has a text.
     */
    public RXCommand() {
    }

    /**
     * Creates a command without a handler: the start of a command with
     * {@link #getChildren() children}.
     *
     * @param text the command text
     */
    public RXCommand(String text) {
        setText(text);
    }

    /**
     * Creates a command that runs the handler.
     *
     * @param text     the command text
     * @param onAction the handler, or {@code null}
     */
    public RXCommand(String text, EventHandler<ActionEvent> onAction) {
        this(text);
        setOnAction(onAction);
    }

    // ==================== Text ====================

    private final StringProperty text = new SimpleStringProperty(this, "text");

    /**
     * The text shown for this command, and the main text a query is compared with.
     * While it is {@code null} or blank the command is not shown and cannot run.
     *
     * @return the text property
     */
    public final StringProperty textProperty() {
        return text;
    }

    /**
     * Returns the command text.
     *
     * @return the text, or {@code null}
     */
    public final String getText() {
        return text.get();
    }

    /**
     * Sets the command text.
     *
     * @param value the text
     */
    public final void setText(String value) {
        text.set(value);
    }

    // ==================== Keywords ====================

    private final ObservableList<String> keywords = FXCollections.observableArrayList();

    /**
     * Further texts this command is found by, such as synonyms, translations or
     * abbreviations. They are not shown. Each one is compared with the query on its own.
     * {@code null} and blank entries are ignored.
     *
     * @return the mutable list of keywords
     */
    public final ObservableList<String> getKeywords() {
        return keywords;
    }

    // ==================== Section ====================

    private final StringProperty section = new SimpleStringProperty(this, "section");

    /**
     * The heading this command is listed under while nothing is typed. Neighboring
     * commands with the same section share one heading; the commands are not reordered.
     * {@code null} or blank means no section. Only used for the commands of
     * {@link RXCommandPalette#getCommands()}, not for children. Sections are not
     * searched.
     *
     * @return the section property
     */
    public final StringProperty sectionProperty() {
        return section;
    }

    /**
     * Returns the section.
     *
     * @return the section, or {@code null}
     */
    public final String getSection() {
        return section.get();
    }

    /**
     * Sets the section.
     *
     * @param value the section, or {@code null} for none
     */
    public final void setSection(String value) {
        section.set(value);
    }

    // ==================== Graphic ====================

    private final ObjectProperty<Node> graphic = new SimpleObjectProperty<>(this, "graphic");

    /**
     * A decorative node shown in front of the text, usually an icon. The palette puts it
     * into the scene graph while the command is visible, so it must not be used anywhere
     * else, also not by another command. {@code null} means no graphic.
     *
     * @return the graphic property
     */
    public final ObjectProperty<Node> graphicProperty() {
        return graphic;
    }

    /**
     * Returns the graphic.
     *
     * @return the graphic, or {@code null}
     */
    public final Node getGraphic() {
        return graphic.get();
    }

    /**
     * Sets the graphic.
     *
     * @param value the graphic, or {@code null} for none
     */
    public final void setGraphic(Node value) {
        graphic.set(value);
    }

    // ==================== Accelerator ====================

    private final ObjectProperty<KeyCombination> accelerator = new SimpleObjectProperty<>(this, "accelerator");

    /**
     * The key combination shown as a hint behind the text. It is only shown: the palette
     * does not register it, so set the combination the application already handles.
     * {@code null} means no hint.
     *
     * @return the accelerator property
     */
    public final ObjectProperty<KeyCombination> acceleratorProperty() {
        return accelerator;
    }

    /**
     * Returns the accelerator shown as a hint.
     *
     * @return the accelerator, or {@code null}
     */
    public final KeyCombination getAccelerator() {
        return accelerator.get();
    }

    /**
     * Sets the accelerator shown as a hint.
     *
     * @param value the accelerator, or {@code null} for no hint
     */
    public final void setAccelerator(KeyCombination value) {
        accelerator.set(value);
    }

    // ==================== Disable ====================

    private final BooleanProperty disable = new SimpleBooleanProperty(this, "disable", false);

    /**
     * Whether this command is disabled. A disabled command is still listed and found, but
     * cannot be chosen. Disabling a command with children disables the children as well.
     *
     * @return the disable property
     */
    public final BooleanProperty disableProperty() {
        return disable;
    }

    /**
     * Returns whether this command is disabled.
     *
     * @return {@code true} if disabled
     */
    public final boolean isDisable() {
        return disable.get();
    }

    /**
     * Sets whether this command is disabled.
     *
     * @param value {@code true} to disable the command
     */
    public final void setDisable(boolean value) {
        disable.set(value);
    }

    // ==================== On Action ====================

    private final ObjectProperty<EventHandler<ActionEvent>> onAction = new SimpleObjectProperty<>(this, "onAction");

    /**
     * The handler that does the work of this command. It is called once the palette has
     * closed and given the focus back, so it may open a dialog or move the focus. The
     * event's source is this command and its target is the palette; it is passed to this
     * handler only and does not travel through the scene graph. A command with neither a
     * handler nor children is listed but cannot be chosen.
     *
     * @return the on-action property
     */
    public final ObjectProperty<EventHandler<ActionEvent>> onActionProperty() {
        return onAction;
    }

    /**
     * Returns the action handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<ActionEvent> getOnAction() {
        return onAction.get();
    }

    /**
     * Sets the action handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnAction(EventHandler<ActionEvent> value) {
        onAction.set(value);
    }

    // ==================== Children ====================

    private final ObservableList<RXCommand> children = FXCollections.observableArrayList();

    /**
     * The commands to choose from once this command is chosen. While the list has
     * entries, this command opens them and its {@link #onActionProperty() onAction}
     * handler is not used, also when none of the entries can be shown.
     *
     * @return the mutable list of children
     */
    public final ObservableList<RXCommand> getChildren() {
        return children;
    }
}
