package io.github.leewyatt.rxcontrols.skins;

import io.github.leewyatt.rxcontrols.RXTableColumn;
import javafx.beans.InvalidationListener;
import javafx.collections.ListChangeListener;
import javafx.scene.control.Label;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * The cell of one column in the summary row: the text of the column's summary factory.
 * It carries the column's style classes, so a column's style class styles it as it does
 * the column's cells.
 */
final class SummaryCell extends Label {

    private final RXTableColumn<?, ?> column;
    private final List<String> mirroredStyleClasses = new ArrayList<>();
    private final ListChangeListener<String> styleClassListener = change -> mirrorStyleClasses();
    private final InvalidationListener factoryListener;
    private boolean dirty = true;

    SummaryCell(RXTableColumn<?, ?> column, Runnable factoryChanged) {
        this.column = column;
        getStyleClass().add("summary-cell");
        setManaged(false);
        factoryListener = observable -> {
            dirty = true;
            factoryChanged.run();
        };
        column.getStyleClass().addListener(styleClassListener);
        column.summaryFactoryProperty().addListener(factoryListener);
        mirrorStyleClasses();
    }

    RXTableColumn<?, ?> column() {
        return column;
    }

    void markDirty() {
        dirty = true;
    }

    // Computes the text if the items or the factory changed since the last time.
    @SuppressWarnings({"unchecked", "rawtypes"})
    void updateText(List<?> items) {
        if (!dirty) {
            return;
        }
        dirty = false;
        Function factory = column.getSummaryFactory();
        setText(factory == null ? null : (String) factory.apply(items));
    }

    private void mirrorStyleClasses() {
        for (String name : mirroredStyleClasses) {
            int at = getStyleClass().lastIndexOf(name);
            if (at >= 0) {
                getStyleClass().remove(at);
            }
        }
        mirroredStyleClasses.clear();
        mirroredStyleClasses.addAll(column.getStyleClass());
        getStyleClass().addAll(mirroredStyleClasses);
    }

    // Lets go of the column, which outlives this cell.
    void release() {
        column.getStyleClass().removeListener(styleClassListener);
        column.summaryFactoryProperty().removeListener(factoryListener);
    }
}
