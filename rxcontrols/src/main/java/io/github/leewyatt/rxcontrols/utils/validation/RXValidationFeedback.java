package io.github.leewyatt.rxcontrols.utils.validation;

import io.github.leewyatt.rxcontrols.RXMaterialPasswordField;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import javafx.beans.InvalidationListener;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.StringProperty;
import javafx.beans.value.ChangeListener;
import javafx.css.PseudoClass;
import javafx.scene.Node;
import javafx.scene.control.Label;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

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
 *   <li>{@code :rx-validating} while a check waits for its asynchronous rule.
 *       Meanwhile the node keeps the marks of the check's last result, so a
 *       border does not go away and come back while the user types;</li>
 *   <li>{@code :rx-valid} while every check of the node is revealed and
 *       passes. The theme draws nothing for it.</li>
 * </ul>
 * <p>The theme of this library draws the first two on its own input controls,
 * and on JavaFX input controls ({@code TextField}, {@code ComboBox},
 * {@code CheckBox} and others) that are inside a container of this library,
 * such as {@code RXOverlayPane}. A node the theme does not know gets the
 * pseudo-classes but no look of its own; give it a rule in the application's
 * style sheet. A {@code RXMaterialTextField} or {@code RXMaterialPasswordField}
 * also gets its {@code invalid} property set, unless the application bound it.
 * While messages are shown, the first error, or else the first warning, is
 * the node's accessible help.</p>
 *
 * <p><b>Text.</b> Where the messages are written is chosen per form with
 * {@link #displays(Display...)}, or per node by passing a label or a renderer
 * to {@code show}. A node shows the messages of all its checks together, in
 * the order the checks were added to it, so one check never wipes out what
 * another reported.</p>
 *
 * <p><b>Showing.</b> A check is {@linkplain RXCheck#revealedProperty()
 * revealed} when one of its nodes loses the focus, so an error appears after
 * the user has left a field, not while they type its first character.
 * {@link RXValidator#validate()} reveals every check; a node that never takes
 * the focus shows its messages from then on.</p>
 *
 * <p>The feedback observes its checks and nodes with strong listeners; call
 * {@link #dispose()} when the form goes away.</p>
 */
public final class RXValidationFeedback {

    /**
     * Where a form writes the messages of a node that was shown without a
     * label or a renderer of its own.
     */
    public enum Display {

        /**
         * In the node's own place for an error: the {@code errorText} of a
         * {@code RXMaterialTextField} or {@code RXMaterialPasswordField}. Other
         * nodes have no such place. Such a field shows its first error itself
         * and no hint card for it; what it cannot show, a warning or the
         * pending text, still goes to the card.
         */
        FIELD_TEXT,

        /**
         * In one card per form that follows the keyboard focus: below the
         * focused field, or above it when there is no room below. It needs a
         * {@code RXOverlayPane} above the field; without one no card is shown
         * and a warning is logged once.
         */
        HINT_CARD
    }

    // ==================== Constants ====================

    private static final PseudoClass INVALID = PseudoClass.getPseudoClass("rx-invalid");
    private static final PseudoClass WARNING = PseudoClass.getPseudoClass("rx-warning");
    private static final PseudoClass VALIDATING = PseudoClass.getPseudoClass("rx-validating");
    private static final PseudoClass VALID = PseudoClass.getPseudoClass("rx-valid");

    // ==================== Internal State ====================

    private final Map<Node, Target> targets = new IdentityHashMap<>();
    private final List<Target> order = new ArrayList<>();
    private final Map<RXCheck, Node> firstNodes = new IdentityHashMap<>();
    private final Set<Display> displays = EnumSet.allOf(Display.class);
    private String pendingText;
    private boolean disposed;

    // ==================== Constructors ====================

    /**
     * Creates the feedback of a form. It writes text with
     * {@link Display#FIELD_TEXT} and {@link Display#HINT_CARD}.
     */
    public RXValidationFeedback() {
    }

    // ==================== Configuration ====================

    /**
     * Chooses where the form writes the messages of the nodes that were shown
     * without a label or a renderer. Also changes the nodes shown already.
     *
     * @param values the places; none leaves only the marks
     * @return this feedback
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValidationFeedback displays(Display... values) {
        Objects.requireNonNull(values, "values");
        Set<Display> chosen = EnumSet.noneOf(Display.class);
        for (Display value : values) {
            chosen.add(Objects.requireNonNull(value, "value"));
        }
        displays.clear();
        displays.addAll(chosen);
        renderAll();
        return this;
    }

    /**
     * Sets the text shown while a check waits for its asynchronous rule, such
     * as "Checking…", in the hint card and in message labels. The library has
     * no text of its own; without one nothing is written while waiting, and
     * only the {@code :rx-validating} mark tells.
     *
     * @param text the text, or {@code null} for none
     * @return this feedback
     */
    public RXValidationFeedback pendingText(String text) {
        pendingText = text == null || text.isEmpty() ? null : text;
        renderAll();
        return this;
    }

    // ==================== Showing ====================

    /**
     * Shows a check on a node in the places the form chose with
     * {@link #displays(Display...)}.
     *
     * @param check the check
     * @param node  the node the check belongs to; it is marked, it reveals the
     *              check when it loses the focus, and it takes the focus when
     *              the check holds the form up
     * @return this feedback
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValidationFeedback show(RXCheck check, Node node) {
        return attach(check, node, null, null);
    }

    /**
     * Shows a check on a node and writes the messages of the node into a
     * label, one per line. The label gets the same marks as the node; the
     * form's {@link #displays(Display...)} no longer apply to the node.
     *
     * @param check   the check
     * @param node    the node the check belongs to
     * @param message the label for the text
     * @return this feedback
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValidationFeedback show(RXCheck check, Node node, Label message) {
        return attach(check, node, Objects.requireNonNull(message, "message"), null);
    }

    /**
     * Shows a check on a node and leaves the text to the application: the
     * renderer receives the visible messages of every check of the node
     * whenever they change, and an empty list when the feedback is disposed.
     * The form's {@link #displays(Display...)} no longer apply to the node;
     * the marks still do.
     *
     * @param check    the check
     * @param node     the node the check belongs to
     * @param renderer receives the messages
     * @return this feedback
     * @throws NullPointerException if an argument is {@code null}
     */
    public RXValidationFeedback show(RXCheck check, Node node, Consumer<List<RXValidationMessage>> renderer) {
        return attach(check, node, null, Objects.requireNonNull(renderer, "renderer"));
    }

    private RXValidationFeedback attach(RXCheck check, Node node, Label label,
            Consumer<List<RXValidationMessage>> renderer) {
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
        }
        firstNodes.putIfAbsent(check, node);
        target.add(check, label, renderer);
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
     * shown: the marks, the texts, and the accessible help and the material
     * fields' {@code invalid} and {@code errorText} as they were. Calls after
     * this have no effect.
     */
    public void dispose() {
        if (disposed) {
            return;
        }
        disposed = true;
        List<Target> all = List.copyOf(order);
        targets.clear();
        order.clear();
        firstNodes.clear();
        for (Target target : all) {
            target.dispose();
        }
    }

    // ==================== Rendering ====================

    private void renderAll() {
        for (Target target : List.copyOf(order)) {
            target.render();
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
     * One node and the checks shown on it.
     */
    private final class Target {

        private final Node node;
        private final List<RXCheck> checks = new ArrayList<>();
        // The mark of each check's last result that was not PENDING.
        private final Map<RXCheck, Mark> settled = new IdentityHashMap<>();
        private final InvalidationListener checkListener = observable -> render();
        private final ChangeListener<Boolean> focusListener = (observable, was, now) -> {
            if (!now) {
                reveal();
            }
        };
        private final String helpBefore;
        private final String errorTextBefore;
        private final boolean invalidBefore;
        private Label label;
        private Consumer<List<RXValidationMessage>> renderer;
        private boolean rendering;
        private boolean dirty;
        private boolean gone;

        private Target(Node node) {
            this.node = node;
            helpBefore = node.getAccessibleHelp();
            StringProperty errorText = errorTextOf(node);
            errorTextBefore = errorText == null ? null : errorText.get();
            BooleanProperty invalid = invalidOf(node);
            invalidBefore = invalid != null && invalid.get();
            node.focusedProperty().addListener(focusListener);
        }

        private void add(RXCheck check, Label newLabel, Consumer<List<RXValidationMessage>> newRenderer) {
            if (newLabel != null || newRenderer != null) {
                clearText();
                label = newLabel;
                renderer = newRenderer;
            }
            if (!checks.contains(check)) {
                checks.add(check);
                check.statusProperty().addListener(checkListener);
                check.visibleMessagesProperty().addListener(checkListener);
                check.revealedProperty().addListener(checkListener);
            }
            render();
        }

        private void reveal() {
            for (RXCheck check : List.copyOf(checks)) {
                check.setRevealed(true);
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
        }

        private void renderOnce() {
            if (gone) {
                return;
            }
            List<RXValidationMessage> visible = new ArrayList<>();
            boolean pending = false;
            boolean invalid = false;
            boolean warning = false;
            boolean allPass = true;
            boolean anyValid = false;
            for (RXCheck check : checks) {
                RXValidationStatus status = check.getStatus();
                visible.addAll(check.getVisibleMessages());
                Mark mark;
                if (status == RXValidationStatus.PENDING) {
                    pending = true;
                    mark = settled.getOrDefault(check, Mark.NONE);
                } else {
                    mark = markOf(status, check.getMessages());
                    settled.put(check, mark);
                }
                boolean revealed = check.isRevealed();
                if (revealed) {
                    invalid |= mark == Mark.INVALID;
                    warning |= mark == Mark.WARNING;
                }
                if (status == RXValidationStatus.VALID && revealed) {
                    anyValid = true;
                } else if (status != RXValidationStatus.NOT_APPLICABLE) {
                    allPass = false;
                }
            }
            boolean warningShown = warning && !invalid;
            boolean validShown = allPass && anyValid && !invalid && !warning && !pending;
            mark(node, invalid, warningShown, pending, validShown);

            BooleanProperty invalidProperty = invalidOf(node);
            if (invalidProperty != null && !invalidProperty.isBound()) {
                invalidProperty.set(invalid);
            }
            if (!node.accessibleHelpProperty().isBound()) {
                RXValidationMessage error = first(visible, true);
                RXValidationMessage first = error != null ? error : first(visible, false);
                node.setAccessibleHelp(first == null ? helpBefore : first.text());
            }

            if (label != null) {
                mark(label, invalid, warningShown, pending, validShown);
                List<String> lines = new ArrayList<>();
                for (RXValidationMessage message : visible) {
                    lines.add(message.text());
                }
                if (pending && pendingText != null) {
                    lines.add(pendingText);
                }
                label.setText(String.join("\n", lines));
            } else if (renderer != null) {
                renderer.accept(List.copyOf(visible));
            } else {
                StringProperty errorText = errorTextOf(node);
                if (errorText != null && !errorText.isBound()) {
                    RXValidationMessage error = displays.contains(Display.FIELD_TEXT) ? first(visible, true) : null;
                    errorText.set(error == null ? errorTextBefore : error.text());
                }
            }
        }

        private void mark(Node marked, boolean invalid, boolean warning, boolean pending, boolean valid) {
            marked.pseudoClassStateChanged(INVALID, invalid);
            marked.pseudoClassStateChanged(WARNING, warning);
            marked.pseudoClassStateChanged(VALIDATING, pending);
            marked.pseudoClassStateChanged(VALID, valid);
        }

        // Takes back the text the current place shows, before the place changes.
        private void clearText() {
            if (label != null) {
                mark(label, false, false, false, false);
                label.setText("");
            } else if (renderer != null) {
                renderer.accept(List.of());
            } else {
                StringProperty errorText = errorTextOf(node);
                if (errorText != null && !errorText.isBound()) {
                    errorText.set(errorTextBefore);
                }
            }
        }

        private void dispose() {
            gone = true;
            node.focusedProperty().removeListener(focusListener);
            for (RXCheck check : checks) {
                check.statusProperty().removeListener(checkListener);
                check.visibleMessagesProperty().removeListener(checkListener);
                check.revealedProperty().removeListener(checkListener);
            }
            mark(node, false, false, false, false);
            BooleanProperty invalidProperty = invalidOf(node);
            if (invalidProperty != null && !invalidProperty.isBound()) {
                invalidProperty.set(invalidBefore);
            }
            if (!node.accessibleHelpProperty().isBound()) {
                node.setAccessibleHelp(helpBefore);
            }
            clearText();
        }
    }

    // ==================== Material Fields ====================

    private static StringProperty errorTextOf(Node node) {
        if (node instanceof RXMaterialTextField field) {
            return field.errorTextProperty();
        }
        if (node instanceof RXMaterialPasswordField field) {
            return field.errorTextProperty();
        }
        return null;
    }

    private static BooleanProperty invalidOf(Node node) {
        if (node instanceof RXMaterialTextField field) {
            return field.invalidProperty();
        }
        if (node instanceof RXMaterialPasswordField field) {
            return field.invalidProperty();
        }
        return null;
    }
}
