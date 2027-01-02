package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXBBCodeView;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeBlock;
import io.github.leewyatt.rxcontrols.bbcode.BBCodeTagContext;
import io.github.leewyatt.rxcontrols.event.RXBBCodeLinkEvent;
import io.github.leewyatt.rxcontrols.internal.BBCodeParserAccess;
import io.github.leewyatt.rxcontrols.internal.BBCodeViewAccess;
import io.github.leewyatt.rxcontrols.internal.TextNavigation;
import io.github.leewyatt.rxcontrols.internal.bbcode.DocumentText;
import io.github.leewyatt.rxcontrols.internal.i18n.Translations;
import io.github.leewyatt.rxcontrols.skins.BBCodeRenderer.RenderedBlock;
import javafx.animation.AnimationTimer;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.geometry.Bounds;
import javafx.geometry.HPos;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.IndexRange;
import javafx.scene.control.MenuItem;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.ContextMenuEvent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.VBox;
import javafx.util.Callback;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Skin for {@link RXBBCodeView}. Each block of the document has its own node. When the document
 * changes, the blocks that are still the same keep theirs.
 *
 * <p>The text of the document is spread over many nodes. The selection is a range in the text of the
 * whole document; each passage shows the part of it that it contains. A press between two passages
 * counts for the closer one.
 */
public class RXBBCodeViewSkin extends RXSkinBase<RXBBCodeView> {

    // Pixels per second for each pixel that the mouse is outside of the visible area
    private static final double SCROLL_SPEED = 12;
    private static final double NANOS_PER_SECOND = 1_000_000_000;

    private final BBCodeRenderer renderer;
    private final VBox blocks = new VBox();
    private final List<RenderedBlock> renderedBlocks = new ArrayList<>();
    // Those of the parser when the blocks were created
    private Map<String, Callback<BBCodeTagContext, Node>> factories = Map.of();
    private DocumentText text;
    private Node placeholder;

    private BBCodeFlow hoveredFlow;
    private BBCodeFlow.Purpose pressedPurpose;
    private boolean isSelecting;
    private int dragAnchor;
    private int dragCaret;
    private Point2D dragPoint;
    private HorizontalScroller dragScroller;
    private final ScrollTimer scrollTimer = new ScrollTimer();

    private ContextMenu contextMenu;
    private MenuItem copyMenuItem;
    private MenuItem copyLinkMenuItem;
    private String contextLink;

    private boolean isActivated;
    private final InvalidationListener skinListener = observable -> activate();

    // ==================== Constructor ====================

