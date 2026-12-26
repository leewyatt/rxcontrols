package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.internal.Resources;
import io.github.leewyatt.rxcontrols.skins.RXZoomNavigatorSkin;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Orientation;
import javafx.scene.control.Control;
import javafx.scene.control.Skin;

/**
 * An optional overview of an {@link RXZoomPane}. Drag the frame to move
 * the viewport, or click outside it on the map to jump to a new center.
 * The map can live beside the pane or over it in a StackPane. Keep it
 * outside the pane's content.
 *
 * <p>By default the map shows a thumbnail captured once per content node.
 * For content that keeps changing, choose {@link PreviewMode#OUTLINE},
 * which tracks the visible area without rendering the content again. In
 * both modes the frame and the dimmed surroundings appear while part of
 * the content is out of view.
 *
 * <p>By default the map takes the proportions of the content, up to 180 by
 * 120 units without the padding around it. To resize it, set the preferred
 * width or height and the other side follows. In a narrower parent the
 * height follows the width as well, unless the preferred height is set.
 * Setting both fixes the size and centers the map within it.
 */
public class RXZoomNavigator extends Control {

    private static final String DEFAULT_STYLE_CLASS = "rx-zoom-navigator";

    /** The background drawn underneath the live viewport frame. */
    public enum PreviewMode {
        /** Show the content outline only, suitable for changing content. */
        OUTLINE,
        /** Capture the whole content once, then reuse that picture. */
        SNAPSHOT
    }

    // ==================== Constructors ====================

    /** Creates an unconnected navigator. */
    public RXZoomNavigator() {
        this(null);
    }

    /**
     * Creates a navigator for a zoom pane.
     * @param pane the pane to navigate, or null
     */
    public RXZoomNavigator(RXZoomPane pane) {
        getStyleClass().add(DEFAULT_STYLE_CLASS);
        setFocusTraversable(false);
        setPickOnBounds(false);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        setZoomPane(pane);
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    public Orientation getContentBias() {
        return Orientation.HORIZONTAL;
    }

    // ==================== Zoom pane ====================

    private final ObjectProperty<RXZoomPane> zoomPane = new SimpleObjectProperty<>(this, "zoomPane");

    /**
     * The source of the displayed view. The map is hidden while there is
     * no pane or its view is unavailable.
     * @return the zoom pane property
     */
    public final ObjectProperty<RXZoomPane> zoomPaneProperty() {
        return zoomPane;
    }

    /**
     * Returns the pane being navigated.
     * @return the pane, or null
     */
    public final RXZoomPane getZoomPane() {
        return zoomPane.get();
    }

    /**
     * Connects to a pane or disconnects the navigator.
     * @param value the pane, or null
     */
    public final void setZoomPane(RXZoomPane value) {
        zoomPane.set(value);
    }

    // ==================== Preview ====================

    private final ObjectProperty<PreviewMode> previewMode =
            new SimpleObjectProperty<>(this, "previewMode", PreviewMode.SNAPSHOT);

    /**
     * The preview mode, initially {@link PreviewMode#SNAPSHOT}. Null also
     * selects the snapshot. Snapshot mode captures once when a pane and its
     * content become available, and again after replacing either or entering
     * the mode again. A new skin starts with a fresh cache.
     *
     * <p>Panning, zooming, resizing and changes within the same content
     * node do not recapture the picture. If its bounds change, the map
     * falls back to an outline until {@link #refreshPreview()} is called.
     * @return the preview mode property
     */
    public final ObjectProperty<PreviewMode> previewModeProperty() {
        return previewMode;
    }

    /**
     * Returns the configured preview mode.
     * @return the mode, possibly null
     */
    public final PreviewMode getPreviewMode() {
        return previewMode.get();
    }

    /**
     * Selects the preview mode.
     * @param value the mode, or null for the default
     */
    public final void setPreviewMode(PreviewMode value) {
        previewMode.set(value);
    }

    /**
     * Requests a fresh thumbnail in snapshot mode, for example after an
     * image finishes loading. The capture runs on a subsequent frame once
     * dimensions are available. This has no effect in outline mode.
     */
    public final void refreshPreview() {
        if (getSkin() instanceof RXZoomNavigatorSkin skin) {
            skin.refreshPreview();
        }
    }

    /** {@inheritDoc} */
    @Override
    protected Skin<?> createDefaultSkin() {
        return new RXZoomNavigatorSkin(this);
    }

    /** {@inheritDoc} */
    @Override
    public String getUserAgentStylesheet() {
        return Resources.USER_AGENT_STYLESHEET;
    }
}
