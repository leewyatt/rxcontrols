package io.github.leewyatt.rxcontrols.layout;

import io.github.leewyatt.rxcontrols.internal.PixelGrid;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.layout.RXDashboardLayout.Placement;
import javafx.beans.InvalidationListener;
import javafx.beans.NamedArg;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.layout.Region;

import java.util.List;
import java.util.Objects;

/**
 * A card on an {@link RXDashboardPane}: a container for one content node that the pane places on its grid and the
 * user can drag and resize.
 *
 * <p>The pane owns the card's position. {@link #columnProperty() column}, {@link #rowProperty() row},
 * {@link #columnSpanProperty() columnSpan} and {@link #rowSpanProperty() rowSpan} are read-only and change only
 * through the pane: user gestures, {@link RXDashboardPane#moveCard}, {@link RXDashboardPane#resizeCard},
 * {@link RXDashboardPane#compact()} and {@link RXDashboardPane#applyLayout}. A position given to the constructor is a
 * request the pane honours, by its collision rules, when the card is added; without one the card goes to the first
 * free area. With {@link RXDashboardPane#autoCompactProperty() autoCompact} the card then rises as far as nothing is
 * in its way, so its row may end up above the one it asked for.</p>
 *
 * <pre>{@code
 * RXDashboardCard trend = new RXDashboardCard("trend", salesChart);
 * trend.setMinColumnSpan(2);
 * dashboard.getCards().add(trend);
 * }</pre>
 *
 * <p>The card lays its content out in its content area (its size less its insets). Resizable content fills the area
 * within its own minimum and maximum size: smaller than the area it is centered, larger it keeps its minimum size,
 * aligned to the top left. Content that is not resizable keeps its size and is centered. The card does not clip:
 * whatever does not fit overflows the card, and overflow takes no part in placement, collision or the pane's size.
 * To keep content inside, give the card a minimum span, put the content in a {@code ScrollPane}, or clip the content
 * node.</p>
 *
 * <p>The pane drives the card's {@code translateX}, {@code translateY} and {@code viewOrder} while it animates or drags
 * the card, its {@code opacity} while it fades in, and sets the {@code :dragging} and {@code :resizing} pseudo-classes;
 * applications should not change these.
 * A background fill lets empty parts of the card receive presses, even when the fill is transparent.
 * The default style supplies a fill and makes the card slightly translucent while the user moves or resizes it.
 * The style class is {@code rx-dashboard-card}. The card supports the following
 * pseudo-classes {@code :draggable} (the user can drag the card now: its dashboard is
 * {@link RXDashboardPane#editableProperty() editable}, it is {@link #dragEnabledProperty() drag-enabled} and not
 * {@link #lockedProperty() locked}), {@code :resizable} (likewise, with {@link #resizeEnabledProperty() resizeEnabled}
 * in place of dragEnabled), {@code :dragging}, {@code :resizing}, {@code :locked}.</p>
 *
 * <p>A resize grip, style class {@code resize-grip}, marks the card's bottom-right corner, where the user pulls to
 * resize it. It takes no part in layout and never receives mouse events, and the style sheet alone decides when it
 * shows: the default style shows it while the pointer is over a {@code :resizable} card, except while the card is
 * dragged. To show it on every resizable card, use
 * {@code .rx-dashboard-card:resizable > .resize-grip { -fx-opacity: 1; }}, followed by
 * {@code .rx-dashboard-card:dragging > .resize-grip { -fx-opacity: 0; }} to keep it hidden while the card is dragged,
 * since an application style sheet overrides every rule of the default one; to hide it, use
 * {@code .rx-dashboard-card > .resize-grip { visibility: hidden; }}. Its shape, color and size come from
 * {@code -fx-shape}, {@code -fx-background-color} and {@code -fx-pref-width} / {@code -fx-pref-height}; the default
 * style draws the shape {@code 4px} inside its box with {@code -fx-background-insets}. Presses are taken by the corner
 * resize handle ({@code .resize-handle.corner}, 16 px square by default) above it, so a larger grip needs a corner
 * handle at least as large.</p>
 *
 * <p>The resize handles, style class {@code resize-handle} with {@code right}, {@code bottom} or {@code corner}, are
 * unpainted by default and present only while the user may resize the card. They lie inside the card, along its right and
 * bottom edges (8 px thick by default) and in its bottom-right corner, so they never reach past the card, and
 * {@code -fx-pref-width} / {@code -fx-pref-height} change their size. The default padding keeps the content clear of
 * them; content that reaches the card's edges gets no presses under them while the card can be resized.</p>
 *
 * <p>In FXML, {@code column}, {@code row}, {@code columnSpan} and {@code rowSpan} are arguments of the constructor
 * rather than properties, since the pane owns a card's position once it is added. A node that FXML builds through a
 * constructor takes the {@code styleClass} attribute as one style class, so {@code styleClass="a, b"} adds a single
 * class named {@code "a, b"}, and of several values written straight into a {@code <styleClass>} element only the
 * first is kept. To give a card more than one style class in FXML, put them in one list inside the element:</p>
 * <pre>{@code
 * <RXDashboardCard cardId="sales" column="0" row="0">
 *     <styleClass>
 *         <FXCollections fx:factory="observableArrayList">
 *             <String fx:value="accent"/>
 *             <String fx:value="compact"/>
 *         </FXCollections>
 *     </styleClass>
 * </RXDashboardCard>
 * }</pre>
 */
