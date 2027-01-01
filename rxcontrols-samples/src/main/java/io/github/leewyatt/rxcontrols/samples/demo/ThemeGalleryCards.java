package io.github.leewyatt.rxcontrols.samples.demo;

import io.github.leewyatt.rxcontrols.RXAnimationTrigger;
import io.github.leewyatt.rxcontrols.RXCommand;
import io.github.leewyatt.rxcontrols.RXCommandPalette;
import io.github.leewyatt.rxcontrols.RXFileItem;
import io.github.leewyatt.rxcontrols.RXFileUploadView;
import io.github.leewyatt.rxcontrols.RXImageFit;
import io.github.leewyatt.rxcontrols.RXItemsJustify;
import io.github.leewyatt.rxcontrols.RXAccordion;
import io.github.leewyatt.rxcontrols.RXAudioSpectrum;
import io.github.leewyatt.rxcontrols.RXAutoCompleteField;
import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXAvatar.ShapeType;
import io.github.leewyatt.rxcontrols.RXBadge;
import io.github.leewyatt.rxcontrols.RXBBCodeView;
import io.github.leewyatt.rxcontrols.RXBackdrop;
import io.github.leewyatt.rxcontrols.RXBarSpinner;
import io.github.leewyatt.rxcontrols.RXBorderBeam;
import io.github.leewyatt.rxcontrols.RXBreadcrumbBar;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCalendarView;
import io.github.leewyatt.rxcontrols.RXCarousel;
import io.github.leewyatt.rxcontrols.RXCascader;
import io.github.leewyatt.rxcontrols.RXCascaderItem;
import io.github.leewyatt.rxcontrols.RXCascaderView;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXChip;
import io.github.leewyatt.rxcontrols.RXChipInput;
import io.github.leewyatt.rxcontrols.RXChipSet;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXClipPathImageView;
import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.RXDatePicker;
import io.github.leewyatt.rxcontrols.RXDateRange;
import io.github.leewyatt.rxcontrols.RXDateRangePicker;
import io.github.leewyatt.rxcontrols.RXDateRangeView;
import io.github.leewyatt.rxcontrols.RXDateTimePicker;
import io.github.leewyatt.rxcontrols.RXDateTimeRange;
import io.github.leewyatt.rxcontrols.RXDateTimeRangePicker;
import io.github.leewyatt.rxcontrols.RXDateTimeView;
import io.github.leewyatt.rxcontrols.RXDecimalField;
import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXDialogContent;
import io.github.leewyatt.rxcontrols.RXDigit;
import io.github.leewyatt.rxcontrols.RXDotPulse;
import io.github.leewyatt.rxcontrols.RXDoubleField;
import io.github.leewyatt.rxcontrols.RXDrawerPane;
import io.github.leewyatt.rxcontrols.RXDualPane;
import io.github.leewyatt.rxcontrols.RXFillButton;
import io.github.leewyatt.rxcontrols.RXFillLabel;
import io.github.leewyatt.rxcontrols.RXFilterField;
import io.github.leewyatt.rxcontrols.RXFloatingActionButton;
import io.github.leewyatt.rxcontrols.RXHierarchyView;
import io.github.leewyatt.rxcontrols.RXHighlightTextView;
import io.github.leewyatt.rxcontrols.RXHoldButton;
import io.github.leewyatt.rxcontrols.RXImagePane;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXIntegerField;
import io.github.leewyatt.rxcontrols.RXKanbanColumn;
import io.github.leewyatt.rxcontrols.RXKanbanView;
import io.github.leewyatt.rxcontrols.RXLineButton;
import io.github.leewyatt.rxcontrols.RXLineLabel;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXLongField;
import io.github.leewyatt.rxcontrols.RXLrcLineView;
import io.github.leewyatt.rxcontrols.RXLrcView;
import io.github.leewyatt.rxcontrols.RXMasonryCell;
import io.github.leewyatt.rxcontrols.RXMasonryView;
import io.github.leewyatt.rxcontrols.RXMaterialDecimalField;
import io.github.leewyatt.rxcontrols.RXMaterialDoubleField;
import io.github.leewyatt.rxcontrols.RXMaterialIntegerField;
import io.github.leewyatt.rxcontrols.RXMaterialLongField;
import io.github.leewyatt.rxcontrols.RXMaterialPasswordField;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMenuItem;
import io.github.leewyatt.rxcontrols.RXMenuList;
import io.github.leewyatt.rxcontrols.RXMonthPicker;
import io.github.leewyatt.rxcontrols.RXMonthRange;
import io.github.leewyatt.rxcontrols.RXMonthRangePicker;
import io.github.leewyatt.rxcontrols.RXMonthRangeView;
import io.github.leewyatt.rxcontrols.RXMonthView;
import io.github.leewyatt.rxcontrols.RXNumberFlow;
import io.github.leewyatt.rxcontrols.RXNumberSpinner;
import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.RXPickerBase;
import io.github.leewyatt.rxcontrols.RXPlaceholder;
import io.github.leewyatt.rxcontrols.RXQuarterPicker;
import io.github.leewyatt.rxcontrols.RXQuarterRange;
import io.github.leewyatt.rxcontrols.RXQuarterRangePicker;
import io.github.leewyatt.rxcontrols.RXQuarterRangeView;
import io.github.leewyatt.rxcontrols.RXQuarterView;
import io.github.leewyatt.rxcontrols.RXRadioButton;
import io.github.leewyatt.rxcontrols.RXRadioToggleButton;
import io.github.leewyatt.rxcontrols.RXRangeSlider;
import io.github.leewyatt.rxcontrols.RXRating;
import io.github.leewyatt.rxcontrols.RXReactionButton;
import io.github.leewyatt.rxcontrols.RXReveal;
import io.github.leewyatt.rxcontrols.RXRibbonBadge;
import io.github.leewyatt.rxcontrols.RXRipplePane;
import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.RXSeekBar;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedItem;
import io.github.leewyatt.rxcontrols.RXSegmentedProgressBar;
import io.github.leewyatt.rxcontrols.RXSegmentedStepIndicator;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.RXSidebar;
import io.github.leewyatt.rxcontrols.RXSidebarCaption;
import io.github.leewyatt.rxcontrols.RXSidebarItem;
import io.github.leewyatt.rxcontrols.RXSidebarSeparator;
import io.github.leewyatt.rxcontrols.RXSkeleton;
import io.github.leewyatt.rxcontrols.RXSkeletonPane;
import io.github.leewyatt.rxcontrols.RXSlider;
import io.github.leewyatt.rxcontrols.RXSnackbars;
import io.github.leewyatt.rxcontrols.RXSpatialCell;
import io.github.leewyatt.rxcontrols.RXSpatialView;
import io.github.leewyatt.rxcontrols.RXSpeedDial;
import io.github.leewyatt.rxcontrols.RXSpeedDialAction;
import io.github.leewyatt.rxcontrols.RXStatePane;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXTab;
import io.github.leewyatt.rxcontrols.RXTabPane;
import io.github.leewyatt.rxcontrols.RXTableColumn;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.RXTemporalViewBase;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.RXTextView;
import io.github.leewyatt.rxcontrols.RXTileCell;
import io.github.leewyatt.rxcontrols.RXTileView;
import io.github.leewyatt.rxcontrols.RXTimePicker;
import io.github.leewyatt.rxcontrols.RXTimeRange;
import io.github.leewyatt.rxcontrols.RXTimeRangePicker;
import io.github.leewyatt.rxcontrols.RXTimeView;
import io.github.leewyatt.rxcontrols.RXTimelineItem;
import io.github.leewyatt.rxcontrols.RXTimelineItem.Type;
import io.github.leewyatt.rxcontrols.RXTimelineView;
import io.github.leewyatt.rxcontrols.RXTimelineView.Position;
import io.github.leewyatt.rxcontrols.RXTitledPane;
import io.github.leewyatt.rxcontrols.RXToggleButton;
import io.github.leewyatt.rxcontrols.RXTransitionButton;
import io.github.leewyatt.rxcontrols.RXTransitionLabel;
import io.github.leewyatt.rxcontrols.RXTransitionPane;
import io.github.leewyatt.rxcontrols.RXTreeView;
import io.github.leewyatt.rxcontrols.RXWaveProgressIndicator;
import io.github.leewyatt.rxcontrols.RXWeekPicker;
import io.github.leewyatt.rxcontrols.RXWeekRangePicker;
import io.github.leewyatt.rxcontrols.RXWeekRangeView;
import io.github.leewyatt.rxcontrols.RXWeekView;
import io.github.leewyatt.rxcontrols.RXYearPicker;
import io.github.leewyatt.rxcontrols.RXYearQuarter;
import io.github.leewyatt.rxcontrols.RXYearRange;
import io.github.leewyatt.rxcontrols.RXYearRangePicker;
import io.github.leewyatt.rxcontrols.RXYearRangeView;
import io.github.leewyatt.rxcontrols.RXYearView;
import io.github.leewyatt.rxcontrols.animation.burst.BurstAnimation;
import io.github.leewyatt.rxcontrols.animation.fill.FillAnimation;
import io.github.leewyatt.rxcontrols.animation.line.LineAnimation;
import io.github.leewyatt.rxcontrols.animation.page.AnimFade;
import io.github.leewyatt.rxcontrols.animation.page.AnimFlip;
import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.chart.RXBarSeries;
import io.github.leewyatt.rxcontrols.chart.RXBulletChart;
import io.github.leewyatt.rxcontrols.chart.RXBulletItem;
import io.github.leewyatt.rxcontrols.chart.RXCartesianChart;
import io.github.leewyatt.rxcontrols.chart.RXChartItem;
import io.github.leewyatt.rxcontrols.chart.RXChartLink;
import io.github.leewyatt.rxcontrols.chart.RXChartSeries;
import io.github.leewyatt.rxcontrols.chart.RXChordChart;
import io.github.leewyatt.rxcontrols.chart.RXDonutChart;
import io.github.leewyatt.rxcontrols.chart.RXFunnelChart;
import io.github.leewyatt.rxcontrols.chart.RXGauge;
import io.github.leewyatt.rxcontrols.chart.RXHeatmapChart;
import io.github.leewyatt.rxcontrols.chart.RXLineSeries;
import io.github.leewyatt.rxcontrols.chart.RXRadarChart;
import io.github.leewyatt.rxcontrols.chart.RXRadialBarChart;
import io.github.leewyatt.rxcontrols.chart.RXRoseChart;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart;
import io.github.leewyatt.rxcontrols.chart.RXSparkline;
import io.github.leewyatt.rxcontrols.chart.RXStreamChart;
import io.github.leewyatt.rxcontrols.chart.RXTreemapChart;
import io.github.leewyatt.rxcontrols.layout.RXDashboardCard;
import io.github.leewyatt.rxcontrols.layout.RXDashboardPane;
import io.github.leewyatt.rxcontrols.layout.RXFormItem;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import io.github.leewyatt.rxcontrols.samples.support.SampleIcons;
import io.github.leewyatt.rxcontrols.spectrum.VisRadial;
import io.github.leewyatt.rxcontrols.utils.RXSizing;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.Year;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.TreeItem;
import javafx.scene.image.Image;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

/**
 * Demo-card builders for the theme gallery, one populated instance per control.
 * Used by {@link RXThemeGallery}.
 */
final class ThemeGalleryCards {

    private static final int AUDIO_RAW_BANDS = 128;
    private static final double AUDIO_SOURCE_MIN_DB = -60.0;
    private static final double AUDIO_FEED_RATE_HZ = 10.0;

    private ThemeGalleryCards() {
    }

    /**
     * A control paired with its display name and a one-line description;
     * wide cards span two columns.
     */
    record NamedControl(String name, String description, Node node, boolean wide) {
    }

