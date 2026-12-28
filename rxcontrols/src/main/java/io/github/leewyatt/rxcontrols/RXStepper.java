package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import io.github.leewyatt.rxcontrols.event.RXStepperEvent;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.StepperAccess;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.RXStepperSkin;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationOutcome;
import javafx.beans.DefaultProperty;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.DurationConverter;
import javafx.css.converter.EnumConverter;
import javafx.event.EventHandler;
import javafx.geometry.Orientation;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Splits a long task into steps: a row (or column) of step headers that show
 * where the user is, which steps are done and which one has a problem, and
 * the content of the current step. Each step is an {@link RXStep}.
 *
 * <pre>{@code
 * RXStepper stepper = new RXStepper(
 *         new RXStep("Account", accountForm),
 *         new RXStep("Profile", profileForm),
 *         new RXStep("Review", summary));
 * back.setOnAction(e -> stepper.previous());
 * next.setOnAction(e -> stepper.next());
 * stepper.setOnFinished(e -> submit());
 * }</pre>
 *
 * <p>The stepper has no buttons of its own: the application places its Back
 * and Next buttons, below the stepper or inside the content of each step. A
 * stepper whose steps have no content shows only the headers, and the
 * application shows the content of the current step elsewhere.</p>
 *
 * <p><b>Navigation.</b> The current step is read-only and moves only through
 * {@link #next()}, {@link #previous()}, {@link #goTo(int)}, {@link #finish()}
 * and {@link #reset()}; a click on a step header, or Enter and Space on the
 * focused header, calls {@code goTo}. Calls from code follow the same rules as
 * the user:</p>
 * <ul>
 *   <li>Going back is always allowed and validates nothing.</li>
 *   <li>{@link #next()} validates the current step through its
 *       {@link RXStep#validationProperty() validation} and, once it passes,
 *       goes to the next step. When the step does not pass, the stepper
 *       stays and the validation shows why.</li>
 *   <li>{@code goTo} goes forward only to a step it can reach now: the
 *       current step passes for its inputs as they are, and every step on
 *       the way has been visited and passes now. A step whose validation has
 *       an asynchronous rule not yet asked about these inputs does not pass
 *       now; {@code next()} asks it. For any other step ahead it
 *       does nothing, and the header of that step is locked: it takes no
 *       clicks. On the way the stepper validates the current step; when a
 *       step stops passing before the stepper gets there, for example while
 *       a validation answers later, the stepper stops at that step and shows
 *       why.</li>
 *   <li>{@link #finish()}, and {@link #next()} on the last step, validate
 *       every step in order and move to the first one that does not pass.
 *       When all pass, the stepper is {@link #finishedProperty() finished}
 *       and fires {@link RXStepperEvent#FINISHED}.</li>
 *   <li>A validation may answer later. While the stepper waits it is
 *       {@link #validatingProperty() validating}; a newer navigation replaces
 *       the waiting one, so pressing Next twice moves one step.</li>
 *   <li>With {@link #linearProperty() linear} off, every step can be reached
 *       at once and only finishing validates.</li>
 * </ul>
 *
 * <p><b>Focus.</b> When the current step changes while the focus is inside
 * the stepper, the stepper takes the focus and its focused header is the new
 * current step; the focus elsewhere stays where it is. When a step holds the
 * stepper up, the stepper shows that step and calls the validation's
 * {@link RXStep.Validation#focusFirstBlocking() focusFirstBlocking}; if the
 * step has content and the focus did not get into it, the stepper takes the
 * focus. Enter and Space on the header of the current step are left to the
 * rest of the scene, so a default Next button still receives Enter while the
 * stepper has the focus.</p>
 *
 * <p><b>Orientation.</b> The stepper does not change its orientation with
 * its width. To switch to a vertical stepper on a narrow window, bind
 * {@link #orientationProperty() orientation} to the width of the window or
 * of an outer container, not to the stepper's own width.</p>
 */
@DefaultProperty("steps")
public class RXStepper extends Control {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-stepper";

    /**
     * Default orientation, also used when the orientation is {@code null}.
     */
    public static final Orientation DEFAULT_ORIENTATION = Orientation.HORIZONTAL;

    /**
     * Default label placement, also used when the label placement is {@code null}.
     */
    public static final LabelPlacement DEFAULT_LABEL_PLACEMENT = LabelPlacement.END;

    private static final boolean DEFAULT_LINEAR = true;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(250.0);
    private static final boolean DEFAULT_PRESERVE_CONTENT = false;

    private static final PseudoClass HORIZONTAL_PSEUDO = PseudoClass.getPseudoClass("horizontal");
    private static final PseudoClass VERTICAL_PSEUDO = PseudoClass.getPseudoClass("vertical");
    private static final PseudoClass LABEL_END_PSEUDO = PseudoClass.getPseudoClass("label-end");
    private static final PseudoClass LABEL_BOTTOM_PSEUDO = PseudoClass.getPseudoClass("label-bottom");

    static {
        StepperAccess.install(new StepperAccess.Bridge() {
            @Override
            public ReadOnlyBooleanProperty passedProperty(RXStep step) {
                return step.passed.getReadOnlyProperty();
            }

            @Override
            public ReadOnlyBooleanProperty attemptedProperty(RXStep step) {
                return step.attempted.getReadOnlyProperty();
            }

            @Override
            public ReadOnlyBooleanProperty visitedProperty(RXStep step) {
                return step.visited.getReadOnlyProperty();
            }

            @Override
            public boolean canReach(RXStepper stepper, int index) {
                return stepper.canReach(index);
            }

            @Override
            public ReadOnlyObjectProperty<RXStep> validatingStepProperty(RXStepper stepper) {
                return stepper.validatingStep.getReadOnlyProperty();
            }

            @Override
            public boolean isAnimateChange(RXStepper stepper) {
                return !stepper.updatingFromList;
            }

            @Override
            public ReadOnlyIntegerProperty focusRequestProperty(RXStepper stepper) {
                return stepper.focusRequest.getReadOnlyProperty();
            }
        });
    }

    // ==================== Enums ====================

    /**
     * Where the title and description of a horizontal stepper's steps sit.
     */
    public enum LabelPlacement {
        /** After the icon, on the same line. */
        END,
        /**
         * Below the icon, centered. The icons are evenly spaced: the first
         * and last steps reach the ends of the row, and a single step sits at
         * its start. At the stepper's preferred width the icons are as far
         * apart as the widest step is wide.
         */
        BOTTOM
    }

    // ==================== Navigation state ====================

    // Each navigation starts a new intent; an answer that arrives for an older
    // intent no longer counts.
    private long intent;
    private RXStep.Validation waitingOn;
    // True while the current step follows a change of the step list.
    private boolean updatingFromList;

    // ==================== Constructors ====================

    /**
     * Creates a stepper without steps.
     */
    public RXStepper() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.TAB_PANE);
        setAccessibleRoleDescription(Translations.text("RXStepper.roleDescription"));
        // One focus stop; the skin moves the focused header between the steps.
        setFocusTraversable(true);
        steps.addListener((ListChangeListener<RXStep>) this::onStepsChanged);
        updateOrientationPseudoClasses();
        updateLabelPlacementPseudoClasses();
    }

    /**
     * Creates a stepper with the given steps.
     *
     * @param steps the steps
     * @throws NullPointerException if a step is {@code null}
     */
    public RXStepper(RXStep... steps) {
        this();
        getSteps().setAll(steps);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXStepperSkin(this);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Always {@link Orientation#HORIZONTAL}: step contents can wrap, so the
     * height depends on the width.</p>
     */
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    // ==================== Steps ====================

    private final ObservableList<RXStep> steps = new NonNullObservableList<>("step");

    /**
     * The steps, in order. Adding a {@code null} step throws a
     * {@link NullPointerException}. A step is in at most one stepper's list,
     * at most once.
     *
     * <p>When the list changes, the current step stays the current step; when
     * it is removed, the step before it becomes the current step. A step that
     * leaves the list forgets that it was visited and passed. Every change
     * clears {@link #finishedProperty() finished} and cancels a waiting
     * validation. Replacing the whole list follows the same rule; call
     * {@link #reset()} afterwards to start the new steps from the first.</p>
     *
     * @return the steps
     */
    public final ObservableList<RXStep> getSteps() {
        return steps;
    }

    // ==================== Current Index (read-only) ====================

    private final ReadOnlyIntegerWrapper currentIndex = new ReadOnlyIntegerWrapper(this, "currentIndex", -1);

    /**
     * The index of the current step, or -1 when there are no steps. It
     * changes before {@link #currentStepProperty() currentStep}.
     *
     * @return the read-only current index property
     */
    public final ReadOnlyIntegerProperty currentIndexProperty() {
        return currentIndex.getReadOnlyProperty();
    }

    /**
     * Returns the index of the current step.
     *
     * @return the index, or -1 when there are no steps
     */
    public final int getCurrentIndex() {
        return currentIndex.get();
    }

    // ==================== Current Step (read-only) ====================

    private final ReadOnlyObjectWrapper<RXStep> currentStep = new ReadOnlyObjectWrapper<>(this, "currentStep");

    /**
     * The current step, or {@code null} when there are no steps.
     *
     * @return the read-only current step property
     */
    public final ReadOnlyObjectProperty<RXStep> currentStepProperty() {
        return currentStep.getReadOnlyProperty();
    }

    /**
     * Returns the current step.
     *
     * @return the step, or {@code null} when there are no steps
     */
    public final RXStep getCurrentStep() {
        return currentStep.get();
    }

    // ==================== Finished (read-only) ====================

    private final ReadOnlyBooleanWrapper finished = new ReadOnlyBooleanWrapper(this, "finished");

    /**
     * Whether every step passed after {@link #finish()}. While it is
     * {@code true}, {@code next()} and {@code finish()} do nothing. Moving to
     * another step, {@link #reset()} and changing the step list clear it, and
     * the stepper can be finished again.
     *
     * @return the read-only finished property
     */
    public final ReadOnlyBooleanProperty finishedProperty() {
        return finished.getReadOnlyProperty();
    }

    /**
     * Returns whether every step passed after {@link #finish()}.
     *
     * @return {@code true} if the stepper is finished
     */
    public final boolean isFinished() {
        return finished.get();
    }

    // ==================== Validating (read-only) ====================

    private final ReadOnlyBooleanWrapper validating = new ReadOnlyBooleanWrapper(this, "validating");

    /**
     * Whether a navigation waits for the answer of a step's validation. The
     * stepper does not disable anything meanwhile; bind a busy indicator or
     * the text of a button to it. A validation that answers at once never
     * sets it.
     *
     * @return the read-only validating property
     */
    public final ReadOnlyBooleanProperty validatingProperty() {
        return validating.getReadOnlyProperty();
    }

    /**
     * Returns whether a navigation waits for the answer of a validation.
     *
     * @return {@code true} while waiting
     */
    public final boolean isValidating() {
        return validating.get();
    }

    private final ReadOnlyObjectWrapper<RXStep> validatingStep = new ReadOnlyObjectWrapper<>(this, "validatingStep");

    // Incremented when the stepper takes the focus after a navigation, so the
    // skin puts its focused header on the current step even when the stepper
    // had the focus already.
    private final ReadOnlyIntegerWrapper focusRequest = new ReadOnlyIntegerWrapper(this, "focusRequest");

    // ==================== Linear ====================

    private final BooleanProperty linear = new SimpleBooleanProperty(this, "linear", DEFAULT_LINEAR);

    /**
     * Whether the steps are done in order. When {@code true}, going forward
     * validates the current step, and {@code goTo} or a click on a header
     * reaches a step ahead only while every step before it has been visited
     * and passes (see the class description). When {@code false},
     * {@code next()}, {@code previous()}, {@code goTo} and a click on a
     * header move at once, and only {@link #finish()} (or
     * {@code next()} on the last step) validates, every step in order.
     * Initial value is {@code true}.
     *
     * @return the linear property
     */
    public final BooleanProperty linearProperty() {
        return linear;
    }

    /**
     * Returns whether the steps are done in order.
     *
     * @return {@code true} if linear
     */
    public final boolean isLinear() {
        return linear.get();
    }

    /**
     * Sets whether the steps are done in order.
     *
     * @param value {@code true} to validate going forward
     */
    public final void setLinear(boolean value) {
        linear.set(value);
    }

    // ==================== Optional Text ====================

    private final StringProperty optionalText =
            new SimpleStringProperty(this, "optionalText", Translations.text("RXStepper.optional"));

    /**
     * The word shown under the title of every {@link RXStep#optionalProperty() optional} step.
     * Initial value is {@code "Optional"}, translated for the default locale when the stepper is
     * created; a new text shows at once. {@code null} and an empty text show no word. Screen
     * readers then say the built-in one, in the language of the default locale at that moment. To
     * say more about a single step, use its {@link RXStep#descriptionProperty() description}.
     *
     * @return the optional text property
     */
    public final StringProperty optionalTextProperty() {
        return optionalText;
    }

    /**
     * Returns the optional text.
     *
     * @return the optional text, or {@code null}
     */
    public final String getOptionalText() {
        return optionalText.get();
    }

    /**
     * Sets the optional text.
     *
     * @param value the optional text, or {@code null} for no word
     */
    public final void setOptionalText(String value) {
        optionalText.set(value);
    }

    // ==================== Orientation ====================

    private final ObjectProperty<Orientation> orientation =
            new StyleableObjectProperty<>(DEFAULT_ORIENTATION) {
                @Override
                protected void invalidated() {
                    updateOrientationPseudoClasses();
                }

                @Override
                public CssMetaData<? extends Styleable, Orientation> getCssMetaData() {
                    return StyleableProperties.ORIENTATION;
                }

                @Override
                public Object getBean() {
                    return RXStepper.this;
                }

                @Override
                public String getName() {
                    return "orientation";
                }
            };

    private void updateOrientationPseudoClasses() {
        boolean vertical = orientationOrDefault() == Orientation.VERTICAL;
        pseudoClassStateChanged(HORIZONTAL_PSEUDO, !vertical);
        pseudoClassStateChanged(VERTICAL_PSEUDO, vertical);
    }

    private Orientation orientationOrDefault() {
        Orientation value = getOrientation();
        return value == null ? DEFAULT_ORIENTATION : value;
    }

    /**
     * Whether the steps form a row, with the content of the current step
     * below it, or a column, with the content of the current step under its
     * header. Initial value is {@link Orientation#HORIZONTAL}; {@code null} is
     * rendered as horizontal. Sets the {@code :horizontal} or {@code :vertical}
     * pseudo-class.
     *
     * @return the orientation property
     */
    public final ObjectProperty<Orientation> orientationProperty() {
        return orientation;
    }

    /**
     * Returns the orientation.
     *
     * @return the orientation, or {@code null}
     */
    public final Orientation getOrientation() {
        return orientation.get();
    }

    /**
     * Sets the orientation.
     *
     * @param value the orientation, or {@code null} for horizontal
     */
    public final void setOrientation(Orientation value) {
        orientation.set(value);
    }

    // ==================== Label Placement ====================

    private final ObjectProperty<LabelPlacement> labelPlacement =
            new StyleableObjectProperty<>(DEFAULT_LABEL_PLACEMENT) {
                @Override
                protected void invalidated() {
                    updateLabelPlacementPseudoClasses();
                }

                @Override
                public CssMetaData<? extends Styleable, LabelPlacement> getCssMetaData() {
                    return StyleableProperties.LABEL_PLACEMENT;
                }

                @Override
                public Object getBean() {
                    return RXStepper.this;
                }

                @Override
                public String getName() {
                    return "labelPlacement";
                }
            };

    private void updateLabelPlacementPseudoClasses() {
        LabelPlacement value = getLabelPlacement() == null ? DEFAULT_LABEL_PLACEMENT : getLabelPlacement();
        pseudoClassStateChanged(LABEL_END_PSEUDO, value == LabelPlacement.END);
        pseudoClassStateChanged(LABEL_BOTTOM_PSEUDO, value == LabelPlacement.BOTTOM);
    }

    /**
     * Where the title and description of each step sit in a horizontal
     * stepper; a vertical stepper always places them after the icon. Initial
     * value is {@link LabelPlacement#END}; {@code null} is rendered as
     * {@code END}. Sets the {@code :label-end} or {@code :label-bottom}
     * pseudo-class.
     *
     * <p>When the row is too narrow, the titles and descriptions end in an
     * ellipsis; the icons keep their size. With {@code BOTTOM} a narrower
     * row first brings the icons closer, and the labels of a step end in an
     * ellipsis once the step is wider than the distance between two icons.
     * Where the row is too narrow for the labels, use a vertical stepper.</p>
     *
     * @return the label placement property
     */
    public final ObjectProperty<LabelPlacement> labelPlacementProperty() {
        return labelPlacement;
    }

    /**
     * Returns the label placement.
     *
     * @return the label placement, or {@code null}
     */
    public final LabelPlacement getLabelPlacement() {
        return labelPlacement.get();
    }

    /**
     * Sets the label placement.
     *
     * @param value the label placement, or {@code null} for {@code END}
     */
    public final void setLabelPlacement(LabelPlacement value) {
        labelPlacement.set(value);
    }

    // ==================== Content Animation ====================

    private final ObjectProperty<PageAnimation> contentAnimation =
            new SimpleObjectProperty<>(this, "contentAnimation", new AnimSlide());

    /**
     * The transition played between the contents of two steps in a
     * horizontal stepper, forward when the new step comes later. Initial
     * value is a new {@link AnimSlide} for each stepper; {@code null} means
     * there is no transition to play and the content switches at once. A
     * vertical stepper always reveals the content under the header. A
     * {@code PageAnimation} instance may be reused one transition after
     * another, but must not be shared by two live steppers.
     *
     * @return the content animation property
     */
    public final ObjectProperty<PageAnimation> contentAnimationProperty() {
        return contentAnimation;
    }

    /**
     * Returns the content animation.
     *
     * @return the animation, or {@code null} to switch at once
     */
    public final PageAnimation getContentAnimation() {
        return contentAnimation.get();
    }

    /**
     * Sets the content animation.
     *
     * @param value the animation, or {@code null} to switch at once
     */
    public final void setContentAnimation(PageAnimation value) {
        contentAnimation.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXStepper.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether the content of the steps moves when the current step changes:
     * the {@link #contentAnimationProperty() content animation} of a
     * horizontal stepper and the reveal under the header of a vertical one.
     * When {@code false}, the content switches at once. The ripple of the
     * step headers does not follow it; turn it off with
     * {@code -rx-ripple-enabled: false} on the headers. Initial value is
     * {@code true}.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether the content of the steps moves.
     *
     * @return {@code true} if animated
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether the content of the steps moves.
     *
     * @param value {@code true} to animate
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation Duration ====================

    private final ObjectProperty<Duration> animationDuration =
            new StyleableObjectProperty<>(DEFAULT_ANIMATION_DURATION) {
                @Override
                public CssMetaData<? extends Styleable, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXStepper.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * How long the content takes to change. Initial value is 250 ms;
     * {@code null}, zero, negative, unknown and indefinite durations switch
     * at once.
     *
     * @return the animation duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the animation duration.
     *
     * @return the duration, or {@code null}
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the animation duration.
     *
     * @param value the duration
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Preserve Content ====================

    private final BooleanProperty preserveContent =
            new SimpleBooleanProperty(this, "preserveContent", DEFAULT_PRESERVE_CONTENT);

    /**
     * Whether the content of every step stays in the scene graph. When
     * {@code false}, only the content of the current step is attached, and in
     * a horizontal stepper the content area is as tall as the current step,
     * so what is below the stepper moves when the step changes. When
     * {@code true}, every content stays attached and hidden, and the content
     * area is as tall as the tallest step: use it in a dialog, or wherever the
     * height must stay the same. Initial value is {@code false}.
     *
     * @return the preserve content property
     */
    public final BooleanProperty preserveContentProperty() {
        return preserveContent;
    }

    /**
     * Returns whether the content of every step stays in the scene graph.
     *
     * @return {@code true} to keep every content attached
     */
    public final boolean isPreserveContent() {
        return preserveContent.get();
    }

    /**
     * Sets whether the content of every step stays in the scene graph.
     *
     * @param value {@code true} to keep every content attached
     */
    public final void setPreserveContent(boolean value) {
        preserveContent.set(value);
    }

    // ==================== On Finished ====================

    private ObjectProperty<EventHandler<RXStepperEvent>> onFinished;

    /**
     * The handler of {@link RXStepperEvent#FINISHED}.
     *
     * @return the on-finished property
     */
    public final ObjectProperty<EventHandler<RXStepperEvent>> onFinishedProperty() {
        if (onFinished == null) {
            onFinished = new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXStepperEvent.FINISHED, get());
                }

                @Override
                public Object getBean() {
                    return RXStepper.this;
                }

                @Override
                public String getName() {
                    return "onFinished";
                }
            };
        }
        return onFinished;
    }

    /**
     * Returns the handler of {@link RXStepperEvent#FINISHED}.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXStepperEvent> getOnFinished() {
        return onFinished == null ? null : onFinished.get();
    }

    /**
     * Sets the handler of {@link RXStepperEvent#FINISHED}.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnFinished(EventHandler<RXStepperEvent> value) {
        onFinishedProperty().set(value);
    }

    // ==================== Navigation ====================

    /**
     * Goes to the next step once the current step passes. On the last step it
     * is {@link #finish()}. Does nothing while the stepper is finished or has
     * no steps.
     */
    public final void next() {
        int from = getCurrentIndex();
        if (from < 0 || isFinished()) {
            return;
        }
        if (from == steps.size() - 1) {
            finish();
        } else {
            goForward(from + 1);
        }
    }

    /**
     * Goes back one step at once, without validating, and cancels a waiting
     * validation. Does nothing on the first step.
     */
    public final void previous() {
        int from = getCurrentIndex();
        if (from <= 0) {
            return;
        }
        newIntent();
        advanceTo(from - 1);
    }

    /**
     * Goes to a step, as a click on its header does: back at once; forward
     * only to a step the stepper can reach now (see the class description).
     * Does nothing for the current step, and for a step ahead that a linear
     * stepper cannot reach now.
     *
     * @param index the index of the step
     * @throws IndexOutOfBoundsException if the index is not that of a step
     */
    public final void goTo(int index) {
        Objects.checkIndex(index, steps.size());
        int from = getCurrentIndex();
        if (index == from) {
            return;
        }
        if (index < from) {
            newIntent();
            advanceTo(index);
        } else if (canReach(index)) {
            goForward(index);
        }
    }

    /**
     * Validates every step in order. The first step that does not pass
     * becomes the current step and gets the focus. When all pass, and still
     * pass once the last answer has arrived, the stepper becomes
     * {@link #finishedProperty() finished} and fires
     * {@link RXStepperEvent#FINISHED}; the current step does not change. Does
     * nothing while the stepper is finished or has no steps.
     */
    public final void finish() {
        if (steps.isEmpty() || isFinished()) {
            return;
        }
        finishFrom(0, newIntent());
    }

    /**
     * Starts over: cancels a waiting validation, makes the first step the
     * current step, forgets which steps were visited and passed, clears
     * {@link #finishedProperty() finished} and resets the validation of
     * every step, which hides its messages. It does not clear the inputs.
     * Does nothing when there are no steps.
     */
    public final void reset() {
        if (steps.isEmpty()) {
            return;
        }
        newIntent();
        finished.set(false);
        for (RXStep step : steps) {
            step.clearRecords();
            RXStep.Validation validation = step.getValidation();
            if (validation != null) {
                validation.reset();
            }
        }
        advanceTo(0);
    }

    /**
     * Cancels a waiting validation: its answer no longer moves the stepper.
     * The current step and what the stepper knows about the steps stay as
     * they are. Call it when the wizard is closed or given up while it may be
     * waiting, for example in the {@code onHiding} handler of a dialog. The
     * stepper does not call it when it is merely hidden.
     */
    public final void cancelValidation() {
        newIntent();
    }

    // Whether goTo can take the stepper to the step now. Going forward in a
    // linear stepper needs the current step and every step on the way to pass
    // for their inputs as they are, and every step on the way to have been
    // visited; going back always can.
    private boolean canReach(int index) {
        int from = getCurrentIndex();
        if (index < 0 || index >= steps.size() || from < 0) {
            return false;
        }
        if (!isLinear() || index <= from) {
            return true;
        }
        if (!steps.get(from).passesNow()) {
            return false;
        }
        for (int i = from + 1; i < index; i++) {
            RXStep step = steps.get(i);
            if (!step.visited.get() || !step.passesNow()) {
                return false;
            }
        }
        return true;
    }

    private void goForward(int target) {
        long mine = newIntent();
        int from = getCurrentIndex();
        if (!isLinear()) {
            advanceTo(target);
            return;
        }
        attempt(from, mine, () -> {
            int reached = from + 1;
            while (reached < target && steps.get(reached).visited.get() && steps.get(reached).passesNow()) {
                reached++;
            }
            boolean seenBefore = steps.get(reached).visited.get();
            advanceTo(reached);
            if (reached < target && seenBefore) {
                // A step seen before does not pass now: show why the stepper
                // stopped here. A step seen for the first time stays quiet.
                attempt(reached, newIntent(), () -> {
                });
            }
        });
    }

    private void finishFrom(int index, long mine) {
        if (index == steps.size()) {
            // The last look: an input of an earlier step may have changed
            // while a later step waited.
            for (int i = 0; i < steps.size(); i++) {
                if (!steps.get(i).passesNow()) {
                    finishFrom(i, mine);
                    return;
                }
            }
            finished.set(true);
            fireEvent(new RXStepperEvent(RXStepperEvent.FINISHED, this));
            return;
        }
        attempt(index, mine, () -> finishFrom(index + 1, mine));
    }

    /** Starts a new intent; whatever an older one waited for no longer counts. */
    private long newIntent() {
        intent++;
        RXStep.Validation abandoned = waitingOn;
        setWaiting(null, null);
        if (abandoned != null) {
            // Reports SUPERSEDED at once, to a callback whose intent is over.
            abandoned.cancel();
        }
        return intent;
    }

    private void attempt(int index, long mine, Runnable onPassed) {
        RXStep step = steps.get(index);
        step.attempted.set(true);
        RXStep.Validation validation = step.getValidation();
        if (validation == null) {
            step.passed.set(true);
            onPassed.run();
            return;
        }
        boolean[] reported = {false};
        validation.validate(outcome -> {
            if (reported[0]) {
                return;
            }
            reported[0] = true;
            if (mine != intent) {
                return;
            }
            setWaiting(null, null);
            if (outcome == RXValidationOutcome.PASSED) {
                step.passed.set(true);
                onPassed.run();
            } else if (outcome != RXValidationOutcome.SUPERSEDED) {
                if (getCurrentIndex() != index) {
                    moveTo(index);
                }
                focusBlockingStep(step);
            }
        });
        if (!reported[0] && mine == intent) {
            setWaiting(validation, step);
        }
    }

    private void setWaiting(RXStep.Validation validation, RXStep step) {
        waitingOn = validation;
        validatingStep.set(step);
        validating.set(step != null);
    }

    /** Moves after a navigation that went through; the focus follows if it was in the stepper. */
    private void advanceTo(int index) {
        boolean focusInside = isFocusWithin(this);
        moveTo(index);
        if (focusInside) {
            focusSelf();
        }
    }

    private void moveTo(int index) {
        RXStep step = steps.get(index);
        step.visited.set(true);
        finished.set(false);
        currentIndex.set(index);
        currentStep.set(step);
    }

    private void focusBlockingStep(RXStep step) {
        RXStep.Validation validation = step.getValidation();
        if (validation != null) {
            validation.focusFirstBlocking();
        }
        // A step without content is a header-only stepper whose form is
        // elsewhere: the hook may have put the focus there.
        Node content = step.getContent();
        if (content != null && !isFocusWithin(content)) {
            focusSelf();
        }
    }

    private void focusSelf() {
        requestFocus();
        focusRequest.set(focusRequest.get() + 1);
    }

    private boolean isFocusWithin(Node root) {
        Scene scene = getScene();
        for (Node node = scene == null ? null : scene.getFocusOwner(); node != null; node = node.getParent()) {
            if (node == root) {
                return true;
            }
        }
        return false;
    }

    // ==================== Step list ====================

    private void onStepsChanged(ListChangeListener.Change<? extends RXStep> change) {
        int oldIndex = getCurrentIndex();
        RXStep oldStep = getCurrentStep();
        Scene scene = getScene();
        Node owner = oldStep != null && scene != null && isFocusWithin(this) ? scene.getFocusOwner() : null;
        while (change.next()) {
            for (RXStep step : change.getRemoved()) {
                // A permutation or a setAll that keeps the step is no removal.
                if (!steps.contains(step)) {
                    step.setStepper(null);
                    step.clearRecords();
                }
            }
            for (RXStep step : change.getAddedSubList()) {
                step.setStepper(this);
            }
        }
        newIntent();
        finished.set(false);
        updatingFromList = true;
        try {
            if (steps.isEmpty()) {
                currentIndex.set(-1);
                currentStep.set(null);
            } else if (oldStep == null) {
                moveTo(0);
            } else if (steps.contains(oldStep)) {
                currentIndex.set(steps.indexOf(oldStep));
            } else {
                moveTo(Math.max(0, Math.min(oldIndex - 1, steps.size() - 1)));
            }
        } finally {
            updatingFromList = false;
        }
        // Removing the current step can leave the index unchanged.
        if (owner != null && getCurrentStep() != oldStep && getScene() == scene && scene.getFocusOwner() == owner) {
            focusSelf();
        }
    }

    // ==================== CSS Metadata ====================

    private static class StyleableProperties {

        private static final CssMetaData<RXStepper, Orientation> ORIENTATION =
                new CssMetaData<>("-fx-orientation",
                        new EnumConverter<>(Orientation.class), DEFAULT_ORIENTATION) {
                    @Override
                    public boolean isSettable(RXStepper control) {
                        return !control.orientation.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Orientation> getStyleableProperty(RXStepper control) {
                        return (StyleableProperty<Orientation>) control.orientationProperty();
                    }
                };

        private static final CssMetaData<RXStepper, LabelPlacement> LABEL_PLACEMENT =
                new CssMetaData<>("-rx-label-placement",
                        new EnumConverter<>(LabelPlacement.class), DEFAULT_LABEL_PLACEMENT) {
                    @Override
                    public boolean isSettable(RXStepper control) {
                        return !control.labelPlacement.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<LabelPlacement> getStyleableProperty(RXStepper control) {
                        return (StyleableProperty<LabelPlacement>) control.labelPlacementProperty();
                    }
                };

        private static final CssMetaData<RXStepper, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXStepper control) {
                        return !control.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXStepper control) {
                        return (StyleableProperty<Boolean>) control.animatedProperty();
                    }
                };

        private static final CssMetaData<RXStepper, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration",
                        DurationConverter.getInstance(), DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXStepper control) {
                        return !control.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXStepper control) {
                        return (StyleableProperty<Duration>) control.animationDurationProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            styleables.add(ORIENTATION);
            styleables.add(LABEL_PLACEMENT);
            styleables.add(ANIMATED);
            styleables.add(ANIMATION_DURATION);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata associated with this class.
     *
     * @return the CSS metadata list
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
