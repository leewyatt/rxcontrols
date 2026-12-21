package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXPagination;
import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import io.github.leewyatt.rxcontrols.RXPagination.ItemRange;
import io.github.leewyatt.rxcontrols.RXPaginationModel;
import io.github.leewyatt.rxcontrols.RXPaginationModel.Snapshot;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.pagination.PageItems;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.collections.FXCollections;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Default skin for {@link RXPagination}. The previous and next buttons always exist; every
 * other part of the bar is created when the bar's state shows it and released, with its
 * listeners, when it no longer does.
 */
public class RXPaginationSkin extends RXSkinBase<RXPagination> {

    // ==================== Constants ====================

    private static final PseudoClass SELECTED_PSEUDO_CLASS = PseudoClass.getPseudoClass("selected");
    private static final String FIELD_PLACEHOLDER = "{0}";
    private static final int MAX_DIGITS = 9;
    private static final int NO_PAGE = -1;
    /** What a bar without a model shows: the state of an empty model. */
    private static final Snapshot EMPTY_SNAPSHOT = new RXPaginationModel().getSnapshot();

    // ==================== Nodes ====================

    private final HBox container = new HBox();
    private final Button previousButton = navigationButton("previous-button");
    private final Button nextButton = navigationButton("next-button");

    private TotalLabel total;
    private PagesView pages;
    private PageInfo pageInfo;
    private PageEditor pageEditor;
    private PageSizeSelector pageSizeSelector;
    private PageJumper pageJumper;

    // ==================== State ====================

    private boolean activated;
    private boolean disposed;
    private final InvalidationListener skinListener = observable -> activate();
    private final InvalidationListener snapshotListener = observable -> {
        if (!disposed) {
            updateState();
        }
    };
    // Weak: a model can be shared and kept longer than this bar, and a bar dropped without
    // disposing its skin must not stay reachable from it.
    private final WeakInvalidationListener weakSnapshotListener = new WeakInvalidationListener(snapshotListener);
    /** The model the snapshot listener is on; moved when the bar gets another model. */
    private RXPaginationModel watchedModel;

    // ==================== Constructor ====================

    /**
     * Creates the default skin for the given pagination bar. The skin builds the bar once it
     * is installed as the bar's skin.
     *
     * @param control the pagination bar
     */
    public RXPaginationSkin(RXPagination control) {
        super(control);
        container.getStyleClass().add("container");
        // Weak: setSkin drops a skin of the installed class without disposing it, and
        // nothing else may keep such a skin reachable from the bar.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    private static Button navigationButton(String styleClass) {
        Region arrow = new Region();
        arrow.getStyleClass().add("arrow");
        arrow.setMouseTransparent(true);
        RXSizing.lockToPrefSize(arrow);
        Button button = new Button();
        button.getStyleClass().add(styleClass);
        button.setGraphic(arrow);
        button.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        RXSizing.lockToPrefSize(button);
        return button;
    }

    // ==================== Activation ====================

    // A skin is constructed before setSkin installs it, and setSkin ignores a second
    // skin of the installed class. Taking the bar over only once installed keeps a skin
    // that never gets installed from adding nodes or answering input twice.
    private void activate() {
        RXPagination control = getSkinnable();
        if (activated || disposed || control == null || control.getSkin() != this) {
            return;
        }
        activated = true;

        disposer.registerEventHandler(previousButton, ActionEvent.ACTION, event -> move(RXPaginationModel::previous));
        disposer.registerEventHandler(nextButton, ActionEvent.ACTION, event -> move(RXPaginationModel::next));
        disposer.registerListener(control.previousButtonTextProperty(), live(this::updateNavigationTexts));
        disposer.registerListener(control.nextButtonTextProperty(), live(this::updateNavigationTexts));
        watchModel(control.getModel());
        disposer.registerListener(control.modelProperty(), live(this::onModelChanged));
        disposer.registerListener(control.displayModeProperty(), live(this::updateSections));
        disposer.registerListener(control.totalVisibleProperty(), live(this::updateSections));
        disposer.registerListener(control.pageSizeSelectorVisibleProperty(), live(this::updateSections));
        disposer.registerListener(control.pageJumperVisibleProperty(), live(this::updateSections));

        getChildren().add(container);
        updateNavigationTexts();
        updateSections();
        control.requestLayout();
    }

