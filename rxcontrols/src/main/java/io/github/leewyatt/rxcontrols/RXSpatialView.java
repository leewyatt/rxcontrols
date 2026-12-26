package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.SpatialViewAccess;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.spatial.SpatialScroll;
import io.github.leewyatt.rxcontrols.skins.RXSpatialViewSkin;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.util.Callback;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Function;

/**
 * Shows the items of a list at their own positions on a two-dimensional plane, with cells
 * only for the items in or near the visible area. Use it as a virtualized canvas for floor
 * plans, seat maps, device walls and other surfaces with far more items than fit on the
 * screen.
 *
 * <p>The application gives every item a rectangle through the
 * {@link #itemBoundsFactoryProperty() itemBoundsFactory} and a look through the
 * {@link #cellFactoryProperty() cellFactory}:
 *
 * <pre>{@code
 * RXSpatialView<Bay> floor = new RXSpatialView<>(bays);
 * floor.setItemBoundsFactory(bay -> new Rectangle2D(bay.x(), bay.y(), 200, 144));
 * floor.setCellFactory(view -> new BayCell());
 * }</pre>
 *
 * <p>Rectangles are given in <em>world coordinates</em>: the application chooses the origin,
 * negative coordinates and overlaps are fine, and one unit is one pixel. The view is moved over
 * the world, which is the {@link #worldBoundsProperty() worldBounds} or, by default, the
 * smallest rectangle around all items. A world smaller than the view is centered.
 *
 * <p>The order of the list is the stacking order: later items are drawn above earlier ones and
 * receive the mouse first where they overlap. It is also the order of the Tab key.
 *
 * <p><strong>Changing items.</strong> Changes of the list are followed by themselves. When a
 * field of an item changes, including its position, call {@link #refresh(Object)}; an item that
 * moves into the visible area this way appears. To replace all items with a new snapshot, set
 * them in one step with {@code getItems().setAll(...)} or {@link #setItems(ObservableList)}, and
 * give the items a {@link #itemKeyFactoryProperty() key}, so that the cells keep what the user
 * is typing or pressing.
 *
 * <p><strong>How many cells.</strong> There is a cell for every item in the visible area and in a
 * margin of 200 pixels around it, however many these are. The number of items in the list hardly
 * matters, the number on one screen does: about a hundred ordinary cards are fine, several
 * hundred may need {@link Node#setCache(boolean) setCache(true)} on the cells, and items too
 * small to read are better combined by the application before they are added to the list.
 *
 * @param <T> the item type
 */
public class RXSpatialView<T> extends Control {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-spatial-view";

    static {
        SpatialViewAccess.install(new SpatialViewAccess.Bridge() {
            @Override
            public double viewX(RXSpatialView<?> view) {
                return view.viewX;
            }

            @Override
            public double viewY(RXSpatialView<?> view) {
                return view.viewY;
            }

            @Override
            public void setViewPosition(RXSpatialView<?> view, double x, double y) {
                view.viewX = x;
                view.viewY = y;
            }

            @Override
            public void setVisibleBounds(RXSpatialView<?> view, Rectangle2D bounds) {
                view.setVisibleBounds(bounds);
            }

            @Override
            public SpatialScroll takeScroll(RXSpatialView<?> view) {
                SpatialScroll scroll = view.pendingScroll;
                view.pendingScroll = null;
                return scroll;
            }

            @Override
            public boolean takeRefreshAll(RXSpatialView<?> view) {
                boolean all = view.refreshAll;
                view.refreshAll = false;
                return all;
            }

            @Override
            public Set<Object> takeRefreshedItems(RXSpatialView<?> view) {
                return view.takeRefreshedItems();
            }

            @Override
            public <T> void attachCell(RXSpatialCell<T> cell, RXSpatialView<T> view) {
                cell.attach(view);
            }

            @Override
            public <T> void showItem(RXSpatialCell<T> cell, T item) {
                cell.show(item);
            }

            @Override
            public void clearCell(RXSpatialCell<?> cell) {
                cell.clear();
            }
        });
    }

    // ==================== Constructors ====================

