package io.github.leewyatt.rxcontrols.internal.chart;

import io.github.leewyatt.rxcontrols.utils.RXSizing;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

import java.util.List;
import java.util.function.Consumer;

/**
 * The legend of a chart: its entries in centered rows, or in columns at the side of the
 * chart. A click on an entry switches its data element on and off.
 */
public final class ChartLegend extends Pane {

    private static final PseudoClass OFF = PseudoClass.getPseudoClass("off");
    private static final PseudoClass NEUTRAL = PseudoClass.getPseudoClass("neutral");
    private static final PseudoClass SWITCHABLE = PseudoClass.getPseudoClass("switchable");
    private static final CornerRadii SYMBOL_RADII = new CornerRadii(3.0);
    private static final double HGAP = 18.0;
    private static final double VGAP = 6.0;

    private final Consumer<Object> emphasis;
    private boolean vertical;
    private boolean toggleEnabled = true;

    /**
     * Creates an empty legend.
     *
     * @param emphasis is told the data element whose entry the pointer is on, or {@code null}
     */
    public ChartLegend(Consumer<Object> emphasis) {
        this.emphasis = emphasis;
        getStyleClass().add("legend");
    }

    /**
     * Shows the given entries.
     *
     * @param entries the entries
     */
    public void setEntries(List<LegendEntry> entries) {
        while (getChildren().size() > entries.size()) {
            getChildren().remove(getChildren().size() - 1);
        }
        boolean grown = getChildren().size() < entries.size();
        while (getChildren().size() < entries.size()) {
            getChildren().add(new Entry());
        }
        for (int i = 0; i < entries.size(); i++) {
            ((Entry) getChildren().get(i)).show(entries.get(i));
        }
        if (grown) {
            // The chart measures the legend in the same layout pass, before the next CSS pass.
            applyCss();
        }
    }

    /**
     * Sets whether the entries stand in columns.
     *
     * @param vertical whether they do
     */
    public void setVertical(boolean vertical) {
        this.vertical = vertical;
        requestLayout();
    }

    /**
     * Sets whether a click switches the data element of an entry.
     *
     * @param enabled whether it does
     */
    public void setToggleEnabled(boolean enabled) {
        toggleEnabled = enabled;
        getChildren().forEach(node -> ((Entry) node).updateSwitchable());
    }

    // ==================== Layout ====================

    /** {@inheritDoc} */
    @Override
    protected double computePrefWidth(double height) {
        double width = 0.0;
        if (vertical) {
            width = placeColumns(height < 0.0 ? Double.MAX_VALUE : height - snappedTopInset() - snappedBottomInset(),
                    false);
        } else {
            for (Region entry : getManagedChildrenAsRegions()) {
                width += (width > 0.0 ? HGAP : 0.0) + snapSizeX(entry.prefWidth(-1.0));
            }
        }
        return snappedLeftInset() + width + snappedRightInset();
    }

    /** {@inheritDoc} */
    @Override
    protected double computePrefHeight(double width) {
        // The chart gives a legend at its side the height that is there, and asks for the width before.
        double inner = vertical ? 0.0
                : width < 0.0 ? Double.MAX_VALUE : width - snappedLeftInset() - snappedRightInset();
        return snappedTopInset() + placeRows(inner, false) + snappedBottomInset();
    }

    /** {@inheritDoc} */
    @Override
    protected void layoutChildren() {
        if (vertical) {
            placeColumns(getHeight() - snappedTopInset() - snappedBottomInset(), true);
        } else {
            placeRows(getWidth() - snappedLeftInset() - snappedRightInset(), true);
        }
    }

    /** Returns the width of the columns. */
    private double placeColumns(double height, boolean move) {
        List<Region> entries = getManagedChildrenAsRegions();
        double x = 0.0;
        int from = 0;
        while (from < entries.size()) {
            int to = from;
            double y = 0.0;
            double width = 0.0;
            while (to < entries.size()) {
                Region entry = entries.get(to);
                double entryHeight = snapSizeY(entry.prefHeight(-1.0));
                if (to > from && y + entryHeight > height + 0.5) {
                    break;
                }
                double entryWidth = snapSizeX(entry.prefWidth(-1.0));
                if (move) {
                    entry.resizeRelocate(snappedLeftInset() + x, snappedTopInset() + y, entryWidth, entryHeight);
                }
                width = Math.max(width, entryWidth);
                y += entryHeight + VGAP;
                to++;
            }
            x += width + (to < entries.size() ? HGAP : 0.0);
            from = to;
        }
        return x;
    }

    /** Returns the height of the rows. */
    private double placeRows(double width, boolean move) {
        List<Region> entries = getManagedChildrenAsRegions();
        double y = 0.0;
        int from = 0;
        while (from < entries.size()) {
            int to = from;
            double rowWidth = 0.0;
            double rowHeight = 0.0;
            while (to < entries.size()) {
                double entryWidth = snapSizeX(entries.get(to).prefWidth(-1.0));
                double next = rowWidth + (to > from ? HGAP : 0.0) + entryWidth;
                // The half pixel keeps a row that was measured on its own from wrapping in its own width.
                if (to > from && next > width + 0.5) {
                    break;
                }
                rowWidth = next;
                rowHeight = Math.max(rowHeight, snapSizeY(entries.get(to).prefHeight(-1.0)));
                to++;
            }
            if (move) {
                double x = snappedLeftInset() + snapPositionX(Math.max(0.0, (width - rowWidth) / 2.0));
                for (int i = from; i < to; i++) {
                    double entryWidth = Math.min(width, snapSizeX(entries.get(i).prefWidth(-1.0)));
                    entries.get(i).resizeRelocate(x, snappedTopInset() + y, entryWidth, rowHeight);
                    x += entryWidth + HGAP;
                }
            }
            y += rowHeight + (to < entries.size() ? VGAP : 0.0);
            from = to;
        }
        return y;
    }

    private List<Region> getManagedChildrenAsRegions() {
        return getChildren().stream().map(Region.class::cast).toList();
    }

    private final class Entry extends Label {

        private final Region symbol = RXSizing.lockToPrefSize(new Region());
        private LegendEntry entry;
        private Color color;

        private Entry() {
            getStyleClass().add("item");
            symbol.getStyleClass().add("symbol");
            setGraphic(symbol);
            addEventHandler(MouseEvent.MOUSE_ENTERED, event -> emphasis.accept(entry.key()));
            addEventHandler(MouseEvent.MOUSE_EXITED, event -> emphasis.accept(null));
            addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
                if (isSwitchable() && event.getButton() == MouseButton.PRIMARY && !entry.visible().isBound()) {
                    entry.visible().set(!entry.visible().get());
                }
            });
        }

        private void show(LegendEntry entry) {
            this.entry = entry;
            setText(entry.name());
            // Only for this state the stylesheet has a color, which would replace one set here.
            pseudoClassStateChanged(NEUTRAL, entry.color() == null);
            if (entry.color() != null && !entry.color().equals(color)) {
                symbol.setBackground(new Background(new BackgroundFill(entry.color(), SYMBOL_RADII, Insets.EMPTY)));
            }
            color = entry.color();
            pseudoClassStateChanged(OFF, entry.visible() != null && !entry.visible().get());
            updateSwitchable();
        }

        private boolean isSwitchable() {
            return toggleEnabled && entry.visible() != null;
        }

        private void updateSwitchable() {
            pseudoClassStateChanged(SWITCHABLE, isSwitchable());
        }
    }
}
