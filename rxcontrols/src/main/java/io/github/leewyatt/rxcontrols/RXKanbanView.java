package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.event.RXKanbanCardActionEvent;
import io.github.leewyatt.rxcontrols.event.RXKanbanCardMovedEvent;
import io.github.leewyatt.rxcontrols.event.RXKanbanColumnMovedEvent;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.RXKanbanViewSkin;
import javafx.animation.Interpolator;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ObjectPropertyBase;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.CssMetaData;
import javafx.css.PseudoClass;
import javafx.css.Styleable;
import javafx.css.StyleableBooleanProperty;
import javafx.css.StyleableDoubleProperty;
import javafx.css.StyleableObjectProperty;
import javafx.css.StyleableProperty;
import javafx.css.converter.BooleanConverter;
import javafx.css.converter.DurationConverter;
import javafx.css.converter.EnumConverter;
import javafx.css.converter.InsetsConverter;
import javafx.css.converter.SizeConverter;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;
import javafx.scene.layout.Region;
import javafx.util.Callback;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/**
 * A kanban board control: a horizontal row of columns (e.g. TODO / DOING / DONE),
 * each holding a vertically scrolling, virtualized list of cards. Cards can be
 * reordered within a column and dragged across columns; columns can be reordered
 * by their headers. The control is a generic {@code T} container — cards are the
 * user's own type, rendered by the {@link #cardCellFactoryProperty() cardCellFactory}.
 *
 * <p>Data lives in {@link #getColumns() columns}, an observable list of
 * {@link RXKanbanColumn} models; each column embeds its own observable cards list.
 * Selection and focus are board-level: each is a column plus a card index
 * ({@code selectedColumn} + {@code selectedCardIndex}, {@code focusedColumn} +
 * {@code focusedCardIndex}), set by the user or with {@link #select(RXKanbanColumn, int)}
 * and {@link #focus(RXKanbanColumn, int)}; {@code selectedCard} and
 * {@code focusedCard} are the cards they point at. As in a {@code ListView}, the
 * default skin keeps them on their card when cards are added, removed or reordered
 * in its column. It also keeps them on their card through a {@code setAll} that puts
 * the same cards back in a new order, where a {@code ListView} clears its selection.
 * Removing the card moves them to the card before it, or to the new first card when
 * it was first; replacing it with another card keeps the index.
 *
 * <p>Drag-and-drop is pointer-based and toggled via {@link #cardDragEnabledProperty()
 * cardDragEnabled} and {@link #columnReorderEnabledProperty() columnReorderEnabled}
 * (set both {@code false} for a read-only board). A drop fires a vetoable
 * {@link RXKanbanCardMovedEvent} before the built-in list mutation.
 *
 * @param <T> the card type
 */
public class RXKanbanView<T> extends Control {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-kanban-view";

    /**
     * Default horizontal space between columns, in pixels.
     */
    public static final double DEFAULT_COLUMN_SPACING = 12.0;

    /**
     * Default preferred column width, in pixels.
     */
    public static final double DEFAULT_PREF_COLUMN_WIDTH = 280.0;

    /**
     * Default distribution of the columns along the board, {@code START}.
     */
    public static final RXItemsJustify DEFAULT_COLUMNS_JUSTIFY = RXItemsJustify.START;

    /**
     * Default vertical space between cards in a column, in pixels.
     */
    public static final double DEFAULT_CARD_SPACING = 8.0;

    /**
     * Default preferred card height, in pixels.
     */
    public static final double DEFAULT_PREF_CARD_HEIGHT = 96.0;

    /**
     * Default padding around a column's cards, 6 pixels on every side.
     */
    public static final Insets DEFAULT_COLUMN_CONTENT_PADDING = new Insets(6.0);

    /**
     * Default interpolator of the card and column animations, {@code EASE_BOTH}.
     */
    public static final Interpolator DEFAULT_ANIMATION_INTERPOLATOR = Interpolator.EASE_BOTH;

    // USE_COMPUTED_SIZE (-1) is the "unset" sentinel (mirrors Region min/max): a negative
    // min disables shrinking, a negative max disables the stretch cap. 0 stays a real
    // value (min 0 = shrink to nothing, never scroll).
    private static final double DEFAULT_MIN_COLUMN_WIDTH = Region.USE_COMPUTED_SIZE;
    private static final double DEFAULT_MAX_COLUMN_WIDTH = Region.USE_COMPUTED_SIZE;
    private static final boolean DEFAULT_SMOOTH_SCROLLING = true;
    private static final RXSmoothScrollMode DEFAULT_SMOOTH_SCROLL_MODE = RXSmoothScrollOptions.DEFAULT_MODE;
    private static final boolean DEFAULT_ANIMATED = true;
    private static final Duration DEFAULT_ANIMATION_DURATION = Duration.millis(200.0);

    // ==================== Constructors ====================

    /**
     * Creates an empty kanban view.
     */
    public RXKanbanView() {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setAccessibleRole(AccessibleRole.PARENT);
        setAccessibleRoleDescription(Translations.text("RXKanbanView.roleDescription"));
        // The board is the single keyboard focus owner; cards are not Tab stops.
        setFocusTraversable(true);
    }

