package io.github.leewyatt.rxcontrols.layout;

import io.github.leewyatt.rxcontrols.RXCascader;
import io.github.leewyatt.rxcontrols.RXColorPicker;
import io.github.leewyatt.rxcontrols.RXNumberSpinner;
import io.github.leewyatt.rxcontrols.RXPickerBase;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.internal.FormItemAccess;
import io.github.leewyatt.rxcontrols.internal.PixelGrid;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.ValidationMessages;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import javafx.beans.DefaultProperty;
import javafx.beans.InvalidationListener;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.HPos;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.text.TextAlignment;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One entry of a form: a label, an input, and what is said about the input
 * under it, a help text and the messages of its validation. The input is any
 * node, and it stays the application's: the item only places it.
 *
 * <pre>{@code
 * RXFormItem name = new RXFormItem("Name", new TextField());
 * name.setRequired(true);
 * name.setHelpText("As it appears on the invoice");
 * }</pre>
 *
 * <p>An {@link RXFormPane} places the labels of its items beside or above the
 * inputs and lines them up. Anywhere else an item places its label above its
 * input. Several inputs share one label when the content is a layout with all
 * of them, such as an {@code HBox} with two date fields.</p>
 *
 * <p>The label belongs to the input: a click on it moves the keyboard focus
 * there, and a screen reader reads it as the name of the input. With a layout
 * as the content, that is the first input in it that is visible; where two
 * inputs take turns, change {@code managed} along with {@code visible}. An
 * input that names itself, such as a text field with a floating label, needs
 * no label here.</p>
 *
 * <p>An input fills the width there is for inputs up to its maximum width, as
 * a text field does. A combo box, a choice box, a spinner or a picker, whose
 * maximum width is otherwise its preferred one, fills it too unless the
 * application gives it a maximum width. A check box, a button or a rating
 * keeps its width. Set sizes on the input: a form pane does not look at the
 * minimum, preferred and maximum size of the item itself.</p>
 *
 * <p>Validation writes its messages here with
 * {@link io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback#show(
 * io.github.leewyatt.rxcontrols.utils.validation.RXCheck, Node, RXFormItem)
 * RXValidationFeedback.show(check, input, item)}.</p>
 */
@DefaultProperty("content")
public class RXFormItem extends Region {

    static {
        FormItemAccess.install(RXFormItem::showValidation);
    }

    /**
     * Where an item puts its parts, as its form pane decides it for the row.
     *
     * @param labelColumn  the width of the label column, or 0 without one
     * @param labelGap     the gap between the label column and the content
     * @param onTop        whether the label is above the content
     * @param halignment   where a label beside the content sits in its column
     * @param head         the height of what comes above the contents of the row
     * @param line         the first line of the row, below the head
     */
    record Placement(double labelColumn, double labelGap, boolean onTop, HPos halignment,
                     double head, double line) {
    }

    /**
     * What an item takes at one width.
     *
     * @param contentWidth   the width of the content
     * @param contentHeight  the height of the content
     * @param contentLine    the first line of the content, from its top
     * @param head           the height of the top inset and a label above the content
     * @param ascent         the height above the first line, the head left out
     * @param descent        the height below the first line, the messages left out
     * @param messagesHeight the height of the messages, or 0
     */
    record Metrics(double contentWidth, double contentHeight, double contentLine, double head,
                   double ascent, double descent, double messagesHeight) {
    }

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-form-item";

    // Between the label and the required mark, in font sizes.
    private static final double MARK_GAP = 1.0 / 3.0;

    // The middle of a line of text is about this far above its baseline, in font sizes.
    private static final double TEXT_MIDDLE = 0.35;

    // A content up to this tall, in font sizes, is one line; its label goes to its
    // middle. The baseline of a taller one is its first line only within this reach:
    // the text in the middle of a drop zone is not.
    private static final double ONE_LINE_HEIGHT = 3.25;

    // The label's children come before the content, what is said about it after it.
    private static final int CONTENT_INDEX = 2;

    // ==================== Children ====================

    private final Label formLabel = new Label();
    private final Region requiredMark = new Region();
    private final Label helpLabel = new Label();
    private final ValidationMessages validationMessages = new ValidationMessages();

    // ==================== Internal State ====================

    // The node this item put into its child list.
    private Node currentContent;
    private boolean updatingContent;
    private Placement placement;

    // ==================== Constructors ====================