    /**
     * Creates an empty view.
     */
    public RXSpatialView() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.LIST_VIEW);
        setAccessibleRoleDescription(Translations.text("RXSpatialView.roleDescription"));
        // A Tab stop, because the arrow keys move the visible area.
        setFocusTraversable(true);
    }

    /**
     * Creates a view of the given items.
     *
     * @param items the items, or {@code null} for an empty view
     */
    public RXSpatialView(ObservableList<T> items) {
        this();
        setItems(items);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXSpatialViewSkin<>(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Items ====================

    private final ObjectProperty<ObservableList<T>> items =
            new SimpleObjectProperty<>(this, "items", FXCollections.observableArrayList());

    /**
     * The items shown by the view, from the bottommost to the topmost. A {@code null} list is
     * treated as empty, and a {@code null} item is never shown.
     *
     * <p>To replace all items regularly, for example with the snapshot of a server, set them in
     * one step with {@code setAll} or {@link #setItems(ObservableList)}, not with {@code clear}
     * and {@code addAll}, and set an {@link #itemKeyFactoryProperty() itemKeyFactory}; or change
     * the item objects themselves and call {@link #refresh()}.
     *
     * @return the items property
     */
    public final ObjectProperty<ObservableList<T>> itemsProperty() {
        return items;
    }

    /**
     * Returns the items shown by the view.
     *
     * @return the items, or {@code null}
     */
    public final ObservableList<T> getItems() {
        return items.get();
    }

    /**
     * Sets the items shown by the view. Another list is treated like a replacement of all items
     * in the old one.
     *
     * @param value the items, or {@code null} for an empty view
     */
    public final void setItems(ObservableList<T> value) {
        items.set(value);
    }

    // ==================== Item Bounds Factory ====================

    private final ObjectProperty<Callback<T, Rectangle2D>> itemBoundsFactory =
            new SimpleObjectProperty<>(this, "itemBoundsFactory");

    /**
     * Returns the rectangle of an item in world coordinates. Nothing is shown without a factory,
     * the default.
     *
     * <p>The factory is called on the JavaFX application thread, once for every item and again
     * when the list changes or the item is {@linkplain #refresh(Object) refreshed}, but not
     * while the view moves. It has to be fast and must not change anything. An item for which it
     * returns {@code null}, or a rectangle with a coordinate that is not finite, has no position
     * yet and is not shown; neither is one without a width or height.
     *
     * <p>The view does not measure the cells: give the size the card needs, or an estimate until
     * it is known. Shadows and other parts outside the rectangle appear late at the edges of the
     * view unless the rectangle includes them.
     *
     * @return the item-bounds-factory property
     */
    public final ObjectProperty<Callback<T, Rectangle2D>> itemBoundsFactoryProperty() {
        return itemBoundsFactory;
    }

    /**
     * Returns the item-bounds factory.
     *
     * @return the factory, or {@code null}
     */
    public final Callback<T, Rectangle2D> getItemBoundsFactory() {
        return itemBoundsFactory.get();
    }

    /**
     * Sets the item-bounds factory.
     *
     * @param value the factory, or {@code null} to show nothing
     */
    public final void setItemBoundsFactory(Callback<T, Rectangle2D> value) {
        itemBoundsFactory.set(value);
    }

    // ==================== Item Key Factory ====================

    private final ObjectProperty<Function<T, Object>> itemKeyFactory =
            new SimpleObjectProperty<>(this, "itemKeyFactory");

    /**
     * Returns the key by which a new item object is recognized as one that was there before, for
     * example the id of a device. When items are replaced, a cell stays with its key: a pressed
     * button still fires, and the user can go on typing.
     *
     * <p>A key has to be different for every item in the list and must not change with the state
     * of the item. An item whose key is {@code null} is never taken for another. Another factory
     * is used from the next change of the list on.
     *
     * <p>Without a factory, the default, a cell stays with an item that is
     * {@linkplain Object#equals(Object) equal} to its old one. If there is none and one item was
     * replaced by one other, the cell shows the new item in its place, as in a list: a button
     * pressed at that moment then acts on the new item. This happens with {@code set}, but also
     * when a list of one item gets another one or a filter shows another single item.
     * <strong>Set a factory</strong> when cards have buttons or text fields and the items are
     * replaced by new objects, as with immutable items or regular snapshots.
     *
     * @return the item-key-factory property
     */
    public final ObjectProperty<Function<T, Object>> itemKeyFactoryProperty() {
        return itemKeyFactory;
    }

    /**
     * Returns the item-key factory.
     *
     * @return the factory, or {@code null}
     */
    public final Function<T, Object> getItemKeyFactory() {
        return itemKeyFactory.get();
    }

    /**
     * Sets the item-key factory.
     *
     * @param value the factory, or {@code null} to recognize items by {@code equals}
     */
    public final void setItemKeyFactory(Function<T, Object> value) {
        itemKeyFactory.set(value);
    }

    // ==================== Cell Factory ====================

    private final ObjectProperty<Callback<RXSpatialView<T>, RXSpatialCell<T>>> cellFactory =
            new SimpleObjectProperty<>(this, "cellFactory");

    /**
     * Creates the cells that show the items. It must return a new cell on every call. With
     * {@code null}, the default, a cell shows {@code item.toString()}.
     *
     * @return the cell-factory property
     * @see RXSpatialCell
     */
    public final ObjectProperty<Callback<RXSpatialView<T>, RXSpatialCell<T>>> cellFactoryProperty() {
        return cellFactory;
    }

    /**
     * Returns the cell factory.
     *
     * @return the factory, or {@code null}
     */
    public final Callback<RXSpatialView<T>, RXSpatialCell<T>> getCellFactory() {
        return cellFactory.get();
    }

    /**
     * Sets the cell factory. All cells are created again.
     *
     * @param value the factory, or {@code null} for the default
     */
    public final void setCellFactory(Callback<RXSpatialView<T>, RXSpatialCell<T>> value) {
        cellFactory.set(value);
    }

    // ==================== World Bounds ====================

    private final ObjectProperty<Rectangle2D> worldBounds = new SimpleObjectProperty<>(this, "worldBounds");

    /**
     * The area over which the view can be moved, in world coordinates. With {@code null}, the
     * default, or with a coordinate that is not finite, it is the smallest rectangle around all
     * items.
     *
     * <p>Set it when items at the edge come and go: otherwise removing the outermost item makes
     * the world smaller and can move the view. It only limits the view. Items outside are not cut
     * off; they are shown when they reach into the view.
     *
     * @return the world-bounds property
     */
    public final ObjectProperty<Rectangle2D> worldBoundsProperty() {
        return worldBounds;
    }

    /**
     * Returns the world bounds.
     *
     * @return the world bounds, or {@code null} when they follow the items
     */
    public final Rectangle2D getWorldBounds() {
        return worldBounds.get();
    }

    /**
     * Sets the world bounds.
     *
     * @param value the world bounds, or {@code null} to follow the items
     */
    public final void setWorldBounds(Rectangle2D value) {
        worldBounds.set(value);
    }

    // ==================== Placeholder ====================

    private final ObjectProperty<Node> placeholder = new SimpleObjectProperty<>(this, "placeholder");

    /**
     * Node shown when the list is empty. It is not shown when the list has items and only the
     * visible area is empty. {@code null}, the default, shows nothing.
     *
     * @return the placeholder property
     */
    public final ObjectProperty<Node> placeholderProperty() {
        return placeholder;
    }

    /**
     * Returns the placeholder.
     *
     * @return the placeholder, or {@code null}
     */
    public final Node getPlaceholder() {
        return placeholder.get();
    }

    /**
     * Sets the placeholder.
     *
     * @param value the placeholder, or {@code null} for none
     */
    public final void setPlaceholder(Node value) {
        placeholder.set(value);
    }

    // ==================== Visible Bounds ====================

    // The position outlives the skin. The skin clamps it to the world during layout.
    private double viewX;
    private double viewY;

    private final ReadOnlyObjectWrapper<Rectangle2D> visibleBounds =
            new ReadOnlyObjectWrapper<>(this, "visibleBounds", Rectangle2D.EMPTY);

    /**
     * The visible area in world coordinates. It is updated at the end of a layout pass, after the
     * cells, and is {@link Rectangle2D#EMPTY} before the first one. It includes the margin around
     * a world that is smaller than the view.
     *
     * <p>To draw connections or a grid above the view, listen to this property. A world point
     * {@code p} lies at {@code p.getX() - visibleBounds.getMinX() + insets.getLeft()} in the view,
     * and accordingly on the other axis.
     *
     * @return the read-only visible-bounds property
     */
    public final ReadOnlyObjectProperty<Rectangle2D> visibleBoundsProperty() {
        return visibleBounds.getReadOnlyProperty();
    }

    /**
     * Returns the visible area in world coordinates.
     *
     * @return the visible area, never {@code null}
     */
    public final Rectangle2D getVisibleBounds() {
        return visibleBounds.get();
    }

    private void setVisibleBounds(Rectangle2D value) {
        // An equal rectangle is not a change.
        if (!value.equals(visibleBounds.get())) {
            visibleBounds.set(value);
        }
    }

    // ==================== Refresh ====================

    private final Set<Object> refreshedItems = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean refreshAll;

    /**
     * Shows an item again after a field of it has changed: reads its rectangle and calls
     * {@link RXSpatialCell#updateItem(Object, boolean) updateItem} if it has a cell. An item that
     * moved into the visible area appears, also when the view stands still.
     *
     * <p>Pass the object that is in the list, an equal copy is not found; an object that is not in
     * the list is ignored. The work is done in the next layout pass, once for any number of calls
     * before it. The selection does not change.
     *
     * @param item the item whose fields changed
     */
    public final void refresh(T item) {
        // A skin reads everything when it is installed.
        if (item == null || refreshAll || getSkin() == null) {
            return;
        }
        ObservableList<T> list = getItems();
        refreshedItems.add(item);
        if (list == null || refreshedItems.size() > list.size()) {
            // A view that is not laid out for a long time must not collect removed items.
            refresh();
            return;
        }
        requestUpdate();
    }

    /**
     * Shows all items again after fields of many items have changed. The selection does not
     * change.
     *
     * @see #refresh(Object)
     */
    public final void refresh() {
        if (getSkin() == null) {
            return;
        }
        refreshedItems.clear();
        refreshAll = true;
        requestUpdate();
    }

    private Set<Object> takeRefreshedItems() {
        if (refreshedItems.isEmpty()) {
            return Set.of();
        }
        Set<Object> taken = Collections.newSetFromMap(new IdentityHashMap<>());
        taken.addAll(refreshedItems);
        refreshedItems.clear();
        return taken;
    }

    // ==================== Scrolling ====================

    private SpatialScroll pendingScroll;

    /**
     * Moves the view the minimum distance that makes the item at an index visible.
     *
     * @param index the item index
     * @see #scrollTo(int, RXScrollAlignment)
     */
    public final void scrollTo(int index) {
        scrollTo(index, RXScrollAlignment.NEAREST);
    }

    /**
     * Moves the view to the item at an index. The item does not need a cell, and the view does not
     * have to be laid out yet. The move is made in the next layout pass, with the rectangle the
     * item has then; of several calls before it, the last one counts. Nothing happens when there
     * is no such item or it has no position.
     *
     * <p>The alignment applies to both axes: {@link RXScrollAlignment#START START} puts the top
     * left corner of the item into that of the view, {@link RXScrollAlignment#END END} the bottom
     * right corner, and {@link RXScrollAlignment#CENTER CENTER} is the best choice for a search
     * result. {@link RXScrollAlignment#NEAREST NEAREST} moves an item that is larger than the view
     * only until it fills the view. The edges of the world take precedence.
     *
     * @param index     the item index
     * @param alignment where the item should land; {@code null} is treated as
     *                  {@link RXScrollAlignment#NEAREST}
     */
    public final void scrollTo(int index, RXScrollAlignment alignment) {
        if (index >= 0) {
            pendingScroll = SpatialScroll.toItem(index, alignment == null ? RXScrollAlignment.NEAREST : alignment);
            requestUpdate();
        }
    }

    /**
     * Moves the view the minimum distance that makes an item visible.
     *
     * @param item the item, ignored if it is not in the list
     * @see #scrollTo(Object, RXScrollAlignment)
     */
    public final void scrollTo(T item) {
        scrollTo(item, RXScrollAlignment.NEAREST);
    }

    /**
     * Moves the view to the first item in the list that is equal to the given one. Does nothing if
     * there is none.
     *
     * @param item      the item
     * @param alignment where the item should land; {@code null} is treated as
     *                  {@link RXScrollAlignment#NEAREST}
     * @see #scrollTo(int, RXScrollAlignment)
     */
    public final void scrollTo(T item, RXScrollAlignment alignment) {
        ObservableList<T> list = getItems();
        if (list != null) {
            scrollTo(list.indexOf(item), alignment);
        }
    }

    /**
     * Centers a point of the world, as far as the edges of the world allow, in the next layout
     * pass.
     *
     * @param point the point in world coordinates; {@code null} or a point that is not finite is
     *              ignored
     */
    public final void centerOn(Point2D point) {
        if (point != null && Double.isFinite(point.getX()) && Double.isFinite(point.getY())) {
            pendingScroll = SpatialScroll.toPoint(point);
            requestUpdate();
        }
    }

    /**
     * Moves the view by a distance, as far as the edges of the world allow, in the next layout
     * pass. Several calls before it add up.
     *
     * @param deltaX the distance to the right in pixels, negative to the left
     * @param deltaY the distance down in pixels, negative up
     */
    public final void scrollBy(double deltaX, double deltaY) {
        if (Double.isFinite(deltaX) && Double.isFinite(deltaY)) {
            pendingScroll = SpatialScroll.by(pendingScroll, deltaX, deltaY);
            requestUpdate();
        }
    }

    private void requestUpdate() {
        // Unlike requestLayout, this is not lost when a listener of visibleBounds calls it during
        // a layout pass. The size of the view never depends on its content.
        setNeedsLayout(true);
    }
}