public class RXDashboardCard extends Region {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-dashboard-card";
    private static final PseudoClass LOCKED_PSEUDO_CLASS = PseudoClass.getPseudoClass("locked");
    private static final PseudoClass DRAGGABLE_PSEUDO_CLASS = PseudoClass.getPseudoClass("draggable");
    private static final PseudoClass RESIZABLE_PSEUDO_CLASS = PseudoClass.getPseudoClass("resizable");
    static final PseudoClass DRAGGING_PSEUDO_CLASS = PseudoClass.getPseudoClass("dragging");
    static final PseudoClass RESIZING_PSEUDO_CLASS = PseudoClass.getPseudoClass("resizing");

    // A column or row of -1: the card has no position yet and goes to the first free area when added.
    private static final int NO_POSITION = -1;

    /**
     * The edge a resize handle pulls.
     */
    enum Edge {
        RIGHT, BOTTOM, CORNER
    }

    // ==================== Pane bookkeeping ====================

    // The pane whose card list holds this card, and the placement it committed for it. Package-private: the pane
    // writes them, the card only reads them.
    RXDashboardPane owner;
    Placement placement;

    private final ResizeHandle rightHandle = new ResizeHandle(Edge.RIGHT, "right");
    private final ResizeHandle bottomHandle = new ResizeHandle(Edge.BOTTOM, "bottom");
    private final ResizeHandle cornerHandle = new ResizeHandle(Edge.CORNER, "corner");
    private final ResizeGrip resizeGrip = new ResizeGrip();

    // ==================== Constructors ====================

    /**
     * Creates an empty card with no ID that goes to the first free area when added.
     */
    public RXDashboardCard() {
        this(null, null);
    }

    /**
     * Creates a card spanning one column and one row that goes to the first free area when added.
     *
     * @param cardId  the stable ID saved in layout snapshots, or {@code null} for none
     * @param content the content node, or {@code null} for an empty card
     */
    public RXDashboardCard(String cardId, Node content) {
        this(cardId, content, NO_POSITION, NO_POSITION, 1, 1);
    }

