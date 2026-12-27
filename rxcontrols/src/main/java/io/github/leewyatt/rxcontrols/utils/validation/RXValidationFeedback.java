package io.github.leewyatt.rxcontrols.utils.validation;

import io.github.leewyatt.rxcontrols.RXPlacement;
import io.github.leewyatt.rxcontrols.internal.FormItemAccess;
import io.github.leewyatt.rxcontrols.internal.ValidationFeedbackAccess;
import io.github.leewyatt.rxcontrols.internal.ValidationHintLayer;
import io.github.leewyatt.rxcontrols.internal.ValidationHintSupport;
import io.github.leewyatt.rxcontrols.internal.ValidationIconSupport;
import io.github.leewyatt.rxcontrols.internal.ValidationMessages;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import javafx.animation.PauseTransition;
import javafx.beans.InvalidationListener;
import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.stage.Window;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Shows checks on the nodes of a form. The checks know nothing about nodes;
 * this class is where the two meet. It works on the JavaFX Application
 * Thread.
 *
 * <p><b>Marks.</b> Every node a check is shown on gets these pseudo-classes,
 * whatever else is chosen:</p>
 * <ul>
 *   <li>{@code :rx-invalid} while a revealed check is
 *       {@link RXValidationStatus#INVALID} or {@link RXValidationStatus#FAILED};</li>
 *   <li>{@code :rx-warning} while a revealed check passes with a warning;</li>
 *   <li>{@code :rx-validating} while a revealed check waits for its
 *       asynchronous rule.
 *       Meanwhile the node keeps the marks of the last result the check
 *       showed, so a border does not go away and come back while the user
 *       types; a result from before the check was revealed was never shown
 *       and is not kept;</li>
 *   <li>{@code :rx-valid} while every check of the node is revealed and
 *       passes. The theme draws nothing for it.</li>
 * </ul>
 * <p>The theme of this library draws the first two on its own input controls.
 * It also draws them on JavaFX input controls ({@code TextField},
 * {@code ComboBox}, {@code CheckBox} and others) and on the text of a
 * {@linkplain #show(RXCheck, Node, Label) message label}, but only when the
 * node is inside a control or layout of this library, such as
 * {@code RXOverlayPane} or {@code RXFlowPane}: the library's style sheet comes
 * with its own nodes, and a node takes it from its nearest ancestor that has
 * one. A node outside them, or one the theme does not know, gets the
 * pseudo-classes but no look of its own; give it a rule in the application's
 * style sheet. While messages are shown, the first error, or else the first
 * warning, is the node's accessible help.</p>
 *
 * <p><b>Text.</b> A node shown with a label, a form item or a renderer has
 * its messages written there; a label shows its own text, such as a help
 * line, while the node has none. Other nodes use the hint card and the
 * tooltip of their icon. Either can be turned off independently. A node shows
 * the messages of all its checks together, in the order the checks were added
 * to it, so one check never wipes out what another reported.</p>
 *
 * <p><b>Hint card.</b> One card per form follows the keyboard focus by default.
 * Use {@link #hintCardTrigger(HintCardTrigger)} to follow the pointer instead
 * or to preview another field while typing. The card stands
 * below the field, or above it when there is no room below, or where
 * {@link #hintCardPlacement(RXPlacement)} puts it, and says what the field's
 * checks report. It glides to the next field that has something to say, and
 * goes away while the field has nothing to say or is scrolled out of
 * sight. It lies in the nearest {@code RXOverlayPane} above the field, in the
 * field's own window. Page fields have their hints below the pane's other
 * overlays. A dialog's hints and icons sit just above that dialog, so a
 * later modal dialog covers them and blocks presses on the icons.
 * The card never takes the mouse. Without such a pane no card is shown, and
 * a warning is logged once for the form; a form in a popup window needs a
 * pane around the popup's content, and a form in a {@code SubScene} one inside
 * the sub-scene. {@link #hintCardVisible(boolean)} turns the card off.</p>
 *
 * <p><b>Icons.</b> A node shown without any of these carries a small icon,
 * centered on one of its points: the top right corner by default
 * ({@link #iconPosition(Pos)}, {@link #iconOffset(double, double)}). The
 * first of these that applies is shown: an error icon while one of its
 * revealed checks fails, a turning one while one waits for its asynchronous
 * rule, a warning icon while one passes with a warning, and, on a node
 * {@link #validIconVisible(Node, boolean)} chooses, a check mark while all of
 * them pass. The kinds differ in shape as well as in color. A waiting check
 * keeps its marks, but not its icon: the icon tells that the new value is
 * being checked. The tooltip lists the node's messages, except while the
 * card shows them; pressing the icon gives the node the focus. The icon lies
 * in the same {@code RXOverlayPane} as the card would, follows the node, and
 * is hidden while its point is out of sight. Like the node, it is cut off at
 * the edge of a scroll pane's viewport, so leave room there for the icons of
 * nodes that reach the edge. Without such a pane there is no icon either, and
 * the same warning is logged once for the form.
 * {@link #iconVisible(boolean)} turns the icons off.</p>
 *
 * <p><b>Showing.</b> A check is {@linkplain RXCheck#revealedProperty()
 * revealed} when the keyboard focus leaves one of its nodes for another node
 * of the same window. It is also revealed when the inputs of a node's checks
 * change while the node holds the focus and then stay the same for
 * {@linkplain #revealDelay(Duration) a pause} of one second: the checks of
 * the node are then revealed together if one of them reports an error or a
 * warning, could not check the inputs, or still waits for its asynchronous
 * rule. So an error appears when the user stops typing or leaves a field, not
 * at the first character of a value that needs three. Focus that moves inside
 * the node, such as between the buttons of a radio group shown on their box,
 * does not leave it; switching to another window does not either.
 * {@link RXValidator#validate()} reveals every check; a node that never takes
 * the focus shows its messages from then on. A change made while the node
 * holds the focus counts as the user's, whoever makes it: to clear a form,
 * clear its model first and then call {@link RXValidator#reset()}, which also
 * drops a reveal that waits for its pause. The node that holds the focus
 * during the reset does not reveal its checks when the focus first leaves
 * it, unless its inputs change before, so the focus can then move to the
 * first field of the cleared form.</p>
 *
 * <p>The feedback observes its checks and nodes with strong listeners; call
 * {@link #dispose()} when the form goes away.</p>
 */
public final class RXValidationFeedback {

    /** How the form chooses which field's messages to show in its hint card. */
    public enum HintCardTrigger {
        /** Follow the keyboard focus immediately. This is the default. */
        FOCUS,

        /** Show the card only while the pointer rests over the field. */
        HOVER,

        /**
         * Follow the focus and temporarily show the messages of a hovered field.
         * Leaving the field, moving focus or pressing a key in a field returns
         * the card to the focus. Moving the pointer can start another preview.
         */
        FOCUS_OR_HOVER
    }

    // ==================== Constants ====================

    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("rx-invalid");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("rx-warning");
    private static final PseudoClass VALIDATING = PseudoClass.getPseudoClass("rx-validating");
    private static final PseudoClass VALID = PseudoClass.getPseudoClass("rx-valid");
    private static final Logger LOGGER = Logger.getLogger(RXValidationFeedback.class.getName());

    /**
     * How long the inputs of a focused node stay the same after a change
     * before its checks are revealed, unless {@link #revealDelay(Duration)}
     * sets another time.
     */
    public static final Duration DEFAULT_REVEAL_DELAY = Duration.seconds(1.0);

    /** How long the pointer rests over a field before its hint card appears by default. */
    public static final Duration DEFAULT_HINT_CARD_SHOW_DELAY = Duration.millis(300);

    // ==================== Internal State ====================

    private final Map<Node, Target> targets = new IdentityHashMap<>();
    private final List<Target> order = new ArrayList<>();
    private final Map<RXCheck, Node> firstNodes = new IdentityHashMap<>();
    private boolean hintCardVisible = true;
    private HintCardTrigger hintCardTrigger = HintCardTrigger.FOCUS;
    private Duration hintCardShowDelay = DEFAULT_HINT_CARD_SHOW_DELAY;
    private String pendingText;
    private RXPlacement hintCardPlacement = RXPlacement.BOTTOM_START;
    private ValidationHintSupport hints;
    private final ValidationIconSupport icons = new ValidationIconSupport(this::warnHostMissing);
    private boolean iconVisible = true;
    private final Set<Node> validIconNodes = Collections.newSetFromMap(new IdentityHashMap<>());
    private Duration revealDelay = DEFAULT_REVEAL_DELAY;
    // One pause per form: only the node that holds the focus is waited for.
    private PauseTransition revealPause;
    private Target pausedTarget;
    // A missing overlay pane is a setup mistake: one warning per form says it.
    private boolean hostWarned;
    private boolean disposed;

    // ==================== Constructors ====================

    /**
     * Creates the feedback of a form, with the hint card and the icons shown.
     */
    public RXValidationFeedback() {
    }

    // ==================== Configuration ====================

    /**
     * Sets whether the hint card shows the messages of the nodes that were
     * shown without a label, a form item or a renderer. Field marks and icons
     * keep their own settings. The card is enabled by default.
     *
     * @param value whether the card is shown
     * @return this feedback
     */
    public RXValidationFeedback hintCardVisible(boolean value) {
        hintCardVisible = value;
        configureTrigger();
        return this;
    }

    /**
     * Chooses which field the hint card follows. The default is
     * {@link HintCardTrigger#FOCUS}. Hovering over a field only shows messages
     * already available for display. It never reveals a check or moves focus.
     * The field's icon retains its own tooltip.
     *
     * @param trigger how to select the field
     * @return this feedback
     * @throws NullPointerException if {@code trigger} is {@code null}
     */
    public RXValidationFeedback hintCardTrigger(HintCardTrigger trigger) {
        hintCardTrigger = Objects.requireNonNull(trigger, "trigger");
        configureTrigger();
        return this;
    }

    /**
     * Sets the hover delay, initially {@link #DEFAULT_HINT_CARD_SHOW_DELAY}.
     * Zero shows the card on entry. Focus changes remain immediate and
     * {@link #revealDelay(Duration)} still governs when typing reveals checks.
     *
     * @param delay a finite, nonnegative duration
     * @return this feedback
     * @throws NullPointerException if {@code delay} is {@code null}
     * @throws IllegalArgumentException if the delay is negative, unknown or indefinite
     */
    public RXValidationFeedback hintCardShowDelay(Duration delay) {
        Objects.requireNonNull(delay, "delay");
        if (delay.lessThan(Duration.ZERO) || delay.isUnknown() || delay.isIndefinite()) {
            throw new IllegalArgumentException("The hover delay must be finite and nonnegative: " + delay);
        }
        hintCardShowDelay = delay;
        configureTrigger();
        return this;
    }

    /**
     * Sets the text shown while a revealed check waits for its asynchronous
     * rule, such as "Checking…", in the hint card, in the tooltip of the
     * node's icon, in message labels and in form items. The library has no
     * text of its own;
     * without one nothing is written while waiting, and only the turning icon
     * and the {@code :rx-validating} mark tell.
     *
     * @param text the text, or {@code null} for none
     * @return this feedback
     */
    public RXValidationFeedback pendingText(String text) {
        pendingText = text == null || text.isEmpty() ? null : text;
        renderAll();
        return this;
    }

    /**
     * Chooses where the hint card goes next to a field:
     * {@link RXPlacement#BOTTOM_START}, the default, below the field with its
     * leading edge on the field's, or any other placement, such as
     * {@link RXPlacement#RIGHT} beside the field. As everywhere in the
     * library, the start and end of a placement above or below follow the
     * field's orientation, and left and right are the screen's.
     *
     * <p>Below, the card lies over the field that comes next; above, over the
     * one before; beside, over what is beside the form, outside a scroll pane
     * too, so leave room there. Where there is no room, the card goes to the
     * other side, and from beside a field with no room on either side, below
     * it. It keeps clear of the field's icon.</p>
     *
     * @param placement the placement
     * @return this feedback
     * @throws NullPointerException if {@code placement} is {@code null}
     */
    public RXValidationFeedback hintCardPlacement(RXPlacement placement) {
        hintCardPlacement = Objects.requireNonNull(placement, "placement");
        if (hints != null) {
            hints.setPlacement(placement);
        }
        return this;
    }

    /**
     * Sets whether the nodes that were shown without a label, a form item or a
     * renderer carry an icon while they report an error or a warning, or wait
     * for an answer, with their messages in the icon's tooltip. Icons are shown by
     * default; like the card, they need an {@code RXOverlayPane} above the
     * node.
     *
     * @param value whether icons are shown
     * @return this feedback
     */
    public RXValidationFeedback iconVisible(boolean value) {
        iconVisible = value;
        renderAll();
        return this;
    }

    /**
     * Chooses the point of a node the center of its icon goes to, such as
     * {@link Pos#TOP_RIGHT}, the default, or {@link Pos#CENTER_RIGHT}. Left
     * and right swap in a node laid out from right to left.
     *
     * @param position the point
     * @return this feedback
     * @throws NullPointerException if {@code position} is {@code null}
     */
    public RXValidationFeedback iconPosition(Pos position) {
        icons.setPosition(Objects.requireNonNull(position, "position"));
        if (hints != null) {
            hints.update();
        }
        return this;
    }

    /**
     * Moves the icons away from their point: {@code x} toward the trailing
     * edge of the node, {@code y} down. Both are {@code 0} by default.
     *
     * @param x the horizontal distance
     * @param y the vertical distance
     * @return this feedback
     */
    public RXValidationFeedback iconOffset(double x, double y) {
        icons.setOffset(x, y);
        if (hints != null) {
            hints.update();
        }
        return this;
    }

    /**
     * Sets whether the icon of a node also shows while all its revealed
     * checks pass: a check mark, on a node shown without a label, a form item
     * or a renderer, while icons are shown. It is off for every node by default.
     * A check mark helps where the user cannot be sure of the answer, such as
     * a user name that must be free or a new password that has rules to
     * meet; on a plain field, such as a name, it leaves the user wondering
     * what was checked. The node need not be shown yet.
     *
     * @param node  the node
     * @param value whether the node shows a check mark when it passes
     * @return this feedback
     * @throws NullPointerException if {@code node} is {@code null}
     */
    public RXValidationFeedback validIconVisible(Node node, boolean value) {
        Objects.requireNonNull(node, "node");
        if (disposed) {
            return this;
        }
        boolean changed = value ? validIconNodes.add(node) : validIconNodes.remove(node);
        Target target = targets.get(node);
        if (changed && target != null) {
            target.render();
        }
        return this;
    }

    /**
     * Sets how long the inputs of a node have to stay the same, after they
     * change while the node holds the keyboard focus, before its checks are
     * revealed: when the user stops typing, the field says what is wrong with
     * it without waiting for the user to leave it. When the pause ends, all
     * the checks of the node are revealed if one of them reports an error or
     * a warning, could not check the inputs, or still waits for its
     * asynchronous rule; otherwise none is. The pause is
     * {@link #DEFAULT_REVEAL_DELAY one second} by default; zero reveals at the
     * change itself, and {@link Duration#INDEFINITE} only when the focus
     * leaves the node or the group is validated.
     *
     * @param delay the pause
     * @return this feedback
     * @throws NullPointerException     if {@code delay} is {@code null}
     * @throws IllegalArgumentException if {@code delay} is negative or unknown
     */
    public RXValidationFeedback revealDelay(Duration delay) {
        Objects.requireNonNull(delay, "delay");
        if (delay.lessThan(Duration.ZERO) || delay.isUnknown()) {
            throw new IllegalArgumentException("The delay must not be negative: " + delay);
        }
        revealDelay = delay;
        stopPause();
        return this;
    }

    // ==================== Showing ====================

    /**
     * Shows a check on a node, with its messages in the hint card.
     *
     * @param check the check
     * @param node  the node the check belongs to; it is marked, it reveals the
     *              check when the focus leaves it for another node of the same
     *              window, and it takes the focus when the check holds the
     *              form up
     * @return this feedback
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValidationFeedback show(RXCheck check, Node node) {
        return attach(check, node, null);
    }

    /**
     * Shows a check on a node and writes the messages of the node into a
     * label, one per line, instead of the hint card; give each node a label of
     * its own. The text the label has at this call is its own, such as a help
     * line under the field or nothing: the label shows it whenever the node
     * has no messages to show, after a reset as well, and gets it back when
     * the feedback is disposed. Set that text before this call; while the
     * label is shown here, the next change of the messages writes over any
     * text the application gives it, so a help text that changes belongs in
     * a {@linkplain #show(RXCheck, Node, Consumer) renderer} instead.
     *
     * <p>The label gets the same marks as the node, but not
     * {@code :rx-invalid} or {@code :rx-warning} while it shows its own text:
     * a check that waits keeps the node's last mark, and one that could not be
     * checked may have no message. The theme colors the text by the marks when
     * the label is inside a control or layout of this library. A rule of the
     * application's style sheet that colors the label, such as for a help
     * line, outranks the theme's colors, so give the marked states a rule
     * there too.</p>
     *
     * @param check   the check
     * @param node    the node the check belongs to
     * @param message the label for the text
     * @return this feedback
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValidationFeedback show(RXCheck check, Node node, Label message) {
        return attach(check, node, new Place(Objects.requireNonNull(message, "message"), null, null));
    }

    /**
     * Shows a check on a node and leaves the text to the application instead
     * of the hint card: the renderer receives the visible messages of every
     * check of the node whenever they change, and an empty list when the
     * feedback is disposed. The marks still apply.
     *
     * @param check    the check
     * @param node     the node the check belongs to
     * @param renderer receives the messages
     * @return this feedback
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValidationFeedback show(RXCheck check, Node node, Consumer<List<RXValidationMessage>> renderer) {
        return attach(check, node, new Place(null, Objects.requireNonNull(renderer, "renderer"), null));
    }

    /**
     * Shows a check on a node and writes the messages of the node under the
     * content of a form item instead of the hint card, below the item's help
     * text. The item need not hold the node itself: nodes that share an item,
     * such as two date fields, share the place for their messages too. There
     * they come in the order the nodes were shown, and a message that several
     * of them report, such as one of a check shown on both, comes once. The
     * {@linkplain #pendingText(String) pending text} is shown there as well.
     *
     * @param check the check
     * @param node  the node the check belongs to
     * @param item  the form item for the messages
     * @return this feedback
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValidationFeedback show(RXCheck check, Node node, RXFormItem item) {
        return attach(check, node, new Place(null, null, Objects.requireNonNull(item, "item")));
    }

    private RXValidationFeedback attach(RXCheck check, Node node, Place place) {
        Objects.requireNonNull(check, "check");
        Objects.requireNonNull(node, "node");
        if (disposed) {
            return this;
        }
        Target target = targets.get(node);
        if (target == null) {
            target = new Target(node);
            targets.put(node, target);
            order.add(target);
            hints().watch(node);
        }
        firstNodes.putIfAbsent(check, node);
        target.add(check, place);
        return this;
    }

    // ==================== Focus ====================

    /**
     * Moves the focus to the node of the first check of a group that holds it
     * up with an error or a failure. Checks that are not shown here are
     * skipped.
     *
     * @param validator the group
     * @return {@code true} if a node was asked to take the focus
     * @throws NullPointerException if {@code validator} is {@code null}
     */
    public boolean focusFirstBlocking(RXValidator validator) {
        Objects.requireNonNull(validator, "validator");
        if (disposed) {
            return false;
        }
        for (RXCheck check : validator.getChecks()) {
            RXValidationStatus status = check.getStatus();
            Node node = firstNodes.get(check);
            if (node != null && (status == RXValidationStatus.INVALID || status == RXValidationStatus.FAILED)) {
                node.requestFocus();
                return true;
            }
        }
        return false;
    }

    // ==================== Disposal ====================

    /**
     * Stops observing the checks and the nodes and takes back what was
     * shown: the marks and the messages go, each label gets its own text back
     * and each node its accessible help as it was. Calls after this have no
     * effect.
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        stopPause();
        List<Target> all = List.copyOf(order);
        if (hints != null) {
            hints.dispose();
        }
        icons.dispose();
        targets.clear();
        order.clear();
        firstNodes.clear();
        validIconNodes.clear();
        for (Target target : all) {
            target.dispose();
        }
    }

    // ==================== Rendering ====================

    private void renderAll() {
        for (Target target : List.copyOf(order)) {
            target.render();
        }
        if (hints != null) {
            hints.update();
        }
    }

    // ==================== Hint Card ====================

    private ValidationHintSupport hints() {
        if (hints == null) {
            hints = new ValidationHintSupport(new ValidationHintSupport.Source() {
                @Override
                public Node fieldAt(Node node) {
                    return targetNodeAt(node);
                }

                @Override
                public List<ValidationMessages.Line> linesOf(Node field) {
                    Target target = targets.get(field);
                    return target == null || !hintCardVisible ? List.of() : target.cardLines();
                }

                @Override
                public void focusLeft(Node field) {
                    Target target = targets.get(field);
                    if (target != null) {
                        target.focusLeft();
                    }
                }

                @Override
                public void shownChanged(Node field) {
                    icons.setQuietField(field);
                }

                @Override
                public Rectangle2D iconBoundsOf(Node field, ValidationHintLayer layer) {
                    return icons.boundsOf(field, layer);
                }

                @Override
                public void hostMissing() {
                    warnHostMissing();
                }
            });
            hints.setPlacement(hintCardPlacement);
            configureTrigger();
        }
        return hints;
    }

    private void configureTrigger() {
        if (hints != null) {
            hints.configureTrigger(hintCardVisible ? hintCardTrigger : HintCardTrigger.FOCUS, hintCardShowDelay);
        }
    }

    // The node of the nearest target at or above a node.
    private Node targetNodeAt(Node node) {
        for (Node candidate = node; candidate != null; candidate = candidate.getParent()) {
            if (targets.containsKey(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    // ==================== Revealing After A Pause ====================

    // The inputs of a target's check changed. While the target holds the
    // focus of its scene, that is the user editing it.
    private void edited(Target target) {
        if (disposed || target.revealed() || revealDelay.isIndefinite() || !target.holdsFocus()) {
            return;
        }
        if (revealDelay.lessThanOrEqualTo(Duration.ZERO)) {
            stopPause();
            target.revealAfterPause();
            return;
        }
        if (revealPause == null) {
            revealPause = new PauseTransition();
            revealPause.setOnFinished(event -> pauseEnded());
        }
        pausedTarget = target;
        revealPause.setDuration(revealDelay);
        revealPause.playFromStart();
    }

    private void pauseEnded() {
        Target target = pausedTarget;
        pausedTarget = null;
        if (target != null) {
            target.revealAfterPause();
        }
    }

    private void stopPause() {
        pausedTarget = null;
        if (revealPause != null) {
            revealPause.stop();
        }
    }

    private void warnHostMissing() {
        if (!hostWarned) {
            hostWarned = true;
            LOGGER.warning(ValidationFeedbackAccess.missingPaneMessage("RXValidationFeedback", "field")
                    + " No hint card or icon is shown, and JavaFX controls outside every container of"
                    + " this library get no validation frame either. A form in a popup needs a"
                    + " pane around the popup's content. This is logged once for this form.");
        }
    }

    private static RXValidationMessage first(List<RXValidationMessage> messages, boolean error) {
        for (RXValidationMessage message : messages) {
            if (message.isError() == error) {
                return message;
            }
        }
        return null;
    }

    private static boolean hasWarning(List<RXValidationMessage> messages) {
        return first(messages, false) != null;
    }

    /** What a check's last result marks its node with. */
    private enum Mark {
        NONE, VALID, WARNING, INVALID
    }

    private static Mark markOf(RXValidationStatus status, List<RXValidationMessage> messages) {
        return switch (status) {
            case INVALID, FAILED -> Mark.INVALID;
            case VALID -> hasWarning(messages) ? Mark.WARNING : Mark.VALID;
            default -> Mark.NONE;
        };
    }

    /**
     * Where the application wants the messages of a node instead of the hint card: one of
     * the three.
     */
    private record Place(Label label, Consumer<List<RXValidationMessage>> renderer, RXFormItem item) {
    }

    /**
     * One node and the checks shown on it.
     */
    private final class Target {

        private final Node node;
        private final List<RXCheck> checks = new ArrayList<>();
        // The mark of each check's last result that was not PENDING, or NONE
        // when that result came before the check was revealed.
        private final Map<RXCheck, Mark> settled = new IdentityHashMap<>();
        private final InvalidationListener checkListener = observable -> render();
        private final RXCheck.EditListener editListener = new RXCheck.EditListener() {
            @Override
            public void inputsChanged() {
                focusedAtReset = false;
                edited(Target.this);
            }

            @Override
            public void reset() {
                focusedAtReset = holdsFocus();
                if (pausedTarget == Target.this) {
                    stopPause();
                }
            }
        };
        // The node held the focus when its checks were reset, and its inputs
        // have not changed since.
        private boolean focusedAtReset;
        private final String helpBefore;
        // Null for the hint card and the icon.
        private Place place;
        // What the label showed when it was attached, before anything was
        // written into it: shown while the node has no messages, and given back
        // when the place changes. The label's text is never read again, so a
        // message can never become it.
        private String labelText;
        // The list the renderer was last given, or null when it has not been
        // given this place's list yet. A check notifies its status and its
        // visible messages one after the other; the renderer hears of a list once.
        private List<RXValidationMessage> rendered;
        // What the last render found, for the hint card and the icon.
        private List<RXValidationMessage> visible = List.of();
        private ValidationIconSupport.Kind iconKind;
        private boolean waitingShown;
        private boolean rendering;
        private boolean dirty;
        private boolean gone;

        private Target(Node node) {
            this.node = node;
            helpBefore = node.getAccessibleHelp();
        }

        private void add(RXCheck check, Place newPlace) {
            // The same item again keeps the node's turn among the nodes that share it.
            if (newPlace != null && (newPlace.item() == null || !newPlace.equals(place))) {
                clearText();
                place = newPlace;
                labelText = newPlace.label() == null ? null : newPlace.label().getText();
                rendered = null;
            }
            if (!checks.contains(check)) {
                checks.add(check);
                check.statusProperty().addListener(checkListener);
                check.visibleMessagesProperty().addListener(checkListener);
                check.revealedProperty().addListener(checkListener);
                check.addEditListener(editListener);
            }
            render();
        }

        private void reveal() {
            for (RXCheck check : List.copyOf(checks)) {
                check.setRevealed(true);
            }
        }

        // The first time the focus leaves a node that held it at a reset,
        // before anything changed, is the application clearing the form and
        // moving the focus to its first field, not the user leaving a field.
        private void focusLeft() {
            if (focusedAtReset) {
                focusedAtReset = false;
                return;
            }
            reveal();
        }

        private boolean holdsFocus() {
            Scene scene = node.getScene();
            Node owner = scene == null ? null : scene.getFocusOwner();
            return owner != null && targetNodeAt(owner) == node;
        }

        private boolean revealed() {
            for (RXCheck check : checks) {
                if (!check.isRevealed()) {
                    return false;
                }
            }
            return true;
        }

        // When the typing pauses, the checks are revealed only when they have
        // something to say, or are still waiting for their asynchronous rule.
        // A window that was closed, or a page that was left, is not the user
        // waiting for what the field says.
        private void revealAfterPause() {
            Scene scene = node.getScene();
            Window window = scene == null ? null : scene.getWindow();
            if (window == null || !window.isShowing()) {
                return;
            }
            for (RXCheck check : checks) {
                RXValidationStatus status = check.getStatus();
                if (status == RXValidationStatus.INVALID || status == RXValidationStatus.FAILED
                        || status == RXValidationStatus.PENDING || !check.getMessages().isEmpty()) {
                    reveal();
                    return;
                }
            }
        }

        private void render() {
            if (rendering) {
                dirty = true;
                return;
            }
            rendering = true;
            try {
                do {
                    dirty = false;
                    renderOnce();
                } while (dirty && !gone);
            } finally {
                rendering = false;
            }
            // The icon first: the card keeps clear of it.
            if (!gone) {
                icons.update(node, iconVisible ? iconKind : null, cardLines());
            }
            if (!gone && hints != null) {
                hints.fieldChanged(node);
            }
        }

        private void renderOnce() {
            if (gone) {
                return;
            }
            List<RXValidationMessage> visible = new ArrayList<>();
            boolean waiting = false;
            boolean invalid = false;
            boolean warning = false;
            // What the revealed checks that do not wait say now. A waiting
            // check's last result is about a value that has changed since.
            boolean failingNow = false;
            boolean warningNow = false;
            boolean allPass = true;
            boolean anyValid = false;
            for (RXCheck check : checks) {
                RXValidationStatus status = check.getStatus();
                visible.addAll(check.getVisibleMessages());
                boolean revealed = check.isRevealed();
                Mark mark;
                if (status == RXValidationStatus.PENDING) {
                    mark = settled.getOrDefault(check, Mark.NONE);
                } else {
                    mark = markOf(status, check.getMessages());
                    // A result from before the check was revealed was never
                    // seen, so a wait after the reveal does not keep it.
                    settled.put(check, revealed ? mark : Mark.NONE);
                }
                if (revealed) {
                    invalid |= mark == Mark.INVALID;
                    warning |= mark == Mark.WARNING;
                    if (status == RXValidationStatus.PENDING) {
                        waiting = true;
                    } else {
                        failingNow |= mark == Mark.INVALID;
                        warningNow |= mark == Mark.WARNING;
                    }
                }
                if (status == RXValidationStatus.VALID && revealed) {
                    anyValid = true;
                } else if (status != RXValidationStatus.NOT_APPLICABLE) {
                    allPass = false;
                }
            }
            boolean warningShown = warning && !invalid;
            boolean validShown = allPass && anyValid && !invalid && !warning;
            mark(node, invalid, warningShown, waiting, validShown);
            this.visible = List.copyOf(visible);
            iconKind = null;
            if (place == null) {
                if (failingNow) {
                    iconKind = ValidationIconSupport.Kind.ERROR;
                } else if (waiting) {
                    iconKind = ValidationIconSupport.Kind.PENDING;
                } else if (warningNow) {
                    iconKind = ValidationIconSupport.Kind.WARNING;
                } else if (validShown && validIconNodes.contains(node)) {
                    iconKind = ValidationIconSupport.Kind.VALID;
                }
            }
            waitingShown = waiting && pendingText != null;

            if (!node.accessibleHelpProperty().isBound()) {
                RXValidationMessage error = first(visible, true);
                RXValidationMessage first = error != null ? error : first(visible, false);
                node.setAccessibleHelp(first == null ? helpBefore : first.text());
            }

            if (place == null) {
                return;
            }
            Label label = place.label();
            if (label != null) {
                List<String> lines = new ArrayList<>();
                for (RXValidationMessage message : visible) {
                    lines.add(message.text());
                }
                if (waitingShown) {
                    lines.add(pendingText);
                }
                // The label's own text is no message: a check that waits keeps the
                // node's last mark, and one that could not be checked may have no
                // message, but neither makes the help line an error.
                boolean ownText = lines.isEmpty();
                mark(label, invalid && !ownText, warningShown && !ownText, waiting, validShown);
                label.setText(ownText ? labelText : String.join("\n", lines));
            } else if (place.item() != null) {
                FormItemAccess.show(place.item(), this, lines());
            } else if (!this.visible.equals(rendered)) {
                // Written first: a renderer that changes an input renders again
                // from within, and is compared with the newer list.
                rendered = this.visible;
                place.renderer().accept(rendered);
            }
        }

        // A node with a place of its own for the text shows its messages there, not in
        // the card or an icon's tooltip.
        private List<ValidationMessages.Line> cardLines() {
            return place == null ? lines() : List.of();
        }

        private List<ValidationMessages.Line> lines() {
            List<ValidationMessages.Line> lines = new ArrayList<>();
            for (RXValidationMessage message : visible) {
                lines.add(ValidationMessages.Line.of(message));
            }
            if (waitingShown) {
                lines.add(new ValidationMessages.Line(pendingText, ValidationMessages.Kind.PENDING));
            }
            return lines;
        }

        private void mark(Node marked, boolean invalid, boolean warning, boolean pending, boolean valid) {
            marked.pseudoClassStateChanged(INVALID, invalid);
            marked.pseudoClassStateChanged(WARNING, warning);
            marked.pseudoClassStateChanged(VALIDATING, pending);
            marked.pseudoClassStateChanged(VALID, valid);
        }

        // Takes back the messages the current place shows, before the place
        // changes: a label gets its own text back.
        private void clearText() {
            if (place == null) {
                return;
            }
            if (place.label() != null) {
                mark(place.label(), false, false, false, false);
                place.label().setText(labelText);
            } else if (place.item() != null) {
                FormItemAccess.show(place.item(), this, null);
            } else {
                place.renderer().accept(List.of());
            }
        }

        private void dispose() {
            gone = true;
            for (RXCheck check : checks) {
                check.statusProperty().removeListener(checkListener);
                check.visibleMessagesProperty().removeListener(checkListener);
                check.revealedProperty().removeListener(checkListener);
                check.removeEditListener(editListener);
            }
            mark(node, false, false, false, false);
            if (!node.accessibleHelpProperty().isBound()) {
                node.setAccessibleHelp(helpBefore);
            }
            clearText();
        }
    }
}
