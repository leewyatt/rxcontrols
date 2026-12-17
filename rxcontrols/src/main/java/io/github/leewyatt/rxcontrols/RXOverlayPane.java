package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.NavigationPanelLayer;
import io.github.leewyatt.rxcontrols.internal.BurstLayer;
import io.github.leewyatt.rxcontrols.internal.DialogLayer;
import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.internal.TourLayer;
import io.github.leewyatt.rxcontrols.internal.ValidationFeedbackAccess;
import io.github.leewyatt.rxcontrols.internal.ValidationHintLayer;

import javafx.beans.DefaultProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ObservableList;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.SubScene;
import javafx.scene.layout.Region;
import javafx.stage.PopupWindow;
import javafx.stage.Window;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A pane that shows its content with the overlays of {@link RXDialog},
 * {@link RXSnackbars}, {@link RXBursts}, {@link RXTour} and the panels of
 * {@link RXNavigationMenu} on top of it. These show inside the nearest
 * {@code RXOverlayPane} above the node they are given, so an application
 * wraps its scene root once:
 *
 * <pre>{@code
 * stage.setScene(new Scene(new RXOverlayPane(root)));
 * }</pre>
 *
 * <p>The content is laid out the way a scene lays out its root: a resizable
 * node fills the pane, whatever its maximum size, and a node that is not
 * resizable, such as a {@code Group}, keeps its size and position. The pane
 * measures like its content and, for a node that is not resizable, reaches
 * the far edge of its layout bounds. The overlays cover the whole pane, above
 * the content and in a fixed order: navigation menu panels, then snackbars,
 * then dialogs, then a tour, then bursts. The hint cards and field icons of
 * {@code RXValidationFeedback} lie right above the content for a field in
 * the content, so the other overlays cover them. In a dialog they lie just
 * above that dialog, below any later dialog and its backdrop. Each overlay
 * is created on first use. Replacing the page with {@link #setContent(Node)}
 * leaves open dialogs and snackbars as they are.</p>
 *
 * <p>A pane can sit anywhere in a scene, and panes can be nested: a pane
 * around a part of the window keeps what is requested from inside it within
 * that part. A request goes to the nearest pane above its node; to show
 * further out, pass a node outside the inner pane, or the pane returned by
 * {@link #findOutermost(Node)}. The search starts at the node itself and
 * follows its parents. From the root of a sub-scene it continues at the
 * {@code SubScene} node.</p>
 *
 * <p>Dialogs, snackbars and tours can find a pane outside a popup window.
 * The search continues at the popup's owner node or, if there is none, at
 * the root of the owner window's scene. {@link #find(Node)} and
 * {@link #findOutermost(Node)} follow the same path.</p>
 *
 * <p>Bursts, navigation menu panels and the hint cards and field icons of
 * {@code RXValidationFeedback} look for a pane only in their own window.
 * To show them in a popup, wrap its content in an {@code RXOverlayPane}.</p>
 *
 * <p>The pane does nothing when its content is replaced or when it leaves its
 * scene. A dialog that is open stays open and is there again when the pane is
 * back in a scene; close it first if it should not be. Snackbars and bursts
 * end, as they do whenever they leave a scene.</p>
 */
@DefaultProperty("content")
public class RXOverlayPane extends Region {

    // ==================== Constants ====================

    private static final String DEFAULT_STYLE_CLASS = "rx-overlay-pane";

    // The overlays from the bottom up. Each is inserted below the first one
    // above it that exists, wherever the content is in the child list: the
    // application may have moved the content to the front.
    private static final int CONTENT_HINT_RANK = 0;
    private static final int NAVIGATION_RANK = 1;
    private static final int SNACKBAR_RANK = 2;
    private static final int DIALOG_RANK = 3;
    private static final int OVERLAY_HINT_RANK = 4;
    private static final int TOUR_RANK = 5;
    private static final int BURST_RANK = 6;

    static {
        ValidationFeedbackAccess.install(new ValidationFeedbackAccess.Bridge() {
            @Override
            public RXOverlayPane hostOf(Node field) {
                // Not through popups: the card shows in the field's own window.
                return nearest(field, false);
            }

            @Override
            public ValidationHintLayer layerFor(RXOverlayPane pane, Node field) {
                return pane.validationHintLayerFor(field);
            }

            @Override
            public String missingPaneMessage(String request, String role) {
                return RXOverlayPane.missingPaneMessage(request, role);
            }
        });
    }

    // ==================== Internal State ====================

    private Node currentContent;
    private boolean updatingContent;
    private ValidationHintLayer contentHintLayer;
    private NavigationPanelLayer navigationLayer;
    private RXSnackbarHost snackbarHost;
    private DialogLayer dialogLayer;
    private ValidationHintLayer overlayHintLayer;
    private TourLayer tourLayer;
    private BurstLayer burstLayer;

    // ==================== Constructors ====================

    /**
     * Creates an empty overlay pane.
     */
    public RXOverlayPane() {
        this(null);
    }

    /**
     * Creates an overlay pane with the given content.
     *
     * @param content the content node, or {@code null}
     */
    public RXOverlayPane(Node content) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setContent(content);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }

    // ==================== Content ====================

    private final ObjectProperty<Node> content =
            new SimpleObjectProperty<>(this, "content") {
                @Override
                protected void invalidated() {
                    updateContent();
                }
            };

    /**
     * The node shown below the overlays, usually the application's root
     * layout. May be {@code null}. Replacing it does not touch the overlays.
     * A value set from a listener that runs while the pane takes or releases
     * its content is applied once that change is complete, so the new node is
     * not in the pane yet when the call returns.
     *
     * @return the content property
     */
    public final ObjectProperty<Node> contentProperty() {
        return content;
    }

    /**
     * Returns the content node.
     *
     * @return the content node, or {@code null}
     */
    public final Node getContent() {
        return content.get();
    }

    /**
     * Sets the content node.
     *
     * @param value the content node, or {@code null}
     */
    public final void setContent(Node value) {
        content.set(value);
    }

    // ==================== Lookup ====================

    /**
     * Finds the nearest overlay pane at or above the given node. If the node
     * is in a popup and no pane is found there, the search continues through
     * the popup's owner.
     *
     * <p>From inside a {@code SubScene}, a pane outside of it is found only
     * while the {@code SubScene} is in a scene.</p>
     *
     * @param node the node to search from
     * @return the nearest overlay pane, or empty when there is none
     * @throws NullPointerException if {@code node} is {@code null}
     */
    public static Optional<RXOverlayPane> find(Node node) {
        Objects.requireNonNull(node, "node");
        return Optional.ofNullable(search(node, true, false));
    }

    /**
     * Finds the outermost overlay pane at or above the given node, usually the
     * one at the scene root. Pass it as the owner to show over the whole window
     * from inside a nested pane.
     *
     * @param node the node to search from
     * @return the outermost overlay pane, or empty when there is none
     * @throws NullPointerException if {@code node} is {@code null}
     */
    public static Optional<RXOverlayPane> findOutermost(Node node) {
        Objects.requireNonNull(node, "node");
        return Optional.ofNullable(search(node, true, true));
    }

    static RXOverlayPane nearest(Node node, boolean throughPopups) {
        return search(node, throughPopups, false);
    }

    static String missingPaneMessage(String request, String role) {
        return request + ": no RXOverlayPane above the " + role + " node. Wrap the scene root once, "
                + "for example new Scene(new RXOverlayPane(root)), or pass a node that is inside an "
                + "RXOverlayPane.";
    }

    private static RXOverlayPane search(Node start, boolean throughPopups, boolean outermost) {
        RXOverlayPane found = null;
        // The roots already left for the node above them: an owner chain that
        // loops back into its own popup ends the search.
        Set<Node> leftRoots = null;
        Node node = start;
        while (node != null) {
            if (node instanceof RXOverlayPane pane) {
                if (!outermost) {
                    return pane;
                }
                found = pane;
            }
            Node above = node.getParent();
            if (above == null) {
                above = aboveRoot(node, throughPopups);
                if (above != null) {
                    if (leftRoots == null) {
                        leftRoots = Collections.newSetFromMap(new IdentityHashMap<>());
                    }
                    if (!leftRoots.add(node)) {
                        break;
                    }
                }
            }
            node = above;
        }
        return found;
    }

    // Where the search goes on from a node without a parent: the SubScene
    // node of a sub-scene root, or what a popup window was shown for.
    private static Node aboveRoot(Node root, boolean throughPopups) {
        Scene scene = root.getScene();
        if (scene == null) {
            return null;
        }
        if (scene.getRoot() != root) {
            return subSceneOf(root, scene.getRoot());
        }
        if (!throughPopups || !(scene.getWindow() instanceof PopupWindow popup)) {
            return null;
        }
        Node ownerNode = popup.getOwnerNode();
        if (ownerNode != null) {
            return ownerNode;
        }
        Window ownerWindow = popup.getOwnerWindow();
        Scene ownerScene = ownerWindow == null ? null : ownerWindow.getScene();
        return ownerScene == null ? null : ownerScene.getRoot();
    }

    // JavaFX has no public link from the root of a sub-scene to its SubScene
    // node, so the scene is searched for it.
    private static SubScene subSceneOf(Node subSceneRoot, Parent from) {
        for (Node child : from.getChildrenUnmodifiable()) {
            SubScene found = null;
            if (child instanceof SubScene subScene) {
                found = subScene.getRoot() == subSceneRoot ? subScene : subSceneOf(subSceneRoot, subScene.getRoot());
            } else if (child instanceof Parent parent) {
                found = subSceneOf(subSceneRoot, parent);
            }
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    // ==================== Overlays ====================

    /**
     * Returns the snackbar host of this pane, creating it on the first call.
     * Use it to set where snackbars appear, their margin or their queue; the
     * {@link RXSnackbars} methods show in it. It belongs to this pane and
     * must not be moved to another parent. {@link RXSnackbars#hostFor(Node)}
     * looks for it without creating it.
     *
     * @return the snackbar host of this pane
     */
    public final RXSnackbarHost getOrCreateSnackbarHost() {
        if (snackbarHost == null) {
            // The field is set before the node is added, so a listener that
            // asks again while it is being added gets this same host.
            snackbarHost = new RXSnackbarHost();
            addOverlay(snackbarHost, SNACKBAR_RANK);
        }
        return snackbarHost;
    }

    RXSnackbarHost createdSnackbarHost() {
        return snackbarHost;
    }

    NavigationPanelLayer ensureNavigationLayer() {
        if (navigationLayer == null) {
            navigationLayer = new NavigationPanelLayer();
            addOverlay(navigationLayer, NAVIGATION_RANK);
        }
        return navigationLayer;
    }

    DialogLayer ensureDialogLayer() {
        if (dialogLayer == null) {
            dialogLayer = new DialogLayer();
            addOverlay(dialogLayer, DIALOG_RANK);
        }
        return dialogLayer;
    }

    ValidationHintLayer ensureValidationHintLayer(boolean overOverlays) {
        if (overOverlays) {
            if (overlayHintLayer == null) {
                overlayHintLayer = new ValidationHintLayer();
                addOverlay(overlayHintLayer, OVERLAY_HINT_RANK);
            }
            return overlayHintLayer;
        }
        if (contentHintLayer == null) {
            contentHintLayer = new ValidationHintLayer();
            addOverlay(contentHintLayer, CONTENT_HINT_RANK);
        }
        return contentHintLayer;
    }

    private ValidationHintLayer validationHintLayerFor(Node field) {
        for (Node node = field; node != null && node != this; node = node.getParent()) {
            if (node.getParent() == this) {
                return ensureValidationHintLayer(node != currentContent);
            }
            if (node instanceof RXDialog<?> dialog && node.getParent() instanceof DialogLayer layer) {
                return layer.ensureValidationHintLayer(dialog);
            }
        }
        // The pane itself and fields whose parent chain ends at a sub-scene root count as content.
        return ensureValidationHintLayer(false);
    }

    TourLayer ensureTourLayer() {
        if (tourLayer == null) {
            tourLayer = new TourLayer();
            addOverlay(tourLayer, TOUR_RANK);
        }
        return tourLayer;
    }

    BurstLayer ensureBurstLayer() {
        if (burstLayer == null) {
            burstLayer = new BurstLayer();
            addOverlay(burstLayer, BURST_RANK);
            // Resolves -rx-burst-color now, so the very first burst has it.
            burstLayer.applyCss();
        }
        return burstLayer;
    }

    // An overlay is unmanaged: it lays out on its own, and what happens in it
    // never asks the pane or the content for a new layout. Its view order
    // keeps it in front of the content whatever view order the content has;
    // among themselves the overlays keep the order of the child list.
    private void addOverlay(Node overlay, int rank) {
        ObservableList<Node> children = getChildren();
        int index = children.size();
        for (int above = rank + 1; above <= BURST_RANK; above++) {
            Node node = overlayAt(above);
            if (node != null) {
                index = children.indexOf(node);
                break;
            }
        }
        overlay.setManaged(false);
        overlay.setViewOrder(Double.NEGATIVE_INFINITY);
        children.add(index, overlay);
        overlay.resizeRelocate(0.0, 0.0, getWidth(), getHeight());
    }

    private Node overlayAt(int rank) {
        return switch (rank) {
            case CONTENT_HINT_RANK -> contentHintLayer;
            case NAVIGATION_RANK -> navigationLayer;
            case SNACKBAR_RANK -> snackbarHost;
            case DIALOG_RANK -> dialogLayer;
            case OVERLAY_HINT_RANK -> overlayHintLayer;
            case TOUR_RANK -> tourLayer;
            case BURST_RANK -> burstLayer;
            default -> throw new IllegalArgumentException("No overlay of rank " + rank);
        };
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    public Orientation getContentBias() {
        Node node = managedContent();
        return node == null ? null : node.getContentBias();
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height) {
        Node node = managedContent();
        return node == null
                ? horizontalInsets()
                : horizontalInsets() + originX(node) + node.minWidth(within(height, verticalInsets()));
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width) {
        Node node = managedContent();
        return node == null
                ? verticalInsets()
                : verticalInsets() + originY(node) + node.minHeight(within(width, horizontalInsets()));
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height) {
        Node node = managedContent();
        return node == null
                ? horizontalInsets()
                : horizontalInsets() + originX(node) + node.prefWidth(within(height, verticalInsets()));
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width) {
        Node node = managedContent();
        return node == null
                ? verticalInsets()
                : verticalInsets() + originY(node) + node.prefHeight(within(width, horizontalInsets()));
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxWidth(double height) {
        Node node = managedContent();
        return node == null
                ? Double.MAX_VALUE
                : horizontalInsets() + originX(node) + node.maxWidth(within(height, verticalInsets()));
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxHeight(double width) {
        Node node = managedContent();
        return node == null
                ? Double.MAX_VALUE
                : verticalInsets() + originY(node) + node.maxHeight(within(width, horizontalInsets()));
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        double width = getWidth();
        double height = getHeight();
        Node node = managedContent();
        // Like a scene root: a resizable node takes the whole area, whatever
        // its maximum size, and a node that is not resizable is left alone.
        if (node != null && node.isResizable()) {
            double left = snappedLeftInset();
            double top = snappedTopInset();
            node.resizeRelocate(left, top,
                    Math.max(0.0, width - left - snappedRightInset()),
                    Math.max(0.0, height - top - snappedBottomInset()));
        }
        fill(contentHintLayer, width, height);
        fill(navigationLayer, width, height);
        fill(snackbarHost, width, height);
        fill(dialogLayer, width, height);
        fill(overlayHintLayer, width, height);
        fill(tourLayer, width, height);
        fill(burstLayer, width, height);
    }

    // ==================== Helpers ====================

    // A listener may set the content again while the child list is changing. That call
    // returns at once, and the loop applies the newest value when the change it
    // interrupted is complete, so the child list is never changed from inside its own
    // change.
    private void updateContent() {
        if (updatingContent) {
            return;
        }
        updatingContent = true;
        try {
            for (Node next = getContent(); currentContent != next; next = getContent()) {
                ObservableList<Node> children = getChildren();
                int index = currentContent == null ? -1 : children.indexOf(currentContent);
                if (next == null) {
                    if (index >= 0) {
                        children.remove(index);
                    }
                } else if (index >= 0) {
                    children.set(index, next);
                } else {
                    children.add(0, next);
                }
                currentContent = next;
                // A size asked for while the field was behind the child list may be that
                // of another content, and must not stay cached.
                requestLayout();
            }
        } finally {
            updatingContent = false;
        }
    }

    // While the child list changes, the field still names the old content. The property
    // is asked first: it names the new one, unless a listener has set it again.
    private Node managedContent() {
        Node node = getContent();
        if (node == null || node.getParent() != this) {
            node = currentContent;
        }
        return node == null || node.getParent() != this || !node.isManaged() ? null : node;
    }

    // A node that is not resizable keeps its own position, so the pane has to
    // reach its far edge; a scene measures such a root the same way.
    private static double originX(Node node) {
        return node.isResizable() ? 0.0 : node.getLayoutX() + node.getLayoutBounds().getMinX();
    }

    private static double originY(Node node) {
        return node.isResizable() ? 0.0 : node.getLayoutY() + node.getLayoutBounds().getMinY();
    }

    private static void fill(Node overlay, double width, double height) {
        if (overlay != null) {
            overlay.resizeRelocate(0.0, 0.0, width, height);
        }
    }

    private double horizontalInsets() {
        return snappedLeftInset() + snappedRightInset();
    }

    private double verticalInsets() {
        return snappedTopInset() + snappedBottomInset();
    }

    // The size left for the content inside the insets; -1 stays "not given".
    private static double within(double size, double insets) {
        return size == -1.0 ? -1.0 : Math.max(0.0, size - insets);
    }
}
