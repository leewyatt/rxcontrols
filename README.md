<h1 align="center">RXControls</h1>

<p align="center">
  <b>The components JavaFX doesn't ship with.</b><br>
  160+ controls and layouts for JavaFX 17+ desktop applications.
</p>

<p align="center">
  <a href="https://www.jfx-central.com/libraries/rxcontrols"><img alt="Find me on JFXCentral" src="https://img.shields.io/badge/Find_me_on-JFXCentral-blue?logo=googlechrome&logoColor=white"></a>
  <a href="https://central.sonatype.com/artifact/io.github.leewyatt/rxcontrols"><img alt="Maven Central" src="https://img.shields.io/maven-central/v/io.github.leewyatt/rxcontrols"></a>
  <a href="https://javadoc.io/doc/io.github.leewyatt/rxcontrols"><img alt="Javadoc" src="https://javadoc.io/badge2/io.github.leewyatt/rxcontrols/javadoc.svg"></a>
  <img alt="Java 17+" src="https://img.shields.io/badge/Java-17%2B-orange">
  <img alt="JavaFX 17+" src="https://img.shields.io/badge/JavaFX-17%2B-blue">
  <a href="LICENSE"><img alt="License: Apache 2.0" src="https://img.shields.io/badge/license-Apache%202.0-green"></a>
</p>

<p align="center">
  English | <a href="README_zh.md">中文</a>
</p>

<p align="center">
  <a href="#run-the-sampler">Run the Sampler</a> ·
  <a href="#installation">Installation</a> ·
  <a href="#quick-start">Quick start</a> ·
  <a href="#components">Components</a> ·
  <a href="#guides">Guides</a> ·
  <a href="https://javadoc.io/doc/io.github.leewyatt/rxcontrols">Javadoc</a>
</p>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/hero-dark.png">
  <img alt="RXSampler overview with a Kanban board, a date range calendar, a wave progress indicator, a seven-segment clock, a masonry photo wall, a stacked area chart, progress rings and an audio spectrum" src="docs/images/hero-light.png">
</picture>

## Highlights

- **Application building blocks.** Kanban boards, masonry walls, editable dashboards, transfer lists, cascaders, a command palette and guided tours.
- **Every date and time value.** Inline views and popup pickers for dates, weeks, months, quarters, years, times and their ranges.
- **Forms that check themselves.** Labels and inputs lined up in columns, synchronous and server-side rules, hint cards and field icons, wizard steps that wait for their checks, and a record of what was edited.
- **Large collections.** Virtualized lists, tables, trees, tile grids, masonry walls and free-form canvases. The table adds frozen columns, sorting and cell editing.
- **Charts.** Donuts, roses, radial bars, lines, bars, ranges, waterfalls, streams, funnels, sankey and chord diagrams, radar, heatmap, treemap and bullet charts, a gauge and sparklines that move from one state of the data to the next.
- **Motion.** 70+ page transitions, particle bursts, border beams, ripples, animated fills and smooth scrolling.
- **Plain JavaFX.** Standard properties, JavaFX CSS and replaceable skins, for Modena and every AtlantaFX theme. A named Java module whose only JavaFX dependency is `javafx-controls`.

## Gallery

