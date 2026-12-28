package io.github.leewyatt.rxcontrols.samples.sampler;

import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.Region;

import java.util.List;
import java.util.Locale;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.msg;

/**
 * A trait of a component that matters when choosing one, shown as a colored pill next to
 * the page title. Traits that nearly every component has, such as keyboard support or
 * styling with CSS, get no badge.
 */
enum SamplerBadge {

    /** Creates cells only for the items in view. */
    VIRTUALIZED("badge.virtualized", "virtualized"),
    /** Changes its columns or arrangement with its own width. */
    RESPONSIVE("badge.responsive", "responsive"),
    /** Accepts data that arrives later and shows that it is loading. */
    ASYNC_LOADING("badge.asyncLoading", "async-loading"),
    /** Lets the user move items by dragging them. */
    DRAG_REORDER("badge.dragReorder", "drag-reorder"),
    /** Has a property for the {@code PageAnimation} that plays when its content is switched. */
    TRANSITIONS("badge.transitions", "transitions"),
    /** Looks the way Material Design describes the control. */
    MATERIAL("badge.material", "material"),
    /** Shows only below an RXOverlayPane: a requirement, not a feature. */
    OVERLAY_PANE("badge.overlayPane", "overlay-pane");

    private final String key;
    private final String styleClass;

    SamplerBadge(String key, String styleClass) {
        this.key = key;
        this.styleClass = styleClass;
    }

    String title() {
        return msg(key);
    }

    String englishTitle() {
        return Messages.in(Locale.US, key);
    }

    /** The title in every language of the sampler, for the search. */
    List<String> titles() {
        return Messages.translations(key);
    }

    Label createLabel() {
        Label label = new Label(title());
        label.getStyleClass().addAll("page-badge", styleClass);
        label.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        label.setTooltip(new Tooltip(msg(key + ".hint")));
        return label;
    }
}
