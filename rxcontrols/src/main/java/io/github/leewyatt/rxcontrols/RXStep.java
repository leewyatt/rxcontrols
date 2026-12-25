package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationStatus;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.ObservableSet;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.scene.Node;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * One step of an {@link RXStepper}: a non-{@code Node} model holding the
 * step's title, description, graphic, content and validation. The stepper's
 * skin builds the step header from it.
 *
 * <p>{@code RXStep} implements {@link Styleable}, so an {@code id},
 * {@code style} or style class set on the step reaches the step header, which
 * mirrors them.</p>
 *
 * <p><b>Ownership.</b> A step belongs to at most one stepper's
 * {@link RXStepper#getSteps() steps} list, and appears in it at most once. The
 * {@link #contentProperty() content} and {@link #graphicProperty() graphic}
 * are scene-graph nodes, and a node has only one parent: a node must not be
 * placed in two steps, just as it must not be placed in two {@code Tab}s.
 * The nodes stay the application's; the skin only wraps them.</p>
 */
public class RXStep implements Styleable {

    private static final String DEFAULT_STYLE_CLASS = "step";

    // ==================== Constructors ====================

    /**
     * Creates a step without a title.
     */
    public RXStep() {
        styleClass.add(DEFAULT_STYLE_CLASS);
    }

    /**
     * Creates a step with the given title.
     *
     * @param title the title, or {@code null}
     */
    public RXStep(String title) {
        this();
        setTitle(title);
    }

    /**
     * Creates a step with the given title and content.
     *
     * @param title   the title, or {@code null}
     * @param content the content, or {@code null}
     */
    public RXStep(String title, Node content) {
        this(title);
        setContent(content);
    }

    // ==================== Title ====================

    private final StringProperty title = new SimpleStringProperty(this, "title");

    /**
     * The title shown next to or below the step's icon. Screen readers read a
     * step without a title as "Step n".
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
     * One line of text under the title. A {@code null} or empty description
     * shows nothing.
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

    // ==================== Optional ====================

    private final BooleanProperty optional = new SimpleBooleanProperty(this, "optional");

    /**
     * Whether the step is marked as optional: its header shows the
     * {@link RXStepper#optionalTextProperty() optionalText} of the stepper under
     * the title. It changes nothing in the navigation; an optional step is
     * validated like any other. Initial value is {@code false}.
     *
     * @return the optional property
     */
    public final BooleanProperty optionalProperty() {
        return optional;
    }

    /**
     * Returns whether the step is marked as optional.
     *
     * @return {@code true} if optional
     */
    public final boolean isOptional() {
        return optional.get();
    }

    /**
     * Sets whether the step is marked as optional.
     *
     * @param value {@code true} to mark the step as optional
     */
    public final void setOptional(boolean value) {
        optional.set(value);
    }

    // ==================== Graphic ====================

    private final ObjectProperty<Node> graphic = new SimpleObjectProperty<>(this, "graphic");

    /**
     * A node shown in the step's icon in place of its number. The check mark
     * of a completed step and the mark of a step with an error still replace
     * it.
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
     * @param value the graphic, or {@code null} to show the number
     */
    public final void setGraphic(Node value) {
        graphic.set(value);
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content = new SimpleObjectProperty<>(this, "content");

    /**
     * The content shown while this step is the current step. {@code null}
     * means the step has no content: a stepper whose steps all have none
     * shows only its step headers, and the application shows the content of
     * each step elsewhere.
     *
     * @return the content property
     */
    public final ObjectProperty<Node> contentProperty() {
        return content;
    }

    /**
     * Returns the content.
     *
     * @return the content, or {@code null}
     */
    public final Node getContent() {
        return content.get();
    }

    /**
     * Sets the content.
     *
     * @param value the content, or {@code null}
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Validation ====================

    private final ObjectProperty<Validation> validation = new SimpleObjectProperty<>(this, "validation");

    /**
     * What the step must pass before the stepper goes on from it.
     * {@code null} means the step always passes. With an {@link RXValidator}
     * per step:
     *
     * <pre>{@code
     * step.setValidation(RXStep.Validation.of(validator, feedback));
     * }</pre>
     *
     * @return the validation property
     */
    public final ObjectProperty<Validation> validationProperty() {
        return validation;
    }

    /**
     * Returns the validation.
     *
     * @return the validation, or {@code null}
     */
    public final Validation getValidation() {
        return validation.get();
    }

    /**
     * Sets the validation.
     *
     * @param value the validation, or {@code null} for a step that always passes
     */
    public final void setValidation(Validation value) {
        validation.set(value);
    }

    // ==================== Stepper (read-only) ====================

    private final ReadOnlyObjectWrapper<RXStepper> stepper = new ReadOnlyObjectWrapper<>(this, "stepper");

    /**
     * The stepper whose step list holds this step.
     *
     * @return the read-only stepper property
     */
    public final ReadOnlyObjectProperty<RXStepper> stepperProperty() {
        return stepper.getReadOnlyProperty();
    }

    /**
     * Returns the stepper whose step list holds this step.
     *
     * @return the stepper, or {@code null}
     */
    public final RXStepper getStepper() {
        return stepper.get();
    }

    final void setStepper(RXStepper value) {
        stepper.set(value);
    }

    // ==================== Navigation records ====================

    // Written by the stepper only. They follow the step object, not its index,
    // and are cleared when the step leaves the list.

    /** The step has been the current step. */
    final ReadOnlyBooleanWrapper visited = new ReadOnlyBooleanWrapper(this, "visited");
    /** An attempt to pass the step ended as {@code PASSED}. */
    final ReadOnlyBooleanWrapper passed = new ReadOnlyBooleanWrapper(this, "passed");
    /** An attempt to pass the step has started, whatever its outcome. */
    final ReadOnlyBooleanWrapper attempted = new ReadOnlyBooleanWrapper(this, "attempted");

    final void clearRecords() {
        visited.set(false);
        passed.set(false);
        attempted.set(false);
    }

    /**
     * Returns whether the step passes for its inputs as they are now: it has
     * no validation, or the validation's status passes.
     */
    final boolean passesNow() {
        Validation current = getValidation();
        if (current == null) {
            return true;
        }
        RXValidationStatus status = current.statusProperty().get();
        return status != null && status.passes();
    }

    // ==================== Styleable ====================

    private StringProperty id;
    private StringProperty style;
    private final ObservableList<String> styleClass = FXCollections.observableArrayList();

    /**
     * Sets the id of this step.
     *
     * @param value the id, or {@code null}
     */
    public final void setId(String value) {
        idProperty().set(value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final String getId() {
        return id == null ? null : id.get();
    }

    /**
     * The id of this step, mirrored onto the step header.
     *
     * @return the id property
     */
    public final StringProperty idProperty() {
        if (id == null) {
            id = new SimpleStringProperty(this, "id");
        }
        return id;
    }

    /**
     * Sets the inline CSS style of this step.
     *
     * @param value the style, or {@code null}
     */
    public final void setStyle(String value) {
        styleProperty().set(value);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public final String getStyle() {
        return style == null ? null : style.get();
    }

    /**
     * The inline CSS style of this step, mirrored onto the step header.
     *
     * @return the style property
     */
    public final StringProperty styleProperty() {
        if (style == null) {
            style = new SimpleStringProperty(this, "style");
        }
        return style;
    }

    /**
     * {@inheritDoc}
     *
     * <p>The classes other than {@code step} are mirrored onto the step
     * header.</p>
     */
    @Override
    public ObservableList<String> getStyleClass() {
        return styleClass;
    }

    /**
     * {@inheritDoc}
     *
     * @return {@code "RXStep"}
     */
    @Override
    public String getTypeSelector() {
        return "RXStep";
    }

    /**
     * {@inheritDoc}
     *
     * @return the owning {@link RXStepper}, or {@code null}
     */
    @Override
    public Styleable getStyleableParent() {
        return getStepper();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public ObservableSet<PseudoClass> getPseudoClassStates() {
        return FXCollections.emptyObservableSet();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getCssMetaData() {
        return Collections.emptyList();
    }

    // ==================== Validation contract ====================

    /**
     * What a stepper needs from the validation of one step. A step with an
     * {@link RXValidator} uses {@link #of(RXValidator, RXValidationFeedback)};
     * another validation engine implements the interface itself.
     *
     * <p>Every method is called on the JavaFX Application Thread, and the
     * outcome must be reported on it.</p>
     */
    public interface Validation {

        /**
         * Starts an attempt to pass the step: shows the step's problems and
         * reports, exactly once, how the attempt ended. Without anything to
         * wait for, the outcome is reported before this method returns. An
         * attempt that no longer counts, because the inputs changed while it
         * waited or it was cancelled, ends as
         * {@link RXValidationOutcome#SUPERSEDED}. Once it has reported
         * {@link RXValidationOutcome#PASSED}, the {@link #statusProperty()
         * status} passes for the same inputs.
         *
         * @param onDone receives the outcome
         */
        void validate(Consumer<RXValidationOutcome> onDone);

        /**
         * Ends the waiting attempt, if there is one, as
         * {@link RXValidationOutcome#SUPERSEDED}.
         */
        void cancel();

        /**
         * The state of the step for its inputs as they are now. The stepper
         * reads it without showing anything: a step it has tried shows an
         * error in its header while the status is
         * {@link RXValidationStatus#INVALID} or {@link RXValidationStatus#FAILED},
         * and a step the stepper passes through on its way forward must pass
         * now. It must not be {@code null}.
         *
         * @return the status property
         */
        ReadOnlyObjectProperty<RXValidationStatus> statusProperty();

        /**
         * Hides the step's messages again. Called by
         * {@link RXStepper#reset()}. The default does nothing.
         */
        default void reset() {
        }

        /**
         * Moves the focus to the first input that holds the step up. Called
         * after the stepper was held up by this step and shows it. The
         * default does nothing.
         */
        default void focusFirstBlocking() {
        }

        /**
         * Adapts a validation group and the feedback that shows its messages.
         * The stepper does not dispose either: the application disposes them
         * when the form goes away.
         *
         * @param validator the group of the step
         * @param feedback  the feedback that shows the group's messages; it
         *                  moves the focus to the first input with a problem
         * @return the validation of the step
         * @throws NullPointerException if an argument is {@code null}
         */
        static Validation of(RXValidator validator, RXValidationFeedback feedback) {
            Objects.requireNonNull(validator, "validator");
            Objects.requireNonNull(feedback, "feedback");
            return new Validation() {
                @Override
                public void validate(Consumer<RXValidationOutcome> onDone) {
                    validator.validate(onDone);
                }

                @Override
                public void cancel() {
                    validator.cancelValidation();
                }

                @Override
                public ReadOnlyObjectProperty<RXValidationStatus> statusProperty() {
                    return validator.statusProperty();
                }

                @Override
                public void reset() {
                    validator.reset();
                }

                @Override
                public void focusFirstBlocking() {
                    feedback.focusFirstBlocking(validator);
                }
            };
        }
    }
}