    // A listener removed while its property is notifying still gets that notification,
    // so an earlier listener that replaced the skin would reach this one after dispose.
    private Runnable live(Runnable action) {
        return () -> {
            if (!disposed) {
                action.run();
            }
        };
    }

    // ==================== Model ====================

    private void watchModel(RXPaginationModel model) {
        if (watchedModel != null) {
            watchedModel.snapshotProperty().removeListener(weakSnapshotListener);
        }
        watchedModel = model;
        if (model != null) {
            model.snapshotProperty().addListener(weakSnapshotListener);
        }
    }

    /** Shows the new model as it is: a page typed for the old one is discarded, even the same page. */
    private void onModelChanged() {
        RXPaginationModel model = getSkinnable().getModel();
        // A bound model property reports every recomputation, also one that gives the same model.
        if (model == watchedModel) {
            return;
        }
        watchModel(model);
        // Drafts go before the update: a new page size makes the selector fire an action event,
        // and an application that moves the focus on it would make an input commit its draft.
        if (pageEditor != null) {
            pageEditor.pageField.showCommitted();
        }
        if (pageJumper != null) {
            pageJumper.pageField.showCommitted();
        }
        updateState();
    }

    private Snapshot snapshotOrDefault() {
        RXPaginationModel model = getSkinnable().getModel();
        return model == null ? EMPTY_SNAPSHOT : model.getSnapshot();
    }

    /** Applies a navigation to the model; a bar without a model has nowhere to go. */
    private void move(Consumer<RXPaginationModel> navigation) {
        RXPaginationModel model = getSkinnable().getModel();
        if (model != null) {
            navigation.accept(model);
        }
    }

    // ==================== Sections ====================

    private DisplayMode displayModeOrDefault() {
        DisplayMode mode = getSkinnable().getDisplayMode();
        return mode == null ? RXPagination.DEFAULT_DISPLAY_MODE : mode;
    }

    /**
     * Creates the parts the state shows, releases the others and puts the shown ones in order.
     */
    private void updateSections() {
        RXPagination control = getSkinnable();
        DisplayMode mode = displayModeOrDefault();
        boolean hadFocus = isFocusInMiddle();

        if (control.isTotalVisible()) {
            if (total == null) {
                total = new TotalLabel();
            }
        } else {
            total = release(total);
        }
        if (mode == DisplayMode.FULL) {
            if (pages == null) {
                pages = new PagesView();
            }
        } else {
            pages = release(pages);
        }
        if (mode == DisplayMode.COMPACT) {
            if (pageInfo == null) {
                pageInfo = new PageInfo();
            }
        } else {
            pageInfo = release(pageInfo);
        }
        if (mode == DisplayMode.COMPACT_EDITABLE) {
            if (pageEditor == null) {
                pageEditor = new PageEditor();
            }
        } else {
            pageEditor = release(pageEditor);
        }
        if (control.isPageSizeSelectorVisible()) {
            if (pageSizeSelector == null) {
                pageSizeSelector = new PageSizeSelector();
            }
        } else {
            pageSizeSelector = release(pageSizeSelector);
        }
        if (control.isPageJumperVisible()) {
            if (pageJumper == null) {
                pageJumper = new PageJumper();
            }
        } else {
            pageJumper = release(pageJumper);
        }

        List<Node> children = new ArrayList<>();
        addIfPresent(children, total);
        children.add(previousButton);
        addIfPresent(children, pages);
        addIfPresent(children, pageInfo);
        addIfPresent(children, pageEditor);
        children.add(nextButton);
        addIfPresent(children, pageSizeSelector);
        addIfPresent(children, pageJumper);
        if (!container.getChildren().equals(children)) {
            container.getChildren().setAll(children);
        }

        updateState();
        if (hadFocus && !isFocusInMiddle()) {
            focusMiddle();
        }
    }

    private static <S extends Section> S release(S section) {
        if (section != null) {
            section.release();
        }
        return null;
    }

