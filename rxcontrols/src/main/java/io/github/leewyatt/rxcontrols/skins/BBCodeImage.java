package io.github.leewyatt.rxcontrols.skins;

import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.collections.FXCollections;
import javafx.css.PseudoClass;
import javafx.scene.AccessibleAction;
import javafx.scene.AccessibleAttribute;
import javafx.scene.AccessibleRole;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Region;

/**
 * An image in the text of a BBCode document. Never wider than the text. While the image is loading
 * and its size is not known, a small box is shown, and its description if it cannot be loaded.
 */
final class BBCodeImage extends Region {

    private static final PseudoClass LOADING = PseudoClass.getPseudoClass("loading");
    private static final PseudoClass FAILED = PseudoClass.getPseudoClass("failed");
    private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");

    // Up to this many times as high as the font, an image is a smiley and goes in the middle of the line
    private static final double SMILEY_HEIGHT = 2;
    private static final double MIDDLE_OF_LINE = 0.35;
    private static final double LOADING_SIZE = 1.5;

    private final Image image;
    private final String description;
    private final double requestedWidth;
    private final double requestedHeight;
    private final double maxWidth;
    private final double maxHeight;

    private final ImageView view = new ImageView();
    private Label label;
    // The image can belong to the application and live longer than this
    private final InvalidationListener imageListener = observable -> update();
    private final WeakInvalidationListener weakImageListener = new WeakInvalidationListener(imageListener);

    private Runnable action;

    private double availableWidth = Double.MAX_VALUE;
    private double fontSize = 12;

    /**
     * Creates an image.
     *
     * @param image       the image, or {@code null} if there is none
     * @param description what to show instead
     * @param width       the width the text asks for, or 0
     * @param height      the height the text asks for, or 0
     * @param maxWidth    the largest width, 0 or less for no limit
     * @param maxHeight   the largest height, 0 or less for no limit
     */
    BBCodeImage(Image image, String description, double width, double height, double maxWidth, double maxHeight) {
        this.image = image;
        this.description = description;
        requestedWidth = width;
        requestedHeight = height;
        this.maxWidth = maxWidth > 0 ? maxWidth : Double.MAX_VALUE;
        this.maxHeight = maxHeight > 0 ? maxHeight : Double.MAX_VALUE;
        getStyleClass().add("image");
        setAccessibleRole(AccessibleRole.IMAGE_VIEW);
        setAccessibleText(description);
        setMinSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        view.setManaged(false);
        getChildren().add(view);
        if (image != null) {
            image.widthProperty().addListener(weakImageListener);
            image.errorProperty().addListener(weakImageListener);
        }
        update();
    }

    private boolean isLoaded() {
        return image != null && !image.isError() && image.getWidth() > 0 && image.getHeight() > 0;
    }

    private boolean isFailed() {
        return image == null || image.isError();
    }

    private void update() {
        view.setImage(isLoaded() ? image : null);
        pseudoClassStateChanged(LOADING, !isLoaded() && !isFailed());
        pseudoClassStateChanged(FAILED, isFailed());
        if (isFailed() && label == null) {
            label = new Label(description);
            getChildren().add(label);
        }
        requestLayout();
    }

    String description() {
        return description;
    }

    /** Sets what assistive technologies do to activate the link around this. */
    void setAction(Runnable action) {
        this.action = action;
    }

    @Override
    public Object queryAccessibleAttribute(AccessibleAttribute attribute, Object... parameters) {
        // The label would tell the description again, also while the image is concealed
        return attribute == AccessibleAttribute.CHILDREN ? FXCollections.emptyObservableList()
                : super.queryAccessibleAttribute(attribute, parameters);
    }

    @Override
    public void executeAccessibleAction(AccessibleAction accessibleAction, Object... parameters) {
        if (accessibleAction == AccessibleAction.FIRE && action != null) {
            action.run();
        } else {
            super.executeAccessibleAction(accessibleAction, parameters);
        }
    }

    void setAvailableWidth(double width) {
        if (width != availableWidth) {
            double before = scale(availableWidth);
            availableWidth = width;
            if (label != null || before != scale(width)) {
                requestLayout();
            }
        }
    }

    void setFontSize(double size) {
        if (size != fontSize) {
            fontSize = size;
            requestLayout();
        }
    }

    void setSelected(boolean selected) {
        pseudoClassStateChanged(SELECTED, selected);
    }

    private double labelWidth() {
        return snappedLeftInset() + label.prefWidth(-1) + snappedRightInset();
    }

    private double width() {
        if (requestedWidth > 0) {
            return requestedWidth;
        }
        if (!isLoaded()) {
            return requestedHeight > 0 ? requestedHeight : fontSize * LOADING_SIZE;
        }
        return requestedHeight > 0 ? image.getWidth() * requestedHeight / image.getHeight() : image.getWidth();
    }

    private double height() {
        if (requestedHeight > 0) {
            return requestedHeight;
        }
        if (!isLoaded()) {
            return requestedWidth > 0 ? requestedWidth : fontSize * LOADING_SIZE;
        }
        return requestedWidth > 0 ? image.getHeight() * requestedWidth / image.getWidth() : image.getHeight();
    }

    private double scale(double available) {
        double scale = Math.min(maxWidth, Math.max(1, available)) / width();
        return Math.min(1, Math.min(scale, maxHeight / height()));
    }

    @Override
    protected double computePrefWidth(double height) {
        return label != null ? Math.min(labelWidth(), Math.max(1, availableWidth)) : width() * scale(availableWidth);
    }

    @Override
    protected double computePrefHeight(double width) {
        return label != null ? snappedTopInset() + label.prefHeight(-1) + snappedBottomInset()
                : height() * scale(availableWidth);
    }

    @Override
    public double getBaselineOffset() {
        if (label != null) {
            return snappedTopInset() + label.getBaselineOffset();
        }
        // Not BASELINE_OFFSET_SAME_AS_HEIGHT: a text flow would use the height from before the layout
        double height = prefHeight(-1);
        return height > fontSize * SMILEY_HEIGHT ? height : height / 2 + fontSize * MIDDLE_OF_LINE;
    }

    @Override
    protected void layoutChildren() {
        view.setFitWidth(getWidth());
        view.setFitHeight(getHeight());
        if (label != null) {
            label.resizeRelocate(snappedLeftInset(), snappedTopInset(),
                    getWidth() - snappedLeftInset() - snappedRightInset(),
                    getHeight() - snappedTopInset() - snappedBottomInset());
        }
    }
}
