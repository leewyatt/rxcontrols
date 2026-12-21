package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXAvatar.DisplayState;
import io.github.leewyatt.rxcontrols.RXAvatar.ShapeType;
import io.github.leewyatt.rxcontrols.utils.RXMath;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeType;

/**
 * Default skin for {@link RXAvatar}.
 *
 * <p>The visible rendering area is always {@code min(width, height)} square,
 * centered within the control bounds. This ensures the avatar remains
 * square/circular regardless of the control's aspect ratio.</p>
 *
 * <p>A {@code ring} outline is drawn over every state, matching the clip shape, so
 * the edge stays visible where an image or disc meets a background of the same
 * tone.</p>
 */
public class RXAvatarSkin extends RXSkinBase<RXAvatar> {

    private static final double DEFAULT_PREF_SIZE = 40;

    private final ImageView imageView;
    private final Group imageWrapper;
    private final StackPane textWrapper;
    private final Label textLabel;
    private final StackPane defaultIconWrapper;
    private final Region defaultIcon;
    private final Rectangle ring;

    // Only one node is visible at a time, so a single pair of clip shapes suffices.
    private final Rectangle clipRect;
    private final Circle clipCircle;

    // ==================== Constructor ====================

    /**
     * Creates a skin for the given control.
     *
     * @param control the skinnable control
     */
    public RXAvatarSkin(RXAvatar control) {
        super(control);

        imageView = new ImageView();
        imageView.setSmooth(true);
        imageView.setPreserveRatio(false);

        // The Group wraps the clipped ImageView so that effects (e.g. DropShadow)
        // applied on the Group follows the clipped shape, not the full rectangle.
        imageWrapper = new Group(imageView);
        imageWrapper.getStyleClass().add("image-wrapper");

        clipRect = new Rectangle();
        clipCircle = new Circle();

        textLabel = new Label();
        disposer.registerBinding(textLabel.textProperty(), control.textProperty());
        textWrapper = new StackPane(textLabel);
        textWrapper.getStyleClass().add("text-wrapper");

        defaultIcon = new Region();
        defaultIcon.getStyleClass().add("default-icon");
        RXSizing.lockToPrefSize(defaultIcon);
        defaultIconWrapper = new StackPane(defaultIcon);
        defaultIconWrapper.getStyleClass().add("default-icon-wrapper");

        // A circle is a rectangle whose corner arcs span its side; one node fits both
        // shapes. No fill, and the stroke drawn inside, so it never covers the content
        // or grows the avatar; the stroke color and width come from CSS.
        ring = new Rectangle();
        ring.getStyleClass().add("ring");
        ring.setFill(null);
        ring.setStrokeType(StrokeType.INSIDE);
        ring.setManaged(false);
        ring.setMouseTransparent(true);

        getChildren().addAll(defaultIconWrapper, textWrapper, imageWrapper, ring);

        disposer.registerListener(control.imageProperty(), this::onImageChanged);
        disposer.registerListener(control.displayStateProperty(), this::onDisplayStateChanged);
        disposer.registerListener(control.shapeTypeProperty(), control::requestLayout);
        disposer.registerListener(control.arcWidthProperty(), control::requestLayout);
        disposer.registerListener(control.arcHeightProperty(), control::requestLayout);
        disposer.registerDisposeTask(() -> {
            imageView.setImage(null);
            imageView.setClip(null);
            imageView.setViewport(null);
            textWrapper.setClip(null);
            defaultIconWrapper.setClip(null);
            // A replacement skin is constructed before this one is disposed and has
            // already added its nodes: remove only our own.
            getChildren().removeAll(defaultIconWrapper, textWrapper, imageWrapper, ring);
        });

        imageView.setImage(control.getImage());
        updateVisibility();
    }

    // ==================== State Changes ====================

    private void onImageChanged() {
        imageView.setImage(getSkinnable().getImage());
        getSkinnable().requestLayout();
    }

    private void onDisplayStateChanged() {
        updateVisibility();
        getSkinnable().requestLayout();
    }

