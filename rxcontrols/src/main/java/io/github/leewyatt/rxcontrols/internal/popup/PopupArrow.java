package io.github.leewyatt.rxcontrols.internal.popup;

import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.css.PseudoClass;
import javafx.geometry.Side;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;

/**
 * The arrow of a popup card: a shape-backed region that is an unmanaged child
 * of the card, outside the card's layout bounds, pointing at what the card
 * belongs to. Shared by the popup window's card and the in-scene morphing card,
 * so both draw the same arrow from the same rules ({@code .rx-popup-card > .arrow}
 * and the hosts' {@code .morph-card > .arrow}).
 *
 * <p>The arrow is styled pointing up, as on the card's top edge: its width is
 * the base along the edge and its height the depth. CSS rotates it about its
 * center for the other edges, so the placement here moves the rotated box, not
 * the styled one, onto the edge. The base sits on the inner side of the card's
 * padding (the card's edge band), so the arrow's fill covers that stretch of the
 * outline and its stroke joins it.
 */
final class PopupArrow {

    private static final PseudoClass ARROW_TOP = PseudoClass.getPseudoClass("arrow-top");
    private static final PseudoClass ARROW_BOTTOM = PseudoClass.getPseudoClass("arrow-bottom");
    private static final PseudoClass ARROW_LEFT = PseudoClass.getPseudoClass("arrow-left");
    private static final PseudoClass ARROW_RIGHT = PseudoClass.getPseudoClass("arrow-right");

    private PopupArrow() {
    }

    /**
     * Creates an arrow node, sized by its CSS pref size and not yet in a card.
     *
     * @return the new arrow
     */
    static Region create() {
        Region arrow = RXSizing.lockToPrefSize(new Region());
        arrow.getStyleClass().add("arrow");
        arrow.setManaged(false);
        return arrow;
    }

    /**
     * Sets the card's {@code :arrow-*} pseudo-class for the given edge.
     *
     * @param card the card
     * @param edge the edge the arrow is on, or {@code null} for none
     */
    static void aim(Region card, Side edge) {
        card.pseudoClassStateChanged(ARROW_TOP, edge == Side.TOP);
        card.pseudoClassStateChanged(ARROW_BOTTOM, edge == Side.BOTTOM);
        card.pseudoClassStateChanged(ARROW_LEFT, edge == Side.LEFT);
        card.pseudoClassStateChanged(ARROW_RIGHT, edge == Side.RIGHT);
    }

    /**
     * Returns how far the arrow stands out of the card on the given edge.
     *
     * @param card  the card
     * @param arrow the arrow
     * @param edge  the edge
     * @return the depth beyond the card's layout bounds, never negative
     */
    static double depth(Region card, Region arrow, Side edge) {
        return Math.max(0.0, card.snapSizeY(arrow.prefHeight(-1)) - edgeBand(card, edge));
    }

    /**
     * Sizes the arrow and moves it onto the card's edge, centered on the
     * stretch of the anchor along that edge and clear of the card's corners.
     *
     * @param card         the card
     * @param arrow        the arrow
     * @param edge         the edge the arrow is on
     * @param anchorStart  where the anchor starts along the edge, measured from the card's start
     * @param anchorExtent the anchor's extent along the edge; zero to point at a single spot
     */
    static void layout(Region card, Region arrow, Side edge, double anchorStart, double anchorExtent) {
        double base = card.snapSizeX(arrow.prefWidth(-1));
        double depth = card.snapSizeY(arrow.prefHeight(-1));
        arrow.resize(base, depth);
        boolean across = edge == Side.TOP || edge == Side.BOTTOM;
        double length = across ? card.getWidth() : card.getHeight();
        double center = RXPopupGeometry.arrowCenter(anchorStart, anchorExtent, 0.0, length,
                cornerRadius(card, edge) + base / 2.0);
        center = across ? card.snapPositionX(center) : card.snapPositionY(center);
        double band = edgeBand(card, edge);
        switch (edge) {
            case TOP:
                arrow.relocate(center - base / 2.0, band - depth);
                break;
            case BOTTOM:
                arrow.relocate(center - base / 2.0, card.getHeight() - band);
                break;
            case LEFT:
                arrow.relocate(band - (depth + base) / 2.0, center - depth / 2.0);
                break;
            case RIGHT:
            default:
                arrow.relocate(card.getWidth() - band + (depth - base) / 2.0, center - depth / 2.0);
                break;
        }
    }

    // The card's padding on that edge, rounded up to whole device pixels: the
    // outline is drawn unsnapped, so at a fractional scale it partly covers one
    // more row of pixels, which the arrow's fill has to cover too.
    private static double edgeBand(Region card, Side edge) {
        switch (edge) {
            case TOP:
                return card.snapSizeY(card.getInsets().getTop());
            case BOTTOM:
                return card.snapSizeY(card.getInsets().getBottom());
            case LEFT:
                return card.snapSizeX(card.getInsets().getLeft());
            case RIGHT:
            default:
                return card.snapSizeX(card.getInsets().getRight());
        }
    }

    // The larger corner radius at the two ends of the edge, over every
    // background layer. Percentage radii make an elliptical card with no
    // straight stretch for the arrow, so they are read as pixels.
    private static double cornerRadius(Region card, Side edge) {
        Background background = card.getBackground();
        double radius = 0.0;
        if (background == null) {
            return radius;
        }
        for (BackgroundFill fill : background.getFills()) {
            CornerRadii r = fill.getRadii();
            switch (edge) {
                case TOP:
                    radius = Math.max(radius,
                            Math.max(r.getTopLeftHorizontalRadius(), r.getTopRightHorizontalRadius()));
                    break;
                case BOTTOM:
                    radius = Math.max(radius,
                            Math.max(r.getBottomLeftHorizontalRadius(), r.getBottomRightHorizontalRadius()));
                    break;
                case LEFT:
                    radius = Math.max(radius,
                            Math.max(r.getTopLeftVerticalRadius(), r.getBottomLeftVerticalRadius()));
                    break;
                case RIGHT:
                default:
                    radius = Math.max(radius,
                            Math.max(r.getTopRightVerticalRadius(), r.getBottomRightVerticalRadius()));
                    break;
            }
        }
        return radius;
    }
}
