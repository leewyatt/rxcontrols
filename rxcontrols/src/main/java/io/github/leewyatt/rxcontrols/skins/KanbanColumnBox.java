package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXKanbanColumn;
import io.github.leewyatt.rxcontrols.RXKanbanView;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.WeakListChangeListener;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.util.Callback;
import javafx.util.Duration;

import java.util.function.Consumer;

/**
 * Chrome container for one kanban column: it stacks the column header, the
 * virtualizing card viewport ({@code .content}), an optional footer and an empty-
 * state placeholder, and lays them out itself so each is a direct child styleable
 * as {@code .column > .header / .content / .footer / .placeholder}. The board skin
 * owns the horizontal arrangement of these boxes; this box owns one column's
 * vertical chrome.
 *
 * @param <T> the card type
 */
final class KanbanColumnBox<T> extends Region {

    private static final PseudoClass EMPTY_PSEUDO_CLASS = PseudoClass.getPseudoClass("empty");
    private static final PseudoClass DROP_TARGET_PSEUDO_CLASS = PseudoClass.getPseudoClass("drop-target");
    private static final PseudoClass OVER_LIMIT_PSEUDO_CLASS = PseudoClass.getPseudoClass("over-limit");
    private static final PseudoClass DRAGGING_PSEUDO_CLASS = PseudoClass.getPseudoClass("dragging");

    private final RXKanbanView<T> control;
    private final RXKanbanColumn<T> column;
    private final KanbanColumnViewport<T> viewport;

    private Node header;
    private Node footer;
    private Node placeholder;

    // Non-null only while the default (factory-less) header is in use, so column
    // property changes can refresh its text in place.
    private Label defaultTitleLabel;
    private Label wipIndicator;

    // The column model may outlive the board (an application-held model); strong
    // listeners would keep this box, the board and its scene reachable from it.
    private final InvalidationListener columnListener = obs -> refreshFromModel();
    private final InvalidationListener visibilityListener = obs -> animateVisibility();
    private final WeakInvalidationListener weakColumnListener = new WeakInvalidationListener(columnListener);
    private final WeakInvalidationListener weakVisibilityListener =
            new WeakInvalidationListener(visibilityListener);

    // Set by the board skin so board-level selection and focus follow their card when
    // this column's cards change.
    private Consumer<ListChangeListener.Change<? extends T>> cardsChangeHandler;
    private final ListChangeListener<T> cardsListener = change -> {
        if (cardsChangeHandler != null) {
            cardsChangeHandler.accept(change);
        }
    };
    private final WeakListChangeListener<T> weakCardsListener = new WeakListChangeListener<>(cardsListener);

    // Hide progress: 0 fully shown, 1 fully hidden. The board skin reads it to
    // interpolate this column's width to zero; the box reads it to fade its card area.
    // Animated by a Timeline when animation is enabled, else stepped.
    private final DoubleProperty hideProgress = new SimpleDoubleProperty(this, "hideProgress");
    private Timeline hideAnimation;

    // Set by the board skin so a hide-progress frame relays out the board (columns
    // reflow to the interpolating width).
    private Runnable boardRelayout;

    KanbanColumnBox(RXKanbanView<T> control, RXKanbanColumn<T> column) {
        this.control = control;
        this.column = column;
        getStyleClass().add("column");
        // The board skin positions every column box explicitly; keep the enclosing
        // .columns Pane from resizing it to its (chrome-only) preferred size.
        setManaged(false);
        viewport = new KanbanColumnViewport<>(control, column);
        viewport.setManaged(false);
        getChildren().add(viewport);

        rebuildHeader();
        rebuildFooter();
        rebuildPlaceholder();

        hideProgress.set(column.isVisible() ? 0.0 : 1.0);
        hideProgress.addListener(obs -> {
            if (boardRelayout != null) {
                boardRelayout.run();
            }
            requestLayout();
        });

        column.cardCountProperty().addListener(weakColumnListener);
        column.titleProperty().addListener(weakColumnListener);
        column.wipLimitProperty().addListener(weakColumnListener);
        column.visibleProperty().addListener(weakVisibilityListener);
        column.getCards().addListener(weakCardsListener);
        refreshFromModel();
    }

    // ==================== Accessors ====================

    KanbanColumnViewport<T> getViewport() {
        return viewport;
    }

    RXKanbanColumn<T> getColumn() {
        return column;
    }

