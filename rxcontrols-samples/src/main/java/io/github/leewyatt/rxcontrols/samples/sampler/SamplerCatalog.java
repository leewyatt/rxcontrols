package io.github.leewyatt.rxcontrols.samples.sampler;

import io.github.leewyatt.rxcontrols.RXAccordion;
import io.github.leewyatt.rxcontrols.RXAudioSpectrum;
import io.github.leewyatt.rxcontrols.RXAutoCompleteField;
import io.github.leewyatt.rxcontrols.RXAutoCompletion;
import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXBBCodeView;
import io.github.leewyatt.rxcontrols.RXBackdrop;
import io.github.leewyatt.rxcontrols.RXBadge;
import io.github.leewyatt.rxcontrols.RXBarSpinner;
import io.github.leewyatt.rxcontrols.RXBorderBeam;
import io.github.leewyatt.rxcontrols.RXBreadcrumbBar;
import io.github.leewyatt.rxcontrols.RXBursts;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXCalendarView;
import io.github.leewyatt.rxcontrols.RXCarousel;
import io.github.leewyatt.rxcontrols.RXCascader;
import io.github.leewyatt.rxcontrols.RXColorPicker;
import io.github.leewyatt.rxcontrols.RXColorView;
import io.github.leewyatt.rxcontrols.RXCascaderView;
import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXChip;
import io.github.leewyatt.rxcontrols.RXChipInput;
import io.github.leewyatt.rxcontrols.RXChipSet;
import io.github.leewyatt.rxcontrols.RXCircularProgressIndicator;
import io.github.leewyatt.rxcontrols.RXClipPathImageView;
import io.github.leewyatt.rxcontrols.RXCommandPalette;
import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.RXDatePicker;
import io.github.leewyatt.rxcontrols.RXDateRangePicker;
import io.github.leewyatt.rxcontrols.RXDateRangeView;
import io.github.leewyatt.rxcontrols.RXDateTimePicker;
import io.github.leewyatt.rxcontrols.RXDateTimeRangePicker;
import io.github.leewyatt.rxcontrols.RXDateTimeView;
import io.github.leewyatt.rxcontrols.RXDecimalField;
import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXDigit;
import io.github.leewyatt.rxcontrols.RXDotPulse;
import io.github.leewyatt.rxcontrols.RXDoubleField;
import io.github.leewyatt.rxcontrols.RXDrawerPane;
import io.github.leewyatt.rxcontrols.RXDualPane;
import io.github.leewyatt.rxcontrols.RXFileUploadView;
import io.github.leewyatt.rxcontrols.RXFillButton;
import io.github.leewyatt.rxcontrols.RXFillLabel;
import io.github.leewyatt.rxcontrols.RXFilterField;
import io.github.leewyatt.rxcontrols.RXHierarchyView;
import io.github.leewyatt.rxcontrols.RXHighlightTextView;
import io.github.leewyatt.rxcontrols.RXHoldButton;
import io.github.leewyatt.rxcontrols.RXImagePane;
import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.RXIntegerField;
import io.github.leewyatt.rxcontrols.RXKanbanView;
import io.github.leewyatt.rxcontrols.RXLineButton;
import io.github.leewyatt.rxcontrols.RXLineLabel;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXLongField;
import io.github.leewyatt.rxcontrols.RXLrcLineView;
import io.github.leewyatt.rxcontrols.RXLrcView;
import io.github.leewyatt.rxcontrols.RXMasonryView;
import io.github.leewyatt.rxcontrols.RXMaterialDecimalField;
import io.github.leewyatt.rxcontrols.RXMaterialDoubleField;
import io.github.leewyatt.rxcontrols.RXMaterialIntegerField;
import io.github.leewyatt.rxcontrols.RXMaterialLongField;
import io.github.leewyatt.rxcontrols.RXMaterialPasswordField;
import io.github.leewyatt.rxcontrols.RXMaterialTextField;
import io.github.leewyatt.rxcontrols.RXMenuButton;
import io.github.leewyatt.rxcontrols.RXMonthPicker;
import io.github.leewyatt.rxcontrols.RXMonthRangePicker;
import io.github.leewyatt.rxcontrols.RXMonthRangeView;
import io.github.leewyatt.rxcontrols.RXMonthView;
import io.github.leewyatt.rxcontrols.RXNumberFlow;
import io.github.leewyatt.rxcontrols.RXNumberSpinner;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXPagedPane;
import io.github.leewyatt.rxcontrols.RXPagination;
import io.github.leewyatt.rxcontrols.RXPasswordField;
import io.github.leewyatt.rxcontrols.RXPlaceholder;
import io.github.leewyatt.rxcontrols.RXPopover;
import io.github.leewyatt.rxcontrols.RXQuarterPicker;
import io.github.leewyatt.rxcontrols.RXQuarterRangePicker;
import io.github.leewyatt.rxcontrols.RXQuarterRangeView;
import io.github.leewyatt.rxcontrols.RXQuarterView;
import io.github.leewyatt.rxcontrols.RXRadioButton;
import io.github.leewyatt.rxcontrols.RXRangeSlider;
import io.github.leewyatt.rxcontrols.RXRating;
import io.github.leewyatt.rxcontrols.RXReactionButton;
import io.github.leewyatt.rxcontrols.RXReveal;
import io.github.leewyatt.rxcontrols.RXRibbonBadge;
import io.github.leewyatt.rxcontrols.RXRipplePane;
import io.github.leewyatt.rxcontrols.RXSearchField;
import io.github.leewyatt.rxcontrols.RXSeekBar;
import io.github.leewyatt.rxcontrols.RXSegmentedControl;
import io.github.leewyatt.rxcontrols.RXSegmentedProgressBar;
import io.github.leewyatt.rxcontrols.RXSegmentedStepIndicator;
import io.github.leewyatt.rxcontrols.RXSelectBox;
import io.github.leewyatt.rxcontrols.RXNavigationMenu;
import io.github.leewyatt.rxcontrols.RXSidebar;
import io.github.leewyatt.rxcontrols.RXSkeleton;
import io.github.leewyatt.rxcontrols.RXSlider;
import io.github.leewyatt.rxcontrols.RXSmoothScroller;
import io.github.leewyatt.rxcontrols.RXSnackbarHost;
import io.github.leewyatt.rxcontrols.RXSpatialView;
import io.github.leewyatt.rxcontrols.RXSpeedDial;
import io.github.leewyatt.rxcontrols.RXStatePane;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import io.github.leewyatt.rxcontrols.RXStepper;
import io.github.leewyatt.rxcontrols.RXTabPane;
import io.github.leewyatt.rxcontrols.RXTableView;
import io.github.leewyatt.rxcontrols.RXTaskButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.RXTextView;
import io.github.leewyatt.rxcontrols.RXTileView;
import io.github.leewyatt.rxcontrols.RXTimePicker;
import io.github.leewyatt.rxcontrols.RXTimeRangePicker;
import io.github.leewyatt.rxcontrols.RXTimeView;
import io.github.leewyatt.rxcontrols.RXTimelineView;
import io.github.leewyatt.rxcontrols.RXTitledPane;
import io.github.leewyatt.rxcontrols.RXToggleButton;
import io.github.leewyatt.rxcontrols.RXTour;
import io.github.leewyatt.rxcontrols.RXTransferView;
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
import io.github.leewyatt.rxcontrols.RXYearRangePicker;
import io.github.leewyatt.rxcontrols.RXYearRangeView;
import io.github.leewyatt.rxcontrols.RXYearView;
import io.github.leewyatt.rxcontrols.RXZoomNavigator;
import io.github.leewyatt.rxcontrols.RXZoomPane;
import io.github.leewyatt.rxcontrols.chart.RXBulletChart;
import io.github.leewyatt.rxcontrols.chart.RXCartesianChart;
import io.github.leewyatt.rxcontrols.chart.RXChordChart;
import io.github.leewyatt.rxcontrols.chart.RXDonutChart;
import io.github.leewyatt.rxcontrols.chart.RXFunnelChart;
import io.github.leewyatt.rxcontrols.chart.RXGauge;
import io.github.leewyatt.rxcontrols.chart.RXHeatmapChart;
import io.github.leewyatt.rxcontrols.chart.RXRadarChart;
import io.github.leewyatt.rxcontrols.chart.RXRadialBarChart;
import io.github.leewyatt.rxcontrols.chart.RXRoseChart;
import io.github.leewyatt.rxcontrols.chart.RXSankeyChart;
import io.github.leewyatt.rxcontrols.chart.RXSparkline;
import io.github.leewyatt.rxcontrols.chart.RXStreamChart;
import io.github.leewyatt.rxcontrols.chart.RXTreemapChart;
import io.github.leewyatt.rxcontrols.layout.RXBox;
import io.github.leewyatt.rxcontrols.layout.RXFlowPane;
import io.github.leewyatt.rxcontrols.layout.RXDashboardPane;
import io.github.leewyatt.rxcontrols.layout.RXFormPane;
import io.github.leewyatt.rxcontrols.layout.RXMasonryPane;
import io.github.leewyatt.rxcontrols.layout.RXRow;
import io.github.leewyatt.rxcontrols.layout.RXTilePane;
import io.github.leewyatt.rxcontrols.samples.demo.ChartGalleryDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXAccordionDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXAutoCompleteFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXAutoCompletionDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXAvatarDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXBBCodeViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXBackdropDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXBadgeDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXBarSpinnerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXBoxDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXBorderBeamDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXBreadcrumbBarDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXBulletChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXBurstsDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXCalendarViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXCartesianChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXCascaderDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXCascaderViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXChangeTrackerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXCheckBoxDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXChipInputDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXChordChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXCircularProgressIndicatorDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXClipPathImageViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXCommandPaletteDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXCopyButtonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDatePickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDateRangePickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDateRangeViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXColorPickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXColorViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDateTimePickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDateTimeRangePickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDateTimeViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDecimalFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDialogDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDigitDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDonutChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDotPulseDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDoubleFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDrawerPaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXFileUploadViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXFillButtonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXFilterFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXFlowPaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXFormPaneContactsDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXFormPaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXFormPaneFXMLDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXFormPaneStepperDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXFunnelChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXGaugeDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXHeatmapChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXHierarchyViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXHighlightTextViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXHoldButtonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXImagePaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXImageViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXIntegerFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXDashboardPaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXKanbanViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXLineButtonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXListViewCollapsibleDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXListViewContactsDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXListViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXLongFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXLrcViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMasonryPaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMasonryPaneFXMLDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMasonryResponsiveDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMasonryViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMaterialDecimalFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMaterialDoubleFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMaterialIntegerFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMaterialLongFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMaterialPasswordFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMaterialTextFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMenuButtonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMonthPickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMonthRangePickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMonthRangeViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXMonthViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXNumberFlowDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXNumberSpinnerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXPagedPaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXPaginationDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXPasswordFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXQuarterPickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXQuarterRangePickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXQuarterRangeViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXQuarterViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRadarChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRadialBarChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRadioButtonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRangeSeriesDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRangeSliderDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRatingDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXReactionButtonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRevealDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRevealLandingPageDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRoseChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRowDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXRowFXMLDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSankeyChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSearchFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSeekBarDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSeekBarMediaDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSegmentedControlDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSegmentedProgressBarDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSegmentedStepIndicatorDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXNavigationMenuDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSidebarDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSkeletonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSliderDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSmoothScrollerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSnackbarHostDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSparklineDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSpatialViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSpeedDialDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXStatePaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXStreamChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXSwitchButtonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXStepperDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTabPaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTableViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTaskButtonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTextFieldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTextViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTilePaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTileViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTimePickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTimeRangePickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTimeViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTimelineViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTitledPaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTourDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTransferViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTransitionButtonDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTreemapChartDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTreeShowingPropertyDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXTreeViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXWaterfallSeriesDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXWaveProgressIndicatorDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXWeekPickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXWeekRangePickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXWeekRangeViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXWeekViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXYearPickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXYearRangePickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXYearRangeViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXYearViewDemo;
import io.github.leewyatt.rxcontrols.samples.demo.RXZoomPaneDemo;
import io.github.leewyatt.rxcontrols.samples.demo.carousel.AutoPlayProgressDemo;
import io.github.leewyatt.rxcontrols.samples.demo.carousel.CarouselAppDemo;
import io.github.leewyatt.rxcontrols.samples.demo.carousel.CustomNavigatorDemo;
import io.github.leewyatt.rxcontrols.samples.demo.carousel.ImageCarouselDemo;
import io.github.leewyatt.rxcontrols.samples.demo.carousel.LifecycleEventDemo;
import io.github.leewyatt.rxcontrols.samples.demo.carousel.SegmentedProgressNavigatorDemo;
import io.github.leewyatt.rxcontrols.samples.demo.carousel.SimpleAppDemo;
import io.github.leewyatt.rxcontrols.samples.demo.carousel.SimpleDemo;
import io.github.leewyatt.rxcontrols.samples.demo.spatial.RpgWorldDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.AutoCompleteDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.AutoRefreshDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.AutoSaveDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.ComponentCommunicationDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.DownloadProgressDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.MessageBusDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.ProductFilterDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.ProfileFallbackDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.RaceConditionDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.SearchDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.SignUpFormDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.SubmitDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.TagPickerDemo;
import io.github.leewyatt.rxcontrols.samples.demo.stream.ThrottleDemo;
import io.github.leewyatt.rxcontrols.samples.demo.validation.NativeControlsFxmlDemo;
import io.github.leewyatt.rxcontrols.samples.demo.validation.PasswordChecklistDemo;
import io.github.leewyatt.rxcontrols.samples.demo.validation.SignUpDemo;
import io.github.leewyatt.rxcontrols.samples.demo.validation.UsernameLookupDemo;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.MaterialNumberFieldSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.NumberFieldSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXAccordionSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXAudioSpectrumSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXAutoCompleteFieldSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXAutoCompletionSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXAvatarSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXBBCodeViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXBackdropSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXBadgeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXBarSpinnerSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXBorderBeamSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXBoxSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXBreadcrumbBarSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXBulletChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXBurstsSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXCarouselSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXCartesianChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXCascaderSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXCascaderViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXChangeTrackerSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXCheckBoxSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXChipInputSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXChipSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXChipSetSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXChordChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXCircularProgressIndicatorSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXClipPathImageViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXCommandPaletteSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXCopyButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDashboardPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDateRangeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDateSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDateTimeRangeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDateTimeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDialogSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDigitSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDonutChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDotPulseSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDrawerPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXDualPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXFileUploadViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXFillButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXFillLabelSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXFilterFieldSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXFlowPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXFormPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXFunnelChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXGaugeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXHeatmapChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXHierarchyViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXHighlightTextViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXHoldButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXImagePaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXImageViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXKanbanViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXLineButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXLineLabelSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXListViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXLrcLineViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXLrcViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXMasonryPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXMasonryViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXMaterialPasswordFieldSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXMaterialTextFieldSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXMenuButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXMonthRangeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXMonthSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXNumberFlowSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXNumberSpinnerSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXOverlayPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXPagedPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXPaginationSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXPasswordFieldSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXPlaceholderSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXPopoverSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXQuarterRangeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXQuarterSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXRadarChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXRadialBarChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXRadioButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXRangeSliderSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXColorSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXRatingSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXReactionButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXRevealSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXRibbonBadgeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXRipplePaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXRoseChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXRowSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSankeyChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSearchFieldSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSeekBarSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSegmentedControlSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSegmentedProgressBarSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSegmentedStepIndicatorSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSelectBoxSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXNavigationMenuSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSidebarSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSkeletonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSliderSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSmoothScrollerSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSnackbarHostSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSparklineSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSpatialViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSpeedDialSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXStatePaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXStreamChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXStreamsSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXSwitchButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXStepperSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTabPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTableViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTaskButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTextFieldSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTextViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTilePaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTileViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTimeRangeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTimeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTimelineViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTitledPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXToggleButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTourSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTransferViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTransitionButtonSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTransitionLabelSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTransitionPaneSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTreemapChartSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTreeShowingPropertySamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXTreeViewSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXValidatorSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXWaveProgressIndicatorSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXWeekRangeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXWeekSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXYearRangeSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXYearSamples;
import io.github.leewyatt.rxcontrols.samples.sampler.pages.RXZoomPaneSamples;
import io.github.leewyatt.rxcontrols.samples.showcase.RXAccordionShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXAudioSpectrumShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXAutoCompleteFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXAutoCompletionShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXAvatarShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXBBCodeViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXBackdropShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXBadgeShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXBarSpinnerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXBoxShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXBorderBeamShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXBreadcrumbBarShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXBulletChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXBurstsShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXCalendarViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXCarouselShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXCartesianChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXCascaderLazyShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXCascaderShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXCascaderViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXCheckBoxShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXChipInputShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXChipSetShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXChipShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXChordChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXCircularProgressIndicatorShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXClipPathImageViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXCommandPaletteShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXCopyButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDatePickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDateRangePickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDateRangeViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDateTimePickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDateTimeRangePickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDateTimeViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDecimalFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDialogShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDigitShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDonutChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDotPulseShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDoubleFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDrawerPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDualPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXFileUploadViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXFillButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXFillLabelShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXFilterFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXFlowPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXFormPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXFunnelChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXGaugeShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXHeatmapChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXHierarchyViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXHighlightTextViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXHoldButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXImagePaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXImageViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXIntegerFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXDashboardPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXKanbanViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXLineButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXLineLabelShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXListViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXLongFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXLrcLineViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXLrcViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMasonryPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMasonryViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMaterialDecimalFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMaterialDoubleFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMaterialIntegerFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMaterialLongFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMaterialPasswordFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMaterialTextFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMenuButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMonthPickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMonthRangePickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMonthRangeViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXMonthViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXNumberFlowShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXNumberSpinnerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXPagedPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXPaginationShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXPlaceholderShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXPopoverShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXQuarterPickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXQuarterRangePickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXQuarterRangeViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXQuarterViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXRadarChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXRadialBarChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXRadioButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXRangeSliderShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXColorPickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXColorViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXRatingShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXReactionButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXRevealShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXRibbonBadgeShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXRipplePaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXRoseChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXRowShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSankeyChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSearchFieldShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSeekBarShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSegmentedControlShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSegmentedProgressBarShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSegmentedStepIndicatorShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSelectBoxShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXNavigationMenuShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSidebarShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSkeletonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSliderShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSmoothScrollerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSnackbarHostShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSparklineShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSpatialViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSpeedDialShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXStatePaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXStreamChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXSwitchButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXStepperShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTabPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTableViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTaskButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTextViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTilePaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTileViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTimePickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTimeRangePickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTimeViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTimelineViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTitledPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXToggleButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTourShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTransferViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTransitionButtonShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTransitionLabelShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTransitionPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTreemapChartShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXTreeViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXValidatorShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXWaveProgressIndicatorShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXWeekPickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXWeekRangePickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXWeekRangeViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXWeekViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXYearPickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXYearRangePickerShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXYearRangeViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXYearViewShowcase;
import io.github.leewyatt.rxcontrols.samples.showcase.RXZoomPaneShowcase;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import io.github.leewyatt.rxcontrols.utils.RXChangeTracker;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import javafx.application.Application;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * The sampler entries in navigation order. Every entry names its showcase and demo
 * classes directly, so a renamed or removed sample breaks the build instead of
 * silently dropping a page.
 */
