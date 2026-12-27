package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXHierarchyCell;
import io.github.leewyatt.rxcontrols.RXHierarchyView;
import io.github.leewyatt.rxcontrols.RXHierarchyView.Direction;
import io.github.leewyatt.rxcontrols.RXHierarchyView.LevelAlignment;
import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.internal.HierarchyViewAccess;
import io.github.leewyatt.rxcontrols.internal.hierarchy.Growth;
import io.github.leewyatt.rxcontrols.internal.hierarchy.HierarchyLayout;
import io.github.leewyatt.rxcontrols.internal.tree.TreeRows;
import io.github.leewyatt.rxcontrols.skins.HierarchyCard.Pose;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.ObservableBooleanValue;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.TreeItem;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.util.Callback;
import javafx.util.Duration;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The cards of a hierarchy view and the lines between them, as large as they need to be.
 *
 * <p>A change only marks what is out of date. The next pass brings the cards up to date with the
 * items, measures the ones that ask for it and works out where everything goes, once for any number
 * of changes. When that is animated, the cards are at their final size from the start and only
 * their centers move, so no card is laid out again on the way; the lines are drawn from where the
 * cards are.
 *
 * @param <T> the value type of the tree items
 */
final class HierarchyContent<T> extends Region {

    private static final PseudoClass FOCUSED_PSEUDO_CLASS = PseudoClass.getPseudoClass("focused");

    // The room left between a card that is scrolled to and the edge of the viewport.
    private static final double REVEAL_MARGIN = 12.0;

    // Counts for the bar of a line as long as none of the cards it goes to can be seen.
    private static final double SMALLEST_WEIGHT = 1.0e-6;

    // Nodes with a higher view order are painted first.
    private static final double COMING_AND_GOING = 1.0;
    private static final double CONNECTORS = 2.0;

    /**
     * How large everything is together, and which part of the room that is left over goes in front.
     */
    private record Frame(double width, double height, double alignX, double alignY) {

        private Frame towards(Frame end, double progress) {
            return new Frame(width + (end.width - width) * progress, height + (end.height - height) * progress,
                    alignX + (end.alignX - alignX) * progress, alignY + (end.alignY - alignY) * progress);
        }
    }

    private final RXHierarchyView<T> view;
    private final ObservableBooleanValue showing;
    private final TreeRows<T> rows;
    private final Pane connectorLayer = new Pane();
    private final Map<TreeItem<T>, HierarchyCard<T>> cards = new IdentityHashMap<>();
    // Depth first, the same as the rows once they are up to date.
    private List<HierarchyCard<T>> shownCards = new ArrayList<>();
    private List<HierarchyCard<T>> leavingCards = new ArrayList<>();
    private final Deque<HierarchyCard<T>> spareCards = new ArrayDeque<>();

    // ==================== What is out of date ====================

    private boolean itemsDirty = true;
    private boolean valuesDirty;
    private boolean geometryDirty = true;
    // Whether the next change of places is one the user should be able to follow.
    private boolean moving;
    // Asks for the next frame of an animation, which leaves the geometry alone.
    private boolean frameRequested;
    private boolean placing;

    // ==================== Animation ====================

    private final DoubleProperty progress = new SimpleDoubleProperty(1.0);
    private Timeline timeline;
    private Frame frame = new Frame(0.0, 0.0, 0.0, 0.0);
    private Frame startFrame = frame;
    private Frame endFrame = frame;
    // The direction the lines are drawn in. If it changes, it does so halfway, while they cannot
    // be seen.
    private Growth connectorGrowth;
    private boolean connectorsTurn;
    private double connectorOpacity = 1.0;
    private double startConnectorOpacity = 1.0;

    // ==================== Scrolling ====================

    private Anchor anchor;
    private TreeItem<T> revealItem;
    private RXScrollAlignment revealAlignment;
    private Runnable traversalUndo;

