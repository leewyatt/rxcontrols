package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXListCell;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.RXTransferView;
import io.github.leewyatt.rxcontrols.RXTransferView.Side;
import io.github.leewyatt.rxcontrols.event.RXListViewActionEvent;
import io.github.leewyatt.rxcontrols.internal.TransferViewAccess;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.transfer.TransferModel;
import io.github.leewyatt.rxcontrols.internal.transfer.TransferModel.Kind;
import io.github.leewyatt.rxcontrols.internal.transfer.TransferModel.Order;
import io.github.leewyatt.rxcontrols.layout.RXBox;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Callback;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Two independently filtered lists with shared transfer actions and independent ordering.
 * @param <T> item type
 * @param <K> key type
 */
public class RXTransferViewSkin<T, K> extends RXSkinBase<RXTransferView<T, K>> {

    private static final PseudoClass RESTRICTED = PseudoClass.getPseudoClass("restricted");
    private static final PseudoClass UNMARKABLE = PseudoClass.getPseudoClass("unmarkable");
    private final InvalidationListener skinListener = ignored -> activate();
    private final TransferModel<T, K> model;

    private final RXBox container = new RXBox();
    private final RXBox transferActions = new RXBox();
    private final RXButton addButton = actionButton("add-button");
    private final RXButton addAllButton = actionButton("add-all-button");
    private final RXButton removeButton = actionButton("remove-button");
    private final RXButton removeAllButton = actionButton("remove-all-button");
    private SideView source;
    private SideView target;
    private boolean active;

    // ==================== Installation ====================

