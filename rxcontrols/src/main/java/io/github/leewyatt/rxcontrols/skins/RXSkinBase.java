package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.scene.control.Control;
import javafx.scene.control.SkinBase;

/**
 * Convenience base for skins that extend {@link SkinBase} directly. Embeds a
 * {@link RXSkinDisposer} and disposes it automatically before delegating to
 * {@code super.dispose()}. Subclasses override {@link #disposeSkin()} for
 * their own cleanup.
 *
 * <p>For skins that must extend a JavaFX subclass (e.g. {@code TextFieldSkin},
 * {@code PaginationSkin}), use {@link RXSkinDisposer} directly via composition
 * — Java's single-inheritance rules out a shared abstract base in that case.
 *
 * @param <C> the control type
 */
public abstract class RXSkinBase<C extends Control> extends SkinBase<C> {

    /**
     * Cleanup bag for resources {@code SkinBase} does not auto-manage
     * (binds, animations, transforms, custom listener objects).
     */
    protected final RXSkinDisposer disposer = new RXSkinDisposer();

    private RXTreeShowingProperty controlTreeShowing;

    /**
     * Constructs the skin for the given control.
     *
     * @param control the control this skin is attached to
     */
    protected RXSkinBase(C control) {
        super(control);
    }

    /**
     * Returns the tree-showing state of this skin's control. The property is
     * created lazily and disposed automatically with this skin.
     *
     * @return read-only tree-showing state of {@link #getSkinnable()}
     */
    protected final ReadOnlyBooleanProperty controlTreeShowingProperty() {
        if (controlTreeShowing == null) {
            controlTreeShowing = new RXTreeShowingProperty(getSkinnable());
            disposer.registerDisposeTask(controlTreeShowing::dispose);
        }
        return controlTreeShowing;
    }

    /**
     * Runs all registered cleanup tasks via {@link RXSkinDisposer#dispose()},
     * then delegates to {@link SkinBase#dispose()}. Calling it again after the
     * skin is disposed has no effect.
     */
    @Override
    public final void dispose() {
        if (getSkinnable() == null) {
            return;
        }
        RXSkinDisposer.disposeInOrder(this::disposeSkin, disposer::dispose, super::dispose);
    }

    /**
     * Releases resources owned directly by the subclass before registered
     * disposer tasks and {@link SkinBase} cleanup run. Called at most once, while
     * {@link #getSkinnable()} is still set. The default implementation does nothing.
     */
    protected void disposeSkin() {
    }
}