    /**
     * Creates the content without any card.
     *
     * @param view    the hierarchy view
     * @param showing whether the view can be seen; while it cannot, nothing is animated
     */
    HierarchyContent(RXHierarchyView<T> view, ObservableBooleanValue showing) {
        this.view = view;
        this.showing = showing;
        rows = HierarchyViewAccess.rows(view);
        getStyleClass().add("content");
        // The room between the cards belongs to the view: a click there clears the selection.
        setPickOnBounds(true);
        connectorLayer.getStyleClass().add("connector-layer");
        connectorLayer.setManaged(false);
        connectorLayer.setViewOrder(CONNECTORS);
        connectorLayer.setMouseTransparent(true);
        getChildren().add(connectorLayer);
        progress.addListener(observable -> onFrame());
    }

    /** Stops everything and lets go of the items. */
    void dispose() {
        stopTimeline();
        for (HierarchyCard<T> card : cards.values()) {
            card.clear();
        }
        getChildren().clear();
        connectorLayer.getChildren().clear();
        cards.clear();
        shownCards.clear();
        leavingCards.clear();
        spareCards.clear();
        forgetViewport();
    }

    // ==================== Changes ====================

    /**
     * Every way a card can ask for another size ends here.
     */
    @Override
    public void requestLayout() {
        // Moving a child asks for a layout of its parent, which is what moves it here.
        if (!placing) {
            geometryDirty |= !frameRequested;
            super.requestLayout();
        }
    }

    private void requestFrame() {
        frameRequested = true;
        try {
            requestLayout();
        } finally {
            frameRequested = false;
        }
    }

    /**
     * Shows other items.
     *
     * @param changed the item whose card should not move on the screen, or {@code null}
     */
    void onRowsChanged(TreeItem<T> changed) {
        keepInPlace(changed);
        itemsDirty = true;
        moving = true;
        requestLayout();
    }

    /** Shows the values of the items again. */
    void refreshValues() {
        valuesDirty = true;
        requestLayout();
    }

    /** Shows the value of one item again. What the user types on another card is left alone. */
    void refreshValue(TreeItem<T> item) {
        HierarchyCard<T> card = shownCard(item);
        if (card != null) {
            card.setOutdated();
            requestLayout();
        }
    }

    /** Lets the hierarchy grow in another direction. */
    void onDirectionChanged() {
        keepInPlace(null);
        moving = true;
        invalidateCells();
    }

    /** Moves the cards to another place on their level. */
    void onLevelAlignmentChanged() {
        keepInPlace(null);
        moving = true;
        requestLayout();
    }

    /** Lays out all cards again, which have measured themselves for something else. */
    void invalidateCells() {
        for (HierarchyCard<T> card : shownCards) {
            card.cell().requestLayout();
        }
        requestLayout();
    }

    /** Creates all cells anew. */
    void recreateCells() {
        endAnimation();
        discard(shownCards);
        shownCards = new ArrayList<>();
        spareCards.clear();
        itemsDirty = true;
        requestLayout();
    }

    /** Returns whether a node belongs to a card that is on its way out. */
    boolean isLeaving(Node node) {
        for (Node child = node; child != null; child = child.getParent()) {
            if (child.getParent() == this) {
                return child instanceof RXHierarchyCell<?> cell && rows.indexOf(itemOf(cell)) < 0;
            }
        }
        return false;
    }

    /** Marks the cards that are selected and the one with the keyboard cursor. */
    void refreshStates() {
        MultipleSelectionModel<TreeItem<T>> model = view.getSelectionModel();
        for (HierarchyCard<T> card : shownCards) {
            refreshState(card, model);
        }
    }

    private void refreshState(HierarchyCard<T> card, MultipleSelectionModel<TreeItem<T>> model) {
        int index = rows.indexOf(card.item());
        if (index < 0) {
            return;
        }
        RXHierarchyCell<T> cell = card.cell();
        boolean selected = model != null && model.isSelected(index);
        if (cell.isSelected() != selected) {
            cell.updateSelected(selected);
            // A cell would only do this in its own layout, too late for a card that is measured first.
            HierarchyViewAccess.show(cell, card.item());
        }
        cell.pseudoClassStateChanged(FOCUSED_PSEUDO_CLASS, card.item() == view.getFocusedItem());
    }

    // ==================== Lookup ====================