    /** Every gallery control, sorted by name. */
    static List<NamedControl> cards() {
        List<NamedControl> list = new ArrayList<>();
        list.add(card("RXAccordion", "Collapsible panes with single or multiple expansion.", buildRXAccordion()));
        list.add(card("RXAudioSpectrum", "Canvas audio spectrum with pluggable visualizations.", buildRXAudioSpectrum()));
        list.add(card("RXAutoCompleteField", "Text field with a filtered suggestion popup.", buildRXAutoCompleteField()));
        list.add(card("RXAvatar", "Image, initials or icon in a circle or rounded square.", buildRXAvatar()));
        list.add(card("RXBackdrop", "Fading scrim that dims the content beneath it.", buildRXBackdrop()));
        list.add(card("RXBadge", "Count, text or dot indicator on a corner of any node.", buildRXBadge()));
        list.add(card("RXBBCodeView", "Formatted text from BBCode, with links, lists and tables.",
                buildRXBBCodeView()));
        list.add(card("RXBarSpinner", "Decorative loading bars.", buildRXBarSpinner()));
        list.add(card("RXBorderBeam", "Fading highlight running round a border.", buildRXBorderBeam()));
        list.add(card("RXBreadcrumbBar", "Path trail with sibling menus and overflow.", buildRXBreadcrumbBar()));
        list.add(card("RXBulletChart", "Values against their targets.", buildRXBulletChart()));
        list.add(card("RXButton", "Button with bounded ripple feedback.", buildRXButton()));
        list.add(card("RXCalendarView", "Month calendar with month and year drill-up.", buildRXCalendarView()));
        list.add(wide("RXCarousel", "Paged carousel with animated page transitions.", buildRXCarousel()));
        list.add(card("RXCartesianChart", "Lines, areas, bars and ranges on common axes.", buildRXCartesianChart()));
        list.add(wide("RXCascader", "Drop-down selector for hierarchical options.", buildRXCascader()));
        list.add(wide("RXCascaderView", "Inline multi-column hierarchy browser.", buildRXCascaderView()));
        list.add(card("RXCheckBox", "Check box with halo and ripple feedback.", buildRXCheckBox()));
        list.add(card("RXChip", "Compact tag with an optional remove action.", buildRXChip()));
        list.add(card("RXChipInput", "Text field that turns entries into chips.", buildRXChipInput()));
        list.add(card("RXChipSet", "Wrapping group of selectable chips.", buildRXChipSet()));
        list.add(card("RXChordChart", "Amounts between a few nodes as ribbons in a ring.", buildRXChordChart()));
        list.add(card("RXCircularProgressIndicator", "Ring progress with centered text.", buildRXCircularProgressIndicator()));
        list.add(card("RXClipPathImageView", "Image clipped to an SVG path.", buildRXClipPathImageView()));
        list.add(card("RXCommandPalette", "Commands found by typing, over the window.", buildRXCommandPalette()));
        list.add(card("RXCopyButton", "Copies to the clipboard and confirms with a check.", buildRXCopyButton()));
        list.add(wide("RXDashboardPane", "Grid of cards the user drags and resizes.", buildRXDashboardPane()));
        list.add(card("RXDatePicker", "Text field with a popup calendar.", buildRXDatePicker()));
        list.add(card("RXDateRangePicker", "Start and end dates picked on two linked months.", buildRXDateRangePicker()));
        list.add(wide("RXDateRangeView", "Linked months for picking a date range.", buildRXDateRangeView()));
        list.add(card("RXDateTimePicker", "Date and time with a confirmed popup draft.", buildRXDateTimePicker()));
        list.add(wide("RXDateTimeRangePicker", "Date-time range with start and end times.", buildRXDateTimeRangePicker()));
        list.add(wide("RXDateTimeView", "Calendar with time columns for one date-time.", buildRXDateTimeView()));
        list.add(card("RXDecimalField", "Locale-aware decimal number input.", buildRXDecimalField()));
        list.add(card("RXDialog", "In-scene modal dialog shown over the page.", buildRXDialog()));
        list.add(card("RXDigit", "Seven-segment numeric glyph.", buildRXDigit()));
        list.add(card("RXDonutChart", "Shares of a whole with the total in the middle.", buildRXDonutChart()));
        list.add(card("RXDotPulse", "Decorative loading dots.", buildRXDotPulse()));
        list.add(card("RXDoubleField", "Double number input with range checks.", buildRXDoubleField()));
        list.add(card("RXDrawerPane", "Content with a sliding overlay drawer.", buildRXDrawerPane()));
        list.add(card("RXDualPane", "Two slots that flip with a page transition.", buildRXDualPane()));
        list.add(card("RXFileUploadView", "Takes files, checks them and lists their uploads.", buildRXFileUploadView()));
        list.add(card("RXFillButton", "Button with an animated fill sweep.", buildRXFillButton()));
        list.add(card("RXFillLabel", "Label with a hover fill sweep.", buildRXFillLabel()));
        list.add(card("RXFilterField", "Filter box that lists earlier filters only on request.", buildRXFilterField()));
        list.add(card("RXFloatingActionButton", "Circular button for the primary action.", buildRXFloatingActionButton()));
        list.add(card("RXFormPane", "Labels, inputs, help and messages that line up.", buildRXFormPane()));
        list.add(card("RXFunnelChart", "How many get to each stage.", buildRXFunnelChart()));
        list.add(card("RXGauge", "A value on a segmented or continuous arc.", buildRXGauge()));
        list.add(card("RXHeatmapChart", "A table of values as colored cells.", buildRXHeatmapChart()));
        list.add(card("RXHierarchyView", "Cards and lines that show a hierarchy.", buildRXHierarchyView()));
        list.add(card("RXHighlightTextView", "Selectable text with highlighted keywords.", buildRXHighlightTextView()));
        list.add(card("RXHoldButton", "Fires only after being held down.", buildRXHoldButton()));
        list.add(card("RXImagePane", "Image background behind overlaid content.", buildRXImagePane()));
        list.add(card("RXImageView", "Image area with fit modes and rounded corners.", buildRXImageView()));
        list.add(card("RXIntegerField", "Integer input with range checks.", buildRXIntegerField()));
        list.add(wide("RXKanbanView", "Board of draggable cards in columns.", buildRXKanbanView()));
        list.add(card("RXLineButton", "Button with animated line decorations.", buildRXLineButton()));
        list.add(card("RXLineLabel", "Label with animated line decorations.", buildRXLineLabel()));
        list.add(card("RXListView", "Virtualized list with sections and selection.", buildRXListView()));
        list.add(card("RXLongField", "Long integer input with range checks.", buildRXLongField()));
        list.add(card("RXLrcLineView", "Current lyric line with transitions.", buildRXLrcLineView()));
        list.add(card("RXLrcView", "Scrolling, time-synced lyrics.", buildRXLrcView()));
        list.add(wide("RXMasonryView", "Virtualized masonry of variable-height cells.", buildRXMasonryView()));
        list.add(card("RXMaterialDecimalField", "Material-style decimal field with a floating label.", buildRXMaterialDecimalField()));
        list.add(card("RXMaterialDoubleField", "Material-style double field with a floating label.", buildRXMaterialDoubleField()));
        list.add(card("RXMaterialIntegerField", "Material-style integer field with a floating label.", buildRXMaterialIntegerField()));
        list.add(card("RXMaterialLongField", "Material-style long field with a floating label.", buildRXMaterialLongField()));
        list.add(card("RXMaterialPasswordField", "Material-style password field with a floating label.", buildRXMaterialPasswordField()));
        list.add(card("RXMaterialTextField", "Material-style text field with a floating label.", buildRXMaterialTextField()));
        list.add(card("RXMenuButton", "Button that opens a command menu.", buildRXMenuButton()));
        list.add(card("RXMenuList", "Inline command list with keyboard navigation.", buildRXMenuList()));
        list.add(card("RXMonthPicker", "Month picker on a twelve-month grid.", buildRXMonthPicker()));
        list.add(card("RXMonthRangePicker", "Start and end months picked on two linked years.", buildRXMonthRangePicker()));
        list.add(wide("RXMonthRangeView", "Linked years of months for picking a month range.", buildRXMonthRangeView()));
        list.add(card("RXMonthView", "Twelve-month grid with a year header.", buildRXMonthView()));
        list.add(card("RXNumberFlow", "Number whose digits roll to the next value.", buildRXNumberFlow()));
        list.add(card("RXNumberSpinner", "Number with buttons, typing and rolling digits.",
                buildRXNumberSpinner()));
        list.add(card("RXPasswordField", "Password field with side slots and reveal.", buildRXPasswordField()));
        list.add(card("RXPlaceholder", "Empty-state message with actions.", buildRXPlaceholder()));
        list.add(card("RXQuarterPicker", "Calendar quarter picker.", buildRXQuarterPicker()));
        list.add(card("RXQuarterRangePicker", "Start and end quarters picked on two linked years.", buildRXQuarterRangePicker()));
        list.add(wide("RXQuarterRangeView", "Linked years of quarters for picking a quarter range.", buildRXQuarterRangeView()));
        list.add(card("RXQuarterView", "Four quarters of a year.", buildRXQuarterView()));
        list.add(card("RXRadarChart", "Several respects compared at once.", buildRXRadarChart()));
        list.add(card("RXRadialBarChart", "Values as rings on their tracks.", buildRXRadialBarChart()));
        list.add(card("RXRadioButton", "Radio button with halo and ripple feedback.", buildRXRadioButton()));
        list.add(card("RXRadioToggleButton", "Toggle buttons that select like radio buttons.", buildRXRadioToggleButton()));
        list.add(card("RXRangeSlider", "Slider with a low and a high thumb.", buildRXRangeSlider()));
        list.add(card("RXRating", "Star rating with half steps and exact averages.", buildRXRating()));
        list.add(card("RXReactionButton", "Like / favorite toggle that bursts when selected.", buildRXReactionButton()));
        list.add(card("RXReveal", "Nodes that enter and leave one after the other.", buildRXReveal()));
        list.add(card("RXRibbonBadge", "Text ribbon folded over the edge of a card.", buildRXRibbonBadge()));
        list.add(card("RXRipplePane", "Container with ripple and hover feedback.", buildRXRipplePane()));
        list.add(card("RXRoseChart", "Amounts as petals of the same angle.", buildRXRoseChart()));
        list.add(card("RXSankeyChart", "How amounts flow from stage to stage.", buildRXSankeyChart()));
        list.add(card("RXSearchField", "Search field with recent searches and suggestions in one popup.",
                buildRXSearchField()));
        list.add(card("RXSeekBar", "Seek bar with buffered progress.", buildRXSeekBar()));
        list.add(card("RXSegmentedControl", "One-of-many switcher with a sliding indicator.", buildRXSegmentedControl()));
        list.add(card("RXSegmentedProgressBar", "Progress split into segments.", buildRXSegmentedProgressBar()));
        list.add(card("RXSegmentedStepIndicator", "Step progress across segments.", buildRXSegmentedStepIndicator()));
        list.add(card("RXSelectBox", "Searchable drop-down for one or many items.", buildRXSelectBox()));
        list.add(wide("RXSidebar", "Navigation sidebar, expanded or icon-only.", buildRXSidebar()));
        list.add(card("RXSkeleton", "Loading placeholder shapes with shimmer.", buildRXSkeleton()));
        list.add(card("RXSkeletonPane", "Swaps a skeleton for the content once loaded.", buildRXSkeletonPane()));
        list.add(card("RXSlider", "Material slider with a value bubble.", buildRXSlider()));
        list.add(card("RXSnackbarHost", "Short, auto-hiding notices.", buildRXSnackbarHost()));
        list.add(card("RXSparkline", "The course of a row of numbers in one line.", buildRXSparkline()));
        list.add(card("RXSpatialView", "Cards at positions of their own on a large plane.", buildRXSpatialView()));
        list.add(card("RXSpeedDial", "Floating button that fans out related actions.", buildRXSpeedDial()));
        list.add(card("RXStatePane", "Loading overlay over content.", buildRXStatePane()));
        list.add(card("RXStreamChart", "Parts of a whole as bands over time.", buildRXStreamChart()));
        list.add(card("RXSwitchButton", "On / off switch.", buildRXSwitchButton()));
        list.add(wide("RXTabPane", "Tabs with a sliding underline indicator.", buildRXTabPane()));
        list.add(wide("RXTableView", "Virtualized table with frozen columns and a summary row.",
                buildRXTableView()));
        list.add(card("RXTaskButton", "Shows a task running, then whether it succeeded or failed.",
                buildRXTaskButton()));
        list.add(card("RXTextField", "Text field with leading and trailing slots.", buildRXTextField()));
        list.add(card("RXTextView", "Wrapping text the user can select and copy.", buildRXTextView()));
        list.add(wide("RXTileView", "Virtualized grid of uniform tiles.", buildRXTileView()));
        list.add(card("RXTimePicker", "Time picker with scrolling columns.", buildRXTimePicker()));
        list.add(card("RXTimeRangePicker", "Start and end times confirmed one after the other.",
                buildRXTimeRangePicker()));
        list.add(card("RXTimeView", "Scrolling hour and minute columns.", buildRXTimeView()));
        list.add(card("RXTimelineView", "Vertical timeline of events.", buildRXTimelineView()));
        list.add(wide("RXTimelineView Horizontal", "Horizontal timeline of events.", buildRXTimelineViewHorizontal()));
        list.add(card("RXTitledPane", "Collapsible section with a trailing header slot.", buildRXTitledPane()));
        list.add(card("RXToggleButton", "Toggle button with ripple feedback.", buildRXToggleButton()));
        list.add(card("RXTransitionButton", "Button that flips to alternate content.", buildRXTransitionButton()));
        list.add(card("RXTransitionLabel", "Label that animates text changes.", buildRXTransitionLabel()));
        list.add(card("RXTransitionPane", "Container that animates content changes.", buildRXTransitionPane()));
        list.add(card("RXTreemapChart", "Shares of a whole as areas.", buildRXTreemapChart()));
        list.add(card("RXTreeView", "Tree that loads its branches in pages.", buildRXTreeView()));
        list.add(card("RXWaveProgressIndicator", "Circular progress filled by a wave.", buildRXWaveProgressIndicator()));
        list.add(card("RXWeekPicker", "Text field with a popup calendar that picks whole weeks.", buildRXWeekPicker()));
        list.add(card("RXWeekRangePicker", "First and last weeks picked on two linked months.",
                buildRXWeekRangePicker()));
        list.add(wide("RXWeekRangeView", "Linked months for picking a range of whole weeks.", buildRXWeekRangeView()));
        list.add(card("RXWeekView", "Month calendar whose rows are picked as whole weeks.", buildRXWeekView()));
        list.add(card("RXYearPicker", "Year picker on a decade grid.", buildRXYearPicker()));
        list.add(card("RXYearRangePicker", "Start and end years picked on two linked decades.", buildRXYearRangePicker()));
        list.add(wide("RXYearRangeView", "Linked decades for picking a year range.", buildRXYearRangeView()));
        list.add(card("RXYearView", "Decade grid of years.", buildRXYearView()));
        return list;
    }

