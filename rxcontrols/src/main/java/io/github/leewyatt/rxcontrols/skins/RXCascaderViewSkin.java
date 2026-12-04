package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXCascaderCell;
import io.github.leewyatt.rxcontrols.RXCascaderItem;
import io.github.leewyatt.rxcontrols.RXCascaderItem.LoadState;
import io.github.leewyatt.rxcontrols.RXCascaderPath;
import io.github.leewyatt.rxcontrols.RXCascaderView;
import io.github.leewyatt.rxcontrols.internal.CascaderViewAccess;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.StyleOrigin;
import javafx.css.StyleableProperty;
import javafx.geometry.Insets;
import javafx.geometry.NodeOrientation;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.MultipleSelectionModel;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.shape.Rectangle;
import javafx.stage.PopupWindow;
import javafx.util.Callback;

import java.util.ArrayList;
import java.util.List;

/**
 * Default skin for {@link RXCascaderView}. Renders the active path as one
 * {@link ListView} per column inside a horizontal box; cells come from
 * {@link RXCascaderView#cellFactoryProperty()} or default to
 * {@link RXCascaderCell}.
 *
 * @param <T> application value type
 */
public class RXCascaderViewSkin<T> extends RXSkinBase<RXCascaderView<T>> {

    // ==================== Constants ====================

    private static final String COLUMN_STYLE_CLASS = "column";
    private static final int MIN_VISIBLE_ROW_COUNT = 1;

    // ==================== Nodes ====================

    private final HBox columns = new HBox();
    private final List<ListView<RXCascaderItem<T>>> columnViews = new ArrayList<>();

    // Last reveal-scroll revision this skin acted on; the one-shot "already
    // scrolled" state lives here, not on the view, so reading the view's counter
    // stays non-destructive. Starts at 0 so a reveal that ran before this skin
    // existed (first popup show) is still honored on the first layout.
    private int lastScrollToSelectionRevision;

    // Column the keyboard navigation currently acts on; -1 = no keyboard focus.
    // The row lives in that column ListView's own focus model, which the cells
    // render via the :focused pseudo class.
    private int keyboardColumn = -1;

    // ==================== Constructor ====================

    /**
     * Creates a skin for the given view.
     *
     * @param control the skinnable view
     */
    public RXCascaderViewSkin(RXCascaderView<T> control) {
        super(control);
        columns.getStyleClass().add("columns");
        getChildren().setAll(columns);
        registerListeners(control);
        syncColumns();
    }

