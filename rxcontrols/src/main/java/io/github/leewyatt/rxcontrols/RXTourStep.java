package io.github.leewyatt.rxcontrols;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.input.MouseEvent;

/**
 * One step of an {@link RXTour}: the node to point at, and what the card says
 * about it.
 *
 * <pre>{@code
 * RXTourStep save = new RXTourStep(saveButton, "Save", "Saves the document.");
 * RXTourStep welcome = new RXTourStep(null, "Welcome", "A short tour of the editor.");
 * }</pre>
 *
 * <p>This is a plain JavaFX property bean, not a {@code Node}: the tour draws
 * a card for each step. Changing a property of the current step updates the
 * running tour at once. A step belongs in one place of one tour's list at a
 * time.</p>
 *
 * <ul>
 *   <li>{@link #targetProperty() target}: the node the step points at. Without
 *       one, or while the node cannot be seen (it is not in the overlay pane
 *       of the tour, it is hidden, or scrolled or clipped out of sight), the
 *       card shows in the middle of the pane without an arrow, and moves back
 *       to the target when it can be seen again. An application that prepares
 *       the target later sets it once it is ready.</li>
 *   <li>{@link #titleProperty() title} and {@link #descriptionProperty()
 *       description}: the text of the card. {@link #contentProperty() content}
 *       replaces the description with a node of the application's own.</li>
 *   <li>{@link #placementProperty() placement}: where the card goes, overriding
 *       the tour's placement.</li>
 *   <li>{@link #advanceOnProperty() advanceOn}: an event that moves the tour on
 *       when it reaches the target, such as {@link ActionEvent#ACTION} for a
 *       button or {@link MouseEvent#MOUSE_CLICKED} for any node. An event fired
 *       on a node inside the target counts once it bubbles up to the target.
 *       A step with {@code advanceOn} hides the Next button, the right arrow
 *       key does not move it on, and its target can always be used, whatever
 *       the tour's {@code targetInteractive}. A disabled target receives no
 *       events, so such a step can then only go back or end.</li>
 * </ul>
 *
 * <p>The tour keeps its steps, and a step keeps its target and its content
 * node: they are not garbage collected while the application keeps the
 * tour. A content node can be in one place only; one that the application
 * moves elsewhere leaves the card without it.</p>
 */
public class RXTourStep {

    // ==================== Constructors ====================

    /**
     * Creates an empty step: no target, no text.
     */
    public RXTourStep() {
    }

    /**
     * Creates a step with a target and text.
     *
     * @param target      the node to point at, or {@code null} for a step in the
     *                    middle of the pane
     * @param title       the title, or {@code null}
     * @param description the description, or {@code null}
     */
    public RXTourStep(Node target, String title, String description) {
        setTarget(target);
        setTitle(title);
        setDescription(description);
    }

    // ==================== Target ====================

    private final ObjectProperty<Node> target = new SimpleObjectProperty<>(this, "target");

    /**
     * The node this step points at, or {@code null} for a step shown in the
     * middle of the pane, without an arrow. Initial value is {@code null}. A
     * change while the step is shown moves the card and the highlight to the
     * new node. While the step is shown, its target has the
     * {@code :tour-target} pseudo-class (see {@link RXTour}).
     *
     * @return the target property
     */
    public final ObjectProperty<Node> targetProperty() {
        return target;
    }

    /**
     * Returns the target node.
     *
     * @return the target, or {@code null}
     */
    public final Node getTarget() {
        return target.get();
    }

    /**
     * Sets the target node.
     *
     * @param value the target, or {@code null}
     */
    public final void setTarget(Node value) {
        target.set(value);
    }

    // ==================== Title ====================

    private final StringProperty title = new SimpleStringProperty(this, "title");

    /**
     * The title of the card. Initial value is {@code null}; {@code null} or an
     * empty text shows no title, and the close button stays.
     *
     * @return the title property
     */
    public final StringProperty titleProperty() {
        return title;
    }

    /**
     * Returns the title.
     *
     * @return the title, or {@code null}
     */
    public final String getTitle() {
        return title.get();
    }

