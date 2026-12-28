# 页面转场

[← 返回 README](../../README_zh.md#指南) · [English](../page-transitions.md) | 中文

用 [`RXTransitionPane`](../../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXTransitionPaneSamples.java) 在 JavaFX 节点之间切换。下面从收件箱滑入邮件详情，返回时向相反方向滑动。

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