final class SamplerCatalog {

    private static final Map<Locale, List<SamplerEntry>> CATALOGS = new ConcurrentHashMap<>();

    private SamplerCatalog() {
    }

    static List<SamplerEntry> entries() {
        return CATALOGS.computeIfAbsent(SamplerLanguage.current().locale, SamplerCatalog::build);
    }

    private static List<SamplerEntry> build(Locale locale) {
        List<SamplerEntry> list = new ArrayList<>();
        list.add(localized(locale, SamplerCategory.START, "Overview", "page.overview"));

        SamplerCategory c = SamplerCategory.BUTTONS;
        list.add(single(c, RXButton.class, RXButtonShowcase::new, null)
                .withSamples(RXButtonSamples::create));
        list.add(single(c, RXTransitionButton.class, RXTransitionButtonShowcase::new, RXTransitionButtonDemo.class)
                .withSamples(RXTransitionButtonSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS));
        list.add(single(c, RXLineButton.class, RXLineButtonShowcase::new, RXLineButtonDemo.class)
                .withSamples(RXLineButtonSamples::create));
        list.add(single(c, RXFillButton.class, RXFillButtonShowcase::new, RXFillButtonDemo.class)
                .withSamples(RXFillButtonSamples::create));
        list.add(single(c, RXHoldButton.class, RXHoldButtonShowcase::new, RXHoldButtonDemo.class)
                .withSamples(RXHoldButtonSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS));
        list.add(single(c, RXCopyButton.class, RXCopyButtonShowcase::new, RXCopyButtonDemo.class)
                .withSamples(RXCopyButtonSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS));
        list.add(single(c, RXTaskButton.class, RXTaskButtonShowcase::new, RXTaskButtonDemo.class)
                .withSamples(RXTaskButtonSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS));
        list.add(single(c, RXReactionButton.class, RXReactionButtonShowcase::new, RXReactionButtonDemo.class)
                .withSamples(RXReactionButtonSamples::create));
        list.add(single(c, RXToggleButton.class, RXToggleButtonShowcase::new, null)
                .withSamples(RXToggleButtonSamples::create));
        list.add(single(c, RXMenuButton.class, RXMenuButtonShowcase::new, RXMenuButtonDemo.class)
                .withSamples(RXMenuButtonSamples::create));
        list.add(single(c, RXSpeedDial.class, RXSpeedDialShowcase::new, RXSpeedDialDemo.class)
                .withSamples(RXSpeedDialSamples::create));

        c = SamplerCategory.SELECTION;
        list.add(single(c, RXCheckBox.class, RXCheckBoxShowcase::new, RXCheckBoxDemo.class)
                .withSamples(RXCheckBoxSamples::create)
                .withBadges(SamplerBadge.MATERIAL));
        list.add(single(c, RXRadioButton.class, RXRadioButtonShowcase::new, RXRadioButtonDemo.class)
                .withSamples(RXRadioButtonSamples::create)
                .withBadges(SamplerBadge.MATERIAL));
        list.add(single(c, RXSwitchButton.class, RXSwitchButtonShowcase::new, RXSwitchButtonDemo.class)
                .withSamples(RXSwitchButtonSamples::create)
                .withBadges(SamplerBadge.MATERIAL));
        list.add(single(c, RXSegmentedControl.class, RXSegmentedControlShowcase::new, RXSegmentedControlDemo.class)
                .withSamples(RXSegmentedControlSamples::create));
        list.add(single(c, RXChip.class, RXChipShowcase::new, null)
                .withSamples(RXChipSamples::create));
        list.add(single(c, RXChipSet.class, RXChipSetShowcase::new, null)
                .withSamples(RXChipSetSamples::create));
        list.add(single(c, RXSelectBox.class, RXSelectBoxShowcase::new, null)
                .withSamples(RXSelectBoxSamples::create)
                .withBadges(SamplerBadge.VIRTUALIZED));
        list.add(single(c, RXTransferView.class, RXTransferViewShowcase::new, RXTransferViewDemo.class)
                .withSamples(RXTransferViewSamples::create)
                .withBadges(SamplerBadge.VIRTUALIZED, SamplerBadge.DRAG_REORDER));
        list.add(family(c, "RXCascader",
                variant(Messages.in(locale, "variant.options"), RXCascader.class, RXCascaderShowcase::new, RXCascaderDemo.class),
                variant(Messages.in(locale, "variant.lazy"), RXCascader.class, RXCascaderLazyShowcase::new, RXCascaderDemo.class))
                .withSamples(RXCascaderSamples::create)
                .withBadges(SamplerBadge.ASYNC_LOADING));
        list.add(single(c, RXCascaderView.class, RXCascaderViewShowcase::new, RXCascaderViewDemo.class)
                .withSamples(RXCascaderViewSamples::create)
                .withBadges(SamplerBadge.ASYNC_LOADING));
        list.add(family(c, "RXColor",
                variant(Messages.in(locale, "variant.picker"), RXColorPicker.class, RXColorPickerShowcase::new, RXColorPickerDemo.class),
                variant(Messages.in(locale, "variant.view"), RXColorView.class, RXColorViewShowcase::new, RXColorViewDemo.class))
                .withSamples(RXColorSamples::create));

        c = SamplerCategory.SLIDERS;
        list.add(single(c, RXSlider.class, RXSliderShowcase::new, RXSliderDemo.class)
                .withSamples(RXSliderSamples::create)
                .withBadges(SamplerBadge.MATERIAL));
        list.add(single(c, RXRangeSlider.class, RXRangeSliderShowcase::new, RXRangeSliderDemo.class)
                .withSamples(RXRangeSliderSamples::create)
                .withBadges(SamplerBadge.MATERIAL));
        list.add(single(c, RXSeekBar.class, RXSeekBarShowcase::new,
                demo(Messages.in(locale, "demo.layers"), RXSeekBarDemo.class),
                demo(Messages.in(locale, "demo.player"), RXSeekBarMediaDemo.class))
                .withSamples(RXSeekBarSamples::create));
        list.add(single(c, RXRating.class, RXRatingShowcase::new, RXRatingDemo.class)
                .withSamples(RXRatingSamples::create));

        c = SamplerCategory.INPUT;
        list.add(single(c, RXTextField.class, null, RXTextFieldDemo.class).withSamples(RXTextFieldSamples::create));
        list.add(single(c, RXPasswordField.class, null, RXPasswordFieldDemo.class)
                .withSamples(RXPasswordFieldSamples::create));
        list.add(localized(locale, c, "NumberField", "page.numbers",
                variant("Integer", RXIntegerField.class, RXIntegerFieldShowcase::new, RXIntegerFieldDemo.class),
                variant("Long", RXLongField.class, RXLongFieldShowcase::new, RXLongFieldDemo.class),
                variant("Double", RXDoubleField.class, RXDoubleFieldShowcase::new, RXDoubleFieldDemo.class),
                variant("Decimal", RXDecimalField.class, RXDecimalFieldShowcase::new, RXDecimalFieldDemo.class))
                .withSamples(NumberFieldSamples::create));
        list.add(single(c, RXNumberSpinner.class, RXNumberSpinnerShowcase::new, RXNumberSpinnerDemo.class)
                .withSamples(RXNumberSpinnerSamples::create));
        list.add(single(c, RXMaterialTextField.class, RXMaterialTextFieldShowcase::new,
                RXMaterialTextFieldDemo.class).withSamples(RXMaterialTextFieldSamples::create)
                .withBadges(SamplerBadge.MATERIAL));
        list.add(single(c, RXMaterialPasswordField.class, RXMaterialPasswordFieldShowcase::new,
                RXMaterialPasswordFieldDemo.class).withSamples(RXMaterialPasswordFieldSamples::create)
                .withBadges(SamplerBadge.MATERIAL));
        list.add(localized(locale, c, "MaterialNumberField", "page.materialNumbers",
                variant("Integer", RXMaterialIntegerField.class, RXMaterialIntegerFieldShowcase::new,
                        RXMaterialIntegerFieldDemo.class),
                variant("Long", RXMaterialLongField.class, RXMaterialLongFieldShowcase::new,
                        RXMaterialLongFieldDemo.class),
                variant("Double", RXMaterialDoubleField.class, RXMaterialDoubleFieldShowcase::new,
                        RXMaterialDoubleFieldDemo.class),
                variant("Decimal", RXMaterialDecimalField.class, RXMaterialDecimalFieldShowcase::new,
                        RXMaterialDecimalFieldDemo.class))
                .withSamples(MaterialNumberFieldSamples::create)
                .withBadges(SamplerBadge.MATERIAL));
        list.add(single(c, RXChipInput.class, RXChipInputShowcase::new, RXChipInputDemo.class)
                .withSamples(RXChipInputSamples::create));
        list.add(single(c, RXFileUploadView.class, RXFileUploadViewShowcase::new, RXFileUploadViewDemo.class)
                .withSamples(RXFileUploadViewSamples::create)
                .withBadges(SamplerBadge.DRAG_REORDER));

        c = SamplerCategory.SEARCH;
        list.add(single(c, RXSearchField.class, RXSearchFieldShowcase::new, RXSearchFieldDemo.class)
                .withSamples(RXSearchFieldSamples::create)
                .withBadges(SamplerBadge.ASYNC_LOADING));
        list.add(single(c, RXFilterField.class, RXFilterFieldShowcase::new, RXFilterFieldDemo.class)
                .withSamples(RXFilterFieldSamples::create));
        list.add(single(c, RXAutoCompleteField.class, RXAutoCompleteFieldShowcase::new,
                RXAutoCompleteFieldDemo.class).withSamples(RXAutoCompleteFieldSamples::create));
        list.add(single(c, RXAutoCompletion.class, RXAutoCompletionShowcase::new, RXAutoCompletionDemo.class)
                .withSamples(RXAutoCompletionSamples::create));

        c = SamplerCategory.DATE_TIME;
        list.add(family(c, "RXDate",
                variant(Messages.in(locale, "variant.picker"), RXDatePicker.class, RXDatePickerShowcase::new, RXDatePickerDemo.class),
                variant(Messages.in(locale, "variant.view"), RXCalendarView.class, RXCalendarViewShowcase::new, RXCalendarViewDemo.class))
                .withSamples(RXDateSamples::create));
        list.add(family(c, "RXDateRange",
                variant(Messages.in(locale, "variant.rangePicker"), RXDateRangePicker.class, RXDateRangePickerShowcase::new,
                        RXDateRangePickerDemo.class),
                variant(Messages.in(locale, "variant.rangeView"), RXDateRangeView.class, RXDateRangeViewShowcase::new,
                        RXDateRangeViewDemo.class))
                .withSamples(RXDateRangeSamples::create));
        list.add(family(c, "RXDateTime",
                variant(Messages.in(locale, "variant.picker"), RXDateTimePicker.class, RXDateTimePickerShowcase::new,
                        RXDateTimePickerDemo.class),
                variant(Messages.in(locale, "variant.view"), RXDateTimeView.class, RXDateTimeViewShowcase::new, RXDateTimeViewDemo.class))
                .withSamples(RXDateTimeSamples::create));
        list.add(family(c, "RXDateTimeRange",
                variant(Messages.in(locale, "variant.rangePicker"), RXDateTimeRangePicker.class, RXDateTimeRangePickerShowcase::new,
                        RXDateTimeRangePickerDemo.class))
                .withSamples(RXDateTimeRangeSamples::create));
        list.add(family(c, "RXTime",
                variant(Messages.in(locale, "variant.picker"), RXTimePicker.class, RXTimePickerShowcase::new, RXTimePickerDemo.class),
                variant(Messages.in(locale, "variant.view"), RXTimeView.class, RXTimeViewShowcase::new, RXTimeViewDemo.class))
                .withSamples(RXTimeSamples::create));
        list.add(family(c, "RXTimeRange",
                variant(Messages.in(locale, "variant.rangePicker"), RXTimeRangePicker.class, RXTimeRangePickerShowcase::new,
                        RXTimeRangePickerDemo.class))
                .withSamples(RXTimeRangeSamples::create));
        list.add(family(c, "RXWeek",
                variant(Messages.in(locale, "variant.picker"), RXWeekPicker.class, RXWeekPickerShowcase::new, RXWeekPickerDemo.class),
                variant(Messages.in(locale, "variant.view"), RXWeekView.class, RXWeekViewShowcase::new, RXWeekViewDemo.class))
                .withSamples(RXWeekSamples::create));
        list.add(family(c, "RXWeekRange",
                variant(Messages.in(locale, "variant.rangePicker"), RXWeekRangePicker.class, RXWeekRangePickerShowcase::new,
                        RXWeekRangePickerDemo.class),
                variant(Messages.in(locale, "variant.rangeView"), RXWeekRangeView.class, RXWeekRangeViewShowcase::new,
                        RXWeekRangeViewDemo.class))
                .withSamples(RXWeekRangeSamples::create));
        list.add(family(c, "RXMonth",
                variant(Messages.in(locale, "variant.picker"), RXMonthPicker.class, RXMonthPickerShowcase::new, RXMonthPickerDemo.class),
                variant(Messages.in(locale, "variant.view"), RXMonthView.class, RXMonthViewShowcase::new, RXMonthViewDemo.class))
                .withSamples(RXMonthSamples::create));
        list.add(family(c, "RXMonthRange",
                variant(Messages.in(locale, "variant.rangePicker"), RXMonthRangePicker.class, RXMonthRangePickerShowcase::new,
                        RXMonthRangePickerDemo.class),
                variant(Messages.in(locale, "variant.rangeView"), RXMonthRangeView.class, RXMonthRangeViewShowcase::new,
                        RXMonthRangeViewDemo.class))
                .withSamples(RXMonthRangeSamples::create));
        list.add(family(c, "RXQuarter",
                variant(Messages.in(locale, "variant.picker"), RXQuarterPicker.class, RXQuarterPickerShowcase::new, RXQuarterPickerDemo.class),
                variant(Messages.in(locale, "variant.view"), RXQuarterView.class, RXQuarterViewShowcase::new, RXQuarterViewDemo.class))
                .withSamples(RXQuarterSamples::create));
        list.add(family(c, "RXQuarterRange",
                variant(Messages.in(locale, "variant.rangePicker"), RXQuarterRangePicker.class, RXQuarterRangePickerShowcase::new,
                        RXQuarterRangePickerDemo.class),
                variant(Messages.in(locale, "variant.rangeView"), RXQuarterRangeView.class, RXQuarterRangeViewShowcase::new,
                        RXQuarterRangeViewDemo.class))
                .withSamples(RXQuarterRangeSamples::create));
        list.add(family(c, "RXYear",
                variant(Messages.in(locale, "variant.picker"), RXYearPicker.class, RXYearPickerShowcase::new, RXYearPickerDemo.class),
                variant(Messages.in(locale, "variant.view"), RXYearView.class, RXYearViewShowcase::new, RXYearViewDemo.class))
                .withSamples(RXYearSamples::create));
        list.add(family(c, "RXYearRange",
                variant(Messages.in(locale, "variant.rangePicker"), RXYearRangePicker.class, RXYearRangePickerShowcase::new,
                        RXYearRangePickerDemo.class),
                variant(Messages.in(locale, "variant.rangeView"), RXYearRangeView.class, RXYearRangeViewShowcase::new,
                        RXYearRangeViewDemo.class))
                .withSamples(RXYearRangeSamples::create));

        c = SamplerCategory.DATA_VIEWS;
        list.add(single(c, RXListView.class, RXListViewShowcase::new,
                demo(Messages.in(locale, "demo.interests"), RXListViewDemo.class),
                demo(Messages.in(locale, "demo.contacts"), RXListViewContactsDemo.class),
                demo(Messages.in(locale, "demo.sections"), RXListViewCollapsibleDemo.class))
                .withSamples(RXListViewSamples::create)
                .withBadges(SamplerBadge.VIRTUALIZED));
        list.add(single(c, RXTableView.class, RXTableViewShowcase::new, RXTableViewDemo.class)
                .withSamples(RXTableViewSamples::create)
                .withBadges(SamplerBadge.VIRTUALIZED, SamplerBadge.DRAG_REORDER));
        list.add(single(c, RXTreeView.class, RXTreeViewShowcase::new, RXTreeViewDemo.class)
                .withSamples(RXTreeViewSamples::create)
                .withBadges(SamplerBadge.VIRTUALIZED, SamplerBadge.ASYNC_LOADING, SamplerBadge.DRAG_REORDER));
        list.add(single(c, RXHierarchyView.class, RXHierarchyViewShowcase::new, RXHierarchyViewDemo.class)
                .withSamples(RXHierarchyViewSamples::create));
        list.add(single(c, RXTileView.class, RXTileViewShowcase::new, RXTileViewDemo.class)
                .withSamples(RXTileViewSamples::create)
                .withBadges(SamplerBadge.VIRTUALIZED, SamplerBadge.RESPONSIVE));
        list.add(single(c, RXMasonryView.class, RXMasonryViewShowcase::new, RXMasonryViewDemo.class)
                .withSamples(RXMasonryViewSamples::create)
                .withBadges(SamplerBadge.VIRTUALIZED, SamplerBadge.RESPONSIVE));
        list.add(single(c, RXSpatialView.class, RXSpatialViewShowcase::new,
                demo(Messages.in(locale, "demo.warehouse"), RXSpatialViewDemo.class),
                demo(Messages.in(locale, "demo.rpgWorld"), RpgWorldDemo.class))
                .withSamples(RXSpatialViewSamples::create)
                .withBadges(SamplerBadge.VIRTUALIZED));
        list.add(single(c, RXKanbanView.class, RXKanbanViewShowcase::new, RXKanbanViewDemo.class)
                .withSamples(RXKanbanViewSamples::create)
                .withBadges(SamplerBadge.VIRTUALIZED, SamplerBadge.DRAG_REORDER));
        list.add(single(c, RXTimelineView.class, RXTimelineViewShowcase::new, RXTimelineViewDemo.class)
                .withSamples(RXTimelineViewSamples::create));

        c = SamplerCategory.CHARTS;
        list.add(single(c, RXChordChart.class, RXChordChartShowcase::new, RXChordChartDemo.class)
                .withSamples(RXChordChartSamples::create));
        list.add(single(c, RXDonutChart.class, RXDonutChartShowcase::new, RXDonutChartDemo.class)
                .withSamples(RXDonutChartSamples::create));
        list.add(single(c, RXRoseChart.class, RXRoseChartShowcase::new, RXRoseChartDemo.class)
                .withSamples(RXRoseChartSamples::create));
        list.add(single(c, RXRadialBarChart.class, RXRadialBarChartShowcase::new, RXRadialBarChartDemo.class)
                .withSamples(RXRadialBarChartSamples::create));
        list.add(single(c, RXCartesianChart.class, RXCartesianChartShowcase::new,
                demo(Messages.in(locale, "demo.visits"), RXCartesianChartDemo.class),
                demo(Messages.in(locale, "demo.profit"), RXWaterfallSeriesDemo.class),
                demo(Messages.in(locale, "demo.responseTimes"), RXRangeSeriesDemo.class),
                demo(Messages.in(locale, "demo.allCharts"), ChartGalleryDemo.class))
                .withSamples(RXCartesianChartSamples::create));
        list.add(single(c, RXStreamChart.class, RXStreamChartShowcase::new, RXStreamChartDemo.class)
                .withSamples(RXStreamChartSamples::create));
        list.add(single(c, RXRadarChart.class, RXRadarChartShowcase::new, RXRadarChartDemo.class)
                .withSamples(RXRadarChartSamples::create));
        list.add(single(c, RXHeatmapChart.class, RXHeatmapChartShowcase::new, RXHeatmapChartDemo.class)
                .withSamples(RXHeatmapChartSamples::create));
        list.add(single(c, RXTreemapChart.class, RXTreemapChartShowcase::new, RXTreemapChartDemo.class)
                .withSamples(RXTreemapChartSamples::create));
        list.add(single(c, RXFunnelChart.class, RXFunnelChartShowcase::new, RXFunnelChartDemo.class)
                .withSamples(RXFunnelChartSamples::create));
        list.add(single(c, RXSankeyChart.class, RXSankeyChartShowcase::new, RXSankeyChartDemo.class)
                .withSamples(RXSankeyChartSamples::create));
        list.add(single(c, RXBulletChart.class, RXBulletChartShowcase::new, RXBulletChartDemo.class)
                .withSamples(RXBulletChartSamples::create));
        list.add(single(c, RXGauge.class, RXGaugeShowcase::new, RXGaugeDemo.class)
                .withSamples(RXGaugeSamples::create));
        list.add(single(c, RXSparkline.class, RXSparklineShowcase::new, RXSparklineDemo.class)
                .withSamples(RXSparklineSamples::create));

        c = SamplerCategory.TEXT_DISPLAY;
        list.add(single(c, RXTextView.class, RXTextViewShowcase::new, RXTextViewDemo.class)
                .withSamples(RXTextViewSamples::create));
        list.add(single(c, RXHighlightTextView.class, RXHighlightTextViewShowcase::new,
                RXHighlightTextViewDemo.class).withSamples(RXHighlightTextViewSamples::create));
        list.add(single(c, RXBBCodeView.class, RXBBCodeViewShowcase::new, RXBBCodeViewDemo.class)
                .withSamples(RXBBCodeViewSamples::create));
        list.add(single(c, RXTransitionLabel.class, RXTransitionLabelShowcase::new, null)
                .withSamples(RXTransitionLabelSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS));
        list.add(single(c, RXNumberFlow.class, RXNumberFlowShowcase::new, RXNumberFlowDemo.class)
                .withSamples(RXNumberFlowSamples::create));
        list.add(single(c, RXFillLabel.class, RXFillLabelShowcase::new, null)
                .withSamples(RXFillLabelSamples::create));
        list.add(single(c, RXLineLabel.class, RXLineLabelShowcase::new, null)
                .withSamples(RXLineLabelSamples::create));
        list.add(single(c, RXDigit.class, RXDigitShowcase::new, RXDigitDemo.class)
                .withSamples(RXDigitSamples::create));

        c = SamplerCategory.MEDIA;
        list.add(single(c, RXAvatar.class, RXAvatarShowcase::new, RXAvatarDemo.class)
                .withSamples(RXAvatarSamples::create));
        list.add(single(c, RXImageView.class, RXImageViewShowcase::new, RXImageViewDemo.class)
                .withSamples(RXImageViewSamples::create));
        list.add(single(c, RXImagePane.class, RXImagePaneShowcase::new, RXImagePaneDemo.class)
                .withSamples(RXImagePaneSamples::create));
        list.add(single(c, RXClipPathImageView.class, RXClipPathImageViewShowcase::new,
                RXClipPathImageViewDemo.class)
                .withSamples(RXClipPathImageViewSamples::create));
        list.add(family(c, "RXZoomPane",
                variant(Messages.in(locale, "variant.viewport"), RXZoomPane.class, RXZoomPaneShowcase::new, RXZoomPaneDemo.class),
                variant(Messages.in(locale, "variant.navigator"), RXZoomNavigator.class, () -> new RXZoomPaneShowcase(true), RXZoomPaneDemo.class))
                .withSamples(RXZoomPaneSamples::create));
        list.add(single(c, RXAudioSpectrum.class, RXAudioSpectrumShowcase::new, null)
                .withSamples(RXAudioSpectrumSamples::create));
        list.add(single(c, RXLrcView.class, RXLrcViewShowcase::new, RXLrcViewDemo.class)
                .withSamples(RXLrcViewSamples::create));
        list.add(single(c, RXLrcLineView.class, RXLrcLineViewShowcase::new, null)
                .withSamples(RXLrcLineViewSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS));

        c = SamplerCategory.FEEDBACK;
        list.add(single(c, RXBadge.class, RXBadgeShowcase::new, RXBadgeDemo.class)
                .withSamples(RXBadgeSamples::create));
        list.add(single(c, RXRibbonBadge.class, RXRibbonBadgeShowcase::new, null)
                .withSamples(RXRibbonBadgeSamples::create));
        list.add(single(c, RXCircularProgressIndicator.class, RXCircularProgressIndicatorShowcase::new,
                RXCircularProgressIndicatorDemo.class)
                .withSamples(RXCircularProgressIndicatorSamples::create));
        list.add(single(c, RXWaveProgressIndicator.class, RXWaveProgressIndicatorShowcase::new,
                RXWaveProgressIndicatorDemo.class)
                .withSamples(RXWaveProgressIndicatorSamples::create));
        list.add(single(c, RXSegmentedProgressBar.class, RXSegmentedProgressBarShowcase::new,
                RXSegmentedProgressBarDemo.class)
                .withSamples(RXSegmentedProgressBarSamples::create));
        list.add(single(c, RXSegmentedStepIndicator.class, RXSegmentedStepIndicatorShowcase::new,
                RXSegmentedStepIndicatorDemo.class)
                .withSamples(RXSegmentedStepIndicatorSamples::create));
        list.add(single(c, RXBarSpinner.class, RXBarSpinnerShowcase::new, RXBarSpinnerDemo.class)
                .withSamples(RXBarSpinnerSamples::create));
        list.add(single(c, RXDotPulse.class, RXDotPulseShowcase::new, RXDotPulseDemo.class)
                .withSamples(RXDotPulseSamples::create));
        list.add(single(c, RXSkeleton.class, RXSkeletonShowcase::new, RXSkeletonDemo.class)
                .withSamples(RXSkeletonSamples::create));
        list.add(single(c, RXPlaceholder.class, RXPlaceholderShowcase::new, null)
                .withSamples(RXPlaceholderSamples::create));
        list.add(single(c, RXStatePane.class, RXStatePaneShowcase::new, RXStatePaneDemo.class)
                .withSamples(RXStatePaneSamples::create));

        c = SamplerCategory.OVERLAYS;
        list.add(single(c, RXOverlayPane.class, null, null)
                .withSamples(RXOverlayPaneSamples::create));
        list.add(single(c, RXDialog.class, RXDialogShowcase::new, RXDialogDemo.class)
                .withSamples(RXDialogSamples::create)
                .withBadges(SamplerBadge.OVERLAY_PANE));
        list.add(single(c, RXCommandPalette.class, RXCommandPaletteShowcase::new, RXCommandPaletteDemo.class)
                .withSamples(RXCommandPaletteSamples::create)
                .withBadges(SamplerBadge.OVERLAY_PANE));
        list.add(single(c, RXPopover.class, RXPopoverShowcase::new, null)
                .withSamples(RXPopoverSamples::create));
        list.add(single(c, RXDrawerPane.class, RXDrawerPaneShowcase::new, RXDrawerPaneDemo.class)
                .withSamples(RXDrawerPaneSamples::create));
        list.add(single(c, RXSnackbarHost.class, RXSnackbarHostShowcase::new, RXSnackbarHostDemo.class)
                .withSamples(RXSnackbarHostSamples::create)
                .withBadges(SamplerBadge.MATERIAL, SamplerBadge.OVERLAY_PANE));
        list.add(single(c, RXTour.class, RXTourShowcase::new, RXTourDemo.class)
                .withSamples(RXTourSamples::create)
                .withBadges(SamplerBadge.OVERLAY_PANE));
        list.add(single(c, RXBackdrop.class, RXBackdropShowcase::new, RXBackdropDemo.class)
                .withSamples(RXBackdropSamples::create));

        c = SamplerCategory.NAVIGATION;
        list.add(single(c, RXSidebar.class, RXSidebarShowcase::new, RXSidebarDemo.class)
                .withSamples(RXSidebarSamples::create));
        list.add(single(c, RXNavigationMenu.class, RXNavigationMenuShowcase::new, RXNavigationMenuDemo.class)
                .withSamples(RXNavigationMenuSamples::create)
                .withBadges(SamplerBadge.OVERLAY_PANE));
        list.add(single(c, RXTabPane.class, RXTabPaneShowcase::new, RXTabPaneDemo.class)
                .withSamples(RXTabPaneSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS, SamplerBadge.MATERIAL));
        list.add(single(c, RXBreadcrumbBar.class, RXBreadcrumbBarShowcase::new, RXBreadcrumbBarDemo.class)
                .withSamples(RXBreadcrumbBarSamples::create));
        list.add(single(c, RXStepper.class, RXStepperShowcase::new, RXStepperDemo.class)
                .withSamples(RXStepperSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS));
        list.add(single(c, RXPagination.class, RXPaginationShowcase::new, RXPaginationDemo.class)
                .withSamples(RXPaginationSamples::create));
        list.add(single(c, RXPagedPane.class, RXPagedPaneShowcase::new, RXPagedPaneDemo.class)
                .withSamples(RXPagedPaneSamples::create)
                .withBadges(SamplerBadge.ASYNC_LOADING));

        c = SamplerCategory.SWITCHING;
        list.add(single(c, RXAccordion.class, RXAccordionShowcase::new, RXAccordionDemo.class)
                .withSamples(RXAccordionSamples::create));
        list.add(single(c, RXTitledPane.class, RXTitledPaneShowcase::new, RXTitledPaneDemo.class)
                .withSamples(RXTitledPaneSamples::create));
        list.add(single(c, RXDualPane.class, RXDualPaneShowcase::new, null)
                .withSamples(RXDualPaneSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS));
        list.add(single(c, RXTransitionPane.class, RXTransitionPaneShowcase::new, null)
                .withSamples(RXTransitionPaneSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS));
        list.add(single(c, RXCarousel.class, RXCarouselShowcase::new,
                demo(Messages.in(locale, "demo.basic"), SimpleDemo.class),
                demo(Messages.in(locale, "demo.images"), ImageCarouselDemo.class),
                demo(Messages.in(locale, "demo.autoplay"), AutoPlayProgressDemo.class),
                demo(Messages.in(locale, "demo.navigator"), CustomNavigatorDemo.class),
                demo(Messages.in(locale, "demo.segments"), SegmentedProgressNavigatorDemo.class),
                demo(Messages.in(locale, "demo.lifecycle"), LifecycleEventDemo.class),
                demo(Messages.in(locale, "demo.skeleton"), SimpleAppDemo.class),
                demo(Messages.in(locale, "demo.complete"), CarouselAppDemo.class))
                .withSamples(RXCarouselSamples::create)
                .withBadges(SamplerBadge.TRANSITIONS));

        c = SamplerCategory.LAYOUT;
        list.add(single(c, RXBox.class, RXBoxShowcase::new, RXBoxDemo.class)
                .withSamples(RXBoxSamples::create));
        list.add(family(c, "RXRow", "RXRow / RXCol", variant("RXRow", RXRow.class, RXRowShowcase::new,
                        demo(Messages.in(locale, "demo.dashboard"), RXRowDemo.class),
                        demo(Messages.in(locale, "demo.gallery"), RXMasonryResponsiveDemo.class),
                        demo("FXML", RXRowFXMLDemo.class)))
                .withSamples(RXRowSamples::create)
                .withBadges(SamplerBadge.RESPONSIVE));
        list.add(single(c, RXFlowPane.class, RXFlowPaneShowcase::new, RXFlowPaneDemo.class)
                .withSamples(RXFlowPaneSamples::create));
        list.add(single(c, RXTilePane.class, RXTilePaneShowcase::new, RXTilePaneDemo.class)
                .withSamples(RXTilePaneSamples::create)
                .withBadges(SamplerBadge.RESPONSIVE));
        list.add(single(c, RXMasonryPane.class, RXMasonryPaneShowcase::new,
                demo(Messages.in(locale, "demo.notesWall"), RXMasonryPaneDemo.class),
                demo(Messages.in(locale, "demo.galleryWithRow"), RXMasonryResponsiveDemo.class),
                demo("FXML", RXMasonryPaneFXMLDemo.class))
                .withSamples(RXMasonryPaneSamples::create)
                .withBadges(SamplerBadge.RESPONSIVE));
        list.add(single(c, RXFormPane.class, RXFormPaneShowcase::new,
                demo(Messages.in(locale, "demo.editCustomer"), RXFormPaneDemo.class),
                demo("FXML", RXFormPaneFXMLDemo.class),
                demo(Messages.in(locale, "demo.contacts"), RXFormPaneContactsDemo.class),
                demo(Messages.in(locale, "demo.signUp"), RXFormPaneStepperDemo.class))
                .withSamples(RXFormPaneSamples::create)
                .withBadges(SamplerBadge.RESPONSIVE));
        list.add(single(c, RXDashboardPane.class, RXDashboardPaneShowcase::new, RXDashboardPaneDemo.class)
                .withSamples(RXDashboardPaneSamples::create)
                .withBadges(SamplerBadge.DRAG_REORDER));

        c = SamplerCategory.MOTION;
        list.add(single(c, RXBursts.class, RXBurstsShowcase::new, RXBurstsDemo.class)
                .withSamples(RXBurstsSamples::create)
                .withBadges(SamplerBadge.OVERLAY_PANE));
        list.add(single(c, RXBorderBeam.class, RXBorderBeamShowcase::new, RXBorderBeamDemo.class)
                .withSamples(RXBorderBeamSamples::create));
        list.add(single(c, RXReveal.class, RXRevealShowcase::new,
                demo(Messages.in(locale, "demo.basic"), RXRevealDemo.class),
                demo(Messages.in(locale, "demo.landingPage"), RXRevealLandingPageDemo.class))
                .withSamples(RXRevealSamples::create));
        list.add(single(c, RXRipplePane.class, RXRipplePaneShowcase::new, null)
                .withSamples(RXRipplePaneSamples::create));
        list.add(single(c, RXSmoothScroller.class, RXSmoothScrollerShowcase::new, RXSmoothScrollerDemo.class)
                .withSamples(RXSmoothScrollerSamples::create));

        c = SamplerCategory.UTILITIES;
        list.add(single(c, RXStreams.class, null,
                demo(Messages.in(locale, "demo.search"), SearchDemo.class),
                demo(Messages.in(locale, "demo.communication"), ComponentCommunicationDemo.class),
                demo(Messages.in(locale, "demo.completeInput"), AutoCompleteDemo.class),
                demo(Messages.in(locale, "demo.filter"), ProductFilterDemo.class),
                demo(Messages.in(locale, "demo.signUp"), SignUpFormDemo.class),
                demo(Messages.in(locale, "demo.submit"), SubmitDemo.class),
                demo(Messages.in(locale, "demo.save"), AutoSaveDemo.class),
                demo(Messages.in(locale, "demo.refresh"), AutoRefreshDemo.class),
                demo(Messages.in(locale, "demo.throttle"), ThrottleDemo.class),
                demo(Messages.in(locale, "demo.race"), RaceConditionDemo.class),
                demo(Messages.in(locale, "demo.progress"), DownloadProgressDemo.class),
                demo(Messages.in(locale, "demo.tags"), TagPickerDemo.class),
                demo(Messages.in(locale, "demo.bus"), MessageBusDemo.class),
                demo(Messages.in(locale, "demo.profile"), ProfileFallbackDemo.class))
                .withSamples(RXStreamsSamples::create));
        list.add(single(c, RXTreeShowingProperty.class, null, RXTreeShowingPropertyDemo.class)
                .withSamples(RXTreeShowingPropertySamples::create));
        list.add(single(c, RXValidator.class, RXValidatorShowcase::new,
                demo(Messages.in(locale, "demo.signUp"), SignUpDemo.class),
                demo(Messages.in(locale, "demo.password"), PasswordChecklistDemo.class),
                demo(Messages.in(locale, "demo.retry"), UsernameLookupDemo.class),
                demo(Messages.in(locale, "demo.fxml"), NativeControlsFxmlDemo.class))
                .withSamples(RXValidatorSamples::create)
                .withBadges(SamplerBadge.OVERLAY_PANE));
        list.add(single(c, RXChangeTracker.class, null, RXChangeTrackerDemo.class)
                .withSamples(RXChangeTrackerSamples::create));
        return List.copyOf(list);
    }

