# RXControls

中文 | [English](README.md)

RXControls 是面向桌面应用的 JavaFX 17+ 控件库，包含 **128 个 UI 组件** 和 **8 个布局组件**。你可以用它实现可搜索的多选框、日期范围选择器、虚拟化看板和可编辑的仪表盘。

[运行 Sampler](#运行-sampler) · [安装](#安装) · [快速开始](#快速开始) · [组件目录](#组件目录) · [公开 API](#完整公开-api-索引)

![RXSampler 中的 RXChip 示例，展示筛选标签、可移除标签、状态颜色和快捷回复](docs/images/sampler.png)

打开 RXSampler 中的 [RXChip 示例](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXChipSamples.java)，试试筛选食谱、移除标签或选择快捷回复。

## 主要特性

- 用普通 JavaFX 节点搭建响应式布局，用[虚拟化数据视图](#虚拟化数据视图)展示大型集合。
- 将[日期与时间选择器](#日期与时间-picker)、可搜索的多选框和[表单验证](#表单验证)组合使用，支持同步和异步规则。
- 用 [RXStreams](#值流与事件通信) 实现组件间事件通信、输入防抖和过期结果处理。
- 为界面添加[页面转场](#页面转场)、填充动画、粒子效果和[平滑滚动](#平滑滚动)。
- 通过 JavaFX CSS 和可替换的 Skin 定制外观。核心模块的 JavaFX 依赖只有 `javafx-controls`，支持 Modena 和 [AtlantaFX](#主题与-css)。

## 环境要求

- JDK 17 或更高版本。
- JavaFX 17 或更高版本；项目当前使用 JavaFX `17.0.13` 构建。
- Maven。

## 安装

### 从当前源码构建

首个 Maven Central 版本尚未发布。在仓库根目录执行以下命令，将父 POM 和核心库安装到本地 Maven 仓库。

```bash
mvn -pl rxcontrols -am install -DskipTests
```

在应用的 `pom.xml` 中添加以下依赖。

```xml
<dependency>
    <groupId>io.github.leewyatt</groupId>
    <artifactId>rxcontrols</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Java 模块

`rxcontrols` 模块传递依赖 `javafx.controls`。运行下方的快速开始示例时，需要将应用类所在的包导出给 `javafx.graphics`，以便 JavaFX 启动应用。

```java
module com.example.application {
    requires rxcontrols;
    exports com.example.application to javafx.graphics;
}
```

模块导出以下包。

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

## 快速开始

使用 Modena 主题时，RXControls 会自动加载内置样式。在 `com.example.application` 包内新建 `HelloRxControls.java` 即可试用。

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
        list.getItems().setAll("响应式布局", "虚拟化视图", "动画控件");

        RXButton addButton = new RXButton("添加项目");
        addButton.setOnAction(event -> list.getItems().add("新项目"));

        BorderPane root = new BorderPane(list);
        root.setBottom(addButton);

        stage.setScene(new Scene(new RXOverlayPane(root), 640, 420));
        stage.setTitle("RXControls");
        stage.show();
    }
}
```

示例用 [`RXOverlayPane`](#对话框与覆盖层) 包住根节点，方便后续显示对话框、消息条和验证提示。如果界面只有列表和按钮，可以直接使用 `BorderPane` 作为根节点。

## 主题与 CSS

在本地浏览器打开 [CSS 参考页](rxcontrols-samples/src/main/resources/html/css-reference.html)，可以按组件、属性或选择器搜索，并把规则复制到应用的样式表中。

每个组件都会通过 JavaFX style class 暴露根节点和内部结构。自定义 styleable property 使用 `-rx-*` 前缀，JavaFX 标准属性仍使用 `-fx-*` 名称；和 JavaFX 某个属性同名、同类型、同语义的属性也沿用 `-fx-*` 名称（例如 `RXFlowPane` 的 `-fx-hgap`，同 `FlowPane`）。

```css
.rx-button.primary {
    -fx-background-color: -fx-accent;
    -fx-text-fill: white;
}

.rx-badge.danger > .label {
    -fx-font-size: 11px;
}
```

默认主题从 Modena 调色板派生颜色。AtlantaFX 应用在设置 Application user-agent stylesheet 后，可以安装主题桥：

```java
Application.setUserAgentStylesheet(new PrimerDark().getUserAgentStylesheet());
RXAtlantaFXThemeBridge.install(scene);
```

主题桥不会让核心模块产生 AtlantaFX 编译期依赖。每个显示 RXControls 的 Scene 都需要安装一次；切回 Modena 时应卸载主题桥。

## 运行 Sampler

在仓库根目录执行以下命令即可启动 [RXSampler](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/RXSampler.java)。示例代码位于独立的 `rxcontrols-samples` 模块中。

```bash
mvn -pl rxcontrols -am install -DskipTests
mvn -pl rxcontrols-samples javafx:run
```

按 **Ctrl+Shift+P**（macOS 上为 **⌘⇧P**）可以打开命令面板。依次输入 `switch` 打开页面、`dark` 选择深色主题、`fade` 更换页面转场，每次按 **Enter** 确认。它就是一个 [`RXCommandPalette`](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/SamplerCommands.java)，你也可以加到自己的窗口里。

按 **Ctrl+K**（macOS 上为 **⌘K**）可以按组件名或分类名搜索。提供 **Open demo** 的页面可以打开独立示例，提供 **Open showcase** 的页面可以交互式调整属性。

工具栏支持切换主题和页面转场。点击动效图标可选 Cards、Blend、Flip (H)、Fold (V)、Fade 和 None。要体验更多特效，可以打开 **RXTransitionPane** 页面中的 **Pick an animation** 卡片。

## 组件目录

下表每行对应[核心模块](rxcontrols/src/main/java/module-info.java)导出的一个公开、非抽象的 JavaFX `Node` 类型。根包提供 UI 组件，`layout` 包提供布局组件。统计时排除 `Cell` 子类、抽象基类以及 `RXPopover` 等非节点 API。Sampler 的一个页面可以展示多个类型。

### 布局容器

| 组件 | 用途 |
|---|---|
| `RXBox` | 可切换横向/纵向的一维布局，支持 grow、margin、单项 alignment 和 baseline。 |
| `RXFlowPane` | 可换行流式布局，分别控制整体、run 和 item 的对齐。 |
| `RXTilePane` | 面向现有节点的非虚拟化响应式瓦片网格，支持分布与重排动画。 |
| `RXMasonryPane` | 面向现有节点的非虚拟化瀑布流，支持跨列和响应式列数。 |
| `RXDashboardPane` | 可编辑仪表盘：固定列数、固定行高的网格，最终用户拖动、拉伸卡片，布局可保存为快照并恢复。 |
| `RXDashboardCard` | 与 `RXDashboardPane` 配套的卡片容器：内容、稳定 ID、锁定、跨度上下限和可选的拖动把手。 |
| `RXRow` | 根据断点解析列规格的响应式栅格行。 |
| `RXCol` | 与 `RXRow` 配套使用的栅格列和内容宿主。 |

![Primer Light 主题下的 RXDashboardPane，卡片展示实时图表、天气、开关、存储用量和发布进度](docs/images/dashboard.png)

在[仪表盘示例](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXDashboardPaneSamples.java)中，拖动卡片可以改变位置，拖动右侧或底部边缘可以调整大小。用 `getLayout()` 获取布局快照，再用 `applyLayout()` 恢复。

**布局动画。** 在 `RXFlowPane`、`RXTilePane`、`RXMasonryPane` 和 `RXDashboardPane` 中，调用 `addAnimated` 或 `addAllAnimated` 可让新项淡入。直接添加到列表的项会立即显示。开启 `animated` 后，已有项仍可滑动到新位置。

Flow、Tile、Masonry 还提供 `removeAnimated`、`removeAllAnimated` 和 `clearAnimated`。淡出节点立即让出布局空间，动画结束后才离开 `getChildren()`。直接操作列表会立即移除节点，Dashboard 仍通过 `getCards()` 直接删除卡片。

### 按钮、切换与紧凑选择

| 组件 | 用途 |
|---|---|
| `RXButton` | 保留 JavaFX Button 语义，并增加 bounded ripple 和状态覆盖层。 |
| `RXFloatingActionButton` | 基于 `RXButton` 的浮动操作按钮。 |
| `RXFillButton` | 带可逆填充装饰动画的按钮。 |
| `RXLineButton` | 带可逆线条装饰动画的按钮。 |
| `RXTransitionButton` | 通过页面转场连接普通面和 alternate content 的双面按钮。 |
| `RXCopyButton` | 生成并复制 `ClipboardContent`，随后短暂显示复制成功反馈。 |
| `RXTaskButton` | 显示外部任务的 pending、succeeded 和 failed 状态面。 |
| `RXHoldButton` | 用户持续按住到指定时长后才触发。 |
| `RXToggleButton` | 带 RXControls ripple 和状态反馈的 ToggleButton。 |
| `RXRadioToggleButton` | Button 外观的单选项，已选中时不会被用户再次点击取消。 |
| `RXReactionButton` | 用于 like/favorite/bookmark 的切换按钮，带图标 pop 和粒子 burst。 |
| `RXCheckBox` | 保留 JavaFX CheckBox 二态/三态语义，并提供自定义视觉与反馈。 |
| `RXRadioButton` | 保留 JavaFX RadioButton 语义，并提供自定义视觉与反馈。 |
| `RXSwitchButton` | 用于即时设置的 track/thumb 开关。 |
| `RXSegmentedControl<T>` | 由 `RXSegmentedItem<T>` 驱动的紧凑分段选择。 |
| `RXChip` | 可选择、可触发或可关闭的紧凑标签。 |
| `RXChipSet` | 一组 `RXChip` 节点的布局和选择管理器。 |
| `RXChipInput<T>` | 将用户提交的多个值转换为 Chip 的文本输入控件。 |
| `RXSelectBox<T>` | 可搜索的单选或多选框，支持虚拟化弹出列表、分组和自定义选中摘要。 |
| `RXMenuButton` | 打开 RXControls 弹出菜单的按钮。 |
| `RXSpeedDial` | 主 FAB 展开一组相关次级操作。 |

用 [`RXSelectBox`](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXSelectBoxSamples.java) 回填已保存的选择时，先加载选项，再调用 `clearAndSelectItems` 替换当前选择。列表中不存在的值会被忽略。

```java
RXSelectBox<String> workModes = new RXSelectBox<>();
workModes.setSelectionMode(SelectionMode.MULTIPLE);
workModes.getItems().setAll("Remote", "Hybrid", "On site");
workModes.clearAndSelectItems(List.of("Remote", "Hybrid"));
```

使用默认选择模型时，删除最后一个已选项会清空选择。整批替换列表时，最多只保留主选项。需要保留多选结果时，先复制 `getSelectedItems()`，替换列表后再把副本传给 `clearAndSelectItems`。

### 文本、数字与建议输入

| 组件 | 用途 |
|---|---|
| `RXTextField` | 带 leading/trailing 节点槽和独立 text padding 的 TextField。 |
| `RXPasswordField` | 带节点槽和密码显示开关的 PasswordField。 |
| `RXIntegerField` | 带解析、提交和范围约束的强类型 `Integer` 输入。 |
| `RXLongField` | 强类型 `Long` 输入。 |
| `RXDoubleField` | 强类型 `Double` 输入。 |
| `RXDecimalField` | 面向精确十进制与本地化格式的 `BigDecimal` 输入。 |
| `RXMaterialTextField` | 带浮动标签外观的 Material 文本框。 |
| `RXMaterialPasswordField` | 带浮动标签的 Material 密码框。启用显示密码按钮后，即使密码为空，按钮也保持在输入框末端。 |
| `RXMaterialIntegerField` | Material `Integer` 输入。 |
| `RXMaterialLongField` | Material `Long` 输入。 |
| `RXMaterialDoubleField` | Material `Double` 输入。 |
| `RXMaterialDecimalField` | Material 精确十进制输入。 |
| `RXSearchField<T>` | 搜索框：在一个可滚动弹窗里列出最近搜索和异步候选源的全部结果。 |
| `RXFilterField` | 筛选框：页面内容随每次按键筛选；只在用户要求时列出以前用过的筛选词。 |
| `RXAutoCompleteField` | 面向 String、适合 FXML 的本地同步自动完成文本框。 |

`RXAutoCompletion<T>` 是泛型、代码优先的替代方案，可以把同一套建议弹层设施附着到任意现有 JavaFX `TextField`。

两个搜索框怎么选：结果就在页面上（应用随文字筛选的列表、表格或树），打字时要一直看得见，或者 Enter 要和普通文本框一样，用 `RXFilterField`。打字时不弹出任何东西；点放大镜或按 ↓ 才列出以前用过的筛选词。要在输入框下方的弹窗里显示候选，或者让用户从候选里选中一个业务对象，用 `RXSearchField<T>`；它每次搜索只通过 `RXSearchEvent.SUBMITTED` 报告一次。

### 数值、范围与进度编辑

| 组件 | 用途 |
|---|---|
| `RXSlider` | 带刻度、halo 和可配置数值气泡的 Material 单值 Slider。 |
| `RXRangeSlider` | 带整段拖动和最小间距的 low/high 双 thumb 范围编辑器。 |
| `RXSeekBar` | 带主进度、secondary/buffer 进度和 seeking 状态的归一化媒体进度条。 |
| `RXRating` | 星级评分：任意小数精确绘制，输入支持整星、半星或任意小数，悬停只预览不提交。 |
| `RXColorView` | 可嵌入的颜色面板：饱和度/亮度区、色相与透明度滑条、HEX/RGB/HSB 输入、可选清除按钮和可折叠的预设分组。 |
| `RXColorPicker` | 色块字段，点击后在弹层中打开 `RXColorView`；编辑实时生效，每次完成的编辑触发一次 `onAction`。 |

### 日期与时间 View

日期和时间视图可以直接嵌入页面。需要文本输入和弹窗时，可用对应的选择器。[请假示例](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXDateRangeSamples.java)允许所选范围跨越周末，但起止日期都必须是工作日。

![RXDateRangeView 并排显示两个月，右侧汇总所选范围内的 10 个工作日](docs/images/date-range.png)

| 组件 | 值 |
|---|---|
| `RXCalendarView` | 单个 `LocalDate` 月历。 |
| `RXWeekView` | 使用 `LocalDate` 表示的整周选择。 |
| `RXMonthView` | `YearMonth` 选择。 |
| `RXQuarterView` | `RXYearQuarter` 选择。 |
| `RXYearView` | `Year` 选择。 |
| `RXTimeView` | 滚动列式 `LocalTime` 选择。 |
| `RXDateTimeView` | 组合式 `LocalDateTime` 选择。 |
| `RXDateRangeView` | `RXDateRange` 选择。 |
| `RXWeekRangeView` | 使用 `RXDateRange` 表示的整周范围。 |
| `RXMonthRangeView` | `RXMonthRange` 选择。 |
| `RXQuarterRangeView` | `RXQuarterRange` 选择。 |
| `RXYearRangeView` | `RXYearRange` 选择。 |

### 日期与时间 Picker

| 组件 | 值 |
|---|---|
| `RXDatePicker` | `LocalDate`。 |
| `RXWeekPicker` | 使用 `LocalDate` 表示的整周。 |
| `RXMonthPicker` | `YearMonth`。 |
| `RXQuarterPicker` | `RXYearQuarter`。 |
| `RXYearPicker` | `Year`。 |
| `RXTimePicker` | `LocalTime`。 |
| `RXDateTimePicker` | `LocalDateTime`。 |
| `RXDateRangePicker` | `RXDateRange`。 |
| `RXWeekRangePicker` | 整周 `RXDateRange`。 |
| `RXMonthRangePicker` | `RXMonthRange`。 |
| `RXQuarterRangePicker` | `RXQuarterRange`。 |
| `RXYearRangePicker` | `RXYearRange`。 |
| `RXTimeRangePicker` | `RXTimeRange`。 |
| `RXDateTimeRangePicker` | `RXDateTimeRange`。 |

### 虚拟化数据视图

| 组件 | 用途 |
|---|---|
| `RXListView<T>` | 支持可变行高、section、sticky/collapsible header 和多选的单列虚拟列表。 |
| `RXTransferView<T, K>` | 双向穿梭框，两栏可独立搜索和调序，用稳定键记录目标列表的顺序。 |
| `RXTileView<T>` | 支持 section、marquee 多选和列数变化动画的按行虚拟化瓦片网格。 |
| `RXMasonryView<T>` | 面向不等高 Cell 的虚拟化瀑布流。 |
| `RXKanbanView<T>` | 支持卡片操作与移动事件的列式 Kanban 视图。 |
| `RXCascaderView<T>` | 支持选择、勾选、禁用继承和懒加载的内嵌多列层级浏览器。 |
| `RXCascader<T>` | 在 `RXCascaderView<T>` 外提供字段和 popup 外壳。 |

[CSV 导出示例](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXTransferViewDemo.java)直接用字段名作为键。调用 `load` 时传入完整字段列表和已保存的导出列顺序。下面的配置固定了来源栏顺序，用户仍可调整导出列的顺序。

```java
RXTransferView<String, String> columns = new RXTransferView<>(field -> field);
columns.setTargetHeaderText("Export order");
columns.setSourceReorderable(false);
columns.load(List.of("name", "email", "city"), List.of("email", "name"));
```

单箭头移动已勾选的行，双箭头移动所有匹配且允许移动的行，包括需要滚动才能看到的行。搜索和勾选都不会改变导出顺序。保存时读取 `getTargetKeys()` 返回的不可变列表，也可以监听 `targetKeysProperty()` 获取变更。`getSourceItems()` 和 `getTargetItems()` 按当前顺序返回两栏的全部条目。[项目成员示例](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXTransferViewSamples.java)用稳定的 ID 区分同名成员，通过 `setFilterFactory` 自定义搜索规则，并用 `setSearchPromptText` 提示可搜索的字段。

[Sampler 首页](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/HomeTiles.java)将看板、瀑布流照片墙、日历、波浪进度指示器和数字时钟放在同一页展示。

![Primer Dark 主题下的交互示例，包含看板、瀑布流照片墙和日期范围日历](docs/images/overview.png)

视图和搜索框还提供以下 Cell 类型，便于自定义渲染。这些配套类型不计入组件总数。

`RXListCell<T>`、`RXListSectionHeaderCell`、`RXTileCell<T>`、`RXTileSectionHeaderCell`、`RXMasonryCell<T>`、`RXKanbanCardCell<T>`、`RXCascaderCell<T>` 和 `RXSearchFieldCell<T>`。

### 内容、图片与文本展示

| 组件 | 用途 |
|---|---|
| `RXContentPane` | 最小化、可绑定的单内容 Region。 |
| `RXDigit` | 纯展示的单个七段数码字形。 |
| `RXImageView` | 支持 contain/cover/fill、insets 和圆角的 Region 图片显示区。 |
| `RXImagePane` | 同时承载图片背景和普通子内容的 Region。 |
| `RXZoomPane` | [缩放和平移](#缩放与导航)图片或带交互控件的图表，按节点定位。 |
| `RXZoomNavigator` | 可选的导航图，可拖动可见框，支持轮廓和单次截图。 |
| `RXClipPathImageView` | 使用内置或自定义 SVG path 裁剪的 cover-fit 图片。 |
| `RXAvatar` | 带图片、首字母和默认图标回退的圆形/圆角头像。 |
| `RXTextView` | 可选择、可复制、自动换行的只读文本。 |
| `RXHighlightTextView` | 在 `RXTextView` 上增加字面或正则关键词高亮。 |
| `RXFillLabel` | 带可逆填充装饰动画的 Label。 |
| `RXLineLabel` | 带可逆线条装饰动画的 Label。 |
| `RXTransitionLabel` | 对文本替换播放动画的文本显示控件。 |
| `RXLrcView` | 支持手动浏览和恢复跟随的滚动同步歌词视图。 |
| `RXLrcLineView` | 使用页面转场显示当前单行歌词。 |
| `RXAudioSpectrum` | 接收 magnitude 数组并委托可插拔 renderer 的 Canvas 频谱视图。 |
| `RXTimelineView` | 由 `RXTimelineItem` 驱动的等距事件/顺序/历史时间线。 |
| `RXCarousel` | 支持直接页面或懒加载 page factory 的索引式轮播。 |

### 内容转场与状态容器

| 组件 | 用途 |
|---|---|
| `RXTransitionPane` | 每次替换任意 content Node 时播放转场。 |
| `RXDualPane` | 在两个持久内容面之间切换，并保持稳定首选尺寸。 |
| `RXSkeletonPane` | 在 skeleton 和真实内容槽之间切换。 |
| `RXStatePane` | content/empty/error 替换轴，加一条独立 loading overlay 轴。 |
| `RXPlaceholder` | 用于空态或错误态的 graphic、title、description 和 actions 展示。 |
| `RXRipplePane` | 给任意内容添加 bounded ripple 与 hover 反馈，不伪造 Button 语义。 |
| `RXBorderBeam` | 沿内容边框循环移动的装饰性高光。 |

### Loading、状态与反馈

| 组件 | 用途 |
|---|---|
| `RXBarSpinner` | 由动画竖条组成的纯装饰 indeterminate activity。 |
| `RXDotPulse` | 由动画圆点组成的纯装饰 indeterminate activity。 |
| `RXCircularProgressIndicator` | 可在中心显示内容的确定/不确定圆环 ProgressIndicator。 |
| `RXWaveProgressIndicator` | 使用动画水位和波浪显示进度的圆形 ProgressIndicator。 |
| `RXSegmentedProgressBar` | 确定或不确定的水平分段进度条。 |
| `RXSegmentedStepIndicator` | 通过事件报告交互请求的被动式 completed/current 步骤展示。 |
| `RXSkeleton` | 带可选 shimmer 的矩形、圆形或文本行 skeleton。 |
| `RXBadge` | 附着于内容角落或独立使用的 count、text、dot indicator。 |
| `RXRibbonBadge` | 横跨内容顶部 START/END 侧的折角文字缎带。 |

`RXBursts` 是一个 facade，可以从任意节点或局部坐标播放粒子爆发，画在该节点上方最近的 `RXOverlayPane` 里；`RXBurstOptions` 用于完整配置。

### 导航、折叠与菜单

| 组件 | 用途 |
|---|---|
| `RXBreadcrumbBar<T>` | 带导航请求、分支菜单和中段折叠的 root-to-current 路径。 |
| `RXPagedPane<T>` | 按页加载远程数据，处理加载遮罩、空视图和带重试的错误视图。分页栏可以放在内容上方或下方，两端都能放操作按钮等节点。 |
| `RXPagination` | 上一页、下一页之间的页码按钮，另有简洁和可编辑简洁两种模式，可显示总数、每页条数选择和快速跳转。 |
| `RXSidebar` | 支持 expanded/mini 模式的永久分层侧边栏。 |
| `RXStepper` | 把一项长任务分成几步，横向或纵向：步骤头显示当前、已完成和出错的步骤，下面是当前步骤的内容。向前走时通过 `RXStep.Validation` 校验每一步。 |
| `RXTabPane` | 由可样式化 `RXTab` 模型驱动的标签页容器。 |
| `RXTitledPane` | 支持懒内容的独立可折叠 header/body 面板。 |
| `RXAccordion` | 协调多个 `RXTitledPane` 的单开或多开展开规则。 |
| `RXMenuList` | 内联展示 RXControls 菜单模型。 |
| `RXNavigationMenu` | 横向导航条，各项共用一张面板，在项之间切换时面板平滑移动并改变尺寸。 |

`RXPaginationModel` 保存总数、每页条数、总页数和当前页。多个分页栏可以共用同一模型。`RXPageLoader<T>` 提供当前页数据、加载状态和最近一次错误，并丢弃过期请求的结果。`RXPagedPane<T>` 将模型、分页栏、加载器和 `RXStatePane` 组合起来。

分页器默认靠右显示在内容下方。下面把分页栏移到顶部，让分页器在刷新和导出按钮之间的剩余空间内居中。

```java
paged.setPaginationSide(RXPagedPane.PaginationSide.TOP);
paged.setPaginationLeading(refreshButton);
paged.setPaginationTrailing(exportButton);
paged.setPaginationHalignment(HPos.CENTER);
```

### 对话框与覆盖层

| 组件 | 用途 |
|---|---|
| `RXDrawerPane` | 从侧边滑入并覆盖主内容的临时抽屉。 |
| `RXBackdrop` | 可独立使用的动画遮罩和输入阻挡层。 |
| `RXOverlayPane` | 在内容节点上方承载对话框、消息条、引导、导航菜单面板、粒子效果和验证反馈。 |
| `RXDialog<R>` | 显示在 `RXOverlayPane` 内的对话框，默认开启模态，支持否决关闭请求和异步接收结果。 |
| `RXDialogContent` | 为 `RXDialog` 提供带标题和正文的标准内容区。 |
| `RXDialogContentBase` | 可访问所属对话框的 `Region`，用于自定义对话框内容。 |
| `RXCommandPalette` | 命令面板，列出应用的全部命令供搜索，显示在最近的 `RXOverlayPane` 内，可全程用键盘操作。 |
| `RXSnackbarHost` | 管理消息条的显示、排队、替换和关闭。 |
| `RXTour` | 提供分步引导，在 `RXOverlayPane` 上加遮罩，露出每一步的目标节点，并在旁边显示步骤卡片。 |

常用对话框可通过 `RXDialogs` 创建，短消息可通过 `RXSnackbars` 显示。`RXPopupMenu` 和 `RXPopover` 使用锚定到节点的独立弹窗。打开 `RXPopover` 时焦点通常移入弹窗，悬停打开时焦点留在原处。

`RXDialogs.busy(owner, indicator, message)` 支持自定义的忙碌指示节点，消息可以留空。指示节点仅用于展示，需要取消按钮等交互内容时请直接使用 `RXDialog`。

**命令面板**

每个窗口保留一个 `RXCommandPalette`，用按钮和快捷键打开。用户选定命令后，面板先关闭并归还焦点，再调用命令的处理器。

```java
RXCommandPalette palette = new RXCommandPalette();
RXCommand theme = new RXCommand("切换主题");
theme.getChildren().addAll(
        new RXCommand("浅色", event -> useLightTheme()),
        new RXCommand("深色", event -> useDarkTheme()));
RXCommand settings = new RXCommand("打开设置", event -> openSettings());
settings.getKeywords().addAll("偏好", "选项");
palette.getCommands().addAll(settings, theme);

Scene scene = new Scene(new RXOverlayPane(root));
scene.getAccelerators().put(KeyCombination.valueOf("Shortcut+Shift+P"), () -> palette.show(root));
```

[编辑器示例](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXCommandPaletteDemo.java)演示菜单和面板共用一个动作。命令可以随时添加、禁用或移除。`getRecentCommands()` 返回最近执行的命令，搜索框为空时它们排在最前面。

**选择宿主**

将场景根节点包进 `RXOverlayPane`，覆盖层即可铺满窗口。也可以只包住页面的某个区域。查找从发起请求的节点自身开始，优先使用最近的宿主。如需在最外层显示，可用 `RXOverlayPane.findOutermost(owner)` 查找最外层宿主，找到后将该宿主作为 owner 传入。对话框内的验证提示位于所属对话框上方，后续弹出的模态框会遮住这些提示。

对话框、命令面板、消息条和引导可以沿弹窗的 owner 继续查找外部宿主。粒子效果、导航菜单面板和验证反馈需要在自身窗口内找到宿主。

找不到宿主时，显示对话框、命令面板或消息条、启动引导、调用 `RXNavigationMenu.show(item)` 会抛出 `IllegalStateException`。粒子效果、用户操作触发的导航菜单面板和验证提示会记录警告并保持隐藏。

## 完整公开 API 索引

上面的组件目录与下面各节合在一起，覆盖 `module-info.java` 导出包中的全部 public 顶层类型。嵌套类型请查阅其所属类的 Javadoc。

### 核心模型、配置与支持类型

- 动画和显示配置：`RXAnimationTrigger`、`RXImageFit`、`RXItemsJustify`、`RXPlacement`、`RXSliderIndicatorDisplay`、`RXSliderIndicatorPosition`。
- 滚动配置：`RXScrollAlignment`、`RXScrollAxis`、`RXScrollBoundaryPolicy`、`RXSmoothScrollMode`、`RXSmoothScrollOptions`、`RXSmoothScrollSupport`、`RXSmoothScroller`。
- Dialog 配置和 facade：`RXDialogAware`、`RXDialogs`。
- 命令面板模型：`RXCommand`。
- 日期时间值：`RXDateRange`、`RXDateTimeRange`、`RXMonthRange`、`RXQuarterRange`、`RXTimeRange`、`RXYearQuarter`、`RXYearRange`。
- 虚拟视图支持：`RXIndexedSelectionModel`、`RXListSection`、`RXTileSection`。
- Cascader 模型：`RXCascaderItem`、`RXCascaderPath`。
- Kanban 模型：`RXKanbanColumn`。
- 颜色模型：`RXColorFormat`、`RXColorPresetGroup`。
- 菜单模型：`RXMenuItem`、`RXMenuHeader`、`RXMenuSeparator`。
- 导航菜单模型：`RXNavigationMenuItem`。
- SegmentedControl 模型：`RXSegmentedItem`。
- Sidebar 模型：`RXSidebarItemBase`、`RXSidebarItem`、`RXSidebarCaption`、`RXSidebarSeparator`。
- Snackbar 模型和配置：`RXSnackbarRequest`、`RXSnackbarSeverity`、`RXSnackbarStrategy`。
- SpeedDial 模型：`RXSpeedDialAction`。
- `RXStep` 描述步骤条中的单个步骤。
- Tab 模型：`RXTab`、`RXTabEvent`、`RXTabPaneSelectionModel`。
- Timeline 模型：`RXTimelineItem`。
- 引导模型：`RXTourStep`。
- `RXAnimatedButton` 和 `RXAnimatedLabel` 分别是动画按钮和标签的基类。
- 日期时间基类：`RXPickerBase`、`RXTemporalViewBase`。

### 响应式布局支持

包 `io.github.leewyatt.rxcontrols.layout`：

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

### Carousel 支持

包 `io.github.leewyatt.rxcontrols.carousel`：

- `CarouselNavigator`
- `DefaultNavigator`
- `SegmentedProgressNavigator`
- `RXPageLifecycleEvent`

### LRC 解析

包 `io.github.leewyatt.rxcontrols.lrc`：

- `LrcDocument`
- `LrcLine`
- `LrcMetadata`
- `LrcParseResult`
- `LrcParseWarning`
- `LrcParser`
- `LrcWarningCode`

### 频谱可视化

包 `io.github.leewyatt.rxcontrols.spectrum`：

- `BandLayout`
- `SpectrumContext`
- `SpectrumVisualization`
- `SpectrumVisualizationBase`
- `VisBars`
- `VisBarsMirror`
- `VisLine`
- `VisRadial`

### Burst 动画

包 `io.github.leewyatt.rxcontrols.animation.burst`：

- 契约与帧数据：`BurstAnimation`、`BurstFrame`。
- 预设：`BurstAnimBubbles`、`BurstAnimConfetti`、`BurstAnimDots`、`BurstAnimExplosion`、`BurstAnimFireworks`、`BurstAnimHearts`、`BurstAnimRays`、`BurstAnimRing`、`BurstAnimShapes`、`BurstAnimSparkles`。

### Fill 动画

包 `io.github.leewyatt.rxcontrols.animation.fill`：

- 契约：`FillAnimation`。
- 预设：`FillAnimBottomToTop`、`FillAnimCenterOut`、`FillAnimCenterOutVertical`、`FillAnimCircle`、`FillAnimCornersIn`、`FillAnimEdgesIn`、`FillAnimEdgesInVertical`、`FillAnimLeftToRight`、`FillAnimRightToLeft`、`FillAnimTopToBottom`、`FillAnimZigzag`、`FillAnimZigzagVertical`。

### Line 动画

包 `io.github.leewyatt.rxcontrols.animation.line`：

- 契约与配置：`LineAnimation`、`LineEdges`、`LineOrigin`。
- 预设：`LineAnimExtend`、`LineAnimSlide`。

### 页面转场

用 [`RXTransitionPane`](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXTransitionPaneSamples.java) 在 JavaFX 节点之间切换。下面从收件箱滑入邮件详情，返回时向相反方向滑动。

```java
RXTransitionPane pages = new RXTransitionPane(inbox);
pages.setAnimation(new AnimSlide());
openButton.setOnAction(event -> pages.transitionTo(details, TransitionDirection.FORWARD));
backButton.setOnAction(event -> pages.transitionTo(inbox, TransitionDirection.BACKWARD));
```

将动画设为 `null` 即可直接切换。要自定义转场，可以实现 `PageAnimation` 或继承 `PageAnimationBase`。每个正在使用的容器应有自己的转场实例。每次调用 `getAnimation(TransitionContext)` 都要返回新的 JavaFX 动画，`jumpToEnd()` 应让页面达到和正常播放结束时相同的状态。

`io.github.leewyatt.rxcontrols.animation.page` 包提供以下类型。

- 契约与上下文：`PageAnimation`、`PageAnimationBase`、`TransitionContext`、`TransitionDirection`、`TransitionResolver`。
- 预设：`AnimAccordion`、`AnimAround`、`AnimBarn`、`AnimBlend`、`AnimBlinds`、`AnimBounce`、`AnimBox`、`AnimCards`、`AnimCascade`、`AnimCheckerboard`、`AnimCircle`、`AnimCircleWave`、`AnimCircles`、`AnimComb`、`AnimConveyor`、`AnimCorner`、`AnimCross`、`AnimCube`、`AnimCube4`、`AnimCurtain`、`AnimDiamond`、`AnimDipToColor`、`AnimDissolve`、`AnimDomino`、`AnimDoorway`、`AnimDrain`、`AnimFade`、`AnimFlash`、`AnimFlip`、`AnimFold`、`AnimGallery`、`AnimGaussianBlur`、`AnimGlitch`、`AnimHoneycomb`、`AnimIris`、`AnimLouver`、`AnimMelt`、`AnimMosaic`、`AnimMotionBlur`、`AnimNewspaper`、`AnimNone`、`AnimParallax`、`AnimPeel`、`AnimPinwheel`、`AnimPixelate`、`AnimRandomTiles`、`AnimRectangle`、`AnimReveal`、`AnimRipple`、`AnimRotate`、`AnimSector`、`AnimSelector`、`AnimSerpentine`、`AnimShapeReveal`、`AnimShatter`、`AnimShatterRadial`、`AnimShred`、`AnimShrink`、`AnimShutter`、`AnimSlide`、`AnimSlideIn`、`AnimSpinStrips`、`AnimSpiralTiles`、`AnimSplit`、`AnimSplitWipe`、`AnimSqueeze`、`AnimStack`、`AnimSwap`、`AnimSwing`、`AnimTiltSlide`、`AnimWave`、`AnimWedge`、`AnimWhipPan`、`AnimWind`、`AnimWipe`、`AnimZigzagWipe`、`AnimZoom`。

### 事件

包 `io.github.leewyatt.rxcontrols.event`：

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

`RXTabEvent` 从根包导出，`RXPageLifecycleEvent` 从 carousel 包导出。

### 公开 Skin 与 Skin 基础设施

包 `io.github.leewyatt.rxcontrols.skins` 导出默认 Skin，应用可以在确有需要时继承或替换：

- 基础设施与基类：`RXSkinBase`、`RXSkinDisposer`、`RXFieldBaseSkin`、`RXMaterialFieldBaseSkin`。
- 通用控件：`RXAccordionSkin`、`RXAudioSpectrumSkin`、`RXAvatarSkin`、`RXBadgeSkin`、`RXBarSpinnerSkin`、`RXBorderBeamSkin`、`RXBreadcrumbBarSkin`、`RXCarouselSkin`、`RXCircularProgressIndicatorSkin`、`RXCommandPaletteSkin`、`RXDialogSkin`、`RXDigitSkin`、`RXDotPulseSkin`、`RXDrawerPaneSkin`、`RXDualPaneSkin`、`RXPagedPaneSkin`、`RXPaginationSkin`、`RXPlaceholderSkin`、`RXRibbonBadgeSkin`、`RXSkeletonSkin`、`RXSnackbarHostSkin`、`RXStatePaneSkin`、`RXStepperSkin`、`RXTimelineViewSkin`、`RXTitledPaneSkin`、`RXTourSkin`。
- 按钮与选择：`RXButtonSkin`、`RXCheckBoxSkin`、`RXChipSkin`、`RXChipInputSkin`、`RXChipSetSkin`、`RXCopyButtonSkin`、`RXFillButtonSkin`、`RXFillLabelSkin`、`RXFloatingActionButtonSkin`、`RXHoldButtonSkin`、`RXLineButtonSkin`、`RXLineLabelSkin`、`RXMenuButtonSkin`、`RXMenuListSkin`、`RXNavigationMenuSkin`、`RXRadioButtonSkin`、`RXReactionButtonSkin`、`RXSegmentedControlSkin`、`RXSelectBoxSkin`、`RXSidebarSkin`、`RXSpeedDialSkin`、`RXSwitchButtonSkin`、`RXTabPaneSkin`、`RXTaskButtonSkin`、`RXToggleButtonSkin`、`RXTransitionButtonSkin`、`RXTransitionLabelSkin`。
- 文本和数字字段：`RXAutoCompleteFieldSkin`、`RXFilterFieldSkin`、`RXMaterialPasswordFieldSkin`、`RXMaterialTextFieldSkin`、`RXPasswordFieldSkin`、`RXSearchFieldSkin`、`RXTextFieldSkin`。
- 日期时间控件：`RXCalendarViewSkin`、`RXDatePickerSkin`、`RXDateRangePickerSkin`、`RXDateRangeViewSkin`、`RXDateTimePickerSkin`、`RXDateTimeRangePickerSkin`、`RXDateTimeViewSkin`、`RXMonthPickerSkin`、`RXMonthRangePickerSkin`、`RXMonthRangeViewSkin`、`RXMonthViewSkin`、`RXQuarterPickerSkin`、`RXQuarterRangePickerSkin`、`RXQuarterRangeViewSkin`、`RXQuarterViewSkin`、`RXTimePickerSkin`、`RXTimeRangePickerSkin`、`RXTimeViewSkin`、`RXWeekPickerSkin`、`RXWeekRangePickerSkin`、`RXWeekRangeViewSkin`、`RXWeekViewSkin`、`RXYearPickerSkin`、`RXYearRangePickerSkin`、`RXYearRangeViewSkin`、`RXYearViewSkin`。
- 数据视图与 Cell：`RXCascaderCellSkin`、`RXCascaderSkin`、`RXCascaderViewSkin`、`RXKanbanCardCellSkin`、`RXKanbanViewSkin`、`RXListCellSkin`、`RXListSectionHeaderCellSkin`、`RXListViewSkin`、`RXMasonryViewSkin`、`RXTileViewSkin`、`RXTransferViewSkin`。
- 媒体、文本、转场与数值控件：`RXHighlightTextViewSkin`、`RXLrcLineViewSkin`、`RXLrcViewSkin`、`RXColorPickerSkin`、`RXColorViewSkin`、`RXRangeSliderSkin`、`RXRatingSkin`、`RXSeekBarSkin`、`RXSegmentedProgressBarSkin`、`RXSegmentedStepIndicatorSkin`、`RXSliderSkin`、`RXTextViewSkin`、`RXTransitionPaneSkin`、`RXWaveProgressIndicatorSkin`、`RXZoomNavigatorSkin`、`RXZoomPaneSkin`。

### 工具与主题集成

- `RXFormat` —— 共用 UI 格式化工具。
- `RXMath` —— 有限值清洗与 clamp 工具。
- `RXMouse` —— 鼠标与输入辅助方法。
- `RXOS` —— 操作系统识别。
- `RXPreferences` —— 把字符串列表（如最近搜索）存进 `java.util.prefs.Preferences`。
- `RXSizing` —— 把 Region 的最小、最大尺寸锁定到首选尺寸。
- `RXStyles` —— style class 与 stylesheet 列表辅助方法。
- `RXTreeShowingProperty` —— 观察节点通过祖先、Scene 和 Window 链是否实际显示。
- `RXAtlantaFXThemeBridge` —— 可选的逐 Scene AtlantaFX 颜色 token 桥。

### 缩放与导航

把照片放进 `RXZoomPane`，按住 Ctrl（macOS 上为 Command）滚动即可围绕指针缩放。拖动照片平移，或拖动右下角导航图的可见框定位。照片打开时完整显示，最小可缩到完整显示时的四分之一，缩放经过完整显示时会停一下。最大倍率用 `setMaxZoom` 设置，默认 8 倍。

```java
RXZoomPane viewer = new RXZoomPane(new ImageView(image));
RXZoomNavigator map = new RXZoomNavigator(viewer);
StackPane preview = new StackPane(viewer, map);
StackPane.setAlignment(map, Pos.BOTTOM_RIGHT);
```

导航图为当前内容拍一次全图作为底图，缩放和平移只更新可见框，照片有一部分在视口外时才显示可见框。复用同一个 `ImageView` 换图后，可调用 `map.refreshPreview()` 更新底图。内容持续变化的画布可改用 `PreviewMode.OUTLINE`，只画轮廓。导航图的比例跟随内容，设置首选宽度或高度即可调整大小，另一边自动跟随。

图表布局完成后，用 `viewer.centerOn(card)` 按当前倍率定位屏外卡片，用 `viewer.zoomTo(card)` 让卡片尽量填满视口。`viewer.fitToViewport()` 回到全图。

### 平滑滚动

给 JavaFX 的 `ScrollPane` 安装一次平滑滚动，保留返回的滚动器。布局完成后，就可以按逻辑像素移动或滚动到指定节点。

```java
RXSmoothScroller scroller = RXSmoothScrollSupport.install(pane);
down.setOnAction(e -> scroller.scrollBy(100));
chapter.setOnAction(e -> scroller.scrollTo(heading, RXScrollAlignment.START));
top.setOnAction(e -> scroller.scrollToTop());
```

`scrollTo(node)` 默认只移动到能看见目标的位置。`scrollTo(y)` 使用从顶部算起的绝对偏移，`scrollBy(deltaY)` 使用相对距离，两者也都支持同时指定水平和垂直两个参数。按下鼠标会停止动画，新滚轮输入会从当前位置接管。调用 `dispose()` 可卸载。

### 值流与事件通信

`io.github.leewyatt.rxcontrols.utils.stream` 包提供运行在 JavaFX 应用线程上的值流。可以用它组合多个属性的值、对输入做防抖或节流、跟踪忙碌状态，以及丢弃后台任务的过期结果。

- `RXStreams` —— 从属性、可观察列表、JavaFX 原生事件（`events`）、定时器、Future 和自定义来源创建流。
- `RXObservableStream` —— 流及其操作符。
- `RXTaskStream` —— 异步操作符返回的流，增加 `cancelOn`。
- `RXSubject` —— 把应用事件广播给当前所有订阅者。
- `RXSubscription` —— `subscribe` 返回的句柄，调用 `unsubscribe()` 退订。
- `RXEmitter` —— 接收流的值和错误。

**一次发布，多个组件独立响应。** 用 `RXStreams.subject()` 就能在窗口内建立一条类型安全的事件总线。下面的按钮只负责发布文件名，标题和历史记录各自订阅。连续两次打开同一文件，两个订阅者都会收到两次事件。

```java
RXSubject<String> opened = RXStreams.subject();
RXSubscription views = RXSubscription.combine(
        opened.subscribe(title::setText),
        opened.subscribe(name -> history.getItems().add(0, name)));

openButton.setOnAction(event -> opened.emit("Route.txt"));
stage.setOnHidden(event -> views.unsubscribe());
```

在 FX 线程上调用 `emit` 会同步分发每个事件，新订阅者只收到订阅之后的事件。后台线程上报进度可以用 `post`，它只保留最新的待投递值，可能跳过中间更新。

在 Sampler 的 **RXStreams** 页面，试试 **Component communication** 卡片。暂停历史记录后，文件预览仍会更新。在 **Open demo** 菜单里，[Component communication](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/stream/ComponentCommunicationDemo.java) 展示一个小型文本编辑器。选中文件时，编辑器和面包屑各自收到同一条选择事件。点击面包屑中的目录，文件树会收到导航请求并选中对应目录。[Message bus](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/stream/MessageBusDemo.java) 演示一个订阅者记录全部消息，另一个只筛选紧急消息并做防抖。

### 表单验证

包 `io.github.leewyatt.rxcontrols.utils.validation`。检查表单的输入，并把结果显示在字段上：

- `RXValidator` —— 作为整体放行的一组检查（一个表单，或向导的一步）；同步表单用 `validate()`，需要等服务器答复时用 `validate(onDone)`。
- `RXCheck` —— 对一个或多个输入的一项检查：规则、状态、消息，以及消息是否已揭示。规则用 `errorIf` / `warnIf`（条件加固定文字）、`rule`（返回一条消息，用于带代码或文字随输入变化的消息）或 `reportingRule`（报告任意多条消息，例如附件列表里每个文件各一条）添加。
- `RXValueCheck` —— 对一个值的检查，规则直接收到这个值。
- `RXRule` —— 针对一个值的同步规则。
- `RXAsyncRule` —— 稍后才有答复的规则，例如向服务器查询。
- `RXValidationMessage` —— 一条错误或警告，可以带一个代码。
- `RXValidationStatus` —— 一项检查的状态，或一组检查的汇总。
- `RXValidationOutcome` —— 一次 `validate(onDone)` 的结果。
- `RXValidationFeedback` —— 给字段打 `:rx-invalid`、`:rx-warning`、`:rx-validating`、`:rx-valid` 伪类。消息可显示在提示卡和字段图标的 Tooltip 里，也可以写入 Label 或交给应用自己的渲染函数。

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

提示卡默认跟随键盘焦点（`FOCUS`）。用 `feedback.hintCardTrigger(RXValidationFeedback.HintCardTrigger.HOVER)` 可以改为仅在鼠标悬停字段时显示。选择 `FOCUS_OR_HOVER` 后，可以在编辑一个字段的同时，悬停查看另一个字段的消息。移开鼠标或在原字段按键，提示卡就回到焦点所在的字段。

默认悬停 300 毫秒后显示提示卡。用 `hintCardShowDelay(Duration.ZERO)` 可以改为立即显示。悬停不会提前显示校验结果，例如鼠标经过尚未填写的新表单时，必填字段仍然保持安静。输入停顿多久后显示校验结果仍由 `revealDelay(...)` 控制。

将表单放在 `RXOverlayPane` 中即可显示提示卡和字段图标。对话框内的提示跟随字段所属的对话框。原生 JavaFX 输入框和消息标签通过 `RXOverlayPane`、`RXFlowPane` 等祖先节点获得验证样式。

做向导时，用 `RXStep.Validation.of(validator, feedback)` 给 `RXStepper` 的每个 `RXStep` 接上它自己的一组检查：向前走时等这一组的结果，没通过的步骤把步骤条留在原地，焦点落到它的第一个问题上。

## 构建与测试

编译核心模块：

```bash
mvn -pl rxcontrols compile
```

运行整个 reactor 的测试：

```bash
mvn test
```

构建所有模块但不安装：

```bash
mvn package
```

## 项目结构

```text
rxcontrols/
├── docs/images/         Sampler 预览图
├── rxcontrols/          核心控件库
├── rxcontrols-samples/  Sampler、Sample 与 Showcase
├── pom.xml              Maven reactor
└── LICENSE              Apache License 2.0
```

## 稳定性

首次发布前，API 仍可能调整。试用 RXControls 时，建议固定使用一个源码版本。

## 许可证

RXControls 使用 [Apache License 2.0](LICENSE) 许可证。