    void setDropTarget(boolean dropTarget) {
        pseudoClassStateChanged(DROP_TARGET_PSEUDO_CLASS, dropTarget);
    }

    void setColumnDragging(boolean dragging) {
        pseudoClassStateChanged(DRAGGING_PSEUDO_CLASS, dragging);
    }

    /**
     * Whether {@code child} is this column's header node — the only slot a column
     * reorder drag may be armed from.
     *
     * @param child a direct child of this box
     * @return {@code true} if it is the header
     */
    boolean isHeaderNode(Node child) {
        return child != null && child == header;
    }

    void setCardsChangeHandler(Consumer<ListChangeListener.Change<? extends T>> cardsChangeHandler) {
        this.cardsChangeHandler = cardsChangeHandler;
    }

    void setBoardRelayout(Runnable boardRelayout) {
        this.boardRelayout = boardRelayout;
    }

    /**
     * This column's hide progress: 0 fully shown, 1 fully hidden. The board skin lerps
     * the column width from its full width to zero by it.
     *
     * @return the hide progress in {@code [0, 1]}
     */
    double getHideProgress() {
        return hideProgress.get();
    }

    // Drives hideProgress toward the model's visible state, animated when animation is
    // enabled (each frame relays out the board), else stepped.
    private void animateVisibility() {
        double target = column.isVisible() ? 0.0 : 1.0;
        if (hideAnimation != null) {
            hideAnimation.stop();
            hideAnimation = null;
        }
        if (!animationEnabled()) {
            hideProgress.set(target);
            return;
        }
        hideAnimation = new Timeline(new KeyFrame(control.getAnimationDuration(),
                new KeyValue(hideProgress, target, interpolatorOrDefault())));
        hideAnimation.setOnFinished(e -> hideAnimation = null);
        hideAnimation.play();
    }

    private boolean animationEnabled() {
        Duration duration = control.getAnimationDuration();
        return control.isAnimated() && getScene() != null
                && duration != null && !duration.isUnknown() && !duration.isIndefinite()
                && duration.greaterThan(Duration.ZERO);
    }

    private Interpolator interpolatorOrDefault() {
        Interpolator value = control.getAnimationInterpolator();
        return value == null ? RXKanbanView.DEFAULT_ANIMATION_INTERPOLATOR : value;
    }

    // ==================== Slot rebuilds ====================

    void rebuildHeader() {
        if (header != null) {
            getChildren().remove(header);
        }
        defaultTitleLabel = null;
        wipIndicator = null;
        Callback<RXKanbanColumn<T>, Node> factory = control.getColumnHeaderFactory();
        header = factory != null ? factory.call(column) : createDefaultHeader();
        if (header != null) {
            if (!header.getStyleClass().contains("header")) {
                header.getStyleClass().add("header");
            }
            header.setManaged(false);
            getChildren().add(header);
        }
        refreshFromModel();
    }

    void rebuildFooter() {
        if (footer != null) {
            getChildren().remove(footer);
            footer = null;
        }
        Callback<RXKanbanColumn<T>, Node> factory = control.getColumnFooterFactory();
        if (factory != null) {
            footer = factory.call(column);
            if (footer != null) {
                if (!footer.getStyleClass().contains("footer")) {
                    footer.getStyleClass().add("footer");
                }
                footer.setManaged(false);
                getChildren().add(footer);
            }
        }
    }

    void rebuildPlaceholder() {
        if (placeholder != null) {
            getChildren().remove(placeholder);
            placeholder = null;
        }
        Callback<RXKanbanColumn<T>, Node> factory = control.getEmptyColumnPlaceholderFactory();
        if (factory != null) {
            placeholder = factory.call(column);
            if (placeholder != null) {
                if (!placeholder.getStyleClass().contains("placeholder")) {
                    placeholder.getStyleClass().add("placeholder");
                }
                placeholder.setManaged(false);
                // Above the viewport so it covers the empty card area.
                getChildren().add(placeholder);
            }
        }
        refreshFromModel();
    }

    void rebuildCells() {
        viewport.recreateCells();
    }

    private Node createDefaultHeader() {
        HBox header = new HBox();
        header.setAlignment(Pos.CENTER_LEFT);
        defaultTitleLabel = new Label();
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        wipIndicator = new Label();
        wipIndicator.getStyleClass().add("wip-indicator");
        header.getChildren().addAll(defaultTitleLabel, spacer, wipIndicator);
        return header;
    }

    // ==================== Model sync ====================

