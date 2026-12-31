# 选择与文本输入

[← 返回 README](../../README_zh.md#指南) · [English](../selection-and-input.md) | 中文

## 在 RXSelectBox 中回填选择

用 [`RXSelectBox`](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXSelectBoxSamples.java) 回填已保存的选择时，先加载选项，再调用 `clearAndSelectItems` 替换当前选择。列表中不存在的值会被忽略。

```java
RXSelectBox<String> workModes = new RXSelectBox<>();
workModes.setSelectionMode(SelectionMode.MULTIPLE);
workModes.getItems().setAll("Remote", "Hybrid", "On site");
workModes.clearAndSelectItems(List.of("Remote", "Hybrid"));
```

使用默认选择模型时，删除最后一个已选项会清空选择。整批替换列表时，最多只保留主选项。需要保留多选结果时，先复制 `getSelectedItems()`，替换列表后再把副本传给 `clearAndSelectItems`。

## RXFilterField 还是 RXSearchField

结果就在页面上（应用随文字筛选的列表、表格或树），打字时要一直看得见，或者 Enter 要和普通文本框一样，用 `RXFilterField`。打字时不弹出任何东西；点放大镜或按 ↓ 才列出以前用过的筛选词。要在输入框下方的弹窗里显示候选，或者让用户从候选里选中一个业务对象，用 `RXSearchField<T>`；它每次搜索只通过 `RXSearchEvent.SUBMITTED` 报告一次。

## 加减数字和滚动数字

`RXNumberSpinner` 是带两个按钮的数字输入框，只保存最近一次提交的数值。`value` 可以是任何 `Number`；控件写入的是 `BigDecimal`，所以小数步长累加没有误差。

```java
RXNumberSpinner weight = new RXNumberSpinner(0, 20, 1.5);
weight.setStep(0.25);
weight.setNumberFormat(new DecimalFormat("0.00 kg"));
weight.setButtonLayout(RXNumberSpinner.ButtonLayout.END_VERTICAL);
weight.valueProperty().addListener((observable, before, now) -> updatePrice(now.doubleValue()));
```

输入的数字在按 Enter、焦点离开或调用 `commitValue()`（例如用快捷键保存表单）时提交一次，并按显示格式舍入；只要整数时，设置 `NumberFormat.getIntegerInstance()`，它不接受小数。按住按钮时每走一步都是一次变化，耗时的操作请延迟执行。如果以输入为主、允许留空，或者模型需要固定的数字类型，改用 `RXIntegerField` 等[强类型数字输入框](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/NumberFieldSamples.java)。

`RXNumberFlow` 只负责显示数字。显示时、分、秒时设置 `wrapAt`，从 00 到 59 就走短的那一边：

```java
RXNumberFlow minutes = new RXNumberFlow(0);
minutes.setNumberFormat(new DecimalFormat("00"));
minutes.setWrapAt(60);
```

不是数字的文字用 `RXTransitionLabel`。
