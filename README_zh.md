<h1 align="center">RXControls</h1>

<p align="center">
  <b>补上 JavaFX 没有自带的组件。</b><br>
  面向 JavaFX 17+ 桌面应用的 160 多个控件和布局。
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
  <a href="README.md">English</a> | 中文
</p>

<p align="center">
  <a href="#运行-sampler">运行 Sampler</a> ·
  <a href="#安装">安装</a> ·
  <a href="#快速开始">快速开始</a> ·
  <a href="#组件">组件</a> ·
  <a href="#指南">指南</a> ·
  <a href="https://javadoc.io/doc/io.github.leewyatt/rxcontrols">Javadoc</a>
</p>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/hero-dark.png">
  <img alt="RXSampler 首页，包含看板、日期范围日历、波浪进度指示器、七段数码时钟、瀑布流照片墙、堆叠面积图、进度环和音频频谱" src="docs/images/hero-light.png">
</picture>

## 亮点

- **应用级组件。** 看板、瀑布流照片墙、可编辑仪表盘、穿梭框、级联选择、命令面板和分步引导。
- **覆盖各种日期时间值。** 日期、周、月、季度、年、时间及其范围，都有内嵌视图和弹出选择器。
- **自带校验的表单。** 标签和输入框按列对齐，支持同步规则和需要询问服务器的规则、提示卡和字段图标、等待校验结果的向导步骤，还能知道哪些值被改过。
- **大型集合。** 虚拟化的列表、表格、树、瓦片网格、瀑布流和自由画布。表格还支持冻结列、排序和单元格编辑。
- **图表。** 环形图、玫瑰图、径向条、折线、柱、区间、瀑布图、河流图、漏斗图、桑基图、和弦图、雷达图、热力图、矩形树图、子弹图、仪表和迷你趋势图，数据变化时平滑过渡。
- **动效。** 70 多种页面转场、粒子特效、边框光束、涟漪、填充动画和平滑滚动。
- **纯 JavaFX。** 标准属性、JavaFX CSS 和可替换的 Skin，适配 Modena 和全部 AtlantaFX 主题。核心库是一个命名的 Java 模块，JavaFX 依赖只有 `javafx-controls`。

## 效果展示

<table>
  <tr>
    <td width="50%" valign="top">
      <img alt="RXSampler 的命令面板找到深色主题命令，窗口随即切换为深色主题" src="docs/images/command-palette.gif"><br>
      <b>命令面板。</b>窗口里的所有命令，搜一下就能找到。
    </td>
    <td width="50%" valign="top">
      <img alt="名言卡片依次以 Cube、Shatter、Wipe 和 Swap 转场切换" src="docs/images/page-transitions.gif"><br>
      <b>页面转场。</b><code>RXTransitionPane</code> 自带 70 多种动画，也可以自己编写。
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img alt="把一张卡片从看板的 To do 列拖到 In progress 列" src="docs/images/kanban.gif"><br>
      <b>看板。</b>在列内和列之间拖动卡片。
    </td>
    <td width="50%" valign="top">
      <img alt="点击结账按钮后迸出彩纸" src="docs/images/bursts.gif"><br>
      <b>粒子特效。</b>彩纸、爱心、烟花等效果，可以从任意节点播放。
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img alt="能源从来源到用途的桑基图、两个方案的雷达图、城市间往来的和弦图和音乐流派的河流图" src="docs/images/charts.png"><br>
      <b>图表。</b>14 种图表，带图例和数值提示，数据变化时平滑过渡。
    </td>
    <td width="50%" valign="top">
      <img alt="左侧是 BBCode 源文本，右侧是同一段文字显示出的标题、引用、列表、表格和代码块" src="docs/images/bbcode-view.png"><br>
      <b>带格式的文字。</b>用 BBCode 显示引用、列表、表格和代码，也可以自定义标签。
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img alt="项目表格，带复选框、状态标签、进度条和合计行，滚动其他列时“Open”按钮保持不动" src="docs/images/table-view.png"><br>
      <b>表格。</b>冻结列、排序、筛选按钮、合计行，单元格里可以放任意节点。
    </td>
    <td width="50%" valign="top">
      <img alt="用 RXSpatialView 绘制的像素风村庄，有村民、房屋和全图导航" src="docs/images/spatial-view.png"><br>
      <b>虚拟化画布。</b>两万多个物件的世界，只为看得见的创建单元格。
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img alt="分步引导调暗项目面板，显示欢迎步骤" src="docs/images/tour.png"><br>
      <b>分步引导。</b>调暗窗口，露出每一步的目标并加以说明。
    </td>
    <td width="50%" valign="top">
      <img alt="可编辑仪表盘，包含股价图、天气、房间开关、存储、发布进度、值班人员和营收卡片" src="docs/images/dashboard.png"><br>
      <b>可编辑仪表盘。</b>用户拖动、拉伸卡片，布局可以保存和恢复。
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <img alt="缩放面板中的组织结构图，旁边是导航图" src="docs/images/zoom-pane.png"><br>
      <b>缩放与平移。</b>照片和图表都能缩放，带导航图，还能定位节点。
    </td>
    <td width="50%" valign="top">
      <img alt="两个月并排显示，请假申请选中了 10 个工作日" src="docs/images/date-range.png"><br>
      <b>日期范围。</b>两个月并排显示，起止日期可以设置规则。
    </td>
  </tr>