    /**
     * Creates an item without a label or a content.
     */
    public RXFormItem() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        formLabel.getStyleClass().add("form-label");
        formLabel.setWrapText(true);
        formLabel.addEventHandler(MouseEvent.MOUSE_CLICKED, this::labelClicked);
        requiredMark.getStyleClass().add("required-mark");
        requiredMark.setMouseTransparent(true);
        RXSizing.lockToPrefSize(requiredMark);
        helpLabel.getStyleClass().add("help-label");
        helpLabel.setWrapText(true);
        getChildren().addAll(formLabel, requiredMark, helpLabel, validationMessages);
        // At once when another item takes the content over: a label that lets go of an input
        // only later takes the name of the new label off it.
        getChildren().addListener((Observable observable) -> updateLabelTarget());
        messages.addListener((InvalidationListener) observable -> updateMessages());
        updateLabel();
        updateHelp();
        updateMessages();
    }

    /**
     * Creates an item with a label and a content.
     *
     * @param label   the text of the label, or {@code null} for none
     * @param content the input, or a layout with several, or {@code null}
     */
    public RXFormItem(String label, Node content) {
        this();
        setLabel(label);
        setContent(content);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Label ====================

    private final StringProperty label = new SimpleStringProperty(this, "label") {
        @Override
        protected void invalidated() {
            updateLabel();
        }
    };

    /**
     * The text of the label. Without one, {@code null} or empty, the content
     * still lines up with the inputs of a form that has its labels beside
     * them, which is where the buttons of a form or a check box with a text of
     * its own go. A node added to the form itself takes the whole row instead.
     *
     * @return the label property
     */
    public final StringProperty labelProperty() {
        return label;
    }

    /**
     * Returns the text of the label.
     *
     * @return the text, or {@code null}
     */
    public final String getLabel() {
        return label.get();
    }

    /**
     * Sets the text of the label.
     *
     * @param value the text, or {@code null} for none
     */
    public final void setLabel(String value) {
        label.set(value);
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content = new SimpleObjectProperty<>(this, "content") {
        @Override
        protected void invalidated() {
            updateContent();
        }
    };

    /**
     * The input, or a layout with several of them. A node that another parent
     * has taken is no longer placed by this item, though the property still
     * names it.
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
     * @param value the content, or {@code null} for none
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Required ====================

    private final BooleanProperty required = new SimpleBooleanProperty(this, "required") {
        @Override
        protected void invalidated() {
            updateLabel();
        }
    };

    /**
     * Whether the label carries the mark of an input that has to be filled in.
     * It is a mark only and checks nothing: the rule belongs to the
     * validation. Off by default. Without a label there is no mark.
     *
     * @return the required property
     */
    public final BooleanProperty requiredProperty() {
        return required;
    }

    /**
     * Returns whether the label carries the required mark.
     *
     * @return {@code true} if it does
     */
    public final boolean isRequired() {
        return required.get();
    }

    /**
     * Sets whether the label carries the required mark.
     *
     * @param value whether it does
     */
    public final void setRequired(boolean value) {
        required.set(value);
    }

    // ==================== Help Text ====================

    private final StringProperty helpText = new SimpleStringProperty(this, "helpText") {
        @Override
        protected void invalidated() {
            updateHelp();
        }
    };

    /**
     * A text under the content that says what to enter. It stays while
     * messages are shown, which come below it. {@code null} or empty shows
     * none and takes no room.
     *
     * @return the help text property
     */
    public final StringProperty helpTextProperty() {
        return helpText;
    }

    /**
     * Returns the help text.
     *
     * @return the text, or {@code null}
     */
    public final String getHelpText() {
        return helpText.get();
    }

    /**
     * Sets the help text.
     *
     * @param value the text, or {@code null} for none
     */
    public final void setHelpText(String value) {
        helpText.set(value);
    }

    // ==================== Messages ====================

    // What the inputs of the content have to say, in the order they were shown here.
    private final Map<Object, List<ValidationMessages.Line>> validationLines = new LinkedHashMap<>();

    private final ObservableList<RXValidationMessage> messages = FXCollections.observableArrayList();

    /**
     * Returns the messages the application itself shows under the content, for
     * a form without an
     * {@link io.github.leewyatt.rxcontrols.utils.validation.RXValidator
     * RXValidator}. What a validation shows here is not in this list and comes
     * before it.
     *
     * @return the live list of messages
     */
    public final ObservableList<RXValidationMessage> getMessages() {
        return messages;
    }

    private void showValidation(Object source, List<ValidationMessages.Line> lines) {
        if (lines == null) {
            validationLines.remove(source);
        } else {
            validationLines.put(source, lines);
        }
        updateMessages();
    }

    // A check of two inputs, such as the order of two dates, reports the same on both.
    private void updateMessages() {
        Set<ValidationMessages.Line> lines = new LinkedHashSet<>();
        validationLines.values().forEach(lines::addAll);
        for (RXValidationMessage message : messages) {
            lines.add(ValidationMessages.Line.of(message));
        }
        validationMessages.show(List.copyOf(lines));
        show(validationMessages, !lines.isEmpty());
    }

    // ==================== Parts ====================

    private void updateLabel() {
        String text = getLabel();
        boolean present = text != null && !text.isEmpty();
        formLabel.setText(text);
        show(formLabel, present);
        show(requiredMark, present && isRequired());
        updateLabelTarget();
    }

    private void updateHelp() {
        String text = getHelpText();
        helpLabel.setText(text);
        show(helpLabel, text != null && !text.isEmpty());
    }

    private static void show(Node part, boolean value) {
        part.setVisible(value);
        part.setManaged(value);
    }

    // A listener may set the content again while the child list is changing. That call
    // returns at once, and the loop applies the newest value when the change it
    // interrupted is complete.
    private void updateContent() {
        if (updatingContent) {
            return;
        }
        updatingContent = true;
        try {
            for (Node next = getContent(); currentContent != next; next = getContent()) {
                Node previous = currentContent;
                currentContent = next;
                if (previous != null) {
                    getChildren().remove(previous);
                }
                if (next != null) {
                    getChildren().add(CONTENT_INDEX, next);
                }
                requestLayout();
            }
        } finally {
            updatingContent = false;
        }
    }

    // A node another parent has taken since, or that the child list rejected, is not
    // this item's to measure or place.
    private Node managedContent() {
        Node node = currentContent;
        return node == null || node.getParent() != this || !node.isManaged() ? null : node;
    }

    // ==================== Label Target ====================

    private void labelClicked(MouseEvent event) {
        // An input that was hidden or shown since may not have asked for a layout.
        updateLabelTarget();
        Node target = formLabel.getLabelFor();
        if (event.getButton() == MouseButton.PRIMARY && target != null) {
            target.requestFocus();
        }
    }

    private void updateLabelTarget() {
        Node node = formLabel.isManaged() ? managedContent() : null;
        formLabel.setLabelFor(node instanceof Control ? node : firstInput(node));
    }

    // Some controls of this library are no stop for the focus themselves and pass it on
    // to a node inside them, so being a control counts as well; a label beside an input
    // does not. An input that is hidden cannot take the focus.
    private static Node firstInput(Node node) {
        if (node == null || !node.isVisible()) {
            return null;
        }
        if (node.isFocusTraversable() || node instanceof Control && !(node instanceof Label)) {
            return node;
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                Node found = firstInput(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    // ==================== Measuring ====================

    /**
     * Returns whether the item has a label to line up.
     *
     * @return {@code true} if it has one
     */
    boolean hasLabel() {
        return formLabel.isManaged();
    }

    /**
     * Returns the width the label and its mark take on one line.
     *
     * @return the width
     */
    double labelPrefWidth() {
        return PixelGrid.ceilSizeX(this, formLabel.prefWidth(-1.0)) + markSpace();
    }

    /**
     * Returns the width the content prefers, with the item's own insets.
     *
     * @param kept the width kept for the content in any case
     * @return the width
     */
    double contentPrefWidth(double kept) {
        Node node = managedContent();
        return snappedLeftInset() + Math.max(kept, node == null ? 0.0
                : PixelGrid.ceilSizeX(this, Math.max(node.minWidth(-1.0), node.prefWidth(-1.0)))) + snappedRightInset();
    }

    /**
     * Returns the least width of the content, with the item's own insets.
     *
     * @param kept the width kept for the content in any case
     * @return the width
     */
    double contentMinWidth(double kept) {
        Node node = managedContent();
        return snappedLeftInset() + Math.max(kept, node == null ? 0.0 : PixelGrid.ceilSizeX(this, node.minWidth(-1.0)))
                + snappedRightInset();
    }

    /**
     * Measures the item at a width.
     *
     * @param width       the width of the item
     * @param labelColumn the width of the label column, or 0 without one
     * @param labelGap    the gap between the label column and the content
     * @param onTop       whether the label is above the content
     * @return what the item takes
     */
    Metrics measure(double width, double labelColumn, double labelGap, boolean onTop) {
        double inner = width - snappedLeftInset() - snappedRightInset();
        double slot = Math.max(0.0, onTop ? inner : inner - labelColumn - labelGap);
        Node node = managedContent();
        double contentWidth = 0.0;
        double contentHeight = 0.0;
        double contentLine = 0.0;
        if (node != null) {
            contentWidth = contentWidth(node, slot);
            contentHeight = contentHeight(node, contentWidth);
            contentLine = contentLine(node, contentHeight);
        }
        double ascent = contentLine;
        double descent = contentHeight - contentLine + heightOf(helpLabel, slot);
        double head = snappedTopInset();
        if (hasLabel()) {
            double height = heightOf(formLabel, labelWidth(onTop ? inner : labelColumn));
            if (onTop) {
                head += height;
            } else {
                // The padding below the label is its gap to a content under it.
                double line = formLabel.getBaselineOffset();
                ascent = Math.max(ascent, line);
                descent = Math.max(descent, height - line - formLabel.snappedBottomInset());
            }
        }
        return new Metrics(contentWidth, contentHeight, contentLine, head, ascent,
                descent + snappedBottomInset(), heightOf(validationMessages, slot));
    }

    /**
     * Gives the content the size it was measured with and lays it out: the
     * baseline of some inputs is only right after that.
     *
     * @param metrics what the item takes
     * @return whether the first line of the content is where it was measured
     */
    boolean settleContent(Metrics metrics) {
        Node node = managedContent();
        if (node == null) {
            return true;
        }
        if (node.isResizable()) {
            node.resize(metrics.contentWidth(), metrics.contentHeight());
        }
        if (node instanceof Parent parent) {
            parent.layout();
        }
        return contentLine(node, metrics.contentHeight()) == metrics.contentLine();
    }

    private double markSpace() {
        return requiredMark.isManaged()
                ? PixelGrid.ceilSizeX(this, requiredMark.prefWidth(-1.0) + MARK_GAP * fontSize()) : 0.0;
    }

    private double labelWidth(double available) {
        return Math.max(0.0, Math.min(PixelGrid.ceilSizeX(this, formLabel.prefWidth(-1.0)), available - markSpace()));
    }

    private double heightOf(Region part, double width) {
        return part.isManaged() ? PixelGrid.ceilSizeY(this, part.prefHeight(width)) : 0.0;
    }

    private double contentWidth(Node node, double slot) {
        if (!node.isResizable()) {
            return node.getLayoutBounds().getWidth();
        }
        double max = fillsSlot(node) ? Double.MAX_VALUE : PixelGrid.ceilSizeX(this, node.maxWidth(-1.0));
        return RXMath.clamp(slot, PixelGrid.ceilSizeX(this, node.minWidth(-1.0)), max);
    }

    // The computed maximum width of these is their preferred one, which leaves the boxes
    // of a form with ragged ends.
    private static boolean fillsSlot(Node node) {
        boolean box = node instanceof ComboBoxBase<?> || node instanceof ChoiceBox<?> || node instanceof Spinner<?>
                || node instanceof RXPickerBase<?> || node instanceof RXSelectBox<?>
                || node instanceof RXCascader<?> || node instanceof RXColorPicker
                || node instanceof RXNumberSpinner;
        return box && ((Region) node).getMaxWidth() == USE_COMPUTED_SIZE;
    }

    private double contentHeight(Node node, double width) {
        if (!node.isResizable()) {
            return node.getLayoutBounds().getHeight();
        }
        double hint = node.getContentBias() == Orientation.HORIZONTAL ? width : -1.0;
        return PixelGrid.ceilSizeY(this, RXMath.clamp(node.prefHeight(hint), node.minHeight(hint),
                node.maxHeight(hint)));
    }

    // The baseline of the first line of the content. A content without one, such as a
    // slider or a row of inputs, gets a line that puts the middle of the label's text on
    // its own middle, or, when it is tall, where that of a one-line input would be.
    private double contentLine(Node node, double height) {
        double size = fontSize();
        double reach = ONE_LINE_HEIGHT * size;
        double baseline = node.getBaselineOffset();
        if (baseline > 0.0 && baseline < height && baseline <= reach) {
            Node above = rowAboveBaseline(node);
            return above == null ? baseline : top(above) + lineInMiddle(above.getLayoutBounds().getHeight());
        }
        return lineInMiddle(height);
    }

    private double lineInMiddle(double height) {
        double size = fontSize();
        return (height <= ONE_LINE_HEIGHT * size ? height / 2.0 : size) + TEXT_MIDDLE * size;
    }

    // A layout takes its baseline from the first child that has one. Returns the first
    // child with a height if it stands in a row of its own above that one, or null. Before
    // the first layout all children are in one place, and none is above another.
    private static Node rowAboveBaseline(Node node) {
        if (!(node instanceof Pane pane)) {
            return null;
        }
        Node first = null;
        for (Node child : pane.getChildren()) {
            if (!child.isManaged()) {
                continue;
            }
            if (child.getBaselineOffset() != BASELINE_OFFSET_SAME_AS_HEIGHT) {
                return first != null && top(first) + first.getLayoutBounds().getHeight() <= top(child) ? first : null;
            }
            if (first == null && child.getLayoutBounds().getHeight() > 0.0) {
                first = child;
            }
        }
        return null;
    }

    private static double top(Node child) {
        return child.getLayoutY() + child.getLayoutBounds().getMinY();
    }

    private double fontSize() {
        return formLabel.getFont().getSize();
    }

    // ==================== Layout ====================

    /**
     * Takes over where the parts go, as the form pane decided it.
     *
     * @param value the placement
     */
    void place(Placement value) {
        if (!value.equals(placement)) {
            placement = value;
            requestLayout();
        }
    }

    // Outside a form pane the label goes above the content, on lines of its own.
    private Placement placementAt(double width) {
        if (placement != null && getParent() instanceof RXFormPane) {
            return placement;
        }
        Metrics metrics = measure(width, 0.0, 0.0, true);
        return new Placement(0.0, 0.0, true, HPos.LEFT, metrics.head(), metrics.ascent());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height) {
        return contentMinWidth(0.0);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height) {
        double width = contentPrefWidth(0.0);
        if (hasLabel()) {
            width = Math.max(width, snappedLeftInset() + labelPrefWidth() + snappedRightInset());
        }
        if (managedContent() == null && helpLabel.isManaged()) {
            width = Math.max(width, snappedLeftInset() + snapSizeX(helpLabel.prefWidth(-1.0)) + snappedRightInset());
        }
        return width;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width) {
        Metrics metrics = measure(width == -1.0 ? prefWidth(-1.0) : width, 0.0, 0.0, true);
        return PixelGrid.ceilY(this, metrics.head() + metrics.ascent() + metrics.descent()
                + metrics.messagesHeight());
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        updateLabelTarget();
        double width = getWidth();
        Placement place = placementAt(width);
        Metrics metrics = measure(width, place.labelColumn(), place.labelGap(), place.onTop());
        double left = snappedLeftInset();
        double contentX = place.onTop() ? left : left + place.labelColumn() + place.labelGap();
        double line = place.head() + place.line();
        if (hasLabel()) {
            layoutLabel(place, left, width - left - snappedRightInset(), line);
        }
        double slot = Math.max(0.0, width - snappedRightInset() - contentX);
        double y = snapPositionY(line - metrics.contentLine());
        Node node = managedContent();
        if (node != null) {
            if (node.isResizable()) {
                node.resize(metrics.contentWidth(), metrics.contentHeight());
            }
            node.relocate(contentX, y);
        }
        y += metrics.contentHeight();
        for (Region part : List.of(helpLabel, validationMessages)) {
            double height = heightOf(part, slot);
            part.resizeRelocate(contentX, y, slot, height);
            y += height;
        }
    }

    // The mark stands on the side of the label that does not line up with the others.
    private void layoutLabel(Placement place, double left, double inner, double line) {
        double mark = markSpace();
        HPos halignment = place.onTop() ? HPos.LEFT : place.halignment();
        double available = place.onTop() ? inner : place.labelColumn();
        double width = labelWidth(available);
        double height = heightOf(formLabel, width);
        double slack = Math.max(0.0, available - mark - width);
        double x = left;
        if (halignment == HPos.RIGHT) {
            x += slack + mark;
        } else if (halignment == HPos.CENTER) {
            x += snapPositionX(slack / 2.0);
        }
        // Labels above the contents of a row end at the contents, whatever their lines.
        double y = place.onTop() ? place.head() - height : snapPositionY(line - formLabel.getBaselineOffset());
        formLabel.setTextAlignment(switch (halignment) {
            case LEFT -> TextAlignment.LEFT;
            case CENTER -> TextAlignment.CENTER;
            case RIGHT -> TextAlignment.RIGHT;
        });
        formLabel.resizeRelocate(x, y, width, height);
        if (requiredMark.isManaged()) {
            double markWidth = requiredMark.prefWidth(-1.0);
            double markHeight = requiredMark.prefHeight(-1.0);
            double middle = y + formLabel.getBaselineOffset() - TEXT_MIDDLE * fontSize();
            requiredMark.resizeRelocate(halignment == HPos.RIGHT ? x - mark : x + width + mark - markWidth,
                    snapPositionY(middle - markHeight / 2.0), markWidth, markHeight);
        }
    }
}
