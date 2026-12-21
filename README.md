# RXControls

[中文](README_zh.md) | English

RXControls is a JavaFX 17+ library for desktop applications. It includes **128 UI components** and **8 layout components**, from searchable selection fields and date range pickers to virtualized Kanban boards and editable dashboards.

[Run the Sampler](#run-the-sampler) · [Installation](#installation) · [Quick start](#quick-start) · [Component catalog](#component-catalog) · [Public API](#complete-public-api-index)

![RXSampler showing RXChip filters, removable tags, status colors and suggested replies](docs/images/sampler.png)

Try the [RXChip examples](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXChipSamples.java) in RXSampler to filter recipes, remove tags or pick a suggested reply.

## Highlights

- Build responsive layouts with ordinary JavaFX nodes. Use [virtualized views](#virtualized-data-views) for large collections.
- Combine [date and time pickers](#date-and-time-pickers), searchable multi-select fields and [form validation](#form-validation) with synchronous or asynchronous rules.
- Use [RXStreams](#value-streams-and-component-communication) to share events between components, debounce input and discard stale results.
- Add [page transitions](#page-transitions), animated fills, particle effects and [smooth scrolling](#smooth-scrolling).
- Style controls with JavaFX CSS and replaceable skins. The core module supports Modena and [AtlantaFX](#themes-and-css). Its only JavaFX dependency is `javafx-controls`.

## Requirements

- JDK 17 or later.
- JavaFX 17 or later. The project currently builds against JavaFX `17.0.13`.
- Maven to build this repository.

## Installation

### Build the current source

The first Maven Central release is pending. To use this revision, run the following command from the repository root to install the parent POM and library locally.

```bash
mvn -pl rxcontrols -am install -DskipTests
```

Add the dependency to your application's `pom.xml`.

```xml
<dependency>
    <groupId>io.github.leewyatt</groupId>
    <artifactId>rxcontrols</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Java modules

The `rxcontrols` module requires `javafx.controls` transitively. For the quick start below, export the application package to `javafx.graphics` so JavaFX can launch it.

```java
module com.example.application {
    requires rxcontrols;
    exports com.example.application to javafx.graphics;
}
```

The module exports the following packages.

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
io.github.leewyatt.rxcontrols.utils.stream
io.github.leewyatt.rxcontrols.utils.validation
```

## Quick start

RXControls loads its bundled styles automatically when you use Modena. Save this example as `HelloRxControls.java` in the `com.example.application` package.

```java
package com.example.application;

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

The example wraps the root in an [`RXOverlayPane`](#dialogs-and-overlays) so the scene can host dialogs, snackbars and validation messages. For a list and a button alone, you can use the `BorderPane` directly.

## Themes and CSS

Open the [CSS reference](rxcontrols-samples/src/main/resources/html/css-reference.html) in a local browser to search by control, property or selector and copy rules into your stylesheet.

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

Run these commands from the repository root to launch [RXSampler](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/RXSampler.java). The examples live in the separate `rxcontrols-samples` module.

```bash
mvn -pl rxcontrols -am install -DskipTests
mvn -pl rxcontrols-samples javafx:run
```

Press **Ctrl+Shift+P** (**⌘⇧P** on macOS) to open the command palette. Type `switch` to open a page, `dark` to pick a dark theme and `fade` to change how pages move, and press **Enter** after each. The palette is an [`RXCommandPalette`](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/SamplerCommands.java) like the one you can add to your own window.

Press **Ctrl+K** (**⌘K** on macOS) to search by component or category. Where available, **Open demo** launches a standalone example and **Open showcase** lets you experiment with properties.

The toolbar lets you switch themes and choose how pages change. Its motion button offers Cards, Blend, Flip (H), Fold (V), Fade and None. For more effects, open **RXTransitionPane** and try **Pick an animation**.

## Component catalog

Each row represents one public, concrete JavaFX `Node` type exported by the [core module](rxcontrols/src/main/java/module-info.java). The root package provides the UI components and `layout` provides the layouts. The count excludes `Cell` subclasses, abstract bases and non-node APIs such as `RXPopover`. Several types can share a Sampler page.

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

![RXDashboardPane in Primer Light with a live chart, weather, switches, storage and release progress](docs/images/dashboard.png)

In the [dashboard example](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXDashboardPaneSamples.java), drag a card to move it or drag its right or bottom edge to resize it. Capture the arrangement with `getLayout()` and restore it with `applyLayout()`.

**Layout animations.** On `RXFlowPane`, `RXTilePane`, `RXMasonryPane` and `RXDashboardPane`, use `addAnimated` or `addAllAnimated` for a fade-in. Items added directly to the list appear immediately. With `animated` enabled, existing items can still glide to their new positions.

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
| `RXSelectBox<T>` | Searchable single or multiple selection with a virtualized popup, optional sections and a customizable selection summary. |
| `RXMenuButton` | Button that opens an RXControls popup menu. |
| `RXSpeedDial` | Main floating action button that expands a group of related actions. |

To restore saved choices in [`RXSelectBox`](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXSelectBoxSamples.java), load the options first. `clearAndSelectItems` replaces the selection and ignores missing values.

```java
RXSelectBox<String> workModes = new RXSelectBox<>();
workModes.setSelectionMode(SelectionMode.MULTIPLE);
workModes.getItems().setAll("Remote", "Hybrid", "On site");
workModes.clearAndSelectItems(List.of("Remote", "Hybrid"));
```

With the default model, removing the last selected option clears the selection. Replacing the entire list retains at most the lead item. To keep multiple selections, copy `getSelectedItems()` before replacing the list and pass the copy to `clearAndSelectItems` afterwards.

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
| `RXMaterialPasswordField` | Material password field with a floating label. The optional reveal button stays at the trailing edge even when the field is empty. |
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

### Date and time views

Embed a view directly in a page or use a picker for text entry and a popup. The [leave request example](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXDateRangeSamples.java) lets a range span weekends while requiring both endpoints to be weekdays.

![RXDateRangeView showing two months and a leave request for ten working days](docs/images/date-range.png)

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
| `RXTransferView<T, K>` | Move items between two searchable lists, reorder either side and save the target order by key. |
| `RXTileView<T>` | Row-virtualized tile grid with sections, marquee selection, and animated column-count changes. |
| `RXMasonryView<T>` | Virtualized masonry view for unequal-height cells. |
| `RXKanbanView<T>` | Column-and-card Kanban view with card actions and movement events. |
| `RXCascaderView<T>` | Inline multi-column hierarchy browser with selection, checks, disabled inheritance, and lazy loading. |
| `RXCascader<T>` | Field and popup shell around `RXCascaderView<T>`. |

In the [CSV export example](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXTransferViewDemo.java), each field name serves as its own key. Pass the full catalog and the saved column order to `load`. Here the source order stays fixed while users can reorder the export columns.

```java
RXTransferView<String, String> columns = new RXTransferView<>(field -> field);
columns.setTargetHeaderText("Export order");
columns.setSourceReorderable(false);
columns.load(List.of("name", "email", "city"), List.of("email", "name"));
```

Single arrows move marked rows. Double arrows move all eligible matches, including rows outside the viewport. Filtering and marking leave the export order unchanged. Save the immutable list from `getTargetKeys()` or observe `targetKeysProperty()` for changes. `getSourceItems()` and `getTargetItems()` return the items of each side in their current order. The [project members example](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXTransferViewSamples.java) uses stable IDs for people with the same name, customizes search with `setFilterFactory` and names the searchable fields with `setSearchPromptText`.

The [Sampler overview](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/HomeTiles.java) pairs a Kanban board and a masonry photo wall with a calendar, a wave indicator and a digital clock.

![Live examples in Primer Dark with a Kanban board, a masonry photo wall and a date range calendar](docs/images/overview.png)

The views and search field also expose these cell types for custom rendering. They are excluded from the component count.

`RXListCell<T>`, `RXListSectionHeaderCell`, `RXTileCell<T>`, `RXTileSectionHeaderCell`, `RXMasonryCell<T>`, `RXKanbanCardCell<T>`, `RXCascaderCell<T>`, and `RXSearchFieldCell<T>`.

### Content, images, and text presentation

| Component | Purpose |
|---|---|
| `RXContentPane` | Minimal bindable single-content Region. |
| `RXDigit` | Decorative single seven-segment numeric glyph. |
| `RXImageView` | Region-based image presentation with contain/cover/fill, insets, and rounded corners. |
| `RXImagePane` | Image-backed Region that also lays out ordinary child content. |
| `RXZoomPane` | [Zoom and pan](#zoom-and-navigation) a photo or interactive diagram and locate individual nodes. |
| `RXZoomNavigator` | Optional overview with a draggable viewport frame over an outline or a single snapshot. |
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

### Navigation, disclosure and menus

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
| `RXNavigationMenu` | Horizontal navigation bar whose items share one panel that slides and resizes from item to item. |

`RXPaginationModel` holds the total, page size, page count and current page. Multiple bars can share one model. `RXPageLoader<T>` exposes the requested rows, loading state and last error, discarding results from superseded requests. `RXPagedPane<T>` combines the model, bar, loader and an `RXStatePane`.

By default the pagination bar sits at the bottom right. To put it above the content and center it in the space between two actions, configure the row on the pane.

```java
paged.setPaginationSide(RXPagedPane.PaginationSide.TOP);
paged.setPaginationLeading(refreshButton);
paged.setPaginationTrailing(exportButton);
paged.setPaginationHalignment(HPos.CENTER);
```

### Dialogs and overlays

| Component | Purpose |
|---|---|
| `RXDrawerPane` | A temporary drawer that slides over the main content. |
| `RXBackdrop` | Standalone animated dimming and input-blocking layer. |
| `RXOverlayPane` | Hosts dialogs, snackbars, tours, navigation menu panels, particle effects and validation feedback above one content node. |
| `RXDialog<R>` | Modal-by-default dialog shown inside an `RXOverlayPane`, with vetoable close and asynchronous result delivery. |
| `RXDialogContent` | Ready-made title/body content for `RXDialog`. |
| `RXDialogContentBase` | Dialog-aware base Region for custom dialog content. |
| `RXCommandPalette` | Searchable list of an application's commands, shown over the nearest `RXOverlayPane` and driven by the keyboard. |
| `RXSnackbarHost` | Queues, displays, replaces and dismisses snackbars. |
| `RXTour` | Step-by-step guided tour that dims an `RXOverlayPane`, leaves each step's target uncovered, and shows a step card beside it. |

Use `RXDialogs` for common dialogs and `RXSnackbars` for brief notifications. `RXPopupMenu` and `RXPopover` open separate popup windows anchored to a node. Opening a popover normally moves focus into its content. Opening it on hover leaves focus where it was.

`RXDialogs.busy(owner, indicator, message)` accepts a custom display-only node and an optional message. For interactive content such as a Cancel button, use `RXDialog` directly.

**Command palette**

Keep one `RXCommandPalette` per window and open it with a button and a key. After the user picks a command, the palette closes, gives the focus back and then calls the handler.

```java
RXCommandPalette palette = new RXCommandPalette();
RXCommand theme = new RXCommand("Change theme");
theme.getChildren().addAll(
        new RXCommand("Light", event -> useLightTheme()),
        new RXCommand("Dark", event -> useDarkTheme()));
RXCommand settings = new RXCommand("Open settings", event -> openSettings());
settings.getKeywords().addAll("preferences", "options");
palette.getCommands().addAll(settings, theme);

Scene scene = new Scene(new RXOverlayPane(root));
scene.getAccelerators().put(KeyCombination.valueOf("Shortcut+Shift+P"), () -> palette.show(root));
```

The [editor example](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXCommandPaletteDemo.java) shares one action between a menu and the palette. Commands can be added, disabled or removed at any time. `getRecentCommands()` lists the last ones run, which come first while the search field is empty.

**Choosing a host**

Wrap the scene root in an `RXOverlayPane` for window-wide overlays. Wrap a smaller region to keep overlays local. The search starts at the owner and uses the nearest pane. To target the outermost pane, use `RXOverlayPane.findOutermost(owner)` and pass the resulting pane, if present, as the owner. Validation hints inside a dialog stay above that dialog and below any later modal dialog.

Dialogs, command palettes, snackbars and tours can follow a popup's owner to an outer pane. Bursts, navigation menu panels and validation feedback need a host in their own window.

If no host is available, showing a dialog, command palette or snackbar, starting a tour or calling `RXNavigationMenu.show(item)` throws `IllegalStateException`. Bursts, user-triggered navigation panels and validation hints log a warning and stay hidden.

## Complete public API index

The component catalog above together with the sections below lists every public top-level type in the packages exported by `module-info.java`. Nested types are documented with their owning class in Javadoc.

### Core models, configuration, and support types

- Animation and display configuration: `RXAnimationTrigger`, `RXImageFit`, `RXItemsJustify`, `RXPlacement`, `RXSliderIndicatorDisplay`, `RXSliderIndicatorPosition`.
- Scrolling configuration: `RXScrollAlignment`, `RXScrollAxis`, `RXScrollBoundaryPolicy`, `RXSmoothScrollMode`, `RXSmoothScrollOptions`, `RXSmoothScrollSupport`, `RXSmoothScroller`.
- Dialog configuration and facade: `RXDialogAware`, `RXDialogs`.
- Command palette model: `RXCommand`.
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
- The stepper uses `RXStep` to describe each step.
- Tab models: `RXTab`, `RXTabEvent`, `RXTabPaneSelectionModel`.
- Timeline model: `RXTimelineItem`.
- Tour model: `RXTourStep`.
- `RXAnimatedButton` and `RXAnimatedLabel` provide the bases for animated buttons and labels.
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

Use [`RXTransitionPane`](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXTransitionPaneSamples.java) to switch between JavaFX nodes. For example, slide from an inbox to a message and reverse the direction when the user goes back.

```java
RXTransitionPane pages = new RXTransitionPane(inbox);
pages.setAnimation(new AnimSlide());
openButton.setOnAction(event -> pages.transitionTo(details, TransitionDirection.FORWARD));
backButton.setOnAction(event -> pages.transitionTo(inbox, TransitionDirection.BACKWARD));
```

Set the animation to `null` for an immediate switch. To create a custom transition, implement `PageAnimation` or extend `PageAnimationBase`. Give each live host its own instance. Each call to `getAnimation(TransitionContext)` must return a fresh JavaFX animation, and `jumpToEnd()` must leave the pages in the same state as normal completion.

The `io.github.leewyatt.rxcontrols.animation.page` package includes the following types.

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
- `RXStepperEvent`
- `RXTileViewActionEvent`
- `RXTimelineItemEvent`
- `RXTourEvent`
- `RXTransitionPaneEvent`

`RXTabEvent` is exported from the root package, and `RXPageLifecycleEvent` from the carousel package.

### Public skins and skin infrastructure

Package `io.github.leewyatt.rxcontrols.skins` exports the default skins so applications can subclass or replace them when necessary:

- Infrastructure and bases: `RXSkinBase`, `RXSkinDisposer`, `RXFieldBaseSkin`, `RXMaterialFieldBaseSkin`.
- General controls: `RXAccordionSkin`, `RXAudioSpectrumSkin`, `RXAvatarSkin`, `RXBadgeSkin`, `RXBarSpinnerSkin`, `RXBorderBeamSkin`, `RXBreadcrumbBarSkin`, `RXCarouselSkin`, `RXCircularProgressIndicatorSkin`, `RXCommandPaletteSkin`, `RXDialogSkin`, `RXDigitSkin`, `RXDotPulseSkin`, `RXDrawerPaneSkin`, `RXDualPaneSkin`, `RXPagedPaneSkin`, `RXPaginationSkin`, `RXPlaceholderSkin`, `RXRibbonBadgeSkin`, `RXSkeletonSkin`, `RXSnackbarHostSkin`, `RXStatePaneSkin`, `RXStepperSkin`, `RXTimelineViewSkin`, `RXTitledPaneSkin`, `RXTourSkin`.
- Buttons and choices: `RXButtonSkin`, `RXCheckBoxSkin`, `RXChipSkin`, `RXChipInputSkin`, `RXChipSetSkin`, `RXCopyButtonSkin`, `RXFillButtonSkin`, `RXFillLabelSkin`, `RXFloatingActionButtonSkin`, `RXHoldButtonSkin`, `RXLineButtonSkin`, `RXLineLabelSkin`, `RXMenuButtonSkin`, `RXMenuListSkin`, `RXNavigationMenuSkin`, `RXRadioButtonSkin`, `RXReactionButtonSkin`, `RXSegmentedControlSkin`, `RXSelectBoxSkin`, `RXSidebarSkin`, `RXSpeedDialSkin`, `RXSwitchButtonSkin`, `RXTabPaneSkin`, `RXTaskButtonSkin`, `RXToggleButtonSkin`, `RXTransitionButtonSkin`, `RXTransitionLabelSkin`.
- Text and number fields: `RXAutoCompleteFieldSkin`, `RXFilterFieldSkin`, `RXMaterialPasswordFieldSkin`, `RXMaterialTextFieldSkin`, `RXPasswordFieldSkin`, `RXSearchFieldSkin`, `RXTextFieldSkin`.
- Date/time controls: `RXCalendarViewSkin`, `RXDatePickerSkin`, `RXDateRangePickerSkin`, `RXDateRangeViewSkin`, `RXDateTimePickerSkin`, `RXDateTimeRangePickerSkin`, `RXDateTimeViewSkin`, `RXMonthPickerSkin`, `RXMonthRangePickerSkin`, `RXMonthRangeViewSkin`, `RXMonthViewSkin`, `RXQuarterPickerSkin`, `RXQuarterRangePickerSkin`, `RXQuarterRangeViewSkin`, `RXQuarterViewSkin`, `RXTimePickerSkin`, `RXTimeRangePickerSkin`, `RXTimeViewSkin`, `RXWeekPickerSkin`, `RXWeekRangePickerSkin`, `RXWeekRangeViewSkin`, `RXWeekViewSkin`, `RXYearPickerSkin`, `RXYearRangePickerSkin`, `RXYearRangeViewSkin`, `RXYearViewSkin`.
- Data views and cells: `RXCascaderCellSkin`, `RXCascaderSkin`, `RXCascaderViewSkin`, `RXKanbanCardCellSkin`, `RXKanbanViewSkin`, `RXListCellSkin`, `RXListSectionHeaderCellSkin`, `RXListViewSkin`, `RXMasonryViewSkin`, `RXTileViewSkin`, `RXTransferViewSkin`.
- Media, text, transition, and value controls: `RXHighlightTextViewSkin`, `RXLrcLineViewSkin`, `RXLrcViewSkin`, `RXColorPickerSkin`, `RXColorViewSkin`, `RXRangeSliderSkin`, `RXRatingSkin`, `RXSeekBarSkin`, `RXSegmentedProgressBarSkin`, `RXSegmentedStepIndicatorSkin`, `RXSliderSkin`, `RXTextViewSkin`, `RXTransitionPaneSkin`, `RXWaveProgressIndicatorSkin`, `RXZoomNavigatorSkin`, `RXZoomPaneSkin`.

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

### Zoom and navigation

Hold Ctrl (Command on macOS) and scroll to zoom around the pointer. Drag the photo to pan or move the frame in the bottom-right overview. The photo opens fitted and can shrink to a quarter of that size. Zooming pauses at fit on the way. `setMaxZoom` limits magnification, 8× by default.

```java
RXZoomPane viewer = new RXZoomPane(new ImageView(image));
RXZoomNavigator map = new RXZoomNavigator(viewer);
StackPane preview = new StackPane(viewer, map);
StackPane.setAlignment(map, Pos.BOTTOM_RIGHT);
```

The navigator captures the whole picture once per content node. Panning and zooming move the frame without recapturing the image, and the frame appears while part of the picture is out of view. Call `map.refreshPreview()` after changing the picture in the same `ImageView`. For content that keeps changing, `PreviewMode.OUTLINE` draws only the outline. The overview takes the proportions of the content. Set its preferred width or height to resize it and the other side follows.

In a diagram, use `viewer.centerOn(card)` after layout to find an offscreen card at the current zoom, `viewer.zoomTo(card)` to fit the card, and `viewer.fitToViewport()` to return to the whole diagram.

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

Place the form inside an `RXOverlayPane` to display hint cards and field icons. Inside a dialog, the hints stay with the dialog that owns the field. Standard JavaFX fields and message labels pick up the validation styles from an RXControls ancestor such as `RXOverlayPane` or `RXFlowPane`.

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
├── docs/images/         Sampler previews
├── rxcontrols/          Core library
├── rxcontrols-samples/  Sampler, Samples, and Showcases
├── pom.xml              Maven reactor
└── LICENSE              Apache License 2.0
```

## Stability

The API may change before the first release. Pin a source revision when evaluating RXControls.

## License

RXControls is licensed under the [Apache License 2.0](LICENSE).
