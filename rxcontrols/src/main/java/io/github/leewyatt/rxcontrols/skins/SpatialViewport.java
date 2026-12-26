package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXScrollAlignment;
import io.github.leewyatt.rxcontrols.RXScrollAxis;
import io.github.leewyatt.rxcontrols.RXScrollBoundaryPolicy;
import io.github.leewyatt.rxcontrols.RXSmoothScrollOptions;
import io.github.leewyatt.rxcontrols.RXSpatialCell;
import io.github.leewyatt.rxcontrols.RXSpatialView;
import io.github.leewyatt.rxcontrols.internal.SpatialViewAccess;
import io.github.leewyatt.rxcontrols.internal.smooth.SmoothScrollEngine;
import io.github.leewyatt.rxcontrols.internal.spatial.SpatialGeometry;
import io.github.leewyatt.rxcontrols.internal.spatial.SpatialScroll;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import javafx.beans.value.ChangeListener;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.WeakListChangeListener;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.NodeOrientation;
import javafx.geometry.Orientation;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;
import javafx.util.Callback;
import javafx.util.Duration;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The visible part of an {@link RXSpatialView}: copies the rectangles of the items, finds those
 * in and near the visible area and keeps a cell for each of them.
 *
 * <p>A change of the list only moves the cells to the new indices of their items. Everything
 * else, all calls of {@code updateItem} included, happens in the next layout pass, so any number
 * of changes before it costs one pass, and application code never runs between two changes.
 *
 * <p>Cells are moved together by moving their parent. Application code called during a pass may
 * change the list; the pass then ends early with all cells accounted for, and the next one
 * completes it.
 *
 * @param <T> the item type
 */
final class SpatialViewport<T> extends Region {

    // ==================== Constants ====================

    // Cells this far outside are ready before they come into view.
    private static final double BUFFER = 200;
    private static final int MIN_IDLE_CELLS = 32;
    // Node.localToScene goes through float, which is coarse for large layout coordinates.
    private static final double MAX_ORIGIN_DISTANCE = 1_000_000;

    /** An item and the cell that stands for it. */
    static final class Entry<T> {
        private final RXSpatialCell<T> cell;
        private T item;
        // -1 once the item is gone and the cell waits to be released.
        private int index;
        // updateItem has to be called, for another item or for changed fields.
        private boolean stale;

        private Entry(RXSpatialCell<T> cell, T item, int index) {
            this.cell = cell;
            this.item = item;
            this.index = index;
        }

        int getIndex() {
            return index;
        }
    }