    /** Returns the cell that shows an item, or {@code null}. */
    RXHierarchyCell<T> cellOf(TreeItem<T> item) {
        HierarchyCard<T> card = shownCard(item);
        return card == null ? null : card.cell();
    }

    /** Returns the shown item whose card a node belongs to, or {@code null}. */
    TreeItem<T> itemAround(Node node) {
        for (Node child = node; child != null; child = child.getParent()) {
            if (child.getParent() == this) {
                TreeItem<T> item = isShownCell(child) ? itemOf((RXHierarchyCell<?>) child) : null;
                return rows.indexOf(item) < 0 ? null : item;
            }
        }
        return null;
    }

    /** Returns the direction a view grows in, as seen in its own coordinates. */
    static Growth growthOf(RXHierarchyView<?> view) {
        Direction direction = view.getDirection();
        return Growth.of(direction == null ? RXHierarchyView.DEFAULT_DIRECTION : direction, isMirrored(view));
    }

    /** Returns whether horizontal coordinates of a view run from right to left. */
    static boolean isMirrored(RXHierarchyView<?> view) {
        return view.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT;
    }

    // ==================== Update ====================

    // The size is asked for before the layout, so this runs for whichever comes first.
    private void update() {
        if (!geometryDirty) {
            return;
        }
        boolean first = shownCards.isEmpty();
        if (itemsDirty) {
            releaseFocus();
            updateCards();
        } else {
            for (HierarchyCard<T> card : shownCards) {
                if (valuesDirty || card.isOutdated()) {
                    card.showItem();
                }
            }
        }
        // Cells that have just come have no styles yet, and without them no size.
        applyCss();
        measure();
        boolean changed = arrange();
        if (changed || !leavingCards.isEmpty() && moving) {
            boolean follow = moving || timeline != null;
            if (follow && !first && !shownCards.isEmpty() && isAnimated()) {
                startTimeline();
            } else {
                jump();
            }
        }
        itemsDirty = false;
        valuesDirty = false;
        moving = false;
        geometryDirty = false;
    }

    private boolean isAnimated() {
        Duration duration = view.getAnimationDuration();
        return view.isAnimated() && showing.get() && duration != null && !duration.isUnknown()
                && !duration.isIndefinite() && duration.greaterThan(Duration.ZERO);
    }

    /** Takes the focus from a card that is on its way out, as it would get lost with it. */
    void releaseFocus() {
        if (getScene() != null && view.isFocusTraversable() && isLeaving(getScene().getFocusOwner())) {
            view.requestFocus();
        }
    }

    @SuppressWarnings("unchecked")
    private TreeItem<T> itemOf(RXHierarchyCell<?> cell) {
        return (TreeItem<T>) cell.getTreeItem();
    }

    // ==================== Cards ====================

    private void updateCards() {
        List<HierarchyCard<T>> before = new ArrayList<>(leavingCards);
        before.addAll(shownCards);
        for (HierarchyCard<T> card : before) {
            card.setShown(false);
            card.children().clear();
        }
        List<HierarchyCard<T>> after = new ArrayList<>(rows.size());
        MultipleSelectionModel<TreeItem<T>> model = view.getSelectionModel();
        for (int index = 0; index < rows.size(); index++) {
            TreeItem<T> item = rows.itemAt(index);
            HierarchyCard<T> card = cards.get(item);
            boolean added = card == null;
            if (added) {
                card = createCard();
                cards.put(item, card);
            }
            card.setShown(true);
            card.setIndex(index);
            card.setParent(rows.get(index).depth() == 0 ? null : cards.get(item.getParent()));
            card.cell().setMouseTransparent(false);
            boolean branch = rows.isBranch(item);
            HierarchyViewAccess.place(card.cell(), index, branch && view.isCollapsible(),
                    branch && rows.isOpen(item));
            if (added) {
                card.setItem(item);
            } else if (valuesDirty || card.isOutdated()) {
                card.showItem();
            }
            refreshState(card, model);
            after.add(card);
        }
        leavingCards = new ArrayList<>();
        for (HierarchyCard<T> card : before) {
            if (!card.isShown()) {
                card.cell().setMouseTransparent(true);
                leavingCards.add(card);
            }
        }
        shownCards = after;
        linkChildren(shownCards);
        linkChildren(leavingCards);
        orderCells();
    }