<table>
  <tr>
    <td width="50%" valign="top">
      <img alt="The command palette of RXSampler finds the dark theme command and switches the window to a dark theme" src="docs/images/command-palette.gif"><br>
      <b>Command palette.</b> Every command of a window, one search away.
    </td>
    <td width="50%" valign="top">
      <img alt="A quote card changes with the Cube, Shatter, Wipe and Swap page transitions" src="docs/images/page-transitions.gif"><br>
      <b>Page transitions.</b> 70+ animations for <code>RXTransitionPane</code>, or your own.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img alt="A card is dragged from the To do column of a Kanban board to In progress" src="docs/images/kanban.gif"><br>
      <b>Kanban board.</b> Drag cards within and between columns.
    </td>
    <td width="50%" valign="top">
      <img alt="Confetti bursts from a checkout button" src="docs/images/bursts.gif"><br>
      <b>Particle bursts.</b> Confetti, hearts, fireworks and more, from any node.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img alt="A Sankey diagram of energy from source to use, a radar chart of two designs, a chord chart of trips between cities and a stream chart of music genres" src="docs/images/charts.png"><br>
      <b>Charts.</b> 14 kinds, with legends, tooltips and smooth changes of the data.
    </td>
    <td width="50%" valign="top">
      <img alt="BBCode source on the left, and on the right the same text with a heading, a quote, a list, a table and a code block" src="docs/images/bbcode-view.png"><br>
      <b>Formatted text.</b> BBCode with quotes, lists, tables, code and your own tags.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img alt="A project table with check boxes, status tags, progress bars, a summary row and an Open button that stays put while the other columns scroll" src="docs/images/table-view.png"><br>
      <b>Tables.</b> Frozen columns, sorting, filter buttons, a summary row and any node in a cell.
    </td>
    <td width="50%" valign="top">
      <img alt="A pixel-art village with villagers, houses and an overview map, drawn by RXSpatialView" src="docs/images/spatial-view.png"><br>
      <b>Virtualized canvases.</b> A world of 21,000 items; only the ones in view have cells.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img alt="A guided tour dims a project dashboard and shows a welcome step" src="docs/images/tour.png"><br>
      <b>Guided tours.</b> Dim the window, leave each target uncovered and explain it.
    </td>
    <td width="50%" valign="top">
      <img alt="An editable dashboard with a stock chart, weather, room switches, storage, release progress, on-call staff and revenue cards" src="docs/images/dashboard.png"><br>
      <b>Editable dashboards.</b> Users drag and resize cards; save and restore the layout.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img alt="An organization chart in a zoom pane with an overview map beside it" src="docs/images/zoom-pane.png"><br>
      <b>Zoom and pan.</b> Photos and diagrams, with an overview map and find-a-node.
    </td>
    <td width="50%" valign="top">
      <img alt="Two months side by side with a leave request of ten workdays selected" src="docs/images/date-range.png"><br>
      <b>Date ranges.</b> Two months side by side, with rules for the endpoints.
    </td>
  </tr>
</table>

## Getting started

### Requirements

- JDK 17 or later.
- JavaFX 17 or later, declared in your own build. RXControls does not bring JavaFX along, so your application chooses the JavaFX version.

### Installation

Maven:

```xml
<dependency>
    <groupId>io.github.leewyatt</groupId>
    <artifactId>rxcontrols</artifactId>
    <version>12.3.0</version>
</dependency>
```

Gradle (Kotlin DSL):

```kotlin
implementation("io.github.leewyatt:rxcontrols:12.3.0")
```

> **Coming from RXControls 8.x or 11.x?** RXControls 12 is a rewrite for JavaFX 17 and later, with a new group ID and new packages under `io.github.leewyatt.rxcontrols`. Versions 8.x and 11.x were published through JitPack as `com.github.leewyatt:rxcontrols`, with packages under `com.leewyatt.rxcontrols`. Their API is not compatible with RXControls 12. From RXControls 12 on, version numbers follow semantic versioning and no longer track the JavaFX version.

### Java modules

The `rxcontrols` module requires `javafx.controls` transitively. For the quick start below, export the application package to `javafx.graphics` so JavaFX can launch it.

```java
module com.example.application {
    requires rxcontrols;
    exports com.example.application to javafx.graphics;
}
```

### Quick start

RXControls loads its bundled styles automatically when you use Modena. This example is a small Kanban board. Save it as `HelloRxControls.java` in the `com.example.application` package.

```java
package com.example.application;

import io.github.leewyatt.rxcontrols.RXKanbanColumn;
import io.github.leewyatt.rxcontrols.RXKanbanView;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.util.List;

public class HelloRxControls extends Application {

    @Override
    public void start(Stage stage) {
        RXKanbanView<String> board = new RXKanbanView<>();
        board.getColumns().setAll(List.of(
                column("To do", "Design icons", "Write the docs", "Review PR #42"),
                column("In progress", "Drag and drop", "Dark theme"),
                column("Done", "Project setup")));
        board.setPrefCardHeight(56);
        board.setColumnReorderEnabled(true);

        stage.setScene(new Scene(board, 900, 420));
        stage.setTitle("RXControls");
        stage.show();
    }

    private static RXKanbanColumn<String> column(String title, String... cards) {
        RXKanbanColumn<String> column = new RXKanbanColumn<>(title);
        column.getCards().setAll(cards);
        return column;
    }
}
```

