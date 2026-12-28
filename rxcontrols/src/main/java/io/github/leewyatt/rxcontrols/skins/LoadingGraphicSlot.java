package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;

import java.util.function.Supplier;

/**
 * Holds what a row of a tree view shows while it loads: a node of the
 * {@link RXTreeView#loadingGraphicFactoryProperty() loadingGraphicFactory}, or the default
 * indicator. The node keeps its preferred size wherever the slot is put.
 */
final class LoadingGraphicSlot extends StackPane {

    LoadingGraphicSlot(RXTreeView<?> view) {
        getStyleClass().add("loading-graphic-slot");
        setMouseTransparent(true);
        RXSizing.lockToPrefSize(this);
        Supplier<Node> factory = view.getLoadingGraphicFactory();
        Node graphic = factory == null ? null : factory.get();
        getChildren().add(graphic == null ? createDefaultIndicator() : graphic);
    }

    private static Node createDefaultIndicator() {
        RXCircularProgressIndicator loadingIndicator = new RXCircularProgressIndicator();
        loadingIndicator.getStyleClass().add("loading-indicator");
        return RXSizing.lockToPrefSize(loadingIndicator);
    }
}
