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
