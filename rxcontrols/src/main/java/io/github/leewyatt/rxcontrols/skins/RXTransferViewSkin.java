package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCheckBox;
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
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.HPos;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.TilePane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Two independently filtered lists with shared transfer actions and optional target ordering.
 * @param <T> item type
 * @param <K> key type
 */
public class RXTransferViewSkin<T, K> extends RXSkinBase<RXTransferView<T, K>> {

    // Reserve five digits and the local grouping separator so marking rows keeps both lists in place.
    private static final int RESERVED_COUNT = 88_888;
    private static final PseudoClass RESTRICTED = PseudoClass.getPseudoClass("restricted");
    private final InvalidationListener skinListener = ignored -> activate();
    private final TransferModel<T, K> model;

    private final GridPane container = new GridPane();
    private final TilePane actions = new TilePane();
    private final HBox orderActions = new HBox();
    private final RXButton addButton = transferButton(Translations.format("RXTransferView.add", RESERVED_COUNT));
    private final RXButton removeButton = transferButton(Translations.format("RXTransferView.remove", RESERVED_COUNT));
    private final RXButton upButton = new RXButton(Translations.text("RXTransferView.up"));
    private final RXButton downButton = new RXButton(Translations.text("RXTransferView.down"));
    private final Label message = new Label();
    private SideView source;
    private SideView target;
    private boolean active;
    private boolean clearingQueries;
    private long projection;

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
        orderActions.getStyleClass().add("actions");
        addButton.getStyleClass().add("add-button");
        removeButton.getStyleClass().add("remove-button");
        upButton.getStyleClass().add("up-button");
        downButton.getStyleClass().add("down-button");
        message.getStyleClass().add("message");
        message.setMinWidth(0);
        message.setMaxWidth(Double.MAX_VALUE);
        actions.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        actions.setTileAlignment(Pos.CENTER);
        addButton.setMaxWidth(Double.MAX_VALUE);
        removeButton.setMaxWidth(Double.MAX_VALUE);
        actions.getChildren().addAll(addButton, removeButton);
        orderActions.getChildren().addAll(upButton, downButton);
        target.getChildren().add(orderActions);
        container.getChildren().addAll(source, actions, target, message);
        getChildren().add(container);