</table>

## 开始使用

### 环境要求

- JDK 17 或更高版本。
- JavaFX 17 或更高版本，需要在自己的构建中声明。RXControls 不会把 JavaFX 带进你的项目，JavaFX 版本由你的应用决定。

### 安装

Maven：

```xml
<dependency>
    <groupId>io.github.leewyatt</groupId>
    <artifactId>rxcontrols</artifactId>
    <version>12.3.0</version>
</dependency>
```

Gradle（Kotlin DSL）：

```kotlin
implementation("io.github.leewyatt:rxcontrols:12.3.0")
```

> **从 RXControls 8.x 或 11.x 升级？** RXControls 12 是面向 JavaFX 17 及更高版本的重写，使用新的 group ID，包名改为 `io.github.leewyatt.rxcontrols`。8.x 和 11.x 通过 JitPack 发布，坐标为 `com.github.leewyatt:rxcontrols`，包名为 `com.leewyatt.rxcontrols`。它们的 API 与 RXControls 12 不兼容。从 RXControls 12 开始，版本号遵循语义化版本，不再跟随 JavaFX 版本。

### Java 模块

`rxcontrols` 模块传递依赖 `javafx.controls`。运行下方的快速开始示例时，需要将应用类所在的包导出给 `javafx.graphics`，以便 JavaFX 启动应用。

```java
module com.example.application {
    requires rxcontrols;
    exports com.example.application to javafx.graphics;
}
```

### 快速开始

使用 Modena 主题时，RXControls 会自动加载内置样式。下面的示例是一个小看板，在 `com.example.application` 包内新建 `HelloRxControls.java` 即可试用。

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
                column("待办", "设计图标", "编写文档", "审核 PR #42"),
                column("进行中", "拖放功能", "深色主题"),
                column("已完成", "搭建项目")));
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

卡片可以在列内拖动排序，也可以拖到其他列；拖动列标题可以调整列的顺序。如果还要显示对话框、消息条或验证提示，请先用 [`RXOverlayPane`](docs/zh/overlays.md) 包住场景的根节点。

样例模块中有一个类似的看板：[`RXKanbanViewDemo`](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXKanbanViewDemo.java)。

要使用 AtlantaFX 主题，请参阅[主题与 CSS](docs/zh/themes-and-css.md)。

## 运行 Sampler

RXSampler 用可交互的示例展示各个组件。在仓库根目录执行以下命令即可启动，示例代码位于独立的 `rxcontrols-samples` 模块中。

```bash
mvn -pl rxcontrols -am install -DskipTests
mvn -pl rxcontrols-samples javafx:run
```

RXSampler 默认跟随系统语言，若不支持该语言，则使用英文。点击工具栏的地球图标，可在简体中文、繁体中文、英语、日语、韩语、德语、西班牙语、法语、意大利语、葡萄牙语（巴西）和瑞典语之间切换。你选择的语言、主题和页面转场会保存下来，下次启动时自动恢复。

切换后保留当前页面、主题、转场和侧栏设置，内嵌示例恢复初始状态。在**页面转场**中选择**无动画**也会关闭语言切换的淡入淡出。独立的 Demo 和 Showcase 窗口保留原文。

按 **Ctrl+Shift+P**（macOS 上为 **⌘⇧P**）可以打开命令面板。依次输入 `switch` 打开页面、`dark` 选择深色主题、`fade` 更换页面转场，每次按 **Enter** 确认。它就是一个 [`RXCommandPalette`](rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/SamplerCommands.java)，你也可以加到自己的窗口里。

