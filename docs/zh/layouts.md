# 布局

[← 返回 README](../../README_zh.md#指南) · [English](../layouts.md) | 中文

## 表单

`RXFormPane` 让表单的标签和输入框自动对齐。把每个输入控件放进一个 `RXFormItem`，控件和它已有的绑定都不用改。

```java
RXFormItem email = new RXFormItem("邮箱", emailField);
email.setRequired(true);
email.setHelpText("确认邮件会发到这个地址。");

RXFormPane form = new RXFormPane(
        new RXFormItem("姓名", nameField),
        email,
        new RXFormItem("入住时间", new HBox(8, arrival, departure)),
        new RXFormItem(null, new HBox(8, save, cancel)));
form.setMaxColumns(2);
```

- 标签列与最长的标签同宽，上限是 `maxLabelWidth`。切换语言、表单项增减时会自动调整。
- 表单只看自己的宽度。输入框将窄于 `minContentWidth` 或它自己的最小宽度时，先减少列数，再把标签移到输入框上方。
- 不带标签的表单项与输入框对齐。直接加进表单的其他节点（如标题、分隔线）占一整行。
- `RXFormPane.setColumnSpan(item, 2)` 让一项占两列；FXML 里在该项上写 `RXFormPane.columnSpan="2"`。
- 下拉框、Spinner 和各种选择器与文本框一样宽。想让某一个窄一些，设置输入控件的 `maxWidth`，设在表单项上不起作用。

要隐藏一项并收起它的位置，两个属性都要绑定：

```java
taxItem.managedProperty().bind(company.selectedProperty());
taxItem.visibleProperty().bind(company.selectedProperty());
```

在 FXML 里，输入控件写在表单项里面：

```xml
<RXFormPane maxColumns="2">
    <RXFormItem label="%customer">
        <TextField fx:id="customer"/>
    </RXFormItem>
</RXFormPane>
```

在输入框下方显示校验消息，见[表单验证](form-validation.md)。

## 仪表盘

在[仪表盘示例](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXDashboardPaneSamples.java)中，拖动卡片可以改变位置，拖动右侧或底部边缘可以调整大小。用 `getLayout()` 获取布局快照，再用 `applyLayout()` 恢复。

## 布局动画

在 `RXFlowPane`、`RXTilePane`、`RXMasonryPane` 和 `RXDashboardPane` 中，调用 `addAnimated` 或 `addAllAnimated` 可让新项淡入。直接添加到列表的项会立即显示。开启 `animated` 后，已有项仍可滑动到新位置。

Flow、Tile、Masonry 还提供 `removeAnimated`、`removeAllAnimated` 和 `clearAnimated`。淡出节点立即让出布局空间，动画结束后才离开 `getChildren()`。直接操作列表会立即移除节点，Dashboard 仍通过 `getCards()` 直接删除卡片。