Drag cards within a column or to another one, and drag a column by its header to move it. Before you add dialogs, snackbars or validation messages, wrap the scene root in an [`RXOverlayPane`](docs/overlays.md).

The samples module has a similar board in [`RXKanbanViewDemo`](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXKanbanViewDemo.java).

To use an AtlantaFX theme, see [Themes and CSS](docs/themes-and-css.md).

## Run the Sampler

RXSampler shows the components with live examples. Run these commands from the repository root; the examples live in the separate `rxcontrols-samples` module.

```bash
mvn -pl rxcontrols -am install -DskipTests
mvn -pl rxcontrols-samples javafx:run
```

Until you choose a language, RXSampler uses your system language or falls back to English if it isn't supported. The globe menu in the toolbar lets you switch between English, Simplified or Traditional Chinese, French, German, Italian, Japanese, Korean, Brazilian Portuguese, Spanish and Swedish. RXSampler remembers your language, theme and page transition the next time you launch it.

Switching languages keeps your page, theme, transition and sidebar settings. Choose **None** under **Page transition** to skip the language fade. Embedded examples start over. Standalone demos and showcases keep their original text.

Press **Ctrl+Shift+P** (**⌘⇧P** on macOS) to open the command palette. Type `switch` to open a page, `dark` to pick a dark theme and `fade` to change how pages move, and press **Enter** after each. The palette is an [`RXCommandPalette`](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/SamplerCommands.java) like the one you can add to your own window.

Press **Ctrl+K** (**⌘K** on macOS) to search by component or category. Where available, **Open demo** launches a standalone example and **Open showcase** lets you experiment with properties.

The toolbar lets you switch themes and choose how pages change. Its motion button offers Cards, Blend, Flip (H), Fold (V), Fade and None. For more effects, open **RXTransitionPane** and try **Pick an animation**.

## Components

The 17 categories below follow the order in RXSampler. Each listed type counts separately, even when several share a page.

<details>
<summary><b>Buttons</b> · 13 · line, fill, hold, copy, task and reaction buttons, toggles, menus and speed dials</summary>

| Component | Purpose |
|---|---|
| `RXButton` | Standard JavaFX Button semantics with bounded ripple and state overlay feedback. |
| `RXTransitionButton` | Button with normal and alternate content faces joined by a page transition. |
| `RXLineButton` | Button with a reversible line decoration. |
| `RXFloatingActionButton` | Floating-action-button presentation built on `RXButton`. |
| `RXFillButton` | Button with a reversible fill decoration. |
| `RXHoldButton` | Fires only after the user holds it for a configured duration. |
| `RXCopyButton` | Copies generated `ClipboardContent` and shows temporary copied feedback. |
| `RXTaskButton` | Displays pending, succeeded, and failed faces for externally managed work. |
| `RXReactionButton` | Like/favorite/bookmark toggle with icon-pop and particle-burst feedback. |
| `RXToggleButton` | ToggleButton semantics with RXControls ripple and state feedback. |
| `RXRadioToggleButton` | Button-shaped radio choice that does not deselect itself when already selected. |
| `RXMenuButton` | Button that opens an RXControls popup menu. |
| `RXSpeedDial` | Main floating action button that expands a group of related actions. |

</details>

<details>
<summary><b>Selection</b> · 12 · check boxes, radio buttons, switches, segmented controls, chips, select boxes, transfer lists, cascaders and color pickers</summary>