    private void registerListeners(RXCascaderView<T> control) {
        // Column structure: one explicit signal from the control replaces the old
        // active-path / root-list / loader listeners and the frontier monitor.
        disposer.registerListener(CascaderViewAccess.columnsRevisionOf(control), this::syncColumns);
        // Selection / navigation / checked-path / mode changes are observed by
        // the cells themselves (see RXCascaderCell), so no ListView.refresh()
        // here — refresh rebinds every cell (an updateItem storm that rebuilds
        // custom content and flickers). The mode switch only needs a layout
        // pass for the check-box slot swap.
        disposer.registerListener(control.selectionModeProperty(), control::requestLayout);
        disposer.registerListener(control.visibleRowCountProperty(), control::requestLayout);
        disposer.registerListener(control.prefColumnWidthProperty(), this::applyColumnSizing);
        disposer.registerListener(control.fixedCellSizeProperty(), this::applyColumnSizing);
        disposer.registerListener(control.converterProperty(), this::refreshColumns);
        disposer.registerListener(control.emptyTextProperty(), this::applyEmptyText);
        // A new cell factory changes the cell type, so every column must be rebuilt;
        // the tail-diff reuses by backing-list identity and would keep stale cells.
        disposer.registerListener(control.cellFactoryProperty(), this::rebuildAllColumns);
        // Inline keyboard navigation: key events only reach this handler when the
        // view itself is the focus owner (inline use; inside the RXCascader popup
        // the owner window keeps key focus and RXCascaderSkin routes instead).
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, event -> {
            if (handleNavigationKey(event)) {
                event.consume();
            }
        });
        // List-like focus behavior: clicking the inline view focuses it. Inside a
        // popup the click must not move the focus owner of the popup scene — the
        // anchored control keeps driving the keyboard. A capture-phase filter for
        // the same reason as the column highlight sync: the multiple-mode check
        // box consumes the press in its own filter, which would starve a bubbling
        // handler and leave the inline view unfocused after a checkbox click
        // (arrow keys would then never reach it).
        disposer.registerEventFilter(control, MouseEvent.MOUSE_PRESSED, event -> {
            if (control.getScene() != null
                    && !(control.getScene().getWindow() instanceof PopupWindow)) {
                control.requestFocus();
            }
        });
    }

    private void applyEmptyText() {
        String text = getSkinnable().getEmptyText();
        for (ListView<RXCascaderItem<T>> column : columnViews) {
            if (column.getPlaceholder() instanceof Label label) {
                label.setText(text);
            }
        }
    }

    // ==================== Columns ====================

    /**
     * Re-syncs the rendered columns to the desired set with a keep-prefix /
     * replace-tail diff: columns whose backing list is unchanged (by identity) are
     * reused, only the changed tail is disposed and rebuilt, and the ordinal style
     * classes are restamped by position. This avoids the flicker and defensive CSS
     * re-pass of a full teardown.
     */
    private void syncColumns() {
        List<ObservableList<RXCascaderItem<T>>> desired = desiredBackingLists();
        int keep = 0;
        while (keep < columnViews.size() && keep < desired.size()
                && columnViews.get(keep).getItems() == desired.get(keep)) {
            keep++;
        }
        boolean changed = keep < columnViews.size() || keep < desired.size();
        // Only the tail leaves and joins the box: a kept column that left the scene,
        // even for a moment, would cut short the press ripple of the row that opened
        // the new column.
        for (int i = columnViews.size() - 1; i >= keep; i--) {
            ListView<RXCascaderItem<T>> column = columnViews.remove(i);
            columns.getChildren().remove(column);
            disposeColumn(column);
        }
        for (int i = keep; i < desired.size(); i++) {
            ListView<RXCascaderItem<T>> column = createColumn(desired.get(i));
            columnViews.add(column);
            columns.getChildren().add(column);
        }
        restampOrdinals();
        // Keyboard focus rows live on the column focus models (rebuilt tail
        // columns lose theirs naturally); only the active column index needs
        // clamping when the tail was rebuilt away.
        if (keyboardColumn >= columnViews.size()) {
            keyboardColumn = columnViews.size() - 1;
        }
        // Reused prefix columns need no poke: their cells observe the view-level
        // state (active path, selection, checked paths) themselves and have
        // already re-rendered on the change that bumped the revision.
        // Only newly created columns need a CSS pass (so author CSS overrides the
        // code defaults before pref measurement); reused columns already have it.
        if (changed && getSkinnable().getScene() != null) {
            columns.applyCss();
            // Settle the freshly created skins in the same event: applyCss builds
            // them un-laid-out (the empty-column placeholder label sits at
            // negative y, scroll bars at their default size). Inside the popup
            // those junk bounds would otherwise survive until the next pulse,
            // where PopupWindow's native content-bounds tracking renders them as
            // a visible window jump.
            columns.layout();
        }
    }

    /**
     * The backing lists, in order, that the rendered columns should show: the root
     * items, then the children of each active-path branch that should get a column.
     */
    private List<ObservableList<RXCascaderItem<T>>> desiredBackingLists() {
        List<ObservableList<RXCascaderItem<T>>> lists = new ArrayList<>();
        lists.add(getSkinnable().getRootItems());
        for (RXCascaderItem<T> item : getSkinnable().getActivePath()) {
            if (shouldAddColumn(item)) {
                lists.add(item.getChildren());
            }
        }
        return lists;
    }

    /**
     * Whether the children of an active-path branch should get a column. A
     * loading frontier is deferred (no column until it finishes), and a lazy
     * branch that failed or has not loaded yet shows no empty column. Only an
     * eager branch, a loaded lazy branch, or one with already-attached children
     * gets a column.
     */
    private boolean shouldAddColumn(RXCascaderItem<T> item) {
        RXCascaderView<T> view = getSkinnable();
        if (view.isLeaf(item) || item.getLoadState() == LoadState.LOADING) {
            return false;
        }
        return view.getChildrenLoader() == null
                || item.getLoadState() == LoadState.LOADED
                || !item.getChildren().isEmpty();
    }

    private ListView<RXCascaderItem<T>> createColumn(ObservableList<RXCascaderItem<T>> items) {
        ListView<RXCascaderItem<T>> column = new ListView<>(items);
        column.getStyleClass().add(COLUMN_STYLE_CLASS);
        column.setFocusTraversable(false);
        // The cascader view is the selection model; the ListView's own would add
        // a dead per-click row-selection channel (:selected churn on the clicked
        // cells). Inert stand-in rather than null: ListViewBehavior.mousePressed
        // dereferences the model without a null guard.
        column.setSelectionModel(new NoOpSelectionModel<>());
        // Click-to-focus, unified with the keyboard highlight: the clicked row
        // gets the focus highlight, the clicked column becomes the keyboard
        // column, and every other column drops its focused row — so arrows
        // continue from the clicked row and at most one column shows a
        // highlight. A capture-phase filter, not a bubbling handler: the
        // multiple-mode check box consumes the press in its own filter, which
        // would starve a handler and leave a stale highlight on checkbox
        // clicks; this filter fires on the way down, before that consume, and
        // does not consume anything itself. (The inert selection model above
        // also disabled the stock focus-on-click living inside
        // MultipleSelectionModelBase.)
        column.addEventFilter(MouseEvent.MOUSE_PRESSED,
                event -> syncKeyboardFocusToPointer(column, event));
        // Discoverable defaults from the view's -rx-pref-column-width / -rx-fixed-cell-size;
        // author CSS (-fx-pref-width / -fx-fixed-cell-size) on
        // .rx-cascader-view > .columns > .column still overrides because AUTHOR
        // origin outranks the USER origin of these
        // set calls. min/max are left unset so a single column can be widened via
        // CSS while HBox (hgrow=NEVER) keeps each column at its preferred width.
        column.setPrefWidth(prefColumnWidthOrDefault());
        column.setFixedCellSize(fixedCellSizeOrDefault());
        // A column shows this placeholder when its backing list is empty: the
        // always-present root column when there are no root items, or a forced
        // branch (leafHint=false) that resolved to zero children. A loading
        // frontier shows no column and an ordinary loaded-empty branch is a leaf
        // (no column), so those never reach the placeholder.
        Label placeholder = new Label(getSkinnable().getEmptyText());
        column.setPlaceholder(placeholder);
        Callback<RXCascaderView<T>, ListCell<RXCascaderItem<T>>> factory = getSkinnable().getCellFactory();
        column.setCellFactory(view -> factory != null
                ? factory.call(getSkinnable())
                : new RXCascaderCell<>(getSkinnable()));
        // Control does not clip its skin children, so a not-yet-laid-out column
        // (placeholder label at negative y, scroll bars at their default size)
        // leaks junk bounds into the ancestor chain — inside the popup that
        // wiggles the native window, which tracks the content bounds. Nothing in
        // a column intentionally renders outside its own bounds, so a plain
        // rectangle clip is safe (0x0 before the first layout kills the leak).
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(column.widthProperty());
        clip.heightProperty().bind(column.heightProperty());
        column.setClip(clip);
        return column;
    }

    /**
     * Stamps each column's positional ordinal style class ({@code columnN}, no
     * hyphen, matching the chart-style {@code data0} / {@code seriesN} convention),
     * removing any stale ordinal so a tail-diff always leaves lookups and author CSS
     * targeting the column at that position.
     */
    private void restampOrdinals() {
        for (int i = 0; i < columnViews.size(); i++) {
            ListView<RXCascaderItem<T>> column = columnViews.get(i);
            column.getStyleClass().removeIf(RXCascaderViewSkin::isOrdinalStyleClass);
            column.getStyleClass().add(COLUMN_STYLE_CLASS + i);
        }
    }

    /**
     * Whether a style class is one of our positional ordinals ({@code column}
     * followed by digits). Deliberately excludes the base {@code column} class and
     * any author class that merely shares the prefix (e.g. {@code column-custom}),
     * so restamping never strips those.
     */
    private static boolean isOrdinalStyleClass(String styleClass) {
        if (!styleClass.startsWith(COLUMN_STYLE_CLASS)
                || styleClass.length() == COLUMN_STYLE_CLASS.length()) {
            return false;
        }
        for (int i = COLUMN_STYLE_CLASS.length(); i < styleClass.length(); i++) {
            if (!Character.isDigit(styleClass.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private void disposeColumn(ListView<RXCascaderItem<T>> column) {
        column.setCellFactory(null);
        column.setItems(null);
    }

    private void disposeColumns() {
        for (ListView<RXCascaderItem<T>> column : columnViews) {
            disposeColumn(column);
        }
        columns.getChildren().clear();
        columnViews.clear();
    }

    /**
     * Full rebuild used when the cell factory changes: dispose every column and
     * re-sync so all columns are recreated with the new cell type.
     */
    private void rebuildAllColumns() {
        disposeColumns();
        syncColumns();
    }

    private void refreshColumns() {
        for (ListView<RXCascaderItem<T>> column : columnViews) {
            column.refresh();
        }
    }

    /**
     * Re-applies the view's pref-column-width / fixed-cell-size defaults (USER origin) to the
     * existing columns when those properties change. A column whose size is already
     * set by author CSS (AUTHOR / INLINE origin) is left untouched, so the
     * "author wins" contract holds even for runtime size changes.
     */
    private void applyColumnSizing() {
        for (ListView<RXCascaderItem<T>> column : columnViews) {
            if (!cssAuthored(column.prefWidthProperty())) {
                column.setPrefWidth(prefColumnWidthOrDefault());
            }
            if (!cssAuthored(column.fixedCellSizeProperty())) {
                column.setFixedCellSize(fixedCellSizeOrDefault());
            }
        }
        getSkinnable().requestLayout();
    }

    private double prefColumnWidthOrDefault() {
        double width = getSkinnable().getPrefColumnWidth();
        return width > 0.0 ? width : RXCascaderView.DEFAULT_PREF_COLUMN_WIDTH;
    }

    private double fixedCellSizeOrDefault() {
        double height = getSkinnable().getFixedCellSize();
        return height > 0.0 ? height : RXCascaderView.DEFAULT_FIXED_CELL_SIZE;
    }

    private static boolean cssAuthored(Object property) {
        if (!(property instanceof StyleableProperty)) {
            return false;
        }
        StyleOrigin origin = ((StyleableProperty<?>) property).getStyleOrigin();
        return origin == StyleOrigin.AUTHOR || origin == StyleOrigin.INLINE;
    }

    // ==================== Keyboard navigation ====================

    /**
     * Handles a column-navigation key: Up / Down move within the current column
     * (skipping disabled items), Right expands into a branch, Left steps back,
     * Home / End jump within the column, and Enter / Space activate the focused
     * item. The first arrow-family key seeds the keyboard focus (on the revealed
     * selection when present, else the first column). Left / Right follow the
     * effective node orientation. Package-private so {@link RXCascaderSkin} can
     * route keys from the popup owner control; the skin also consumes it
     * directly when the inline view is focused.
     *
     * @param event key event to handle
     * @return whether the event was handled (and should be consumed)
     */
    boolean handleNavigationKey(KeyEvent event) {
        if (event.isShiftDown() || event.isControlDown() || event.isAltDown() || event.isMetaDown()
                || columnViews.isEmpty()) {
            return false;
        }
        KeyCode code = logicalCode(event.getCode());
        if (keyboardColumn < 0 || keyboardColumn >= columnViews.size() || focusedRow() < 0) {
            // Only the arrow family seeds: Enter / Space without a keyboard focus
            // keep their host semantics (the popup skin falls back to closing).
            if (isArrowFamily(code)) {
                seedKeyboardFocus();
                return true;
            }
            return false;
        }
        switch (code) {
            case UP:
                return navigateVertical(-1);
            case DOWN:
                return navigateVertical(1);
            case LEFT:
                return navigateBack();
            case RIGHT:
                return navigateInto();
            case HOME:
                return navigateEdge(true);
            case END:
                return navigateEdge(false);
            case ENTER:
            case SPACE:
                return activateFocused();
            default:
                return false;
        }
    }

    /**
     * Makes the clicked column the keyboard column, focuses the clicked row, and
     * drops every other column's highlight. Empty-area presses clear focus entirely.
     */
    private void syncKeyboardFocusToPointer(ListView<RXCascaderItem<T>> column, MouseEvent event) {
        int index = columnViews.indexOf(column);
        if (index < 0) {
            return;
        }
        ListCell<?> cell = pressedCell(event);
        if (cell == null || cell.isEmpty()) {
            clearKeyboardFocus();
            return;
        }
        keyboardColumn = index;
        for (int i = 0; i < columnViews.size(); i++) {
            if (i != index) {
                columnViews.get(i).getFocusModel().focus(-1);
            }
        }
        column.getFocusModel().focus(cell.getIndex());
    }

    /** The list cell containing the press target, or {@code null} for an empty-area press. */
    private static ListCell<?> pressedCell(MouseEvent event) {
        Node node = event.getTarget() instanceof Node n ? n : null;
        while (node != null && !(node instanceof ListCell)) {
            node = node.getParent();
        }
        return (ListCell<?>) node;
    }

    /**
     * Drops the keyboard focus entirely (all columns lose their focused row).
     * The popup skin calls this on every show / hide so each popup session
     * starts without a stale highlight.
     */
    void clearKeyboardFocus() {
        keyboardColumn = -1;
        for (ListView<RXCascaderItem<T>> column : columnViews) {
            column.getFocusModel().focus(-1);
        }
    }

    private static boolean isArrowFamily(KeyCode code) {
        return code == KeyCode.UP || code == KeyCode.DOWN || code == KeyCode.LEFT
                || code == KeyCode.RIGHT || code == KeyCode.HOME || code == KeyCode.END;
    }

    /** Mirrors Left / Right under a right-to-left effective orientation. */
    private KeyCode logicalCode(KeyCode code) {
        if (getSkinnable().getEffectiveNodeOrientation() == NodeOrientation.RIGHT_TO_LEFT) {
            if (code == KeyCode.LEFT) {
                return KeyCode.RIGHT;
            }
            if (code == KeyCode.RIGHT) {
                return KeyCode.LEFT;
            }
        }
        return code;
    }

    /**
     * Seeds the initial keyboard focus: the revealed selection's leaf row in the
     * last column when present, else the first column at its expanded branch row
     * (or first enabled row).
     */
    private void seedKeyboardFocus() {
        RXCascaderPath<T> selected = getSkinnable().getSelectedPath();
        if (selected != null && selected.getLeaf() != null) {
            int column = columnViews.size() - 1;
            int row = indexOfIdentity(columnViews.get(column).getItems(), selected.getLeaf());
            if (row >= 0) {
                focusCell(column, row);
                return;
            }
        }
        ObservableList<RXCascaderItem<T>> roots = columnViews.get(0).getItems();
        int row = getSkinnable().getActivePath().isEmpty() ? -1
                : indexOfIdentity(roots, getSkinnable().getActivePath().get(0));
        focusCell(0, row >= 0 ? row : edgeEnabledRow(roots, true));
    }

    private int focusedRow() {
        return columnViews.get(keyboardColumn).getFocusModel().getFocusedIndex();
    }

    private RXCascaderItem<T> focusedItem() {
        return columnViews.get(keyboardColumn).getFocusModel().getFocusedItem();
    }

    /** Focuses one row in one column, clearing every other column's focus. */
    private void focusCell(int columnIndex, int row) {
        keyboardColumn = columnIndex;
        for (int i = 0; i < columnViews.size(); i++) {
            columnViews.get(i).getFocusModel().focus(i == columnIndex ? row : -1);
        }
        if (row >= 0) {
            columnViews.get(columnIndex).scrollTo(row);
        }
    }

    /** Moves within the current column, skipping disabled items; clamps at the edges. */
    private boolean navigateVertical(int direction) {
        ObservableList<RXCascaderItem<T>> items = columnViews.get(keyboardColumn).getItems();
        for (int i = focusedRow() + direction; i >= 0 && i < items.size(); i += direction) {
            if (!getSkinnable().isEffectivelyDisabled(items.get(i))) {
                focusCell(keyboardColumn, i);
                break;
            }
        }
        return true;
    }

    private boolean navigateEdge(boolean home) {
        int row = edgeEnabledRow(columnViews.get(keyboardColumn).getItems(), home);
        if (row >= 0) {
            focusCell(keyboardColumn, row);
        }
        return true;
    }

    /** First ({@code home}) or last enabled row of a column, or -1 if none. */
    private int edgeEnabledRow(ObservableList<RXCascaderItem<T>> items, boolean home) {
        int direction = home ? 1 : -1;
        for (int i = home ? 0 : items.size() - 1; i >= 0 && i < items.size(); i += direction) {
            if (!getSkinnable().isEffectivelyDisabled(items.get(i))) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Expands the focused branch and moves the focus into its column when the
     * children are already rendered; a loading frontier keeps the focus in place
     * (press Right again once the column appears). A leaf is a consumed no-op.
     */
    private boolean navigateInto() {
        RXCascaderItem<T> item = focusedItem();
        if (item == null || getSkinnable().isLeaf(item) || getSkinnable().isEffectivelyDisabled(item)) {
            return true;
        }
        getSkinnable().expand(item);
        int next = keyboardColumn + 1;
        if (next < columnViews.size() && columnViews.get(next).getItems() == item.getChildren()) {
            focusCell(next, edgeEnabledRow(item.getChildren(), true));
        }
        return true;
    }

    /** Steps back to the parent column, focusing the expanded ancestor there. */
    private boolean navigateBack() {
        if (keyboardColumn == 0) {
            return true;
        }
        int target = keyboardColumn - 1;
        List<RXCascaderItem<T>> activePath = getSkinnable().getActivePath();
        int row = target < activePath.size()
                ? indexOfIdentity(columnViews.get(target).getItems(), activePath.get(target))
                : -1;
        focusCell(target, row >= 0 ? row : edgeEnabledRow(columnViews.get(target).getItems(), true));
        return true;
    }

    /**
     * Activates the focused item: a leaf goes through
     * {@link RXCascaderView#activate} (single-selection select, multiple-mode
     * check toggle), a branch expands like Right. Unhandled without a keyboard
     * focus so the host's own Enter semantics apply.
     */
    private boolean activateFocused() {
        RXCascaderItem<T> item = focusedItem();
        if (item == null) {
            return false;
        }
        if (getSkinnable().isLeaf(item)) {
            getSkinnable().activate(item);
            return true;
        }
        return navigateInto();
    }

    @Override
    protected void disposeSkin() {
        disposeColumns();
    }

    // ==================== Layout ====================

    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        columns.resizeRelocate(x, y, Math.max(0.0, w), Math.max(0.0, h));
        // The columns are now laid out (their ListView skins exist), so a pending
        // reveal can scroll each column to its selected node — doing this earlier
        // (while building columns) would lose the scrollTo before the flow exists.
        // Comparing the view's non-destructive counter against the last one we acted
        // on keeps the one-shot state skin-side.
        int revision = CascaderViewAccess.scrollToSelectionRevisionOf(getSkinnable());
        if (revision != lastScrollToSelectionRevision) {
            lastScrollToSelectionRevision = revision;
            scrollColumnsToSelection();
        }
    }

    private void scrollColumnsToSelection() {
        RXCascaderPath<T> path = getSkinnable().getSelectedPath();
        if (path == null) {
            return;
        }
        List<RXCascaderItem<T>> items = path.getItems();
        for (int i = 0; i < columnViews.size() && i < items.size(); i++) {
            ListView<RXCascaderItem<T>> column = columnViews.get(i);
            int index = indexOfIdentity(column.getItems(), items.get(i));
            if (index >= 0) {
                column.scrollTo(index);
            }
        }
    }

    private static <T> int indexOfIdentity(List<RXCascaderItem<T>> items, RXCascaderItem<T> target) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) == target) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        if (columnViews.isEmpty()) {
            return leftInset + prefColumnWidthOrDefault() + rightInset;
        }
        // Delegate to the HBox so its -fx-spacing and -fx-padding (author-settable on
        // .rx-cascader-view > .columns) are counted; the popup takes this width.
        return leftInset + columns.prefWidth(height) + rightInset;
    }

    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        double content = 0.0;
        for (ListView<RXCascaderItem<T>> column : columnViews) {
            content = Math.max(content, columnContentHeight(column));
        }
        if (columnViews.isEmpty()) {
            content = fixedCellSizeOrDefault() * sanitizedVisibleRowCount();
        }
        // The row-slot height stays fixed (columnContentHeight), but the columns box
        // may carry its own vertical padding that must be added.
        Insets boxInsets = columns.getInsets();
        return topInset + boxInsets.getTop() + content + boxInsets.getBottom() + bottomInset;
    }

    /**
     * Height a column needs to show {@code visibleRowCount} fixed-size rows plus
     * its own vertical insets. Item count is intentionally not consulted: the
     * panel keeps a fixed row-slot height so expanding short/long columns does not
     * make the popup jump (decision: fixed height, no shrink).
     */
    private double columnContentHeight(ListView<RXCascaderItem<T>> column) {
        Insets in = column.getInsets();
        return sanitizedVisibleRowCount() * cellSize(column) + in.getTop() + in.getBottom();
    }

    private double cellSize(ListView<RXCascaderItem<T>> column) {
        double fixed = column.getFixedCellSize();
        return fixed > 0.0 ? fixed : fixedCellSizeOrDefault();
    }

    private int sanitizedVisibleRowCount() {
        return Math.max(MIN_VISIBLE_ROW_COUNT, getSkinnable().getVisibleRowCount());
    }

    /**
     * Inert selection model for the column ListViews: the cascader view owns
     * selection, so the list-view row-selection channel must never fire. It
     * cannot simply be {@code null} — parts of the JavaFX ListView behavior
     * (e.g. {@code ListViewBehavior.mousePressed}) dereference the model without
     * a null guard. Every mutator is a no-op and the exposed lists stay empty,
     * so cells never receive list-view selection state; click-to-focus is
     * unaffected (the cell behavior drives the focus model independently).
     */
    private static final class NoOpSelectionModel<E> extends MultipleSelectionModel<E> {

        @Override
        public ObservableList<Integer> getSelectedIndices() {
            return FXCollections.emptyObservableList();
        }

        @Override
        public ObservableList<E> getSelectedItems() {
            return FXCollections.emptyObservableList();
        }

        @Override
        public void selectIndices(int index, int... indices) {
        }

        @Override
        public void selectAll() {
        }

        @Override
        public void selectFirst() {
        }

        @Override
        public void selectLast() {
        }

        @Override
        public void clearAndSelect(int index) {
        }

        @Override
        public void select(int index) {
        }

        @Override
        public void select(E item) {
        }

        @Override
        public void clearSelection(int index) {
        }

        @Override
        public void clearSelection() {
        }

        @Override
        public boolean isSelected(int index) {
            return false;
        }

        @Override
        public boolean isEmpty() {
            return true;
        }

        @Override
        public void selectPrevious() {
        }

        @Override
        public void selectNext() {
        }
    }
}