    private static Node sizedChart(Region chart) {
        chart.setPrefSize(250.0, 190.0);
        chart.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return chart;
    }

    private static NamedControl card(String name, String description, Node node) {
        return new NamedControl(name, description, node, false);
    }

    private static NamedControl wide(String name, String description, Node node) {
        return new NamedControl(name, description, node, true);
    }

    private static Node buildRXAudioSpectrum() {
        RXAudioSpectrum spectrum = new RXAudioSpectrum();
        VisRadial value = new VisRadial();
        value.setInnerRadiusRatio(0.15);
        spectrum.setVisualization(value);
        spectrum.setPrefSize(300.0, 200.0);
        spectrum.setMaxSize(300.0, 200.0);
        startSineSpectrumFeed(spectrum);
        return spectrum;
    }

    private static void startSineSpectrumFeed(RXAudioSpectrum spectrum) {
        float[] frame = new float[AUDIO_RAW_BANDS];
        double[] sourceTime = {0.0};
        Runnable feed = () -> {
            sourceTime[0] += 1.0 / AUDIO_FEED_RATE_HZ;
            for (int i = 0; i < AUDIO_RAW_BANDS; i++) {
                frame[i] = (float) (AUDIO_SOURCE_MIN_DB * (1.0 - sineSpectrumLevelAt(sourceTime[0], i)));
            }
            spectrum.updateSpectrum(frame);
        };
        feed.run();
        Timeline feeder = new Timeline(new KeyFrame(Duration.seconds(1.0 / AUDIO_FEED_RATE_HZ), event -> feed.run()));
        feeder.setCycleCount(Timeline.INDEFINITE);
        feeder.play();
    }

    private static double sineSpectrumLevelAt(double sourceTime, int bandIndex) {
        double position = bandIndex / (double) AUDIO_RAW_BANDS;
        double wave = Math.max(0.0, Math.sin(sourceTime * 4.0 + bandIndex * 0.25));
        double tilt = 1.0 - 0.6 * position;
        double pulse = 0.6 + 0.4 * Math.sin(sourceTime * 2.0 * Math.PI * 0.4);
        return wave * tilt * pulse;
    }

    private static Node buildRXAvatar() {
        Image image = new Image(ThemeGalleryCards.class.getResource("/images/scenery/1.png").toExternalForm(), true);
        RXAvatar avatar = new RXAvatar(image);
        avatar.setText("LW");
        avatar.setShapeType(ShapeType.CIRCULAR);
        avatar.setPrefSize(96.0, 96.0);
        return avatar;
    }