    /**
     * Creates a card with a requested position and span. When the card is added, the pane treats the position as a
     * request: it is clamped into the grid and solved by the pane's collision policy, and when that rejects it the
     * card goes to the first free area with the same span. A negative column or row means no requested position.
     *
     * @param cardId     the stable ID saved in layout snapshots, or {@code null} for none
     * @param content    the content node, or {@code null} for an empty card
     * @param column     the requested column, or a negative value for none
     * @param row        the requested row, or a negative value for none
     * @param columnSpan the column span; values below 1 count as 1
     * @param rowSpan    the row span; values below 1 count as 1
     */
    public RXDashboardCard(@NamedArg("cardId") String cardId,
                           @NamedArg("content") Node content,
                           @NamedArg(value = "column", defaultValue = "-1") int column,
                           @NamedArg(value = "row", defaultValue = "-1") int row,
                           @NamedArg(value = "columnSpan", defaultValue = "1") int columnSpan,
                           @NamedArg(value = "rowSpan", defaultValue = "1") int rowSpan) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        // Picked where it paints and where its children are, not on its bounds, which take in content overflowing
        // the card: a press beside that content, on a neighbour, reaches the neighbour.
        setPickOnBounds(false);
        getChildren().addAll(resizeGrip, rightHandle, bottomHandle, cornerHandle);
        // These parts take no part in layout, so a new preferred size (from a style sheet, say) would not reach the
        // card on its own.
        InvalidationListener relayout = obs -> requestLayout();
        for (Region part : List.of(resizeGrip, rightHandle, bottomHandle, cornerHandle)) {
            part.prefWidthProperty().addListener(relayout);
            part.prefHeightProperty().addListener(relayout);
        }
        boolean positioned = column >= 0 && row >= 0;
        this.column.set(positioned ? column : NO_POSITION);
        this.row.set(positioned ? row : NO_POSITION);
        this.columnSpan.set(Math.max(1, columnSpan));
        this.rowSpan.set(Math.max(1, rowSpan));
        setCardId(cardId);
        setContent(content);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Returns the rxcontrols user-agent stylesheet, so the card's default look applies without any
     * application-level install.</p>
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Card ID ====================

    // The listeners below act only on a real change: a bound property is invalidated on every change of its source,
    // even when the value it recomputes is the same, and each change reaches the pane.
    private final StringProperty cardId = new SimpleStringProperty(this, "cardId") {
        private String last;

        @Override
        protected void invalidated() {
            if (Objects.equals(last, get())) {
                return;
            }
            last = get();
            if (owner != null) {
                owner.cardIdChanged();
            }
        }
    };

    /**
     * The stable ID that identifies this card in {@link RXDashboardLayout} snapshots, so a saved layout can be
     * restored onto new card instances in a later run. It is separate from {@link Node#idProperty() id}. A
     * {@code null} or empty ID means the card has none: it is left out of snapshots, and restoring a snapshot keeps
     * it where it is when that place is free. When several cards of a pane share an ID, the first of them in
     * {@link RXDashboardPane#getCards()} uses it and the others count as having none. An ID with an unpaired
     * surrogate character, which the text encoding cannot carry, also counts as none.
     *
     * @return the card-id property
     */
    public final StringProperty cardIdProperty() {
        return cardId;
    }

    /**
     * Returns the card's stable ID.
     *
     * @return the ID, or {@code null}
     */
    public final String getCardId() {
        return cardId.get();
    }