| Component | Purpose |
|---|---|
| `RXCheckBox` | JavaFX CheckBox two/three-state semantics with custom feedback and visuals. |
| `RXRadioButton` | JavaFX RadioButton semantics with custom feedback and visuals. |
| `RXSwitchButton` | Track-and-thumb on/off switch for immediate settings. |
| `RXSegmentedControl<T>` | Compact choice group backed by `RXSegmentedItem<T>` values. |
| `RXChip` | Selectable, actionable, or closable compact label. |
| `RXChipSet` | Layout and selection manager for a collection of `RXChip` nodes. |
| `RXSelectBox<T>` | Searchable single or multiple selection with a virtualized popup, optional sections and a customizable selection summary. |
| `RXTransferView<T, K>` | Move items between two searchable lists, reorder either side and save the target order by key. |
| `RXCascader<T>` | Field and popup shell around `RXCascaderView<T>`. |
| `RXCascaderView<T>` | Inline multi-column hierarchy browser with selection, checks, disabled inheritance, and lazy loading. |
| `RXColorPicker` | Color swatch field that opens an `RXColorView` in a popup; edits apply live and `onAction` fires once per completed edit. |
| `RXColorView` | Embeddable color panel: saturation/brightness area, hue and opacity sliders, hex/RGB/HSB inputs, optional clear button and collapsible preset groups. |

</details>

<details>
<summary><b>Sliders &amp; Rating</b> · 4 · sliders, range sliders, media seek bars and ratings</summary>

| Component | Purpose |
|---|---|
| `RXSlider` | Material single-value Slider with ticks, halo, and configurable value indicator. |
| `RXRangeSlider` | Two-thumb low/high range editor with range dragging and minimum gap support. |
| `RXSeekBar` | Normalized media seek bar with primary progress, secondary/buffer progress, and seeking state. |
| `RXRating` | Star rating that draws any fraction exactly, takes whole, half or free-fraction steps, and previews on hover without committing. |

</details>

<details>
<summary><b>Form Inputs</b> · 15 · text, password and number fields, their Material variants, a number spinner, chip input and file uploads</summary>

| Component | Purpose |
|---|---|
| `RXTextField` | TextField with leading/trailing node slots and independent text padding. |
| `RXPasswordField` | PasswordField with node slots and a password-reveal option. |
| `RXIntegerField` | Strongly typed `Integer` input with parsing, commit, and range rules. |
| `RXLongField` | Strongly typed `Long` input. |
| `RXDoubleField` | Strongly typed `Double` input. |
| `RXDecimalField` | Precise decimal input for `BigDecimal`-style models and localized formatting. |
| `RXNumberSpinner` | Number with two buttons in six layouts: click or hold to step, or click the number and type. Whole or decimal steps, limits and any `NumberFormat`; the digits roll to the new value. |
| `RXMaterialTextField` | Material-style text field with floating-label presentation. |
| `RXMaterialPasswordField` | Material password field with a floating label. The optional reveal button stays at the trailing edge even when the field is empty. |
| `RXMaterialIntegerField` | Material-style `Integer` input. |
| `RXMaterialLongField` | Material-style `Long` input. |
| `RXMaterialDoubleField` | Material-style `Double` input. |
| `RXMaterialDecimalField` | Material-style precise decimal input. |
| `RXChipInput<T>` | Multi-value text input that turns committed values into chips. |
| `RXFileUploadView` | Takes files by drag and drop, file dialog or paste, checks type, size and count, and lists each file with a thumbnail and its upload state. Optionally takes the files of dropped folders and lets the user reorder the list. The transfer itself is a function of the application that returns a `CompletionStage`; the control queues, cancels and retries. |

</details>

<details>
<summary><b>Search &amp; Autocomplete</b> · 4 · search fields, filters and autocomplete for new or existing text fields</summary>

| Component | Purpose |
|---|---|
| `RXSearchField<T>` | Search field that lists recent searches and every result of an asynchronous suggestion source in one scrollable popup. |
| `RXFilterField` | Filter box for content that follows every keystroke; earlier filters are listed only on request. |
| `RXAutoCompleteField` | String-oriented, FXML-friendly local autocomplete text field. |
| `RXAutoCompletion<T>` | Generic, code-first alternative to `RXAutoCompleteField`: attaches the same suggestions to any existing JavaFX `TextField`. |

</details>

<details>
<summary><b>Date &amp; Time</b> · 26 · inline views and popup pickers for dates, times, weeks, months, quarters, years and their ranges</summary>