按 **Ctrl+K**（macOS 上为 **⌘K**）可以按组件名或分类名搜索。在提供入口的页面上，点击 **打开演示** 可查看独立示例，点击 **打开交互示例** 可调整组件属性。

工具栏支持切换主题和页面转场。点击动效图标可选 卡片、混合、水平翻转、垂直折叠、淡入淡出和无动画。要体验更多特效，可以打开 **RXTransitionPane** 页面中的 **选择动画** 卡片。

## 组件

以下 17 个分类与 RXSampler 的导航顺序一致。数量按列出的公开类型统计，共用一个示例页的类型分别计数。

<details>
<summary><b>按钮</b> · 13 · 线条、填充、长按、复制、任务和互动按钮，以及切换按钮、菜单按钮和快速拨号</summary>

| 组件 | 用途 |
|---|---|
| `RXButton` | 保留 JavaFX Button 语义，并增加 bounded ripple 和状态覆盖层。 |
| `RXTransitionButton` | 通过页面转场连接普通面和 alternate content 的双面按钮。 |
| `RXLineButton` | 带可逆线条装饰动画的按钮。 |
| `RXFloatingActionButton` | 基于 `RXButton` 的浮动操作按钮。 |
| `RXFillButton` | 带可逆填充装饰动画的按钮。 |
| `RXHoldButton` | 用户持续按住到指定时长后才触发。 |
| `RXCopyButton` | 生成并复制 `ClipboardContent`，随后短暂显示复制成功反馈。 |
| `RXTaskButton` | 显示外部任务的 pending、succeeded 和 failed 状态面。 |
| `RXReactionButton` | 用于 like/favorite/bookmark 的切换按钮，带图标 pop 和粒子 burst。 |
| `RXToggleButton` | 带 RXControls ripple 和状态反馈的 ToggleButton。 |
| `RXRadioToggleButton` | Button 外观的单选项，已选中时不会被用户再次点击取消。 |
| `RXMenuButton` | 打开 RXControls 弹出菜单的按钮。 |
| `RXSpeedDial` | 主 FAB 展开一组相关次级操作。 |

</details>

<details>
<summary><b>选择</b> · 12 · 复选框、单选按钮、开关、分段控件、标签、选择框、穿梭框、级联选择和取色</summary>

| 组件 | 用途 |
|---|---|
| `RXCheckBox` | 保留 JavaFX CheckBox 二态/三态语义，并提供自定义视觉与反馈。 |
| `RXRadioButton` | 保留 JavaFX RadioButton 语义，并提供自定义视觉与反馈。 |
| `RXSwitchButton` | 用于即时设置的 track/thumb 开关。 |
| `RXSegmentedControl<T>` | 由 `RXSegmentedItem<T>` 驱动的紧凑分段选择。 |
| `RXChip` | 可选择、可触发或可关闭的紧凑标签。 |
| `RXChipSet` | 一组 `RXChip` 节点的布局和选择管理器。 |
| `RXSelectBox<T>` | 可搜索的单选或多选框，支持虚拟化弹出列表、分组和自定义选中摘要。 |
| `RXTransferView<T, K>` | 双向穿梭框，两栏可独立搜索和调序，用稳定键记录目标列表的顺序。 |
| `RXCascader<T>` | 在 `RXCascaderView<T>` 外提供字段和 popup 外壳。 |
| `RXCascaderView<T>` | 支持选择、勾选、禁用继承和懒加载的内嵌多列层级浏览器。 |
| `RXColorPicker` | 色块字段，点击后在弹层中打开 `RXColorView`；编辑实时生效，每次完成的编辑触发一次 `onAction`。 |
| `RXColorView` | 可嵌入的颜色面板：饱和度/亮度区、色相与透明度滑条、HEX/RGB/HSB 输入、可选清除按钮和可折叠的预设分组。 |

</details>

<details>
<summary><b>滑块与评分</b> · 4 · 滑块、范围滑块、播放进度调节和评分</summary>

| 组件 | 用途 |
|---|---|
| `RXSlider` | 带刻度、halo 和可配置数值气泡的 Material 单值 Slider。 |
| `RXRangeSlider` | 带整段拖动和最小间距的 low/high 双 thumb 范围编辑器。 |
| `RXSeekBar` | 带主进度、secondary/buffer 进度和 seeking 状态的归一化媒体进度条。 |
| `RXRating` | 星级评分：任意小数精确绘制，输入支持整星、半星或任意小数，悬停只预览不提交。 |

