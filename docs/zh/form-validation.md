# 表单验证

[← 返回 README](../../README_zh.md#指南) · [English](../form-validation.md) | 中文

包 `io.github.leewyatt.rxcontrols.utils.validation`。检查表单的输入，并把结果显示在字段上：

- `RXValidator` —— 作为整体放行的一组检查（一个表单，或向导的一步）；同步表单用 `validate()`，需要等服务器答复时用 `validate(onDone)`。
- `RXCheck` —— 对一个或多个输入的一项检查：规则、状态、消息，以及消息是否已揭示。规则用 `errorIf` / `warnIf`（条件加固定文字）、`rule`（返回一条消息，用于带代码或文字随输入变化的消息）或 `reportingRule`（报告任意多条消息，例如附件列表里每个文件各一条）添加。
- `RXValueCheck` —— 对一个值的检查，规则直接收到这个值。
- `RXRule` —— 针对一个值的同步规则。
- `RXAsyncRule` —— 稍后才有答复的规则，例如向服务器查询。
- `RXValidationMessage` —— 一条错误或警告，可以带一个代码。
- `RXValidationStatus` —— 一项检查的状态，或一组检查的汇总。
- `RXValidationOutcome` —— 一次 `validate(onDone)` 的结果。
- `RXValidationFeedback` —— 给字段打 `:rx-invalid`、`:rx-warning`、`:rx-validating`、`:rx-valid` 伪类。消息可显示在提示卡和字段图标的 Tooltip 里，也可以显示在 `RXFormItem` 的输入框下方、写入 Label 或交给应用自己的渲染函数。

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

## 输入框下方的消息

在 [`RXFormPane`](layouts.md#表单) 里，第三个参数传表单项。消息显示在输入框下方，排在说明文字后面，这个字段不再弹提示卡。这种方式不需要 `RXOverlayPane`：

```java
feedback.show(email, emailField, emailItem);
```

几个输入可以共用一个表单项，例如同一个标签下的两个日期。表单项会合并显示它们的消息，相同的消息只显示一次。

一行消息正好放进行间距，其他内容不会移动。更长的消息会把下面的行往下推。

不用 `RXValidator` 时，可以自己往表单项里加消息：

```java
emailItem.getMessages().setAll(RXValidationMessage.error("这个邮箱已注册"));
```

## 有时不参与校验的字段

隐藏的字段如果仍然参与校验，表单会过不去，用户却看不到原因。让它的检查和表单项用同一个条件：

```java
BooleanBinding forCompany = Bindings.equal(kind.valueProperty(), Kind.COMPANY);
taxItem.managedProperty().bind(forCompany);
taxItem.visibleProperty().bind(forCompany);
validator.check(taxNumber.textProperty())
        .when(forCompany)
        .errorIf(String::isBlank, "请输入税号");
```

用户可以增删的行，每行用自己的 `RXValidator`，通过 `validator.include(rowValidator)` 加入表单，删除行时一起 `dispose()`。这样，删除之后才到的服务器答复会被丢弃。

## 问题字段在可见区域之外

`focusFirstBlocking` 只移动焦点，不滚动。在 `ScrollPane` 里，之后再滚动到该字段：

```java
RXSmoothScroller scroller = RXSmoothScrollSupport.install(scrollPane);

if (feedback.focusFirstBlocking(validator)) {
    Scene scene = scrollPane.getScene();
    // 新出现的消息刚刚推动了下面的字段。应用样式之前，新消息没有高度。
    scene.getRoot().applyCss();
    scene.getRoot().layout();
    scroller.scrollTo(scene.getFocusOwner());
}
```

## 只在有修改时保存

`RXChangeTracker` 把当前值和原来的值比较，改了又改回来不算修改。它不依赖 `RXFormPane` 和校验，可以直接加到已有的页面上：

```java
RXChangeTracker changes = new RXChangeTracker();
changes.track(name.textProperty());
changes.track(country);
changes.trackList(tags);

save.disableProperty().bind(changes.dirtyProperty().not());
reset.setOnAction(event -> changes.reset());
```

填入另一条记录之前先调用 `reset()`，撤销还没提交的文字；填完后调用 `accept()`，之后就和这条记录的值比较。

**保存期间**用户可能继续编辑。用 `snapshot()` 记下提交的内容，保存成功后再接受它：

```java
RXChangeTracker.Snapshot sent = changes.snapshot();
service.save(customer).whenCompleteAsync((stored, failure) -> {
    if (failure == null && changes.accept(sent)) {
        trackedName.adopt(stored.name());
    }
}, Platform::runLater);
```

收到答复之前，表单仍算已修改，保存按钮也一直可点。保存进行中要禁用按钮：加一个 `BooleanProperty saving`，保存时设为 `true`，绑定改为 `changes.dirtyProperty().not().or(saving)`。也可以使用 `RXTaskButton`，它在运行时忽略点击。

期间的新修改仍然算未保存。如果表单这时已经换成另一条记录，`accept(sent)` 返回 `false`，什么也不改。`adopt` 用来接收服务器改写过的值，用户又改过的字段保留用户的输入；`trackedName` 是 `track` 的返回值。

**需要提交的输入控件。** `Spinner`、`DatePicker`、可编辑的 `ComboBox` 和数字输入框，在按回车或失去焦点时才接受输入的文字。跟踪时传控件本身，不要传它的值属性；数字输入框传值属性和输入框。这样一开始输入保存按钮就可用，重置也会撤销输入的文字：

```java
changes.track(amount);                      // Spinner、ComboBox 或 DatePicker
changes.track(age.valueProperty(), age);    // RXIntegerField 等数字输入框
```

用户按回车触发默认按钮时，焦点还在输入框里。在保存处理里先调用 `save.requestFocus()`，再校验和读取值。JavaFX 自带的两个控件还要多做一步：

- JavaFX 17 的 `DatePicker` 失去焦点时不接受输入的日期。要在保存处理里自己转换：`date.setValue(date.getConverter().fromString(date.getEditor().getText()))`；文字不是日期时会抛出 `DateTimeParseException`。`RXDatePicker` 会自己接受文字。
- `Spinner` 里的文字不是数字时，值保持不变，在 JavaFX 23 之前文字还会留在输入框中。给它的编辑框加一个只收数字的 `TextFormatter`，或者改用数字输入框。

这两种情况下，保存后表单仍算已修改，不会把用户看到的内容误当成已保存。在 `RXDatePicker` 等本库的选择器里输入文字时，选择器接受后才算修改。

完整示例：保存见 [`RXFormPaneDemo`](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXFormPaneDemo.java)，增删行和条件字段见 [`RXFormPaneContactsDemo`](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/demo/RXFormPaneContactsDemo.java)。

## 向导

做向导时，用 `RXStep.Validation.of(validator, feedback)` 给 `RXStepper` 的每个 `RXStep` 接上它自己的一组检查：向前走时等这一组的结果，没通过的步骤把步骤条留在原地，焦点落到它的第一个问题上。
