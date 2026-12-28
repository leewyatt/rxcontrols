# 主题与 CSS

[← 返回 README](../../README_zh.md#指南) · [English](../themes-and-css.md) | 中文

在本地浏览器打开 [CSS 参考页](../../rxcontrols-samples/src/main/resources/html/css-reference.html)，可以按组件、属性或选择器搜索，并把规则复制到应用的样式表中。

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
