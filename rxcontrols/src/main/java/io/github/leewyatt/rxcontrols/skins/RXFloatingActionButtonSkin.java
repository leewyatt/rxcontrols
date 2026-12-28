package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXFloatingActionButton;

/**
 * Skin for {@link RXFloatingActionButton}. It reuses {@link RXButtonSkin}'s
 * bounded ripple and standard button behavior unchanged; the FAB shape and
 * elevation are provided by CSS, the default diameter of each size variant by
 * this skin. It also sets the {@code :focus-shown} pseudo-class, so the focus
 * ring shows for keyboard focus but not after a click.
 */
public class RXFloatingActionButtonSkin extends RXButtonSkin {

    private static final double SMALL_DIAMETER = 40.0;
    private static final double STANDARD_DIAMETER = 56.0;
    private static final double LARGE_DIAMETER = 96.0;

    private final RXSkinDisposer disposer = new RXSkinDisposer();

    /**
     * Creates the FAB skin.
     *
     * @param button the floating action button
     */
    public RXFloatingActionButtonSkin(RXFloatingActionButton button) {
        super(button);
        FocusShownTracker.install(button, disposer);
        disposer.registerListener(button.sizeProperty(), button::requestLayout);
    }

    // ==================== Size ====================

    // The default size comes from the skin, not a stylesheet: a stylesheet would replace a
    // size set in code before the button is first styled.
    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height, double topInset, double rightInset,
                                      double bottomInset, double leftInset) {
        return diameter();
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width, double topInset, double rightInset,
                                       double bottomInset, double leftInset) {
        return diameter();
    }

    // A null size renders as the standard one.
    private double diameter() {
        RXFloatingActionButton.Size size = ((RXFloatingActionButton) getSkinnable()).getSize();
        if (size == RXFloatingActionButton.Size.SMALL) {
            return SMALL_DIAMETER;
        }
        if (size == RXFloatingActionButton.Size.LARGE) {
            return LARGE_DIAMETER;
        }
        return STANDARD_DIAMETER;
    }

    // ==================== Dispose ====================

    /**
     * Stops tracking the focus source before the button skin's own cleanup runs.
     */
    @Override
    public void dispose() {
        if (getSkinnable() == null) {
            return;
        }
        RXSkinDisposer.disposeInOrder(disposer::dispose, super::dispose);
    }
}