</details>

<details>
<summary><b>表单输入</b> · 15 · 文本、密码与数字输入框及其 Material 版本、数字步进器、标签输入和文件上传</summary>

| 组件 | 用途 |
|---|---|
| `RXTextField` | 带 leading/trailing 节点槽和独立 text padding 的 TextField。 |
| `RXPasswordField` | 带节点槽和密码显示开关的 PasswordField。 |
| `RXIntegerField` | 带解析、提交和范围约束的强类型 `Integer` 输入。 |
| `RXLongField` | 强类型 `Long` 输入。 |
| `RXDoubleField` | 强类型 `Double` 输入。 |
| `RXDecimalField` | 面向精确十进制与本地化格式的 `BigDecimal` 输入。 |
| `RXNumberSpinner` | 带两个按钮的数字，六种按钮布局：点击或按住来加减，也可以点数字直接输入。支持整数或小数步长、范围和任意 `NumberFormat`，数字滚动到新值。 |
| `RXMaterialTextField` | 带浮动标签外观的 Material 文本框。 |
| `RXMaterialPasswordField` | 带浮动标签的 Material 密码框。启用显示密码按钮后，即使密码为空，按钮也保持在输入框末端。 |
| `RXMaterialIntegerField` | Material `Integer` 输入。 |
| `RXMaterialLongField` | Material `Long` 输入。 |
| `RXMaterialDoubleField` | Material `Double` 输入。 |
| `RXMaterialDecimalField` | Material 精确十进制输入。 |
| `RXChipInput<T>` | 将用户提交的多个值转换为 Chip 的文本输入控件。 |
| `RXFileUploadView` | 接收拖放、对话框选择或粘贴的文件，检查类型、大小和数量，并列出每个文件的缩略图和上传状态。可选：展开拖入的文件夹，让用户调整文件顺序。传输由应用提供的函数完成，返回 `CompletionStage`；控件负责排队、取消和重试。 |

</details>

<details>
<summary><b>搜索与补全</b> · 4 · 搜索框、筛选框、自动补全输入框和可附加到已有输入框的补全功能</summary>

| 组件 | 用途 |
|---|---|
| `RXSearchField<T>` | 搜索框：在一个可滚动弹窗里列出最近搜索和异步候选源的全部结果。 |
| `RXFilterField` | 筛选框：页面内容随每次按键筛选；只在用户要求时列出以前用过的筛选词。 |
| `RXAutoCompleteField` | 面向 String、适合 FXML 的本地同步自动完成文本框。 |
| `RXAutoCompletion<T>` | 泛型、代码优先的 `RXAutoCompleteField` 替代方案，可以把同一套建议弹层附着到任意现有 JavaFX `TextField`。 |

</details>

<details>
<summary><b>日期与时间</b> · 26 · 日期、时间、周、月、季度、年及其范围的内嵌视图和弹出选择器</summary>

| 值 | 内嵌视图 | 选择器 |
|---|---|---|
| `LocalDate` | `RXCalendarView` | `RXDatePicker` |
| `RXDateRange` | `RXDateRangeView` | `RXDateRangePicker` |
| `LocalDateTime` | `RXDateTimeView` | `RXDateTimePicker` |
| `RXDateTimeRange` | — | `RXDateTimeRangePicker` |
| `LocalTime` | `RXTimeView` | `RXTimePicker` |
| `RXTimeRange` | — | `RXTimeRangePicker` |
| 整周，用 `LocalDate` 表示 | `RXWeekView` | `RXWeekPicker` |
| 整周 `RXDateRange` | `RXWeekRangeView` | `RXWeekRangePicker` |
| `YearMonth` | `RXMonthView` | `RXMonthPicker` |
| `RXMonthRange` | `RXMonthRangeView` | `RXMonthRangePicker` |
| `RXYearQuarter` | `RXQuarterView` | `RXQuarterPicker` |
| `RXQuarterRange` | `RXQuarterRangeView` | `RXQuarterRangePicker` |
| `Year` | `RXYearView` | `RXYearPicker` |
| `RXYearRange` | `RXYearRangeView` | `RXYearRangePicker` |

</details>