    /**
     * Creates the skin for the given control.
     *
     * @param control the control this skin is attached to
     */
    public RXBBCodeViewSkin(RXBBCodeView control) {
        super(control);
        renderer = new BBCodeRenderer(control, this::fireLink, this::showSelection, this::addMouseHandlers);
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    private void activate() {
        RXBBCodeView control = getSkinnable();
        if (isActivated || control == null || control.getSkin() != this) {
            return;
        }
        isActivated = true;
        // Only what is used here is consumed, as in a label
        consumeMouseEvents(false);
        blocks.getStyleClass().add("blocks");
        getChildren().add(blocks);

        disposer.registerListener(control.documentProperty(), this::updateBlocks);
        disposer.registerListener(control.paragraphSpacingProperty(), this::recreateBlocks);
        disposer.registerListener(control.maxImageWidthProperty(), this::recreateBlocks);
        disposer.registerListener(control.maxImageHeightProperty(), this::recreateBlocks);
        disposer.registerListener(control.codeFontFamilyProperty(), this::recreateBlocks);
        disposer.registerListener(control.spoilerTitleProperty(), this::recreateBlocks);
        disposer.registerListener(control.tagFactoryProperty(), this::recreateBlocks);
        // The document can stay the same when the factories of the tags change
        disposer.registerListener(control.parserProperty(), this::updateBlocks);
        disposer.registerListener(control.effectiveNodeOrientationProperty(), this::recreateBlocks);
        disposer.registerListener(control.imageFactoryProperty(), () -> {
            renderer.clearImages();
            recreateBlocks();
        });
        disposer.registerListener(control.selectionProperty(), this::updateSelection);
        disposer.registerListener(control.placeholderProperty(), this::updatePlaceholder);
        disposer.registerListener(control.selectableProperty(), this::updateCursor);

        addMouseHandlers(blocks);
        disposer.registerEventHandler(control, KeyEvent.KEY_PRESSED, this::onKeyPressed);
        disposer.registerEventHandler(control, ContextMenuEvent.CONTEXT_MENU_REQUESTED, this::onContextMenuRequested);

        recreateBlocks();
        updateCursor();
    }

    private void fireLink(String address) {
        RXBBCodeView control = getSkinnable();
        if (control != null) {
            control.fireEvent(new RXBBCodeLinkEvent(control, RXBBCodeLinkEvent.LINK_ACTIVATED, address));
        }
    }

    // ==================== Blocks ====================

    private void recreateBlocks() {
        Node focused = focusOwnerInBlocks();
        blocks.setSpacing(getSkinnable().getParagraphSpacing());
        clearBlocks();
        updateBlocks();
        keepFocus(focused);
    }

    private void clearBlocks() {
        blocks.getChildren().clear();
        renderedBlocks.clear();
    }

    private Node focusOwnerInBlocks() {
        Scene scene = getSkinnable().getScene();
        Node focusOwner = scene == null ? null : scene.getFocusOwner();
        for (Node node = focusOwner; node != null; node = node.getParent()) {
            if (node == blocks) {
                return focusOwner;
            }
        }
        return null;
    }

    // Otherwise the focus would go to another control, and the next key would be for that one
    private void keepFocus(Node focused) {
        if (focused != null && focused.getScene() == null) {
            getSkinnable().requestFocus();
        }
    }

    private void updateBlocks() {
        RXBBCodeView control = getSkinnable();
        Node focused = focusOwnerInBlocks();
        text = BBCodeViewAccess.text(control);
        Map<String, Callback<BBCodeTagContext, Node>> newFactories =
                BBCodeParserAccess.factories(control.getParser());
        if (!newFactories.equals(factories)) {
            factories = newFactories;
            clearBlocks();
        }
        List<BBCodeBlock> newBlocks = control.getDocument().blocks();
        int oldSize = renderedBlocks.size();
        int newSize = newBlocks.size();
        int common = Math.min(oldSize, newSize);
        int start = 0;
        while (start < common && renderedBlocks.get(start).block().equals(newBlocks.get(start))) {
            start++;
        }
        int end = 0;
        while (end < common - start
                && renderedBlocks.get(oldSize - 1 - end).block().equals(newBlocks.get(newSize - 1 - end))) {
            end++;
        }
        List<RenderedBlock> replaced = renderedBlocks.subList(start, oldSize - end);
        // What is between two changes can still be the same
        Map<BBCodeBlock, Deque<RenderedBlock>> reusable = new HashMap<>();
        for (RenderedBlock block : replaced) {
            reusable.computeIfAbsent(block.block(), key -> new ArrayDeque<>()).add(block);
        }
        List<RenderedBlock> created = new ArrayList<>(newSize - end - start);
        for (BBCodeBlock block : newBlocks.subList(start, newSize - end)) {
            Deque<RenderedBlock> same = reusable.get(block);
            created.add(same == null || same.isEmpty() ? renderer.render(block) : same.remove());
        }
        replaced.clear();
        replaced.addAll(created);
        List<Node> replacedNodes = blocks.getChildren().subList(start, oldSize - end);
        replacedNodes.clear();
        replacedNodes.addAll(created.stream().map(RenderedBlock::node).toList());
        for (int i = 0; i < newSize; i++) {
            renderedBlocks.get(i).setFirstPassage(text.firstPassage(i));
        }
        if (hoveredFlow != null && hoveredFlow.getScene() == null) {
            setHovered(null, null);
        }
        renderer.retainImages(newBlocks);
        updatePlaceholder();
        updateSelection();
        keepFocus(focused);
    }

    // ==================== Placeholder ====================

    private void updatePlaceholder() {
        RXBBCodeView control = getSkinnable();
        Node newPlaceholder = control.getDocument().blocks().isEmpty() ? control.getPlaceholder() : null;
        if (newPlaceholder == placeholder) {
            return;
        }
        if (placeholder != null) {
            placeholder.getStyleClass().remove("placeholder");
            getChildren().remove(placeholder);
        }
        placeholder = newPlaceholder;
        if (newPlaceholder != null) {
            newPlaceholder.getStyleClass().add("placeholder");
            getChildren().add(newPlaceholder);
        }
        control.requestLayout();
    }

    // ==================== Selection ====================

    private void updateSelection() {
        for (RenderedBlock block : renderedBlocks) {
            for (BBCodeFlow flow : block.flows()) {
                select(block, flow);
            }
        }
    }

    // Text in a spoiler is there from when it is opened
    private void showSelection(BBCodeFlow flow) {
        for (RenderedBlock block : renderedBlocks) {
            if (block.flows().contains(flow)) {
                select(block, flow);
            }
        }
    }

    private void select(RenderedBlock block, BBCodeFlow flow) {
        IndexRange selection = getSkinnable().getSelection();
        int start = startOf(block, flow);
        flow.select(selection.getStart() - start, selection.getEnd() - start);
    }

    private int startOf(RenderedBlock block, BBCodeFlow flow) {
        return text.start(block.firstPassage() + flow.passage());
    }

    /** A place in the text of the document. */
    private record Place(int caret, int character, IndexRange passage) {
    }

    /** The text that is closest to a point. */
    private final class ClosestFlow {

        private final Point2D point;
        private RenderedBlock block;
        private BBCodeFlow flow;
        private double distance = Double.POSITIVE_INFINITY;

        private ClosestFlow(Point2D point) {
            this.point = point;
            int near = blockNear(point.getY());
            // Farther and farther away, first downwards and then upwards
            int below = near;
            while (below < renderedBlocks.size() && visit(renderedBlocks.get(below))) {
                below++;
            }
            int above = near - 1;
            while (above >= 0 && visit(renderedBlocks.get(above))) {
                above--;
            }
        }

        private boolean visit(RenderedBlock candidate) {
            if (distanceTo(candidate.node().getBoundsInParent()) >= distance) {
                return false;
            }
            for (BBCodeFlow candidateFlow : candidate.flows()) {
                if (isShown(candidateFlow)) {
                    double candidateDistance = distanceTo(
                            blocks.sceneToLocal(candidateFlow.localToScene(candidateFlow.getLayoutBounds())));
                    if (candidateDistance < distance) {
                        distance = candidateDistance;
                        flow = candidateFlow;
                        block = candidate;
                    }
                }
            }
            return true;
        }

        private double distanceTo(Bounds bounds) {
            double x = Math.max(0, Math.max(bounds.getMinX() - point.getX(), point.getX() - bounds.getMaxX()));
            double y = Math.max(0, Math.max(bounds.getMinY() - point.getY(), point.getY() - bounds.getMaxY()));
            return Math.hypot(x, y);
        }
    }

    /** Returns the place in the text that is closest to a point of the scene. */
    private Place placeAt(Point2D scenePoint) {
        ClosestFlow closest = new ClosestFlow(blocks.sceneToLocal(scenePoint));
        BBCodeFlow flow = closest.flow;
        if (flow == null) {
            return null;
        }
        Point2D local = flow.sceneToLocal(scenePoint);
        int start = startOf(closest.block, flow);
        return new Place(start + flow.offsetAt(local.getX(), local.getY()),
                start + flow.characterAt(local.getX(), local.getY()),
                new IndexRange(start, start + flow.length()));
    }

    private int blockNear(double y) {
        int low = 0;
        int high = renderedBlocks.size() - 1;
        while (low < high) {
            int middle = (low + high) >>> 1;
            if (renderedBlocks.get(middle).node().getBoundsInParent().getMaxY() < y) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }

    private boolean isShown(Node node) {
        for (Node parent = node; parent != blocks; parent = parent.getParent()) {
            if (parent == null || !parent.isVisible()) {
                return false;
            }
        }
        return true;
    }

    // ==================== Mouse ====================

    /**
     * Handles the mouse on content. Besides all blocks together, this is content inside of another
     * control, for example a spoiler: a control keeps the events for itself. If one does not, the
     * event is handled twice, which does no harm.
     */
    private void addMouseHandlers(Node content) {
        // They go away together with the nodes, all of which belong to this skin
        content.addEventHandler(MouseEvent.MOUSE_MOVED, this::onMouseMoved);
        // Also without a move, when other text gets under the mouse
        content.addEventHandler(MouseEvent.MOUSE_ENTERED_TARGET, this::onMouseMoved);
        content.addEventHandler(MouseEvent.MOUSE_EXITED, event -> setHovered(null, null));
        content.addEventHandler(MouseEvent.MOUSE_PRESSED, this::onMousePressed);
        content.addEventHandler(MouseEvent.MOUSE_DRAGGED, this::onMouseDragged);
        content.addEventHandler(MouseEvent.MOUSE_RELEASED, event -> stopSelecting());
        content.addEventHandler(MouseEvent.MOUSE_CLICKED, this::onMouseClicked);
    }

    private void updateCursor() {
        blocks.setCursor(getSkinnable().isSelectable() ? Cursor.TEXT : null);
    }

    /** Returns the text that a mouse event is on, or {@code null}. */
    private BBCodeFlow flowOf(MouseEvent event) {
        BBCodeFlow flow = event.getTarget() instanceof Node target ? flowAround(target) : null;
        // The text can be replaced between the press and the release. The click is then not for the new
        // one, but for what is around both.
        return flow != null ? flow : flowAround(event.getPickResult().getIntersectedNode());
    }

    private BBCodeFlow flowAround(Node start) {
        for (Node node = start; node != null && node != blocks; node = node.getParent()) {
            if (node instanceof BBCodeFlow flow) {
                return flow;
            }
        }
        return null;
    }

    private static BBCodeFlow.Zone zoneAt(BBCodeFlow flow, MouseEvent event) {
        if (flow == null) {
            return null;
        }
        Point2D point = flow.sceneToLocal(event.getSceneX(), event.getSceneY());
        return flow.zoneAt(point.getX(), point.getY());
    }

    private void onMouseMoved(MouseEvent event) {
        BBCodeFlow flow = flowOf(event);
        setHovered(flow, zoneAt(flow, event));
    }

    private void setHovered(BBCodeFlow flow, BBCodeFlow.Zone zone) {
        if (hoveredFlow != null && hoveredFlow != flow) {
            hoveredFlow.setHoveredZone(null);
            hoveredFlow.setCursor(null);
        }
        hoveredFlow = flow;
        if (flow != null) {
            flow.setHoveredZone(zone);
            flow.setCursor(zone == null ? null : Cursor.HAND);
        }
    }

    private void onMousePressed(MouseEvent event) {
        RXBBCodeView control = getSkinnable();
        hideContextMenu();
        BBCodeFlow.Zone zone = zoneAt(flowOf(event), event);
        pressedPurpose = zone == null ? null : zone.purpose();
        if (event.getButton() != MouseButton.PRIMARY || !control.isSelectable() || isOnFocusable(event)) {
            return;
        }
        control.requestFocus();
        Place place = placeAt(new Point2D(event.getSceneX(), event.getSceneY()));
        if (place == null) {
            return;
        }
        String content = text.text();
        // The character under the mouse: on the right half of the last one of a word, the closest
        // place for the caret is already behind the word.
        if (event.getClickCount() >= 3) {
            IndexRange line = TextNavigation.paragraphRangeAt(content.substring(place.passage.getStart(),
                    place.passage.getEnd()), place.character - place.passage.getStart());
            control.selectRange(place.passage.getStart() + line.getStart(), place.passage.getStart() + line.getEnd());
        } else if (event.getClickCount() == 2) {
            IndexRange word = TextNavigation.wordRangeAt(content.substring(place.passage.getStart(),
                    place.passage.getEnd()), place.character - place.passage.getStart());
            control.selectRange(place.passage.getStart() + word.getStart(), place.passage.getStart() + word.getEnd());
        } else if (event.isShiftDown()) {
            control.extendSelection(place.caret);
        } else {
            control.positionCaret(place.caret);
        }
        isSelecting = true;
        dragAnchor = control.getAnchor();
        dragCaret = control.getCaretPosition();
        dragScroller = scrollerOf(event);
        event.consume();
    }

    // The title of a spoiler, or a node of the application: the press is for that. Text in a pane that
    // can have the focus is still text, but not in a button.
    private boolean isOnFocusable(MouseEvent event) {
        boolean isOnText = false;
        for (Node node = (Node) event.getTarget(); node != null && node != blocks; node = node.getParent()) {
            isOnText |= node instanceof BBCodeFlow || node instanceof BBCodeImage;
            if (node.isFocusTraversable() && (!isOnText || node instanceof ButtonBase)) {
                return true;
            }
        }
        return false;
    }

    private HorizontalScroller scrollerOf(MouseEvent event) {
        for (Node node = (Node) event.getTarget(); node != null && node != blocks; node = node.getParent()) {
            if (node instanceof HorizontalScroller scroller) {
                return scroller;
            }
        }
        return null;
    }

    private void onMouseDragged(MouseEvent event) {
        if (!isSelecting || event.getButton() != MouseButton.PRIMARY) {
            return;
        }
        dragPoint = new Point2D(event.getSceneX(), event.getSceneY());
        event.consume();
        extendToDragPoint();
        if (isSelecting && isOutside()) {
            scrollTimer.start();
        } else {
            scrollTimer.stop();
        }
    }

    private void extendToDragPoint() {
        RXBBCodeView control = getSkinnable();
        if (control.getAnchor() != dragAnchor || control.getCaretPosition() != dragCaret) {
            // The text has changed, and with it the selection is gone
            stopSelecting();
            return;
        }
        Place place = placeAt(dragPoint);
        if (place != null) {
            // Not extendSelection: the end where the drag began has to stay
            control.selectRange(dragAnchor, place.caret);
            dragCaret = control.getCaretPosition();
        }
    }

    private void stopSelecting() {
        isSelecting = false;
        dragScroller = null;
        scrollTimer.stop();
    }

    private void onMouseClicked(MouseEvent event) {
        if (event.getButton() != MouseButton.PRIMARY || event.getClickCount() != 1 || !event.isStillSincePress()) {
            return;
        }
        BBCodeFlow flow = flowOf(event);
        BBCodeFlow.Zone zone = zoneAt(flow, event);
        // Text that arrives can move something else under the mouse after the press
        if (zone != null && zone.purpose().equals(pressedPurpose)) {
            event.consume();
            flow.activate(zone, this::fireLink);
            if (zone.link() == null) {
                // There can be a link below
                onMouseMoved(event);
            }
        }
    }

    // ==================== Scrolling along ====================

    private boolean isOutside() {
        return horizontalExcess() != 0 || !verticalExcess().equals(Point2D.ZERO);
    }

    // How far the mouse is beside the code or table where the selection began
    private double horizontalExcess() {
        if (dragScroller == null) {
            return 0;
        }
        return excess(dragScroller.sceneToLocal(dragPoint).getX(), 0, dragScroller.getWidth());
    }

    // How far the mouse is outside of the scroll pane around the view
    private Point2D verticalExcess() {
        SurroundingViewport viewport = SurroundingViewport.around(getSkinnable());
        if (viewport == null) {
            return Point2D.ZERO;
        }
        Bounds visible = viewport.visibleIn(blocks);
        Point2D point = blocks.sceneToLocal(dragPoint);
        double x = dragScroller != null ? 0 : excess(point.getX(), visible.getMinX(), visible.getMaxX());
        return new Point2D(x, excess(point.getY(), visible.getMinY(), visible.getMaxY()));
    }

    private static double excess(double value, double min, double max) {
        return value < min ? value - min : Math.max(0, value - max);
    }

    /** Scrolls as long as the mouse is held outside of what is visible. */
    private final class ScrollTimer extends AnimationTimer {

        private long lastTime = -1;

        @Override
        public void start() {
            if (lastTime < 0) {
                lastTime = 0;
                super.start();
            }
        }

        @Override
        public void stop() {
            lastTime = -1;
            super.stop();
        }

        @Override
        public void handle(long now) {
            RXBBCodeView control = getSkinnable();
            if (lastTime < 0) {
                return;
            }
            if (control.getScene() == null) {
                stopSelecting();
                return;
            }
            double seconds = lastTime == 0 ? 0 : (now - lastTime) / NANOS_PER_SECOND;
            lastTime = now;
            double horizontal = horizontalExcess();
            if (horizontal != 0) {
                dragScroller.scrollBy(horizontal * SCROLL_SPEED * seconds);
            }
            Point2D excess = verticalExcess();
            SurroundingViewport viewport = SurroundingViewport.around(control);
            if (viewport != null) {
                viewport.moveBy(-excess.getX() * SCROLL_SPEED * seconds, -excess.getY() * SCROLL_SPEED * seconds);
            }
            extendToDragPoint();
        }
    }

    // ==================== Keyboard ====================

    private void onKeyPressed(KeyEvent event) {
        RXBBCodeView control = getSkinnable();
        KeyCode code = event.getCode();
        if (code == KeyCode.ENTER || code == KeyCode.SPACE) {
            if (event.getTarget() instanceof Node target && target.getParent() instanceof BBCodeFlow flow
                    && flow.zoneOf(target) != null) {
                event.consume();
                flow.activate(flow.zoneOf(target), this::fireLink);
            }
            return;
        }
        if (!control.isSelectable()) {
            return;
        }
        if (event.isShortcutDown() && code == KeyCode.C) {
            control.copy();
            event.consume();
        } else if (event.isShortcutDown() && code == KeyCode.A) {
            control.selectAll();
            event.consume();
        } else if (code == KeyCode.ESCAPE && control.getSelection().getLength() > 0) {
            // Without a selection, the key is for the dialog or popover around the view
            control.deselect();
            event.consume();
        }
    }

    // ==================== Context menu ====================

    private void onContextMenuRequested(ContextMenuEvent event) {
        RXBBCodeView control = getSkinnable();
        // The menu of the application, if there is one, is shown by the control itself
        if (!control.isSelectable() || control.getContextMenu() != null
                || control.getOnContextMenuRequested() != null) {
            return;
        }
        if (contextMenu == null) {
            createContextMenu();
        }
        contextLink = linkOf(event);
        copyLinkMenuItem.setVisible(contextLink != null);
        copyMenuItem.setDisable(control.getSelectedText().isEmpty());
        contextMenu.show(control, event.getScreenX(), event.getScreenY());
        event.consume();
    }

    private String linkOf(ContextMenuEvent event) {
        if (!(event.getTarget() instanceof Node target)) {
            return null;
        }
        if (target.getParent() instanceof BBCodeFlow flow && flow.zoneOf(target) != null) {
            // Requested with the keyboard
            return flow.zoneOf(target).link();
        }
        for (Node node = target; node != null && node != blocks; node = node.getParent()) {
            if (node instanceof BBCodeFlow flow) {
                Point2D point = flow.sceneToLocal(event.getSceneX(), event.getSceneY());
                BBCodeFlow.Zone zone = flow.zoneAt(point.getX(), point.getY());
                return zone == null ? null : zone.link();
            }
        }
        return null;
    }

    private void createContextMenu() {
        copyMenuItem = new MenuItem(Translations.text("RXTextView.copyMenuItem"));
        copyMenuItem.setOnAction(action -> getSkinnable().copy());
        copyLinkMenuItem = new MenuItem(Translations.text("RXBBCodeView.copyLinkMenuItem"));
        copyLinkMenuItem.setOnAction(action -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(contextLink);
            Clipboard.getSystemClipboard().setContent(content);
        });
        MenuItem selectAllMenuItem = new MenuItem(Translations.text("RXTextView.selectAllMenuItem"));
        selectAllMenuItem.setOnAction(action -> getSkinnable().selectAll());
        contextMenu = new ContextMenu(copyMenuItem, copyLinkMenuItem, selectAllMenuItem);
    }

    private void hideContextMenu() {
        if (contextMenu != null) {
            contextMenu.hide();
        }
    }

    // ==================== Layout ====================

    private Node shownNode() {
        return placeholder != null ? placeholder : blocks;
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        blocks.resizeRelocate(x, y, w, h);
        if (placeholder != null) {
            layoutInArea(placeholder, x, y, w, h, -1, HPos.CENTER, VPos.CENTER);
        }
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return leftInset + shownNode().minWidth(-1) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + shownNode().prefWidth(-1) + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        double contentWidth = width < 0 ? -1 : Math.max(0, width - leftInset - rightInset);
        return topInset + shownNode().prefHeight(contentWidth) + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return computePrefHeight(width, topInset, rightInset, bottomInset, leftInset);
    }

    // ==================== Dispose ====================

    /** {@inheritDoc} */
    @Override
    protected void disposeSkin() {
        scrollTimer.stop();
        hideContextMenu();
        renderer.clearImages();
        if (placeholder != null) {
            placeholder.getStyleClass().remove("placeholder");
            getChildren().remove(placeholder);
        }
        blocks.getChildren().clear();
        renderedBlocks.clear();
        getChildren().remove(blocks);
    }
}