    /** Shows the text of an item when there is no cell factory. */
    private static final class TextCell<T> extends RXSpatialCell<T> {
        @Override
        protected void updateItem(T item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty || item == null ? null : item.toString());
        }
    }

    // ==================== State ====================

    private final RXSpatialView<T> control;
    private final Runnable itemsAction;

    private final Pane contentWrapper = new Pane();
    private final Pane content = new Pane();
    private final Rectangle clip = new Rectangle();
    private final ScrollBar horizontalBar = new ScrollBar();
    private final ScrollBar verticalBar = new ScrollBar();
    private final Region corner = new Region();
    private boolean adjustingBars;
    // The size of the visible area, without the scroll bars.
    private double viewWidth;
    private double viewHeight;

    private final SpatialGeometry geometry = new SpatialGeometry();
    private boolean geometryStale = true;
    private final BitSet staleRows = new BitSet();

    private List<Entry<T>> active = new ArrayList<>();
    private final List<Entry<T>> retired = new ArrayList<>();
    private final Deque<RXSpatialCell<T>> idle = new ArrayDeque<>();
    private boolean cellsStale;
    private boolean orderStale;
    // The focused cell is outside the visible area and stays only for its focus.
    private boolean keptForFocus;

    private double originX;
    private double originY;

    // The area of the last pass that the view can be moved over, null without any position.
    private Rectangle2D world;
    private final SmoothScrollEngine scrollEngine = new SmoothScrollEngine(new SpatialScrollable(this));
    private boolean pointerDown;
    private boolean revealFocus;

    // Raised by every change of the list and on disposal: a running pass has to end then.
    private int version;

    private ObservableList<T> items;
    private final ListChangeListener<T> itemsListener = this::onItemsChanged;
    private final WeakListChangeListener<T> weakItemsListener = new WeakListChangeListener<>(itemsListener);
    private Scene scene;
    private final ChangeListener<Node> focusListener = (observable, old, owner) -> {
        // A press can focus a control that is partly visible. Moving it away from the pointer
        // before the release would lose the click.
        revealFocus = !pointerDown && focusedCell() != null;
        if (revealFocus || keptForFocus) {
            requestLayout();
        }
    };

    /**
     * Creates the viewport of a view. It is empty until {@link #attachItems()} is called.
     *
     * @param control     the spatial view
     * @param itemsAction run after every change of the list
     */
    SpatialViewport(RXSpatialView<T> control, Runnable itemsAction) {
        this.control = control;
        this.itemsAction = itemsAction;
        getStyleClass().add("viewport");
        // A layout root: moving the view lays out neither the control nor its parents, and a
        // request made during a layout pass is not lost.
        setManaged(false);
        setPickOnBounds(true);

        contentWrapper.getStyleClass().add("content-wrapper");
        contentWrapper.setManaged(false);
        contentWrapper.setPickOnBounds(false);
        contentWrapper.setClip(clip);
        content.getStyleClass().add("content");
        content.setManaged(false);
        content.setPickOnBounds(false);
        contentWrapper.getChildren().add(content);
        // The world is not mirrored in a right-to-left scene, only the cells are.
        contentWrapper.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        horizontalBar.setNodeOrientation(NodeOrientation.LEFT_TO_RIGHT);
        verticalBar.setOrientation(Orientation.VERTICAL);
        for (ScrollBar bar : List.of(horizontalBar, verticalBar)) {
            bar.setManaged(false);
            bar.setUnitIncrement(SpatialScrollable.UNIT_INCREMENT);
            bar.valueProperty().addListener((observable, old, value) -> barMoved(bar));
        }
        corner.getStyleClass().add("corner");
        corner.setManaged(false);
        // Like the bars beside it: missing one of their buttons is not a press beside the cards.
        corner.addEventHandler(MouseEvent.MOUSE_PRESSED, MouseEvent::consume);
        getChildren().addAll(contentWrapper, horizontalBar, verticalBar, corner);

        observeScene();
    }

    /**
     * Empties all cells and stops following the list. A focused cell hands the focus to the
     * control before.
     */
    void dispose() {
        version++;
        scrollEngine.dispose();
        if (items != null) {
            items.removeListener(weakItemsListener);
        }
        retireAll();
        while (!retired.isEmpty()) {
            release(retired.remove(retired.size() - 1));
        }
        if (scene != null) {
            scene.focusOwnerProperty().removeListener(focusListener);
            scene = null;
        }
        idle.clear();
        content.getChildren().clear();
        contentWrapper.setClip(null);
    }

    // ==================== Changes from the control ====================

    /** Follows the focus in the scene the control is in now. */
    void observeScene() {
        if (scene != null) {
            scene.focusOwnerProperty().removeListener(focusListener);
        }
        scene = control.getScene();
        if (scene != null) {
            scene.focusOwnerProperty().addListener(focusListener);
        }
        requestLayout();
    }

    /** Reads all rectangles again in the next pass. */
    void invalidateGeometry() {
        geometryStale = true;
        requestLayout();
    }

    /** Replaces all cells in the next pass. */
    void invalidateCells() {
        cellsStale = true;
        requestLayout();
    }

    /** Snaps everything again after the render scale of the window has changed. */
    void renderScaleChanged() {
        VirtualViewportBase.requestLayoutBranch(horizontalBar);
        VirtualViewportBase.requestLayoutBranch(verticalBar);
        requestLayout();
    }

    /** Returns whether there is nothing in the list. */
    boolean isEmpty() {
        return items == null || items.isEmpty();
    }

    // ==================== List changes ====================

    /** Follows another list, as if its items had replaced those of the old one. */
    void attachItems() {
        if (items != null && items == control.getItems()) {
            // A bound ListProperty also reports the changes inside of its list.
            return;
        }
        version++;
        if (items != null) {
            items.removeListener(weakItemsListener);
        }
        items = control.getItems();
        if (items != null) {
            items.addListener(weakItemsListener);
        }
        geometryStale = true;
        retireAll();
        BitSet added = new BitSet();
        added.set(0, items == null ? 0 : items.size());
        adopt(added, new HashMap<>());
        finishChange();
    }

    private void onItemsChanged(ListChangeListener.Change<? extends T> change) {
        version++;
        BitSet added = new BitSet();
        Map<Integer, Entry<T>> replaced = new HashMap<>();
        while (change.next()) {
            int from = change.getFrom();
            int to = change.getTo();
            if (change.wasPermutated()) {
                for (Entry<T> entry : active) {
                    if (entry.index >= from && entry.index < to) {
                        entry.index = change.getPermutation(entry.index);
                    }
                }
                geometryStale = true;
                orderStale = true;
            } else if (change.wasUpdated()) {
                staleRows.set(from, to);
                for (Entry<T> entry : active) {
                    if (entry.index >= from && entry.index < to) {
                        entry.stale = true;
                    }
                }
            } else {
                shift(from, change.getRemovedSize(), change.getAddedSize(), replaced);
                added.set(from, to);
            }
        }
        adopt(added, replaced);
        finishChange();
    }

    private void shift(int from, int removedSize, int addedSize, Map<Integer, Entry<T>> replaced) {
        List<Entry<T>> kept = new ArrayList<>(active.size());
        for (Entry<T> entry : active) {
            if (entry.index >= from && entry.index < from + removedSize) {
                if (removedSize == 1 && addedSize == 1) {
                    replaced.put(from, entry);
                }
                retire(entry);
            } else {
                if (entry.index >= from) {
                    entry.index += addedSize - removedSize;
                }
                kept.add(entry);
            }
        }
        active = kept;
        if (removedSize == addedSize) {
            staleRows.set(from, from + addedSize);
        } else {
            geometryStale = true;
        }
    }

    /**
     * Gives the cells of removed items to the added items they are recognized as. Without a key
     * factory, an item that replaced a single other one gets its cell even if it is not
     * recognized, as in a list.
     */
    private void adopt(BitSet added, Map<Integer, Entry<T>> replaced) {
        if (retired.isEmpty() || added.isEmpty()) {
            return;
        }
        Function<T, Object> keyFactory = control.getItemKeyFactory();
        Map<Object, Entry<T>> known = new HashMap<>();
        for (Entry<T> entry : retired) {
            Object key = keyOf(keyFactory, entry.item);
            if (key != null) {
                known.putIfAbsent(key, entry);
            }
        }
        for (int i = added.nextSetBit(0); i >= 0 && !known.isEmpty(); i = added.nextSetBit(i + 1)) {
            T item = items.get(i);
            Object key = keyOf(keyFactory, item);
            Entry<T> entry = key == null ? null : known.remove(key);
            if (entry != null) {
                entry.item = item;
                entry.index = i;
                replaced.remove(i);
            }
        }
        if (keyFactory == null) {
            replaced.forEach((index, entry) -> {
                if (entry.index < 0) {
                    entry.item = items.get(index);
                    entry.index = index;
                }
            });
        }
        for (Entry<T> entry : retired) {
            if (entry.index >= 0) {
                entry.stale = true;
                active.add(entry);
            }
        }
        retired.removeIf(entry -> entry.index >= 0);
        orderStale = true;
    }

    private static <T> Object keyOf(Function<T, Object> keyFactory, T item) {
        return keyFactory == null || item == null ? item : keyFactory.apply(item);
    }

    private void retire(Entry<T> entry) {
        entry.index = -1;
        retired.add(entry);
    }

    private void retireAll() {
        active.forEach(this::retire);
        active = new ArrayList<>();
    }

    private void finishChange() {
        requestLayout();
        // Handlers that run before the next pass, such as a second click, need the new index.
        List<Entry<T>> entries = new ArrayList<>(active);
        entries.addAll(retired);
        for (Entry<T> entry : entries) {
            entry.cell.updateIndex(entry.index);
        }
        itemsAction.run();
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        int started = version;
        if (cellsStale) {
            retireAll();
            if (!releaseRetired(started)) {
                return;
            }
            idle.clear();
            content.getChildren().clear();
            cellsStale = false;
        }
        readGeometry();
        if (isInterrupted(started)) {
            return;
        }
        updateWorld();
        layoutBars();
        contentWrapper.resizeRelocate(0, 0, viewWidth, viewHeight);
        clip.setWidth(viewWidth);
        clip.setHeight(viewHeight);
        Rectangle2D visible = Rectangle2D.EMPTY;
        if (viewWidth > 0 && viewHeight > 0) {
            visible = moveView();
            moveContent(visible);
            updateBar(horizontalBar);
            updateBar(verticalBar);
        }
        if (fill(visible, started)) {
            // Last, because the listeners may change the list or move the view again.
            SpatialViewAccess.setVisibleBounds(control, visible);
        }
    }

    private boolean isInterrupted(int started) {
        return version != started;
    }

    private void readGeometry() {
        int size = items == null ? 0 : items.size();
        if (SpatialViewAccess.takeRefreshAll(control)) {
            geometryStale = true;
            active.forEach(entry -> entry.stale = true);
        }
        Set<Object> refreshed = SpatialViewAccess.takeRefreshedItems(control);
        if (!refreshed.isEmpty()) {
            for (int i = 0; i < size; i++) {
                if (refreshed.contains(items.get(i))) {
                    staleRows.set(i);
                }
            }
            for (Entry<T> entry : active) {
                if (refreshed.contains(entry.item)) {
                    entry.stale = true;
                }
            }
        }
        // Cleared first: the factory is allowed to be replaced while it runs.
        boolean all = geometryStale;
        geometryStale = false;
        Callback<T, Rectangle2D> factory = control.getItemBoundsFactory();
        if (all) {
            geometry.reset(size);
            if (factory != null) {
                for (int i = 0; i < size; i++) {
                    readBounds(factory, i);
                }
            }
        } else if (factory != null) {
            for (int i = staleRows.nextSetBit(0); i >= 0; i = staleRows.nextSetBit(i + 1)) {
                readBounds(factory, i);
            }
        }
        staleRows.clear();
    }

    private void readBounds(Callback<T, Rectangle2D> factory, int index) {
        T item = items.get(index);
        geometry.set(index, item == null ? null : factory.call(item));
    }

    // ==================== Scroll bars ====================

    /**
     * Shows the scroll bars that are needed. They take their room from the visible area, so one
     * of them can make the other one necessary.
     */
    private void layoutBars() {
        double width = getWidth();
        double height = getHeight();
        double barWidth = snapSizeX(verticalBar.prefWidth(-1));
        double barHeight = snapSizeY(horizontalBar.prefHeight(-1));
        boolean horizontal = world != null && world.getWidth() > width;
        boolean vertical = world != null && world.getHeight() > (horizontal ? height - barHeight : height);
        horizontal |= vertical && world.getWidth() > width - barWidth;
        viewWidth = Math.max(0, vertical ? width - barWidth : width);
        viewHeight = Math.max(0, horizontal ? height - barHeight : height);
        horizontalBar.setVisible(horizontal);
        verticalBar.setVisible(vertical);
        corner.setVisible(horizontal && vertical);
        horizontalBar.resizeRelocate(0, viewHeight, viewWidth, barHeight);
        verticalBar.resizeRelocate(viewWidth, 0, barWidth, viewHeight);
        corner.resizeRelocate(viewWidth, viewHeight, barWidth, barHeight);
    }

    private void updateBar(ScrollBar bar) {
        double max = maxOffset(bar.getOrientation());
        if (max == 0) {
            return;
        }
        double span = bar.getOrientation() == Orientation.HORIZONTAL ? viewWidth : viewHeight;
        adjustingBars = true;
        bar.setMax(max);
        // The visible share of the world, on the scale of the offsets.
        bar.setVisibleAmount(max * span / (span + max));
        bar.setBlockIncrement(span);
        bar.setValue(offset(bar.getOrientation()));
        adjustingBars = false;
    }

    private void barMoved(ScrollBar bar) {
        if (!adjustingBars) {
            scrollEngine.stop();
            setOffset(bar.getOrientation(), bar.getValue());
        }
    }

    // ==================== Position ====================

    /** Returns the height of the visible area. */
    double getViewHeight() {
        return viewHeight;
    }

    /** Converts a point of the scene into one of the visible area, from its top left corner. */
    Point2D toView(double sceneX, double sceneY) {
        return contentWrapper.sceneToLocal(sceneX, sceneY);
    }

    /** Returns the distance of the view from the left or the top edge of the world. */
    double offset(Orientation axis) {
        if (world == null) {
            return 0;
        }
        return axis == Orientation.HORIZONTAL ? SpatialViewAccess.viewX(control) - world.getMinX()
                : SpatialViewAccess.viewY(control) - world.getMinY();
    }

    /** Returns the largest offset, 0 when the view cannot be moved on the axis. */
    double maxOffset(Orientation axis) {
        if (world == null) {
            return 0;
        }
        return Math.max(0, axis == Orientation.HORIZONTAL ? world.getWidth() - viewWidth
                : world.getHeight() - viewHeight);
    }

    /** Moves the view on one axis, as far as the edges of the world allow. */
    void setOffset(Orientation axis, double offset) {
        double max = maxOffset(axis);
        if (max == 0) {
            return;
        }
        double allowed = RXMath.clamp(offset, 0, max);
        if (axis == Orientation.HORIZONTAL) {
            SpatialViewAccess.setViewPosition(control, world.getMinX() + allowed, SpatialViewAccess.viewY(control));
        } else {
            SpatialViewAccess.setViewPosition(control, SpatialViewAccess.viewX(control), world.getMinY() + allowed);
        }
        requestLayout();
    }

    /** Moves the view with the pointer. */
    void moveBy(double deltaX, double deltaY) {
        setOffset(Orientation.HORIZONTAL, offset(Orientation.HORIZONTAL) + deltaX);
        setOffset(Orientation.VERTICAL, offset(Orientation.VERTICAL) + deltaY);
    }

    /**
     * Moves the view on one axis with the keyboard.
     *
     * @param axis     the axis
     * @param pixels   the new offset, or the distance to move
     * @param relative whether {@code pixels} is a distance
     * @return whether the view can be moved on the axis at all
     */
    boolean glide(Orientation axis, double pixels, boolean relative) {
        if (maxOffset(axis) == 0) {
            return false;
        }
        scrollEngine.scroll(axis, pixels, relative, control.isSmoothScrolling()
                ? RXSmoothScrollOptions.DEFAULT_DURATION : Duration.ZERO, null);
        return true;
    }

    /** Moves the view with the wheel or a trackpad. */
    void scroll(ScrollEvent event) {
        if (control.isDisabled() || event.isShortcutDown()) {
            return;
        }
        // A touch drag follows the finger; only wheel and trackpad distances are scaled.
        boolean direct = event.isDirect();
        if (scrollEngine.handleScroll(event, RXScrollAxis.BOTH, RXSmoothScrollOptions.DEFAULT_DURATION, null,
                direct ? 1 : control.getWheelMultiplier(), control.getSmoothScrollMode(),
                RXScrollBoundaryPolicy.CHAIN, true, false, control.isSmoothScrolling() && !direct, true)) {
            event.consume();
        }
    }

    /** Stops a scroll that is still moving the view. */
    void stopScrolling() {
        scrollEngine.holdStill();
    }

    /** Sets whether a mouse button is down. The view does not follow the focus meanwhile. */
    void setPointerDown(boolean value) {
        pointerDown = value;
    }

    private void updateWorld() {
        Rectangle2D previous = world;
        Rectangle2D bounds = control.getWorldBounds();
        world = SpatialGeometry.isUsable(bounds) ? bounds : geometry.union();
        if (world == null) {
            scrollEngine.stop();
        } else if (previous != null) {
            // The engine counts from the edges of the world, which may have moved.
            scrollEngine.shiftHorizontalBy(previous.getMinX() - world.getMinX());
            scrollEngine.shiftVerticalBy(previous.getMinY() - world.getMinY());
        }
    }

    /**
     * Carries out the scroll request, if there is one, and keeps the view inside the world.
     *
     * @return the visible area
     */
    private Rectangle2D moveView() {
        double width = viewWidth;
        double height = viewHeight;
        double x = SpatialViewAccess.viewX(control);
        double y = SpatialViewAccess.viewY(control);
        if (Double.isNaN(x)) {
            x = world == null ? 0 : world.getMinX();
            y = world == null ? 0 : world.getMinY();
        }
        SpatialScroll scroll = SpatialViewAccess.takeScroll(control);
        Entry<T> focused = revealFocus ? focusedEntry() : null;
        revealFocus = false;
        boolean centered = scroll != null && scroll.center() != null;
        if (centered) {
            x = scroll.center().getX() - width / 2;
            y = scroll.center().getY() - height / 2;
        }
        if (world == null) {
            // The view stays there until there are items again.
            if (centered) {
                SpatialViewAccess.setViewPosition(control, x, y);
            }
            return new Rectangle2D(x, y, width, height);
        }
        if (scroll != null) {
            scrollEngine.stop();
            if (!centered && geometry.isPlaced(scroll.index())) {
                int i = scroll.index();
                x = align(scroll.alignment(), x, width, geometry.minX(i), geometry.maxX(i));
                y = align(scroll.alignment(), y, height, geometry.minY(i), geometry.maxY(i));
            }
            x = clamp(x, width, world.getMinX(), world.getWidth()) + scroll.deltaX();
            y = clamp(y, height, world.getMinY(), world.getHeight()) + scroll.deltaY();
        } else if (focused != null && geometry.isPlaced(focused.index)) {
            int i = focused.index;
            Bounds owner = focusOwnerBounds();
            double toX = reveal(x, width, geometry.minX(i), geometry.maxX(i), owner.getMinX(), owner.getMaxX());
            double toY = reveal(y, height, geometry.minY(i), geometry.maxY(i), owner.getMinY(), owner.getMaxY());
            if (toX != x || toY != y) {
                scrollEngine.stop();
                x = toX;
                y = toY;
            }
        }
        x = clamp(x, width, world.getMinX(), world.getWidth());
        y = clamp(y, height, world.getMinY(), world.getHeight());
        SpatialViewAccess.setViewPosition(control, x, y);
        return new Rectangle2D(x, y, width, height);
    }

    /** Centers a world smaller than the view, otherwise keeps the view inside the world. */
    private static double clamp(double position, double span, double worldMin, double worldSize) {
        return worldSize <= span ? worldMin + (worldSize - span) / 2
                : RXMath.clamp(position, worldMin, worldMin + worldSize - span);
    }

    private static double align(RXScrollAlignment alignment, double position, double span, double min, double max) {
        return switch (alignment) {
            case START -> min;
            case CENTER -> (min + max - span) / 2;
            case END -> max - span;
            // Between these two positions the target is inside the view or fills it.
            case NEAREST -> RXMath.clamp(position, Math.min(min, max - span), Math.max(min, max - span));
        };
    }

    /** Shows the whole cell where it fits, otherwise the focus owner inside of it. */
    private static double reveal(double position, double span, double cellMin, double cellMax,
                                 double ownerMin, double ownerMax) {
        return cellMax - cellMin <= span ? align(RXScrollAlignment.NEAREST, position, span, cellMin, cellMax)
                : align(RXScrollAlignment.NEAREST, position, span, cellMin + ownerMin, cellMin + ownerMax);
    }

    private void moveContent(Rectangle2D visible) {
        if (Math.abs(visible.getMinX() - originX) > MAX_ORIGIN_DISTANCE
                || Math.abs(visible.getMinY() - originY) > MAX_ORIGIN_DISTANCE) {
            originX = Math.rint(visible.getMinX());
            originY = Math.rint(visible.getMinY());
        }
        content.relocate(snapPositionX(originX - visible.getMinX()), snapPositionY(originY - visible.getMinY()));
    }

    // ==================== Cells ====================

    /**
     * Gives every item in or near the visible area a cell.
     *
     * @return {@code false} when application code interrupted the pass
     */
    private boolean fill(Rectangle2D visible, int started) {
        int[] found = visible.getWidth() <= 0 ? new int[0]
                : geometry.find(visible.getMinX() - BUFFER, visible.getMinY() - BUFFER,
                        visible.getMaxX() + BUFFER, visible.getMaxY() + BUFFER);
        int[] missing = keepOnly(found);
        if (!releaseRetired(started)) {
            return false;
        }
        for (Entry<T> entry : active) {
            if (entry.stale) {
                show(entry);
            } else if (entry.cell.isSelected() != isSelected(entry)) {
                entry.cell.updateSelected(isSelected(entry));
                entry.cell.applyCss();
            }
            if (isInterrupted(started)) {
                return false;
            }
        }
        for (int index : missing) {
            RXSpatialCell<T> cell = idle.poll();
            if (cell == null) {
                cell = createCell();
                if (isInterrupted(started)) {
                    return false;
                }
                content.getChildren().add(cell);
            }
            Entry<T> entry = new Entry<>(cell, items.get(index), index);
            active.add(entry);
            orderStale = true;
            show(entry);
            if (isInterrupted(started)) {
                return false;
            }
        }
        placeCells(visible);
        trimIdle();
        if (orderStale) {
            sortCells();
        }
        return true;
    }

    /**
     * Retires the cells of all other items, except the one that holds the focus.
     *
     * @param found the indices that need a cell, in ascending order
     * @return those of them that have none yet
     */
    private int[] keepOnly(int[] found) {
        BitSet missing = new BitSet();
        for (int index : found) {
            missing.set(index);
        }
        Entry<T> focused = focusedEntry();
        List<Entry<T>> entries = active;
        active = new ArrayList<>(found.length + 1);
        for (Entry<T> entry : entries) {
            if (missing.get(entry.index)) {
                missing.clear(entry.index);
                active.add(entry);
            } else if (entry == focused && geometry.isPlaced(entry.index)) {
                active.add(entry);
            } else {
                retire(entry);
            }
        }
        return missing.stream().toArray();
    }

    private boolean releaseRetired(int started) {
        while (!retired.isEmpty()) {
            release(retired.remove(retired.size() - 1));
            if (isInterrupted(started)) {
                return false;
            }
        }
        return true;
    }

    private void release(Entry<T> entry) {
        RXSpatialCell<T> cell = entry.cell;
        if (focusedCell() == cell) {
            // An editor that saves on losing the focus still finds its item in the cell.
            control.requestFocus();
        }
        cell.setVisible(false);
        SpatialViewAccess.clearCell(cell);
        // The skin remembers the entry of the last press.
        entry.item = null;
        idle.push(cell);
    }

    private void show(Entry<T> entry) {
        entry.stale = false;
        entry.cell.updateIndex(entry.index);
        SpatialViewAccess.showItem(entry.cell, entry.item);
        entry.cell.updateSelected(isSelected(entry));
        // The styles of this frame were resolved before the layout pass.
        entry.cell.applyCss();
    }

    private RXSpatialCell<T> createCell() {
        Callback<RXSpatialView<T>, RXSpatialCell<T>> factory = control.getCellFactory();
        RXSpatialCell<T> cell = factory == null ? new TextCell<>() : factory.call(control);
        cell.setManaged(false);
        SpatialViewAccess.attachCell(cell, control);
        return cell;
    }

    private void placeCells(Rectangle2D visible) {
        Entry<T> focused = focusedEntry();
        NodeOrientation orientation = control.getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT
                ? NodeOrientation.RIGHT_TO_LEFT : NodeOrientation.INHERIT;
        keptForFocus = false;
        for (Entry<T> entry : active) {
            int i = entry.index;
            // Both edges are snapped, so items that touch have no gap between them.
            double x = snapPositionX(geometry.minX(i) - originX);
            double y = snapPositionY(geometry.minY(i) - originY);
            entry.cell.setNodeOrientation(orientation);
            entry.cell.resizeRelocate(x, y, snapPositionX(geometry.maxX(i) - originX) - x,
                    snapPositionY(geometry.maxY(i) - originY) - y);
            boolean inView = geometry.intersects(i, visible.getMinX(), visible.getMinY(),
                    visible.getMaxX(), visible.getMaxY());
            // Hiding the cell that holds the focus would take the focus away from it.
            entry.cell.setVisible(inView || entry == focused);
            keptForFocus |= entry == focused && !inView;
        }
    }

    private void trimIdle() {
        int limit = Math.max(MIN_IDLE_CELLS, active.size());
        if (idle.size() > limit) {
            List<Node> surplus = new ArrayList<>();
            while (idle.size() > limit) {
                surplus.add(idle.pollLast());
            }
            content.getChildren().removeAll(surplus);
        }
    }

    /** Puts the cells into the order of the list, which draws, picks and traverses them in it. */
    private void sortCells() {
        orderStale = false;
        active.sort(Comparator.comparingInt(entry -> entry.index));
        List<Node> cells = new ArrayList<>(idle);
        for (Entry<T> entry : active) {
            cells.add(entry.cell);
        }
        if (!cells.equals(content.getChildren())) {
            content.getChildren().setAll(cells);
        }
    }

    // ==================== Selection ====================

    private boolean isSelected(Entry<T> entry) {
        MultipleSelectionModel<T> model = control.getSelectionModel();
        return model != null && model.isSelected(entry.index);
    }

    /** Returns the item and the cell a node belongs to, or {@code null}. */
    Entry<T> entryAt(Node node) {
        return entryOf(cellAround(node));
    }

    // ==================== Focus ====================

    private Entry<T> focusedEntry() {
        return entryOf(focusedCell());
    }

    private Entry<T> entryOf(Node cell) {
        for (Entry<T> entry : active) {
            if (entry.cell == cell) {
                return entry;
            }
        }
        return null;
    }

    /** Returns the bounds of the focus owner, measured from the top left corner of its cell. */
    private Bounds focusOwnerBounds() {
        Node node = scene.getFocusOwner();
        Bounds bounds = node.getBoundsInParent();
        while (node.getParent() != content) {
            node = node.getParent();
            bounds = node.localToParent(bounds);
        }
        return new BoundingBox(bounds.getMinX() - node.getLayoutX(), bounds.getMinY() - node.getLayoutY(),
                bounds.getWidth(), bounds.getHeight());
    }

    /** Returns the cell with the focus owner inside, or {@code null}. */
    private Node focusedCell() {
        return scene == null ? null : cellAround(scene.getFocusOwner());
    }

    private Node cellAround(Node node) {
        Node cell = node;
        while (cell != null && cell.getParent() != content) {
            cell = cell.getParent();
        }
        return cell;
    }
}
