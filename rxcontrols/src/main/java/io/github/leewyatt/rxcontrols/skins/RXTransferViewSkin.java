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
import javafx.beans.property.StringProperty;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Callback;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.BitSet;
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
    private static final PseudoClass SELECTABLE = PseudoClass.getPseudoClass("selectable");
    private static final PseudoClass NO_CURSOR = PseudoClass.getPseudoClass("no-cursor");
    private final InvalidationListener skinListener = ignored -> activate();
    private final TransferModel<T, K> model;

    private final RXBox container = new RXBox();
    private final RXBox actions = new RXBox();
    private final RXButton addButton = actionButton("add-button");
    private final RXButton addAllButton = actionButton("add-all-button");
    private final RXButton removeButton = actionButton("remove-button");
    private final RXButton removeAllButton = actionButton("remove-all-button");
    private SideView source;
    private SideView target;
    private boolean active;
    private boolean clearingQueries;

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
        actions.getStyleClass().add("actions");
        actions.getChildren().addAll(addButton, addAllButton, removeButton, removeAllButton);
        container.getChildren().addAll(source, actions, target);
        getChildren().add(container);

        disposer.registerEventHandler(addButton, ActionEvent.ACTION, e -> move(source, source.marked()));
        disposer.registerEventHandler(addAllButton, ActionEvent.ACTION, e -> move(source, source.allEligible()));
        disposer.registerEventHandler(removeButton, ActionEvent.ACTION, e -> move(target, target.marked()));
        disposer.registerEventHandler(removeAllButton, ActionEvent.ACTION, e -> move(target, target.allEligible()));
        disposer.registerListener(model.updateProperty(), (o, old, update) -> sync(update.kind()));
        disposer.registerListener(view.orientationProperty(), this::arrange);
        disposer.registerListener(view.searchableProperty(), this::updateSearch);
        disposer.registerListener(view.selectAllEnabledProperty(), this::updateHeaders);
        disposer.registerListener(view.summaryVisibleProperty(), this::updateHeaders);
        disposer.registerListener(source.title.visibleProperty(), this::updateHeaders);
        disposer.registerListener(target.title.visibleProperty(), this::updateHeaders);
        disposer.registerListener(view.sourceReorderableProperty(), this::updateSorting);
        disposer.registerListener(view.targetReorderableProperty(), this::updateSorting);
        disposer.registerListener(view.addValidatorProperty(), () -> refresh(source));
        disposer.registerListener(view.removeValidatorProperty(), () -> refresh(target));
        disposer.registerListener(view.converterProperty(), () -> refresh(null));
        disposer.registerListener(view.filterFactoryProperty(), () -> refresh(null));
        arrange();
        updateSorting();
        updateSearch();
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
        actions.setOrientation(vertical ? Orientation.HORIZONTAL : Orientation.VERTICAL);
        // Order buttons sit at the outer edge side by side, and share the leading edge when stacked.
        if (vertical) {
            target.actions.toBack();
        } else {
            target.actions.toFront();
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
        boolean enabled = getSkinnable().isSearchable();
        updateHeaders();
        if (!enabled) {
            clearQueries();
        }
        refresh(null);
    }

    private void clearQueries() {
        clearingQueries = true;
        try {
            source.query.clear();
            target.query.clear();
        } finally {
            clearingQueries = false;
        }
    }

    private void updateHeaders() {
        RXTransferView<T, K> view = getSkinnable();
        boolean selectAll = view.isSelectAllEnabled();
        boolean heading = selectAll || view.isSummaryVisible() || source.title.isVisible() || target.title.isVisible();
        for (SideView side : List.of(source, target)) {
            show(side.selectAll, selectAll);
            side.title.setLabelFor(selectAll ? side.selectAll : null);
            side.updateSelectAll();
            show(side.summary, view.isSummaryVisible());
            show(side.heading, heading);
            show(side.query, view.isSearchable());
            show(side.header, heading || view.isSearchable());
        }
    }

    private void updateSorting() {
        show(source.actions, getSkinnable().isSourceReorderable());
        show(target.actions, getSkinnable().isTargetReorderable());
        updateActions();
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
        project(changed, reset);
    }

    private void refresh(SideView side) {
        project(side, false);
    }

    private void project(SideView side, boolean reset) {
        if (side != target) {
            source.project(reset);
        }
        if (side != source) {
            target.project(reset);
        }
        updateActions();
    }

    private void updateActions() {
        source.updateState();
        target.updateState();
        int additions = source.selection.getSelectedIndices().size();
        int removals = target.selection.getSelectedIndices().size();
        addButton.setAccessibleText(Translations.format("RXTransferView.add", additions));
        removeButton.setAccessibleText(Translations.format("RXTransferView.remove", removals));
        addAllButton.setAccessibleText(Translations.format("RXTransferView.addAll", source.eligible));
        removeAllButton.setAccessibleText(Translations.format("RXTransferView.removeAll", target.eligible));
        addButton.setDisable(additions == 0);
        removeButton.setDisable(removals == 0);
        addAllButton.setDisable(source.eligible == 0);
        removeAllButton.setDisable(target.eligible == 0);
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
        for (int i = 0; i < destination.keys.size(); i++) {
            if (approved.contains(destination.keys.get(i))) {
                destination.list.scrollTo(i);
                break;
            }
        }
        from.focusAfterMove(destination);
    }

    // ==================== One side ====================

    private final class SideView extends HBox {
        private final Side side;
        private final RXButton upButton = actionButton("up-button");
        private final RXButton topButton = actionButton("top-button");
        private final RXButton downButton = actionButton("down-button");
        private final RXButton bottomButton = actionButton("bottom-button");
        private final VBox actions = new VBox(upButton, topButton, downButton, bottomButton);
        private final Label title = new Label();
        private final RXTextField query = new RXTextField();
        private final CheckBox selectAll = new CheckBox();
        private final RXListView<T> list = new RXListView<>();
        private final Label summary = new Label();
        private final HBox heading = new HBox(selectAll, title, summary);
        private final VBox header = new VBox(heading, query);
        private final VBox content = new VBox(header, list);
        private final TransferSelectionModel<T> selection = new TransferSelectionModel<>(list);
        private List<K> keys = List.of();
        private int total;
        private int eligible;
        private boolean updating;

        SideView(Side side) {
            this.side = side;
            RXTransferView<T, K> view = getSkinnable();
            getStyleClass().add(side == Side.SOURCE ? "source" : "target");
            actions.getStyleClass().add("actions");
            upButton.setAccessibleText(Translations.text("RXTransferView.up"));
            topButton.setAccessibleText(Translations.text("RXTransferView.top"));
            downButton.setAccessibleText(Translations.text("RXTransferView.down"));
            bottomButton.setAccessibleText(Translations.text("RXTransferView.bottom"));
            disposer.registerEventHandler(upButton, ActionEvent.ACTION, e -> reorder(Order.UP));
            disposer.registerEventHandler(topButton, ActionEvent.ACTION, e -> reorder(Order.TOP));
            disposer.registerEventHandler(downButton, ActionEvent.ACTION, e -> reorder(Order.DOWN));
            disposer.registerEventHandler(bottomButton, ActionEvent.ACTION, e -> reorder(Order.BOTTOM));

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

            summary.getStyleClass().add("summary");
            summary.setMinWidth(Region.USE_PREF_SIZE);
            summary.setMaxWidth(Double.MAX_VALUE);
            summary.setAlignment(Pos.CENTER_RIGHT);
            heading.getStyleClass().add("heading");
            heading.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(summary, Priority.ALWAYS);
            header.getStyleClass().add("header");
            header.setMinHeight(Region.USE_PREF_SIZE);
            Region searchIcon = new Region();
            searchIcon.getStyleClass().add("search-icon");
            RXSizing.lockToPrefSize(searchIcon);
            searchIcon.setMouseTransparent(true);
            query.setTrailing(searchIcon);
            query.setMinWidth(0);
            query.setPromptText(Translations.text("RXTransferView.search"));
            selectAll.setMinWidth(Region.USE_PREF_SIZE);
            list.setMinWidth(0);
            list.setSelectionModel(selection);
            list.setSelectionMode(SelectionMode.MULTIPLE);
            disposer.registerDisposeTask(() -> list.setPlaceholder(null));
            disposer.registerBinding(list.placeholderProperty(),
                    side == Side.SOURCE ? view.sourcePlaceholderProperty() : view.targetPlaceholderProperty());
            list.pseudoClassStateChanged(NO_CURSOR, list.getFocusedIndex() < 0);
            disposer.registerListener(list.focusedIndexProperty(),
                    () -> list.pseudoClassStateChanged(NO_CURSOR, list.getFocusedIndex() < 0));
            VBox.setVgrow(list, Priority.ALWAYS);
            content.getStyleClass().add("content");
            HBox.setHgrow(content, Priority.ALWAYS);
            getChildren().addAll(actions, content);
            RXBox.setGrow(this, Priority.ALWAYS);
            updateFactory();
            disposer.registerBinding(list.converterProperty(), view.converterProperty());
            disposer.registerListener(view.cellFactoryProperty(), this::updateFactory);
            disposer.registerListener(query.textProperty(), () -> {
                if (!clearingQueries) {
                    refresh(this);
                }
            });
            disposer.registerListener(selection.getSelectedItems(), () -> {
                if (!updating) {
                    updateActions();
                }
            });
            disposer.registerEventHandler(query, ActionEvent.ACTION, event -> {
                event.consume();
                list.requestFocus();
            });
            disposer.registerEventHandler(title, MouseEvent.MOUSE_CLICKED, event -> {
                if (event.getButton() == MouseButton.PRIMARY && !selectAll.isDisabled()) {
                    event.consume();
                    selectAll.requestFocus();
                    selectAll.fire();
                }
            });
            disposer.registerEventHandler(selectAll, ActionEvent.ACTION, event -> {
                if (selectAll.isSelected()) {
                    selection.selectAll();
                } else {
                    selection.clearSelection();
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
                RXListCell<T> cell = factory == null ? null : factory.call(side);
                return cell != null ? cell : new TextCell();
            });
        }

        private final class TextCell extends RXListCell<T> {

            /** {@inheritDoc} */
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                boolean restricted = !empty && !selection.allows(getIndex());
                pseudoClassStateChanged(RESTRICTED, restricted);
                String text = empty ? null : primaryText(item);
                if (restricted) {
                    text = side == Side.SOURCE ? Translations.format("RXTransferView.cannotAdd", text)
                            : Translations.format("RXTransferView.cannotRemove", text);
                }
                setText(text);
                setGraphic(null);
            }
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
            } else if (actions.isVisible() && event.isAltDown()
                    && (key == KeyCode.UP || key == KeyCode.DOWN)) {
                event.consume();
                reorder(key == KeyCode.UP ? Order.UP : Order.DOWN);
            }
        }

        private void activateRow(RXListViewActionEvent<T> event) {
            int index = event.getIndex();
            if (getSkinnable().isTransferOnDoubleClick() && event.getListView() == list
                    && index >= 0 && index < keys.size()
                    && list.getItems().get(index) == event.getItem()) {
                move(this, Set.of(keys.get(index)));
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
            Set<K> approved = approve(marked());
            if (approved.isEmpty()) {
                return;
            }
            long revision = model.revision();
            model.reorder(side == Side.SOURCE, approved, order);
            if (active && model.revision() == revision + 1) {
                focusList();
            }
        }

        private Set<K> allEligible() {
            Set<K> result = new HashSet<>();
            for (int i = 0; i < keys.size(); i++) {
                if (selection.allows(i)) {
                    result.add(keys.get(i));
                }
            }
            return result;
        }

        private Set<K> marked() {
            Set<K> result = new HashSet<>();
            for (int index : selection.getSelectedIndices()) {
                result.add(keys.get(index));
            }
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

        private void project(boolean reset) {
            Map<K, T> catalog = model.catalog();
            List<K> assigned = model.targetKeys();
            boolean available = side == Side.SOURCE;
            Set<K> excluded = available ? new HashSet<>(assigned) : Set.of();
            Predicate<T> allowed = validator();
            Predicate<T> matches = matcher();
            List<T> items = new ArrayList<>();
            List<K> next = new ArrayList<>();
            BitSet eligibleIndices = new BitSet();
            for (K key : available ? catalog.keySet() : assigned) {
                if (excluded.contains(key)) {
                    continue;
                }
                T item = catalog.get(key);
                if (matches.test(item)) {
                    if (allowed == null || allowed.test(item)) {
                        eligibleIndices.set(next.size());
                    }
                    next.add(key);
                    items.add(item);
                }
            }
            Set<K> retained = reset ? Set.of() : marked();
            int cursor = list.getFocusedIndex();
            K focused = cursor >= 0 && cursor < keys.size() ? keys.get(cursor) : null;
            total = available ? catalog.size() - assigned.size() : assigned.size();
            eligible = eligibleIndices.cardinality();
            updating = true;
            try {
                // The generic list selects a neighbor on removal. Restore only surviving keys.
                selection.clearSelection();
                selection.replaceEligibility(eligibleIndices);
                replaceRows(next, items, reset);
                if (!retained.isEmpty()) {
                    List<Integer> indices = new ArrayList<>();
                    for (int i = 0; i < next.size(); i++) {
                        if (retained.contains(next.get(i))) {
                            indices.add(i);
                        }
                    }
                    selection.clearAndSelectIndices(indices, next.indexOf(focused));
                }
            } finally {
                updating = false;
            }
        }

        private void replaceRows(List<K> next, List<T> items, boolean reset) {
            List<K> previous = keys;
            keys = next;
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
            boolean selectable = selectAll.isVisible() && eligible > 0;
            selectAll.setDisable(!selectable);
            title.pseudoClassStateChanged(SELECTABLE, selectable);
        }

        private void updateState() {
            List<Integer> indices = selection.getSelectedIndices();
            int count = indices.size();
            boolean blocked = !actions.isVisible() || !query.getText().isBlank() || count == 0;
            boolean atStart = blocked || indices.get(count - 1) == count - 1;
            boolean atEnd = blocked || indices.get(0) == keys.size() - count;
            upButton.setDisable(atStart);
            topButton.setDisable(atStart);
            downButton.setDisable(atEnd);
            bottomButton.setDisable(atEnd);

            selectAll.setAccessibleText(Translations.format("RXTransferView.selectAll", eligible));
            updateSelectAll();
            selectAll.setSelected(eligible > 0 && count == eligible);
            selectAll.setIndeterminate(count > 0 && count < eligible);
            summary.setAccessibleText(Translations.format("RXTransferView.summary", count, keys.size(), total));
            summary.setText(Translations.format("RXTransferView.count", count, eligible));
        }

        void focusAfterMove(SideView destination) {
            if (!keys.isEmpty()) {
                focusList();
            } else if (query.isVisible()) {
                query.requestFocus();
            } else {
                destination.list.requestFocus();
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
}
