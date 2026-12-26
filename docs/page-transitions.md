# Page transitions

[← Back to README](../README.md#guides) · English | [中文](zh/page-transitions.md)

Use [`RXTransitionPane`](../rxcontrols-samples/src/main/java/io/github/leewyatt/rxcontrols/samples/sampler/pages/RXTransitionPaneSamples.java) to switch between JavaFX nodes. For example, slide from an inbox to a message and reverse the direction when the user goes back.

```java
RXTransitionPane pages = new RXTransitionPane(inbox);
pages.setAnimation(new AnimSlide());
openButton.setOnAction(event -> pages.transitionTo(details, TransitionDirection.FORWARD));
backButton.setOnAction(event -> pages.transitionTo(inbox, TransitionDirection.BACKWARD));
```

Set the animation to `null` for an immediate switch. To create a custom transition, implement `PageAnimation` or extend `PageAnimationBase`. Give each live host its own instance. Each call to `getAnimation(TransitionContext)` must return a fresh JavaFX animation, and `jumpToEnd()` must leave the pages in the same state as normal completion.

The `io.github.leewyatt.rxcontrols.animation.page` package includes the following types.

- Contracts and context: `PageAnimation`, `PageAnimationBase`, `TransitionContext`, `TransitionDirection`, `TransitionResolver`.
- Presets: `AnimAccordion`, `AnimAround`, `AnimBarn`, `AnimBlend`, `AnimBlinds`, `AnimBounce`, `AnimBox`, `AnimCards`, `AnimCascade`, `AnimCheckerboard`, `AnimCircle`, `AnimCircleWave`, `AnimCircles`, `AnimComb`, `AnimConveyor`, `AnimCorner`, `AnimCross`, `AnimCube`, `AnimCube4`, `AnimCurtain`, `AnimDiamond`, `AnimDipToColor`, `AnimDissolve`, `AnimDomino`, `AnimDoorway`, `AnimDrain`, `AnimFade`, `AnimFlash`, `AnimFlip`, `AnimFold`, `AnimGallery`, `AnimGaussianBlur`, `AnimGlitch`, `AnimHoneycomb`, `AnimIris`, `AnimLouver`, `AnimMelt`, `AnimMosaic`, `AnimMotionBlur`, `AnimNewspaper`, `AnimNone`, `AnimParallax`, `AnimPeel`, `AnimPinwheel`, `AnimPixelate`, `AnimRandomTiles`, `AnimRectangle`, `AnimReveal`, `AnimRipple`, `AnimRotate`, `AnimSector`, `AnimSelector`, `AnimSerpentine`, `AnimShapeReveal`, `AnimShatter`, `AnimShatterRadial`, `AnimShred`, `AnimShrink`, `AnimShutter`, `AnimSlide`, `AnimSlideIn`, `AnimSpinStrips`, `AnimSpiralTiles`, `AnimSplit`, `AnimSplitWipe`, `AnimSqueeze`, `AnimStack`, `AnimSwap`, `AnimSwing`, `AnimTiltSlide`, `AnimWave`, `AnimWedge`, `AnimWhipPan`, `AnimWind`, `AnimWipe`, `AnimZigzagWipe`, `AnimZoom`.