    private static void addIfPresent(List<Node> children, Node section) {
        if (section != null) {
            children.add(section);
        }
    }

    private void updateNavigationTexts() {
        RXPagination control = getSkinnable();
        previousButton.setAccessibleText(nameOrDefault(control.getPreviousButtonText(),
                "RXPagination.previousButton"));
        nextButton.setAccessibleText(nameOrDefault(control.getNextButtonText(),
                "RXPagination.nextButton"));
    }

    /** An accessible name cannot be empty: {@code null} and empty texts use the default. */
    private static String nameOrDefault(String text, String defaultKey) {
        return text == null || text.isEmpty() ? Translations.text(defaultKey) : text;
    }

    private Function<Integer, String> pageTextFactoryOrDefault() {
        Function<Integer, String> factory = getSkinnable().getPageTextFactory();
        return factory == null ? RXPagination.DEFAULT_PAGE_TEXT_FACTORY : factory;
    }

    /**
     * Brings the navigation buttons and every shown part up to the model's snapshot.
     */
    private void updateState() {
        Snapshot snapshot = snapshotOrDefault();
        int index = snapshot.currentPageIndex();
        boolean atFirst = index <= 0;
        boolean atLast = index >= snapshot.pageCount() - 1;
        // JavaFX hands the focus of a node that becomes disabled to whatever follows it in
        // the scene, which for the next button is outside the bar. Move it to the other
        // navigation button first.
        if (!atFirst) {
            previousButton.setDisable(false);
        }
        if (!atLast) {
            nextButton.setDisable(false);
        }
        if (atLast && !atFirst && nextButton.isFocused()) {
            previousButton.requestFocus();
        } else if (atFirst && !atLast && previousButton.isFocused()) {
            nextButton.requestFocus();
        }
        previousButton.setDisable(atFirst);
        nextButton.setDisable(atLast);

        if (total != null) {
            total.update();
        }
        if (pages != null) {
            pages.update();
        }
        if (pageInfo != null) {
            pageInfo.update();
        }
        if (pageEditor != null) {
            pageEditor.update();
        }
        if (pageJumper != null) {
            pageJumper.pageField.followPage();
        }
        // Last: a new value makes the selector fire an action event into application code.
        if (pageSizeSelector != null) {
            pageSizeSelector.showPageSize();
        }
    }

    // ==================== Focus ====================

    /** Whether the focus is on a node of the part that depends on the display mode. */
    private boolean isFocusInMiddle() {
        Scene scene = getSkinnable().getScene();
        Node owner = scene == null ? null : scene.getFocusOwner();
        while (owner != null) {
            if (owner == pages || owner == pageEditor) {
                return true;
            }
            owner = owner.getParent();
        }
        return false;
    }

    /** Moves the focus to what stands for the current page in the shown display mode. */
    private void focusMiddle() {
        if (pages != null) {
            pages.focusCurrent();
        } else if (pageEditor != null) {
            pageEditor.pageField.requestFocus();
        } else if (!nextButton.isDisabled()) {
            nextButton.requestFocus();
        } else {
            previousButton.requestFocus();
        }
    }

    // ==================== Size ====================