<details>
<summary><b>数据视图</b> · 9 · 列表、表格、树、层级图、瓦片、瀑布流、二维画布、看板和时间线</summary>

| 组件 | 用途 |
|---|---|
| `RXListView<T>` | 支持可变行高、section、sticky/collapsible header 和多选的单列虚拟列表。 |
| `RXTableView<S>` | 行列双向虚拟化的表格，支持多级表头、冻结列、排序、拖动表头调整列序、单元格光标、单元格编辑、行号列和勾选列、置顶 / 置底行和合计行。 |
| `RXTreeView<T>` | 直接使用 `TreeItem` 的虚拟化树，支持筛选、按分支分页加载，以及用鼠标或键盘移动条目。 |
| `RXHierarchyView<T>` | 用卡片和连线展示 `TreeItem` 的层级图，如组织架构图，可以朝四个方向展开。 |
| `RXTileView<T>` | 支持 section、marquee 多选和列数变化动画的按行虚拟化瓦片网格。 |
| `RXMasonryView<T>` | 面向不等高 Cell 的虚拟化瀑布流。 |
| `RXSpatialView<T>` | 虚拟化的二维画布，可在任意位置摆放成千上万张卡片，如平面图、设备墙。 |
| `RXKanbanView<T>` | 支持卡片操作与移动事件的列式 Kanban 视图。 |
| `RXTimelineView` | 由 `RXTimelineItem` 驱动的等距事件/顺序/历史时间线。 |

</details>

<details>
<summary><b>图表</b> · 14 · 和弦图、环形图、玫瑰图、径向条、折线柱状区间瀑布图、河流图、雷达图、热力图、矩形树图、漏斗图、桑基图、子弹图、仪表和迷你趋势图</summary>

| 组件 | 用途 |
|---|---|
| `RXChordChart` | 用圆环内的丝带展示几个对象之间的联系有多强。 |
| `RXDonutChart` | 用圆环展示占比，中间显示总数或自定义节点，也可以画成饼图。 |
| `RXRoseChart` | 用角度相同的花瓣比较数量，面积代表数值，适合月份、风向这类循环数据。 |
| `RXRadialBarChart` | 用带底轨的圆环展示几个数值，名称写在起点。 |
| `RXCartesianChart` | 在同一组分类上画[折线、面积、柱、区间和瀑布](docs/zh/charts.md)，可以混用、堆叠、横过来，支持第二条数值轴和实时数据。 |
| `RXStreamChart` | 围绕中线流动的带子，展示各部分随时间的此消彼长。 |
| `RXRadarChart` | 从多个方面比较几个系列，网格可以是多边形或圆形。 |
| `RXHeatmapChart` | 用格子颜色展示数值表，带颜色刻度。 |
| `RXTreemapChart` | 用方块面积展示占比，项目很多时也适用。 |
| `RXFunnelChart` | 展示一个流程里每一步还剩多少，可以竖着或横着。 |
| `RXSankeyChart` | 展示数量在各阶段之间的流动、拆分和汇合，自动排布。 |
| `RXBulletChart` | 实际值与目标值对比，每行一条。 |
| `RXGauge` | 在分格或连续的弧线上展示单个数值，最大可到整圆。 |
| `RXSparkline` | 在一行文字的大小里用折线、面积或柱展示一组数字的走势，可以放进表格单元格。 |

</details>

<details>
<summary><b>文本展示</b> · 8 · 可选择、高亮和带格式的文本、动画标签、滚动数字和数码管</summary>

| 组件 | 用途 |
|---|---|
| `RXTextView` | 可选择、可复制、自动换行的只读文本。 |
| `RXHighlightTextView` | 在 `RXTextView` 上增加字面或正则关键词高亮。 |
| `RXBBCodeView` | 把 BBCode 显示成带格式、可选择的文本，支持链接、图片、列表、表格、引用、代码和自定义标签。 |
| `RXTransitionLabel` | 对文本替换播放动画的文本显示控件。 |
| `RXNumberFlow` | 数值变化时只滚动变化的数位，宽度随之变化，支持任意 `NumberFormat`。 |
| `RXFillLabel` | 带可逆填充装饰动画的 Label。 |
| `RXLineLabel` | 带可逆线条装饰动画的 Label。 |
| `RXDigit` | 纯展示的单个七段数码字形。 |

</details>

<details>
<summary><b>图片与音频</b> · 9 · 头像、图片、裁剪、缩放平移、音频频谱和同步歌词</summary>

