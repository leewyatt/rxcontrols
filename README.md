# RXControls

[中文](README_zh.md) | English

RXControls is a JavaFX 17 library with 127 UI components and 8 layout containers for desktop applications that need more than the standard control set: virtualized data views, date and time pickers, animated buttons, content transitions, loading and empty states, image presentation, navigation, overlays, and reusable interaction infrastructure.

The core module's only JavaFX dependency is `javafx-controls`. It ships a Modena-compatible user-agent stylesheet with the controls, supports author CSS through `-rx-*` properties and style classes, and provides an optional bridge for applications using AtlantaFX.

> **Release status:** the first Maven Central release has not been published yet. The current Maven version and planned initial release coordinate are `io.github.leewyatt:rxcontrols:1.0.0`. Until that release is available, build and install the artifact from source as described below.

## Highlights

- Java 17 and JavaFX 17 baseline.
- 127 concrete public UI components and 8 concrete public layout containers.
- Standard JavaFX properties, CSS metadata, pseudo-classes, events, selection models, cells, and skins.
- Responsive and animated layout panes for ordinary scene-graph nodes.
- Custom virtualized list, tile, masonry, and Kanban views.
- A complete date/time family with inline views and popup pickers.
- Button, toggle, chip, slider, progress, skeleton, badge, transition, dialog, snackbar, and navigation families.
- Reusable page, fill, line, and particle-burst animation strategies.
- [RXStreams](#value-streams-and-component-communication) for sharing events between components, debouncing input, and handling asynchronous results.
- Form validation with synchronous and asynchronous rules, warnings, and field marks, plus a hint card that follows the focus and field icons that tell an error, a warning, a pending server check and, where asked for, a pass apart by their shape, with the messages in their tooltips.
- Long-running animations pause when their control is no longer showing.
- Modena styling by default and an optional, dependency-free AtlantaFX theme bridge.
- A searchable Sampler application containing examples and interactive showcases.

## Requirements

- JDK 17 or later.
- JavaFX 17 or later. The project currently builds against JavaFX `17.0.13`.
- Maven to build this repository.

## Installation

### Build the current source

Clone the repository and install the parent and core module into your local Maven repository:

```bash
mvn -pl rxcontrols -am install
```

Then use the locally installed artifact:

```xml
<dependency>
    <groupId>io.github.leewyatt</groupId>
    <artifactId>rxcontrols</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Maven Central

After the first release is published, the same dependency declaration will resolve directly from Maven Central. No additional repository declaration will be required.

### Java modules

The module name is `rxcontrols`:

```java
module com.example.application {
    requires javafx.controls;
    requires rxcontrols;
}
```

The main exported packages are:

```text
io.github.leewyatt.rxcontrols
io.github.leewyatt.rxcontrols.animation.burst
io.github.leewyatt.rxcontrols.animation.fill
io.github.leewyatt.rxcontrols.animation.line
io.github.leewyatt.rxcontrols.animation.page
io.github.leewyatt.rxcontrols.carousel
io.github.leewyatt.rxcontrols.event
io.github.leewyatt.rxcontrols.layout
io.github.leewyatt.rxcontrols.lrc
io.github.leewyatt.rxcontrols.skins
io.github.leewyatt.rxcontrols.spectrum
io.github.leewyatt.rxcontrols.theme
io.github.leewyatt.rxcontrols.utils
```

## Quick start

Styled RXControls expose the bundled user-agent stylesheet themselves, so a basic Modena application does not need to install a library stylesheet manually.

```java
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXListView;
import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public class HelloRxControls extends Application {

    @Override
    public void start(Stage stage) {
        RXListView<String> list = new RXListView<>();
        list.getItems().setAll("Responsive layouts", "Virtualized views", "Animated controls");

        RXButton addButton = new RXButton("Add item");
        addButton.setOnAction(event -> list.getItems().add("Another item"));

        BorderPane root = new BorderPane(list);
        root.setBottom(addButton);

        stage.setScene(new Scene(new RXOverlayPane(root), 640, 420));
        stage.setTitle("RXControls");
        stage.show();
    }
}
```

Wrapping the scene root in an `RXOverlayPane` is the recommended setup: dialogs, snackbars, bursts, tours, navigation-menu panels, and validation hint cards and icons are shown in it. Without one, showing a dialog or a snackbar, starting a tour, or calling `show(item)` on a navigation menu throws `IllegalStateException`; a burst, a navigation-menu panel the user opens, and validation hint cards and icons are not shown, and a warning is logged. Panes can also be nested, to keep these overlays within a part of the window; see the overlays in the component catalog below.

## Themes and CSS

Every component exposes its root and substructure through JavaFX style classes. Custom styleable properties use the `-rx-*` prefix; standard JavaFX properties retain `-fx-*` names, and so does a property that matches a JavaFX one in name, type and meaning (for example `-fx-hgap` on `RXFlowPane`, as on `FlowPane`).

```css
.rx-button.primary {
    -fx-background-color: -fx-accent;
    -fx-text-fill: white;
}

.rx-badge.danger > .label {
    -fx-font-size: 11px;
}
```

The default theme derives its colors from the Modena palette. An AtlantaFX application can install the optional bridge after setting its application user-agent stylesheet:

```java
Application.setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());
RXAtlantaFXThemeBridge.install(scene);
```

The bridge does not add a compile-time AtlantaFX dependency to the core module. Install it on every Scene that displays RXControls, and uninstall it when returning to Modena.

## Run the Sampler

The `rxcontrols-samples` module contains a searchable component Sampler, focused Samples, and full Showcases. The samples module is not published to Maven Central.

```bash
mvn -pl rxcontrols -am install -DskipTests
mvn -pl rxcontrols-samples javafx:run
```

The Sampler is the best place to compare visually similar components, inspect configurable properties, switch themes, and browse the page-animation presets.

## Component catalog

The following sections list the directly usable public UI components. Companion models, strategies, events, skins, and utilities are listed afterward in the complete public API index.

### Layouts

| Component | Purpose |
|---|---|
| `RXBox` | One-dimensional horizontal or vertical layout with grow, margin, per-child alignment, and baseline support. |
| `RXFlowPane` | Wrapping flow layout with separate block, run, and item alignment controls. |
| `RXTilePane` | Non-virtualized responsive tile grid for existing nodes, with distribution and reorder animation. |
| `RXMasonryPane` | Non-virtualized masonry layout for existing nodes, including spans and breakpoint-aware columns. |
| `RXDashboardPane` | Editable dashboard: cards on a grid of fixed columns and row height that users drag and resize, with layout snapshots to save and restore. |
| `RXDashboardCard` | Card container used with `RXDashboardPane`: content, stable ID, lock, span limits and an optional drag handle. |
| `RXRow` | Responsive grid row that resolves breakpoint-specific column specifications. |
| `RXCol` | Grid column/content host used with `RXRow`. |

**Layout animation change.** In `RXFlowPane`, `RXTilePane`, `RXMasonryPane` and `RXDashboardPane`, new items added with `add`, `addAll` or `setAll` on the live list now appear in place. Use `addAnimated` or `addAllAnimated` on the pane to request a fade-in. With `animated` enabled, existing items can still glide when their positions change.

Flow, tile and masonry panes also offer `removeAnimated`, `removeAllAnimated` and `clearAnimated`. Fading children leave the layout immediately and leave `getChildren()` when the fade ends. Direct list removals are immediate, including removals from a dashboard's `getCards()`.

### Buttons, toggles, and compact choices

| Component | Purpose |
|---|---|
| `RXButton` | Standard JavaFX Button semantics with bounded ripple and state overlay feedback. |
| `RXFloatingActionButton` | Floating-action-button presentation built on `RXButton`. |
| `RXFillButton` | Button with a reversible fill decoration. |
| `RXLineButton` | Button with a reversible line decoration. |
| `RXTransitionButton` | Button with normal and alternate content faces joined by a page transition. |
| `RXCopyButton` | Copies generated `ClipboardContent` and shows temporary copied feedback. |
| `RXTaskButton` | Displays pending, succeeded, and failed faces for externally managed work. |
| `RXHoldButton` | Fires only after the user holds it for a configured duration. |
| `RXToggleButton` | ToggleButton semantics with RXControls ripple and state feedback. |
| `RXRadioToggleButton` | Button-shaped radio choice that does not deselect itself when already selected. |
| `RXReactionButton` | Like/favorite/bookmark toggle with icon-pop and particle-burst feedback. |
| `RXCheckBox` | JavaFX CheckBox two/three-state semantics with custom feedback and visuals. |
| `RXRadioButton` | JavaFX RadioButton semantics with custom feedback and visuals. |
| `RXSwitchButton` | Track-and-thumb on/off switch for immediate settings. |
| `RXSegmentedControl<T>` | Compact choice group backed by `RXSegmentedItem<T>` values. |
| `RXChip` | Selectable, actionable, or closable compact label. |
| `RXChipSet` | Layout and selection manager for a collection of `RXChip` nodes. |
| `RXChipInput<T>` | Multi-value text input that turns committed values into chips. |
| `RXMenuButton` | Button that opens an RXControls popup menu. |
| `RXSpeedDial` | Main floating action button that expands a group of related actions. |

### Text, number, and suggestion inputs

| Component | Purpose |
|---|---|
| `RXTextField` | TextField with leading/trailing node slots and independent text padding. |
| `RXPasswordField` | PasswordField with node slots and a password-reveal option. |
| `RXIntegerField` | Strongly typed `Integer` input with parsing, commit, and range rules. |
| `RXLongField` | Strongly typed `Long` input. |
| `RXDoubleField` | Strongly typed `Double` input. |
| `RXDecimalField` | Precise decimal input for `BigDecimal`-style models and localized formatting. |
| `RXMaterialTextField` | Material-style text field with floating-label presentation. |
| `RXMaterialPasswordField` | Material-style password field. |
| `RXMaterialIntegerField` | Material-style `Integer` input. |
| `RXMaterialLongField` | Material-style `Long` input. |
| `RXMaterialDoubleField` | Material-style `Double` input. |
| `RXMaterialDecimalField` | Material-style precise decimal input. |
| `RXSearchField<T>` | Search field that lists recent searches and every result of an asynchronous suggestion source in one scrollable popup. |
| `RXFilterField` | Filter box for content that follows every keystroke; earlier filters are listed only on request. |
| `RXAutoCompleteField` | String-oriented, FXML-friendly local autocomplete text field. |

`RXAutoCompletion<T>` is the generic, code-first alternative that attaches the same suggestion infrastructure to any existing JavaFX `TextField`.

Choosing between the two search boxes: use `RXFilterField` when the results are on the page (a list, table or tree the application narrows as the text changes) and must stay visible while the user types, or when Enter should behave as in a plain text field. Nothing pops up while typing; the search icon or Down lists the earlier filters. Use `RXSearchField<T>` when the field should show suggestions in a popup under it, or when the user picks an application object from them; it reports each search once through `RXSearchEvent.SUBMITTED`.

### Values, ranges, and progress editing

| Component | Purpose |
|---|---|
| `RXSlider` | Material single-value Slider with ticks, halo, and configurable value indicator. |
| `RXRangeSlider` | Two-thumb low/high range editor with range dragging and minimum gap support. |
| `RXSeekBar` | Normalized media seek bar with primary progress, secondary/buffer progress, and seeking state. |
| `RXRating` | Star rating that draws any fraction exactly, takes whole, half or free-fraction steps, and previews on hover without committing. |
| `RXColorView` | Embeddable color panel: saturation/brightness area, hue and opacity sliders, hex/RGB/HSB inputs, optional clear button and collapsible preset groups. |
| `RXColorPicker` | Color swatch field that opens an `RXColorView` in a popup; edits apply live and `onAction` fires once per completed edit. |
| `RXSelectBox<T>` | Searchable, section-capable selection field for application values. |
| `RXDigit` | Decorative single seven-segment numeric glyph. |

### Date and time views

Inline views can be embedded directly; the matching pickers add text fields, parsing, focus/commit behavior, and popup lifecycle.

| Component | Value |
|---|---|
| `RXCalendarView` | Single `LocalDate` calendar. |
| `RXWeekView` | Whole-week selection represented by `LocalDate`. |
| `RXMonthView` | `YearMonth` selection. |
| `RXQuarterView` | `RXYearQuarter` selection. |
| `RXYearView` | `Year` selection. |
| `RXTimeView` | Scrolling-column `LocalTime` selection. |
| `RXDateTimeView` | Combined `LocalDateTime` selection. |
| `RXDateRangeView` | `RXDateRange` selection. |
| `RXWeekRangeView` | Whole-week range represented by `RXDateRange`. |
| `RXMonthRangeView` | `RXMonthRange` selection. |
| `RXQuarterRangeView` | `RXQuarterRange` selection. |
| `RXYearRangeView` | `RXYearRange` selection. |

### Date and time pickers

| Component | Value |
|---|---|
| `RXDatePicker` | `LocalDate`. |
| `RXWeekPicker` | Whole week represented by `LocalDate`. |
| `RXMonthPicker` | `YearMonth`. |
| `RXQuarterPicker` | `RXYearQuarter`. |
| `RXYearPicker` | `Year`. |
| `RXTimePicker` | `LocalTime`. |
| `RXDateTimePicker` | `LocalDateTime`. |
| `RXDateRangePicker` | `RXDateRange`. |
| `RXWeekRangePicker` | Whole-week `RXDateRange`. |
| `RXMonthRangePicker` | `RXMonthRange`. |
| `RXQuarterRangePicker` | `RXQuarterRange`. |
| `RXYearRangePicker` | `RXYearRange`. |
| `RXTimeRangePicker` | `RXTimeRange`. |
| `RXDateTimeRangePicker` | `RXDateTimeRange`. |

### Virtualized data views

| Component | Purpose |
|---|---|
| `RXListView<T>` | Single-column virtualized list with variable-height rows, sections, sticky/collapsible headers, and multiple selection. |
| `RXTileView<T>` | Row-virtualized tile grid with sections, marquee selection, and animated column-count changes. |
| `RXMasonryView<T>` | Virtualized masonry view for unequal-height cells. |
| `RXKanbanView<T>` | Column-and-card Kanban view with card actions and movement events. |
| `RXCascaderView<T>` | Inline multi-column hierarchy browser with selection, checks, disabled inheritance, and lazy loading. |
| `RXCascader<T>` | Field and popup shell around `RXCascaderView<T>`. |

Public cell types are `RXListCell<T>`, `RXListSectionHeaderCell`, `RXTileCell<T>`, `RXTileSectionHeaderCell`, `RXMasonryCell<T>`, `RXKanbanCardCell<T>`, `RXCascaderCell<T>`, and `RXSearchFieldCell<T>`.

### Content, images, and text presentation

| Component | Purpose |
|---|---|
| `RXContentPane` | Minimal bindable single-content Region. |
| `RXImageView` | Region-based image presentation with contain/cover/fill, insets, and rounded corners. |
| `RXImagePane` | Image-backed Region that also lays out ordinary child content. |
| `RXClipPathImageView` | Cover-fit image clipped by a built-in or custom SVG path. |
| `RXAvatar` | Circular or rounded avatar with image, initials, and default-icon fallback. |
| `RXTextView` | Selectable and copyable wrapping read-only text. |
| `RXHighlightTextView` | `RXTextView` with literal or regular-expression keyword highlighting. |
| `RXFillLabel` | Label with a reversible fill decoration. |
| `RXLineLabel` | Label with a reversible line decoration. |
| `RXTransitionLabel` | Text display that animates text replacement. |
| `RXLrcView` | Scrolling synchronized lyric view with manual browsing and follow recovery. |
| `RXLrcLineView` | Single-current-line lyric view with page transitions. |
| `RXAudioSpectrum` | Canvas spectrum visualizer fed with magnitude arrays and a pluggable renderer. |
| `RXTimelineView` | Equally spaced event/order/history timeline backed by `RXTimelineItem`. |
| `RXCarousel` | Indexed page carousel with direct pages or lazy page factories. |

### Content transitions and state containers

| Component | Purpose |
|---|---|
| `RXTransitionPane` | Animates each replacement of one arbitrary content node. |
| `RXDualPane` | Switches between two persistent content faces without changing its preferred size. |
| `RXSkeletonPane` | Switches between skeleton and real-content slots. |
| `RXStatePane` | Content/empty/error replacement axis plus an independent loading overlay. |
| `RXPlaceholder` | Graphic, title, description, and action presentation for empty or error states. |
| `RXRipplePane` | Adds bounded ripple and hover feedback to arbitrary content without inventing button semantics. |
| `RXBorderBeam` | Decorative highlights travelling around a content node's border. |
| `RXBackdrop` | Standalone animated dimming and input-blocking layer. |

### Loading, status, and feedback

| Component | Purpose |
|---|---|
| `RXBarSpinner` | Decorative indeterminate activity made from animated bars. |
| `RXDotPulse` | Decorative indeterminate activity made from animated dots. |
| `RXCircularProgressIndicator` | Determinate/indeterminate circular ProgressIndicator with optional center content. |
| `RXWaveProgressIndicator` | Circular water-level ProgressIndicator with animated wave layers. |
| `RXSegmentedProgressBar` | Determinate or indeterminate horizontal segmented progress. |
| `RXSegmentedStepIndicator` | Passive completed/current step presentation with interaction-request events. |
| `RXSkeleton` | Rectangle, circle, or text-line skeleton with optional shimmer. |
| `RXBadge` | Count, text, or dot indicator attached to a content corner or used standalone. |
| `RXRibbonBadge` | Folded text ribbon crossing the top start/end edge of content. |

`RXBursts` is a facade that plays particle bursts from any node or local coordinate, drawn in the nearest `RXOverlayPane` above that node; `RXBurstOptions` configures a burst.

### Navigation, disclosure, menus, and overlays

| Component | Purpose |
|---|---|
| `RXBreadcrumbBar<T>` | Root-to-current path with navigation requests, branch menus, and middle-item overflow. |
| `RXPagedPane<T>` | Loads remote results one page at a time and handles loading, empty and error views with retry. Place the pagination row above or below the content and add controls at either end. |
| `RXPagination` | Page buttons between previous and next, with compact and editable compact modes, a total, a page size selector, and a page jumper. |
| `RXSidebar` | Permanent hierarchical sidebar with expanded and mini modes. |
| `RXStepper` | Steps of a long task, horizontal or vertical: headers that show the current, completed, and failed steps, and the content of the current step. Going forward validates each step through `RXStep.Validation`. |
| `RXTabPane` | Tab container backed by styleable `RXTab` models. |
| `RXTitledPane` | Standalone collapsible header/body panel with lazy content support. |
| `RXAccordion` | Coordinates single or multiple expansion across `RXTitledPane` children. |
| `RXMenuList` | Inline list of RXControls menu models. |
| `RXMenuButton` | Menu invoker button. |
| `RXNavigationMenu` | Horizontal navigation bar whose items share one panel that slides and resizes from item to item. |
| `RXDrawerPane` | Temporary in-scene side drawer over a main content slot. |
| `RXOverlayPane` | Host for dialogs, snackbars, bursts, tours, navigation-menu panels, and validation hint cards and icons: one content slot with the overlay layers above it. |
| `RXDialog<R>` | Modal-by-default dialog shown inside an `RXOverlayPane`, with vetoable close and asynchronous result delivery. |
| `RXDialogContent` | Ready-made title/body content for `RXDialog`. |
| `RXDialogContentBase` | Dialog-aware base Region for custom dialog content. |
| `RXSnackbarHost` | Snackbar display, queue, replacement, and dismissal lifecycle host. |
| `RXTour` | Step-by-step guided tour that dims an `RXOverlayPane`, leaves each step's target uncovered, and shows a step card beside it. |

Non-Node types in this family are `RXPopupMenu`, `RXPopover` (a floating card anchored to a node; opening it moves the focus into its content, while opening it on hover leaves the focus where it was), `RXDialogs`, and `RXSnackbars`.

`RXPaginationModel` holds the paging state (total, page size, page count, current page); every `RXPagination` given the same model shows the same page. `RXPageLoader<T>` loads the page a model asks for from a remote source and publishes the rows, the loading state, and the last error as properties; replaced requests are cancelled and their answers never shown. `RXPagedPane<T>` wires a model, a bar, a loader, and an `RXStatePane` for the common case; build from the parts when a view needs a model of its own or another layout.

By default the pagination bar sits at the bottom right. To put it above the content and center it in the space between two actions, configure the row on the pane.

```java
paged.setPaginationSide(RXPagedPane.PaginationSide.TOP);
paged.setPaginationLeading(refreshButton);
paged.setPaginationTrailing(exportButton);
paged.setPaginationHalignment(HPos.CENTER);
```

Dialogs, snackbars, bursts, tours, navigation-menu panels, and validation hint cards and icons are shown in the nearest `RXOverlayPane` above the node they are requested from, so an application wraps its scene root in one:

```java
stage.setScene(new Scene(new RXOverlayPane(root), 960, 620));
```

When the owner is in a scene with no pane above it, showing a dialog or a snackbar, starting a tour, or calling `show(item)` on a navigation menu throws `IllegalStateException`. A burst is not played, a navigation menu does not open its panel for the pointer or the keyboard, and a form shows no hint card or icons; each of these three logs a warning the first time. A pane placed around a part of the scene keeps the overlays requested from inside that part within it.

## Complete public API index

The component catalog above together with the sections below lists every public top-level type in the packages exported by `module-info.java`. Nested types are documented with their owning class in Javadoc.

### Core models, configuration, and support types

- Animation and display configuration: `RXAnimationTrigger`, `RXImageFit`, `RXItemsJustify`, `RXPlacement`, `RXSliderIndicatorDisplay`, `RXSliderIndicatorPosition`.
- Scrolling configuration: `RXScrollAlignment`, `RXScrollAxis`, `RXScrollBoundaryPolicy`, `RXSmoothScrollMode`, `RXSmoothScrollOptions`, `RXSmoothScrollSupport`, `RXSmoothScroller`.
- Dialog configuration and facade: `RXDialogAware`, `RXDialogs`.
- Date/time values: `RXDateRange`, `RXDateTimeRange`, `RXMonthRange`, `RXQuarterRange`, `RXTimeRange`, `RXYearQuarter`, `RXYearRange`.
- Virtual-view support: `RXIndexedSelectionModel`, `RXListSection`, `RXTileSection`.
- Cascader models: `RXCascaderItem`, `RXCascaderPath`.
- Kanban models: `RXKanbanColumn`.
- Color models: `RXColorFormat`, `RXColorPresetGroup`.
- Menu models: `RXMenuItem`, `RXMenuHeader`, `RXMenuSeparator`.
- Navigation-menu model: `RXNavigationMenuItem`.
- Segmented-control model: `RXSegmentedItem`.
- Sidebar models: `RXSidebarItemBase`, `RXSidebarItem`, `RXSidebarCaption`, `RXSidebarSeparator`.
- Snackbar models and configuration: `RXSnackbarRequest`, `RXSnackbarSeverity`, `RXSnackbarStrategy`.
- Speed-dial model: `RXSpeedDialAction`.
- Stepper models: `RXStep`, `RXStepperEvent`.
- Tab models: `RXTab`, `RXTabEvent`, `RXTabPaneSelectionModel`.
- Timeline model: `RXTimelineItem`.
- Tour model: `RXTourStep`.
- Animation-button bases: `RXAnimatedButton`, `RXAnimatedLabel`.
- Date/time bases: `RXPickerBase`, `RXTemporalViewBase`.

### Responsive layout support

Package `io.github.leewyatt.rxcontrols.layout`:

- `RXBreakpoint`
- `RXBreakpointProfile`
- `RXColSpec`
- `RXBox`
- `RXFlowPane`
- `RXTilePane`
- `RXMasonryPane`
- `RXDashboardPane`
- `RXDashboardCard`
- `RXDashboardLayout`
- `RXRow`
- `RXCol`

### Carousel support

Package `io.github.leewyatt.rxcontrols.carousel`:

- `CarouselNavigator`
- `DefaultNavigator`
- `SegmentedProgressNavigator`
- `RXPageLifecycleEvent`

### LRC parsing

Package `io.github.leewyatt.rxcontrols.lrc`:

- `LrcDocument`
- `LrcLine`
- `LrcMetadata`
- `LrcParseResult`
- `LrcParseWarning`
- `LrcParser`
- `LrcWarningCode`

### Spectrum visualization

Package `io.github.leewyatt.rxcontrols.spectrum`:

- `BandLayout`
- `SpectrumContext`
- `SpectrumVisualization`
- `SpectrumVisualizationBase`
- `VisBars`
- `VisBarsMirror`
- `VisLine`
- `VisRadial`

### Burst animations

Package `io.github.leewyatt.rxcontrols.animation.burst`:

- Contracts and frame data: `BurstAnimation`, `BurstFrame`.
- Presets: `BurstAnimBubbles`, `BurstAnimConfetti`, `BurstAnimDots`, `BurstAnimExplosion`, `BurstAnimFireworks`, `BurstAnimHearts`, `BurstAnimRays`, `BurstAnimRing`, `BurstAnimShapes`, `BurstAnimSparkles`.

### Fill animations

Package `io.github.leewyatt.rxcontrols.animation.fill`:

- Contract: `FillAnimation`.
- Presets: `FillAnimBottomToTop`, `FillAnimCenterOut`, `FillAnimCenterOutVertical`, `FillAnimCircle`, `FillAnimCornersIn`, `FillAnimEdgesIn`, `FillAnimEdgesInVertical`, `FillAnimLeftToRight`, `FillAnimRightToLeft`, `FillAnimTopToBottom`, `FillAnimZigzag`, `FillAnimZigzagVertical`.

### Line animations

Package `io.github.leewyatt.rxcontrols.animation.line`:

- Contract and configuration: `LineAnimation`, `LineEdges`, `LineOrigin`.
- Presets: `LineAnimExtend`, `LineAnimSlide`.

### Page transitions

Package `io.github.leewyatt.rxcontrols.animation.page`:

- Contracts and context: `PageAnimation`, `PageAnimationBase`, `TransitionContext`, `TransitionDirection`, `TransitionResolver`.
- Presets: `AnimAccordion`, `AnimAround`, `AnimBarn`, `AnimBlend`, `AnimBlinds`, `AnimBounce`, `AnimBox`, `AnimCards`, `AnimCascade`, `AnimCheckerboard`, `AnimCircle`, `AnimCircleWave`, `AnimCircles`, `AnimComb`, `AnimConveyor`, `AnimCorner`, `AnimCross`, `AnimCube`, `AnimCube4`, `AnimCurtain`, `AnimDiamond`, `AnimDipToColor`, `AnimDissolve`, `AnimDomino`, `AnimDoorway`, `AnimDrain`, `AnimFade`, `AnimFlash`, `AnimFlip`, `AnimFold`, `AnimGallery`, `AnimGaussianBlur`, `AnimGlitch`, `AnimHoneycomb`, `AnimIris`, `AnimLouver`, `AnimMelt`, `AnimMosaic`, `AnimMotionBlur`, `AnimNewspaper`, `AnimNone`, `AnimParallax`, `AnimPeel`, `AnimPinwheel`, `AnimPixelate`, `AnimRandomTiles`, `AnimRectangle`, `AnimReveal`, `AnimRipple`, `AnimRotate`, `AnimSector`, `AnimSelector`, `AnimSerpentine`, `AnimShapeReveal`, `AnimShatter`, `AnimShatterRadial`, `AnimShred`, `AnimShrink`, `AnimShutter`, `AnimSlide`, `AnimSlideIn`, `AnimSpinStrips`, `AnimSpiralTiles`, `AnimSplit`, `AnimSplitWipe`, `AnimSqueeze`, `AnimStack`, `AnimSwap`, `AnimSwing`, `AnimTiltSlide`, `AnimWave`, `AnimWedge`, `AnimWhipPan`, `AnimWind`, `AnimWipe`, `AnimZigzagWipe`, `AnimZoom`.

### Events

Package `io.github.leewyatt.rxcontrols.event`:

- `RXAnimationEvent`
- `RXAutoCompleteEvent`
- `RXBreadcrumbEvent`
- `RXChipEvent`
- `RXDashboardEvent`
- `RXDialogEvent`
- `RXDrawerEvent`
- `RXKanbanCardActionEvent`
- `RXKanbanCardMovedEvent`
- `RXKanbanColumnMovedEvent`
- `RXListViewActionEvent`
- `RXLrcLineEvent`
- `RXMasonryViewActionEvent`
- `RXMenuEvent`
- `RXPopoverEvent`
- `RXSearchEvent`
- `RXSegmentInteractionEvent`
- `RXSnackbarEvent`
- `RXSpeedDialEvent`
- `RXTileViewActionEvent`
- `RXTimelineItemEvent`
- `RXTourEvent`
- `RXTransitionPaneEvent`

`RXTabEvent` is exported from the root package, and `RXPageLifecycleEvent` from the carousel package.

### Public skins and skin infrastructure

Package `io.github.leewyatt.rxcontrols.skins` exports the default skins so applications can subclass or replace them when necessary:

- Infrastructure and bases: `RXSkinBase`, `RXSkinDisposer`, `RXFieldBaseSkin`, `RXMaterialFieldBaseSkin`.
- General controls: `RXAccordionSkin`, `RXAudioSpectrumSkin`, `RXAvatarSkin`, `RXBadgeSkin`, `RXBarSpinnerSkin`, `RXBorderBeamSkin`, `RXBreadcrumbBarSkin`, `RXCarouselSkin`, `RXCircularProgressIndicatorSkin`, `RXDialogSkin`, `RXDigitSkin`, `RXDotPulseSkin`, `RXDrawerPaneSkin`, `RXDualPaneSkin`, `RXPagedPaneSkin`, `RXPaginationSkin`, `RXPlaceholderSkin`, `RXRibbonBadgeSkin`, `RXSkeletonSkin`, `RXSnackbarHostSkin`, `RXStatePaneSkin`, `RXStepperSkin`, `RXTimelineViewSkin`, `RXTitledPaneSkin`, `RXTourSkin`.
- Buttons and choices: `RXButtonSkin`, `RXCheckBoxSkin`, `RXChipSkin`, `RXChipInputSkin`, `RXChipSetSkin`, `RXCopyButtonSkin`, `RXFillButtonSkin`, `RXFillLabelSkin`, `RXFloatingActionButtonSkin`, `RXHoldButtonSkin`, `RXLineButtonSkin`, `RXLineLabelSkin`, `RXMenuButtonSkin`, `RXMenuListSkin`, `RXNavigationMenuSkin`, `RXRadioButtonSkin`, `RXReactionButtonSkin`, `RXSegmentedControlSkin`, `RXSelectBoxSkin`, `RXSidebarSkin`, `RXSpeedDialSkin`, `RXSwitchButtonSkin`, `RXTabPaneSkin`, `RXTaskButtonSkin`, `RXToggleButtonSkin`, `RXTransitionButtonSkin`, `RXTransitionLabelSkin`.
- Text and number fields: `RXAutoCompleteFieldSkin`, `RXFilterFieldSkin`, `RXMaterialPasswordFieldSkin`, `RXMaterialTextFieldSkin`, `RXPasswordFieldSkin`, `RXSearchFieldSkin`, `RXTextFieldSkin`.
- Date/time controls: `RXCalendarViewSkin`, `RXDatePickerSkin`, `RXDateRangePickerSkin`, `RXDateRangeViewSkin`, `RXDateTimePickerSkin`, `RXDateTimeRangePickerSkin`, `RXDateTimeViewSkin`, `RXMonthPickerSkin`, `RXMonthRangePickerSkin`, `RXMonthRangeViewSkin`, `RXMonthViewSkin`, `RXQuarterPickerSkin`, `RXQuarterRangePickerSkin`, `RXQuarterRangeViewSkin`, `RXQuarterViewSkin`, `RXTimePickerSkin`, `RXTimeRangePickerSkin`, `RXTimeViewSkin`, `RXWeekPickerSkin`, `RXWeekRangePickerSkin`, `RXWeekRangeViewSkin`, `RXWeekViewSkin`, `RXYearPickerSkin`, `RXYearRangePickerSkin`, `RXYearRangeViewSkin`, `RXYearViewSkin`.
- Data views and cells: `RXCascaderCellSkin`, `RXCascaderSkin`, `RXCascaderViewSkin`, `RXKanbanCardCellSkin`, `RXKanbanViewSkin`, `RXListCellSkin`, `RXListSectionHeaderCellSkin`, `RXListViewSkin`, `RXMasonryViewSkin`, `RXTileViewSkin`.
- Media, text, transition, and value controls: `RXHighlightTextViewSkin`, `RXLrcLineViewSkin`, `RXLrcViewSkin`, `RXColorPickerSkin`, `RXColorViewSkin`, `RXRangeSliderSkin`, `RXRatingSkin`, `RXSeekBarSkin`, `RXSegmentedProgressBarSkin`, `RXSegmentedStepIndicatorSkin`, `RXSliderSkin`, `RXTextViewSkin`, `RXTransitionPaneSkin`, `RXWaveProgressIndicatorSkin`.

### Utilities and theme integration

- `RXFormat` — shared UI formatting helpers.
- `RXMath` — finite-value cleaning and clamp helpers.
- `RXMouse` — mouse/input helper methods.
- `RXOS` — operating-system identification.
- `RXPreferences` — saves lists of strings, such as recent searches, in `java.util.prefs.Preferences`.
- `RXSizing` — locks a region's minimum and maximum size to its preferred size.
- `RXStyles` — style-class and stylesheet list helpers.
- `RXTreeShowingProperty` — observes whether a node is effectively showing through its ancestor/Scene/Window chain.
- `RXAtlantaFXThemeBridge` — optional per-Scene AtlantaFX color-token bridge.

### Smooth scrolling

Install once on a JavaFX `ScrollPane` and keep the returned handle. After layout, use it to move by logical pixels or bring a node into view.

```java
RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
down.setOnAction(e -> scroller.scrollBy(100));
chapter.setOnAction(e -> scroller.scrollTo(heading, RXScrollAlignment.START));
top.setOnAction(e -> scroller.scrollToTop());
```

`scrollTo(node)` moves only as far as needed. Pixel offsets are absolute in `scrollTo(y)` and relative in `scrollBy(deltaY)`. Both accept horizontal and vertical arguments together. A mouse press stops the animation, and fresh wheel input takes over from the current position. Call `dispose()` to uninstall.

### Value streams and component communication

Streams in `io.github.leewyatt.rxcontrols.utils.stream` run on the JavaFX Application Thread. Use them to combine property values, debounce or throttle input, track busy state, and discard stale results from background work.

- `RXStreams` — creates streams from properties, observable lists, JavaFX events (`events`), timers, futures, and custom sources.
- `RXObservableStream` — a stream and its operators.
- `RXTaskStream` — the stream returned by asynchronous operators, with `cancelOn` for cancellation.
- `RXSubject` — broadcasts application events to all current subscribers.
- `RXSubscription` — the handle returned by `subscribe`. Call `unsubscribe()` to stop listening.
- `RXEmitter` — receives the values and errors of a stream.

**One event, multiple views.** Use `RXStreams.subject()` to create a typed event bus for a window. The button publishes a file name without knowing which views are listening. Open the same file twice and both subscribers receive two events.

```java
RXSubject<String> opened = RXStreams.subject();
RXSubscription views = RXSubscription.combine(
        opened.subscribe(title::setText),
        opened.subscribe(name -> history.getItems().add(0, name)));