        disposer.registerEventHandler(addButton, ActionEvent.ACTION, e -> move(source, source.marked()));
        disposer.registerEventHandler(removeButton, ActionEvent.ACTION, e -> move(target, target.marked()));
        disposer.registerEventHandler(upButton, ActionEvent.ACTION, e -> reorder(true));
        disposer.registerEventHandler(downButton, ActionEvent.ACTION, e -> reorder(false));
        disposer.registerListener(model.updateProperty(), (o, old, update) -> sync(update.kind()));
        disposer.registerListener(view.orientationProperty(), this::arrange);
        disposer.registerListener(view.searchableProperty(), this::updateSearch);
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
        projection++;
        getChildren().remove(container);
    }

    // ==================== Layout ====================

    private static RXButton transferButton(String reservedCaption) {
        return new RXButton() {
            private final Text measure = new Text(reservedCaption);

            /** {@inheritDoc} */
            @Override
            protected double computePrefWidth(double height) {
                measure.setFont(getFont());
                double reserved = snappedLeftInset() + getLabelPadding().getLeft()
                        + measure.getLayoutBounds().getWidth() + getLabelPadding().getRight() + snappedRightInset();
                return Math.max(super.computePrefWidth(height), reserved);
            }
        };
    }

    private void arrange() {
        boolean vertical = getSkinnable().getOrientation() == Orientation.VERTICAL;
        actions.setOrientation(vertical ? Orientation.HORIZONTAL : Orientation.VERTICAL);
        actions.setPrefColumns(vertical ? 2 : 1);
        actions.setPrefRows(vertical ? 1 : 2);
        GridPane.setConstraints(source, 0, 0);
        GridPane.setConstraints(actions, vertical ? 0 : 1, vertical ? 1 : 0, 1, 1, HPos.CENTER, VPos.CENTER);
        GridPane.setConstraints(target, vertical ? 0 : 2, vertical ? 2 : 0);
        GridPane.setConstraints(message, 0, vertical ? 3 : 1, GridPane.REMAINING, 1);
        if (vertical) {
            container.getColumnConstraints().setAll(listColumn());
            container.getRowConstraints().setAll(listRow(), new RowConstraints(), listRow(), new RowConstraints());
        } else {
            container.getColumnConstraints().setAll(listColumn(), new ColumnConstraints(), listColumn());
            container.getRowConstraints().setAll(listRow(), new RowConstraints());
        }
    }

    private ColumnConstraints listColumn() {
        ColumnConstraints column = new ColumnConstraints();
        column.setHgrow(Priority.ALWAYS);
        return column;
    }

    private RowConstraints listRow() {
        RowConstraints row = new RowConstraints();
        row.setVgrow(Priority.ALWAYS);
        return row;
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
        show(source.query, enabled);
        show(target.query, enabled);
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

    private void updateSorting() {
        show(orderActions, getSkinnable().isTargetReorderable());
        updateActions();
        showOrderingHint();
    }

    private void showOrderingHint() {
        message.setText(orderActions.isVisible() && !target.query.getText().isBlank()
                ? Translations.text("RXTransferView.clearFilter") : "");
    }

    private void sync(Kind kind) {
        if (kind == Kind.LOAD) {
            clearQueries();
        }
        boolean reset = kind == Kind.LOAD || kind == Kind.REPLACE;
        project(kind == Kind.REORDER ? target : null, reset);
    }

    private void refresh(SideView side) {
        project(side, false);
    }

    private void project(SideView side, boolean reset) {
        long current = ++projection;
        if (side != target) {
            source.project(reset, current);
        }
        if (current == projection && side != source) {
            target.project(reset, current);
        }
        if (current == projection) {
            updateActions();
            showOrderingHint();
        }
    }

    private void updateActions() {
        int additions = source.describe();
        int removals = target.describe();
        addButton.setText(Translations.format("RXTransferView.add", additions));
        removeButton.setText(Translations.format("RXTransferView.remove", removals));
        addButton.setDisable(additions == 0);
        removeButton.setDisable(removals == 0);
        List<Integer> indices = target.selection.getSelectedIndices();
        boolean blocked = !orderActions.isVisible() || !target.query.getText().isBlank() || indices.isEmpty();
        upButton.setDisable(blocked || indices.get(indices.size() - 1) == indices.size() - 1);
        downButton.setDisable(blocked || indices.get(0) == target.keys.size() - indices.size());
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
        int hidden = approved.size();
        int first = -1;
        for (int i = 0; i < destination.keys.size(); i++) {
            if (approved.contains(destination.keys.get(i))) {
                hidden--;
                if (first < 0) {
                    first = i;
                }
            }
        }
        if (hidden == 0) {
            message.setText(from == source ? Translations.format("RXTransferView.added", approved.size())
                    : Translations.format("RXTransferView.removed", approved.size()));
        } else {
            message.setText(from == source ? Translations.format("RXTransferView.addedHidden", approved.size(), hidden)
                    : Translations.format("RXTransferView.removedHidden", approved.size(), hidden));
        }
        if (first >= 0) {
            destination.list.scrollTo(first);
        }
        from.focusAfterMove(destination);
    }

    private void reorder(boolean up) {
        if (up ? upButton.isDisabled() : downButton.isDisabled()) {
            return;
        }
        Set<K> marked = target.approve(target.marked());
        if (marked.isEmpty()) {
            return;
        }
        long revision = model.revision();
        model.reorder(marked, up);
        if (active && model.revision() == revision + 1) {
            target.focusList();
        }
    }

    // ==================== One side ====================

    private final class SideView extends VBox {
        private final Side side;
        private final Label title = new Label();
        private final RXTextField query = new RXTextField();
        private final RXCheckBox selectAll = new RXCheckBox();
        private final RXListView<T> list = new RXListView<>();
        private final Label placeholder = new Label();
        private final Label summary = new Label();
        private final TransferSelectionModel<T> selection = new TransferSelectionModel<>(list);
        private List<K> keys = List.of();
        private int total;
        private int eligible;
        private boolean updating;

        SideView(Side side) {
            this.side = side;
            RXTransferView<T, K> view = getSkinnable();
            getStyleClass().add(side == Side.SOURCE ? "source" : "target");
            title.getStyleClass().add("title");
            title.setTooltip(new Tooltip());
            summary.getStyleClass().add("summary");
            title.setMinWidth(0);
            title.setMaxWidth(Double.MAX_VALUE);
            summary.setMinWidth(0);
            summary.setMaxWidth(Double.MAX_VALUE);
            query.setMinWidth(0);
            query.setPromptText(Translations.text("RXTransferView.search"));
            selectAll.setAllowIndeterminate(false);
            selectAll.setMinWidth(0);
            list.setMinWidth(0);
            list.setSelectionModel(selection);
            list.setSelectionMode(SelectionMode.MULTIPLE);
            list.setPlaceholder(placeholder);
            VBox.setVgrow(list, Priority.ALWAYS);
            getChildren().addAll(title, query, selectAll, list, summary);
            updateTitle();
            updateFactory();
            disposer.registerListener(side == Side.SOURCE ? view.sourceHeaderTextProperty()
                    : view.targetHeaderTextProperty(), this::updateTitle);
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
                    showOrderingHint();
                }
            });
            disposer.registerEventHandler(query, ActionEvent.ACTION, event -> {
                event.consume();
                list.requestFocus();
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

        private void updateTitle() {
            RXTransferView<T, K> view = getSkinnable();
            String text = side == Side.SOURCE ? view.getSourceHeaderText() : view.getTargetHeaderText();
            String name = text == null || text.isEmpty()
                    ? Translations.text(side == Side.SOURCE ? "RXTransferView.source" : "RXTransferView.target")
                    : text;
            title.setText(name);
            title.getTooltip().setText(name);
            show(title, text == null || !text.isEmpty());
            list.setAccessibleText(name);
            query.setAccessibleText(Translations.format("RXTransferView.searchIn", name));
        }

        private void updateFactory() {
            var factory = getSkinnable().getCellFactory();
            list.setCellFactory(owner -> {
                RXListCell<T> cell = factory == null ? null : factory.call(side);
                return cell != null ? cell : new TextCell();
            });
        }

        private final class TextCell extends RXListCell<T> {
            private final Tooltip fullText = new Tooltip();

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
                fullText.setText(text);
                setTooltip(empty ? null : fullText);
            }
        }

        private void handleKey(KeyEvent event) {
            if (event.getTarget() != list) {
                return;
            }
            KeyCode key = event.getCode();
            if (key == KeyCode.ENTER && (list.getFocusedIndex() < 0 || list.getFocusedIndex() >= keys.size())) {
                // Otherwise Enter could invoke the surrounding dialog's default button.
                event.consume();
                message.setText(keys.isEmpty() ? placeholder.getText() : Translations.text("RXTransferView.choose"));
            } else if (side == Side.TARGET && orderActions.isVisible() && event.isAltDown()
                    && (key == KeyCode.UP || key == KeyCode.DOWN)) {
                event.consume();
                reorder(key == KeyCode.UP);
            }
        }

        private void activateRow(RXListViewActionEvent<T> event) {
            int index = event.getIndex();
            if (event.getListView() == list && index >= 0 && index < keys.size()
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
            var factory = view.getFilterFactory();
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

        private Set<K> marked() {
            Set<K> result = new HashSet<>();
            for (int index : selection.getSelectedIndices()) {
                result.add(keys.get(index));
            }
            return result;
        }

        private Set<K> approve(Set<K> requested) {
            long current = projection;
            Predicate<T> allowed = validator();
            Predicate<T> matches = matcher();
            Set<K> approved = new HashSet<>();
            for (K key : requested) {
                if (current != projection) {
                    return Set.of();
                }
                T item = model.catalog().get(key);
                if (item != null && matches.test(item) && current == projection
                        && (allowed == null || allowed.test(item))) {
                    approved.add(key);
                }
            }
            if (current != projection) {
                return Set.of();
            }
            if (approved.size() != requested.size()) {
                refresh(this);
                if (projection != current + 1) {
                    return Set.of();
                }
                if (approved.isEmpty() && active) {
                    message.setText(Translations.text("RXTransferView.noEligible"));
                }
            }
            return approved;
        }

        private void project(boolean reset, long current) {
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
                if (current != projection) {
                    return;
                }
                if (excluded.contains(key)) {
                    continue;
                }
                T item = catalog.get(key);
                if (matches.test(item) && current == projection) {
                    if (allowed == null || allowed.test(item)) {
                        eligibleIndices.set(next.size());
                    }
                    next.add(key);
                    items.add(item);
                }
            }
            if (current != projection) {
                return;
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

        int describe() {
            int count = selection.getSelectedIndices().size();
            selectAll.setText(Translations.format("RXTransferView.selectAll", eligible));
            selectAll.setDisable(eligible == 0);
            selectAll.setSelected(eligible > 0 && count == eligible);
            selectAll.setIndeterminate(count > 0 && count < eligible);
            summary.setText(Translations.format("RXTransferView.summary", count, keys.size(), total));
            placeholder.setText(total == 0 ? Translations.text("RXTransferView.empty")
                    : Translations.text("RXTransferView.noMatches"));
            return count;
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