| 组件 | 用途 |
|---|---|
| `RXAvatar` | 带图片、首字母和默认图标回退的圆形/圆角头像。 |
| `RXImageView` | 支持 contain/cover/fill、insets 和圆角的 Region 图片显示区。 |
| `RXImagePane` | 同时承载图片背景和普通子内容的 Region。 |
| `RXClipPathImageView` | 使用内置或自定义 SVG path 裁剪的 cover-fit 图片。 |
| `RXZoomPane` | [缩放和平移](docs/zh/zoom-pane.md)图片或带交互控件的图表，按节点定位。 |
| `RXZoomNavigator` | 可选的导航图，可拖动可见框，支持轮廓和单次截图。 |
| `RXAudioSpectrum` | 接收 magnitude 数组并委托可插拔 renderer 的 Canvas 频谱视图。 |
| `RXLrcView` | 支持手动浏览和恢复跟随的滚动同步歌词视图。 |
| `RXLrcLineView` | 使用页面转场显示当前单行歌词。 |

</details>

<details>
<summary><b>反馈与状态</b> · 12 · 徽标、缎带、进度环和进度条、加载动画、骨架屏和空状态</summary>

| 组件 | 用途 |
|---|---|
| `RXBadge` | 附着于内容角落或独立使用的 count、text、dot indicator。 |
| `RXRibbonBadge` | 横跨内容顶部 START/END 侧的折角文字缎带。 |
| `RXCircularProgressIndicator` | 可在中心显示内容的确定/不确定圆环 ProgressIndicator。 |
| `RXWaveProgressIndicator` | 使用动画水位和波浪显示进度的圆形 ProgressIndicator。 |
| `RXSegmentedProgressBar` | 确定或不确定的水平分段进度条。 |
| `RXSegmentedStepIndicator` | 通过事件报告交互请求的被动式 completed/current 步骤展示。 |
| `RXBarSpinner` | 由动画竖条组成的纯装饰 indeterminate activity。 |
| `RXDotPulse` | 由动画圆点组成的纯装饰 indeterminate activity。 |
| `RXSkeleton` | 带可选 shimmer 的矩形、圆形或文本行 skeleton。 |
| `RXSkeletonPane` | 在 skeleton 和真实内容槽之间切换。 |
| `RXPlaceholder` | 用于空态或错误态的 graphic、title、description 和 actions 展示。 |
| `RXStatePane` | content/empty/error 替换轴，加一条独立 loading overlay 轴。 |

</details>

<details>
<summary><b>对话框与覆盖层</b> · 10 · 对话框、命令面板、弹出框、抽屉、消息条和分步引导</summary>

| 组件 | 用途 |
|---|---|
| `RXOverlayPane` | 在内容节点上方承载对话框、消息条、引导、导航菜单面板、粒子效果和验证反馈。 |
| `RXDialog<R>` | 显示在 `RXOverlayPane` 内的对话框，默认开启模态，支持否决关闭请求和异步接收结果。 |
| `RXDialogContent` | 为 `RXDialog` 提供带标题和正文的标准内容区。 |
| `RXDialogContentBase` | 可访问所属对话框的 `Region`，用于自定义对话框内容。 |
| `RXCommandPalette` | 命令面板，列出应用的全部命令供搜索，显示在最近的 `RXOverlayPane` 内，可全程用键盘操作。 |
| `RXPopover` | 锚定到节点的弹出窗口。打开时焦点通常移入弹窗内容，悬停打开时焦点留在原处。 |
| `RXDrawerPane` | 从侧边滑入并覆盖主内容的临时抽屉。 |
| `RXSnackbarHost` | 管理消息条的显示、排队、替换和关闭。 |
| `RXTour` | 提供分步引导，在 `RXOverlayPane` 上加遮罩，露出每一步的目标节点，并在旁边显示步骤卡片。 |
| `RXBackdrop` | 可独立使用的动画遮罩和输入阻挡层。 |

</details>

<details>
<summary><b>导航与分页</b> · 8 · 侧边栏、导航菜单、标签页、面包屑、步骤条和分页</summary>

