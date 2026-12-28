package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXFileItem;
import io.github.leewyatt.rxcontrols.RXFileUploadView;
import io.github.leewyatt.rxcontrols.RXImageFit;
import io.github.leewyatt.rxcontrols.RXItemsJustify;
import io.github.leewyatt.rxcontrols.event.RXFileUploadEvent;
import io.github.leewyatt.rxcontrols.internal.FileUploadViewAccess;
import io.github.leewyatt.rxcontrols.internal.FittedImageView;
import io.github.leewyatt.rxcontrols.internal.feedback.RingIndicator;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.internal.upload.ThumbnailQueue;
import io.github.leewyatt.rxcontrols.layout.RXTilePane;
import io.github.leewyatt.rxcontrols.utils.RXFormat;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.animation.AnimationTimer;
import javafx.animation.FadeTransition;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.css.PseudoClass;
import javafx.event.ActionEvent;
import javafx.geometry.Bounds;
import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.skin.ButtonSkin;
import javafx.scene.image.Image;
import javafx.scene.input.Clipboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.Callback;
import javafx.util.Duration;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Default skin of {@link RXFileUploadView}: the drop area on top, below it the
 * reason why files were not added, and the list with one row for each file. While
 * the control looks into folders, a ring turns in place of the icon of the drop area. A
 * row shows the name, size and state of its file, a button that starts, cancels
 * or retries the upload, and a button that removes the file.
 *
 * <p>The drop area and the list are one Tab stop each. In the list the arrow keys,
 * Home, End, Page Up and Page Down move the current row, Enter and Space start,
 * cancel or retry its upload, and Delete and Backspace remove its file. While the
 * files are {@linkplain RXFileUploadView#reorderableProperty() reorderable}, Alt with the
 * up or down arrow key moves the file itself, and so does dragging its row with the
 * mouse; the place it would go to has the {@code :dragging} pseudo-class. The current
 * row has {@code :current}. The list has {@code :focus-shown}
 * while it is focused, unless the focus came from a click and no key has been
 * pressed since.</p>
 *
 * <p>The list is as tall as its rows up to five of them and scrolls beyond
 * that; it takes the height the control has to spare. Rows enter, leave and
 * change places with the control's animation, while the list of the control and
 * the state of the files have already changed.</p>
 */
public class RXFileUploadViewSkin extends RXSkinBase<RXFileUploadView> {

    // ==================== Constants ====================

    /** The list asks for the height of this many rows at most. */
    private static final int PREF_ROW_COUNT = 5;

    private static final int MIN_ROW_COUNT = 1;

    /** Files with these extensions get the image icon. */
    private static final Set<String> IMAGE_EXTENSIONS = Set.of("png", "jpg", "jpeg", "gif", "bmp", "webp");

    /**
     * Files with these extensions get a thumbnail. Not GIF: an {@code Image} plays an
     * animated one by itself.
     */
    private static final Set<String> THUMBNAIL_EXTENSIONS = Set.of("png", "jpg", "jpeg", "bmp");

    /**
     * The size a thumbnail is loaded at, as a multiple of its box: a picture that is
     * not square has to cover the box with its shorter side.
     */
    private static final double THUMBNAIL_OVERSIZE = 2.0;

    /** The time a thumbnail takes to appear, as a part of the animation duration. */
    private static final double THUMBNAIL_FADE_RATIO = 0.75;

    private static final List<KeyCombination> PASTE_KEYS = List.of(
            new KeyCodeCombination(KeyCode.V, KeyCombination.SHORTCUT_DOWN),
            new KeyCodeCombination(KeyCode.INSERT, KeyCombination.SHIFT_DOWN));

    private static final PseudoClass HAS_DROP_CONTENT_PSEUDO = PseudoClass.getPseudoClass("has-drop-content");
    private static final PseudoClass CURRENT_PSEUDO = PseudoClass.getPseudoClass("current");

    private static final PseudoClass READY_PSEUDO = PseudoClass.getPseudoClass("ready");
    private static final PseudoClass QUEUED_PSEUDO = PseudoClass.getPseudoClass("queued");
    private static final PseudoClass UPLOADING_PSEUDO = PseudoClass.getPseudoClass("uploading");
    private static final PseudoClass SUCCEEDED_PSEUDO = PseudoClass.getPseudoClass("succeeded");
    private static final PseudoClass FAILED_PSEUDO = PseudoClass.getPseudoClass("failed");
    private static final PseudoClass CANCELLED_PSEUDO = PseudoClass.getPseudoClass("cancelled");

    // ==================== Nodes ====================

    private final DropArea dropArea = new DropArea();
    private final VBox prompt = new VBox();
    private final Region promptIcon = new Region();
    /** Takes the place of the icon during a check; created with the first one. */
    private RingIndicator promptIndicator;
    private final Label promptLabel = new Label();
    /** The preferred width of the drop area with the prompt; negative before it is known. */
    private double promptPrefWidth = -1.0;
    private final Label message = new Label();
    private final FileList fileList = new FileList();

    private final Map<RXFileItem, ItemView> viewsByItem = new IdentityHashMap<>();
    private final ThumbnailQueue thumbnailQueue = new ThumbnailQueue(RXFileUploadViewSkin::loadThumbnail);

    /** Created with the activation of the skin. */
    private FileDropSupport dropSupport;

    private final InvalidationListener skinListener = observable -> activate();
    private boolean activated;
    private boolean disposed;

    /**
     * Creates the skin.
     *
     * @param control the control
     */
    public RXFileUploadViewSkin(RXFileUploadView control) {
        super(control);
        // Weak: setSkin drops a skin of the installed class without disposing it, and
        // nothing else may keep such a skin reachable from the control.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    // A skin is constructed before setSkin installs it, and setSkin ignores a second
    // skin of the installed class. Taking the control over only once installed keeps
    // a skin that never gets installed from adding nodes or taking the drop content.
    private void activate() {
        RXFileUploadView control = getSkinnable();
        if (activated || disposed || control == null || control.getSkin() != this) {
            return;
        }
        activated = true;
        initDropArea();
        fileList.initInput();
        dropSupport = new FileDropSupport(control, disposer, this::updatePrompt);
        message.getStyleClass().add("message");
        getChildren().setAll(dropArea, fileList);

        // The pane itself only looks at its scene, which a window that is not showing
        // and a hidden list have too: rows would fade where no one sees them.
        disposer.registerBinding(fileList.container.animatedProperty(), control.animatedProperty()
                .and(controlTreeShowingProperty()).and(control.fileListVisibleProperty()));
        disposer.registerBinding(fileList.container.animationDurationProperty(), control.animationDurationProperty());

        disposer.registerListener(control.focusedProperty(), live(this::forwardFocus));
        disposer.registerListener(control.promptTextProperty(), live(this::updatePrompt));
        disposer.registerListener(control.maxFilesProperty(), live(this::updatePrompt));
        disposer.registerListener(control.checkingProperty(), live(this::updatePromptIcon));
        disposer.registerListener(control.dropContentProperty(), live(this::updateDropContent));
        disposer.registerListener(control.fileListVisibleProperty(), live(() -> {
            updateFileListVisible();
            fileList.updateRowsNearViewport();
        }));
        disposer.registerListener(control.uploadHandlerProperty(), live(this::updateActions));
        disposer.registerListener(control.thumbnailsVisibleProperty(), live(this::updateThumbnails));
        disposer.registerListener(control.descriptionTextFactoryProperty(), live(() ->
                viewsByItem.values().forEach(ItemView::updateTexts)));
        disposer.registerListener(control.itemContentFactoryProperty(), live(() ->
                viewsByItem.values().forEach(ItemView::updateContent)));
        disposer.registerListener(control.animatedProperty(), live(this::finishAnimations));
        disposer.registerListener(control.getItems(), () -> {
            if (!disposed) {
                syncItems();
            }
        });
        disposer.registerEventHandler(control, RXFileUploadEvent.FILES_CHECKED,
                event -> showMessage(event.getMessage()));
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::pasteFiles);
        // The target can be a whole page that outlives the control's place on it, so it
        // takes files only while the control is there to show them.
        disposer.registerListener(control.dropTargetProperty(), live(this::updateDropTarget));
        disposer.registerListener(controlTreeShowingProperty(), live(this::updateDropTarget));

        updatePrompt();
        updatePromptIcon();
        updateDropContent();
        updateDropTarget();
        // A control that was just added can have the focus before it has a skin.
        forwardFocus();
        syncItems();
        control.requestLayout();
    }

    // The control itself is no Tab stop, but code may focus it, such as a form that
    // sends the user to its first problem.
    private void forwardFocus() {
        if (getSkinnable().isFocused()) {
            dropArea.requestFocus();
        }
    }

    // A listener removed while its property is notifying still gets that notification,
    // so an earlier listener that replaced the skin would reach this one after dispose.
    private <T> ChangeListener<T> live(Runnable action) {
        return (observable, oldValue, newValue) -> {
            if (!disposed) {
                action.run();
            }
        };
    }

    // ==================== Drop area ====================

    private void initDropArea() {
        dropArea.getStyleClass().setAll("drop-area");
        dropArea.setAlignment(Pos.CENTER);
        dropArea.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        prompt.getStyleClass().add("prompt");
        prompt.setAlignment(Pos.CENTER);
        promptIcon.getStyleClass().add("icon");
        RXSizing.lockToPrefSize(promptIcon);
        // The button gets its skin here, not with the first CSS pass: the tracker has to
        // run after the button's own handling of a press.
        dropArea.setSkin(new ButtonSkin(dropArea));
        FocusShownTracker.install(dropArea, disposer);
        disposer.registerEventHandler(dropArea, ActionEvent.ACTION, event -> {
            // The action of a button inside the application's content bubbles through here.
            if (event.getTarget() == dropArea) {
                event.consume();
                getSkinnable().browse();
            }
        });
    }

    private void updatePrompt() {
        RXFileUploadView control = getSkinnable();
        String text = control.getPromptText();
        if (text == null) {
            text = control.getMaxFiles() == 1
                    ? Translations.text("RXFileUploadView.promptSingle") : Translations.text("RXFileUploadView.prompt");
        }
        String refusal = dropSupport.getRefusalText();
        promptLabel.setText(refusal == null ? text : refusal);
        dropArea.setAccessibleText(text);
    }

    private void updatePromptIcon() {
        boolean checking = getSkinnable().isChecking();
        if (checking && promptIndicator == null) {
            promptIndicator = new RingIndicator();
            RXSizing.lockToPrefSize(promptIndicator);
            promptIndicator.setProgress(-1.0);
            disposer.registerBinding(promptIndicator.paintProperty(), dropArea.textFillProperty());
            disposer.registerBinding(promptIndicator.animatedProperty(), getSkinnable().animatedProperty());
            disposer.registerDisposeTask(promptIndicator::dispose);
        }
        prompt.getChildren().setAll(checking ? promptIndicator : promptIcon, promptLabel);
    }

    private void updateDropContent() {
        RXFileUploadView control = getSkinnable();
        Node content = control.getDropContent();
        dropArea.setGraphic(content == null ? prompt : content);
        control.pseudoClassStateChanged(HAS_DROP_CONTENT_PSEUDO, content != null);
    }

    private void updateDropTarget() {
        dropSupport.connect(controlTreeShowingProperty().get() ? getSkinnable().getDropTarget() : null);
    }

    // A text field in the application's content takes these keys itself.
    private void pasteFiles(KeyEvent event) {
        if (PASTE_KEYS.stream().noneMatch(keys -> keys.match(event))) {
            return;
        }
        List<File> files = Clipboard.getSystemClipboard().getFiles();
        if (files != null && !files.isEmpty()) {
            event.consume();
            FileUploadViewAccess.receive(getSkinnable(), files);
        }
    }

    // ==================== Message ====================

    // Among the children only while there is something to say. Its visibility is left to
    // style sheets: an application that shows the reasons in its own way hides it there.
    private void showMessage(String text) {
        message.setText(text);
        if (text == null || text.isEmpty()) {
            getChildren().remove(message);
        } else if (!getChildren().contains(message)) {
            getChildren().add(1, message);
        }
    }

    private double messageHeight(double width) {
        return getChildren().contains(message) && message.isVisible()
                ? snapSizeY(message.prefHeight(width)) : 0.0;
    }

    // ==================== Items ====================

    private void syncItems() {
        Map<RXFileItem, ItemView> kept = new IdentityHashMap<>();
        List<ItemView> rows = new ArrayList<>();
        for (RXFileItem item : getSkinnable().getItems()) {
            // Collections.swap and its like put an item in two places for a moment.
            if (kept.containsKey(item)) {
                continue;
            }
            // A new row runs code of the application: until all are there, nothing changes.
            ItemView view = viewsByItem.get(item);
            if (view == null) {
                view = new ItemView(item);
            }
            kept.put(item, view);
            rows.add(view);
        }
        List<ItemView> removed = new ArrayList<>();
        viewsByItem.forEach((item, view) -> {
            if (!kept.containsKey(item)) {
                view.detach();
                removed.add(view);
            }
        });
        viewsByItem.clear();
        viewsByItem.putAll(kept);
        updateFileListVisible();
        fileList.showRows(rows, removed);
    }

    private void updateFileListVisible() {
        RXFileUploadView control = getSkinnable();
        boolean shown = control.isFileListVisible() && !control.getItems().isEmpty();
        if (!shown) {
            fileList.passFocusTo(dropArea);
        }
        fileList.setVisible(shown);
        fileList.setManaged(shown);
    }

    // Asks the application first; it may also remove the item itself while it is asked.
    private void requestRemove(RXFileItem item) {
        RXFileUploadView control = getSkinnable();
        RXFileUploadEvent request = new RXFileUploadEvent(control, item);
        control.fireEvent(request);
        if (!request.isConsumed()) {
            FileUploadViewAccess.remove(control, item);
        }
    }

    // Sorts, so that the list reports one permutation; taking the item out and putting it
    // back would cancel its upload.
    private void moveItem(RXFileItem item, int index) {
        ObservableList<RXFileItem> items = getSkinnable().getItems();
        List<RXFileItem> order = new ArrayList<>(items);
        order.removeIf(other -> other == item);
        order.add(index, item);
        Map<RXFileItem, Integer> places = new IdentityHashMap<>();
        for (int i = 0; i < order.size(); i++) {
            places.put(order.get(i), i);
        }
        items.sort(Comparator.comparing(places::get));
    }

    private void updateActions() {
        for (ItemView view : viewsByItem.values()) {
            view.updateAction();
        }
    }

    // ==================== Thumbnails ====================

    private static void loadThumbnail(File file, double size, Consumer<Image> whenDone) {
        Image image = new Image(file.toURI().toString(), size, size, true, true, true);
        image.progressProperty().addListener((observable, oldValue, newValue) -> {
            if (newValue.doubleValue() >= 1.0) {
                whenDone.accept(image.isError() ? null : image);
            }
        });
    }

    private void updateThumbnails() {
        if (getSkinnable().isThumbnailsVisible()) {
            fileList.updateRowsNearViewport();
        } else {
            for (ItemView view : viewsByItem.values()) {
                view.removeThumbnail();
            }
        }
    }

    // The pane of the rows does the same for the rows on their way.
    private void finishAnimations() {
        if (!getSkinnable().isAnimated()) {
            for (ItemView view : viewsByItem.values()) {
                view.thumbnail.finishFade();
            }
            fileList.reorderSupport.finishAnimation();
        }
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset, double bottomInset,
                                     double leftInset) {
        double width = 0.0;
        for (Node child : getShownChildren()) {
            width = Math.max(width, child.minWidth(-1.0));
        }
        return leftInset + snapSizeX(width) + rightInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset, double bottomInset,
                                      double leftInset) {
        // The reasons that come and go must not move what is beside the control. The one below
        // the drop area wraps, unless there is only application content: that can be too
        // narrow for it, such as an avatar.
        boolean messageWraps = getSkinnable().getDropContent() == null || fileList.isManaged();
        double width = 0.0;
        for (Node child : getShownChildren()) {
            if (child == dropArea) {
                width = Math.max(width, dropAreaPrefWidth());
            } else if (child != message || !messageWraps) {
                width = Math.max(width, child.prefWidth(-1.0));
            }
        }
        return leftInset + snapSizeX(width) + rightInset;
    }

    // While the reason of a refusal takes the place of the prompt, still the width of the prompt.
    private double dropAreaPrefWidth() {
        if (dropSupport.getRefusalText() == null || promptPrefWidth < 0.0) {
            promptPrefWidth = dropArea.prefWidth(-1.0);
        }
        return promptPrefWidth;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset, double bottomInset,
                                      double leftInset) {
        double contentWidth = contentWidth(width, leftInset, rightInset);
        double listHeight = fileList.isManaged() ? snapSizeY(fileList.minHeight(contentWidth)) : 0.0;
        return topInset + heightAboveList(contentWidth) + listHeight + bottomInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset, double bottomInset,
                                       double leftInset) {
        double contentWidth = contentWidth(width, leftInset, rightInset);
        double listHeight = fileList.isManaged() ? snapSizeY(fileList.prefHeight(contentWidth)) : 0.0;
        return topInset + heightAboveList(contentWidth) + listHeight + bottomInset;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren(double x, double y, double width, double height) {
        double dropAreaHeight = snapSizeY(dropArea.prefHeight(width));
        double messageHeight = messageHeight(width);
        double spare = height - dropAreaHeight - messageHeight;
        if (fileList.isManaged()) {
            double listHeight = Math.max(spare, snapSizeY(fileList.minHeight(width)));
            layoutInArea(fileList, x, y + dropAreaHeight + messageHeight, width, listHeight, 0.0,
                    HPos.CENTER, VPos.TOP);
        } else {
            dropAreaHeight += Math.max(spare, 0.0);
        }
        layoutInArea(dropArea, x, y, width, dropAreaHeight, 0.0, HPos.CENTER, VPos.CENTER);
        layoutInArea(message, x, y + dropAreaHeight, width, messageHeight, 0.0, HPos.LEFT, VPos.TOP);
    }

    private static double contentWidth(double width, double leftInset, double rightInset) {
        return width < 0.0 ? -1.0 : Math.max(0.0, width - leftInset - rightInset);
    }

    private double heightAboveList(double width) {
        return snapSizeY(dropArea.prefHeight(width)) + messageHeight(width);
    }

    private List<Node> getShownChildren() {
        return getChildren().stream().filter(Node::isVisible).toList();
    }

    // ==================== Dispose ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        disposed = true;
        if (!activated) {
            return;
        }
        dropSupport.dispose();
        for (ItemView view : viewsByItem.values()) {
            view.detach();
        }
        viewsByItem.clear();
        fileList.release();
        // Leaves the application's node free for the next skin.
        dropArea.setGraphic(null);
        getSkinnable().pseudoClassStateChanged(HAS_DROP_CONTENT_PSEUDO, false);
        // SkinBase leaves its nodes in the control; the next skin must not find them.
        getChildren().removeAll(dropArea, message, fileList);
    }

    // ==================== Drop area button ====================

    /** A button, so a screen reader can press it, without the look of one. */
    private static final class DropArea extends Button {

        // On some platforms Enter presses a button, and a key that a field in the
        // application's content has no use for bubbles up to this one.
        @Override
        public void arm() {
            Node focusOwner = getScene() == null ? null : getScene().getFocusOwner();
            Parent ancestor = focusOwner == null ? null : focusOwner.getParent();
            while (ancestor != null && ancestor != this) {
                ancestor = ancestor.getParent();
            }
            if (ancestor == null) {
                super.arm();
            }
        }
    }

    // ==================== File list ====================

    /**
     * The rows in a scroll pane, as tall as a few of them. The list is one Tab stop, and
     * the keys act on its current row.
     */
    final class FileList extends StackPane {

        private final Container container = new Container();
        private final ScrollPane scrollPane = new RowScrollPane(container);
        private final RowTimer rowTimer = new RowTimer();

        /** Created with the activation of the skin. */
        private FileReorderSupport reorderSupport;

        /** The rows in the order of the items, without those that are fading out. */
        private List<ItemView> rows = List.of();

        /** Never {@code null} while a list with rows has the focus. */
        private ItemView current;

        /** The key that ran the action of a row and is still down. */
        private KeyCode heldKey;

        FileList() {
            getStyleClass().add("file-list");
            setAccessibleRole(AccessibleRole.LIST_VIEW);
            // Not the rows' pane: the scroll pane scrolls to what gets the focus inside it,
            // and would jump to the end of a pane taller than its viewport.
            setFocusTraversable(true);
            getChildren().add(scrollPane);
            scrollPane.vvalueProperty().addListener(observable -> updateRowsNearViewport());
            scrollPane.viewportBoundsProperty().addListener(observable -> updateRowsNearViewport());
        }

        /**
         * Shows the rows in the given order. The removed ones fade out and stay among
         * the children, out of the layout, until they are gone.
         */
        void showRows(List<ItemView> rows, List<ItemView> removed) {
            reorderSupport.itemsChanged();
            replaceRows(rows);
            container.removeAllAnimated(removed);
            orderRows(rows);

            ObservableList<Node> children = container.getChildren();
            int index = 0;
            for (int i = 0; i < rows.size(); i++) {
                while (index < children.size() && isLeaving(children.get(index))) {
                    index++;
                }
                if (index == children.size()) {
                    container.addAllAnimated(rows.subList(i, rows.size()));
                    break;
                }
                if (children.get(index) != rows.get(i)) {
                    container.addAnimated(index, rows.get(i));
                }
                index++;
            }
        }

        // Brings the rows that are shown into the given order. Set in one go, so no row
        // counts as removed. The rows that are fading out keep their places between the
        // others.
        private void orderRows(List<ItemView> order) {
            ObservableList<Node> children = container.getChildren();
            Iterator<ItemView> staying = order.stream().filter(row -> row.getParent() == container).iterator();
            List<Node> ordered = new ArrayList<>(children);
            ordered.replaceAll(child -> isLeaving(child) ? child : staying.next());
            if (!ordered.equals(children)) {
                children.setAll(ordered);
            }
        }

        private static boolean isLeaving(Node child) {
            return ((ItemView) child).detached;
        }

        void release() {
            reorderSupport.giveUp();
            rowTimer.stop();
            // Those that are fading out too.
            for (Node child : container.getChildren()) {
                ((ItemView) child).releaseContent();
            }
            container.getChildren().clear();
        }

        // Rows that do not touch the viewport, with one row to spare on either side, are
        // invisible and load no thumbnail, so a long list costs no more than the rows one
        // can see. The translation of a row that is moving to another place is part of its
        // bounds. The row with the focus in it stays visible: hiding it would hand the focus
        // to the next row, and the scroll pane would scroll back to that one.
        private void updateRowsNearViewport() {
            double top = viewportTop();
            double bottom = top + viewportHeight();
            ItemView focusedRow = rowOf(getScene() == null ? null : getScene().getFocusOwner());
            for (Node child : container.getChildren()) {
                Bounds bounds = child.getBoundsInParent();
                double spare = bounds.getHeight();
                boolean near = bounds.getMaxY() >= top - spare && bounds.getMinY() <= bottom + spare;
                child.setVisible(near || child == focusedRow);
                ((ItemView) child).setNearViewport(near);
            }
        }

        /** The row that a node is in or is itself, or {@code null}. */
        private static ItemView rowOf(Node node) {
            Node ancestor = node;
            while (ancestor != null && !(ancestor instanceof ItemView)) {
                ancestor = ancestor.getParent();
            }
            return (ItemView) ancestor;
        }

        double viewportHeight() {
            return scrollPane.getViewportBounds().getHeight();
        }

        /** The position in the rows' pane that is at the top of the viewport. */
        double viewportTop() {
            return Math.max(0.0, container.getHeight() - viewportHeight()) * scrollPane.getVvalue();
        }

        // ==================== Current row ====================

        void initInput() {
            FocusShownTracker.install(this, disposer);
            RXFileUploadView control = getSkinnable();
            reorderSupport = new FileReorderSupport(this, control.reorderableProperty()
                    .and(controlTreeShowingProperty()).and(control.fileListVisibleProperty())
                    .and(control.disabledProperty().not()), disposer);
            // Filters: the scroll pane consumes every press and drag.
            disposer.registerEventFilter(this, MouseEvent.MOUSE_PRESSED, this::onPressed);
            disposer.registerEventFilter(this, MouseEvent.MOUSE_DRAGGED, reorderSupport::onDragged);
            disposer.registerEventFilter(this, MouseEvent.MOUSE_RELEASED, reorderSupport::onReleased);
            disposer.registerEventHandler(this, KeyEvent.KEY_PRESSED, this::onKeyPressed);
            disposer.registerEventHandler(this, KeyEvent.KEY_RELEASED, event -> heldKey = null);
            disposer.registerListener(focusedProperty(), live(this::onFocusChanged));
        }

        private void onFocusChanged() {
            heldKey = null;
            if (isFocused() && current == null && !rows.isEmpty()) {
                double top = Math.floor(viewportTop());
                setCurrent(rows.stream().filter(row -> row.getLayoutY() >= top).findFirst().orElse(rows.get(0)));
            }
        }

        private void replaceRows(List<ItemView> newRows) {
            List<ItemView> oldRows = rows;
            rows = newRows;
            if (current != null && current.detached) {
                setCurrent(stayingRowNextTo(oldRows.indexOf(current), oldRows));
            }
            if (current == null && isFocused() && !rows.isEmpty()) {
                setCurrent(rows.get(0));
            }
        }

        // The next row that stays, or else the previous one.
        private ItemView stayingRowNextTo(int index, List<ItemView> oldRows) {
            for (int i = index + 1; i < oldRows.size(); i++) {
                if (!oldRows.get(i).detached) {
                    return oldRows.get(i);
                }
            }
            for (int i = index - 1; i >= 0; i--) {
                if (!oldRows.get(i).detached) {
                    return oldRows.get(i);
                }
            }
            return null;
        }

        private void setCurrent(ItemView row) {
            if (row == current) {
                return;
            }
            if (current != null) {
                current.pseudoClassStateChanged(CURRENT_PSEUDO, false);
            }
            current = row;
            if (current != null) {
                current.pseudoClassStateChanged(CURRENT_PSEUDO, true);
            }
            notifyAccessibleAttributeChanged(AccessibleAttribute.FOCUS_ITEM);
        }

        /** Hands the focus on, if this list has it, before the list is hidden. */
        void passFocusTo(Node node) {
            Scene scene = getScene();
            if (scene == null || scene.getFocusOwner() != this) {
                return;
            }
            boolean focusShown = getPseudoClassStates().contains(FocusShownTracker.FOCUS_SHOWN);
            node.requestFocus();
            if (!focusShown) {
                // The list got the focus from a press, for example on the last remove button.
                FocusShownTracker.pressHandled(node);
            }
        }

        // ==================== Input ====================

        private void onPressed(MouseEvent event) {
            Node target = event.getTarget() instanceof Node node ? node : null;
            ItemView row = rowOf(target);
            if (row != null) {
                setCurrent(row);
            }
            // A control in the application's content that takes the focus uses the press and
            // the drag itself. Taking the focus in between would end what is edited there.
            boolean onFocusable = isOnFocusable(target, row);
            if (!onFocusable) {
                requestFocus();
                FocusShownTracker.pressHandled(this);
            }
            reorderSupport.onPressed(event, onFocusable ? null : row);
        }

        private static boolean isOnFocusable(Node target, ItemView row) {
            for (Node node = row == null ? null : target; node != row; node = node.getParent()) {
                if (node.isFocusTraversable()) {
                    return true;
                }
            }
            return false;
        }

        private void onKeyPressed(KeyEvent event) {
            // Keys that a control in the application's content has no use for bubble up to here.
            if (event.getTarget() != this) {
                return;
            }
            if (event.getCode() == KeyCode.ESCAPE && reorderSupport.cancel()) {
                event.consume();
                return;
            }
            if (current == null || event.isShiftDown() || event.isControlDown() || event.isMetaDown()) {
                return;
            }
            if (event.isAltDown()) {
                reorderWithKey(event);
                return;
            }
            switch (event.getCode()) {
                case UP, KP_UP -> moveBy(-1);
                case DOWN, KP_DOWN -> moveBy(1);
                case PAGE_UP -> moveBy(-rowsPerPage());
                case PAGE_DOWN -> moveBy(rowsPerPage());
                case HOME -> moveTo(0);
                case END -> moveTo(rows.size() - 1);
                case DELETE, BACK_SPACE -> requestRemove(current.item);
                case ENTER, SPACE -> {
                    // A key that is held down repeats, which would start and cancel in turn.
                    if (heldKey != event.getCode()) {
                        if (!current.hasAction()) {
                            return;
                        }
                        heldKey = event.getCode();
                        current.runAction();
                    }
                }
                default -> {
                    return;
                }
            }
            event.consume();
        }

        private void reorderWithKey(KeyEvent event) {
            int step = switch (event.getCode()) {
                case UP, KP_UP -> -1;
                case DOWN, KP_DOWN -> 1;
                default -> 0;
            };
            if (step == 0 || !getSkinnable().isReorderable()) {
                return;
            }
            event.consume();
            int index = rows.indexOf(current) + step;
            if (index >= 0 && index < rows.size()) {
                // Before the move: the rows get their new places in the next layout.
                scrollToRow(index);
                moveItem(current.item, index);
            }
        }

        // All rows are as tall as the tallest one.
        private double rowPitch() {
            return rows.get(0).getHeight() + container.snapSpaceY(container.getVgap());
        }

        private int rowsPerPage() {
            return Math.max(1, (int) Math.round(viewportHeight() / rowPitch()));
        }

        private void moveBy(int count) {
            moveTo(rows.indexOf(current) + count);
        }

        private void moveTo(int index) {
            setCurrent(rows.get(Math.max(0, Math.min(index, rows.size() - 1))));
            scrollTo(current.getLayoutY());
        }

        // Scrolls as little as it takes to show the row at this position.
        private void scrollTo(double top) {
            double range = container.getHeight() - viewportHeight();
            if (range <= 0.0) {
                return;
            }
            double lowestTop = top + rows.get(0).getHeight() - viewportHeight();
            if (top < viewportTop()) {
                scrollPane.setVvalue(top / range);
            } else if (lowestTop > viewportTop()) {
                scrollPane.setVvalue(lowestTop / range);
            }
        }

        // ==================== Dragging ====================

        // What the drag of a row needs to know. The places of the rows follow from their
        // height: during a drag the layout is a step behind.

        int getRowCount() {
            return rows.size();
        }

        /** The place of the row's item, which a drag does not change. */
        int indexOf(ItemView row) {
            return rows.indexOf(row);
        }

        /** The top of the row at this place, in the rows' pane. */
        double rowTop(int index) {
            return container.snappedTopInset() + index * rowPitch();
        }

        /** The middle of the row at this place, in the rows' pane. */
        double rowMiddle(int index) {
            return rowTop(index) + rows.get(0).getHeight() / 2.0;
        }

        boolean isRowInView(int index) {
            double distance = rowTop(index) - viewportTop();
            // Scrolling to a row does not hit it exactly.
            return distance >= -1.0 && distance + rows.get(0).getHeight() <= viewportHeight() + 1.0;
        }

        /** The distance of the viewport from the top of the list. */
        double viewportOffset() {
            return scrollPane.getLayoutY() + scrollPane.snappedTopInset();
        }

        /** The position of a point of the scene, seen from the top of the viewport. */
        double viewportYAt(double sceneX, double sceneY) {
            return sceneToLocal(sceneX, sceneY).getY() - viewportOffset();
        }

        void scrollToRow(int index) {
            scrollTo(rowTop(index));
        }

        /** Scrolls down by this distance, or up if it is negative; returns whether it did. */
        boolean scrollBy(double distance) {
            double range = container.getHeight() - viewportHeight();
            double value = scrollPane.getVvalue();
            if (range > 0.0) {
                scrollPane.setVvalue(Math.max(0.0, Math.min(1.0, value + distance / range)));
            }
            return scrollPane.getVvalue() != value;
        }

        /** Shows a row at another place than its item has. */
        void showMoved(ItemView row, int index) {
            List<ItemView> order = new ArrayList<>(rows);
            order.remove(row);
            order.add(index, row);
            orderRows(order);
        }

        /** Shows every row at the place its item has. */
        void showItemOrder() {
            orderRows(rows);
        }

        /** Moves the item of a row to this place, if it is not there yet. */
        void commitMove(ItemView row, int index) {
            if (indexOf(row) != index) {
                moveItem(row.item, index);
            }
        }

        /** The time rows take to change places, or {@code null} while they do so at once. */
        Duration getGlideDuration() {
            Duration duration = container.getAnimationDuration();
            return container.isAnimated() && isPlayable(duration) ? duration : null;
        }

        // ==================== Accessibility ====================

        // Counts the items, not the children: rows that are fading out are still there.
        @Override
        public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
            return switch (attribute) {
                case ITEM_COUNT -> rows.size();
                case ITEM_AT_INDEX -> parameters.length > 0 && parameters[0] instanceof Integer index
                        && index >= 0 && index < rows.size() ? rows.get(index) : null;
                case FOCUS_ITEM -> current;
                // What macOS reads when the current row changes. It has to be an ObservableList.
                case SELECTED_ITEMS -> current == null ? FXCollections.observableArrayList()
                        : FXCollections.observableArrayList(current);
                default -> super.queryAccessibleAttribute(attribute, parameters);
            };
        }

        // ==================== List height ====================

        @Override
        public Orientation getContentBias() {
            return Orientation.HORIZONTAL;
        }

        @Override
        protected double computeMinHeight(double width) {
            return heightOfRows(MIN_ROW_COUNT, width);
        }

        @Override
        protected double computePrefHeight(double width) {
            return heightOfRows(PREF_ROW_COUNT, width);
        }

        private double heightOfRows(int limit, double width) {
            Insets scrollInsets = scrollPane.getInsets();
            double rowsWidth = width < 0.0 ? -1.0 : Math.max(0.0, width - snappedLeftInset() - snappedRightInset()
                    - scrollInsets.getLeft() - scrollInsets.getRight());
            double height = container.prefHeight(rowsWidth);
            long count = container.getChildren().stream().filter(Node::isManaged).count();
            if (count > limit) {
                // All rows are as tall as the tallest one.
                double padding = container.snappedTopInset() + container.snappedBottomInset();
                double gap = container.snapSpaceY(container.getVgap());
                height = padding + (height - padding + gap) / count * limit - gap;
            }
            return snappedTopInset() + scrollInsets.getTop() + height + scrollInsets.getBottom()
                    + snappedBottomInset();
        }

        // ==================== Rows ====================

        /** One column of rows that updates those near the viewport as part of its layout. */
        private final class Container extends RXTilePane {

            Container() {
                // Without the pane's own style class, which defines the color roles anew: the
                // rows take the colors an application gives the control.
                getStyleClass().setAll("container");
                setMaxColumns(1);
                setItemsJustify(RXItemsJustify.STRETCH);
            }

            // The preferred width of a row is no minimum: in a narrow list the names get
            // shorter instead of the buttons being cut off.
            @Override
            protected double computeMinWidth(double height) {
                return 0.0;
            }

            @Override
            protected void layoutChildren() {
                super.layoutChildren();
                updateRowsNearViewport();
                if (hasMovingRows()) {
                    rowTimer.start();
                }
            }

            // A row that moves to its place is offset from it until it arrives.
            private boolean hasMovingRows() {
                return getChildren().stream().anyMatch(row -> row.getTranslateY() != 0.0);
            }
        }

        /**
         * Updates the rows near the viewport on every frame while rows move to their
         * places, which happens without a layout. Runs from the layout that sets them
         * moving, whatever its cause, until the last one has arrived.
         */
        private final class RowTimer extends AnimationTimer {
            @Override
            public void handle(long now) {
                updateRowsNearViewport();
                if (!container.hasMovingRows()) {
                    stop();
                }
            }
        }
    }

    private static boolean isPlayable(Duration duration) {
        return duration != null && !duration.isUnknown() && !duration.isIndefinite()
                && duration.greaterThan(Duration.ZERO);
    }

    /** Scrolls the rows vertically and leaves the focus to the list around it. */
    private static final class RowScrollPane extends ScrollPane {

        RowScrollPane(Node content) {
            super(content);
            setFitToWidth(true);
            setHbarPolicy(ScrollBarPolicy.NEVER);
            setFocusTraversable(false);
        }

        // Fitted to its width with no horizontal bar, so its height depends on its
        // width; ScrollPane does not say so itself.
        @Override
        public Orientation getContentBias() {
            return Orientation.HORIZONTAL;
        }

        // Never takes the focus: the scroll pane's behavior requests it on every press
        // and would then take the arrow keys to scroll.
        @Override
        public void requestFocus() {
        }
    }

    // ==================== Row ====================

    /** The row of one file. */
    final class ItemView extends HBox {

        private final RXFileItem item;
        private final Thumbnail thumbnail;
        private final VBox labelContainer = new VBox();
        private final Label title = new Label();
        private final Label description = new Label();
        private final Button actionButton = new Button();
        private final Region actionIcon = new Region();
        private final Button removeButton = new Button();
        private final Region removeIcon = new Region();
        private final RXSkinDisposer viewDisposer = new RXSkinDisposer();
        private final ChangeListener<RXFileItem.State> stateListener = live(this::updateState);
        private final ChangeListener<Number> progressListener = live(this::progressChanged);

        /** Holds what the application shows in place of the labels, or {@code null}. */
        private StackPane contentSlot;

        /** Created when the file is queued for the first time. */
        private RingIndicator indicator;

        /** The thumbnail being waited for, or {@code null}. */
        private ThumbnailQueue.Request thumbnailRequest;

        /** Set once the thumbnail was loaded or could not be. */
        private boolean thumbnailLoaded;

        /** Set once the item has left the list; the row may still be fading out. */
        private boolean detached;

        ItemView(RXFileItem item) {
            this.item = item;
            getStyleClass().add("item");
            setAccessibleRole(AccessibleRole.LIST_ITEM);
            setAlignment(Pos.CENTER_LEFT);

            thumbnail = new Thumbnail(IMAGE_EXTENSIONS.contains(extension()));

            labelContainer.getStyleClass().add("label-container");
            labelContainer.setMinWidth(0.0);
            HBox.setHgrow(labelContainer, Priority.ALWAYS);
            title.getStyleClass().add("title");
            title.setText(item.getName());
            description.getStyleClass().add("description");
            labelContainer.getChildren().addAll(title, description);

            initIconButton(actionButton, "action-button", actionIcon);
            initIconButton(removeButton, "remove-button", removeIcon);
            removeButton.setAccessibleText(Translations.text("RXFileUploadView.remove"));
            getChildren().addAll(thumbnail, labelContainer, actionButton, removeButton);

            // Weak: an application may keep the item longer than the control.
            viewDisposer.registerListener(item.stateProperty(), new WeakChangeListener<>(stateListener));
            viewDisposer.registerListener(item.progressProperty(), new WeakChangeListener<>(progressListener));
            viewDisposer.registerEventHandler(actionButton, ActionEvent.ACTION, event -> {
                event.consume();
                runAction();
            });
            viewDisposer.registerEventHandler(removeButton, ActionEvent.ACTION, event -> {
                event.consume();
                requestRemove(item);
            });
            updateState();
            updateContent();
        }

        private void initIconButton(Button button, String styleClass, Region icon) {
            button.getStyleClass().add(styleClass);
            // The list is a single Tab stop; the keyboard reaches the buttons' actions there.
            button.setFocusTraversable(false);
            RXSizing.lockToPrefSize(button);
            icon.getStyleClass().add("icon");
            icon.setMouseTransparent(true);
            RXSizing.lockToPrefSize(icon);
            button.setGraphic(icon);
        }

        /** Lets go of the item. The row can no longer be used, also while it fades out. */
        void detach() {
            detached = true;
            setMouseTransparent(true);
            viewDisposer.dispose();
            discardThumbnailRequest();
            thumbnail.finishFade();
            if (indicator != null) {
                indicator.dispose();
            }
        }

        // ==================== Content ====================

        private void updateContent() {
            Callback<RXFileItem, Node> factory = getSkinnable().getItemContentFactory();
            Node content = factory == null ? null : factory.call(item);
            if (content == null && contentSlot == null) {
                return;
            }
            int index = getChildren().indexOf(contentSlot == null ? labelContainer : contentSlot);
            releaseContent();
            if (content != null) {
                contentSlot = new StackPane(content);
                contentSlot.getStyleClass().add("content-slot");
                contentSlot.setAlignment(Pos.CENTER_LEFT);
                contentSlot.setMinWidth(0.0);
                HBox.setHgrow(contentSlot, Priority.ALWAYS);
            }
            getChildren().set(index, contentSlot == null ? labelContainer : contentSlot);
        }

        /** Leaves the application's node free. */
        private void releaseContent() {
            if (contentSlot != null) {
                contentSlot.getChildren().clear();
                contentSlot = null;
            }
        }

        // ==================== Thumbnail ====================

        void setNearViewport(boolean near) {
            // A row without a height has not been placed yet.
            if (near && getHeight() > 0.0) {
                requestThumbnail();
            } else if (thumbnailRequest != null && thumbnailRequest.withdraw()) {
                thumbnailRequest = null;
            }
        }

        private void requestThumbnail() {
            RXFileUploadView control = getSkinnable();
            if (detached || thumbnailLoaded || thumbnailRequest != null || item.getFile() == null
                    || !THUMBNAIL_EXTENSIONS.contains(extension()) || !control.isThumbnailsVisible()
                    || !control.isFileListVisible()) {
                return;
            }
            Scene scene = getScene();
            Window window = scene == null ? null : scene.getWindow();
            double scale = window == null ? 1.0 : window.getRenderScaleX();
            double size = Math.ceil(thumbnail.prefWidth(-1.0) * scale * THUMBNAIL_OVERSIZE);
            // An image of size 0 would be loaded in full.
            if (size > 0.0) {
                thumbnailRequest = thumbnailQueue.request(item.getFile(), size, this::showThumbnail);
            }
        }

        private void showThumbnail(Image image) {
            thumbnailRequest = null;
            thumbnailLoaded = true;
            if (image != null) {
                RXFileUploadView control = getSkinnable();
                Duration duration = control.getAnimationDuration();
                boolean fade = control.isAnimated() && isPlayable(duration) && controlTreeShowingProperty().get();
                thumbnail.showPicture(image, fade ? duration.multiply(THUMBNAIL_FADE_RATIO) : null);
            }
        }

        void removeThumbnail() {
            discardThumbnailRequest();
            thumbnailLoaded = false;
            thumbnail.removePicture();
        }

        private void discardThumbnailRequest() {
            if (thumbnailRequest != null) {
                thumbnailRequest.discard();
                thumbnailRequest = null;
            }
        }

        private String extension() {
            String name = item.getName();
            return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        }

        // ==================== State ====================

        private void updateState() {
            RXFileItem.State state = item.getState();
            pseudoClassStateChanged(READY_PSEUDO, state == RXFileItem.State.READY);
            pseudoClassStateChanged(QUEUED_PSEUDO, state == RXFileItem.State.QUEUED);
            pseudoClassStateChanged(UPLOADING_PSEUDO, state == RXFileItem.State.UPLOADING);
            pseudoClassStateChanged(SUCCEEDED_PSEUDO, state == RXFileItem.State.SUCCEEDED);
            pseudoClassStateChanged(FAILED_PSEUDO, state == RXFileItem.State.FAILED);
            pseudoClassStateChanged(CANCELLED_PSEUDO, state == RXFileItem.State.CANCELLED);
            updateTexts();
            updateAction();
        }

        private void updateTexts() {
            Function<RXFileItem, String> factory = getSkinnable().getDescriptionTextFactory();
            String text = factory == null ? null : factory.apply(item);
            if (text != null) {
                description.setText(text);
                setAccessibleText(text.isEmpty() ? item.getName()
                        : Translations.format("RXFileUploadView.itemTextShort", item.getName(), text));
                return;
            }
            String size = item.getSize() < 0L ? null : RXFormat.fileSize(item.getSize());
            String status = statusText();
            if (size == null || item.getState() == RXFileItem.State.FAILED) {
                description.setText(status);
            } else {
                description.setText(status == null ? size
                        : Translations.format("RXFileUploadView.itemDetails", size, status));
            }
            if (size != null && status != null) {
                setAccessibleText(Translations.format("RXFileUploadView.itemText", item.getName(), size, status));
            } else if (size != null || status != null) {
                setAccessibleText(Translations.format("RXFileUploadView.itemTextShort", item.getName(),
                        size != null ? size : status));
            } else {
                setAccessibleText(item.getName());
            }
        }

        private String statusText() {
            return switch (item.getState()) {
                case READY -> null;
                case QUEUED -> Translations.text("RXFileUploadView.stateQueued");
                case UPLOADING -> Translations.text("RXFileUploadView.stateUploading");
                case SUCCEEDED -> Translations.text("RXFileUploadView.stateSucceeded");
                case FAILED -> {
                    String reason = item.getErrorMessage();
                    yield reason == null || reason.isEmpty()
                            ? Translations.text("RXFileUploadView.stateFailed") : reason;
                }
                case CANCELLED -> Translations.text("RXFileUploadView.stateCancelled");
            };
        }

        // ==================== Accessibility ====================

        // Without its index, screen readers on Windows cannot move from row to row.
        @Override
        public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
            return switch (attribute) {
                case INDEX -> fileList.rows.indexOf(this);
                case SELECTED -> fileList.current == this;
                default -> super.queryAccessibleAttribute(attribute, parameters);
            };
        }

        // ==================== Action ====================

        private boolean isCancellable() {
            RXFileItem.State state = item.getState();
            return state == RXFileItem.State.QUEUED || state == RXFileItem.State.UPLOADING;
        }

        // Without a handler nothing can start, but what is waiting or uploading can
        // still be cancelled.
        private boolean hasAction() {
            return isCancellable()
                    || item.getState() != RXFileItem.State.SUCCEEDED && getSkinnable().getUploadHandler() != null;
        }

        private void runAction() {
            if (isCancellable()) {
                getSkinnable().cancel(item);
            } else {
                getSkinnable().upload(item);
            }
        }

        private void updateAction() {
            boolean shown = hasAction();
            actionButton.setVisible(shown);
            actionButton.setManaged(shown);
            if (isCancellable()) {
                if (indicator == null) {
                    indicator = createIndicator();
                }
                actionButton.setGraphic(indicator);
                actionButton.setAccessibleText(Translations.text("RXFileUploadView.cancel"));
            } else {
                actionButton.setGraphic(actionIcon);
                actionButton.setAccessibleText(item.getState() == RXFileItem.State.READY
                        ? Translations.text("RXFileUploadView.upload") : Translations.text("RXFileUploadView.retry"));
            }
            updateProgress();
        }

        private void progressChanged() {
            updateProgress();
            // The built-in texts do not tell the progress.
            if (getSkinnable().getDescriptionTextFactory() != null) {
                updateTexts();
            }
        }

        // A waiting file has an empty ring; one that is not uploading leaves it empty
        // for the next attempt.
        private void updateProgress() {
            if (indicator != null) {
                indicator.setProgress(item.getState() == RXFileItem.State.UPLOADING ? item.getProgress() : 0.0);
            }
        }

        private RingIndicator createIndicator() {
            RingIndicator ring = new RingIndicator();
            RXSizing.lockToPrefSize(ring);
            ring.setStopMarkVisible(true);
            viewDisposer.registerBinding(ring.paintProperty(), actionButton.textFillProperty());
            viewDisposer.registerBinding(ring.animatedProperty(), getSkinnable().animatedProperty());
            return ring;
        }
    }

    /** The picture of a file, or an icon while there is none. */
    private static final class Thumbnail extends StackPane {

        private final Region icon = new Region();

        /** Created with the first picture. */
        private FittedImageView picture;
        private FadeTransition fade;

        Thumbnail(boolean image) {
            getStyleClass().add("thumbnail");
            RXSizing.lockToPrefSize(this);
            icon.getStyleClass().add("icon");
            if (image) {
                icon.getStyleClass().add("image");
            }
            RXSizing.lockToPrefSize(icon);
            getChildren().add(icon);
        }

        /**
         * Shows a picture instead of the icon.
         *
         * @param image    the picture
         * @param duration the time it takes to appear, or {@code null} for none
         */
        void showPicture(Image image, Duration duration) {
            if (picture == null) {
                picture = new FittedImageView(this::requestLayout);
                getChildren().add(picture);
            }
            finishFade();
            icon.setVisible(false);
            picture.setImage(image);
            if (duration != null) {
                fade = new FadeTransition(duration, picture);
                fade.setFromValue(0.0);
                fade.setToValue(1.0);
                picture.setOpacity(0.0);
                fade.play();
            }
        }

        void removePicture() {
            finishFade();
            icon.setVisible(true);
            if (picture != null) {
                picture.setImage(null);
            }
        }

        void finishFade() {
            if (fade != null) {
                fade.stop();
                fade = null;
                picture.setOpacity(1.0);
            }
        }

        @Override
        protected void layoutChildren() {
            super.layoutChildren();
            if (picture != null) {
                picture.layoutIn(0.0, 0.0, getWidth(), getHeight(), RXImageFit.COVER, cornerRadius());
            }
        }

        // The picture covers the whole box, so it needs the corners of the background.
        private double cornerRadius() {
            Background background = getBackground();
            if (background == null || background.getFills().isEmpty()) {
                return 0.0;
            }
            CornerRadii radii = background.getFills().get(0).getRadii();
            double radius = radii.getTopLeftHorizontalRadius();
            return radii.isTopLeftHorizontalRadiusAsPercentage() ? radius * getWidth() : radius;
        }
    }
}