    private static SamplerEntry single(SamplerCategory category, Class<?> type,
                                       Supplier<RXShowcaseApplication> showcase,
                                       Class<? extends Application> demo) {
        return family(category, type.getSimpleName(), variant(type.getSimpleName(), type, showcase, demo));
    }

    private static SamplerEntry single(SamplerCategory category, Class<?> type,
                                       Supplier<RXShowcaseApplication> showcase,
                                       SamplerVariant.Demo first, SamplerVariant.Demo second,
                                       SamplerVariant.Demo... more) {
        return family(category, type.getSimpleName(),
                variant(type.getSimpleName(), type, showcase, first, second, more));
    }

    private static SamplerEntry family(SamplerCategory category, String name, SamplerVariant... variants) {
        return family(category, name, name, variants);
    }

    private static SamplerEntry family(SamplerCategory category, String key, String name,
                                       SamplerVariant... variants) {
        return SamplerEntry.named(key, name, category, List.of(variants), null);
    }

    private static SamplerEntry localized(Locale locale, SamplerCategory category, String key, String nameKey,
                                          SamplerVariant... variants) {
        return SamplerEntry.named(key, Messages.in(locale, nameKey), category, List.of(variants), nameKey);
    }

    private static SamplerVariant variant(String label, Class<?> type, Supplier<RXShowcaseApplication> showcase,
                                          Class<? extends Application> demo) {
        List<SamplerVariant.Demo> demos = demo == null
                ? List.of()
                : List.of(new SamplerVariant.Demo(demo.getSimpleName(), demo));
        return new SamplerVariant(label, type, showcase, demos);
    }

    // Several demos open from a menu, so each one needs a label; one demo opens from a plain button.
    private static SamplerVariant variant(String label, Class<?> type, Supplier<RXShowcaseApplication> showcase,
                                          SamplerVariant.Demo first, SamplerVariant.Demo second,
                                          SamplerVariant.Demo... more) {
        List<SamplerVariant.Demo> demos = new ArrayList<>(List.of(first, second));
        demos.addAll(List.of(more));
        return new SamplerVariant(label, type, showcase, List.copyOf(demos));
    }

    private static SamplerVariant.Demo demo(String label, Class<? extends Application> type) {
        return new SamplerVariant.Demo(label, type);
    }
}