| Value | Inline view | Picker |
|---|---|---|
| `LocalDate` | `RXCalendarView` | `RXDatePicker` |
| `RXDateRange` | `RXDateRangeView` | `RXDateRangePicker` |
| `LocalDateTime` | `RXDateTimeView` | `RXDateTimePicker` |
| `RXDateTimeRange` | — | `RXDateTimeRangePicker` |
| `LocalTime` | `RXTimeView` | `RXTimePicker` |
| `RXTimeRange` | — | `RXTimeRangePicker` |
| Whole week, as `LocalDate` | `RXWeekView` | `RXWeekPicker` |
| Whole-week `RXDateRange` | `RXWeekRangeView` | `RXWeekRangePicker` |
| `YearMonth` | `RXMonthView` | `RXMonthPicker` |
| `RXMonthRange` | `RXMonthRangeView` | `RXMonthRangePicker` |
| `RXYearQuarter` | `RXQuarterView` | `RXQuarterPicker` |
| `RXQuarterRange` | `RXQuarterRangeView` | `RXQuarterRangePicker` |
| `Year` | `RXYearView` | `RXYearPicker` |
| `RXYearRange` | `RXYearRangeView` | `RXYearRangePicker` |

</details>

<details>
<summary><b>Data Views</b> · 9 · lists, tables, trees, hierarchy charts, tiles, masonry layouts, spatial canvases, Kanban boards and timelines</summary>

| Component | Purpose |
|---|---|
| `RXListView<T>` | Single-column virtualized list with variable-height rows, sections, sticky/collapsible headers, and multiple selection. |
| `RXTableView<S>` | Table virtualized in both directions, with nested headers, frozen columns, sorting, columns reordered by dragging, a cell cursor, cell editing, row number and check-box columns, pinned rows, and a summary row. |
| `RXTreeView<T>` | Virtualized tree of `TreeItem`s with filtering, branches that load page by page, and moving items by dragging or from the keyboard. |
| `RXHierarchyView<T>` | Hierarchy of `TreeItem`s as cards connected by lines, such as an organization chart, growing in any of four directions. |
| `RXTileView<T>` | Row-virtualized tile grid with sections, marquee selection, and animated column-count changes. |
| `RXMasonryView<T>` | Virtualized masonry view for unequal-height cells. |
| `RXSpatialView<T>` | Virtualized canvas for thousands of cards at positions of their own, such as floor plans and device walls. |
| `RXKanbanView<T>` | Column-and-card Kanban view with card actions and movement events. |
| `RXTimelineView` | Equally spaced event/order/history timeline backed by `RXTimelineItem`. |

</details>

<details>
<summary><b>Charts</b> · 14 · chord charts, donuts, roses, rings, lines, bars, ranges and waterfalls, stream, radar, heatmap, treemap, funnel, sankey and bullet charts, a gauge, and sparklines</summary>

| Component | Purpose |
|---|---|
| `RXChordChart` | How strongly a few things are connected, as ribbons across a ring. |
| `RXDonutChart` | Shares of a whole as a ring with the total or a node of your own in the middle, or as a pie. |
| `RXRoseChart` | Amounts as petals of the same angle whose areas show the values, such as the months of a year. |
| `RXRadialBarChart` | A few values as rings on their tracks, labeled where they start. |
| `RXCartesianChart` | [Lines, areas, bars, ranges and waterfalls](docs/charts.md) over common categories, mixed or stacked, upright or lying, with a second value axis and live data. |
| `RXStreamChart` | Bands that flow around a line through the middle and show how the parts of a whole come and go. |
| `RXRadarChart` | A few series compared in several respects, on a polygonal or round grid. |
| `RXHeatmapChart` | Table of values as colored cells with a color scale. |
| `RXTreemapChart` | Shares of a whole as tiles, also when there are many. |
| `RXFunnelChart` | The stages of a process with how many get to each, upright or lying. |
| `RXSankeyChart` | Amounts that flow from stage to stage, split and join, laid out by the chart itself. |
| `RXBulletChart` | Values against their targets, one bar per row. |
| `RXGauge` | A single value on a segmented or continuous arc, up to a full circle. |
| `RXSparkline` | The course of a row of numbers as a line, an area or bars in the size of a line of text, also in table cells. |

</details>

<details>
<summary><b>Text Display</b> · 8 · selectable, highlighted and formatted text, animated labels, rolling numbers and digital displays</summary>

