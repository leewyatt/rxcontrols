package io.github.leewyatt.rxcontrols.samples.sampler;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Which components relate to each other, by the keys of their pages. A relation is
 * registered once; the page at its other end gets it the other way round.
 *
 * <p>A component appears only once on a page. The first relation registered for it stays,
 * so the relations that say more come first and the similar ones last.</p>
 */
final class SamplerRelations {

    private static final Map<String, Map<String, SamplerRelation>> RELATIONS = new HashMap<>();

    static {
        requires("RXOverlayPane", "RXDialog", "RXCommandPalette", "RXSnackbarHost", "RXTour",
                "RXNavigationMenu", "RXBursts", "RXValidator");

        contains("RXPagedPane", "RXPagination", "RXStatePane");
        contains("RXStatePane", "RXPlaceholder", "RXCircularProgressIndicator", "RXBackdrop");
        contains("RXDialog", "RXBackdrop");
        contains("RXDrawerPane", "RXBackdrop");
        contains("RXCommandPalette", "RXDialog");
        contains("RXCascader", "RXCascaderView");
        contains("RXChipSet", "RXChip");
        contains("RXChipInput", "RXChip");
        contains("RXAccordion", "RXTitledPane");
        contains("RXSelectBox", "RXListView");
        contains("RXTransferView", "RXListView");
        contains("RXNumberSpinner", "RXNumberFlow");

        worksWith("RXFormPane", "RXValidator", "RXChangeTracker");
        worksWith("RXValidator", "RXChangeTracker");
        worksWith("RXFilterField", "RXListView", "RXTableView", "RXTreeView");

        similar("RXFillButton", "RXFillLabel");
        similar("RXLineButton", "RXLineLabel");
        similar("RXButton", "RXFillButton", "RXLineButton", "RXTransitionButton");
        similar("RXTaskButton", "RXHoldButton", "RXCopyButton");
        similar("RXSwitchButton", "RXCheckBox", "RXToggleButton", "RXReactionButton");
        similar("RXRadioButton", "RXSegmentedControl", "RXSelectBox", "RXTransferView");
        similar("RXSlider", "RXRangeSlider", "RXSeekBar", "RXRating");
        similar("RXMenuButton", "RXSpeedDial", "RXCommandPalette");
        similar("RXChip", "RXChipSet", "RXChipInput");
        similar("RXTextField", "RXMaterialTextField", "RXPasswordField", "RXMaterialPasswordField");
        similar("NumberField", "MaterialNumberField", "RXNumberSpinner");
        similar("RXAutoCompleteField", "RXAutoCompletion", "RXSearchField", "RXFilterField");
        similar("RXDate", "RXWeek", "RXMonth", "RXQuarter", "RXYear", "RXTime", "RXDateTime");
        similar("RXDateRange", "RXWeekRange", "RXMonthRange", "RXQuarterRange", "RXYearRange",
                "RXTimeRange", "RXDateTimeRange");
        similar("RXDate", "RXDateRange");
        similar("RXWeek", "RXWeekRange");
        similar("RXMonth", "RXMonthRange");
        similar("RXQuarter", "RXQuarterRange");
        similar("RXYear", "RXYearRange");
        similar("RXTime", "RXTimeRange");
        similar("RXDateTime", "RXDateTimeRange");
        similar("RXListView", "RXTableView");
        similar("RXListView", "RXTreeView");
        similar("RXListView", "RXTileView");
        similar("RXTileView", "RXMasonryView", "RXTilePane", "RXMasonryPane");
        similar("RXTreeView", "RXHierarchyView", "RXCascaderView", "RXCascader", "RXSpatialView");
        similar("RXCascader", "RXSelectBox");
        similar("RXBox", "RXFlowPane", "RXRow", "RXFormPane", "RXDashboardPane");
        similar("RXFlowPane", "RXTilePane");
        similar("RXKanbanView", "RXStepper", "RXSegmentedStepIndicator", "RXTimelineView");
        similar("RXSegmentedStepIndicator", "RXSegmentedProgressBar");
        similar("RXTextView", "RXHighlightTextView", "RXBBCodeView");
        similar("RXDonutChart", "RXRoseChart", "RXRadialBarChart", "RXTreemapChart");
        similar("RXCartesianChart", "RXHeatmapChart", "RXRadarChart", "RXBulletChart");
        similar("RXGauge", "RXBulletChart", "RXRadialBarChart", "RXCircularProgressIndicator");
        similar("RXFunnelChart", "RXSankeyChart", "RXChordChart");
        similar("RXFunnelChart", "RXBulletChart");
        similar("RXStreamChart", "RXCartesianChart");
        similar("RXSparkline", "RXCartesianChart");
        similar("RXBadge", "RXRibbonBadge");
        similar("RXCircularProgressIndicator", "RXWaveProgressIndicator", "RXSegmentedProgressBar");
        similar("RXBarSpinner", "RXDotPulse", "RXSkeleton", "RXStatePane", "RXPlaceholder");
        similar("RXDialog", "RXDrawerPane", "RXPopover", "RXSnackbarHost", "RXTour", "RXBackdrop");
        similar("RXSidebar", "RXNavigationMenu", "RXTabPane", "RXBreadcrumbBar");
        similar("RXSidebar", "RXDrawerPane");
        similar("RXTabPane", "RXSegmentedControl");
        similar("RXTransitionPane", "RXDualPane", "RXCarousel");
        similar("RXImageView", "RXImagePane", "RXClipPathImageView", "RXAvatar", "RXZoomPane");
        similar("RXLrcView", "RXLrcLineView", "RXAudioSpectrum");
        similar("RXTransitionLabel", "RXFillLabel", "RXLineLabel", "RXDigit");
        similar("RXNumberFlow", "RXTransitionLabel", "RXDigit");
        similar("RXBursts", "RXBorderBeam", "RXRipplePane");
        similar("RXReveal", "RXTransitionPane");

        // Worth a look from the first page, but not the other way round.
        seeAlso("RXAccordion", "RXTabPane");
        seeAlso("RXAudioSpectrum", "RXSeekBar");
        seeAlso("RXBarSpinner", "RXCircularProgressIndicator");
        seeAlso("RXBox", "RXTilePane");
        seeAlso("RXBursts", "RXReactionButton");
        seeAlso("RXCarousel", "RXTabPane");
        seeAlso("RXCheckBox", "RXRadioButton");
        seeAlso("RXCommandPalette", "RXSearchField");
        seeAlso("RXDashboardPane", "RXTilePane", "RXMasonryPane");
        seeAlso("RXDotPulse", "RXCircularProgressIndicator");
        seeAlso("RXDualPane", "RXTabPane");
        seeAlso("RXFileUploadView", "RXTaskButton");
        seeAlso("RXFormPane", "RXTilePane");
        seeAlso("RXKanbanView", "RXListView");
        seeAlso("RXMasonryView", "RXListView");
        seeAlso("RXNavigationMenu", "RXMenuButton");
        seeAlso("RXPopover", "RXMenuButton");
        seeAlso("RXRadioButton", "RXChipSet", "RXCascader");
        seeAlso("RXRangeSlider", "NumberField");
        seeAlso("RXRating", "RXReactionButton");
        seeAlso("RXReveal", "RXTitledPane");
        seeAlso("RXRipplePane", "RXButton");
        seeAlso("RXRow", "RXTilePane");
        seeAlso("RXSegmentedControl", "RXChipSet");
        seeAlso("RXSelectBox", "RXChipSet");
        seeAlso("RXSlider", "NumberField");
        seeAlso("RXSpatialView", "RXZoomPane", "RXTileView");
        seeAlso("RXTableView", "RXTreeView");
        seeAlso("RXTransitionLabel", "RXTransitionPane");
        seeAlso("RXTransitionPane", "RXTabPane");
    }