    private static Node buildRXBadge() {
        RXBadge alerts = new RXBadge(SampleIcons.icon(SampleIcons.BELL, 26.0, "-fx-text-base-color"));
        alerts.setVariant(RXBadge.Variant.DOT);
        alerts.setOverlap(RXBadge.Overlap.CIRCULAR);

        RXBadge messages = new RXBadge(SampleIcons.icon(SampleIcons.MESSAGE, 26.0, "-fx-text-base-color"));
        messages.setCount(8);
        messages.setOffsetX(2.0);
        messages.setOffsetY(2.0);

        RXBadge count = new RXBadge(new Button("Inbox"));
        count.setCount(128);

        RXAvatar avatar = new RXAvatar();
        avatar.setText("LW");
        RXBadge online = new RXBadge(avatar);
        online.setVariant(RXBadge.Variant.DOT);
        online.setOverlap(RXBadge.Overlap.CIRCULAR);
        online.setPosition(RXBadge.Position.BOTTOM_END);
        online.getStyleClass().add("success");

        RXBadge dot = new RXBadge();
        dot.setVariant(RXBadge.Variant.DOT);
        dot.setPulsing(true);
        dot.getStyleClass().add("primary");
        Label status = new Label("Syncing", dot);
        status.setGraphicTextGap(8.0);

        HBox icons = new HBox(40.0, alerts, messages, online);
        icons.setAlignment(Pos.CENTER);
        HBox labeled = new HBox(28.0, count, status);
        labeled.setAlignment(Pos.CENTER);
        VBox box = new VBox(20.0, icons, labeled);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node buildRXBulletChart() {
        RXBulletChart chart = new RXBulletChart(new RXBulletItem("Online", 92, 88), new RXBulletItem("Retail", 68, 83),
                new RXBulletItem("Other", 35, 57));
        return sizedChart(chart);
    }

    private static Node buildRXCartesianChart() {
        RXLineSeries orders = new RXLineSeries("Orders", 32, 45, 39, 56, 71, 62);
        RXBarSeries returns = new RXBarSeries("Returns", 12, 18, 14, 22, 27, 21);
        RXCartesianChart chart = new RXCartesianChart(returns, orders);
        chart.getCategories().setAll("Jan", "Feb", "Mar", "Apr", "May", "Jun");
        return sizedChart(chart);
    }

    private static Node buildRXDonutChart() {
        RXDonutChart chart = new RXDonutChart(new RXChartItem("Direct", 52), new RXChartItem("Search", 33),
                new RXChartItem("Other", 40));
        chart.setTotalText("Visits");
        return sizedChart(chart);
    }

    private static Node buildRXRoseChart() {
        RXRoseChart chart = new RXRoseChart(new RXChartItem("Spring", 42), new RXChartItem("Summer", 61),
                new RXChartItem("Autumn", 38), new RXChartItem("Winter", 24));
        return sizedChart(chart);
    }

    private static Node buildRXStreamChart() {
        RXStreamChart chart = new RXStreamChart(new RXChartSeries("Pop", 32, 38, 45, 41, 36, 30),
                new RXChartSeries("Rock", 24, 22, 19, 23, 28, 31), new RXChartSeries("Jazz", 12, 14, 19, 22, 17, 13));
        chart.getCategories().setAll("Jan", "Feb", "Mar", "Apr", "May", "Jun");
        return sizedChart(chart);
    }

    private static Node buildRXChordChart() {
        RXChordChart chart = new RXChordChart(new RXChartLink("Paris", "London", 118),
                new RXChartLink("London", "Paris", 104), new RXChartLink("Madrid", "Paris", 71),
                new RXChartLink("London", "Madrid", 39));
        return sizedChart(chart);
    }

    private static Node buildRXSankeyChart() {
        RXSankeyChart chart = new RXSankeyChart(new RXChartLink("Wind", "Power", 52),
                new RXChartLink("Gas", "Power", 34), new RXChartLink("Gas", "Homes", 24),
                new RXChartLink("Power", "Homes", 38), new RXChartLink("Power", "Industry", 48));
        return sizedChart(chart);
    }

    private static Node buildRXFunnelChart() {
        RXFunnelChart chart = new RXFunnelChart(new RXChartItem("Visits", 120), new RXChartItem("Carts", 74),
                new RXChartItem("Orders", 41));
        return sizedChart(chart);
    }

    private static Node buildRXSparkline() {
        RXSparkline sparkline = new RXSparkline(12, 18, 15, 22, 19, 27, 24, 31);
        sparkline.setType(RXSparkline.Type.AREA);
        sparkline.setPrefSize(200.0, 40.0);
        sparkline.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return sparkline;
    }

    private static Node buildRXGauge() {
        RXGauge gauge = new RXGauge(76);
        gauge.setCaption("Goal");
        gauge.setPrefSize(190.0, 160.0);
        gauge.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return gauge;
    }

    private static Node buildRXHeatmapChart() {
        RXHeatmapChart chart = new RXHeatmapChart(new RXChartSeries("Mon", 2, 5, 9, 7, 3),
                new RXChartSeries("Tue", 1, 6, 8, 9, 4), new RXChartSeries("Wed", 0, 3, 7, 6, 2));
        chart.getCategories().setAll("8", "10", "12", "14", "16");
        return sizedChart(chart);
    }

    private static Node buildRXRadarChart() {
        RXRadarChart chart = new RXRadarChart(new RXChartSeries("A", 92, 68, 82, 64, 90),
                new RXChartSeries("B", 55, 88, 55, 82, 48));
        chart.getCategories().setAll("Speed", "Usability", "Stability", "Upkeep", "Price");
        return sizedChart(chart);
    }

    private static Node buildRXRadialBarChart() {
        RXRadialBarChart chart = new RXRadialBarChart(new RXChartItem("CPU", 86), new RXChartItem("Memory", 72),
                new RXChartItem("Disk", 61));
        chart.setBarThickness(14.0);
        return sizedChart(chart);
    }

    private static Node buildRXRibbonBadge() {
        Label title = new Label("Pro plan");
        Label body = new Label("Unlimited projects");
        VBox card = new VBox(6.0, title, body);
        card.setPadding(new Insets(36.0, 16.0, 16.0, 16.0));
        card.setPrefWidth(180.0);
        card.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        card.setStyle("-fx-background-color: -rx-surface-variant; -fx-background-radius: 8px;"
                + " -fx-border-color: -rx-outline-variant; -fx-border-radius: 8px;");
        return new RXRibbonBadge(card, "Recommended");
    }

    private static Node buildRXBorderBeam() {
        Label title = new Label("Workspace");
        Label body = new Label("Three tasks need review");
        VBox card = new VBox(6.0, title, body);
        card.setPadding(new Insets(16.0));
        card.setPrefWidth(180.0);
        card.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        card.setStyle("-fx-background-color: -rx-surface-variant; -fx-background-radius: 8px;"
                + " -fx-border-color: -rx-outline-variant; -fx-border-radius: 8px;");
        RXBorderBeam beam = new RXBorderBeam(card);
        beam.setBeamSize(70.0);
        return beam;
    }

    private static Node buildRXBreadcrumbBar() {
        Map<String, List<String>> children = Map.of(
                "Components", List.of("Buttons", "Data Display", "Inputs"),
                "Data Display", List.of("Badge", "Chip", "Avatar"));
        RXBreadcrumbBar<String> breadcrumb = new RXBreadcrumbBar<>("Components", "Data Display", "Badge");
        breadcrumb.setChildrenFactory(path -> path.isEmpty()
                ? List.of()
                : children.getOrDefault(path.get(path.size() - 1), List.of()));
        breadcrumb.setOnNavigate(event -> breadcrumb.getItems().setAll(event.getPath()));
        return breadcrumb;
    }

    private static Node buildRXBarSpinner() {
        RXBarSpinner spinner = new RXBarSpinner(RXBarSpinner.AnimationMode.WAVE);
        spinner.setBarCount(7);
        spinner.setBarWidth(5.0);
        spinner.setBarHeight(36.0);
        spinner.setBarGap(5.0);
        spinner.setMinBarHeightRatio(0.2);
        spinner.setCycleDuration(Duration.millis(1100.0));
        StackPane container = new StackPane(spinner);
        container.setPrefSize(240.0, 120.0);
        container.setMaxSize(240.0, 120.0);
        return container;
    }

    private static Node buildRXButton() {
        Region icon = new Region();
        icon.setMinSize(14, 14);
        icon.setPrefSize(14, 14);
        icon.setMaxSize(14, 14);
        icon.setStyle("-fx-background-color: -fx-text-base-color; -fx-shape: \"M8 0 L10 6 L16 6 L11 9 L13 16 L8 12 L3 16 L5 9 L0 6 L6 6 Z\";");
        RXButton button = new RXButton("Assign incident", icon);
        button.setRippleFill(Color.web("#1e88e5"));
        button.setRippleOpacity(0.30);
        button.setStateOverlayEnabled(true);
        return button;
    }

    private static Node buildRXCarousel() {
        String[] colors = {"#4A90D9", "#E06C75", "#56B870"};
        Node[] pages = new Node[colors.length];
        for (int i = 0; i < colors.length; i++) {
            StackPane page = new StackPane();
            page.setStyle("-fx-background-color: " + colors[i] + ";");
            Label label = new Label("Page " + (i + 1));
            label.setStyle("-fx-text-fill: white; -fx-font-size: 18px; -fx-font-weight: bold;");
            page.getChildren().add(label);
            pages[i] = page;
        }
        RXCarousel carousel = new RXCarousel();
        carousel.setAnimation(new AnimSlide());
        carousel.setAnimationDuration(Duration.millis(500));
        carousel.setPages(pages);
        carousel.setPrefSize(640.0, 260.0);
        carousel.setMaxSize(Double.MAX_VALUE, Region.USE_PREF_SIZE);
        carousel.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return carousel;
    }

    private static Node buildRXCalendarView() {
        return viewCard(new RXCalendarView(LocalDate.now()));
    }

    private static Node buildRXDateRangeView() {
        return viewCard(new RXDateRangeView(RXDateRange.of(LocalDate.now(), LocalDate.now().plusDays(6))));
    }

    private static Node buildRXDateTimeView() {
        return viewCard(new RXDateTimeView(LocalDate.now().atTime(9, 30)));
    }

    private static Node buildRXMonthView() {
        return viewCard(new RXMonthView(YearMonth.now()));
    }

    private static Node buildRXMonthRangeView() {
        return viewCard(new RXMonthRangeView(RXMonthRange.of(YearMonth.now(), YearMonth.now().plusMonths(5))));
    }

    private static Node buildRXQuarterRangeView() {
        return viewCard(new RXQuarterRangeView(thisQuarterRange()));
    }

    private static Node buildRXQuarterView() {
        return viewCard(new RXQuarterView(RXYearQuarter.from(LocalDate.now())));
    }

    private static Node buildRXTimeView() {
        return viewCard(new RXTimeView(LocalTime.of(14, 30)));
    }

    private static Node buildRXTreemapChart() {
        RXTreemapChart chart = new RXTreemapChart(new RXChartItem("East", 40), new RXChartItem("South", 24),
                new RXChartItem("North", 16), new RXChartItem("West", 10));
        return sizedChart(chart);
    }

    private static Node buildRXWeekView() {
        return viewCard(new RXWeekView(LocalDate.now()));
    }

    private static Node buildRXWeekRangeView() {
        return viewCard(new RXWeekRangeView(RXDateRange.of(LocalDate.now(), LocalDate.now().plusWeeks(2))));
    }

    private static Node buildRXYearRangeView() {
        return viewCard(new RXYearRangeView(RXYearRange.of(Year.now().minusYears(3), Year.now())));
    }

    private static Node buildRXYearView() {
        return viewCard(new RXYearView(Year.now()));
    }

    private static Node viewCard(RXTemporalViewBase<?> view) {
        view.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return view;
    }

    private static Node buildRXDatePicker() {
        return pickerCard(new RXDatePicker(LocalDate.now()));
    }

    private static Node buildRXDateRangePicker() {
        return pickerCard(new RXDateRangePicker(RXDateRange.of(LocalDate.now(), LocalDate.now().plusDays(6))));
    }

    private static Node buildRXDateTimePicker() {
        return pickerCard(new RXDateTimePicker(LocalDate.now().atTime(9, 30)));
    }

    private static Node buildRXDateTimeRangePicker() {
        return pickerCard(new RXDateTimeRangePicker(RXDateTimeRange.of(LocalDate.now().atTime(9, 0),
                LocalDate.now().plusDays(1).atTime(17, 30))));
    }

    private static Node buildRXMonthPicker() {
        return pickerCard(new RXMonthPicker(YearMonth.now()));
    }

    private static Node buildRXMonthRangePicker() {
        return pickerCard(new RXMonthRangePicker(RXMonthRange.of(YearMonth.now(), YearMonth.now().plusMonths(5))));
    }

    private static Node buildRXQuarterPicker() {
        return pickerCard(new RXQuarterPicker(RXYearQuarter.from(LocalDate.now())));
    }

    private static Node buildRXQuarterRangePicker() {
        return pickerCard(new RXQuarterRangePicker(thisQuarterRange()));
    }

    private static RXQuarterRange thisQuarterRange() {
        RXYearQuarter thisQuarter = RXYearQuarter.from(LocalDate.now());
        return RXQuarterRange.of(thisQuarter, thisQuarter.plusQuarters(2));
    }

    private static Node buildRXTimePicker() {
        return pickerCard(new RXTimePicker(LocalTime.of(14, 30)));
    }

    private static Node buildRXTimeRangePicker() {
        return pickerCard(new RXTimeRangePicker(RXTimeRange.of(LocalTime.of(9, 0), LocalTime.of(17, 30))));
    }

    private static Node buildRXWeekPicker() {
        return pickerCard(new RXWeekPicker(LocalDate.now()));
    }

    private static Node buildRXWeekRangePicker() {
        return pickerCard(new RXWeekRangePicker(RXDateRange.of(LocalDate.now(), LocalDate.now().plusWeeks(2))));
    }

    private static Node buildRXYearPicker() {
        return pickerCard(new RXYearPicker(Year.now()));
    }

    private static Node buildRXYearRangePicker() {
        return pickerCard(new RXYearRangePicker(RXYearRange.of(Year.now().minusYears(3), Year.now())));
    }

    private static Node pickerCard(RXPickerBase<?> picker) {
        picker.setClearable(true);
        StackPane card = new StackPane(picker);
        card.setPadding(new Insets(16));
        return card;
    }

    private static Node buildRXCascader() {
        RXCascaderItem<String> shanghai = new RXCascaderItem<>("Shanghai");
        RXCascaderItem<String> hangzhou = new RXCascaderItem<>("Hangzhou");
        RXCascaderItem<String> china = new RXCascaderItem<>("China");
        china.getChildren().setAll(List.of(shanghai, hangzhou));
        RXCascaderItem<String> india = new RXCascaderItem<>("India");
        india.getChildren().setAll(List.of(new RXCascaderItem<>("New Delhi"), new RXCascaderItem<>("Mumbai")));
        RXCascaderItem<String> tokyo = new RXCascaderItem<>("Tokyo");
        RXCascaderItem<String> osaka = new RXCascaderItem<>("Osaka");
        RXCascaderItem<String> japan = new RXCascaderItem<>("Japan");
        japan.getChildren().setAll(List.of(tokyo, osaka));
        RXCascaderItem<String> asia = new RXCascaderItem<>("Asia");
        asia.getChildren().setAll(List.of(china, india, japan));
        RXCascaderItem<String> berlin = new RXCascaderItem<>("Berlin");
        RXCascaderItem<String> germany = new RXCascaderItem<>("Germany");
        germany.getChildren().add(berlin);
        RXCascaderItem<String> europe = new RXCascaderItem<>("Europe");
        europe.getChildren().add(germany);
        RXCascaderItem<String> unitedStates = new RXCascaderItem<>("United States");
        unitedStates.getChildren().setAll(List.of(new RXCascaderItem<>("New York"), new RXCascaderItem<>("San Francisco")));
        RXCascaderItem<String> northAmerica = new RXCascaderItem<>("North America");
        northAmerica.getChildren().add(unitedStates);

        RXCascader<String> cascader = new RXCascader<>();
        cascader.setPromptText("Choose a location");
        cascader.setClearable(true);
        cascader.getRootItems().setAll(List.of(asia, europe, northAmerica));
        cascader.select(shanghai);
        cascader.setMaxWidth(Double.MAX_VALUE);

        StackPane card = new StackPane(cascader);
        card.setPadding(new Insets(16));
        return card;
    }

    private static Node buildRXCascaderView() {
        RXCascaderItem<String> china = new RXCascaderItem<>("China");
        china.getChildren().setAll(List.of(new RXCascaderItem<>("Shanghai"), new RXCascaderItem<>("Hangzhou")));
        RXCascaderItem<String> india = new RXCascaderItem<>("India");
        india.getChildren().setAll(List.of(new RXCascaderItem<>("New Delhi"), new RXCascaderItem<>("Mumbai")));
        RXCascaderItem<String> japan = new RXCascaderItem<>("Japan");
        japan.getChildren().setAll(List.of(new RXCascaderItem<>("Tokyo"), new RXCascaderItem<>("Osaka")));
        RXCascaderItem<String> asia = new RXCascaderItem<>("Asia");
        asia.getChildren().setAll(List.of(china, india, japan));
        RXCascaderItem<String> germany = new RXCascaderItem<>("Germany");
        germany.getChildren().setAll(List.of(new RXCascaderItem<>("Berlin"), new RXCascaderItem<>("Munich")));
        RXCascaderItem<String> europe = new RXCascaderItem<>("Europe");
        europe.getChildren().setAll(List.of(germany));
        RXCascaderItem<String> seattle = new RXCascaderItem<>("Seattle (full)");
        seattle.setDisable(true);
        RXCascaderItem<String> unitedStates = new RXCascaderItem<>("United States");
        unitedStates.getChildren().setAll(List.of(new RXCascaderItem<>("New York"),
                new RXCascaderItem<>("San Francisco"), seattle));
        RXCascaderItem<String> northAmerica = new RXCascaderItem<>("North America");
        northAmerica.getChildren().setAll(List.of(unitedStates));

        RXCascaderView<String> view = new RXCascaderView<>();
        view.setSelectionMode(SelectionMode.MULTIPLE);
        view.setVisibleRowCount(5);
        view.setPrefColumnWidth(150.0);
        view.getRootItems().setAll(List.of(asia, europe, northAmerica));
        view.activate(northAmerica);
        view.activate(unitedStates);
        view.setMaxWidth(Double.MAX_VALUE);
        return view;
    }

    private static Node buildRXChip() {
        RXChip assist = new RXChip("Assist");
        RXChip filter = new RXChip("Filter");
        filter.setSelectable(true);
        filter.setSelected(true);
        RXChip input = new RXChip("Input");
        input.setRemovable(true);
        RXChip suggestion = new RXChip("Suggestion");
        HBox row = new HBox(8.0, assist, filter, input, suggestion);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node buildRXChipSet() {
        RXChipSet set = new RXChipSet(
                selectableChip("Design"),
                selectableChip("Engineering"),
                selectableChip("Product"),
                selectableChip("Research"));
        set.setSelectionMode(RXChipSet.SelectionMode.MULTIPLE);
        set.getChips().get(0).setSelected(true);
        set.getChips().get(2).setSelected(true);
        set.setMaxWidth(Double.MAX_VALUE);
        return set;
    }

    private static RXChip selectableChip(String text) {
        RXChip chip = new RXChip(text);
        chip.setSelectable(true);
        return chip;
    }

    private static Node buildRXChipInput() {
        RXChipInput<String> input = new RXChipInput<>();
        input.getSuggestions().setAll(List.of("Java", "Kotlin", "Scala", "Rust", "Go"));
        input.getChips().setAll("Java", "Kotlin");
        input.setPromptText("Add a language…");
        input.setMaxWidth(Double.MAX_VALUE);
        return input;
    }

    private static Node buildRXCircularProgressIndicator() {
        RXCircularProgressIndicator indicator = new RXCircularProgressIndicator(0.7);
        indicator.setPrefSize(120.0, 120.0);
        indicator.setMaxSize(120.0, 120.0);
        indicator.setProgressStrokeWidth(8.0);
        indicator.setTrackStrokeWidth(8.0);
        indicator.setStrokeLineCap(StrokeLineCap.ROUND);
        indicator.setTextFactory(progress -> Math.round(progress * 100.0) + "%");
        return indicator;
    }

    private static Node buildRXClipPathImageView() {
        Image image = new Image(ThemeGalleryCards.class.getResource("/images/scenery/1.png").toExternalForm());
        RXClipPathImageView view = new RXClipPathImageView(image);
        view.setClipSvg(RXClipPathImageView.SHAPE_SHIELD);
        view.setPrefSize(260, 180);
        view.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return view;
    }

    private static Node buildRXDigit() {
        int[] values = {1, 2, 0, 8};
        HBox readout = new HBox(4.0);
        readout.setAlignment(Pos.CENTER);
        for (int i = 0; i < values.length; i++) {
            if (i == 2) {
                Label colon = new Label(":");
                colon.setStyle("-fx-font-size: 28px; -fx-font-weight: bold;");
                readout.getChildren().add(colon);
            }
            RXDigit glyph = new RXDigit(values[i]);
            glyph.setPrefSize(30.0, 60.0);
            readout.getChildren().add(glyph);
        }
        readout.setMaxSize(280.0, 90.0);
        return readout;
    }

    private static Node buildRXDotPulse() {
        RXDotPulse pulse = new RXDotPulse(RXDotPulse.AnimationMode.BOUNCE);
        pulse.setDotCount(4);
        pulse.setDotSize(12.0);
        pulse.setDotGap(8.0);
        pulse.setStyle("-rx-dot-fill: -rx-primary;");
        StackPane box = new StackPane(pulse);
        box.setMinHeight(80.0);
        box.setPrefSize(240.0, 80.0);
        box.setMaxWidth(280.0);
        return box;
    }

    private static Node buildRXAccordion() {
        RXTitledPane general = new RXTitledPane("General", new TextField("Workspace name"));
        general.setHeaderTrailing(new Button("Edit"));
        general.setExpanded(true);
        RXTitledPane members = new RXTitledPane("Members", new Label("3 members"));
        RXTitledPane billing = new RXTitledPane("Billing", new Label("Free plan"));
        return new RXAccordion(general, members, billing);
    }

    private static Node buildRXDrawerPane() {
        RXDrawerPane drawer = new RXDrawerPane();
        drawer.setSide(Side.RIGHT);
        drawer.setDrawerMode(RXDrawerPane.DrawerMode.PUSH);
        drawer.setPrefDrawerWidth(140.0);
        drawer.setBackdropVisible(false);

        Button toggle = new Button("Toggle drawer");
        toggle.setOnAction(e -> drawer.toggle());
        Label heading = new Label("Main content");
        VBox main = new VBox(10.0, heading, toggle);
        main.setAlignment(Pos.CENTER);
        main.setPadding(new Insets(12.0));
        drawer.setContent(main);

        Label title = new Label("Edit item");
        Button close = new Button("Close");
        close.setOnAction(e -> drawer.close());
        VBox panel = new VBox(8.0, title, new TextField("Name"), new TextField("Email"), close);
        panel.setPadding(new Insets(12.0));
        drawer.setDrawerContent(panel);

        drawer.show();
        drawer.setPrefSize(300.0, 200.0);
        drawer.setMaxSize(300.0, 200.0);
        return drawer;
    }

    private static Node buildRXDualPane() {
        Label kpiCaption = new Label("Monthly revenue");
        Label kpiValue = new Label("$48,250");
        Label kpiDelta = new Label("+12.4% vs last month");
        Button viewDetails = new Button("View breakdown");
        VBox first = new VBox(8.0, kpiCaption, kpiValue, kpiDelta, viewDetails);
        first.setAlignment(Pos.CENTER);

        Label detailTitle = new Label("Revenue breakdown");
        Label detailLine1 = new Label("Subscriptions   $31,400");
        Label detailLine2 = new Label("One-time         $11,850");
        Label detailLine3 = new Label("Add-ons           $5,000");
        Button back = new Button("Back to summary");
        VBox second = new VBox(6.0, detailTitle, detailLine1, detailLine2, detailLine3, back);
        second.setAlignment(Pos.CENTER);

        RXDualPane pane = new RXDualPane(first, second);
        viewDetails.setOnAction(e -> pane.setShowingSecond(true));
        back.setOnAction(e -> pane.setShowingSecond(false));
        first.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> pane.setShowingSecond(true));
        second.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> pane.setShowingSecond(false));
        pane.setAnimation(new AnimFlip());
        pane.setAnimationDuration(Duration.millis(500.0));
        pane.setPrefSize(280.0, 200.0);
        pane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return pane;
    }

