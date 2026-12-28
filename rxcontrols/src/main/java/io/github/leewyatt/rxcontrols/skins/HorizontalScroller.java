package io.github.leewyatt.rxcontrols.skins;

import javafx.geometry.Orientation;
import javafx.scene.Cursor;
import javafx.scene.control.ScrollBar;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Region;
import javafx.scene.shape.Rectangle;

/**
 * Shows content that can be wider than the place for it, with a scroll bar below it then. It is always
 * as high as the content, and leaves scrolling up and down to what is around it. A {@code ScrollPane}
 * forgets its own scroll bar when it says how high it wants to be.
 */
final class HorizontalScroller extends Region {

    private static final double STEP = 20;
    private static final double SCROLL_BAR_GAP = 4;

    private final Region content;
    private final boolean canWrap;
    private final Rectangle clip = new Rectangle();
    private final ScrollBar scrollBar = new ScrollBar();

    /**
     * Creates a scroller.
     *
     * @param content the content
     * @param canWrap whether the content becomes as narrow as its minimum width before it is
     *                scrolled, and not just as its preferred width
     */
    HorizontalScroller(Region content, boolean canWrap) {
        this.content = content;
        this.canWrap = canWrap;
        getStyleClass().add("scroller");
        content.setClip(clip);
        scrollBar.setUnitIncrement(STEP);
        scrollBar.setFocusTraversable(false);
        scrollBar.setCursor(Cursor.DEFAULT);
        scrollBar.valueProperty().addListener(observable -> {
            // Not the layout position, which would lay out the content again
            content.setTranslateX(-scrollBar.getValue());
            clip.setX(scrollBar.getValue());
        });
        getChildren().addAll(content, scrollBar);
        addEventHandler(ScrollEvent.SCROLL, this::onScroll);
    }

    private void onScroll(ScrollEvent event) {
        if (event.getDeltaX() != 0 && Math.abs(event.getDeltaX()) > Math.abs(event.getDeltaY())
                && scrollBy(-event.getDeltaX())) {
            event.consume();
        }
    }

    /**
     * Scrolls as far as possible.
     *
     * @param distance how far, negative for back to the beginning
     * @return whether there was something to scroll to
     */
    boolean scrollBy(double distance) {
        if (!scrollBar.isVisible()) {
            return false;
        }
        double before = scrollBar.getValue();
        scrollBar.setValue(Math.max(0, Math.min(scrollBar.getMax(), before + distance)));
        return scrollBar.getValue() != before;
    }

    // ==================== Layout ====================

    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    private double contentWidth(double width) {
        double pref = content.prefWidth(-1);
        if (pref <= width) {
            return content.maxWidth(-1) <= pref ? pref : width;
        }
        return canWrap ? Math.max(width, content.minWidth(-1)) : pref;
    }

    private double insetsWidth() {
        return snappedLeftInset() + snappedRightInset();
    }

    @Override
    protected double computeMinWidth(double height) {
        return insetsWidth();
    }

    @Override
    protected double computePrefWidth(double height) {
        return content.prefWidth(-1) + insetsWidth();
    }

    @Override
    protected double computePrefHeight(double width) {
        double available = width < 0 ? Double.MAX_VALUE : Math.max(0, width - insetsWidth());
        double contentWidth = width < 0 ? content.prefWidth(-1) : contentWidth(available);
        return snappedTopInset() + content.prefHeight(contentWidth)
                + (contentWidth > available ? SCROLL_BAR_GAP + scrollBar.prefHeight(-1) : 0) + snappedBottomInset();
    }

    @Override
    protected double computeMinHeight(double width) {
        return computePrefHeight(width);
    }

    @Override
    protected void layoutChildren() {
        double x = snappedLeftInset();
        double y = snappedTopInset();
        double width = Math.max(0, getWidth() - insetsWidth());
        double contentWidth = contentWidth(width);
        double height = content.prefHeight(contentWidth);
        clip.setWidth(width);
        clip.setHeight(height);
        content.resizeRelocate(x, y, contentWidth, height);
        boolean scrolls = contentWidth > width;
        scrollBar.setVisible(scrolls);
        scrollBar.setMax(Math.max(0, contentWidth - width));
        scrollBar.setValue(Math.min(scrollBar.getValue(), scrollBar.getMax()));
        scrollBar.setVisibleAmount(contentWidth <= 0 ? 0 : scrollBar.getMax() * width / contentWidth);
        scrollBar.setBlockIncrement(width);
        double barHeight = scrollBar.prefHeight(-1);
        scrollBar.resizeRelocate(x, y + height + SCROLL_BAR_GAP, width, barHeight);
    }
}