openButton.setOnAction(event -> opened.emit("Route.txt"));
stage.setOnHidden(event -> views.unsubscribe());
```

On the FX thread, `emit` delivers each event synchronously. New subscribers receive only future events. For progress updates from a worker thread, use `post`. It keeps only the latest pending value, so intermediate updates can be skipped.

In the Sampler, use the **Component communication** card on the **RXStreams** page to pause history while the preview keeps updating. Under **Open demo**, [Component communication](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/stream/ComponentCommunicationDemo.java) opens a small text editor. A selection in the file tree updates both the editor and the breadcrumb trail. Clicking a folder in the trail sends a navigation request back to the tree. [Message bus](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/stream/MessageBusDemo.java) shows how one subscriber can filter and debounce urgent messages while another logs every message.

### Form validation

Package `io.github.leewyatt.rxcontrols.utils.validation`. Checks for the inputs of a form, and the feedback that shows their results on its fields:

- `RXValidator` — a group of checks passed as a whole (a form, or one step of a wizard); `validate()` for synchronous forms, `validate(onDone)` when an answer has to come from a server.
- `RXCheck` — one check of one or more inputs: its rules, status, messages, and whether the messages are revealed. Rules are added with `errorIf` / `warnIf` (a condition and a fixed text), `rule` (returns one message, for a code or a text that depends on the input), or `reportingRule` (reports any number of messages, such as one for each file of a list).
- `RXValueCheck` — a check of one value, whose rules receive the value.
- `RXRule` — a synchronous rule for one value.
- `RXAsyncRule` — a rule whose answer comes later, such as a lookup on a server.
- `RXValidationMessage` — an error or a warning, with an optional code.
- `RXValidationStatus` — the state of a check, or the summary of a group.
- `RXValidationOutcome` — how one `validate(onDone)` attempt ended.
- `RXValidationFeedback` — marks fields with the `:rx-invalid`, `:rx-warning`, `:rx-validating`, and `:rx-valid` pseudo-classes. It displays messages in a hint card and field icon tooltips, in a label, or through a custom renderer.

```java
RXValidator validator = new RXValidator();
RXValueCheck<String> email = validator.check(emailField.textProperty())
        .errorIf(String::isBlank, "Enter an email address");
