package io.github.leewyatt.rxcontrols.skins;

import javafx.scene.layout.VBox;

/**
 * Blocks of a BBCode document from top to bottom.
 */
final class BlockBox extends VBox {

    // Text can wrap, but not between every two letters
    private static final double MIN_CONTENT_WIDTH = 64;

    /**
     * Creates an empty box.
     *
     * @param styleClass what the blocks are together
     * @param spacing    the space between them
     */
    BlockBox(String styleClass, double spacing) {
        super(spacing);
        getStyleClass().add(styleClass);
    }

    @Override
    protected double computeMinWidth(double height) {
        return Math.min(computePrefWidth(-1), snappedLeftInset() + MIN_CONTENT_WIDTH + snappedRightInset());
    }
}