    private void updateVisibility() {
        DisplayState state = getSkinnable().getDisplayState();
        boolean showImage = state == DisplayState.IMAGE;
        boolean showText = state == DisplayState.TEXT;
        boolean showIcon = state == DisplayState.EMPTY;

        imageWrapper.setVisible(showImage);
        imageWrapper.setManaged(showImage);
        textWrapper.setVisible(showText);
        textWrapper.setManaged(showText);
        defaultIconWrapper.setVisible(showIcon);
        defaultIconWrapper.setManaged(showIcon);

        // Clear clip from hidden nodes
        if (!showImage) {
            imageView.setClip(null);
        }
        if (!showText) {
            textWrapper.setClip(null);
        }
        if (!showIcon) {
            defaultIconWrapper.setClip(null);
        }
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        double size = Math.min(w, h);
        // Snapped like layoutInArea: crisp edges, at most a device pixel off center.
        double cx = snapPositionX(x + (w - size) / 2);
        double cy = snapPositionY(y + (h - size) / 2);

        ShapeType type = shapeTypeOrDefault();
        double arcW = RXMath.sanitizeNonNegative(getSkinnable().getArcWidth());
        double arcH = RXMath.sanitizeNonNegative(getSkinnable().getArcHeight());

        ring.setX(cx);
        ring.setY(cy);
        ring.setWidth(size);
        ring.setHeight(size);
        ring.setArcWidth(type == ShapeType.CIRCULAR ? size : arcW);
        ring.setArcHeight(type == ShapeType.CIRCULAR ? size : arcH);

        if (imageWrapper.isVisible()) {
            layoutImage(cx, cy, size);
            applyClip(imageView, size, type, arcW, arcH);
        } else if (textWrapper.isVisible()) {
            textWrapper.resizeRelocate(cx, cy, size, size);
            applyClip(textWrapper, size, type, arcW, arcH);
        } else if (defaultIconWrapper.isVisible()) {
            defaultIconWrapper.resizeRelocate(cx, cy, size, size);
            applyClip(defaultIconWrapper, size, type, arcW, arcH);
        }
    }

    private ShapeType shapeTypeOrDefault() {
        ShapeType type = getSkinnable().getShapeType();
        return type == null ? RXAvatar.DEFAULT_SHAPE_TYPE : type;
    }

    private void applyClip(Node node, double size, ShapeType type,
                           double arcW, double arcH) {
        if (type == ShapeType.CIRCULAR) {
            double r = size / 2;
            clipCircle.setCenterX(r);
            clipCircle.setCenterY(r);
            clipCircle.setRadius(r);
            node.setClip(clipCircle);
        } else {
            clipRect.setWidth(size);
            clipRect.setHeight(size);
            clipRect.setArcWidth(arcW);
            clipRect.setArcHeight(arcH);
            node.setClip(clipRect);
        }
    }

    private void layoutImage(double x, double y, double size) {
        Image img = getSkinnable().getImage();
        double imgW = img.getWidth();
        double imgH = img.getHeight();

        if (size <= 0 || imgW <= 0 || imgH <= 0) {
            imageView.setViewport(null);
            imageView.setFitWidth(0);
            imageView.setFitHeight(0);
            imageWrapper.relocate(x, y);
            return;
        }

        // Cover-fit: scale image to fill size*size, crop overflow via viewport
        double scale = Math.max(size / imgW, size / imgH);
        double viewportW = size / scale;
        double viewportH = size / scale;
        double viewportX = (imgW - viewportW) / 2;
        double viewportY = (imgH - viewportH) / 2;
        imageView.setViewport(new Rectangle2D(viewportX, viewportY, viewportW, viewportH));

        imageView.setFitWidth(size);
        imageView.setFitHeight(size);

        imageWrapper.relocate(x, y);
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return leftInset + DEFAULT_PREF_SIZE + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return topInset + DEFAULT_PREF_SIZE + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return leftInset + rightInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMinHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return topInset + bottomInset;
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxWidth(double height, double topInset, double rightInset,
                                     double bottomInset, double leftInset) {
        return getSkinnable().prefWidth(height);
    }

    /** {@inheritDoc} */
    @Override
    protected double computeMaxHeight(double width, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return getSkinnable().prefHeight(width);
    }

}