| 组件 | 用途 |
|---|---|
| `RXSidebar` | 支持 expanded/mini 模式的永久分层侧边栏。 |
| `RXNavigationMenu` | 横向导航条，各项共用一张面板，在项之间切换时面板平滑移动并改变尺寸。 |
| `RXMenuList` | 内联展示 RXControls 菜单模型。 |
| `RXTabPane` | 由可样式化 `RXTab` 模型驱动的标签页容器。 |
| `RXBreadcrumbBar<T>` | 带导航请求、分支菜单和中段折叠的 root-to-current 路径。 |
| `RXStepper` | 把一项长任务分成几步，横向或纵向：步骤头显示当前、已完成和出错的步骤，下面是当前步骤的内容。向前走时通过 `RXStep.Validation` 校验每一步。 |
| `RXPagination` | 上一页、下一页之间的页码按钮，另有简洁和可编辑简洁两种模式，可显示总数、每页条数选择和快速跳转。 |
| `RXPagedPane<T>` | 按页加载远程数据，处理加载遮罩、空视图和带重试的错误视图。分页栏可以放在内容上方或下方，两端都能放操作按钮等节点。 |

</details>

<details>
<summary><b>折叠与切换</b> · 5 · 手风琴、折叠面板、双面切换、页面转场和轮播</summary>

| 组件 | 用途 |
|---|---|
| `RXAccordion` | 协调多个 `RXTitledPane` 的单开或多开展开规则。 |
| `RXTitledPane` | 支持懒内容的独立可折叠 header/body 面板。 |
| `RXDualPane` | 在两个持久内容面之间切换，并保持稳定首选尺寸。 |
| `RXTransitionPane` | 每次替换任意 content Node 时播放转场。 |
| `RXCarousel` | 支持直接页面或懒加载 page factory 的索引式轮播。 |

</details>

<details>
<summary><b>布局</b> · 11 · 盒布局、响应式栅格、流式、瓦片和瀑布流布局、表单和可编辑仪表盘</summary>

| 组件 | 用途 |
|---|---|
| `RXBox` | 可切换横向/纵向的一维布局，支持 grow、margin、单项 alignment 和 baseline。 |
| `RXRow` | 根据断点解析列规格的响应式栅格行。 |
| `RXCol` | 与 `RXRow` 配套使用的栅格列和内容宿主。 |
| `RXFlowPane` | 可换行流式布局，分别控制整体、run 和 item 的对齐。 |
| `RXTilePane` | 面向现有节点的非虚拟化响应式瓦片网格，支持分布与重排动画。 |
| `RXMasonryPane` | 面向现有节点的非虚拟化瀑布流，支持跨列和响应式列数。 |
| `RXFormPane` | 表单布局：标签列与最长的标签同宽，输入框排成一列或多列，空间不够时标签移到输入框上方。 |
| `RXFormItem` | `RXFormPane` 里的一项：标签、任意输入控件、必填标记、说明文字和校验消息。 |
| `RXDashboardPane` | 可编辑仪表盘：固定列数、固定行高的网格，最终用户拖动、拉伸卡片，布局可保存为快照并恢复。 |
| `RXDashboardCard` | 与 `RXDashboardPane` 配套的卡片容器：内容、稳定 ID、锁定、跨度上下限和可选的拖动把手。 |
| `RXContentPane` | 最小化、可绑定的单内容 Region。 |

</details>

<details>
<summary><b>动效</b> · 5 · 入场与退场、粒子特效、边框光束、涟漪和平滑滚动</summary>

| 组件 | 用途 |
|---|---|
| `RXReveal` | 让任意布局里的节点[依次显示和隐藏](docs/zh/reveal.md)，进入视口时自动触发，也可由命令触发。 |
| `RXBursts` | 从任意节点或局部坐标播放粒子爆发，画在该节点上方最近的 `RXOverlayPane` 里；`RXBurstOptions` 用于完整配置。 |
| `RXBorderBeam` | 沿内容边框循环移动的装饰性高光。 |
| `RXRipplePane` | 给任意内容添加 bounded ripple 与 hover 反馈，不伪造 Button 语义。 |
| `RXSmoothScroller` | 为 JavaFX `ScrollPane` 提供平滑滚动，通过 `RXSmoothScrollSupport` 安装：滚轮动画、`scrollBy` 和 `scrollTo(node)`。 |

</details>

<details>
<summary><b>工具</b> · 4 · 值流、显示状态属性、表单验证和修改跟踪</summary>

