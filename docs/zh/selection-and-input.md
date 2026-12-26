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
