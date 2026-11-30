package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTour;
import io.github.leewyatt.rxcontrols.internal.TourAccess;
import io.github.leewyatt.rxcontrols.internal.popup.MorphCard;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.scene.layout.Region;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.Path;

/**
 * Default skin of {@link RXTour}: a scrim with a cut-out over the target, a
 * shield over the cut-out, and the card.
 */
public class RXTourSkin extends RXSkinBase<RXTour> {

    // ==================== Internal State ====================

    private final Path scrim = new Path();
    private final Region shield = new Region();
    private final MorphCard card = new MorphCard();
    private final InvalidationListener skinListener = observable -> activate();
    private boolean activated;
    private boolean disposed;

    // ==================== Constructors ====================

    /**
     * Creates the skin for the given tour. The skin builds its nodes once it
     * is installed as the tour's skin.
     *
     * @param control the tour
     */
    public RXTourSkin(RXTour control) {
        super(control);
        scrim.getStyleClass().add("scrim");
        scrim.setFillRule(FillRule.EVEN_ODD);
        scrim.setStroke(null);
        scrim.setManaged(false);
        shield.getStyleClass().add("shield");
        shield.setManaged(false);
        card.getStyleClass().add("card");
        // Weak: setSkin drops a skin of the installed class without disposing
        // it, and nothing else may keep such a skin reachable from the tour.
        WeakInvalidationListener weakSkinListener = new WeakInvalidationListener(skinListener);
        control.skinProperty().addListener(weakSkinListener);
        disposer.registerDisposeTask(() -> control.skinProperty().removeListener(weakSkinListener));
    }

    // ==================== Activation ====================

    private void activate() {
        RXTour tour = getSkinnable();
        if (activated || disposed || tour == null || tour.getSkin() != this) {
            return;
        }
        activated = true;
        getChildren().addAll(scrim, shield, card);
        TourAccess.setExitAnimator(tour, (animated, done) -> card.hide(animated, done));
    }

    // ==================== Layout ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
    }

    // ==================== Dispose ====================

    /**
     * {@inheritDoc}
     */
    @Override
    protected void disposeSkin() {
        disposed = true;
        if (activated) {
            TourAccess.setExitAnimator(getSkinnable(), null);
        }
        card.hide(false, null);
        getChildren().removeAll(scrim, shield, card);
    }
}