    private void refreshFromModel() {
        boolean empty = column.getCardCount() == 0;
        pseudoClassStateChanged(EMPTY_PSEUDO_CLASS, empty);
        int limit = column.getWipLimit();
        pseudoClassStateChanged(OVER_LIMIT_PSEUDO_CLASS, limit > 0 && column.getCardCount() > limit);

        if (defaultTitleLabel != null) {
            String title = column.getTitle();
            defaultTitleLabel.setText(title == null ? "" : title);
        }
        viewport.updateAccessibleLabel(column.getTitle());
        if (wipIndicator != null) {
            int count = column.getCardCount();
            wipIndicator.setText(limit > 0 ? count + "/" + limit : Integer.toString(count));
        }
        // layoutChildren owns placeholder visibility (it also factors in hiding); a
        // card-count change re-runs it.
        requestLayout();
    }

    // ==================== Layout ====================

    /**
     * The height this column takes besides its card area: its insets, header and
     * footer. The board skin adds the card area to it for its preferred height.
     *
     * @param width the column width
     * @return the chrome height in pixels
     */
    double chromeHeight(double width) {
        Insets in = getInsets();
        double innerW = Math.max(0.0, width - in.getLeft() - in.getRight());
        double headerH = header != null ? snapSizeY(header.prefHeight(innerW)) : 0.0;
        double footerH = footer != null ? snapSizeY(footer.prefHeight(innerW)) : 0.0;
        return snapSpaceY(in.getTop()) + headerH + footerH + snapSpaceY(in.getBottom());
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        Insets in = getInsets();
        double left = in.getLeft();
        double top = in.getTop();
        double innerW = Math.max(0.0, w - in.getLeft() - in.getRight());
        double innerH = Math.max(0.0, h - in.getTop() - in.getBottom());

        // As the column hides its card area fades out and stops taking hits (the whole
        // column is set invisible by the skin once fully hidden).
        double progress = hideProgress.get();
        boolean cardAreaVisible = progress < 0.999;
        double cardAreaOpacity = Math.max(0.0, 1.0 - progress);
        viewport.setVisible(cardAreaVisible);
        viewport.setOpacity(cardAreaOpacity);
        if (footer != null) {
            footer.setVisible(cardAreaVisible);
            footer.setOpacity(cardAreaOpacity);
        }

        double headerH = header != null ? snapSizeY(header.prefHeight(innerW)) : 0.0;
        double footerH = footer != null && cardAreaVisible ? snapSizeY(footer.prefHeight(innerW)) : 0.0;

        if (header != null) {
            header.resizeRelocate(snapPositionX(left), snapPositionY(top), innerW, headerH);
        }

        // The content area sits inside the column chrome (between header and footer) by
        // the board's columnContentPadding; the column itself carries no padding, so the
        // header and footer span the full column width.
        Insets contentPad = RXKanbanViewSkin.columnContentPaddingOrDefault(control);
        double cardsX = left + snapSpaceX(contentPad.getLeft());
        double cardsW = Math.max(0.0, innerW - snapSpaceX(contentPad.getLeft()) - snapSpaceX(contentPad.getRight()));
        double cardsTop = top + headerH + snapSpaceY(contentPad.getTop());
        double cardsH = Math.max(0.0,
                innerH - headerH - footerH - snapSpaceY(contentPad.getTop()) - snapSpaceY(contentPad.getBottom()));
        viewport.resizeRelocate(snapPositionX(cardsX), snapPositionY(cardsTop), cardsW, cardsH);
        if (placeholder != null) {
            boolean placeholderVisible = cardAreaVisible && column.getCardCount() == 0;
            placeholder.setVisible(placeholderVisible);
            placeholder.setOpacity(cardAreaOpacity);
            placeholder.resizeRelocate(snapPositionX(cardsX), snapPositionY(cardsTop), cardsW, cardsH);
        }
        if (footer != null) {
            footer.resizeRelocate(snapPositionX(left), snapPositionY(top + innerH - footerH), innerW, footerH);
        }
    }

    // ==================== Dispose ====================

    void dispose() {
        if (hideAnimation != null) {
            hideAnimation.stop();
            hideAnimation = null;
        }
        column.cardCountProperty().removeListener(weakColumnListener);
        column.titleProperty().removeListener(weakColumnListener);
        column.wipLimitProperty().removeListener(weakColumnListener);
        column.visibleProperty().removeListener(weakVisibilityListener);
        column.getCards().removeListener(weakCardsListener);
        viewport.dispose();
    }
}