    /**
     * Sets the card's stable ID.
     *
     * @param value the ID, or {@code null} for none
     */
    public final void setCardId(String value) {
        cardId.set(value);
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content = new SimpleObjectProperty<>(this, "content") {
        private Node shown;

        @Override
        protected void invalidated() {
            if (shown != null && shown.getParent() == RXDashboardCard.this) {
                getChildren().remove(shown);
            }
            shown = get();
            if (shown != null) {
                getChildren().add(0, shown);
            }
        }
    };

    /**
     * The node the card shows. Its parent is the card; applications should not rely on that, since a later version
     * may put a node in between. Replacing it keeps the card's position and span.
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
     * @param value the content, or {@code null} for an empty card
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Column ====================

    private final ReadOnlyIntegerWrapper column = new ReadOnlyIntegerWrapper(this, "column", NO_POSITION);

    /**
     * The column of the card's left edge, counted from 0. Set by the pane. Before the card is first placed it holds
     * the requested column, or -1 for none; after the card leaves a pane it keeps the last value, which becomes the
     * requested position if the card is added again.
     *
     * @return the column property
     */
    public final ReadOnlyIntegerProperty columnProperty() {
        return column.getReadOnlyProperty();
    }

    /**
     * Returns the column of the card's left edge.
     *
     * @return the column, or -1 if the card was never placed and has no requested position
     */
    public final int getColumn() {
        return column.get();
    }

    // ==================== Row ====================

    private final ReadOnlyIntegerWrapper row = new ReadOnlyIntegerWrapper(this, "row", NO_POSITION);

    /**
     * The row of the card's top edge, counted from 0. Set by the pane, like {@link #columnProperty() column}.
     *
     * @return the row property
     */
    public final ReadOnlyIntegerProperty rowProperty() {
        return row.getReadOnlyProperty();
    }

    /**
     * Returns the row of the card's top edge.
     *
     * @return the row, or -1 if the card was never placed and has no requested position
     */
    public final int getRow() {
        return row.get();
    }

    // ==================== Column Span ====================

    private final ReadOnlyIntegerWrapper columnSpan = new ReadOnlyIntegerWrapper(this, "columnSpan", 1);

    /**
     * The number of columns the card spans, at least 1. Set by the pane.
     *
     * @return the column-span property
     */
    public final ReadOnlyIntegerProperty columnSpanProperty() {
        return columnSpan.getReadOnlyProperty();
    }

    /**
     * Returns the number of columns the card spans.
     *
     * @return the column span
     */
    public final int getColumnSpan() {
        return columnSpan.get();
    }

    // ==================== Row Span ====================

    private final ReadOnlyIntegerWrapper rowSpan = new ReadOnlyIntegerWrapper(this, "rowSpan", 1);

    /**
     * The number of rows the card spans, at least 1. Set by the pane.
     *
     * @return the row-span property
     */
    public final ReadOnlyIntegerProperty rowSpanProperty() {
        return rowSpan.getReadOnlyProperty();
    }

    /**
     * Returns the number of rows the card spans.
     *
     * @return the row span
     */
    public final int getRowSpan() {
        return rowSpan.get();
    }

    // ==================== Locked ====================

    private final BooleanProperty locked = new SimpleBooleanProperty(this, "locked") {
        private boolean last;

        @Override
        protected void invalidated() {
            if (last == get()) {
                return;
            }
            last = get();
            pseudoClassStateChanged(LOCKED_PSEUDO_CLASS, last);
            updateGestureStates();
            requestLayout();
            if (owner != null) {
                owner.cardChanged(true);
            }
        }
    };

    /**
     * Whether the card is locked. The user can neither drag nor resize a locked card, and no other card pushes it or
     * lands on it: an edit whose area covers a locked card is rejected. Code can still move and resize a locked card
     * ({@link RXDashboardPane#moveCard}, {@link RXDashboardPane#resizeCard}); {@link RXDashboardPane#compact()}
     * and {@link RXDashboardPane#autoCompactProperty() autoCompact} leave it where it is, so cards below it stop under
     * it even when the rows above it are free. Off by default; sets the {@code :locked} pseudo-class.
     *
     * @return the locked property
     */
    public final BooleanProperty lockedProperty() {
        return locked;
    }

    /**
     * Returns whether the card is locked.
     *
     * @return whether the card is locked
     */
    public final boolean isLocked() {
        return locked.get();
    }

    /**
     * Sets whether the card is locked.
     *
     * @param value whether the card is locked
     */
    public final void setLocked(boolean value) {
        locked.set(value);
    }

    // ==================== Drag Enabled ====================

    private final BooleanProperty dragEnabled = gestureSwitch("dragEnabled");

    /**
     * Whether the user can drag the card. When off, the card still makes room when another card is pushed onto it,
     * and code can still move it. On by default.
     *
     * @return the drag-enabled property
     */
    public final BooleanProperty dragEnabledProperty() {
        return dragEnabled;
    }

    /**
     * Returns whether the user can drag the card.
     *
     * @return whether dragging is enabled
     */
    public final boolean isDragEnabled() {
        return dragEnabled.get();
    }

    /**
     * Sets whether the user can drag the card.
     *
     * @param value whether dragging is enabled
     */
    public final void setDragEnabled(boolean value) {
        dragEnabled.set(value);
    }

    // ==================== Resize Enabled ====================

    private final BooleanProperty resizeEnabled = gestureSwitch("resizeEnabled");

    /**
     * Whether the user can resize the card from its right edge, bottom edge or bottom-right corner. When off, the card
     * shows no resize handles or grip; it still makes room when another card is pushed onto it, and code can still
     * resize it. On by default.
     *
     * @return the resize-enabled property
     */
    public final BooleanProperty resizeEnabledProperty() {
        return resizeEnabled;
    }

    /**
     * Returns whether the user can resize the card.
     *
     * @return whether resizing is enabled
     */
    public final boolean isResizeEnabled() {
        return resizeEnabled.get();
    }

    /**
     * Sets whether the user can resize the card.
     *
     * @param value whether resizing is enabled
     */
    public final void setResizeEnabled(boolean value) {
        resizeEnabled.set(value);
    }

    // ==================== Span Limits ====================

    private final IntegerProperty minColumnSpan = spanLimit("minColumnSpan", 1);

    /**
     * The smallest number of columns the card spans. Every placement the pane gives the card respects it: user
     * resizes stop there, and code requests and restored snapshots are clamped. Values below 1 count as 1; when it
     * exceeds {@link #maxColumnSpanProperty() maxColumnSpan} the minimum wins, and the grid's column count caps both.
     * Raising it above the card's current span widens the card at once, pushing other cards as the pane's collision
     * policy allows, or moving the card to the first free area when the policy rejects the wider area. Default 1.
     *
     * @return the minimum-column-span property
     */
    public final IntegerProperty minColumnSpanProperty() {
        return minColumnSpan;
    }

    /**
     * Returns the smallest column span.
     *
     * @return the minimum column span
     */
    public final int getMinColumnSpan() {
        return minColumnSpan.get();
    }

    /**
     * Sets the smallest column span.
     *
     * @param value the minimum column span
     */
    public final void setMinColumnSpan(int value) {
        minColumnSpan.set(value);
    }

    private final IntegerProperty maxColumnSpan = spanLimit("maxColumnSpan", Integer.MAX_VALUE);

    /**
     * The largest number of columns the card spans; see {@link #minColumnSpanProperty() minColumnSpan} for how the
     * limits apply. Unbounded by default.
     *
     * @return the maximum-column-span property
     */
    public final IntegerProperty maxColumnSpanProperty() {
        return maxColumnSpan;
    }

    /**
     * Returns the largest column span.
     *
     * @return the maximum column span
     */
    public final int getMaxColumnSpan() {
        return maxColumnSpan.get();
    }

    /**
     * Sets the largest column span.
     *
     * @param value the maximum column span
     */
    public final void setMaxColumnSpan(int value) {
        maxColumnSpan.set(value);
    }

    private final IntegerProperty minRowSpan = spanLimit("minRowSpan", 1);

    /**
     * The smallest number of rows the card spans; see {@link #minColumnSpanProperty() minColumnSpan} for how the
     * limits apply. Default 1.
     *
     * @return the minimum-row-span property
     */
    public final IntegerProperty minRowSpanProperty() {
        return minRowSpan;
    }

    /**
     * Returns the smallest row span.
     *
     * @return the minimum row span
     */
    public final int getMinRowSpan() {
        return minRowSpan.get();
    }

    /**
     * Sets the smallest row span.
     *
     * @param value the minimum row span
     */
    public final void setMinRowSpan(int value) {
        minRowSpan.set(value);
    }

    private final IntegerProperty maxRowSpan = spanLimit("maxRowSpan", Integer.MAX_VALUE);

    /**
     * The largest number of rows the card spans; see {@link #minColumnSpanProperty() minColumnSpan} for how the
     * limits apply. Unbounded by default.
     *
     * @return the maximum-row-span property
     */
    public final IntegerProperty maxRowSpanProperty() {
        return maxRowSpan;
    }

    /**
     * Returns the largest row span.
     *
     * @return the maximum row span
     */
    public final int getMaxRowSpan() {
        return maxRowSpan.get();
    }

    /**
     * Sets the largest row span.
     *
     * @param value the maximum row span
     */
    public final void setMaxRowSpan(int value) {
        maxRowSpan.set(value);
    }

    private BooleanProperty gestureSwitch(String name) {
        return new SimpleBooleanProperty(this, name, true) {
            private boolean last = true;

            @Override
            protected void invalidated() {
                if (last == get()) {
                    return;
                }
                last = get();
                updateGestureStates();
                if (owner != null) {
                    owner.cardGestureFlagsChanged(RXDashboardCard.this);
                }
            }
        };
    }

    private IntegerProperty spanLimit(String name, int initial) {
        return new SimpleIntegerProperty(this, name, initial) {
            private int last = initial;

            @Override
            protected void invalidated() {
                if (last == get()) {
                    return;
                }
                last = get();
                if (owner != null) {
                    owner.cardChanged(false);
                }
            }
        };
    }

    // ==================== Drag Handle ====================

    private final ObjectProperty<Node> dragHandle = new SimpleObjectProperty<>(this, "dragHandle");

    /**
     * The node a drag must start on, for content that has its own drag gestures. {@code null}, the default, lets a
     * drag start anywhere on the card where the content does not consume the press. The handle is meant to be the
     * content or a node inside it, a title bar say; a press on the handle or on any node inside it starts a drag.
     *
     * <p>A cursor on the handle shows where a drag starts, and {@code :draggable} limits it to cards the user can
     * drag now. During a drag the cursor comes from the pressed node or its nearest ancestor with a cursor, so a
     * handle with its own cursor also needs one for {@code :dragging}:</p>
     * <pre>{@code
     * .rx-dashboard-card:draggable .title-bar { -fx-cursor: open-hand; }
     * .rx-dashboard-card:dragging .title-bar { -fx-cursor: closed-hand; }
     * }</pre>
     *
     * @return the drag-handle property
     */
    public final ObjectProperty<Node> dragHandleProperty() {
        return dragHandle;
    }

    /**
     * Returns the node a drag must start on.
     *
     * @return the drag handle, or {@code null} for the whole card
     */
    public final Node getDragHandle() {
        return dragHandle.get();
    }

    /**
     * Sets the node a drag must start on.
     *
     * @param value the drag handle, or {@code null} for the whole card
     */
    public final void setDragHandle(Node value) {
        dragHandle.set(value);
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        layoutHandles();
        layoutGrip();
        Node node = getContent();
        if (node == null || node.getParent() != this) {
            return;
        }
        double left = snappedLeftInset();
        double top = snappedTopInset();
        double areaWidth = Math.max(0.0, getWidth() - left - snappedRightInset());
        double areaHeight = Math.max(0.0, getHeight() - top - snappedBottomInset());
        if (node.isResizable()) {
            double width = fit(areaWidth, node.minWidth(-1), node.maxWidth(-1));
            double height = fit(areaHeight, node.minHeight(width), node.maxHeight(width));
            // The area is a difference of grid values, which can lie a hair above its grid line; Region's snapping
            // would ceil that to a whole extra device pixel.
            width = PixelGrid.ceilSizeX(this, width);
            height = PixelGrid.ceilSizeY(this, height);
            // Smaller than the area (a maximum below it) centers; larger (a minimum above it) starts at the top left
            // and overflows to the right and bottom.
            double x = width < areaWidth ? left + (areaWidth - width) / 2.0 : left;
            double y = height < areaHeight ? top + (areaHeight - height) / 2.0 : top;
            node.resize(width, height);
            node.relocate(snapPositionX(x), snapPositionY(y));
        } else {
            Bounds bounds = node.getLayoutBounds();
            double x = left + (areaWidth - bounds.getWidth()) / 2.0 - bounds.getMinX();
            double y = top + (areaHeight - bounds.getHeight()) / 2.0 - bounds.getMinY();
            node.setLayoutX(snapPositionX(x));
            node.setLayoutY(snapPositionY(y));
        }
    }

    // The handles lie inside the card along its right and bottom edges, so they never reach past it: over a
    // neighbour, past the pane's edge or onto a scroll bar beside it. With the default padding they cover no content;
    // on a card smaller than a handle, the handle stops at the card's left or top edge. The corner square takes the
    // bottom-right end of both, where the grip is. They show only where the user may resize the card.
    private void layoutHandles() {
        boolean shown = canResize();
        rightHandle.setVisible(shown);
        bottomHandle.setVisible(shown);
        cornerHandle.setVisible(shown);
        if (!shown) {
            return;
        }
        double width = getWidth();
        double height = getHeight();
        double thicknessX = snapSizeX(rightHandle.prefWidth(-1));
        double thicknessY = snapSizeY(bottomHandle.prefHeight(-1));
        double rightStart = snapPositionX(width - thicknessX);
        double rightEnd = rightStart + thicknessX;
        rightStart = Math.max(0.0, rightStart);
        double bottomStart = snapPositionY(height - thicknessY);
        double bottomEnd = bottomStart + thicknessY;
        bottomStart = Math.max(0.0, bottomStart);
        double cornerX = Math.max(0.0, Math.min(rightStart, rightEnd - snapSizeX(cornerHandle.prefWidth(-1))));
        double cornerY = Math.max(0.0, Math.min(bottomStart, bottomEnd - snapSizeY(cornerHandle.prefHeight(-1))));
        cornerHandle.resizeRelocate(cornerX, cornerY, rightEnd - cornerX, bottomEnd - cornerY);
        rightHandle.resizeRelocate(rightStart, 0.0, rightEnd - rightStart, cornerY);
        bottomHandle.resizeRelocate(0.0, bottomStart, cornerX, bottomEnd - bottomStart);
    }

    // The grip lies in the card's bottom-right corner, under the corner handle, whether or not it shows.
    private void layoutGrip() {
        double gripWidth = snapSizeX(resizeGrip.prefWidth(-1));
        double gripHeight = snapSizeY(resizeGrip.prefHeight(-1));
        resizeGrip.resizeRelocate(snapPositionX(getWidth() - gripWidth), snapPositionY(getHeight() - gripHeight),
                gripWidth, gripHeight);
    }

    // The area size within [min, max], the minimum winning over a smaller maximum.
    private static double fit(double area, double min, double max) {
        return Math.max(min, Math.min(area, Math.max(min, max)));
    }

    // ==================== Pane hooks ====================

    // Sets :draggable and :resizable from the card's dashboard, its switches and its lock; the pane calls it when the
    // card joins or leaves it and when its editable state changes.
    void updateGestureStates() {
        pseudoClassStateChanged(DRAGGABLE_PSEUDO_CLASS, canEdit() && isDragEnabled());
        pseudoClassStateChanged(RESIZABLE_PSEUDO_CLASS, canResize());
    }

    private boolean canResize() {
        return canEdit() && isResizeEnabled();
    }

    private boolean canEdit() {
        return owner != null && owner.isEditable() && !isLocked();
    }

    // The edge a press on this node pulls, or null when the node is not one of a card's resize handles.
    static Edge edgeOf(Node node) {
        return node instanceof ResizeHandle handle ? handle.edge : null;
    }

    // Publishes the placement the pane committed to the read-only properties.
    // A listener on one of these may take the card to another dashboard, which publishes its own placement; the
    // rest of this one is then stale.
    void publish(Placement value) {
        Placement current = placement;
        column.set(value.column());
        if (placement != current) {
            return;
        }
        row.set(value.row());
        if (placement != current) {
            return;
        }
        columnSpan.set(value.columnSpan());
        if (placement != current) {
            return;
        }
        rowSpan.set(value.rowSpan());
    }

    // The placement the card asks for when added: its column and row when both are set, its spans always.
    Placement requestedPlacement() {
        return new Placement(column.get(), row.get(), columnSpan.get(), rowSpan.get());
    }


    // ==================== Resize handle ====================

    // A transparent strip over the card's edge that the user pulls to resize the card. It is picked on its bounds,
    // so it takes presses whatever the style sheet paints. The default thickness and corner size are its preferred
    // size; a style sheet may change them with -fx-pref-width and -fx-pref-height.
    private static final class ResizeHandle extends Region {

        private static final double DEFAULT_THICKNESS = 8.0;
        private static final double DEFAULT_CORNER_SIZE = 16.0;

        private final Edge edge;

        ResizeHandle(Edge edge, String styleClass) {
            this.edge = edge;
            getStyleClass().addAll("resize-handle", styleClass);
            setManaged(false);
            setPickOnBounds(true);
            setVisible(false);
        }

        @Override
        protected double computePrefWidth(double height) {
            return edge == Edge.CORNER ? DEFAULT_CORNER_SIZE : DEFAULT_THICKNESS;
        }

        @Override
        protected double computePrefHeight(double width) {
            return edge == Edge.CORNER ? DEFAULT_CORNER_SIZE : DEFAULT_THICKNESS;
        }
    }

    // ==================== Resize grip ====================

    // The mark in the card's bottom-right corner. Presses reach the corner handle above it; the style sheet draws it
    // and decides when it shows. Its default size is its preferred size, which -fx-pref-width and -fx-pref-height
    // change.
    private static final class ResizeGrip extends Region {

        private static final double DEFAULT_SIZE = 16.0;

        ResizeGrip() {
            getStyleClass().add("resize-grip");
            setManaged(false);
            setMouseTransparent(true);
        }

        @Override
        protected double computePrefWidth(double height) {
            return DEFAULT_SIZE;
        }

        @Override
        protected double computePrefHeight(double width) {
            return DEFAULT_SIZE;
        }
    }
}
