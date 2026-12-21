package io.github.leewyatt.rxcontrols.skins;

import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

/**
 * Baselines for skins whose text does not start at the top of the control but is aligned in
 * an area taller than itself. Each answer is where the text sits once the control is laid
 * out at its preferred height. It is worked out from sizes, not read from the last layout:
 * a baseline-aligned parent asks before it has laid the control out.
 */
final class Baselines {

    private Baselines() {
    }

    /**
     * Returns where a child's baseline sits in a row laid out at the given height, placed as
     * the row places it (without margins). A row that is not itself baseline aligned reports
     * no baseline of its own.
     *
     * @param row the row
     * @param child a managed child of the row
     * @param rowHeight the height the row is laid out at
     * @return the child's baseline, from the top of the row
     */
    static double inRow(HBox row, Region child, double rowHeight) {
        double top = row.snappedTopInset();
        double contentHeight = rowHeight - top - row.snappedBottomInset();
        double childHeight = row.snapSizeY(row.isFillHeight()
                ? boundedSize(child.minHeight(-1), contentHeight, child.maxHeight(-1))
                : boundedSize(child.minHeight(-1), child.prefHeight(-1), child.maxHeight(-1)));
        // HBox treats a null alignment as TOP_LEFT.
        VPos vpos = row.getAlignment() == null ? VPos.TOP : row.getAlignment().getVpos();
        return row.snapPositionY(top + shift(vpos, contentHeight - childHeight)) + child.getBaselineOffset();
    }

    /**
     * Returns how far {@code LabeledSkinBase.layoutLabelInArea} moves a label down from the
     * top of an area that has the given height to spare. {@code LabeledSkinBase} reports the
     * baseline of a label at the top of the area, so a skin that lays its label out in a
     * taller area adds this.
     *
     * @param alignment the alignment the label is laid out with; {@code null} centers it
     * @param spareHeight the area's height less the label's
     * @return the distance the label moves down
     */
    static double labelShift(Pos alignment, double spareHeight) {
        return shift(alignment == null ? VPos.CENTER : alignment.getVpos(), spareHeight);
    }

    // Top stays, bottom takes all the spare height, anything else (center, baseline) half.
    private static double shift(VPos vpos, double spareHeight) {
        if (vpos == VPos.TOP) {
            return 0.0;
        }
        if (vpos == VPos.BOTTOM) {
            return spareHeight;
        }
        return spareHeight / 2.0;
    }

    // Region's rule: the minimum wins over the maximum.
    private static double boundedSize(double min, double value, double max) {
        return Math.min(Math.max(value, min), Math.max(min, max));
    }
}