    /**
     * Creates a kanban view with the given columns.
     *
     * @param columns the initial columns
     */
    public RXKanbanView(ObservableList<RXKanbanColumn<T>> columns) {
        this();
        setColumns(columns);
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXKanbanViewSkin<>(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Nested Types ====================

    /**
     * Immutable value object passed to a kanban {@code dropValidator} while a card is
     * dragged over a candidate drop position. It describes the tentative move so the
     * validator can accept or reject it. {@code targetIndex} shares the coordinate
     * system of {@link RXKanbanCardMovedEvent#getToIndex()}
     * — the target column index after the source removal.
     *
     * @param <T> the card type
     */
    public static final class CardDropContext<T> {

        private final T card;
        private final RXKanbanColumn<T> sourceColumn;
        private final int sourceIndex;
        private final RXKanbanColumn<T> targetColumn;
        private final int targetIndex;

        /**
         * Creates a drop context.
         *
         * @param card         the card being dragged, possibly {@code null}
         * @param sourceColumn the column the card started in
         * @param sourceIndex  the card's index in the source column
         * @param targetColumn the candidate target column
         * @param targetIndex  the candidate target index (source-removed coordinate system)
         */
        public CardDropContext(T card, RXKanbanColumn<T> sourceColumn, int sourceIndex,
                               RXKanbanColumn<T> targetColumn, int targetIndex) {
            this.card = card;
            this.sourceColumn = sourceColumn;
            this.sourceIndex = sourceIndex;
            this.targetColumn = targetColumn;
            this.targetIndex = targetIndex;
        }

        /**
         * Returns the card being dragged.
         *
         * @return the card, possibly {@code null}
         */
        public T getCard() {
            return card;
        }

        /**
         * Returns the column the card started in.
         *
         * @return the source column
         */
        public RXKanbanColumn<T> getSourceColumn() {
            return sourceColumn;
        }

        /**
         * Returns the card's current index in the source column. When the source
         * column's cards change during the drag, this is where the card is now, not
         * where it was picked up.
         *
         * @return the source index
         */
        public int getSourceIndex() {
            return sourceIndex;
        }

        /**
         * Returns the candidate target column.
         *
         * @return the target column
         */
        public RXKanbanColumn<T> getTargetColumn() {
            return targetColumn;
        }

        /**
         * Returns the candidate target index in the target column, in the coordinate
         * system after the source removal.
         *
         * @return the target index
         */
        public int getTargetIndex() {
            return targetIndex;
        }
    }

    // ==================== Columns ====================

    private final ObjectProperty<ObservableList<RXKanbanColumn<T>>> columns =
            new SimpleObjectProperty<>(this, "columns", FXCollections.observableArrayList());

    /**
     * The board's columns, left to right. Never {@code null} by default; the whole
     * list may be replaced or its contents mutated.
     *
     * @return the columns property
     */
    public final ObjectProperty<ObservableList<RXKanbanColumn<T>>> columnsProperty() {
        return columns;
    }

    /**
     * Returns the columns list.
     *
     * @return the columns
     */
    public final ObservableList<RXKanbanColumn<T>> getColumns() {
        return columns.get();
    }

    /**
     * Sets the columns list.
     *
     * @param value the columns
     */
    public final void setColumns(ObservableList<RXKanbanColumn<T>> value) {
        columns.set(value);
    }

    // ==================== Card Cell Factory ====================

    private final ObjectProperty<Callback<RXKanbanView<T>, RXKanbanCardCell<T>>> cardCellFactory =
            new SimpleObjectProperty<>(this, "cardCellFactory");

    /**
     * Factory producing a card cell. The input is this view (not a single card); the
     * cell is recycled across cards via {@link RXKanbanCardCell#updateIndex(int)}.
     * When {@code null}, a default cell rendering the card's converter / {@code toString}
     * text is used.
     *
     * @return the card-cell-factory property
     */
    public final ObjectProperty<Callback<RXKanbanView<T>, RXKanbanCardCell<T>>> cardCellFactoryProperty() {
        return cardCellFactory;
    }

    /**
     * Returns the card cell factory.
     *
     * @return the card cell factory, or {@code null}
     */
    public final Callback<RXKanbanView<T>, RXKanbanCardCell<T>> getCardCellFactory() {
        return cardCellFactory.get();
    }

    /**
     * Sets the card cell factory.
     *
     * @param value the card cell factory, or {@code null} for the default cell
     */
    public final void setCardCellFactory(Callback<RXKanbanView<T>, RXKanbanCardCell<T>> value) {
        cardCellFactory.set(value);
    }

    // ==================== Converter ====================

    private final ObjectProperty<StringConverter<T>> converter =
            new SimpleObjectProperty<>(this, "converter");

    /**
     * Converter supplying the default cell's text. When {@code null}, the default
     * cell falls back to {@code card.toString()}.
     *
     * @return the converter property
     */
    public final ObjectProperty<StringConverter<T>> converterProperty() {
        return converter;
    }

    /**
     * Returns the converter.
     *
     * @return the converter, or {@code null}
     */
    public final StringConverter<T> getConverter() {
        return converter.get();
    }

    /**
     * Sets the converter.
     *
     * @param value the converter, or {@code null}
     */
    public final void setConverter(StringConverter<T> value) {
        converter.set(value);
    }

    // ==================== Column Header Factory ====================

    private final ObjectProperty<Callback<RXKanbanColumn<T>, Node>> columnHeaderFactory =
            new SimpleObjectProperty<>(this, "columnHeaderFactory");

    /**
     * Factory producing a column's header node (title, count pill, actions,
     * collapse arrow). The input is the column model. When {@code null}, a default
     * header binding the column's title and card count is used.
     *
     * @return the column-header-factory property
     */
    public final ObjectProperty<Callback<RXKanbanColumn<T>, Node>> columnHeaderFactoryProperty() {
        return columnHeaderFactory;
    }

    /**
     * Returns the column header factory.
     *
     * @return the column header factory, or {@code null}
     */
    public final Callback<RXKanbanColumn<T>, Node> getColumnHeaderFactory() {
        return columnHeaderFactory.get();
    }

    /**
     * Sets the column header factory.
     *
     * @param value the column header factory, or {@code null} for the default header
     */
    public final void setColumnHeaderFactory(Callback<RXKanbanColumn<T>, Node> value) {
        columnHeaderFactory.set(value);
    }

    // ==================== Column Footer Factory ====================

    private final ObjectProperty<Callback<RXKanbanColumn<T>, Node>> columnFooterFactory =
            new SimpleObjectProperty<>(this, "columnFooterFactory");

    /**
     * Factory producing a column's footer node (typically a "+ add card" slot). The
     * input is the column model. When {@code null}, no footer is rendered.
     *
     * @return the column-footer-factory property
     */
    public final ObjectProperty<Callback<RXKanbanColumn<T>, Node>> columnFooterFactoryProperty() {
        return columnFooterFactory;
    }

    /**
     * Returns the column footer factory.
     *
     * @return the column footer factory, or {@code null}
     */
    public final Callback<RXKanbanColumn<T>, Node> getColumnFooterFactory() {
        return columnFooterFactory.get();
    }

    /**
     * Sets the column footer factory.
     *
     * @param value the column footer factory, or {@code null} for no footer
     */
    public final void setColumnFooterFactory(Callback<RXKanbanColumn<T>, Node> value) {
        columnFooterFactory.set(value);
    }

    // ==================== Placeholder ====================

    private final ObjectProperty<Node> placeholder = new SimpleObjectProperty<>(this, "placeholder");

    /**
     * Node shown when the board has no columns. When {@code null}, nothing is shown.
     *
     * @return the placeholder property
     */
    public final ObjectProperty<Node> placeholderProperty() {
        return placeholder;
    }

    /**
     * Returns the board placeholder.
     *
     * @return the placeholder, or {@code null}
     */
    public final Node getPlaceholder() {
        return placeholder.get();
    }

    /**
     * Sets the board placeholder.
     *
     * @param value the placeholder, or {@code null}
     */
    public final void setPlaceholder(Node value) {
        placeholder.set(value);
    }

    // ==================== Empty Column Placeholder Factory ====================

    private final ObjectProperty<Callback<RXKanbanColumn<T>, Node>> emptyColumnPlaceholderFactory =
            new SimpleObjectProperty<>(this, "emptyColumnPlaceholderFactory");

    /**
     * Factory producing an empty column's placeholder ("drop here" hint). Must be a
     * factory rather than a single node because several columns may be empty at
     * once and a node has a single parent. When {@code null}, no per-column
     * placeholder is shown.
     *
     * @return the empty-column-placeholder-factory property
     */
    public final ObjectProperty<Callback<RXKanbanColumn<T>, Node>> emptyColumnPlaceholderFactoryProperty() {
        return emptyColumnPlaceholderFactory;
    }

    /**
     * Returns the empty-column placeholder factory.
     *
     * @return the empty-column placeholder factory, or {@code null}
     */
    public final Callback<RXKanbanColumn<T>, Node> getEmptyColumnPlaceholderFactory() {
        return emptyColumnPlaceholderFactory.get();
    }

    /**
     * Sets the empty-column placeholder factory.
     *
     * @param value the empty-column placeholder factory, or {@code null}
     */
    public final void setEmptyColumnPlaceholderFactory(Callback<RXKanbanColumn<T>, Node> value) {
        emptyColumnPlaceholderFactory.set(value);
    }

    // ==================== Selection ====================

    private final ReadOnlyObjectWrapper<RXKanbanColumn<T>> selectedColumn =
            new ReadOnlyObjectWrapper<>(this, "selectedColumn");
    private final ReadOnlyIntegerWrapper selectedCardIndex =
            new ReadOnlyIntegerWrapper(this, "selectedCardIndex", -1);
    private final ReadOnlyObjectWrapper<T> selectedCard =
            new ReadOnlyObjectWrapper<>(this, "selectedCard");

    /**
     * The column of the currently selected card, or {@code null} when nothing is
     * selected.
     *
     * @return the selected-column property
     */
    public final ReadOnlyObjectProperty<RXKanbanColumn<T>> selectedColumnProperty() {
        return selectedColumn.getReadOnlyProperty();
    }

    /**
     * Returns the selected card's column.
     *
     * @return the selected column, or {@code null}
     */
    public final RXKanbanColumn<T> getSelectedColumn() {
        return selectedColumn.get();
    }

    /**
     * The index within {@link #getSelectedColumn()} of the selected card, or
     * {@code -1} when nothing is selected.
     *
     * @return the selected-card-index property
     */
    public final ReadOnlyIntegerProperty selectedCardIndexProperty() {
        return selectedCardIndex.getReadOnlyProperty();
    }

    /**
     * Returns the selected card's index within its column.
     *
     * @return the selected card index, or {@code -1}
     */
    public final int getSelectedCardIndex() {
        return selectedCardIndex.get();
    }

    /**
     * The selected card: the card at {@code selectedCardIndex} in
     * {@code selectedColumn}, or {@code null} when nothing is selected or the index
     * is out of range.
     *
     * @return the selected-card property
     */
    public final ReadOnlyObjectProperty<T> selectedCardProperty() {
        return selectedCard.getReadOnlyProperty();
    }

    /**
     * Returns the selected card.
     *
     * @return the selected card, or {@code null}
     */
    public final T getSelectedCard() {
        return selectedCard.get();
    }

    /**
     * Selects the card at {@code cardIndex} in {@code column}; pass {@code null} and
     * {@code -1} to clear the selection. The keyboard focus stays where it is: call
     * {@link #focus(RXKanbanColumn, int)} as well to move it to the card.
     *
     * @param column    the column of the card to select, or {@code null}
     * @param cardIndex the card's index in {@code column}, or {@code -1}
     */
    public final void select(RXKanbanColumn<T> column, int cardIndex) {
        selectedColumn.set(column);
        selectedCardIndex.set(cardIndex);
        selectedCard.set(resolveCard(column, cardIndex));
    }

    // ==================== Focus ====================

    private final ReadOnlyObjectWrapper<RXKanbanColumn<T>> focusedColumn =
            new ReadOnlyObjectWrapper<>(this, "focusedColumn");
    private final ReadOnlyIntegerWrapper focusedCardIndex =
            new ReadOnlyIntegerWrapper(this, "focusedCardIndex", -1);
    private final ReadOnlyObjectWrapper<T> focusedCard =
            new ReadOnlyObjectWrapper<>(this, "focusedCard");

    /**
     * The column of the currently focused card, or {@code null} when nothing is
     * focused.
     *
     * @return the focused-column property
     */
    public final ReadOnlyObjectProperty<RXKanbanColumn<T>> focusedColumnProperty() {
        return focusedColumn.getReadOnlyProperty();
    }

    /**
     * Returns the focused card's column.
     *
     * @return the focused column, or {@code null}
     */
    public final RXKanbanColumn<T> getFocusedColumn() {
        return focusedColumn.get();
    }

    /**
     * The index within {@link #getFocusedColumn()} of the focused card, or
     * {@code -1} when nothing is focused.
     *
     * @return the focused-card-index property
     */
    public final ReadOnlyIntegerProperty focusedCardIndexProperty() {
        return focusedCardIndex.getReadOnlyProperty();
    }

    /**
     * Returns the focused card's index within its column.
     *
     * @return the focused card index, or {@code -1}
     */
    public final int getFocusedCardIndex() {
        return focusedCardIndex.get();
    }

    /**
     * The focused card: the card at {@code focusedCardIndex} in
     * {@code focusedColumn}, or {@code null} when nothing is focused or the index is
     * out of range.
     *
     * @return the focused-card property
     */
    public final ReadOnlyObjectProperty<T> focusedCardProperty() {
        return focusedCard.getReadOnlyProperty();
    }

    /**
     * Returns the focused card.
     *
     * @return the focused card, or {@code null}
     */
    public final T getFocusedCard() {
        return focusedCard.get();
    }

    /**
     * Moves the keyboard focus to the card at {@code cardIndex} in {@code column},
     * without changing the selection; pass {@code null} and {@code -1} to clear it.
     * Assistive technologies are told when the focus moves.
     *
     * @param column    the column of the card to focus, or {@code null}
     * @param cardIndex the card's index in {@code column}, or {@code -1}
     */
    public final void focus(RXKanbanColumn<T> column, int cardIndex) {
        boolean moved = column != getFocusedColumn() || cardIndex != getFocusedCardIndex();
        focusedColumn.set(column);
        focusedCardIndex.set(cardIndex);
        focusedCard.set(resolveCard(column, cardIndex));
        // Told once both the column and the index are set, so a screen reader never
        // reads a card from the new column at the old index.
        if (moved) {
            notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
        }
    }

    private static <T> T resolveCard(RXKanbanColumn<T> column, int index) {
        if (column == null || index < 0) {
            return null;
        }
        ObservableList<T> cards = column.getCards();
        return index < cards.size() ? cards.get(index) : null;
    }

    // ==================== Card Drag Enabled ====================

    private final BooleanProperty cardDragEnabled = new SimpleBooleanProperty(this, "cardDragEnabled", true);

    /**
     * Whether cards can be dragged (in-column reorder and cross-column move).
     *
     * @return the card-drag-enabled property
     */
    public final BooleanProperty cardDragEnabledProperty() {
        return cardDragEnabled;
    }

    /**
     * Returns whether card dragging is enabled.
     *
     * @return whether cards can be dragged
     */
    public final boolean isCardDragEnabled() {
        return cardDragEnabled.get();
    }

    /**
     * Sets whether card dragging is enabled.
     *
     * @param value {@code true} to enable card dragging
     */
    public final void setCardDragEnabled(boolean value) {
        cardDragEnabled.set(value);
    }

    // ==================== Column Reorder Enabled ====================

    private static final PseudoClass COLUMN_REORDER_PSEUDO_CLASS = PseudoClass.getPseudoClass("column-reorder");

    private final BooleanProperty columnReorderEnabled =
            new SimpleBooleanProperty(this, "columnReorderEnabled", false) {
                @Override
                protected void invalidated() {
                    pseudoClassStateChanged(COLUMN_REORDER_PSEUDO_CLASS, get());
                }
            };

    /**
     * Whether columns can be reordered by dragging their headers. Off by default.
     * A dragged column takes a neighbour's place once it covers more than half of it,
     * wherever the header was grabbed.
     * While on, the view carries the {@code :column-reorder} pseudo-class, which the
     * default style uses to show a grab cursor over the headers.
     *
     * @return the column-reorder-enabled property
     */
    public final BooleanProperty columnReorderEnabledProperty() {
        return columnReorderEnabled;
    }

    /**
     * Returns whether column reordering is enabled.
     *
     * @return whether columns can be reordered
     */
    public final boolean isColumnReorderEnabled() {
        return columnReorderEnabled.get();
    }

    /**
     * Sets whether column reordering is enabled.
     *
     * @param value {@code true} to enable column reordering
     */
    public final void setColumnReorderEnabled(boolean value) {
        columnReorderEnabled.set(value);
    }

    // ==================== Drop Validator ====================

    private final ObjectProperty<Predicate<CardDropContext<T>>> dropValidator =
            new SimpleObjectProperty<>(this, "dropValidator");

    /**
     * Predicate consulted while a card is dragged over a candidate drop position.
     * Returning {@code false} rejects the drop: no drop gap opens, the dragged card
     * dims, and releasing there fires no {@link RXKanbanCardMovedEvent}. When
     * {@code null}, every drop is allowed. WIP limits are soft and never rejected here.
     *
     * @return the drop-validator property
     */
    public final ObjectProperty<Predicate<CardDropContext<T>>> dropValidatorProperty() {
        return dropValidator;
    }

    /**
     * Returns the drop validator.
     *
     * @return the drop validator, or {@code null}
     */
    public final Predicate<CardDropContext<T>> getDropValidator() {
        return dropValidator.get();
    }

    /**
     * Sets the drop validator.
     *
     * @param value the drop validator, or {@code null} to allow every drop
     */
    public final void setDropValidator(Predicate<CardDropContext<T>> value) {
        dropValidator.set(value);
    }

    // ==================== On Card Action ====================

    private final ObjectProperty<EventHandler<RXKanbanCardActionEvent<T>>> onCardAction =
            new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXKanbanCardActionEvent.cardActionType(), get());
                }