    private SamplerRelations() {
    }

    /**
     * Returns the components related to one page.
     *
     * @param key the key of the page
     * @return the keys of the related pages by relation, only for relations that have any
     */
    static Map<SamplerRelation, List<String>> of(String key) {
        Map<SamplerRelation, List<String>> groups = new EnumMap<>(SamplerRelation.class);
        RELATIONS.getOrDefault(key, Map.of()).forEach((other, relation) ->
                groups.computeIfAbsent(relation, r -> new ArrayList<>()).add(other));
        return groups;
    }

    private static void requires(String required, String... pages) {
        for (String page : pages) {
            link(page, SamplerRelation.REQUIRES, required);
            link(required, SamplerRelation.REQUIRED_BY, page);
        }
    }

    private static void contains(String page, String... parts) {
        for (String part : parts) {
            link(page, SamplerRelation.CONTAINS, part);
            link(part, SamplerRelation.PART_OF, page);
        }
    }

    private static void worksWith(String page, String... others) {
        for (String other : others) {
            link(page, SamplerRelation.WORKS_WITH, other);
            link(other, SamplerRelation.WORKS_WITH, page);
        }
    }

    private static void similar(String... pages) {
        for (String page : pages) {
            for (String other : pages) {
                if (!other.equals(page)) {
                    link(page, SamplerRelation.SIMILAR, other);
                }
            }
        }
    }

    private static void seeAlso(String page, String... others) {
        for (String other : others) {
            link(page, SamplerRelation.SIMILAR, other);
        }
    }

    private static void link(String page, SamplerRelation relation, String other) {
        RELATIONS.computeIfAbsent(page, key -> new LinkedHashMap<>()).putIfAbsent(other, relation);
    }
}