    private static Node buildRXFillButton() {
        RXFillButton button = new RXFillButton("Deploy to production");
        Region icon = new Region();
        icon.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        icon.setStyle("-fx-min-width: 14px; -fx-min-height: 14px; -fx-pref-width: 14px; -fx-pref-height: 14px;"
                + " -fx-background-color: -fx-text-base-color; -fx-shape: \"M2 8 L14 8 M8 2 L8 14\";");
        button.setGraphic(icon);
        button.setFillAnimation(FillAnimation.CENTER_OUT);
        button.setFillCornerRadius(new CornerRadii(6.0));
        button.setStyle("-fx-background-radius: 6px; -fx-border-radius: 6px;");
        button.setAlignment(Pos.CENTER);
        return button;
    }

    private static Node buildRXFillLabel() {
        FlowPane tags = new FlowPane(8.0, 8.0);
        tags.setAlignment(Pos.CENTER);
        tags.setPadding(new Insets(12.0));
        tags.setPrefWrapLength(280.0);
        tags.setMaxWidth(280.0);
        String[] texts = {"JavaFX", "Animation", "Open Source", "RXControls"};
        FillAnimation[] sweeps = {
            FillAnimation.LEFT_TO_RIGHT,
            FillAnimation.CENTER_OUT,
            FillAnimation.CIRCLE,
            FillAnimation.EDGES_IN
        };
        for (int i = 0; i < texts.length; i++) {
            RXFillLabel tag = new RXFillLabel(texts[i]);
            tag.setFillAnimation(sweeps[i]);
            tag.setFillCornerRadius(new CornerRadii(12.0));
            // The ring is a border, not a background layer: -rx-primary-bg is translucent on
            // dark AtlantaFX themes and would let a primary layer beneath show through.
            tag.setStyle("-fx-padding: 6 14 6 14; -fx-background-color: -rx-primary-bg; -fx-background-radius: 12; "
                    + "-fx-border-color: -rx-primary; -fx-border-radius: 12;");
            tags.getChildren().add(tag);
        }
        return tags;
    }

    private static Node buildRXFloatingActionButton() {
        RXFloatingActionButton fab =
                new RXFloatingActionButton(fabIcon("M8 2 H11 V8 H17 V11 H11 V17 H8 V11 H2 V8 H8 Z"));
        fab.setAccessibleText("Create");
        return fab;
    }

    private static Node buildRXDecimalField() {
        RXDecimalField field = new RXDecimalField(new BigDecimal("1234567.89"));
        field.setNumberFormat(NumberFormat.getNumberInstance(Locale.US));
        field.setPrefColumnCount(14);
        Label badge = new Label("$");
        badge.getStyleClass().add("slot-badge");
        field.getStyleClass().add("addon-leading");
        field.setLeading(badge);
        field.setAlignment(Pos.CENTER_RIGHT);
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXFormPane() {
        RXFormItem name = new RXFormItem("Name", new RXTextField("Ann Lee"));
        name.setRequired(true);
        name.setHelpText("Shown on the invoice.");
        RXFormItem email = new RXFormItem("Email", new RXTextField("ann@"));
        email.setRequired(true);
        email.getMessages().add(RXValidationMessage.error("Enter a complete address"));
        RXFormItem phone = new RXFormItem("Phone", new RXTextField("555 0123"));
        phone.getMessages().add(RXValidationMessage.warning("The area code is missing"));
        RXFormPane form = new RXFormPane(name, email, phone);
        form.setPrefWidth(280.0);
        return form;
    }

    private static Node buildRXHierarchyView() {
        TreeItem<String> root = new TreeItem<>("Company");
        for (String department : List.of("Design", "Sales", "Support")) {
            root.getChildren().add(new TreeItem<>(department));
        }
        root.getChildren().get(0).getChildren().add(new TreeItem<>("Ada"));
        root.getChildren().get(1).getChildren().addAll(List.of(new TreeItem<>("Ben"), new TreeItem<>("Cleo")));
        RXHierarchyView<String> chart = new RXHierarchyView<>(root);
        chart.setCollapsible(true);
        chart.setSiblingGap(10.0);
        chart.setBranchGap(16.0);
        chart.setLevelGap(32.0);
        root.setExpanded(true);
        root.getChildren().get(1).setExpanded(true);
        chart.getSelectionModel().select(root.getChildren().get(1));
        return chart;
    }

    private static Node buildRXHighlightTextView() {
        RXHighlightTextView view = new RXHighlightTextView(
                "JavaFX is a modern UI toolkit for desktop and rich client applications. "
                        + "It includes controls, CSS styling, property binding, and a skin "
                        + "architecture for building reusable user interface components.");
        view.getKeywords().setAll("JavaFX", "CSS", "skin", "binding");
        view.setMatchRules(RXHighlightTextView.MatchRules.LITERAL_IGNORE_CASE);
        view.setLineSpacing(6.0);
        view.setPrefWidth(280.0);
        view.setMaxWidth(Double.MAX_VALUE);
        return view;
    }

    private static Node buildRXImagePane() {
        Image image = new Image(ThemeGalleryCards.class.getResource("/images/scenery/1.png").toExternalForm());
        RXImagePane pane = new RXImagePane(image);
        pane.setImageFit(RXImageFit.COVER);
        pane.setImageRadius(16.0);
        pane.setPrefSize(280.0, 200.0);
        pane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);

        Label eyebrow = new Label("SCENERY");
        eyebrow.setStyle("-fx-text-fill: rgba(255,255,255,0.8); -fx-font-size: 10px;");
        Label title = new Label("Overlay children over an encapsulated image");
        title.setWrapText(true);
        title.setStyle("-fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold;");
        VBox caption = new VBox(4.0, eyebrow, title);
        caption.setMaxWidth(220.0);
        // Text sits straight on the photo: fixed light colors plus a shadow for contrast.
        caption.setStyle("-fx-effect: dropshadow(gaussian, rgba(0, 0, 0, 0.75), 8, 0.3, 0, 1);");

        pane.getOverlayChildren().add(caption);
        RXImagePane.setAlignment(caption, Pos.BOTTOM_LEFT);
        RXImagePane.setMargin(caption, new Insets(16.0));
        return pane;
    }

    private static Node buildRXImageView() {
        Image image = new Image(
                ThemeGalleryCards.class.getResource("/images/scenery/1.png").toExternalForm(),
                true);
        RXImageView imageView = new RXImageView(image);
        imageView.setImageFit(RXImageFit.COVER);
        imageView.setImageRadius(16.0);
        imageView.setPrefSize(280.0, 180.0);
        imageView.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return imageView;
    }