                @Override
                public Object getBean() {
                    return RXKanbanView.this;
                }

                @Override
                public String getName() {
                    return "onCardAction";
                }
            };

    /**
     * Handler for card activation (double-click / Enter).
     *
     * @return the on-card-action property
     */
    public final ObjectProperty<EventHandler<RXKanbanCardActionEvent<T>>> onCardActionProperty() {
        return onCardAction;
    }

    /**
     * Returns the card-action handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXKanbanCardActionEvent<T>> getOnCardAction() {
        return onCardAction.get();
    }

    /**
     * Sets the card-action handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnCardAction(EventHandler<RXKanbanCardActionEvent<T>> value) {
        onCardAction.set(value);
    }

    // ==================== On Card Moved ====================

    private final ObjectProperty<EventHandler<RXKanbanCardMovedEvent<T>>> onCardMoved =
            new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXKanbanCardMovedEvent.cardMovedType(), get());
                }

                @Override
                public Object getBean() {
                    return RXKanbanView.this;
                }

                @Override
                public String getName() {
                    return "onCardMoved";
                }
            };

    /**
     * Handler for the vetoable card-move event fired before the built-in list
     * mutation. Consuming it skips the built-in {@code remove}/{@code add}.
     *
     * @return the on-card-moved property
     */
    public final ObjectProperty<EventHandler<RXKanbanCardMovedEvent<T>>> onCardMovedProperty() {
        return onCardMoved;
    }

    /**
     * Returns the card-moved handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXKanbanCardMovedEvent<T>> getOnCardMoved() {
        return onCardMoved.get();
    }

    /**
     * Sets the card-moved handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnCardMoved(EventHandler<RXKanbanCardMovedEvent<T>> value) {
        onCardMoved.set(value);
    }

    // ==================== On Column Moved ====================

    private final ObjectProperty<EventHandler<RXKanbanColumnMovedEvent<T>>> onColumnMoved =
            new ObjectPropertyBase<>() {
                @Override
                protected void invalidated() {
                    setEventHandler(RXKanbanColumnMovedEvent.columnMovedType(), get());
                }

                @Override
                public Object getBean() {
                    return RXKanbanView.this;
                }

                @Override
                public String getName() {
                    return "onColumnMoved";
                }
            };

    /**
     * Handler for the vetoable column-move event fired before the built-in reorder.
     *
     * @return the on-column-moved property
     */
    public final ObjectProperty<EventHandler<RXKanbanColumnMovedEvent<T>>> onColumnMovedProperty() {
        return onColumnMoved;
    }

    /**
     * Returns the column-moved handler.
     *
     * @return the handler, or {@code null}
     */
    public final EventHandler<RXKanbanColumnMovedEvent<T>> getOnColumnMoved() {
        return onColumnMoved.get();
    }

    /**
     * Sets the column-moved handler.
     *
     * @param value the handler, or {@code null}
     */
    public final void setOnColumnMoved(EventHandler<RXKanbanColumnMovedEvent<T>> value) {
        onColumnMoved.set(value);
    }

    // ==================== Column Spacing ====================

    private final DoubleProperty columnSpacing = new StyleableDoubleProperty(DEFAULT_COLUMN_SPACING) {
        @Override
        public CssMetaData<RXKanbanView<?>, Number> getCssMetaData() {
            return StyleableProperties.COLUMN_SPACING;
        }

        @Override
        public Object getBean() {
            return RXKanbanView.this;
        }

        @Override
        public String getName() {
            return "columnSpacing";
        }
    };

    /**
     * Horizontal gap between columns, in pixels. A negative value is clamped to
     * {@code 0}, a non-finite value falls back to the default, at layout time.
     *
     * @return the column-spacing property
     */
    public final DoubleProperty columnSpacingProperty() {
        return columnSpacing;
    }

    /**
     * Returns the column spacing.
     *
     * @return the column spacing
     */
    public final double getColumnSpacing() {
        return columnSpacing.get();
    }

    /**
     * Sets the column spacing.
     *
     * @param value the column spacing
     */
    public final void setColumnSpacing(double value) {
        columnSpacing.set(value);
    }

    // ==================== Pref Column Width ====================

    private final DoubleProperty prefColumnWidth = new StyleableDoubleProperty(DEFAULT_PREF_COLUMN_WIDTH) {
        @Override
        public CssMetaData<RXKanbanView<?>, Number> getCssMetaData() {
            return StyleableProperties.PREF_COLUMN_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXKanbanView.this;
        }

        @Override
        public String getName() {
            return "prefColumnWidth";
        }
    };

    /**
     * Target width of each column, in pixels (columns are never virtualized). A
     * non-positive or non-finite value is accepted but resolved to the default at
     * layout time.
     *
     * @return the pref-column-width property
     */
    public final DoubleProperty prefColumnWidthProperty() {
        return prefColumnWidth;
    }

    /**
     * Returns the preferred column width.
     *
     * @return the preferred column width
     */
    public final double getPrefColumnWidth() {
        return prefColumnWidth.get();
    }

    /**
     * Sets the preferred column width.
     *
     * @param value the preferred column width
     */
    public final void setPrefColumnWidth(double value) {
        prefColumnWidth.set(value);
    }

    // ==================== Min Column Width ====================

    private final DoubleProperty minColumnWidth = new StyleableDoubleProperty(DEFAULT_MIN_COLUMN_WIDTH) {
        @Override
        public CssMetaData<RXKanbanView<?>, Number> getCssMetaData() {
            return StyleableProperties.MIN_COLUMN_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXKanbanView.this;
        }

        @Override
        public String getName() {
            return "minColumnWidth";
        }
    };

    /**
     * Lower bound a column shrinks to when the board is too narrow to hold every
     * column at {@link #prefColumnWidthProperty() prefColumnWidth}. Columns shrink
     * evenly down to this width to stay on screen; only when even this width does
     * not fit does a horizontal scrollbar appear.
     *
     * <p>{@code 0} is a real bound: columns may shrink all the way to nothing, so the
     * board never scrolls unless the inter-column gaps alone exceed the available width.
     * A negative value — {@link Region#USE_COMPUTED_SIZE}
     * (the default) — disables shrinking, so columns keep their preferred width and the
     * board scrolls instead. A value at or above {@code prefColumnWidth} also disables
     * shrinking. Resolved at layout time.
     *
     * @return the min-column-width property
     */
    public final DoubleProperty minColumnWidthProperty() {
        return minColumnWidth;
    }

    /**
     * Returns the minimum column width.
     *
     * @return the minimum column width
     */
    public final double getMinColumnWidth() {
        return minColumnWidth.get();
    }

    /**
     * Sets the minimum column width.
     *
     * @param value the minimum column width
     */
    public final void setMinColumnWidth(double value) {
        minColumnWidth.set(value);
    }

    // ==================== Max Column Width ====================

    private final DoubleProperty maxColumnWidth = new StyleableDoubleProperty(DEFAULT_MAX_COLUMN_WIDTH) {
        @Override
        public CssMetaData<RXKanbanView<?>, Number> getCssMetaData() {
            return StyleableProperties.MAX_COLUMN_WIDTH;
        }

        @Override
        public Object getBean() {
            return RXKanbanView.this;
        }

        @Override
        public String getName() {
            return "maxColumnWidth";
        }
    };

    /**
     * Upper bound a column grows to when {@link #columnsJustifyProperty()
     * columnsJustify} is {@link RXItemsJustify#STRETCH} and the board is wider than
     * the columns need. A negative value — {@link Region#USE_COMPUTED_SIZE} (the
     * default) — means no cap: columns grow to fill all spare width. With a cap set,
     * once it is reached the filled block is centered. A cap below
     * {@code prefColumnWidth} is degenerate and is treated as {@code prefColumnWidth}
     * (so a cap of {@code 0} pins columns to their preferred width). Resolved at
     * layout time; it has no effect unless {@code columnsJustify} is {@code STRETCH}.
     *
     * @return the max-column-width property
     */
    public final DoubleProperty maxColumnWidthProperty() {
        return maxColumnWidth;
    }

    /**
     * Returns the maximum column width used in {@link RXItemsJustify#STRETCH} mode.
     *
     * @return the maximum column width
     */
    public final double getMaxColumnWidth() {
        return maxColumnWidth.get();
    }

    /**
     * Sets the maximum column width used in {@link RXItemsJustify#STRETCH} mode.
     *
     * @param value the maximum column width
     */
    public final void setMaxColumnWidth(double value) {
        maxColumnWidth.set(value);
    }

    // ==================== Columns Justify ====================

    private final ObjectProperty<RXItemsJustify> columnsJustify =
            new StyleableObjectProperty<>(DEFAULT_COLUMNS_JUSTIFY) {
                @Override
                public CssMetaData<RXKanbanView<?>, RXItemsJustify> getCssMetaData() {
                    return StyleableProperties.COLUMNS_JUSTIFY;
                }

                @Override
                public Object getBean() {
                    return RXKanbanView.this;
                }

                @Override
                public String getName() {
                    return "columnsJustify";
                }
            };

    /**
     * How the board uses spare horizontal width when it is wider than the columns
     * need: position the block ({@code START} / {@code CENTER} / {@code END}), grow
     * the gaps between columns ({@code SPACE_BETWEEN} / {@code SPACE_AROUND} /
     * {@code SPACE_EVENLY}) or grow the columns themselves ({@link RXItemsJustify#STRETCH},
     * capped by {@link #maxColumnWidthProperty() maxColumnWidth}). A {@code null}
     * value is treated as {@link RXItemsJustify#START}. This governs only the spare
     * width; when the board is too narrow, columns shrink toward
     * {@link #minColumnWidthProperty() minColumnWidth} regardless of this value.
     *
     * @return the columns-justify property
     */
    public final ObjectProperty<RXItemsJustify> columnsJustifyProperty() {
        return columnsJustify;
    }

    /**
     * Returns the column justification.
     *
     * @return the column justification, possibly {@code null}
     */
    public final RXItemsJustify getColumnsJustify() {
        return columnsJustify.get();
    }

    /**
     * Sets the column justification.
     *
     * @param value the column justification, or {@code null} for the default
     */
    public final void setColumnsJustify(RXItemsJustify value) {
        columnsJustify.set(value);
    }

    // ==================== Card Spacing ====================

    private final DoubleProperty cardSpacing = new StyleableDoubleProperty(DEFAULT_CARD_SPACING) {
        @Override
        public CssMetaData<RXKanbanView<?>, Number> getCssMetaData() {
            return StyleableProperties.CARD_SPACING;
        }

        @Override
        public Object getBean() {
            return RXKanbanView.this;
        }

        @Override
        public String getName() {
            return "cardSpacing";
        }
    };

    /**
     * Vertical gap between cards within a column, in pixels (the row gap of the
     * fixed-height virtualization). A negative value is clamped to {@code 0}, a
     * non-finite value falls back to the default, at layout time.
     *
     * @return the card-spacing property
     */
    public final DoubleProperty cardSpacingProperty() {
        return cardSpacing;
    }

    /**
     * Returns the card spacing.
     *
     * @return the card spacing
     */
    public final double getCardSpacing() {
        return cardSpacing.get();
    }

    /**
     * Sets the card spacing.
     *
     * @param value the card spacing
     */
    public final void setCardSpacing(double value) {
        cardSpacing.set(value);
    }

    // ==================== Pref Card Height ====================

    private final DoubleProperty prefCardHeight = new StyleableDoubleProperty(DEFAULT_PREF_CARD_HEIGHT) {
        @Override
        public CssMetaData<RXKanbanView<?>, Number> getCssMetaData() {
            return StyleableProperties.PREF_CARD_HEIGHT;
        }

        @Override
        public Object getBean() {
            return RXKanbanView.this;
        }

        @Override
        public String getName() {
            return "prefCardHeight";
        }
    };

    /**
     * Fixed height of each card, in pixels (the row height of the fixed-height
     * virtualization). Must be a concrete positive value; a non-positive or
     * non-finite value is accepted but resolved to the default at layout time (it
     * is the divisor of the virtualization, so it can never be {@code 0} / NaN).
     *
     * @return the pref-card-height property
     */
    public final DoubleProperty prefCardHeightProperty() {
        return prefCardHeight;
    }

    /**
     * Returns the preferred card height.
     *
     * @return the preferred card height
     */
    public final double getPrefCardHeight() {
        return prefCardHeight.get();
    }

    /**
     * Sets the preferred card height.
     *
     * @param value the preferred card height
     */
    public final void setPrefCardHeight(double value) {
        prefCardHeight.set(value);
    }

    // ==================== Column Content Padding ====================

    private final ObjectProperty<Insets> columnContentPadding =
            new StyleableObjectProperty<>(DEFAULT_COLUMN_CONTENT_PADDING) {
                @Override
                public CssMetaData<RXKanbanView<?>, Insets> getCssMetaData() {
                    return StyleableProperties.COLUMN_CONTENT_PADDING;
                }

                @Override
                public Object getBean() {
                    return RXKanbanView.this;
                }

                @Override
                public String getName() {
                    return "columnContentPadding";
                }
            };

    /**
     * Space between each column's content area (the scrolling card list, styleable
     * as {@code .column > .viewport}) and the column edges: top is the gap below the
     * header, bottom the gap above the column bottom (or the footer), left and right
     * the side gaps. Cards scroll and clip inside the content area. Initial value is
     * 6 pixels on every side; a {@code null} value falls back to that default, and a
     * negative or non-finite side is treated as {@code 0}, at layout time.
     *
     * @return the column-content-padding property
     */
    public final ObjectProperty<Insets> columnContentPaddingProperty() {
        return columnContentPadding;
    }

    /**
     * Returns the column content padding.
     *
     * @return the column content padding, possibly {@code null}
     */
    public final Insets getColumnContentPadding() {
        return columnContentPadding.get();
    }

    /**
     * Sets the column content padding.
     *
     * @param value the column content padding, or {@code null} for the default
     */
    public final void setColumnContentPadding(Insets value) {
        columnContentPadding.set(value);
    }

    // ==================== Smooth Scrolling ====================

    private final BooleanProperty smoothScrolling = new StyleableBooleanProperty(DEFAULT_SMOOTH_SCROLLING) {
        @Override
        public CssMetaData<RXKanbanView<?>, Boolean> getCssMetaData() {
            return StyleableProperties.SMOOTH_SCROLLING;
        }

        @Override
        public Object getBean() {
            return RXKanbanView.this;
        }

        @Override
        public String getName() {
            return "smoothScrolling";
        }
    };

    /**
     * Whether indirect wheel input scrolls with a smooth animation. When disabled,
     * wheel input is applied immediately while keeping the same boundary chaining
     * behavior; inertia that the platform sends after a trackpad flick still
     * scrolls. {@link #smoothScrollModeProperty() smoothScrollMode} chooses how the
     * animation moves and {@link #wheelMultiplierProperty() wheelMultiplier} how far
     * each scroll goes. Styleable via {@code -rx-smooth-scrolling}, so a stylesheet
     * can turn it off, for example to reduce motion.
     *
     * @return the smooth-scrolling property
     */
    public final BooleanProperty smoothScrollingProperty() {
        return smoothScrolling;
    }

    /**
     * Returns whether smooth wheel scrolling is enabled.
     *
     * @return {@code true} when smooth scrolling is enabled
     */
    public final boolean isSmoothScrolling() {
        return smoothScrolling.get();
    }

    /**
     * Sets whether smooth wheel scrolling is enabled.
     *
     * @param value {@code true} to enable smooth wheel scrolling
     */
    public final void setSmoothScrolling(boolean value) {
        smoothScrolling.set(value);
    }

    // ==================== Smooth Scroll Mode ====================

    private final ObjectProperty<RXSmoothScrollMode> smoothScrollMode =
            new StyleableObjectProperty<>(DEFAULT_SMOOTH_SCROLL_MODE) {
                @Override
                public CssMetaData<RXKanbanView<?>, RXSmoothScrollMode> getCssMetaData() {
                    return StyleableProperties.SMOOTH_SCROLL_MODE;
                }

                @Override
                public Object getBean() {
                    return RXKanbanView.this;
                }

                @Override
                public String getName() {
                    return "smoothScrollMode";
                }
            };

    /**
     * Smooth animation mode used while smooth scrolling is enabled.
     * {@link RXSmoothScrollMode#MOMENTUM MOMENTUM}, the default, turns wheel input
     * into velocity that decays; {@link RXSmoothScrollMode#TARGET TARGET} animates to
     * the target offset over {@code 200ms} with {@code EASE_OUT}. A {@code null} value
     * is treated as {@link RXSmoothScrollOptions#DEFAULT_MODE}. Styleable via
     * {@code -rx-smooth-scroll-mode} ({@code momentum} or {@code target}).
     *
     * @return the smooth-scroll mode property
     */
    public final ObjectProperty<RXSmoothScrollMode> smoothScrollModeProperty() {
        return smoothScrollMode;
    }

    /**
     * Returns the smooth scroll mode.
     *
     * @return the smooth scroll mode, possibly {@code null}
     */
    public final RXSmoothScrollMode getSmoothScrollMode() {
        return smoothScrollMode.get();
    }

    /**
     * Sets the smooth scroll mode.
     *
     * @param value the mode, or {@code null} for the default
     */
    public final void setSmoothScrollMode(RXSmoothScrollMode value) {
        smoothScrollMode.set(value);
    }

    // ==================== Wheel Multiplier ====================

    private final DoubleProperty wheelMultiplier =
            new StyleableDoubleProperty(RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER) {
                @Override
                public CssMetaData<RXKanbanView<?>, Number> getCssMetaData() {
                    return StyleableProperties.WHEEL_MULTIPLIER;
                }

                @Override
                public Object getBean() {
                    return RXKanbanView.this;
                }

                @Override
                public String getName() {
                    return "wheelMultiplier";
                }
            };

    /**
     * Multiplier applied to the distance of each wheel or trackpad scroll, in the
     * columns and across the board: {@code 2} scrolls twice as far, {@code 0.5} half
     * as far. It applies with smooth scrolling on or off, from the next scroll on; a
     * scroll already moving keeps its distance. A touch-screen drag is not scaled,
     * so the content stays under the finger. A non-finite value is treated as
     * {@link RXSmoothScrollOptions#DEFAULT_WHEEL_MULTIPLIER}. Styleable via
     * {@code -rx-wheel-multiplier}; write a plain number such as {@code 1.5}.
     *
     * @return the wheel-multiplier property
     */
    public final DoubleProperty wheelMultiplierProperty() {
        return wheelMultiplier;
    }

    /**
     * Returns the wheel multiplier.
     *
     * @return the wheel multiplier
     */
    public final double getWheelMultiplier() {
        return wheelMultiplier.get();
    }

    /**
     * Sets the wheel multiplier.
     *
     * @param value the wheel multiplier
     */
    public final void setWheelMultiplier(double value) {
        wheelMultiplier.set(value);
    }

    // ==================== Animated ====================

    private final BooleanProperty animated = new StyleableBooleanProperty(DEFAULT_ANIMATED) {
        @Override
        public CssMetaData<? extends Styleable, Boolean> getCssMetaData() {
            return StyleableProperties.ANIMATED;
        }

        @Override
        public Object getBean() {
            return RXKanbanView.this;
        }

        @Override
        public String getName() {
            return "animated";
        }
    };

    /**
     * Whether neighbour cards glide to their new positions when a card is dropped
     * and columns reflow. On by default; turning it off snaps every settle.
     *
     * @return the animated property
     */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    /**
     * Returns whether settle animation is enabled.
     *
     * @return whether settle animation is enabled
     */
    public final boolean isAnimated() {
        return animated.get();
    }

    /**
     * Sets whether settle animation is enabled.
     *
     * @param value whether settle animation is enabled
     */
    public final void setAnimated(boolean value) {
        animated.set(value);
    }

    // ==================== Animation Duration ====================

    private final ObjectProperty<Duration> animationDuration =
            new StyleableObjectProperty<>(DEFAULT_ANIMATION_DURATION) {
                @Override
                public CssMetaData<? extends Styleable, Duration> getCssMetaData() {
                    return StyleableProperties.ANIMATION_DURATION;
                }

                @Override
                public Object getBean() {
                    return RXKanbanView.this;
                }

                @Override
                public String getName() {
                    return "animationDuration";
                }
            };

    /**
     * Duration of a single settle glide. A {@code null}, non-positive, unknown or
     * indefinite value is accepted and disables animation, exactly like
     * {@code animated=false}.
     *
     * @return the animation-duration property
     */
    public final ObjectProperty<Duration> animationDurationProperty() {
        return animationDuration;
    }

    /**
     * Returns the settle-animation duration.
     *
     * @return the animation duration
     */
    public final Duration getAnimationDuration() {
        return animationDuration.get();
    }

    /**
     * Sets the settle-animation duration.
     *
     * @param value the duration; {@code null} or any non-positive value disables animation
     */
    public final void setAnimationDuration(Duration value) {
        animationDuration.set(value);
    }

    // ==================== Animation Interpolator ====================

    private final ObjectProperty<Interpolator> animationInterpolator =
            new SimpleObjectProperty<>(this, "animationInterpolator", DEFAULT_ANIMATION_INTERPOLATOR);

    /**
     * Interpolator for the settle glide. {@code null} falls back to
     * {@link Interpolator#EASE_BOTH}. Not styleable (no stable CSS converter).
     *
     * @return the animation-interpolator property
     */
    public final ObjectProperty<Interpolator> animationInterpolatorProperty() {
        return animationInterpolator;
    }

    /**
     * Returns the animation interpolator.
     *
     * @return the animation interpolator
     */
    public final Interpolator getAnimationInterpolator() {
        return animationInterpolator.get();
    }

    /**
     * Sets the animation interpolator.
     *
     * @param value the interpolator, or {@code null} for the default
     */
    public final void setAnimationInterpolator(Interpolator value) {
        animationInterpolator.set(value);
    }

    // ==================== CSS Metadata ====================

    private static final class StyleableProperties {

        private static final CssMetaData<RXKanbanView<?>, Number> COLUMN_SPACING =
                new CssMetaData<>("-rx-column-spacing", SizeConverter.getInstance(), DEFAULT_COLUMN_SPACING) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> n) {
                        return !n.columnSpacing.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXKanbanView<?> n) {
                        return (StyleableProperty<Number>) n.columnSpacingProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, Number> PREF_COLUMN_WIDTH =
                new CssMetaData<>("-rx-pref-column-width", SizeConverter.getInstance(), DEFAULT_PREF_COLUMN_WIDTH) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> n) {
                        return !n.prefColumnWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXKanbanView<?> n) {
                        return (StyleableProperty<Number>) n.prefColumnWidthProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, Number> MIN_COLUMN_WIDTH =
                new CssMetaData<>("-rx-min-column-width", SizeConverter.getInstance(), DEFAULT_MIN_COLUMN_WIDTH) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> n) {
                        return !n.minColumnWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXKanbanView<?> n) {
                        return (StyleableProperty<Number>) n.minColumnWidthProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, Number> MAX_COLUMN_WIDTH =
                new CssMetaData<>("-rx-max-column-width", SizeConverter.getInstance(), DEFAULT_MAX_COLUMN_WIDTH) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> n) {
                        return !n.maxColumnWidth.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXKanbanView<?> n) {
                        return (StyleableProperty<Number>) n.maxColumnWidthProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, RXItemsJustify> COLUMNS_JUSTIFY =
                new CssMetaData<>("-rx-columns-justify",
                        new EnumConverter<>(RXItemsJustify.class), DEFAULT_COLUMNS_JUSTIFY) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> n) {
                        return !n.columnsJustify.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<RXItemsJustify> getStyleableProperty(RXKanbanView<?> n) {
                        return (StyleableProperty<RXItemsJustify>) n.columnsJustifyProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, Number> CARD_SPACING =
                new CssMetaData<>("-rx-card-spacing", SizeConverter.getInstance(), DEFAULT_CARD_SPACING) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> n) {
                        return !n.cardSpacing.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXKanbanView<?> n) {
                        return (StyleableProperty<Number>) n.cardSpacingProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, Number> PREF_CARD_HEIGHT =
                new CssMetaData<>("-rx-pref-card-height", SizeConverter.getInstance(), DEFAULT_PREF_CARD_HEIGHT) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> n) {
                        return !n.prefCardHeight.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXKanbanView<?> n) {
                        return (StyleableProperty<Number>) n.prefCardHeightProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, Insets> COLUMN_CONTENT_PADDING =
                new CssMetaData<>("-rx-column-content-padding", InsetsConverter.getInstance(),
                        DEFAULT_COLUMN_CONTENT_PADDING) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> n) {
                        return !n.columnContentPadding.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Insets> getStyleableProperty(RXKanbanView<?> n) {
                        return (StyleableProperty<Insets>) n.columnContentPaddingProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, Boolean> ANIMATED =
                new CssMetaData<>("-fx-animated", BooleanConverter.getInstance(), DEFAULT_ANIMATED) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> n) {
                        return !n.animated.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXKanbanView<?> n) {
                        return (StyleableProperty<Boolean>) n.animatedProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, Duration> ANIMATION_DURATION =
                new CssMetaData<>("-rx-animation-duration", DurationConverter.getInstance(),
                        DEFAULT_ANIMATION_DURATION) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> n) {
                        return !n.animationDuration.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Duration> getStyleableProperty(RXKanbanView<?> n) {
                        return (StyleableProperty<Duration>) n.animationDurationProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, Boolean> SMOOTH_SCROLLING =
                new CssMetaData<>("-rx-smooth-scrolling", BooleanConverter.getInstance(),
                        DEFAULT_SMOOTH_SCROLLING) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> node) {
                        return !node.smoothScrolling.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Boolean> getStyleableProperty(RXKanbanView<?> node) {
                        return (StyleableProperty<Boolean>) node.smoothScrollingProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, RXSmoothScrollMode> SMOOTH_SCROLL_MODE =
                new CssMetaData<>("-rx-smooth-scroll-mode", new EnumConverter<>(RXSmoothScrollMode.class),
                        DEFAULT_SMOOTH_SCROLL_MODE) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> node) {
                        return !node.smoothScrollMode.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<RXSmoothScrollMode> getStyleableProperty(RXKanbanView<?> node) {
                        return (StyleableProperty<RXSmoothScrollMode>) node.smoothScrollModeProperty();
                    }
                };

        private static final CssMetaData<RXKanbanView<?>, Number> WHEEL_MULTIPLIER =
                new CssMetaData<>("-rx-wheel-multiplier", SizeConverter.getInstance(),
                        RXSmoothScrollOptions.DEFAULT_WHEEL_MULTIPLIER) {
                    @Override
                    public boolean isSettable(RXKanbanView<?> node) {
                        return !node.wheelMultiplier.isBound();
                    }

                    @Override
                    @SuppressWarnings("unchecked")
                    public StyleableProperty<Number> getStyleableProperty(RXKanbanView<?> node) {
                        return (StyleableProperty<Number>) node.wheelMultiplierProperty();
                    }
                };

        private static final List<CssMetaData<? extends Styleable, ?>> STYLEABLES;

        static {
            List<CssMetaData<? extends Styleable, ?>> styleables =
                    new ArrayList<>(Control.getClassCssMetaData());
            Collections.addAll(styleables, COLUMN_SPACING, PREF_COLUMN_WIDTH, MIN_COLUMN_WIDTH, MAX_COLUMN_WIDTH,
                    COLUMNS_JUSTIFY, CARD_SPACING, PREF_CARD_HEIGHT, COLUMN_CONTENT_PADDING, ANIMATED,
                    ANIMATION_DURATION, SMOOTH_SCROLLING, SMOOTH_SCROLL_MODE, WHEEL_MULTIPLIER);
            STYLEABLES = Collections.unmodifiableList(styleables);
        }
    }

    /**
     * Returns the CSS metadata associated with this class.
     *
     * @return the CSS metadata
     */
    public static List<CssMetaData<? extends Styleable, ?>> getClassCssMetaData() {
        return StyleableProperties.STYLEABLES;
    }

    /** {@inheritDoc} */
    @Override
    public List<CssMetaData<? extends Styleable, ?>> getControlCssMetaData() {
        return getClassCssMetaData();
    }
}