    /**
     * {@inheritDoc}
     *
     * <p>Includes the bar's padding, which the default leaves out.</p>
     */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset, double bottomInset,
            double leftInset) {
        return leftInset + super.computePrefWidth(height, topInset, rightInset, bottomInset, leftInset)
                + rightInset;
    }

    /**
     * {@inheritDoc}
     *
     * <p>Includes the bar's padding, which the default leaves out.</p>
     */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset, double bottomInset,
            double leftInset) {
        return topInset + super.computePrefHeight(width, topInset, rightInset, bottomInset, leftInset)
                + bottomInset;
    }

    // ==================== Dispose ====================

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        disposed = true;
        if (!activated) {
            return;
        }
        watchModel(null);
        // The parts come and go with the bar's state, so the disposer would hold stale
        // references; release the current ones.
        total = release(total);
        pages = release(pages);
        pageInfo = release(pageInfo);
        pageEditor = release(pageEditor);
        pageSizeSelector = release(pageSizeSelector);
        pageJumper = release(pageJumper);
        // SkinBase leaves its nodes in the control; the next skin must not find them.
        getChildren().remove(container);
    }

    /**
     * A part of the bar that exists only while the bar's state shows it.
     */
    private interface Section {

        /** Removes every listener and handler the part has added. */
        void release();
    }

    // ==================== Total ====================

    private final class TotalLabel extends Label implements Section {

        private final RXSkinDisposer scope = new RXSkinDisposer();

        private TotalLabel() {
            getStyleClass().add("total");
            scope.registerListener(getSkinnable().totalTextFactoryProperty(), live(this::update));
            update();
        }

        private void update() {
            Function<ItemRange, String> factory = getSkinnable().getTotalTextFactory();
            if (factory == null) {
                factory = RXPagination.DEFAULT_TOTAL_TEXT_FACTORY;
            }
            setText(factory.apply(itemRange(snapshotOrDefault())));
        }

        private ItemRange itemRange(Snapshot snapshot) {
            int totalItems = snapshot.totalItems();
            if (totalItems == 0) {
                return new ItemRange(0, 0, 0);
            }
            long from = (long) snapshot.currentPageIndex() * snapshot.pageSize() + 1;
            long to = Math.min(totalItems, from + snapshot.pageSize() - 1);
            return new ItemRange((int) from, (int) to, totalItems);
        }

        @Override
        public void release() {
            scope.dispose();
        }
    }

    // ==================== Page buttons ====================

    private final class PagesView extends HBox implements Section {

        private final RXSkinDisposer scope = new RXSkinDisposer();
        private final List<PageButton> pageButtons = new ArrayList<>();
        private final Label leadingGap = gap();
        private final Label trailingGap = gap();

        private PagesView() {
            getStyleClass().add("pages");
            RXPagination control = getSkinnable();
            scope.registerListener(control.siblingCountProperty(), live(this::update));
            scope.registerListener(control.boundaryCountProperty(), live(this::update));
            scope.registerListener(control.pageTextFactoryProperty(), live(this::update));
            update();
        }

        private Label gap() {
            Label gap = new Label("…");
            gap.getStyleClass().add("gap");
            gap.setMinWidth(Region.USE_PREF_SIZE);
            return gap;
        }

        /** Buttons are pooled: paging relabels them, and only a longer bar adds any. */
        private void update() {
            RXPagination control = getSkinnable();
            Snapshot snapshot = snapshotOrDefault();
            int current = snapshot.currentPageIndex();
            int focusedPage = focusedPageIndex();
            List<PageItems.Item> items = PageItems.compute(snapshot.pageCount(), current,
                    control.getSiblingCount(), control.getBoundaryCount());
            Function<Integer, String> pageText = pageTextFactoryOrDefault();

            List<Node> children = new ArrayList<>(items.size());
            int used = 0;
            for (PageItems.Item item : items) {
                if (item.kind() == PageItems.Kind.GAP_BEFORE) {
                    children.add(leadingGap);
                } else if (item.kind() == PageItems.Kind.GAP_AFTER) {
                    children.add(trailingGap);
                } else {
                    PageButton button = pageButton(used++);
                    button.show(item.fromIndex(), item.fromIndex() == current, pageText);
                    children.add(button);
                }
            }
            if (!getChildren().equals(children)) {
                getChildren().setAll(children);
            }
            if (focusedPage != NO_PAGE) {
                focusPage(focusedPage);
            }
        }

        private PageButton pageButton(int slot) {
            while (pageButtons.size() <= slot) {
                pageButtons.add(new PageButton(scope));
            }
            return pageButtons.get(slot);
        }

        private int focusedPageIndex() {
            Scene scene = getScene();
            Node owner = scene == null ? null : scene.getFocusOwner();
            return owner instanceof PageButton button && button.getParent() == this ? button.pageIndex : NO_PAGE;
        }

        /**
         * Keeps the focus on the page it was on: the buttons are relabelled, so a slot would drift.
         * A page that is no longer shown passes the focus to the current page.
         */
        private void focusPage(int pageIndex) {
            for (PageButton button : pageButtons) {
                if (button.getParent() == this && button.pageIndex == pageIndex) {
                    button.requestFocus();
                    return;
                }
            }
            focusCurrent();
        }

        private void focusCurrent() {
            int current = snapshotOrDefault().currentPageIndex();
            for (PageButton button : pageButtons) {
                if (button.getParent() == this && button.pageIndex == current) {
                    button.requestFocus();
                    return;
                }
            }
        }

        @Override
        public void release() {
            scope.dispose();
        }
    }

    private final class PageButton extends Button {

        private int pageIndex = NO_PAGE;
        /** The page this button showed when a pointer press on it began. */
        private int pressedPageIndex = NO_PAGE;

        private PageButton(RXSkinDisposer scope) {
            getStyleClass().add("page-button");
            setMinWidth(Region.USE_PREF_SIZE);
            scope.registerListener(pressedProperty(), live(this::onPressedChanged));
            scope.registerEventHandler(this, ActionEvent.ACTION, event -> onAction());
        }

        private void show(int index, boolean current, Function<Integer, String> pageText) {
            pageIndex = index;
            setText(Integer.toString(index + 1));
            setAccessibleText(pageText.apply(index + 1));
            setAccessibleRoleDescription(current ? Translations.text("RXPagination.currentPage") : null);
            pseudoClassStateChanged(SELECTED_PSEUDO_CLASS, current);
        }

        // A press moves the focus here before the button arms. If the focus came from a
        // page input with a draft, that commit renumbers the buttons before this one fires,
        // so the press remembers the page it was made on. JavaFX sets pressed before the
        // press reaches the button's handlers, and clears it on release before it fires.
        private void onPressedChanged() {
            if (isPressed()) {
                pressedPageIndex = pageIndex;
            } else if (!isArmed()) {
                pressedPageIndex = NO_PAGE;
            }
        }

        private void onAction() {
            int target = pressedPageIndex == NO_PAGE ? pageIndex : pressedPageIndex;
            pressedPageIndex = NO_PAGE;
            move(model -> model.setCurrentPageIndex(target));
        }

        /** At least as wide as tall, so one- and two-digit pages are square. */
        @Override
        protected double computePrefWidth(double height) {
            return Math.max(super.computePrefWidth(height), prefHeight(-1));
        }
    }

    // ==================== Compact, read-only ====================

    private final class PageInfo extends Label implements Section {

        private final RXSkinDisposer scope = new RXSkinDisposer();

        private PageInfo() {
            getStyleClass().add("page-info");
            setMinWidth(Region.USE_PREF_SIZE);
            scope.registerListener(getSkinnable().pageTextFactoryProperty(), live(this::update));
            update();
        }

        private void update() {
            Snapshot snapshot = snapshotOrDefault();
            int page = snapshot.currentPageIndex() + 1;
            int pageCount = snapshot.pageCount();
            setText(page + " / " + pageCount);
            Function<Integer, String> factory = pageTextFactoryOrDefault();
            if (factory == RXPagination.DEFAULT_PAGE_TEXT_FACTORY) {
                setAccessibleText(Translations.format("RXPagination.pageOfPages",
                        factory.apply(page), String.valueOf(pageCount)));
            } else {
                // The application's page text can be in a language the controls are not
                // translated into; wrapping it in a translated sentence would mix languages.
                setAccessibleText(factory.apply(page) + " / " + pageCount);
            }
        }

        @Override
        public void release() {
            scope.dispose();
        }
    }

    // ==================== Compact, editable ====================

    private final class PageEditor extends HBox implements Section {

        private final PageField pageField = new PageField(true);
        private final Label pageCount = new Label();

        private PageEditor() {
            getStyleClass().add("page-editor");
            pageCount.getStyleClass().add("page-count");
            pageCount.setMinWidth(Region.USE_PREF_SIZE);
            getChildren().addAll(pageField, pageCount);
            update();
        }

        private void update() {
            pageCount.setText("/ " + snapshotOrDefault().pageCount());
            pageField.followPage();
        }

        @Override
        public void release() {
            pageField.release();
        }
    }

    // ==================== Jumper ====================

    private final class PageJumper extends HBox implements Section {

        private final RXSkinDisposer scope = new RXSkinDisposer();
        private final PageField pageField = new PageField(false);
        private final Label prefix = new Label();
        private final Label suffix = new Label();

        private PageJumper() {
            getStyleClass().add("page-jumper");
            prefix.getStyleClass().add("prefix");
            suffix.getStyleClass().add("suffix");
            prefix.setMinWidth(Region.USE_PREF_SIZE);
            suffix.setMinWidth(Region.USE_PREF_SIZE);
            scope.registerListener(getSkinnable().pageJumperTextProperty(), live(this::update));
            update();
        }

        /**
         * Splits the text at the placeholder: the text before it goes in front of the input,
         * the text after it behind, so each language decides where the input goes.
         */
        private void update() {
            String text = getSkinnable().getPageJumperText();
            if (text == null) {
                text = Translations.text("RXPagination.pageJumper");
            }
            int at = text.indexOf(FIELD_PLACEHOLDER);
            String before = at < 0 ? text.strip() : text.substring(0, at).strip();
            String after = at < 0 ? "" : text.substring(at + FIELD_PLACEHOLDER.length()).strip();
            prefix.setText(before);
            suffix.setText(after);

            List<Node> children = new ArrayList<>(3);
            if (!before.isEmpty()) {
                children.add(prefix);
            }
            children.add(pageField);
            if (!after.isEmpty()) {
                children.add(suffix);
            }
            if (!getChildren().equals(children)) {
                getChildren().setAll(children);
            }
        }

        @Override
        public void release() {
            scope.dispose();
            pageField.release();
        }
    }

    // ==================== Page input ====================

    /**
     * The input for a page number, in the compact editable mode and in the jumper. What the
     * user types is a draft; it reaches the model only when it is committed, by Enter or by
     * the input losing the focus.
     */
    private final class PageField extends TextField implements Section {

        private final RXSkinDisposer scope = new RXSkinDisposer();
        private final boolean showsCurrentPage;
        /** The current page when the committed text was last shown. */
        private int shownPageIndex = NO_PAGE;

        private PageField(boolean showsCurrentPage) {
            this.showsCurrentPage = showsCurrentPage;
            getStyleClass().add("page-field");
            setPrefColumnCount(3);
            setMinWidth(Region.USE_PREF_SIZE);
            RXPagination control = getSkinnable();
            scope.registerEventHandler(this, ActionEvent.ACTION, event -> {
                commit();
                event.consume();
            });
            // Escape is taken only when there is a draft to discard, so that an enclosing
            // dialog still closes on Escape otherwise. No TextFormatter for the same reason:
            // a field with one consumes every Escape.
            scope.registerEventHandler(this, KeyEvent.KEY_PRESSED, event -> {
                if (event.getCode() == KeyCode.ESCAPE && hasDraft()) {
                    showCommitted();
                    event.consume();
                }
            });
            scope.registerListener(focusedProperty(), live(() -> {
                if (!isFocused()) {
                    commit();
                }
            }));
            scope.registerListener(control.pageFieldAccessibleTextProperty(), live(this::updateAccessibleText));
            showCommitted();
            updateAccessibleText();
        }

        @Override
        public void replaceText(int start, int end, String text) {
            String digits = digitsOrNull(text);
            if (digits != null && getLength() - (end - start) + digits.length() <= MAX_DIGITS) {
                super.replaceText(start, end, digits);
            }
        }

        private void updateAccessibleText() {
            setAccessibleText(nameOrDefault(getSkinnable().getPageFieldAccessibleText(),
                    "RXPagination.pageField"));
        }

        private String committedText() {
            return showsCurrentPage ? Integer.toString(snapshotOrDefault().currentPageIndex() + 1) : "";
        }

        /**
         * A page change from elsewhere replaces the draft: the input never shows a page that is
         * neither the current one nor what the user is typing.
         */
        private void followPage() {
            if (snapshotOrDefault().currentPageIndex() != shownPageIndex) {
                showCommitted();
            }
        }

        private boolean hasDraft() {
            return !committedText().equals(getText() == null ? "" : getText());
        }

        private void showCommitted() {
            shownPageIndex = snapshotOrDefault().currentPageIndex();
            String text = committedText();
            if (!text.equals(getText())) {
                setText(text);
            }
        }

        /**
         * Turns the draft into a navigation. An empty draft is dropped, a number outside the
         * pages goes to the nearest page, and the current page navigates nowhere.
         */
        private void commit() {
            RXPaginationModel model = getSkinnable().getModel();
            String draft = getText() == null ? "" : getText();
            // The text is out of date when the model or its page changed and the input has not
            // caught up yet: application code that runs first, such as a listener or an action
            // event of another bar on the same model, can move the focus away in between. Such
            // text is replaced, not committed.
            if (model != null && model == watchedModel && shownPageIndex == model.getCurrentPageIndex()
                    && !draft.isEmpty()) {
                long page = Math.max(1, Math.min(Long.parseLong(draft), model.getPageCount()));
                if (page - 1 != model.getCurrentPageIndex()) {
                    model.setCurrentPageIndex((int) page - 1);
                    // A listener on the page may have replaced this skin.
                    if (disposed) {
                        return;
                    }
                }
            }
            showCommitted();
        }

        @Override
        public void release() {
            scope.dispose();
        }
    }

    /**
     * Returns the text as ASCII digits without white space, or {@code null} if anything but
     * decimal digits and white space is in it. Full-width and other Unicode decimal digits
     * are accepted, so an input method in full-width mode works.
     */
    private static String digitsOrNull(String text) {
        StringBuilder digits = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) {
                continue;
            }
            int digit = Character.digit(c, 10);
            if (digit < 0) {
                return null;
            }
            digits.append((char) ('0' + digit));
        }
        return digits.toString();
    }

    // ==================== Page size ====================

    private final class PageSizeSelector extends ComboBox<Integer> implements Section {

        private final RXSkinDisposer scope = new RXSkinDisposer();

        private PageSizeSelector() {
            getStyleClass().add("page-size-selector");
            setMinWidth(Region.USE_PREF_SIZE);
            RXPagination control = getSkinnable();
            setItems(control.getPageSizeOptions());
            showPageSize();
            scope.registerListener(valueProperty(), live(this::onValueChanged));
            scope.registerListener(control.pageSizeTextFactoryProperty(), live(this::updateConverter));
            updateConverter();
        }

        /** Shows the page size in effect; one that is not an option is shown all the same. */
        private void showPageSize() {
            int size = snapshotOrDefault().pageSize();
            if (getValue() == null || getValue() != size) {
                setValue(size);
            }
        }

        private void onValueChanged() {
            Integer value = getValue();
            RXPaginationModel model = getSkinnable().getModel();
            if (model != null && value != null && value != model.getSnapshot().pageSize()
                    && !model.pageSizeProperty().isBound()) {
                model.setPageSize(value);
                // A listener on the page size may have replaced this skin.
                if (disposed) {
                    return;
                }
            }
            showPageSize();
        }

        /** The options stay integers; only what is shown for them comes from the text factory. */
        private void updateConverter() {
            Function<Integer, String> factory = getSkinnable().getPageSizeTextFactory();
            Function<Integer, String> text = factory == null ? RXPagination.DEFAULT_PAGE_SIZE_TEXT_FACTORY : factory;
            setConverter(new StringConverter<>() {
                @Override
                public String toString(Integer size) {
                    return size == null ? "" : text.apply(size);
                }

                @Override
                public Integer fromString(String string) {
                    return getValue();
                }
            });
            // JavaFX 17 rebuilds the list for a new converter but leaves the text of the
            // selected value as it was; a new button cell shows the value again.
            setButtonCell(new ListCell<>() {
                @Override
                protected void updateItem(Integer size, boolean empty) {
                    super.updateItem(size, empty);
                    setText(empty || size == null ? null : getConverter().toString(size));
                }
            });
        }

        @Override
        public void release() {
            scope.dispose();
            // The options list belongs to the bar and outlives this selector.
            setItems(FXCollections.observableArrayList());
        }
    }
}