    /**
     * Sets the title.
     *
     * @param value the title, or {@code null}
     */
    public final void setTitle(String value) {
        title.set(value);
    }

    // ==================== Description ====================

    private final StringProperty description = new SimpleStringProperty(this, "description");

    /**
     * The text below the title. Initial value is {@code null}, which shows no
     * text. Not shown while the step has a {@link #contentProperty() content}.
     *
     * @return the description property
     */
    public final StringProperty descriptionProperty() {
        return description;
    }

    /**
     * Returns the description.
     *
     * @return the description, or {@code null}
     */
    public final String getDescription() {
        return description.get();
    }

    /**
     * Sets the description.
     *
     * @param value the description, or {@code null}
     */
    public final void setDescription(String value) {
        description.set(value);
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content = new SimpleObjectProperty<>(this, "content");

    /**
     * A node shown below the title instead of the description. Initial value
     * is {@code null}, which shows the description. The node can be in one
     * place only: the tour leaves it alone when the application moves it
     * elsewhere, and gives it back when the tour ends.
     *
     * @return the content property
     */
    public final ObjectProperty<Node> contentProperty() {
        return content;
    }

    /**
     * Returns the content node.
     *
     * @return the content, or {@code null}
     */
    public final Node getContent() {
        return content.get();
    }

    /**
     * Sets the content node.
     *
     * @param value the content, or {@code null}
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Placement ====================

    private final ObjectProperty<RXPlacement> placement = new SimpleObjectProperty<>(this, "placement");

    /**
     * Where the card goes next to the target, overriding the tour's
     * {@link RXTour#placementProperty() placement}. Initial value is
     * {@code null}, which uses the tour's.
     *
     * @return the placement property
     */
    public final ObjectProperty<RXPlacement> placementProperty() {
        return placement;
    }

    /**
     * Returns the placement.
     *
     * @return the placement, or {@code null}
     */
    public final RXPlacement getPlacement() {
        return placement.get();
    }

    /**
     * Sets the placement.
     *
     * @param value the placement, or {@code null} for the tour's
     */
    public final void setPlacement(RXPlacement value) {
        placement.set(value);
    }

    // ==================== Advance On ====================

    private final ObjectProperty<EventType<? extends Event>> advanceOn =
            new SimpleObjectProperty<>(this, "advanceOn");

    /**
     * An event that moves the tour on when it reaches the target, as if the
     * user had clicked Next, or Finish on the last step. Initial value is
     * {@code null}: only the buttons move the tour on. Use
     * {@link ActionEvent#ACTION} for a button and {@link MouseEvent#MOUSE_CLICKED}
     * for any node. The tour moves on after the event has been delivered, so
     * the application's own handlers run first. With an event set, the step
     * hides the Next button, the right arrow key does not move it on, and its
     * target can always be used.
     *
     * @return the advance-on property
     */
    public final ObjectProperty<EventType<? extends Event>> advanceOnProperty() {
        return advanceOn;
    }

    /**
     * Returns the event that moves the tour on.
     *
     * @return the event type, or {@code null}
     */
    public final EventType<? extends Event> getAdvanceOn() {
        return advanceOn.get();
    }

    /**
     * Sets the event that moves the tour on.
     *
     * @param value the event type, or {@code null}
     */
    public final void setAdvanceOn(EventType<? extends Event> value) {
        advanceOn.set(value);
    }

    // ==================== User Data ====================

    private final ObjectProperty<Object> userData = new SimpleObjectProperty<>(this, "userData");

    /**
     * Any object the application wants to keep with the step. The tour does
     * not use it.
     *
     * @return the user data property
     */
    public final ObjectProperty<Object> userDataProperty() {
        return userData;
    }

    /**
     * Returns the user data.
     *
     * @return the user data, or {@code null}
     */
    public final Object getUserData() {
        return userData.get();
    }

    /**
     * Sets the user data.
     *
     * @param value the user data, or {@code null}
     */
    public final void setUserData(Object value) {
        userData.set(value);
    }
}