| Component | Purpose |
|---|---|
| `RXTextView` | Selectable and copyable wrapping read-only text. |
| `RXHighlightTextView` | `RXTextView` with literal or regular-expression keyword highlighting. |
| `RXBBCodeView` | Formatted, selectable text from BBCode, with links, images, lists, tables, quotes, code and tags of your own. |
| `RXTransitionLabel` | Text display that animates text replacement. |
| `RXNumberFlow` | Number whose changed digits roll to the next value while its width follows, in any `NumberFormat`. |
| `RXFillLabel` | Label with a reversible fill decoration. |
| `RXLineLabel` | Label with a reversible line decoration. |
| `RXDigit` | Decorative single seven-segment numeric glyph. |

</details>

<details>
<summary><b>Images &amp; Audio</b> · 9 · avatars, images, clipping, zoom and pan, audio spectra and synchronized lyrics</summary>

| Component | Purpose |
|---|---|
| `RXAvatar` | Circular or rounded avatar with image, initials, and default-icon fallback. |
| `RXImageView` | Region-based image presentation with contain/cover/fill, insets, and rounded corners. |
| `RXImagePane` | Image-backed Region that also lays out ordinary child content. |
| `RXClipPathImageView` | Cover-fit image clipped by a built-in or custom SVG path. |
| `RXZoomPane` | [Zoom and pan](docs/zoom-pane.md) a photo or interactive diagram and locate individual nodes. |
| `RXZoomNavigator` | Optional overview with a draggable viewport frame over an outline or a single snapshot. |
| `RXAudioSpectrum` | Canvas spectrum visualizer fed with magnitude arrays and a pluggable renderer. |
| `RXLrcView` | Scrolling synchronized lyric view with manual browsing and follow recovery. |
| `RXLrcLineView` | Single-current-line lyric view with page transitions. |

</details>

<details>
<summary><b>Feedback &amp; Status</b> · 12 · badges, ribbons, progress rings and bars, spinners, skeletons and empty states</summary>

| Component | Purpose |
|---|---|
| `RXBadge` | Count, text, or dot indicator attached to a content corner or used standalone. |
| `RXRibbonBadge` | Folded text ribbon crossing the top start/end edge of content. |
| `RXCircularProgressIndicator` | Determinate/indeterminate circular ProgressIndicator with optional center content. |
| `RXWaveProgressIndicator` | Circular water-level ProgressIndicator with animated wave layers. |
| `RXSegmentedProgressBar` | Determinate or indeterminate horizontal segmented progress. |
| `RXSegmentedStepIndicator` | Passive completed/current step presentation with interaction-request events. |
| `RXBarSpinner` | Decorative indeterminate activity made from animated bars. |
| `RXDotPulse` | Decorative indeterminate activity made from animated dots. |
| `RXSkeleton` | Rectangle, circle, or text-line skeleton with optional shimmer. |
| `RXSkeletonPane` | Switches between skeleton and real-content slots. |
| `RXPlaceholder` | Graphic, title, description, and action presentation for empty or error states. |
| `RXStatePane` | Content/empty/error replacement axis plus an independent loading overlay. |

</details>

<details>
<summary><b>Dialogs &amp; Overlays</b> · 10 · dialogs, a command palette, popovers, drawers, snackbars and guided tours</summary>

| Component | Purpose |
|---|---|
| `RXOverlayPane` | Hosts dialogs, snackbars, tours, navigation menu panels, particle effects and validation feedback above one content node. |
| `RXDialog<R>` | Modal-by-default dialog shown inside an `RXOverlayPane`, with vetoable close and asynchronous result delivery. |
| `RXDialogContent` | Ready-made title/body content for `RXDialog`. |
| `RXDialogContentBase` | Dialog-aware base Region for custom dialog content. |
| `RXCommandPalette` | Searchable list of an application's commands, shown over the nearest `RXOverlayPane` and driven by the keyboard. |
| `RXPopover` | Popup window anchored to a node. Opening it normally moves focus into its content; opening it on hover leaves focus where it was. |
| `RXDrawerPane` | A temporary drawer that slides over the main content. |
| `RXSnackbarHost` | Queues, displays, replaces and dismisses snackbars. |
| `RXTour` | Step-by-step guided tour that dims an `RXOverlayPane`, leaves each step's target uncovered, and shows a step card beside it. |
| `RXBackdrop` | Standalone animated dimming and input-blocking layer. |