    /**
     * Creates the skin. Its lists are connected only after installation.
     * @param control the transfer view
     */
    public RXTransferViewSkin(RXTransferView<T, K> control) {
        super(control);
        model = TransferViewAccess.model(control);
        WeakInvalidationListener weak = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weak);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weak));
    }

    private void activate() {
        RXTransferView<T, K> view = getSkinnable();
        if (active || view == null || view.getSkin() != this) {
            return;
        }
        active = true;
        source = new SideView(Side.SOURCE);
        target = new SideView(Side.TARGET);
        container.getStyleClass().add("container");
        transferActions.getStyleClass().add("actions");
        transferActions.getChildren().addAll(addButton, addAllButton, removeButton, removeAllButton);
        container.getChildren().addAll(source, transferActions, target);
        getChildren().add(container);

        disposer.registerEventHandler(addButton, ActionEvent.ACTION, e -> move(source, source.movableMarks()));
        disposer.registerEventHandler(addAllButton, ActionEvent.ACTION, e -> move(source, source.movable.get()));
        disposer.registerEventHandler(removeButton, ActionEvent.ACTION, e -> move(target, target.movableMarks()));
        disposer.registerEventHandler(removeAllButton, ActionEvent.ACTION, e -> move(target, target.movable.get()));
        // The control itself is no Tab stop, but code may focus it, such as a form that
        // sends the user to its first problem.
        Runnable forwardFocus = () -> {
            if (view.isFocused()) {
                source.focusFirst();
            }
        };
        disposer.registerListener(view.focusedProperty(), forwardFocus);
        disposer.registerListener(model.updateProperty(), (o, old, update) -> sync(update.kind()));
        disposer.registerListener(view.orientationProperty(), this::arrange);
        disposer.registerListener(view.searchableProperty(), this::updateSearch);
        disposer.registerListener(view.selectAllEnabledProperty(), this::updateHeaders);
        disposer.registerListener(view.summaryVisibleProperty(), this::updateHeaders);
        disposer.registerListener(source.title.visibleProperty(), this::updateHeaders);
        disposer.registerListener(target.title.visibleProperty(), this::updateHeaders);
        disposer.registerListener(view.sourceReorderableProperty(), () -> updateSorting(source));
        disposer.registerListener(view.targetReorderableProperty(), () -> updateSorting(target));
        disposer.registerListener(view.addValidatorProperty(), () -> refresh(source));
        disposer.registerListener(view.removeValidatorProperty(), () -> refresh(target));
        disposer.registerListener(view.converterProperty(), () -> refresh(null));
        disposer.registerListener(view.filterFactoryProperty(), () -> refresh(null));
        arrange();
        showOrderActions();
        updateSearch();
        // A control that was just added can have the focus before it has a skin.
        forwardFocus.run();
    }

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        active = false;
        getChildren().remove(container);
    }

    // ==================== Layout ====================

    private static RXButton actionButton(String styleClass) {
        Region icon = new Region();
        icon.getStyleClass().add("icon");
        RXSizing.lockToPrefSize(icon);
        icon.setMouseTransparent(true);
        RXButton button = new RXButton("", icon);
        button.getStyleClass().add(styleClass);
        RXSizing.lockToPrefSize(button);
        return button;
    }

    private void arrange() {
        boolean vertical = getSkinnable().getOrientation() == Orientation.VERTICAL;
        container.setOrientation(vertical ? Orientation.VERTICAL : Orientation.HORIZONTAL);
        transferActions.setOrientation(vertical ? Orientation.HORIZONTAL : Orientation.VERTICAL);
        // Order buttons sit at the outer edge side by side, and share the leading edge when stacked.
        if (vertical) {
            target.orderActions.toBack();
        } else {
            target.orderActions.toFront();
        }
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double top, double right, double bottom, double left) {
        return left + container.prefWidth(-1) + right;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double top, double right, double bottom, double left) {
        return top + container.prefHeight(width < 0 ? -1 : Math.max(0, width - left - right)) + bottom;
    }

    // ==================== View synchronization ====================

    private void updateSearch() {
        updateHeaders();
        if (!getSkinnable().isSearchable()) {
            clearQueries();
        }
        refresh(null);
    }

    private void clearQueries() {
        source.query.clear();
        target.query.clear();
    }

    private void updateHeaders() {
        RXTransferView<T, K> view = getSkinnable();
        boolean selectAll = view.isSelectAllEnabled();
        for (SideView side : List.of(source, target)) {
            boolean heading = selectAll || view.isSummaryVisible() || side.title.isVisible();
            show(side.selectAll, selectAll);
            side.title.setLabelFor(selectAll ? side.selectAll : null);
            side.updateSelectAll();
            show(side.summary, view.isSummaryVisible());
            show(side.heading, heading);
            show(side.query, view.isSearchable());
            show(side.header, heading || view.isSearchable());
        }
    }

    private void showOrderActions() {
        show(source.orderActions, getSkinnable().isSourceReorderable());
        show(target.orderActions, getSkinnable().isTargetReorderable());
    }

    private void updateSorting(SideView side) {
        showOrderActions();
        // A restricted row can be marked only while its side can be reordered.
        refresh(side);
    }

    private void sync(Kind kind) {
        if (kind == Kind.LOAD) {
            clearQueries();
        }
        boolean reset = kind == Kind.LOAD || kind == Kind.REPLACE;
        SideView changed = switch (kind) {
            case REORDER_SOURCE -> source;
            case REORDER_TARGET -> target;
            default -> null;
        };
        project(changed, reset, changed != null);
    }

    private void refresh(SideView side) {
        project(side, false, false);
    }

    private void project(SideView side, boolean reset, boolean reordered) {
        if (side != target) {
            source.project(reset, reordered);
        }
        if (side != source) {
            target.project(reset, reordered);
        }
        updateActions();
    }

    private void updateActions() {
        source.updateState();
        target.updateState();
        int additions = source.movableMarks().size();
        int removals = target.movableMarks().size();
        int allAdditions = source.movable.get().size();
        int allRemovals = target.movable.get().size();
        addButton.setAccessibleText(Translations.format("RXTransferView.add", additions));
        removeButton.setAccessibleText(Translations.format("RXTransferView.remove", removals));
        addAllButton.setAccessibleText(Translations.format("RXTransferView.addAll", allAdditions));
        removeAllButton.setAccessibleText(Translations.format("RXTransferView.removeAll", allRemovals));
        addButton.setDisable(additions == 0);
        removeButton.setDisable(removals == 0);
        addAllButton.setDisable(allAdditions == 0);
        removeAllButton.setDisable(allRemovals == 0);
    }

    // ==================== Commands ====================

    private void move(SideView from, Set<K> requested) {
        Set<K> approved = from.approve(requested);
        if (approved.isEmpty()) {
            return;
        }
        long revision = model.revision();
        model.move(from == source, approved);
        if (!active || model.revision() != revision + 1) {
            return;
        }
        SideView destination = from == source ? target : source;
        int first = 0;
        while (first < destination.keys.size() && !approved.contains(destination.keys.get(first))) {
            first++;
        }
        if (first < destination.keys.size()) {
            destination.list.scrollTo(first);
        }
        from.focusAfterMove(destination, first);
    }

    // ==================== One side ====================

    private final class SideView extends HBox {
        private final Side side;
        private final RXButton upButton = actionButton("up-button");
        private final RXButton topButton = actionButton("top-button");
        private final RXButton downButton = actionButton("down-button");
        private final RXButton bottomButton = actionButton("bottom-button");
        private final VBox orderActions = new VBox(topButton, upButton, downButton, bottomButton);
        private final Label title = new Label();
        private final RXTextField query = new RXTextField();
        private final CheckBox selectAll = new CheckBox();
        private final RXListView<T> list = new RXListView<>();
        private final Label summary = new Label();
        private final HBox heading = new HBox(selectAll, title, summary);
        private final VBox header = new VBox(heading, query);
        private final VBox content = new VBox(header, list);
        private final TransferSelectionModel<T> selection = new TransferSelectionModel<>(list, this::canMark);
        // The keys the validator lets go to the other side. Observed by the cells.
        private final ObjectProperty<Set<K>> movable = new SimpleObjectProperty<>(Set.of());
        private List<K> keys = List.of();
        private int total;
        private boolean updating;

        SideView(Side side) {
            this.side = side;
            getStyleClass().addAll("side", side == Side.SOURCE ? "source" : "target");
            RXBox.setGrow(this, Priority.ALWAYS);
            content.getStyleClass().add("content");
            HBox.setHgrow(content, Priority.ALWAYS);
            getChildren().addAll(orderActions, content);
            initOrderActions();
            initHeader();
            initList();
        }

        private void initOrderActions() {
            orderActions.getStyleClass().add("actions");
            upButton.setAccessibleText(Translations.text("RXTransferView.up"));
            topButton.setAccessibleText(Translations.text("RXTransferView.top"));
            downButton.setAccessibleText(Translations.text("RXTransferView.down"));
            bottomButton.setAccessibleText(Translations.text("RXTransferView.bottom"));
            disposer.registerEventHandler(upButton, ActionEvent.ACTION, e -> reorder(Order.UP));
            disposer.registerEventHandler(topButton, ActionEvent.ACTION, e -> reorder(Order.TOP));
            disposer.registerEventHandler(downButton, ActionEvent.ACTION, e -> reorder(Order.DOWN));
            disposer.registerEventHandler(bottomButton, ActionEvent.ACTION, e -> reorder(Order.BOTTOM));
        }

        private void initHeader() {
            header.getStyleClass().add("header");
            header.setMinHeight(Region.USE_PREF_SIZE);
            heading.getStyleClass().add("heading");
            heading.setAlignment(Pos.CENTER_LEFT);
            selectAll.setMinWidth(Region.USE_PREF_SIZE);
            initTitle();
            initQuery();
            summary.getStyleClass().add("summary");
            summary.setMinWidth(Region.USE_PREF_SIZE);
            summary.setMaxWidth(Double.MAX_VALUE);
            summary.setAlignment(Pos.CENTER_RIGHT);
            HBox.setHgrow(summary, Priority.ALWAYS);
            disposer.registerEventHandler(selectAll, ActionEvent.ACTION, event -> {
                if (selectAll.isSelected()) {
                    selection.selectAll();
                } else {
                    selection.clearSelection();
                }
            });
        }

        private void initTitle() {
            RXTransferView<T, K> view = getSkinnable();
            title.getStyleClass().add("title");
            StringProperty text = side == Side.SOURCE
                    ? view.sourceHeaderTextProperty() : view.targetHeaderTextProperty();
            ObjectProperty<Node> graphic = side == Side.SOURCE
                    ? view.sourceHeaderGraphicProperty() : view.targetHeaderGraphicProperty();
            disposer.registerBinding(title.textProperty(), text);
            disposer.registerDisposeTask(() -> title.setGraphic(null));
            disposer.registerBinding(title.graphicProperty(), graphic);
            disposer.registerBinding(title.visibleProperty(), text.isNotEmpty().or(graphic.isNotNull()));
            disposer.registerBinding(title.managedProperty(), title.visibleProperty());
            disposer.registerListener(title.textProperty(), this::updateAccessibleNames);
            updateAccessibleNames();
            disposer.registerEventHandler(title, MouseEvent.MOUSE_CLICKED, event -> {
                if (event.getButton() == MouseButton.PRIMARY && !selectAll.isDisabled()) {
                    event.consume();
                    selectAll.requestFocus();
                    selectAll.fire();
                }
            });
        }

        private void initQuery() {
            Region searchIcon = new Region();
            searchIcon.getStyleClass().add("search-icon");
            RXSizing.lockToPrefSize(searchIcon);
            searchIcon.setMouseTransparent(true);
            query.setLeading(searchIcon);
            query.setTrailing(createClearButton());
            query.setMinWidth(0);
            disposer.registerBinding(query.promptTextProperty(), getSkinnable().searchPromptTextProperty());
            disposer.registerListener(query.textProperty(), () -> refresh(this));
            disposer.registerEventHandler(query, ActionEvent.ACTION, event -> {
                event.consume();
                list.requestFocus();
            });
        }

        private StackPane createClearButton() {
            Region clearIcon = new Region();
            clearIcon.getStyleClass().add("clear-icon");
            RXSizing.lockToPrefSize(clearIcon);
            clearIcon.setMouseTransparent(true);
            StackPane clearButton = new StackPane(clearIcon);
            clearButton.getStyleClass().add("clear-button");
            // Reserve the button's width even when the query is empty.
            disposer.registerBinding(clearButton.visibleProperty(), query.textProperty().isNotEmpty());
            disposer.registerEventHandler(clearButton, MouseEvent.MOUSE_PRESSED, event -> {
                // Let the field gain focus, but keep an existing selection intact until the click.
                if (query.getScene() != null && query.getScene().getFocusOwner() == query) {
                    event.consume();
                }
            });
            disposer.registerEventHandler(clearButton, MouseEvent.MOUSE_DRAGGED, MouseEvent::consume);
            disposer.registerEventHandler(clearButton, MouseEvent.MOUSE_CLICKED, event -> {
                if (event.getButton() == MouseButton.PRIMARY) {
                    event.consume();
                    query.clear();
                }
            });
            return clearButton;
        }

        private void initList() {
            RXTransferView<T, K> view = getSkinnable();
            list.setMinWidth(0);
            VBox.setVgrow(list, Priority.ALWAYS);
            list.setSelectionModel(selection);
            list.setSelectionMode(SelectionMode.MULTIPLE);
            disposer.registerDisposeTask(() -> list.setPlaceholder(null));
            disposer.registerBinding(list.placeholderProperty(),
                    side == Side.SOURCE ? view.sourcePlaceholderProperty() : view.targetPlaceholderProperty());
            updateFactory();
            disposer.registerBinding(list.converterProperty(), view.converterProperty());
            disposer.registerListener(view.cellFactoryProperty(), this::updateFactory);
            disposer.registerListener(selection.getSelectedItems(), () -> {
                if (!updating) {
                    updateActions();
                }
            });
            disposer.registerEventFilter(list, KeyEvent.KEY_PRESSED, this::handleKey);
            disposer.registerEventHandler(list, RXListViewActionEvent.<T>actionType(), this::activateRow);
        }

        private void updateAccessibleNames() {
            String name = title.textProperty().getValueSafe();
            if (name.isEmpty()) {
                name = Translations.text(side == Side.SOURCE ? "RXTransferView.source" : "RXTransferView.target");
            }
            list.setAccessibleText(name);
            query.setAccessibleText(Translations.format("RXTransferView.searchIn", name));
        }

        private void updateFactory() {
            Callback<Side, RXListCell<T>> factory = getSkinnable().getCellFactory();
            list.setCellFactory(owner -> {
                RXListCell<T> custom = factory == null ? null : factory.call(side);
                RXListCell<T> cell = custom == null ? new TextCell<>() : custom;
                trackRestriction(cell);
                return cell;
            });
        }

        private void trackRestriction(RXListCell<T> cell) {
            InvalidationListener update = ignored -> {
                int index = cell.getIndex();
                boolean row = index >= 0 && index < keys.size();
                boolean restricted = row && !canMove(index);
                cell.pseudoClassStateChanged(RESTRICTED, restricted);
                cell.pseudoClassStateChanged(UNMARKABLE, row && !canMark(index));
                if (cell instanceof TextCell<T> text) {
                    text.showLock(restricted);
                }
            };
            cell.indexProperty().addListener(update);
            // Weak, so this side does not retain cells the list has discarded.
            movable.addListener(new WeakInvalidationListener(update));
        }

        private boolean canMove(int index) {
            return movable.get().contains(keys.get(index));
        }

        private boolean canMark(int index) {
            return index >= 0 && index < keys.size() && (orderActions.isVisible() || canMove(index));
        }

        private int markableCount() {
            return orderActions.isVisible() ? keys.size() : movable.get().size();
        }

        private void handleKey(KeyEvent event) {
            if (event.getTarget() != list) {
                return;
            }
            KeyCode key = event.getCode();
            if (key == KeyCode.A && event.isShortcutDown() && !getSkinnable().isSelectAllEnabled()) {
                event.consume();
            } else if (key == KeyCode.ENTER) {
                // The list emits the same activation event for Enter and a double-click.
                event.consume();
                int index = list.getFocusedIndex();
                if (index >= 0 && index < keys.size()) {
                    move(this, Set.of(keys.get(index)));
                }
            } else if (orderActions.isVisible() && event.isAltDown()
                    && (key == KeyCode.UP || key == KeyCode.DOWN)) {
                event.consume();
                reorder(key == KeyCode.UP ? Order.UP : Order.DOWN);
            }
        }

        private void activateRow(RXListViewActionEvent<T> event) {
            if (getSkinnable().isTransferOnDoubleClick()) {
                move(this, Set.of(keys.get(event.getIndex())));
            }
        }

        private Predicate<T> matcher() {
            String term = query.getText().strip();
            if (term.isEmpty()) {
                return item -> true;
            }
            RXTransferView<T, K> view = getSkinnable();
            Function<String, Predicate<T>> factory = view.getFilterFactory();
            StringConverter<T> converter = view.getConverter();
            if (factory != null) {
                Predicate<T> custom = factory.apply(term);
                if (custom != null) {
                    return custom;
                }
            }
            String search = term.toLowerCase(Locale.ROOT);
            return item -> {
                String text = converter == null ? item.toString() : converter.toString(item);
                return text != null && text.toLowerCase(Locale.ROOT).contains(search);
            };
        }

        private Predicate<T> validator() {
            RXTransferView<T, K> view = getSkinnable();
            return side == Side.SOURCE ? view.getAddValidator() : view.getRemoveValidator();
        }

        private void reorder(Order order) {
            boolean up = order == Order.UP || order == Order.TOP;
            if (up ? upButton.isDisabled() : downButton.isDisabled()) {
                return;
            }
            long revision = model.revision();
            model.reorder(side == Side.SOURCE, marked(), order);
            if (active && model.revision() == revision + 1) {
                focusList();
            }
        }

        private Set<K> marked() {
            Set<K> result = new HashSet<>();
            for (int index : selection.getSelectedIndices()) {
                result.add(keys.get(index));
            }
            return result;
        }

        private Set<K> movableMarks() {
            Set<K> result = marked();
            result.retainAll(movable.get());
            return result;
        }

        private Set<K> approve(Set<K> requested) {
            Predicate<T> allowed = validator();
            Set<K> approved = new HashSet<>();
            for (K key : requested) {
                if (allowed == null || allowed.test(model.catalog().get(key))) {
                    approved.add(key);
                }
            }
            if (approved.size() != requested.size()) {
                refresh(this);
            }
            return approved;
        }

        private void project(boolean reset, boolean reordered) {
            Map<K, T> catalog = model.catalog();
            List<K> assigned = model.targetKeys();
            boolean available = side == Side.SOURCE;
            Set<K> excluded = available ? new HashSet<>(assigned) : Set.of();
            Predicate<T> allowed = validator();
            Predicate<T> matches = matcher();
            List<T> items = new ArrayList<>();
            List<K> next = new ArrayList<>();
            Set<K> permitted = new HashSet<>();
            for (K key : available ? catalog.keySet() : assigned) {
                if (excluded.contains(key)) {
                    continue;
                }
                T item = catalog.get(key);
                if (matches.test(item)) {
                    if (allowed == null || allowed.test(item)) {
                        permitted.add(key);
                    }
                    next.add(key);
                    items.add(item);
                }
            }
            Set<K> retained = reset ? Set.of() : marked();
            int cursor = list.getFocusedIndex();
            K focused = cursor >= 0 && cursor < keys.size() ? keys.get(cursor) : null;
            total = available ? catalog.size() - assigned.size() : assigned.size();
            // Interim marks must not disable a button: that would drop its hover state.
            updating = true;
            try {
                // The generic list selects a neighbor on removal. Restore only surviving keys.
                selection.clearSelection();
                List<K> previous = keys;
                keys = next;
                movable.set(permitted);
                replaceRows(previous, items, reset);
                int lead = next.indexOf(focused);
                if (lead >= 0) {
                    // The list looks for its cursor by equality, which keys may tell apart.
                    focusRow(lead);
                }
                if (!retained.isEmpty()) {
                    List<Integer> indices = new ArrayList<>();
                    for (int i = 0; i < next.size(); i++) {
                        if (retained.contains(next.get(i)) && canMark(i)) {
                            indices.add(i);
                        }
                    }
                    if (reordered || indices.contains(lead)) {
                        selection.clearAndSelectIndices(indices, lead);
                    } else {
                        selection.keepingCursor(() -> selection.clearAndSelectIndices(indices, lead));
                    }
                }
            } finally {
                updating = false;
            }
        }

        private void replaceRows(List<K> previous, List<T> items, boolean reset) {
            List<K> next = keys;
            if (!reset && next.equals(previous)) {
                // Setting the same rows again would drop the Shift anchor. A custom cell may
                // still show what its validator says.
                if (list.getSkin() instanceof RXListViewSkin<?> skin) {
                    skin.requestLayoutPass();
                }
                return;
            }
            int removed = previous.size() - next.size();
            if (!reset && removed > 0) {
                // A pure removal lets the list retain its cursor and scroll position.
                int first = 0;
                while (first < next.size() && next.get(first).equals(previous.get(first))) {
                    first++;
                }
                if (previous.subList(first + removed, previous.size()).equals(next.subList(first, next.size()))) {
                    list.getItems().remove(first, first + removed);
                    return;
                }
            }
            list.getItems().setAll(items);
        }

        private void updateSelectAll() {
            selectAll.setDisable(!selectAll.isVisible() || markableCount() == 0);
        }

        private void updateState() {
            List<Integer> indices = selection.getSelectedIndices();
            int count = indices.size();
            boolean blocked = !orderActions.isVisible() || !query.getText().isBlank() || count == 0;
            boolean atStart = blocked || indices.get(count - 1) == count - 1;
            boolean atEnd = blocked || indices.get(0) == keys.size() - count;
            upButton.setDisable(atStart);
            topButton.setDisable(atStart);
            downButton.setDisable(atEnd);
            bottomButton.setDisable(atEnd);

            int markable = markableCount();
            selectAll.setAccessibleText(Translations.format("RXTransferView.selectAll", markable));
            updateSelectAll();
            selectAll.setSelected(markable > 0 && count == markable);
            selectAll.setIndeterminate(count > 0 && count < markable);
            summary.setAccessibleText(Translations.format("RXTransferView.summary", count, keys.size(), total));
            summary.setText(Translations.format("RXTransferView.count", count, markable));
        }

        void focusAfterMove(SideView destination, int moved) {
            if (!keys.isEmpty()) {
                focusList();
            } else if (query.isVisible()) {
                query.requestFocus();
            } else {
                destination.list.requestFocus();
                // Enter must not act on a row that scrolling to the moved ones left behind.
                if (destination.list.getFocusedIndex() >= 0) {
                    destination.focusRow(moved);
                }
            }
        }

        // The first usable control of the side, past the order buttons: those act on marked rows.
        private void focusFirst() {
            if (selectAll.isVisible() && !selectAll.isDisabled()) {
                selectAll.requestFocus();
            } else if (query.isVisible()) {
                query.requestFocus();
            } else {
                list.requestFocus();
            }
        }

        private void focusRow(int index) {
            if (list.getSkin() instanceof RXListViewSkin<?> skin) {
                skin.focusItem(index);
            }
        }

        private void focusList() {
            list.requestFocus();
            int index = list.getFocusedIndex();
            if (index >= 0) {
                list.scrollTo(index);
            }
        }
    }

    private static final class TextCell<T> extends RXListCell<T> {

        private final Region lockIcon = new Region();

        TextCell() {
            lockIcon.getStyleClass().add("lock-icon");
            RXSizing.lockToPrefSize(lockIcon);
            setContentDisplay(ContentDisplay.RIGHT);
        }

        void showLock(boolean restricted) {
            setGraphic(restricted ? lockIcon : null);
        }

        /** {@inheritDoc} */
        @Override
        protected void updateItem(T item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty ? null : primaryText(item));
        }
    }
}