    private static Node buildRXIntegerField() {
        RXIntegerField field = new RXIntegerField(25);
        field.setPromptText("Whole numbers only");
        field.setPrefColumnCount(10);
        field.setMin(0);
        field.setMax(999);
        Label badge = new Label("#");
        badge.getStyleClass().add("slot-badge");
        Label unit = new Label("pcs");
        unit.getStyleClass().add("slot-unit");
        field.getStyleClass().addAll("addon-leading", "addon-trailing");
        field.setLeading(badge);
        field.setTrailing(unit);
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXLineButton() {
        RXLineButton button = new RXLineButton("Explore the docs");
        button.setLineAnimation(LineAnimation.UNDERLINE_LEFT_TO_RIGHT);
        button.setLineThickness(2.0);
        button.setLineGap(3.0);
        return button;
    }

    private static Node buildRXLineLabel() {
        RXLineLabel heading = new RXLineLabel("Hover this heading");
        heading.setStyle("-fx-font-size: 16px; -fx-font-weight: bold;");
        heading.setLineAnimation(LineAnimation.UNDERLINE_CENTER_OUT);
        heading.setLineThickness(2.0);

        FlowPane links = new FlowPane(16.0, 8.0);
        links.setAlignment(Pos.CENTER);
        LineAnimation[] anims = {
                LineAnimation.UNDERLINE_LEFT_TO_RIGHT,
                LineAnimation.UNDERLINE_SLIDE_UP,
                LineAnimation.TOP_BOTTOM_CENTER_OUT,
                LineAnimation.LEFT_RIGHT_CONVERGE
        };
        String[] texts = {"JavaFX", "Animation", "RXControls", "UI"};
        for (int i = 0; i < texts.length; i++) {
            RXLineLabel link = new RXLineLabel(texts[i]);
            link.setLineAnimation(anims[i]);
            link.setAnimationTrigger(RXAnimationTrigger.HOVER);
            link.setAnimationDuration(Duration.millis(220));
            links.getChildren().add(link);
        }

        VBox box = new VBox(16.0, heading, links);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private static Node buildRXLongField() {
        RXLongField field = new RXLongField(9007199254740993L);
        field.setPromptText("64-bit whole numbers");
        field.setPrefColumnCount(14);
        Label badge = new Label("#");
        badge.getStyleClass().add("slot-badge");
        Label unit = new Label("id");
        unit.getStyleClass().add("slot-unit");
        field.getStyleClass().addAll("addon-leading", "addon-trailing");
        field.setLeading(badge);
        field.setTrailing(unit);
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXLrcLineView() {
        RXLrcLineView lineView = new RXLrcLineView();
        lineView.setLyrics("""
                [00:00.80]Neon wakes above the avenue
                [00:04.50]Signals fold into the rain
                [00:08.20]Every window keeps a rhythm
                [00:12.00]Every headlight draws a lane
                [00:16.00]We move softly through the static
                """);
        lineView.setAnimated(false);
        lineView.setCurrentTime(Duration.millis(8500.0));
        lineView.setPrefSize(280.0, 88.0);
        lineView.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return lineView;
    }

    private static Node buildRXLrcView() {
        RXLrcView lrcView = new RXLrcView();
        lrcView.setLyrics("""
                [00:00.80]Neon wakes above the avenue
                [00:04.50]Signals fold into the rain
                [00:08.20]Every window keeps a rhythm
                [00:12.00]Every headlight draws a lane
                [00:16.00]We move softly through the static
                [00:20.40]Past the towers and the signs
                [00:24.30]When the final chorus rises
                [00:28.10]The city keeps the time
                """);
        lrcView.setCurrentTime(Duration.millis(12_000.0));
        lrcView.setPrefSize(280.0, 220.0);
        lrcView.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return lrcView;
    }

    private static Node buildRXMaterialDecimalField() {
        RXMaterialDecimalField field = new RXMaterialDecimalField(new BigDecimal("1234.50"));
        field.setLabelText("Amount");
        field.setNumberFormat(NumberFormat.getCurrencyInstance(Locale.US));
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXMaterialDoubleField() {
        RXMaterialDoubleField field = new RXMaterialDoubleField(0.75);
        field.setLabelText("Scale factor");
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXMaterialIntegerField() {
        RXMaterialIntegerField field = new RXMaterialIntegerField(25);
        field.setLabelText("Quantity");
        field.setMin(0);
        field.setMax(999);
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXMaterialLongField() {
        RXMaterialLongField field = new RXMaterialLongField(9007199254740993L);
        field.setLabelText("ID");
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXMaterialPasswordField() {
        RXMaterialPasswordField field = new RXMaterialPasswordField("hunter2");
        field.setLabelText("Password");
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXMaterialTextField() {
        RXMaterialTextField field = new RXMaterialTextField();
        field.setLabelText("Full name");
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXDoubleField() {
        RXDoubleField field = new RXDoubleField(42.5);
        field.setPromptText("Type a number");
        field.setMin(-100.0);
        field.setMax(100.0);
        field.setPrefColumnCount(12);
        Label unit = new Label("USD");
        unit.getStyleClass().add("slot-unit");
        field.getStyleClass().add("addon-trailing");
        field.setTrailing(unit);
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXPasswordField() {
        RXPasswordField field = new RXPasswordField("hunter2");
        field.setPromptText("Password");
        field.setMaxWidth(Double.MAX_VALUE);

        field.getStyleClass().add("addon-leading");
        field.setLeading(slotIcon("lock-glyph"));

        ToggleButton eye = new ToggleButton();
        eye.setFocusTraversable(false);
        eye.getStyleClass().add("slot-button");
        eye.setGraphic(slotGlyph("eye-glyph"));
        field.revealPasswordProperty().bind(eye.selectedProperty());
        field.setTrailing(eye);

        return field;
    }

    private static Node buildRXRadioToggleButton() {
        ToggleGroup group = new ToggleGroup();
        RXRadioToggleButton day = new RXRadioToggleButton("Day");
        RXRadioToggleButton week = new RXRadioToggleButton("Week");
        RXRadioToggleButton month = new RXRadioToggleButton("Month");
        day.setToggleGroup(group);
        week.setToggleGroup(group);
        month.setToggleGroup(group);
        day.setSelected(true);
        HBox row = new HBox(8.0, day, week, month);
        row.setAlignment(Pos.CENTER);
        row.setMaxWidth(Double.MAX_VALUE);
        return row;
    }

    private static Node buildRXReveal() {
        HBox chips = new HBox(8.0, new RXChip("Design"), new RXChip("Build"), new RXChip("Ship"));
        chips.setAlignment(Pos.CENTER);
        RXReveal reveal = new RXReveal(chips.getChildren());
        reveal.playEntrance();
        RXButton button = new RXButton("Show / hide");
        button.setOnAction(event -> reveal.toggle());
        VBox box = new VBox(14.0, chips, button);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node buildRXRipplePane() {
        Label eyebrow = new Label("NOVA TEAM");
        eyebrow.setStyle("-fx-font-size: 11px; -fx-text-fill: #0f766e; -fx-font-weight: bold;");
        Label title = new Label("Incident response");
        title.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        Label metric = new Label("Tip: click to play the ripple");
        metric.setStyle("-fx-text-fill: #475569;");
        VBox body = new VBox(8.0, eyebrow, title, metric);
        body.setAlignment(Pos.CENTER_LEFT);
        body.setStyle("-fx-padding: 18px;");
        StackPane card = new StackPane(body);
        card.setStyle("-fx-background-color: white; -fx-background-radius: 16px;");

        RXRipplePane pane = new RXRipplePane(card);
        pane.setRippleFill(Color.web("#0f766e"));
        pane.setRippleOpacity(0.18);
        pane.setRippleCentered(false);
        pane.setAlignment(Pos.CENTER);
        pane.setStyle("-fx-background-color: #e2e8f0; -fx-background-radius: 16px; -fx-border-radius: 16px;");
        pane.setPrefSize(280.0, 150.0);
        pane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return pane;
    }

    private static Node buildRXSeekBar() {
        RXSeekBar seekBar = new RXSeekBar(0.36);
        seekBar.setSecondaryProgress(0.72);
        seekBar.setPrefWidth(280.0);
        seekBar.setMaxWidth(Double.MAX_VALUE);
        StackPane box = new StackPane(seekBar);
        box.setPadding(new Insets(16.0));
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private static Node buildRXSegmentedControl() {
        RXSegmentedControl<String> control = new RXSegmentedControl<>();
        control.getItems().setAll(
                RXSegmentedItem.of("daily", "Daily"),
                RXSegmentedItem.of("weekly", "Weekly"),
                RXSegmentedItem.of("monthly", "Monthly"),
                RXSegmentedItem.of("yearly", "Yearly"));
        control.setValue("weekly");
        control.setEqualSegmentWidth(true);
        control.setMaxWidth(Double.MAX_VALUE);
        return control;
    }

    private static Node buildRXSegmentedProgressBar() {
        RXSegmentedProgressBar bar = new RXSegmentedProgressBar(0.6);
        bar.setSegmentCount(5);
        bar.setSegmentHeight(8.0);
        bar.setSegmentGap(4.0);
        bar.setPrefWidth(260.0);
        bar.setMaxWidth(Double.MAX_VALUE);
        StackPane card = new StackPane(bar);
        card.setMinHeight(40.0);
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private static Node buildRXSegmentedStepIndicator() {
        RXSegmentedStepIndicator indicator = new RXSegmentedStepIndicator(5);
        indicator.setSelectedIndex(2);
        indicator.setSegmentProgress(0.45);
        indicator.setSegmentHeight(10.0);
        indicator.setPrefWidth(280.0);
        indicator.setMaxWidth(Double.MAX_VALUE);
        StackPane card = new StackPane(indicator);
        card.setPadding(new Insets(16.0));
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private static Node buildRXSidebar() {
        RXSidebar expanded = createSidebar(RXSidebar.Mode.EXPANDED);
        RXSidebar mini = createSidebar(RXSidebar.Mode.MINI);
        HBox box = new HBox(24.0, expanded, mini);
        box.setAlignment(Pos.CENTER);
        box.setPrefHeight(460.0);
        return box;
    }

    private static RXSidebar createSidebar(RXSidebar.Mode mode) {
        RXSidebar sidebar = new RXSidebar();
        Label header = new Label(mode == RXSidebar.Mode.MINI ? "RX" : "RX App");
        header.setStyle("-fx-font-weight: bold; -fx-padding: 4 8;");
        sidebar.setHeader(header);
        RXSidebarItem dashboard = RXSidebarItem.of("Dashboard", new Circle(8, Color.web("#5b8def")));
        RXSidebarItem inbox = RXSidebarItem.of("Inbox", new Circle(8, Color.web("#3ec79b")));
        RXSidebarItem files = RXSidebarItem.of("Files", new Circle(8, Color.web("#f2a73b")));
        RXSidebarItem projects = RXSidebarItem.of("Projects", new Circle(8, Color.web("#3fb6d3")));
        RXSidebarItem archive = RXSidebarItem.of("Archive", new Circle(8, Color.web("#c27ad8")));
        sidebar.getTopItems().add(RXSidebarItem.of("Favorites", new Circle(8, Color.web("#e25c5c"))));
        sidebar.getItems().addAll(dashboard, inbox, new RXSidebarCaption("Workspace"), files, projects,
                new RXSidebarSeparator(), archive);
        RXSidebarItem settings = RXSidebarItem.action("Settings", new Circle(8, Color.web("#9b8cff")), null);
        sidebar.getBottomItems().addAll(settings, RXSidebarItem.of("Help", new Circle(8, Color.web("#8a8f99"))));
        sidebar.setFooter(new Label("v1.0"));
        sidebar.selectItem(dashboard);
        sidebar.setExpandedWidth(220.0);
        sidebar.setMiniWidth(72.0);
        sidebar.setMode(mode);
        sidebar.setAnimated(false);
        sidebar.setPrefHeight(460.0);
        return sidebar;
    }

    private static Node buildRXSpatialView() {
        RXSpatialView<Integer> plan = new RXSpatialView<>();
        for (int i = 1; i <= 200; i++) {
            plan.getItems().add(i);
        }
        // Each row starts a little further to the right than the one above it.
        plan.setItemBoundsFactory(place -> new Rectangle2D(
                (place - 1) % 20 * 92.0 + (place - 1) / 20 * 18.0, (place - 1) / 20 * 56.0, 80.0, 44.0));
        plan.setCellFactory(view -> new GallerySpatialCell());
        plan.getSelectionModel().select(1);
        plan.setPrefSize(260.0, 200.0);
        plan.setMaxSize(Double.MAX_VALUE, 200.0);
        return plan;
    }

    private static Node buildRXSpeedDial() {
        RXSpeedDialAction archive = speedDialAction("Archive", "M4 5 H16 V8 H4 Z M6 8 H14 V16 H6 Z M8 11 H12");
        RXSpeedDialAction pin = speedDialAction("Pin", "M7 3 H13 L11 8 L14 12 L10 11 L7 17 L8 11 L4 12 L7 8 Z");
        RXSpeedDialAction comment = speedDialAction("Comment", "M4 4 H16 V13 H8 L4 17 Z");
        RXSpeedDial dial = new RXSpeedDial(fabIcon("M8 2 H11 V8 H17 V11 H11 V17 H8 V11 H2 V8 H8 Z"),
                archive, pin, comment);
        dial.setLabelMode(RXSpeedDial.LabelMode.ALWAYS);
        dial.setCloseOnFocusLoss(false);
        dial.setCloseOnClickOutside(false);

        StackPane stage = new StackPane(dial);
        stage.setAlignment(Pos.BOTTOM_RIGHT);
        stage.setPadding(new Insets(42.0, 18.0, 28.0, 18.0));
        stage.setPrefSize(280.0, 230.0);
        stage.setMaxSize(280.0, 230.0);
        stage.sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene != null) {
                Platform.runLater(() -> {
                    stage.applyCss();
                    if (!dial.isShowing()) {
                        dial.show();
                    }
                });
            }
        });
        return stage;
    }

    private static RXSpeedDialAction speedDialAction(String text, String shape) {
        RXSpeedDialAction action = new RXSpeedDialAction(text, fabIcon(shape));
        action.setCloseOnAction(false);
        return action;
    }

    private static Region fabIcon(String shape) {
        Region icon = new Region();
        icon.getStyleClass().add("icon");
        icon.setMinSize(18.0, 18.0);
        icon.setPrefSize(18.0, 18.0);
        icon.setMaxSize(18.0, 18.0);
        icon.setStyle("-fx-shape: \"" + shape + "\";");
        return icon;
    }

    private static Node buildRXPlaceholder() {
        RXPlaceholder placeholder = new RXPlaceholder("No data",
                SampleIcons.icon(SampleIcons.INBOX, 48.0, "-rx-outline-variant"));
        placeholder.setDescription("Nothing to show yet.");
        placeholder.getActions().add(new Button("Reload"));
        placeholder.setPrefWidth(240.0);
        return placeholder;
    }

    private static Node buildRXStatePane() {
        RXStatePane pane = new RXStatePane();
        pane.setContent(new Label("Content behind the overlay"));
        pane.setLoadingText("Loading...");
        pane.setLoading(true);
        pane.setPrefSize(240.0, 170.0);
        pane.setMaxSize(240.0, 170.0);
        return pane;
    }

    private static Node buildRXSkeleton() {
        RXSkeleton avatar = new RXSkeleton(RXSkeleton.Variant.CIRCULAR);
        avatar.setMinSize(48.0, 48.0);
        avatar.setPrefSize(48.0, 48.0);
        avatar.setMaxSize(48.0, 48.0);

        RXSkeleton title = new RXSkeleton(RXSkeleton.Variant.ROUNDED_RECTANGLE);
        title.setPrefSize(140.0, 14.0);
        title.setMaxWidth(140.0);

        RXSkeleton paragraph = new RXSkeleton(RXSkeleton.Variant.TEXT);
        paragraph.setLineCount(3);
        paragraph.setLineHeight(10.0);
        paragraph.setLineSpacing(7.0);
        paragraph.setLastLineFillPercent(60.0);
        paragraph.setMaxWidth(Double.MAX_VALUE);

        VBox textColumn = new VBox(8.0, title, paragraph);
        HBox.setHgrow(textColumn, Priority.ALWAYS);

        HBox row = new HBox(14.0, avatar, textColumn);
        row.setAlignment(Pos.TOP_LEFT);
        row.setPadding(new Insets(16.0));
        row.setPrefSize(280.0, 110.0);
        row.setMaxSize(Double.MAX_VALUE, Region.USE_PREF_SIZE);
        return row;
    }

    private static Node buildRXTextField() {
        RXTextField field = new RXTextField("Search query");
        field.setPromptText("Search...");
        field.setMaxWidth(Double.MAX_VALUE);

        field.getStyleClass().add("addon-leading");
        field.setLeading(slotIcon("search-glyph"));

        Button clear = new Button();
        clear.setFocusTraversable(false);
        clear.getStyleClass().add("slot-button");
        clear.setGraphic(slotGlyph("clear-glyph"));
        clear.setOnAction(e -> field.clear());
        field.setTrailing(clear);

        return field;
    }

    private static StackPane slotIcon(String glyphClass) {
        StackPane icon = new StackPane(slotGlyph(glyphClass));
        icon.getStyleClass().add("slot-icon");
        return icon;
    }

    private static Region slotGlyph(String glyphClass) {
        Region glyph = new Region();
        glyph.getStyleClass().addAll("glyph", glyphClass);
        RXSizing.lockToPrefSize(glyph);
        glyph.setMouseTransparent(true);
        return glyph;
    }

    private static Node buildRXTextView() {
        RXTextView textView = new RXTextView(
                "RXTextView is a non-editable, wrapping block of text the user can select and copy. "
                        + "Drag to select, double-click a word, then press Ctrl or Cmd + C to copy.");
        textView.setLineSpacing(6.0);
        textView.setTextAlignment(TextAlignment.LEFT);
        textView.setSelectionFill(Color.web("#0078d7"));
        textView.setSelectedTextFill(Color.WHITE);
        textView.selectRange(0, 11);
        textView.setPrefWidth(280.0);
        textView.setMaxWidth(Double.MAX_VALUE);
        return textView;
    }

    private static Node buildRXBBCodeView() {
        RXBBCodeView view = new RXBBCodeView("""
                [quote=Mina]Is the [b]new release[/b] out?[/quote]
                Yes, see the [url=https://example.com/notes]release notes[/url].
                [list]
                [*]Lists can be [color=#f97316]colored[/color]
                [*]Quotes can be [i]nested[/i]
                [/list]""");
        view.setPrefWidth(280.0);
        view.setMaxWidth(Double.MAX_VALUE);
        return view;
    }

    private static Node buildRXTimelineView() {
        RXTimelineItem placed = new RXTimelineItem("Placed");
        placed.setDescription("Order created.");
        placed.setType(Type.PRIMARY);
        placed.setOppositeContent(new Label("09:24"));
        RXTimelineItem paid = new RXTimelineItem("Paid");
        paid.setDescription("Payment confirmed.");
        paid.setType(Type.SUCCESS);
        paid.setOppositeContent(new Label("09:31"));
        RXTimelineItem stock = new RXTimelineItem("Low stock");
        stock.setDescription("One SKU low.");
        stock.setType(Type.WARNING);
        RXTimelineItem delayed = new RXTimelineItem("Delayed");
        delayed.setDescription("Hub closed.");
        delayed.setType(Type.DANGER);
        delayed.setOppositeContent(new Label("08:40"));
        RXTimelineItem notified = new RXTimelineItem("Notified");
        notified.setDescription("Email sent.");
        notified.setType(Type.INFO);
        notified.setOppositeContent(new Label("19:15"));
        RXTimelineView timeline = new RXTimelineView(placed, paid, stock, delayed, notified);
        timeline.setOppositeContentVisible(true);
        timeline.setPrefSize(300.0, 320.0);
        timeline.setMaxWidth(Double.MAX_VALUE);
        return timeline;
    }

    private static Node buildRXTimelineViewHorizontal() {
        RXTimelineItem intake = new RXTimelineItem("Intake");
        intake.setDescription("Request logged");
        intake.setType(Type.PRIMARY);
        intake.setOppositeContent(new Label("09:00"));

        RXTimelineItem design = new RXTimelineItem("Design");
        design.setDescription("Wireframe approved");
        design.setType(Type.SUCCESS);
        design.setOppositeContent(new Label("10:15"));

        RXTimelineItem build = new RXTimelineItem("Build");
        build.setDescription("Components wired");
        build.setType(Type.WARNING);
        build.setOppositeContent(new Label("13:40"));

        RXTimelineItem review = new RXTimelineItem("Review");
        review.setDescription("QA pass");
        review.setType(Type.INFO);
        review.setOppositeContent(new Label("16:20"));

        RXTimelineView timeline = new RXTimelineView(intake, design, build, review);
        timeline.setOrientation(Orientation.HORIZONTAL);
        timeline.setPosition(Position.ALTERNATE);
        timeline.setOppositeContentVisible(true);
        timeline.setPrefSize(640.0, 260.0);
        timeline.setMaxSize(Double.MAX_VALUE, Region.USE_PREF_SIZE);
        return timeline;
    }

    private static Node buildRXTitledPane() {
        RXSwitchButton enabled = new RXSwitchButton();
        enabled.setSelected(true);

        RXTitledPane notifications = new RXTitledPane("Notifications",
                new VBox(8.0, new Label("Email"), new TextField("me@example.com")));
        notifications.setHeaderTrailing(enabled);
        notifications.setExpanded(true);
        return notifications;
    }

    private static Node buildRXToggleButton() {
        ToggleGroup group = new ToggleGroup();
        RXToggleButton list = new RXToggleButton("List");
        RXToggleButton grid = new RXToggleButton("Grid");
        RXToggleButton gallery = new RXToggleButton("Gallery");
        for (RXToggleButton toggle : new RXToggleButton[]{list, grid, gallery}) {
            toggle.setToggleGroup(group);
        }
        list.setSelected(true);
        HBox box = new HBox(8.0, list, grid, gallery);
        box.setAlignment(Pos.CENTER);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private static Node buildRXTransitionButton() {
        RXTransitionButton button = new RXTransitionButton("Email",
                SampleIcons.icon(SampleIcons.MAIL, 16.0, "-fx-text-base-color"));
        button.setAlternateContent(new Label("hello@example.com"));
        button.setAnimation(new AnimSlide(Orientation.VERTICAL));
        return button;
    }

    private static Node buildRXTransitionLabel() {
        List<String> messages = List.of(
                "Build finished in 42 s",
                "3 new comments on your post",
                "Deploy to production succeeded",
                "Battery low: 15% remaining");
        RXTransitionLabel label = new RXTransitionLabel(messages.get(0));
        label.setAnimation(new AnimSlide(Orientation.VERTICAL));
        label.setAlignment(Pos.CENTER);
        label.setAnimationDuration(Duration.millis(450.0));
        label.setPrefSize(280.0, 56.0);
        label.setMaxSize(280.0, 56.0);
        int[] index = {0};
        Timeline ticker = new Timeline(new KeyFrame(Duration.seconds(2.2), event -> {
            index[0] = (index[0] + 1) % messages.size();
            label.setText(messages.get(index[0]));
        }));
        ticker.setCycleCount(Timeline.INDEFINITE);
        ticker.play();
        return label;
    }

    private static Node buildRXNumberFlow() {
        List<Double> amounts = List.of(998.5, 1002.25, 1240.0, 985.75);
        RXNumberFlow flow = new RXNumberFlow(amounts.get(0));
        flow.setNumberFormat(NumberFormat.getCurrencyInstance(Locale.US));
        flow.setStyle("-fx-font-size: 28px;");
        int[] index = {0};
        Timeline ticker = new Timeline(new KeyFrame(Duration.seconds(2.2), event -> {
            index[0] = (index[0] + 1) % amounts.size();
            flow.setValue(amounts.get(index[0]));
        }));
        ticker.setCycleCount(Timeline.INDEFINITE);
        ticker.play();
        return flow;
    }

    private static Node buildRXNumberSpinner() {
        RXNumberSpinner weight = new RXNumberSpinner(0, 20, 1.5);
        weight.setStep(0.25);
        weight.setNumberFormat(new DecimalFormat("0.00 kg"));
        weight.setButtonLayout(RXNumberSpinner.ButtonLayout.END_VERTICAL);
        VBox box = new VBox(12.0, new RXNumberSpinner(1, 100, 9), weight);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node buildRXTransitionPane() {
        Label heading = new Label("Step 1 — Welcome");
        heading.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
        Label body = new Label("Setting new content plays the configured page transition. Latest content wins.");
        body.setWrapText(true);
        VBox card = new VBox(8.0, heading, body);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(16.0));
        RXTransitionPane pane = new RXTransitionPane(card);
        pane.setAnimation(new AnimFade());
        pane.setAnimationDuration(Duration.millis(500.0));
        pane.setPrefSize(280.0, 200.0);
        pane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return pane;
    }

    private static Node buildRXWaveProgressIndicator() {
        RXWaveProgressIndicator indicator = new RXWaveProgressIndicator(0.65);
        indicator.setPrefSize(150.0, 150.0);
        indicator.setMaxSize(150.0, 150.0);
        indicator.setWaveAmplitude(7.0);
        return indicator;
    }

    // ==================== Inputs and selection ====================

    private static Node buildRXAutoCompleteField() {
        RXAutoCompleteField field = new RXAutoCompleteField();
        field.setPromptText("Type a fruit, e.g. \"an\"");
        field.getSuggestions().setAll("Apple", "Apricot", "Banana", "Blueberry", "Cherry",
                "Grape", "Mango", "Orange", "Peach", "Pear");
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXSearchField() {
        List<String> words = List.of("java", "javafx", "javafx css", "javadoc", "java records", "kotlin",
                "gradle", "maven", "virtual threads", "pattern matching");
        RXSearchField<String> field = new RXSearchField<>();
        field.setPromptText("Search, e.g. \"java\"");
        field.getHistory().setAll("javafx css", "gradle");
        field.setSuggestionFactory(query -> CompletableFuture.completedFuture(
                words.stream().filter(word -> word.contains(query.toLowerCase(Locale.ROOT))).toList()));
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXFileUploadView() {
        RXFileUploadView upload = new RXFileUploadView();
        upload.getItems().addAll(
                RXFileItem.uploaded("contract.pdf", 482_000L, "doc-1"),
                RXFileItem.uploaded("photo-001.jpg", 2_400_000L, "doc-2"));
        upload.setMaxWidth(Double.MAX_VALUE);
        return upload;
    }

    private static Node buildRXFilterField() {
        RXFilterField field = new RXFilterField();
        field.setPromptText("Filter, then press Down for earlier filters");
        field.getHistory().setAll("javafx css", "gradle", "virtual threads");
        field.setMaxWidth(Double.MAX_VALUE);
        return field;
    }

    private static Node buildRXCheckBox() {
        RXCheckBox email = new RXCheckBox("Email notifications");
        email.setSelected(true);
        RXCheckBox digest = new RXCheckBox("Weekly digest");
        RXCheckBox all = new RXCheckBox("Select all");
        all.setAllowIndeterminate(true);
        all.setIndeterminate(true);
        VBox box = new VBox(12.0, email, digest, all);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node buildRXRadioButton() {
        ToggleGroup group = new ToggleGroup();
        VBox box = new VBox(12.0);
        for (String method : new String[]{"Credit card", "Bank transfer", "Cash on delivery"}) {
            RXRadioButton radio = new RXRadioButton(method);
            radio.setToggleGroup(group);
            box.getChildren().add(radio);
        }
        group.selectToggle(group.getToggles().get(0));
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node buildRXSwitchButton() {
        RXSwitchButton notifications = new RXSwitchButton("Notifications");
        notifications.setSelected(true);
        RXSwitchButton wifi = new RXSwitchButton("Wi-Fi");
        VBox box = new VBox(12.0, notifications, wifi);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    private static Node buildRXSlider() {
        RXSlider slider = new RXSlider(0.0, 100.0, 60.0);
        slider.setShowTickMarks(true);
        slider.setShowTickLabels(true);
        slider.setMajorTickUnit(25.0);
        slider.setMinorTickCount(4);
        slider.setMaxWidth(Double.MAX_VALUE);
        return slider;
    }

    private static Node buildRXRangeSlider() {
        RXRangeSlider slider = new RXRangeSlider(0.0, 100.0, 30.0, 70.0);
        slider.setShowTickMarks(true);
        slider.setShowTickLabels(true);
        slider.setMajorTickUnit(25.0);
        slider.setMinorTickCount(4);
        slider.setMaxWidth(Double.MAX_VALUE);
        return slider;
    }

    private static Node buildRXSelectBox() {
        RXSelectBox<String> box = new RXSelectBox<>(FXCollections.observableArrayList(
                "Java", "Kotlin", "Scala", "Groovy", "Clojure", "Python", "Rust", "Go"));
        box.setPromptText("Choose languages");
        box.setSelectionMode(SelectionMode.MULTIPLE);
        box.getSelectionModel().select("Java");
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    // ==================== Buttons and menus ====================

    private static Node buildRXCopyButton() {
        RXCopyButton button = new RXCopyButton("Copy link");
        button.setContentFactory(() -> RXCopyButton.textContent("https://example.com/invite"));
        return button;
    }

    private static Node buildRXHoldButton() {
        RXHoldButton button = new RXHoldButton("Hold to delete");
        button.setCompletedText("Deleted");
        button.setFeedbackDuration(Duration.seconds(1.5));
        return button;
    }

    private static Node buildRXMenuButton() {
        RXMenuButton button = new RXMenuButton("Account");
        RXMenuItem signOut = RXMenuItem.of("Sign out");
        signOut.setDanger(true);
        button.getItems().addAll(RXMenuItem.of("Profile"), RXMenuItem.of("Settings"),
                RXMenuItem.separator(), signOut);
        return button;
    }

    private static Node buildRXMenuList() {
        RXMenuList list = new RXMenuList();
        RXMenuItem delete = RXMenuItem.of("Delete");
        delete.setDanger(true);
        list.getItems().addAll(RXMenuItem.header("File"), RXMenuItem.of("New file"), RXMenuItem.of("Open…"),
                RXMenuItem.of("Save"), RXMenuItem.separator(), delete);
        list.setMaxSize(220.0, Region.USE_PREF_SIZE);
        return list;
    }

    private static Node buildRXRating() {
        RXRating editable = new RXRating(3.5);
        editable.setStep(RXRating.Step.HALF);
        editable.setAccessibleText("Your rating");
        RXRating average = new RXRating(3.7);
        average.setReadOnly(true);
        average.setAccessibleText("Average rating");
        RXRating disabled = new RXRating(2.0);
        disabled.setDisable(true);
        disabled.setAccessibleText("Disabled rating");
        VBox box = new VBox(12.0, editable, average, disabled);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node buildRXReactionButton() {
        RXReactionButton like = new RXReactionButton("128");
        like.setSelected(true);
        RXReactionButton favorite = new RXReactionButton("12");
        favorite.getStyleClass().add("star");
        favorite.setBurstAnimation(BurstAnimation.SPARKLES);
        RXReactionButton bookmark = new RXReactionButton();
        bookmark.getStyleClass().add("bookmark");
        bookmark.setBurstAnimation(BurstAnimation.CONFETTI);
        bookmark.setAccessibleText("Bookmark");
        HBox row = new HBox(16.0, like, favorite, bookmark);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node buildRXTaskButton() {
        RXTaskButton save = new RXTaskButton("Save");
        save.setPendingText("Saving…");
        save.setSucceededText("Saved");
        save.setOnAction(event -> {
            RXTaskButton.Run run = save.start();
            afterWork(run::succeed);
        });
        RXTaskButton sync = new RXTaskButton("Sync");
        sync.setPendingText("Syncing…");
        sync.setFailedText("Failed");
        sync.setOnAction(event -> {
            RXTaskButton.Run run = sync.start();
            afterWork(run::fail);
        });
        HBox row = new HBox(16.0, save, sync);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    // Stands in for the callback of real work.
    private static void afterWork(Runnable outcome) {
        PauseTransition work = new PauseTransition(Duration.millis(1500.0));
        work.setOnFinished(event -> outcome.run());
        work.play();
    }

    // ==================== Overlays ====================

    private static Node buildRXBackdrop() {
        RXBackdrop backdrop = new RXBackdrop();
        backdrop.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> backdrop.hide());
        Button show = new Button("Show backdrop");
        show.setOnAction(event -> backdrop.show());
        Label hint = new Label("Click to hide");
        hint.setStyle("-fx-text-fill: white;");
        hint.setMouseTransparent(true);
        hint.visibleProperty().bind(backdrop.showingProperty());

        VBox workspace = new VBox(10.0, new Label("Workspace"), show);
        workspace.setAlignment(Pos.CENTER);
        StackPane frame = new StackPane(workspace, backdrop, hint);
        StackPane.setAlignment(hint, Pos.BOTTOM_CENTER);
        StackPane.setMargin(hint, new Insets(0.0, 0.0, 12.0, 0.0));
        frame.setPrefSize(260.0, 140.0);
        frame.setMaxSize(260.0, 140.0);
        frame.setStyle("-fx-border-color: rgba(128, 128, 128, 0.35); -fx-border-radius: 6;");
        return frame;
    }

    private static Node buildRXDialog() {
        Button open = new Button("Delete file…");
        open.setOnAction(event -> {
            RXDialog<ButtonType> dialog = new RXDialog<>();
            dialog.setContent(new RXDialogContent("Delete file?",
                    "“report.pdf” will be permanently removed."));
            dialog.getButtonTypes().setAll(ButtonType.CANCEL,
                    new ButtonType("Delete", ButtonBar.ButtonData.OK_DONE));
            dialog.show(open);
        });
        return open;
    }

    private static Node buildRXCommandPalette() {
        Label last = new Label("Nothing run yet");
        RXCommandPalette palette = new RXCommandPalette();
        for (String text : List.of("New file", "Open file", "Save", "Print")) {
            RXCommand command = new RXCommand(text, event -> last.setText("Last run: " + text));
            command.setSection("File");
            palette.getCommands().add(command);
        }
        RXCommand align = new RXCommand("Align text");
        align.setSection("Format");
        for (String text : List.of("Left", "Center", "Right")) {
            align.getChildren().add(new RXCommand(text, event -> last.setText("Last run: " + text)));
        }
        palette.getCommands().add(align);
        Button open = new Button("Open command palette");
        open.setOnAction(event -> palette.show(open));
        VBox box = new VBox(10.0, open, last);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node buildRXSnackbarHost() {
        Button show = new Button("Save file");
        show.setOnAction(event -> RXSnackbars.show(show, "File saved"));
        return show;
    }

    private static Node buildRXSkeletonPane() {
        Label loaded = new Label("Ada Lovelace\nFirst published algorithm, 1843.");
        loaded.setWrapText(true);
        RXSkeletonPane pane = new RXSkeletonPane(buildRXSkeleton(), loaded);
        CheckBox loading = new CheckBox("Loading");
        loading.selectedProperty().bindBidirectional(pane.loadingProperty());
        VBox box = new VBox(10.0, pane, loading);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    // ==================== Data views ====================

    // Two collapsible sections, the second collapsed, so both disclosure states show without a click.
    private static Node buildRXListView() {
        List<String> design = List.of("Design systems", "Layout", "Theming", "Typography");
        ObservableList<String> topics = FXCollections.observableArrayList(design);
        topics.addAll("Accessibility", "Animation", "Data visualization", "Performance");
        RXListView<String> list = new RXListView<>(topics);
        list.setSectionKeyFactory(topic -> design.contains(topic) ? "Design" : "Engineering");
        list.setCollapsibleSections(true);
        list.setSectionExpanded("Engineering", false);
        list.getSelectionModel().select(1);
        list.setPrefSize(260.0, 200.0);
        list.setMaxSize(Double.MAX_VALUE, 200.0);
        return list;
    }

    // A selected row, a branch with another page and one that failed, so that all row colors show.
    private static Node buildRXTreeView() {
        TreeItem<String> root = new TreeItem<>("Company");
        for (String department : List.of("Design", "Sales", "Support")) {
            root.getChildren().add(new TreeItem<>(department));
        }
        RXTreeView<String> tree = new RXTreeView<>(root);
        tree.setShowRoot(false);
        tree.setAutoLoadMore(false);
        tree.setBranchFilter(item -> item.getParent() == root);
        tree.setChildrenLoader(request -> request.getParent().getValue().equals("Sales")
                ? CompletableFuture.failedFuture(new IllegalStateException("offline"))
                : CompletableFuture.completedFuture(request.getCursor() == null
                        ? new RXTreeView.Page<>(List.of(new TreeItem<>("Ada Brooks"), new TreeItem<>("Ben Carter")), 2)
                        : new RXTreeView.Page<>(List.of(new TreeItem<>("Cleo Diaz")), null)));
        root.getChildren().get(0).setExpanded(true);
        root.getChildren().get(1).setExpanded(true);
        tree.getSelectionModel().select(1);
        tree.setPrefSize(260.0, 200.0);
        tree.setMaxSize(Double.MAX_VALUE, 200.0);
        return tree;
    }

    private static Node buildRXTileView() {
        String[] sections = {"Today", "This week", "Earlier"};
        ObservableList<String> items = FXCollections.observableArrayList();
        Map<String, String> sectionOf = new HashMap<>();
        for (int i = 1; i <= 24; i++) {
            String tile = "Tile " + i;
            items.add(tile);
            sectionOf.put(tile, sections[(i - 1) / 8]);
        }
        RXTileView<String> tiles = new RXTileView<>(items);
        tiles.setSectionKeyFactory(sectionOf::get);
        tiles.setCellFactory(view -> new GalleryTileCell());
        tiles.setPrefTileWidth(96.0);
        tiles.setPrefTileHeight(64.0);
        tiles.setHgap(10.0);
        tiles.setVgap(10.0);
        tiles.getSelectionModel().select(2);
        tiles.setPrefSize(600.0, 220.0);
        tiles.setMaxSize(Double.MAX_VALUE, 220.0);
        return tiles;
    }

    private static Node buildRXMasonryView() {
        ObservableList<Integer> notes = FXCollections.observableArrayList();
        for (int i = 1; i <= 18; i++) {
            notes.add(i);
        }
        RXMasonryView<Integer> masonry = new RXMasonryView<>(notes);
        masonry.setColumnWidth(140.0);
        masonry.setHgap(10.0);
        masonry.setVgap(10.0);
        masonry.setCellFactory(view -> new GalleryNoteCell());
        masonry.setPrefSize(600.0, 260.0);
        masonry.setMaxSize(Double.MAX_VALUE, 260.0);
        return masonry;
    }

    private static Node buildRXDashboardPane() {
        RXDashboardPane board = new RXDashboardPane();
        board.setColumnCount(4);
        board.setRowHeight(72.0);
        board.setHgap(10.0);
        board.setVgap(10.0);
        board.getCards().addAll(
                dashboardCard("revenue", "Revenue", "$48.2k", 0, 0, 2, 1),
                dashboardCard("orders", "Orders", "1,284", 2, 0, 1, 1),
                dashboardCard("visitors", "Visitors", "9.6k", 3, 0, 1, 2),
                dashboardCard("refunds", "Refunds", "12", 0, 1, 1, 1),
                dashboardCard("rating", "Rating", "4.8", 1, 1, 2, 1));
        board.setPrefWidth(600.0);
        return board;
    }

    private static RXDashboardCard dashboardCard(String id, String title, String value, int column, int row,
                                                 int columnSpan, int rowSpan) {
        Label figure = new Label(value);
        figure.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        VBox content = new VBox(2.0, new Label(title), figure);
        return new RXDashboardCard(id, content, column, row, columnSpan, rowSpan);
    }

    private static Node buildRXKanbanView() {
        RXKanbanView<String> board = new RXKanbanView<>(FXCollections.observableArrayList(
                kanbanColumn("To do", "Wire up API", "Draft docs", "Design icons"),
                kanbanColumn("Doing", "Drag and drop", "Settle animation"),
                kanbanColumn("Done", "Column model", "Virtualized viewport")));
        board.setMinColumnWidth(140.0);
        board.setColumnsJustify(RXItemsJustify.STRETCH);
        board.setPrefSize(600.0, 280.0);
        board.setMaxSize(Double.MAX_VALUE, 280.0);
        return board;
    }

    private static RXKanbanColumn<String> kanbanColumn(String title, String... cards) {
        RXKanbanColumn<String> column = new RXKanbanColumn<>(title);
        column.getCards().addAll(cards);
        return column;
    }

    private static Node buildRXTabPane() {
        RXTabPane tabs = new RXTabPane(
                RXTab.of("Overview", tabPage("Project overview and recent activity.")),
                RXTab.of("Analytics", tabPage("Traffic, conversions and retention.")),
                RXTab.of("Settings", tabPage("Members, permissions and billing.")));
        tabs.setPrefSize(600.0, 200.0);
        tabs.setMaxSize(Double.MAX_VALUE, 200.0);
        return tabs;
    }

    private static Node buildRXTableView() {
        String[][] rows = {
                {"api-gateway", "eu-west", "4.2.1", "Healthy", "212"},
                {"billing", "us-east", "2.9.0", "Degraded", "87"},
                {"catalog", "eu-west", "1.14.3", "Healthy", "164"},
                {"checkout", "ap-south", "3.0.7", "Healthy", "301"},
                {"identity", "us-east", "5.1.0", "Healthy", "143"},
                {"notifications", "eu-west", "0.9.12", "Down", "0"},
                {"search", "ap-south", "2.3.5", "Healthy", "256"},
                {"shipping", "us-east", "1.8.2", "Healthy", "98"}};
        RXTableView<String[]> table = new RXTableView<>(FXCollections.observableArrayList(rows));
        table.getColumns().add(galleryColumn("Service", 0, 120.0));
        table.getColumns().add(galleryColumn("Region", 1, 90.0));
        table.getColumns().add(galleryColumn("Version", 2, 80.0));
        table.getColumns().add(galleryColumn("Status", 3, 90.0));
        table.getColumns().add(galleryColumn("Requests / s", 4, 100.0));
        table.getColumns().get(0).setFrozenSide(RXTableColumn.FrozenSide.START);
        table.getColumns().get(1).setFlexGrow(1.0);
        table.getColumns().get(4).setSummaryFactory(services -> services.size() + " services");
        table.setSummaryRowVisible(true);
        table.setRowNumberColumnVisible(true);
        table.getSortOrder().add(table.getColumns().get(0));
        table.getSelectionModel().select(1);
        table.setPrefSize(600.0, 220.0);
        table.setMaxSize(Double.MAX_VALUE, 220.0);
        return table;
    }

    private static RXTableColumn<String[], String> galleryColumn(String text, int field, double width) {
        RXTableColumn<String[], String> column = new RXTableColumn<>(text);
        column.setCellValueFactory(features -> new SimpleStringProperty(features.getValue()[field]));
        column.setPrefWidth(width);
        return column;
    }

    private static Node tabPage(String text) {
        StackPane page = new StackPane(new Label(text));
        page.setPadding(new Insets(16.0));
        return page;
    }

    // Outlined in the theme's outline color, so the tiles read as tiles.
    private static final class GalleryTileCell extends RXTileCell<String> {

        private GalleryTileCell() {
            setAlignment(Pos.CENTER);
            setStyle("-fx-border-color: -rx-outline-variant; -fx-border-radius: 6;"
                    + " -fx-background-radius: 6;");
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            setText(empty ? null : item);
        }
    }

    private static final class GallerySpatialCell extends RXSpatialCell<Integer> {

        private GallerySpatialCell() {
            setAlignment(Pos.CENTER);
            setStyle("-fx-background-color: -fx-box-border, -fx-control-inner-background;"
                    + " -fx-background-insets: 1, 2; -fx-background-radius: 5, 4;");
        }

        @Override
        protected void updateItem(Integer place, boolean empty) {
            super.updateItem(place, empty);
            setText(empty ? null : "Place " + place);
        }
    }

    // Line counts vary per note, so the measured heights make a real masonry.
    private static final class GalleryNoteCell extends RXMasonryCell<Integer> {

        private static final String BASE_STYLE = "-fx-text-fill: white; -fx-padding: 10;";

        private GalleryNoteCell() {
            setAlignment(Pos.TOP_LEFT);
            setWrapText(true);
            setStyle(BASE_STYLE);
        }

        @Override
        protected void updateItem(Integer item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setStyle(BASE_STYLE);
            } else {
                setText("Note " + item + "\n" + "Lorem ipsum dolor sit amet.\n".repeat(item % 4));
                double hue = (item * 37.0) % 360.0;
                setStyle(BASE_STYLE + " -fx-background-color: hsb(" + hue + ", 55%, 70%);"
                        + " -fx-background-radius: 8;");
            }
        }
    }
}