| 组件 | 用途 |
|---|---|
| `RXStreams` | 运行在 JavaFX 应用线程上的值流：组合属性值、对输入防抖或节流、跟踪忙碌状态，并丢弃过期结果。 |
| `RXTreeShowingProperty` | 观察节点通过祖先、Scene 和 Window 链是否实际显示。 |
| `RXValidator` | 用同步和异步规则检查表单输入；`RXValidationFeedback` 把结果显示在字段上。 |
| `RXChangeTracker` | 判断数据有没有改过，可以重置，并保留保存期间的新修改。不限布局。 |

</details>

## 指南

- [主题与 CSS](docs/zh/themes-and-css.md)：style class、`-rx-*` 属性、CSS 参考页和 AtlantaFX 主题桥。
- [布局](docs/zh/layouts.md)：表单、可保存和恢复的仪表盘布局，以及带动画的添加和移除。
- [选择与文本输入](docs/zh/selection-and-input.md)：回填已保存的选择，在 `RXFilterField` 和 `RXSearchField` 之间怎么选，以及数字步进器和滚动数字。
- [数据视图与分页](docs/zh/data-views.md)：树、表格、层级图、二维画布、穿梭框、自定义渲染用的 Cell、分页和分页加载。
- [图表](docs/zh/charts.md)：怎么选图表、更新数据、混合图和实时图、区间带、瀑布图、漏斗图、河流图、桑基图与和弦图、颜色、仪表，以及表格里的迷你趋势图。
- [用 BBCode 显示带格式的文字](docs/zh/bbcode.md)：支持的标签、实时预览、自定义标签，以及显示来自陌生人的文字。
- [对话框与覆盖层](docs/zh/overlays.md)：对话框、弹出框、命令面板，以及覆盖层显示在哪里。
- [表单验证](docs/zh/form-validation.md)：检查、询问服务器的规则、输入框下方的消息、提示卡、带校验的向导步骤，以及只在有修改时保存。
- [值流](docs/zh/value-streams.md)：输入防抖、过期结果和组件之间共享的事件。
- [页面转场](docs/zh/page-transitions.md)：用动画切换内容，以及编写自己的转场。
- [入场与退场动画](docs/zh/reveal.md)：依次显示和隐藏页面上的节点、重播入场，以及滚动触发。
- [缩放与导航](docs/zh/zoom-pane.md)：缩放照片和图表，并在其中定位节点。
- [平滑滚动](docs/zh/smooth-scrolling.md)：在 `ScrollPane` 中按像素或滚动到指定节点，以及虚拟化视图自带的平滑滚动。

[Javadoc](https://javadoc.io/doc/io.github.leewyatt/rxcontrols) 涵盖全部公开类型。在本地浏览器打开 [CSS 参考页](rxcontrols-samples/src/main/resources/html/css-reference.html)，可以按组件、属性或选择器搜索，并把规则复制到应用的样式表中。

## 从源码构建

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
├── docs/                指南与 README 图片
├── licenses/            第三方代码的许可证文本
├── rxcontrols/          核心控件库
├── rxcontrols-samples/  Sampler、Sample 与 Showcase
├── pom.xml              Maven reactor
├── LICENSE              Apache License 2.0
└── NOTICE               第三方声明
```

## 致谢

RXControls 包含源自两个开源项目的代码：

- `RXFieldBaseSkin` 修改自 [ControlsFX](https://github.com/controlsfx/controlsfx) 的 `CustomTextFieldSkin`，该项目使用 BSD 3-Clause 许可证。
- `RXDashboardPane` 的拖动规则移植自 [gridstack.js](https://github.com/gridstack/gridstack.js) 14.1.1，该项目使用 MIT 许可证。

它们的许可证文本位于 [NOTICE](NOTICE) 和 [licenses](licenses) 中，jar 包的 `META-INF` 也附带了这些文本。

部分组件的设计受到以下作品的启发：[Gleidson28](https://github.com/Gleidson28)（轮播和填充按钮）、[Yuichi Sakuraba](https://gist.github.com/skrb/1c62b77ef7ddb3c7adf4)（柔和页面转场）和 [Swiper](https://swiperjs.com/)（轮播）。

感谢 [AtlantaFX](https://github.com/mkpaz/atlantafx)：RXControls 适配了它的全部主题，它对 BBCode 的支持也让我们有了制作 `RXBBCodeView` 的想法。

Sampler 和示例中的图片均由 AI 生成。

## 许可证

RXControls 使用 [Apache License 2.0](LICENSE) 许可证。上面列出的第三方代码保留各自的许可证。