</details>

<details>
<summary><b>Navigation &amp; Pagination</b> · 8 · sidebars, navigation menus, tabs, breadcrumbs, steppers and pagination</summary>

| Component | Purpose |
|---|---|
| `RXSidebar` | Permanent hierarchical sidebar with expanded and mini modes. |
| `RXNavigationMenu` | Horizontal navigation bar whose items share one panel that slides and resizes from item to item. |
| `RXMenuList` | Inline list of RXControls menu models. |
| `RXTabPane` | Tab container backed by styleable `RXTab` models. |
| `RXBreadcrumbBar<T>` | Root-to-current path with navigation requests, branch menus, and middle-item overflow. |
| `RXStepper` | Steps of a long task, horizontal or vertical: headers that show the current, completed, and failed steps, and the content of the current step. Going forward validates each step through `RXStep.Validation`. |
| `RXPagination` | Page buttons between previous and next, with compact and editable compact modes, a total, a page size selector, and a page jumper. |
| `RXPagedPane<T>` | Loads remote results one page at a time and handles loading, empty and error views with retry. Place the pagination row above or below the content and add controls at either end. |

</details>

<details>
<summary><b>Expansion &amp; Switching</b> · 5 · accordions, collapsible panes, two-sided views, page transitions and carousels</summary>

| Component | Purpose |
|---|---|
| `RXAccordion` | Coordinates single or multiple expansion across `RXTitledPane` children. |
| `RXTitledPane` | Standalone collapsible header/body panel with lazy content support. |
| `RXDualPane` | Switches between two persistent content faces without changing its preferred size. |
| `RXTransitionPane` | Animates each replacement of one arbitrary content node. |
| `RXCarousel` | Indexed page carousel with direct pages or lazy page factories. |

</details>

<details>
<summary><b>Layout</b> · 11 · boxes, responsive grids, flow, tile and masonry panes, forms and editable dashboards</summary>

| Component | Purpose |
|---|---|
| `RXBox` | One-dimensional horizontal or vertical layout with grow, margin, per-child alignment, and baseline support. |
| `RXRow` | Responsive grid row that resolves breakpoint-specific column specifications. |
| `RXCol` | Grid column/content host used with `RXRow`. |
| `RXFlowPane` | Wrapping flow layout with separate block, run, and item alignment controls. |
| `RXTilePane` | Non-virtualized responsive tile grid for existing nodes, with distribution and reorder animation. |
| `RXMasonryPane` | Non-virtualized masonry layout for existing nodes, including spans and breakpoint-aware columns. |
| `RXFormPane` | Form layout: labels as wide as the longest one, inputs in one or more columns, and labels above the inputs where space is tight. |
| `RXFormItem` | One entry of an `RXFormPane`: a label, any input, a required mark, a help text and the messages of its validation. |
| `RXDashboardPane` | Editable dashboard: cards on a grid of fixed columns and row height that users drag and resize, with layout snapshots to save and restore. |
| `RXDashboardCard` | Card container used with `RXDashboardPane`: content, stable ID, lock, span limits and an optional drag handle. |
| `RXContentPane` | Minimal bindable single-content Region. |

</details>

<details>
<summary><b>Motion &amp; Effects</b> · 5 · entrances and exits, particle bursts, border beams, ripples and smooth scrolling</summary>

| Component | Purpose |
|---|---|
| `RXReveal` | [Shows and hides nodes](docs/reveal.md) of any layout one after the other, when they come into view or by command. |
| `RXBursts` | Plays particle bursts from any node or local coordinate, drawn in the nearest `RXOverlayPane` above that node; `RXBurstOptions` configures a burst. |
| `RXBorderBeam` | Decorative highlights travelling around a content node's border. |
| `RXRipplePane` | Adds bounded ripple and hover feedback to arbitrary content without inventing button semantics. |
| `RXSmoothScroller` | Smooth scrolling for a JavaFX `ScrollPane`, installed with `RXSmoothScrollSupport`: animated wheel input, `scrollBy` and `scrollTo(node)`. |

</details>