RXValidationFeedback feedback = new RXValidationFeedback().show(email, emailField);

submit.setOnAction(event -> {
    if (!validator.validate()) {
        feedback.focusFirstBlocking(validator);
    }
});
```

The card follows keyboard focus by default (`FOCUS`). Use `feedback.hintCardTrigger(RXValidationFeedback.HintCardTrigger.HOVER)` to show it only while hovering over a field. With `FOCUS_OR_HOVER`, you can preview a second field’s messages without moving focus. Move away or press a key in the focused field to return to its messages.

The hover delay defaults to 300 ms. Use `hintCardShowDelay(Duration.ZERO)` to show the card immediately. Hovering only shows messages already revealed. `revealDelay(...)` controls when a pause in typing reveals checks.

The hint card and the icons need the form to be inside an `RXOverlayPane`. JavaFX input controls and message labels show their marks when they are inside a control or layout of this library, such as that pane or an `RXFlowPane`: the marks are drawn by the library's style sheet, which comes with the library's own nodes, and a node takes it from its nearest ancestor that has one.

For a wizard, give each `RXStep` of an `RXStepper` its own group with `RXStep.Validation.of(validator, feedback)`: going forward waits for the group, and a step that does not pass holds the stepper there with the focus on its first problem.

## Build and test

Compile the core module:

```bash
mvn -pl rxcontrols compile
```

Run the full reactor test suite:

```bash
mvn test
```

Build all modules without installing them:

```bash
mvn package
```

## Project structure

```text
rxcontrols/
├── rxcontrols/          Core library
├── rxcontrols-samples/  Sampler, Samples, and Showcases
├── pom.xml              Maven reactor
└── LICENSE              Apache License 2.0
```

## Stability

The project is preparing its first public release. The component set and primary APIs are in place, while bug fixes and small refinements are still being completed. Until `1.0.0` is published, consumers should pin a source revision when evaluating the library.

## License

RXControls is licensed under the [Apache License 2.0](LICENSE).