    private static <T> void linkChildren(List<HierarchyCard<T>> children) {
        for (HierarchyCard<T> card : children) {
            if (card.parent() != null) {
                card.parent().children().add(card);
            }
        }
    }

    private HierarchyCard<T> createCard() {
        HierarchyCard<T> card = spareCards.poll();
        if (card == null) {
            Callback<RXHierarchyView<T>, RXHierarchyCell<T>> factory = view.getCellFactory();
            card = new HierarchyCard<>(factory != null ? factory.call(view) : createDefaultCell());
            HierarchyViewAccess.attach(card.cell(), view);
            card.connector().strokeWidthProperty().addListener(observable -> requestFrame());
        }
        return card;
    }

    private RXHierarchyCell<T> createDefaultCell() {
        return new RXHierarchyCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(primaryText(item));
                    setGraphic(getTreeItem().getGraphic());
                }
            }
        };
    }

    // The cells are in the order of the items, for the Tab key and for screen readers. The ones
    // that are there already stay in the scene, so none of them loses the focus.
    private void orderCells() {
        List<Node> present = new ArrayList<>();
        for (Node child : getChildren()) {
            if (child != connectorLayer && isShownCell(child)) {
                present.add(child);
            }
        }
        int position = 0;
        boolean ordered = true;
        List<Node> added = new ArrayList<>();
        List<Node> connectors = new ArrayList<>();
        for (HierarchyCard<T> card : shownCards) {
            Node cell = card.cell();
            if (cell.getParent() != this) {
                added.add(cell);
                connectors.add(card.connector());
                continue;
            }
            ordered = ordered && present.get(position++) == cell;
            if (!ordered) {
                cell.toFront();
            }
            if (!added.isEmpty()) {
                getChildren().addAll(getChildren().indexOf(cell), added);
                added.clear();
            }
        }
        getChildren().addAll(added);
        connectorLayer.getChildren().addAll(connectors);
    }

    private boolean isShownCell(Node node) {
        return node instanceof RXHierarchyCell<?> cell && shownCard(itemOf(cell)) != null;
    }

    private void discard(List<HierarchyCard<T>> gone) {
        if (gone.isEmpty()) {
            return;
        }
        // Sets, as the lists ask them for every single child.
        Set<Node> cells = new HashSet<>();
        Set<Node> connectors = new HashSet<>();
        for (HierarchyCard<T> card : gone) {
            cards.remove(card.item());
            cells.add(card.cell());
            connectors.add(card.connector());
        }
        getChildren().removeAll(cells);
        connectorLayer.getChildren().removeAll(connectors);
        for (HierarchyCard<T> card : gone) {
            if (card.parent() != null) {
                card.parent().children().remove(card);
            }
            card.clear();
            spareCards.add(card);
        }
    }

    // ==================== Geometry ====================

    private void measure() {
        for (HierarchyCard<T> card : shownCards) {
            RXHierarchyCell<T> cell = card.cell();
            double width = snapSizeX(boundedSize(cell.minWidth(-1), cell.prefWidth(-1), cell.maxWidth(-1)));
            double height = snapSizeY(boundedSize(cell.minHeight(width), cell.prefHeight(width),
                    cell.maxHeight(width)));
            card.setSize(width, height);
        }
    }

    private static double boundedSize(double min, double pref, double max) {
        return Math.min(Math.max(pref, min), Math.max(min, max));
    }

    // Works out where everything goes and returns whether that is somewhere else than before.
    private boolean arrange() {
        Growth growth = growthOf(view);
        int count = shownCards.size();
        int[] parents = new int[count];
        double[] breadths = new double[count];
        double[] lengths = new double[count];
        for (int i = 0; i < count; i++) {
            HierarchyCard<T> card = shownCards.get(i);
            parents[i] = card.parent() == null ? -1 : card.parent().index();
            breadths[i] = growth.across(card.width(), card.height());
            lengths[i] = growth.length(card.width(), card.height());
        }
        HierarchyLayout layout = HierarchyLayout.of(parents, breadths, lengths, acrossGap(view.getSiblingGap()),
                acrossGap(view.getBranchGap()), levelGap(growth), levelAlignment());
        double length = layout.length();
        for (int i = 0; i < count; i++) {
            length = Math.max(length, layout.startAlong(i) + lengths[i] + overhangOf(shownCards.get(i)));
        }
        double farX = growth.isReversed() && !growth.isVertical() ? length : 0.0;
        double farY = growth.isReversed() && growth.isVertical() ? length : 0.0;
        boolean changed = false;
        for (int i = 0; i < count; i++) {
            HierarchyCard<T> card = shownCards.get(i);
            double along = layout.startAlong(i) + lengths[i] / 2.0;
            Pose end = new Pose(farX + growth.x(layout.centerAcross(i), along),
                    farY + growth.y(layout.centerAcross(i), along), 1.0,
                    layout.startAlong(i) - layout.levelStartAlong(i));
            changed |= !end.equals(card.end());
            card.setEnd(end);
        }
        Frame end = growth.isVertical()
                ? new Frame(layout.breadth(), length, 0.5, growth.isReversed() ? 1.0 : 0.0)
                : new Frame(length, layout.breadth(), growth.isReversed() ? 1.0 : 0.0, 0.5);
        changed |= !end.equals(endFrame);
        endFrame = end;
        return changed;
    }

    private double acrossGap(double gap) {
        return growthOf(view).isVertical() ? snapSpaceX(gapOrNone(gap)) : snapSpaceY(gapOrNone(gap));
    }

    private double levelGap(Growth growth) {
        double gap = gapOrNone(view.getLevelGap());
        return growth.isVertical() ? snapSpaceY(gap) : snapSpaceX(gap);
    }

    private double levelAlignment() {
        LevelAlignment alignment = view.getLevelAlignment();
        return switch (alignment == null ? RXHierarchyView.DEFAULT_LEVEL_ALIGNMENT : alignment) {
            case ROOT_SIDE -> 0.0;
            case CENTER -> 0.5;
            case LEAF_SIDE -> 1.0;
        };
    }

    private static double gapOrNone(double gap) {
        return Double.isFinite(gap) && gap > 0.0 ? gap : 0.0;
    }

    private static double overhangOf(HierarchyCard<?> card) {
        return card.cell().getSkin() instanceof RXHierarchyCellSkin<?> skin ? skin.arrowOverhang() : 0.0;
    }

    // ==================== Movement ====================

    private void startTimeline() {
        stopTimeline();
        HierarchyCard<T> arriving = anchor == null || !anchor.arriving ? null : shownCard(anchor.item);
        if (arriving != null) {
            anchor = new Anchor(anchor.item, anchor.viewport, placeOf(arriving, anchor.viewport), anchor.to, 0.0, true);
        }
        Growth growth = growthOf(view);
        Point2D shift = originAtEnd().subtract(originOf(frame));
        for (HierarchyCard<T> card : shownCards) {
            card.enter(growth, shift);
        }
        for (HierarchyCard<T> card : leavingCards) {
            card.leave(growth, shift);
        }
        startFrame = frame;
        startConnectorOpacity = connectorOpacity;
        connectorsTurn = connectorGrowth != growth;
        progress.set(0.0);
        timeline = new Timeline(new KeyFrame(view.getAnimationDuration(),
                new KeyValue(progress, 1.0, Interpolator.EASE_BOTH)));
        timeline.setOnFinished(event -> endAnimation());
        timeline.play();
        moveCards();
    }

    private void stopTimeline() {
        if (timeline != null) {
            timeline.stop();
            timeline = null;
        }
    }

    private void jump() {
        stopTimeline();
        discard(leavingCards);
        leavingCards = new ArrayList<>();
        moveCards();
    }

    /** Ends the animation: every card is where it belongs. */
    void endAnimation() {
        if (timeline != null) {
            jump();
            requestFrame();
        }
    }

    private void onFrame() {
        if (timeline == null) {
            // A stopped timeline can write once more in the same frame.
            return;
        }
        undoTraversal();
        if (anchor != null && anchor.isScrolledByOthers()) {
            anchor = null;
        }
        moveCards();
        requestFrame();
    }

    private double progress() {
        return timeline == null ? 1.0 : progress.get();
    }

    private void moveCards() {
        double done = progress();
        for (HierarchyCard<T> card : shownCards) {
            card.moveTo(done);
        }
        for (HierarchyCard<T> card : leavingCards) {
            card.moveTo(done);
        }
        frame = done >= 1.0 ? endFrame : startFrame.towards(endFrame, done);
        if (connectorsTurn && done < 0.5) {
            connectorOpacity = startConnectorOpacity * (1.0 - 2.0 * done);
            return;
        }
        connectorGrowth = growthOf(view);
        connectorOpacity = connectorsTurn ? 2.0 * done - 1.0
                : startConnectorOpacity + (1.0 - startConnectorOpacity) * done;
    }

    // ==================== Layout ====================

    @Override
    protected double computePrefWidth(double height) {
        update();
        return snapSizeX(frame.width());
    }

    @Override
    protected double computePrefHeight(double width) {
        update();
        return snapSizeY(frame.height());
    }

    @Override
    protected double computeMinWidth(double height) {
        return prefWidth(height);
    }

    @Override
    protected double computeMinHeight(double width) {
        return prefHeight(width);
    }

    @Override
    protected void layoutChildren() {
        update();
        boolean settled = timeline == null;
        Point2D origin = originOf(frame);
        double x = settled ? snapPositionX(origin.getX()) : origin.getX();
        double y = settled ? snapPositionY(origin.getY()) : origin.getY();
        placing = true;
        try {
            for (HierarchyCard<T> card : shownCards) {
                placeCell(card, x, y, settled);
            }
            for (HierarchyCard<T> card : leavingCards) {
                placeCell(card, x, y, settled);
            }
        } finally {
            placing = false;
        }
        for (HierarchyCard<T> card : shownCards) {
            drawConnector(card, x, y, settled);
        }
        for (HierarchyCard<T> card : leavingCards) {
            drawConnector(card, x, y, settled);
        }
        scroll();
    }

    private Point2D originOf(Frame place) {
        return originOf(place, getWidth(), getHeight());
    }

    // As far as it is known now: a view with more room than it needs keeps that, any other one
    // becomes as large as the hierarchy.
    private Point2D originAtEnd() {
        double width = snapSizeX(endFrame.width());
        double height = snapSizeY(endFrame.height());
        return originOf(endFrame, getWidth() > snapSizeX(frame.width()) ? Math.max(getWidth(), width) : width,
                getHeight() > snapSizeY(frame.height()) ? Math.max(getHeight(), height) : height);
    }

    private Point2D originOf(Frame place, double width, double height) {
        return new Point2D(place.alignX() * (width - snapSizeX(place.width())),
                place.alignY() * (height - snapSizeY(place.height())));
    }

    private void placeCell(HierarchyCard<T> card, double x, double y, boolean settled) {
        RXHierarchyCell<T> cell = card.cell();
        double left = x + card.pose().x() - card.width() / 2.0;
        double top = y + card.pose().y() - card.height() / 2.0;
        // Rounding every frame would make a slow movement jerk from pixel to pixel.
        cell.resizeRelocate(settled ? snapPositionX(left) : left, settled ? snapPositionY(top) : top,
                card.width(), card.height());
        cell.setOpacity(card.pose().opacity());
        // What comes and goes does so behind the cards that stay.
        cell.setViewOrder(card.pose().opacity() < 1.0 ? COMING_AND_GOING : 0.0);
    }

    // ==================== Connectors ====================

    private void drawConnector(HierarchyCard<T> card, double x, double y, boolean settled) {
        HierarchyConnector connector = card.connector();
        List<HierarchyCard<T>> children = card.children();
        connector.setVisible(!children.isEmpty());
        if (children.isEmpty()) {
            return;
        }
        Growth growth = connectorGrowth;
        double start = growth.along(x + card.pose().x(), y + card.pose().y())
                + growth.length(card.width(), card.height()) / 2.0;
        double[] across = new double[children.size()];
        double[] along = new double[children.size()];
        double edge = 0.0;
        double weights = 0.0;
        double opacity = 0.0;
        for (int i = 0; i < across.length; i++) {
            HierarchyCard<T> child = children.get(i);
            double childX = x + child.pose().x();
            double childY = y + child.pose().y();
            across[i] = alignAcross(growth, growth.across(childX, childY), connector, settled);
            along[i] = growth.along(childX, childY) - growth.length(child.width(), child.height()) / 2.0;
            // A card that comes out of its parent or goes back into it must not take the bar along.
            double weight = Math.pow(child.pose().opacity(), 3.0) + SMALLEST_WEIGHT;
            // Seen from the edge of the level, the lines of all parents turn at the same place.
            edge += weight * (along[i] - child.pose().inset());
            weights += weight;
            opacity = Math.max(opacity, child.pose().opacity());
        }
        edge /= weights;
        double room = Math.min(levelGap(growth), Math.max(0.0, edge - start)) / 2.0;
        double bar = edge - room;
        for (int i = 0; i < along.length; i++) {
            along[i] = Math.max(along[i], bar);
        }
        double trunk = alignAcross(growth, growth.across(x + card.pose().x(), y + card.pose().y()), connector, settled);
        connector.draw(growth, trunk, start, alignAlong(growth, bar, connector, settled), across, along,
                Math.min(gapOrNone(view.getConnectorRadius()), room));
        connector.setOpacity(opacity * card.pose().opacity() * connectorOpacity);
    }

    // A line of whole pixels covers them exactly when its edges lie between two of them.
    private double alignAcross(Growth growth, double across, HierarchyConnector connector, boolean settled) {
        double half = connector.getStrokeWidth() / 2.0;
        if (!settled) {
            return across;
        }
        return (growth.isVertical() ? snapPositionX(across - half) : snapPositionY(across - half)) + half;
    }

    private double alignAlong(Growth growth, double along, HierarchyConnector connector, boolean settled) {
        double half = connector.getStrokeWidth() / 2.0;
        if (!settled) {
            return along;
        }
        double sign = growth.isReversed() ? -1.0 : 1.0;
        double place = sign * along - half;
        return sign * ((growth.isVertical() ? snapPositionY(place) : snapPositionX(place)) + half);
    }

    // ==================== Scrolling ====================

    /**
     * A card that is kept in its place on the screen, or brought to another one, by scrolling
     * whatever the view is in.
     */
    private final class Anchor {

        private final TreeItem<T> item;
        private final SurroundingViewport viewport;
        private final Point2D from;
        private final Point2D to;
        private final double startProgress;
        // Whether the card was asked for and is on its way into view.
        private final boolean arriving;
        private Object position;

        private Anchor(TreeItem<T> item, SurroundingViewport viewport, Point2D from, Point2D to, double startProgress,
                       boolean arriving) {
            this.item = item;
            this.viewport = viewport;
            this.from = from;
            this.to = to;
            this.startProgress = startProgress;
            this.arriving = arriving;
            position = viewport.position();
        }

        private boolean isScrolledByOthers() {
            return !Objects.equals(viewport.position(), position);
        }

        private void hold(HierarchyCard<T> card) {
            double done = progress() >= 1.0 ? 1.0 : (progress() - startProgress) / (1.0 - startProgress);
            Point2D wanted = from.interpolate(to, RXMath.clamp(done, 0.0, 1.0));
            viewport.move(HierarchyContent.this, placeOf(card, viewport), wanted);
            position = viewport.position();
            if (timeline != null) {
                holdPrecisely(wanted.subtract(placeOf(card, viewport)));
            }
        }

        // A scroll pane only scrolls by whole pixels, which would make the card tremble.
        private void holdPrecisely(Point2D rest) {
            if (Math.abs(rest.getX()) < 1.0) {
                setTranslateX(rest.getX() / viewport.zoom());
            }
            if (Math.abs(rest.getY()) < 1.0) {
                setTranslateY(rest.getY() / viewport.zoom());
            }
        }
    }

    /**
     * Brings the card of an item into view with the next layout.
     *
     * @param item      the item
     * @param alignment where the card should land
     */
    void reveal(TreeItem<T> item, RXScrollAlignment alignment) {
        revealItem = item;
        revealAlignment = alignment;
        requestFrame();
    }

    /** Stays where it is when the focus is traversed to the view, which is about to happen. */
    void stayDuringTraversal() {
        SurroundingViewport viewport = SurroundingViewport.around(this);
        traversalUndo = viewport == null ? null : viewport.undoingTraversalTo(view);
        requestFrame();
    }

    private void undoTraversal() {
        if (traversalUndo != null) {
            traversalUndo.run();
            traversalUndo = null;
        }
    }

    /** Lets go of what the view was in. */
    void forgetViewport() {
        anchor = null;
        traversalUndo = null;
    }

    // Has to be called before anything changes.
    private void keepInPlace(TreeItem<T> changed) {
        if (anchor != null && anchor.arriving && rows.indexOf(anchor.item) >= 0) {
            return;
        }
        SurroundingViewport viewport = SurroundingViewport.around(this);
        HierarchyCard<T> card = viewport == null ? null : cardToKeep(changed, viewport.visibleIn(this));
        if (card == null || card.pose() == null) {
            anchor = null;
            return;
        }
        Point2D place = placeOf(card, viewport);
        anchor = new Anchor(card.item(), viewport, place, place, 0.0, false);
    }

    // The card of the item that changed, or if the user looks at others, one of those.
    private HierarchyCard<T> cardToKeep(TreeItem<T> changed, Bounds visible) {
        return Stream.concat(Stream.of(shownCard(changed), shownCard(view.getFocusedItem())), shownCards.stream())
                .filter(card -> card != null && rows.indexOf(card.item()) >= 0
                        && card.cell().getBoundsInParent().intersects(visible))
                .findFirst().orElse(null);
    }

    private HierarchyCard<T> shownCard(TreeItem<T> item) {
        HierarchyCard<T> card = item == null ? null : cards.get(item);
        return card == null || !card.isShown() ? null : card;
    }

    // The corner of the card, as its center would move with its size.
    private Point2D placeOf(HierarchyCard<T> card, SurroundingViewport viewport) {
        return viewport.locate(this, card.cell().getLayoutX(), card.cell().getLayoutY());
    }

    private void scroll() {
        setTranslateX(0.0);
        setTranslateY(0.0);
        undoTraversal();
        HierarchyCard<T> kept = anchor == null ? null : shownCard(anchor.item);
        if (kept == null) {
            anchor = null;
        }
        HierarchyCard<T> revealed = shownCard(revealItem);
        revealItem = null;
        if (revealed != null) {
            reveal(revealed, kept);
            kept = revealed;
        }
        if (anchor != null) {
            anchor.hold(kept);
        }
        if (timeline == null) {
            anchor = null;
        }
    }

    // The card goes from where it is to where it would end up, corrected by as much as is needed.
    private void reveal(HierarchyCard<T> card, HierarchyCard<T> kept) {
        SurroundingViewport viewport = SurroundingViewport.around(this);
        if (viewport == null) {
            return;
        }
        Point2D from = placeOf(card, viewport);
        Point2D rest = kept == null ? from.add(viewport.scale(card.corner(card.pose()), card.corner(card.end())))
                : anchor.to.add(viewport.scale(kept.corner(kept.end()), card.corner(card.end())));
        Point2D to = new Point2D(
                align(rest.getX(), card.width() * viewport.zoom(), viewport.width(), revealAlignment),
                align(rest.getY(), card.height() * viewport.zoom(), viewport.height(), revealAlignment));
        anchor = new Anchor(card.item(), viewport, from, to, progress(), true);
    }

    private static double align(double place, double size, double room, RXScrollAlignment alignment) {
        double margin = Math.max(0.0, Math.min(REVEAL_MARGIN, (room - size) / 2.0));
        return switch (alignment) {
            case START -> margin;
            case CENTER -> (room - size) / 2.0;
            case END -> room - size - margin;
            // What does not fit shows its beginning.
            case NEAREST -> size > room ? 0.0 : RXMath.clamp(place, margin, room - size - margin);
        };
    }
}