<details>
<summary><b>Utilities</b> · 4 · value streams, a showing property, form validation and change tracking</summary>

| Component | Purpose |
|---|---|
| `RXStreams` | Value streams on the JavaFX Application Thread: combine property values, debounce or throttle input, track busy state and discard stale results. |
| `RXTreeShowingProperty` | Observes whether a node is effectively showing through its ancestor, Scene and Window chain. |
| `RXValidator` | Checks the inputs of a form with synchronous and asynchronous rules; `RXValidationFeedback` shows the results on its fields. |
| `RXChangeTracker` | Tells whether values were edited, resets them, and keeps edits made while a save runs. Works with any layout. |

</details>

## Guides

- [Themes and CSS](docs/themes-and-css.md): style classes, `-rx-*` properties, the CSS reference and the AtlantaFX bridge.
- [Layouts](docs/layouts.md): forms, dashboard layouts you can save and restore, and animated adds and removals.
- [Selection and text input](docs/selection-and-input.md): restoring saved choices, choosing between `RXFilterField` and `RXSearchField`, and number spinners and rolling numbers.
- [Data views and paging](docs/data-views.md): trees, tables, hierarchy charts, virtualized canvases, transfer lists, cells for custom rendering, pagination and paged loading.
- [Charts](docs/charts.md): choosing a chart, changing data, mixed and live charts, range areas, waterfalls, funnels, streams, sankey and chord diagrams, colors, the gauge, and sparklines in tables.
- [Formatted text from BBCode](docs/bbcode.md): the supported tags, live previews, tags of your own and text from strangers.
- [Dialogs and overlays](docs/overlays.md): dialogs, popovers, the command palette and where overlays are shown.
- [Form validation](docs/form-validation.md): checks, rules that ask a server, messages under the inputs, hint cards, validated wizard steps, and saving only what was edited.
- [Value streams](docs/value-streams.md): debounced input, stale results and events shared between components.
- [Page transitions](docs/page-transitions.md): switching content with an animation, and writing your own.
- [Entrance and exit animations](docs/reveal.md): showing and hiding nodes of a page in turn, replaying an entrance, and entrances on scroll.
- [Zoom and navigation](docs/zoom-pane.md): zooming photos and diagrams, and finding nodes in them.
- [Smooth scrolling](docs/smooth-scrolling.md): animated scrolling in a `ScrollPane` by pixels or to a node, and the built-in scrolling of the virtualized views.

The [Javadoc](https://javadoc.io/doc/io.github.leewyatt/rxcontrols) covers every public type. Open the [CSS reference](rxcontrols-samples/src/main/resources/html/css-reference.html) in a local browser to search by control, property or selector and copy rules into your stylesheet.

## Building from source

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
├── docs/                Guides and README images
├── licenses/            License texts of third-party code
├── rxcontrols/          Core library
├── rxcontrols-samples/  Sampler, Samples, and Showcases
├── pom.xml              Maven reactor
├── LICENSE              Apache License 2.0
└── NOTICE               Third-party notices
```

## Acknowledgements

RXControls contains code derived from two open-source projects:

- `RXFieldBaseSkin` is a modified version of `CustomTextFieldSkin` from [ControlsFX](https://github.com/controlsfx/controlsfx), licensed under the BSD 3-Clause License.
- The drag rules of `RXDashboardPane` are ported from [gridstack.js](https://github.com/gridstack/gridstack.js) 14.1.1, licensed under the MIT License.

Their license texts are in [NOTICE](NOTICE) and [licenses](licenses), and the jar carries them in `META-INF`.

The designs of some components were inspired by the work of [Gleidson28](https://github.com/Gleidson28) (the carousel and the fill button), [Yuichi Sakuraba](https://gist.github.com/skrb/1c62b77ef7ddb3c7adf4) (the soft page transition) and [Swiper](https://swiperjs.com/) (the carousel).

Thanks to [AtlantaFX](https://github.com/mkpaz/atlantafx): RXControls supports all of its themes, and its BBCode support gave us the idea to make `RXBBCodeView`.

The pictures in the Sampler and the demos are AI-generated.

## License

RXControls is licensed under the [Apache License 2.0](LICENSE). The third-party code listed above keeps its own license.
