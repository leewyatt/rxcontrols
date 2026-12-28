package io.github.leewyatt.rxcontrols.samples.test;

import io.github.leewyatt.rxcontrols.RXSmoothScrollSupport;
import io.github.leewyatt.rxcontrols.utils.RXTreeShowingProperty;

import javafx.animation.AnimationTimer;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.event.Event;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcTo;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.FillRule;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Automated probe for keeping an in-scene spotlight (an even-odd mask with a hole) and a card
 * on a target node while the target moves, for the planned guided-tour component.
 *
 * <p>Three update strategies are compared, each run alone per scenario: reading the target
 * after every layout pass (a scene post-layout pulse listener), change listeners on the target
 * and the overlay layer, and an animation timer, which reads before layout. A verifier,
 * registered as the last post-layout listener, compares what the strategy applied with the
 * target's visible rectangle at the point where the frame is handed to rendering; a difference
 * means that frame was drawn with the hole off the target.
 *
 * <p>Arguments: {@code -o <file>} also writes the report to that file (UTF-8); {@code -i} opens
 * the rig for a manual look instead (post-layout strategy; scroll and resize by hand).
 */
public final class TourFollowProbe {

    // ==================== Strategies ====================

    private enum Strategy {
        POST_LAYOUT("B 布局后回调"),
        LISTENERS("A 属性监听"),
        TIMER("C AnimationTimer");

        private final String label;

        Strategy(String label) {
            this.label = label;
        }
    }

    // ==================== Constants ====================

    private static final double TOLERANCE = 0.5;
    private static final double PADDING = 6.0;
    private static final double RADIUS = 6.0;
    private static final double CARD_WIDTH = 160.0;
    private static final double CARD_HEIGHT = 56.0;
    private static final double CARD_GAP = 8.0;
    private static final long FX_TIMEOUT_SECONDS = 20;

    // ==================== State ====================

    // Per-pulse log of one run, printed with -v; null when not tracing.
    private static List<String> trace;
    private static final long TRACE_START = System.nanoTime();
    private static boolean verbose;
    private final List<String> traces = new ArrayList<>();

    private final StringBuilder report = new StringBuilder();
    private final List<String> errors = new ArrayList<>();
    private Rig rig;

    public static void main(String[] args) throws Exception {
        List<String> argList = Arrays.asList(args);
        int out = argList.indexOf("-o");
        String outFile = out >= 0 && out + 1 < args.length ? args[out + 1] : null;
        boolean interactive = argList.contains("-i");
        verbose = argList.contains("-v");

        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        Platform.setImplicitExit(false);

        TourFollowProbe probe = new TourFollowProbe();
        if (interactive) {
            probe.fx(probe::openInteractive);
            return;
        }
        try {
            probe.runAll();
        } finally {
            Platform.exit();
        }
        System.out.println(probe.report);
        if (outFile != null) {
            try {
                Files.write(Paths.get(outFile), probe.report.toString().getBytes(StandardCharsets.UTF_8));
                System.err.println("Report written to " + Paths.get(outFile).toAbsolutePath());
            } catch (IOException ex) {
                System.err.println("Could not write the report: " + ex);
            }
        }
    }

    // ==================== Run ====================

    private void runAll() {
        fx(() -> Thread.currentThread().setUncaughtExceptionHandler((thread, ex) -> errors.add(ex.toString())));
        report.append("# V2 跟随探针结果\n\n");
        report.append("环境：JavaFX ").append(System.getProperty("javafx.runtime.version"))
                .append("，Java ").append(System.getProperty("java.version")).append("，")
                .append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version"))
                .append("。\n\n");
        report.append("每个场景对每种策略单独跑一遍（场景里只装这一种策略）。列的含义：\n\n");
        report.append("- **帧**：运动期间这个场景走过的 pulse 数（最后注册的 post-layout 校验回调的调用次数）。\n");
        report.append("- **错位帧**：交给渲染时，洞（策略最后一次写入的矩形）和目标的可见矩形相差超过 ")
                .append(TOLERANCE).append(" px 的帧数；括号里是最大偏差。\n");
        report.append("- **部分被裁**：运动期间目标只露出一部分（被某级 clip 裁掉一块）的帧数，用来确认场景确实走到了裁剪的情况。\n");
        report.append("- **写入**：策略更新遮罩和卡片的次数。\n");
        report.append("- **停后 pulse**：运动停止后 400 ms 内又走了几个 pulse（策略自己的写入引起的额外 pulse 也算在内）。\n");
        report.append("- **终态**：运动停止 400 ms 后洞是否和目标对齐。\n\n");

        List<Scenario> scenarios = scenarios();
        report.append("| 场景 | 策略 | 帧 | 错位帧 | 部分被裁 | 写入 | 停后 pulse | 终态 |\n");
        report.append("|---|---|---|---|---|---|---|---|\n");
        for (Scenario scenario : scenarios) {
            for (Strategy strategy : Strategy.values()) {
                boolean tracing = verbose && strategy == Strategy.POST_LAYOUT;
                trace = tracing ? new ArrayList<>() : null;
                Result r = run(scenario, strategy);
                if (tracing) {
                    traces.add("### " + scenario.name + "（" + strategy.label + "）\n\n```\n"
                            + String.join("\n", trace) + "\n```\n");
                    trace = null;
                }
                report.append("| ").append(scenario.name).append(" | ").append(strategy.label).append(" | ")
                        .append(r.frames).append(" | ").append(r.mismatches)
                        .append(r.mismatches > 0 ? String.format(Locale.ROOT, "（%.1f px）", r.maxError) : "")
                        .append(" | ").append(r.clippedFrames).append(" | ").append(r.writes).append(" | ").append(r.pulsesAfterStop)
                        .append(" | ").append(r.settled ? "对齐" : "**错位**").append(" |\n");
            }
        }
        report.append('\n');
        idleSection();
        clipSection();
        costSection();
        if (!traces.isEmpty()) {
            report.append("\n## 逐帧日志（-v，布局后回调策略）\n\n");
            for (String t : traces) {
                report.append(t).append('\n');
            }
        }
        if (!errors.isEmpty()) {
            report.append("\n## 异常\n\n");
            for (String error : errors) {
                report.append("- ").append(error).append('\n');
            }
        }
        fx(() -> {
            if (rig != null) {
                rig.stage.hide();
            }
        });
    }

    // ==================== Scenarios ====================

    private static final class Scenario {

        final String name;
        final Function<Rig, Node> target;
        final Consumer<Rig> prepare;
        final Motion motion;

        Scenario(String name, Function<Rig, Node> target, Consumer<Rig> prepare, Motion motion) {
            this.name = name;
            this.target = target;
            this.prepare = prepare;
            this.motion = motion;
        }
    }

    /**
     * Starts the motion on the FX thread and calls {@code done} on the FX thread when it ends.
     */
    @FunctionalInterface
    private interface Motion {
        void start(Rig rig, Runnable done);
    }

    private List<Scenario> scenarios() {
        List<Scenario> list = new ArrayList<>();
        list.add(new Scenario("M1 ScrollPane 逐帧 setVvalue", r -> r.rowTarget, r -> r.outer.setVvalue(0.0),
                (r, done) -> frames(40, i -> r.outer.setVvalue(i * 0.006), done)));
        list.add(new Scenario("M2 滚轮事件（pulse 之间到达）", r -> r.rowTarget, r -> r.outer.setVvalue(0.0),
                (r, done) -> wheelBetweenPulses(r, r.rowTarget, 30, -12.0, done)));
        list.add(new Scenario("M3 平滑滚动（RXSmoothScrollSupport）", r -> r.rowTarget, r -> {
            r.outer.setVvalue(0.0);
            RXSmoothScrollSupport.install(r.outer);
        }, (r, done) -> wheelBetweenPulses(r, r.rowTarget, 12, -40.0, () -> after(600, () -> {
            RXSmoothScrollSupport.uninstall(r.outer);
            done.run();
        }))));
        list.add(new Scenario("M4 视口变小，目标被裁（目标本身不动）", r -> r.clipTarget, r -> {
            r.outer.setVvalue(0.0);
            r.bottomFiller.setPrefHeight(0.0);
        }, (r, done) -> frames(60, i -> r.bottomFiller.setPrefHeight(i * 6.0), done)));
        list.add(new Scenario("M5 程序改窗口宽度", r -> r.centeredTarget, r -> r.stage.setWidth(Rig.WIDTH),
                (r, done) -> frames(30, i -> {
                    r.stage.setWidth(Rig.WIDTH + i * 6.0);
                    if (trace != null) {
                        trace.add(String.format(Locale.ROOT, "%6.1f ms  frame %d  setWidth %.0f -> stage %.0f",
                                (System.nanoTime() - TRACE_START) / 1e6, i, Rig.WIDTH + i * 6.0, r.stage.getWidth()));
                    }
                }, done)));
        list.add(new Scenario("M6 兄弟节点变宽，布局推着目标走", r -> r.layoutTarget, r -> r.spacer.setPrefWidth(0.0),
                (r, done) -> frames(40, i -> r.spacer.setPrefWidth(i * 4.0), done)));
        list.add(new Scenario("M7 目标自己 translateX 动画", r -> r.animTarget, r -> r.animTarget.setTranslateX(0.0),
                (r, done) -> timeline(r.animTarget.translateXProperty(), 200.0, done)));
        list.add(new Scenario("M8 祖先 translateX 动画", r -> r.groupTarget, r -> r.animGroup.setTranslateX(0.0),
                (r, done) -> timeline(r.animGroup.translateXProperty(), 200.0, done)));
        list.add(new Scenario("M9 目标变宽（布局改尺寸）", r -> r.sizeTarget, r -> r.sizeTarget.setPrefWidth(80.0),
                (r, done) -> frames(40, i -> r.sizeTarget.setPrefWidth(80.0 + i * 4.0), done)));
        list.add(new Scenario("M10 嵌套 ScrollPane：内层滚动", r -> r.innerTarget, r -> {
            r.outer.setVvalue(0.55);
            r.inner.setVvalue(0.0);
        }, (r, done) -> frames(40, i -> r.inner.setVvalue(i * 0.02), done)));
        list.add(new Scenario("M11 嵌套 ScrollPane：外层滚动，内层视口被外层裁", r -> r.innerTarget, r -> {
            r.outer.setVvalue(0.45);
            r.inner.setVvalue(0.4);
        }, (r, done) -> frames(40, i -> r.outer.setVvalue(0.45 + i * 0.004), done)));
        list.add(new Scenario("M12 祖先 visible=false", r -> r.hideTarget, r -> r.hideBox.setVisible(true),
                (r, done) -> after(100, () -> {
                    r.hideBox.setVisible(false);
                    after(200, done);
                })));
        list.add(new Scenario("M13 目标所在行被移出场景", r -> r.removeTarget, r -> {
            if (!r.topBar.getChildren().contains(r.removeBox)) {
                r.topBar.getChildren().add(r.removeBox);
            }
        }, (r, done) -> after(100, () -> {
            r.topBar.getChildren().remove(r.removeBox);
            after(200, done);
        })));
        return list;
    }

    // ==================== Motion helpers ====================

    private static void frames(int count, IntConsumer step, Runnable done) {
        AnimationTimer timer = new AnimationTimer() {
            private int frame;

            @Override
            public void handle(long now) {
                frame++;
                step.accept(frame);
                if (frame >= count) {
                    stop();
                    done.run();
                }
            }
        };
        timer.start();
    }

    private static void timeline(DoubleProperty property, double to, Runnable done) {
        Timeline timeline = new Timeline(new KeyFrame(Duration.millis(500.0),
                new KeyValue(property, to, Interpolator.LINEAR)));
        timeline.setOnFinished(event -> done.run());
        timeline.play();
    }

    // Waits without an animation: a running Timeline would itself keep pulses going and hide
    // the pulses a strategy causes.
    private static void after(double millis, Runnable action) {
        Thread waiter = new Thread(() -> {
            sleep((long) millis);
            Platform.runLater(action);
        }, "quiet-wait");
        waiter.setDaemon(true);
        waiter.start();
    }

    // Real wheel input reaches the FX thread between pulses; a background thread posts the
    // events with runLater about once per frame so they arrive the same way.
    private static void wheelBetweenPulses(Rig rig, Node over, int count, double deltaY, Runnable done) {
        Thread poster = new Thread(() -> {
            for (int i = 0; i < count; i++) {
                Platform.runLater(() -> wheel(over, deltaY));
                sleep(16);
            }
            Platform.runLater(() -> after(100, done));
        }, "wheel-poster");
        poster.setDaemon(true);
        poster.start();
    }

    private static void wheel(Node over, double deltaY) {
        Bounds local = over.getBoundsInLocal();
        Point2D scene = over.localToScene(local.getCenterX(), local.getCenterY());
        Point2D screen = over.localToScreen(local.getCenterX(), local.getCenterY());
        if (scene == null || screen == null) {
            return;
        }
        Event.fireEvent(over, new ScrollEvent(ScrollEvent.SCROLL, scene.getX(), scene.getY(),
                screen.getX(), screen.getY(), false, false, false, false, false, false,
                0.0, deltaY, 0.0, deltaY, ScrollEvent.HorizontalTextScrollUnits.NONE, 0.0,
                ScrollEvent.VerticalTextScrollUnits.NONE, 0.0, 0, null));
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    // ==================== One run ====================

    private static final class Result {
        int frames;
        int mismatches;
        int clippedFrames;
        double maxError;
        int writes;
        int pulsesAfterStop;
        boolean settled;
    }

    private Result run(Scenario scenario, Strategy strategy) {
        Result result = new Result();
        CountDownLatch finished = new CountDownLatch(1);
        fx(() -> {
            if (rig == null) {
                rig = new Rig();
                rig.stage.show();
            }
            rig.reset();
            scenario.prepare.accept(rig);
        });
        // Let the reset settle before the strategy is installed.
        waitPulses(6);
        fx(() -> {
            Node target = scenario.target.apply(rig);
            Follower follower = new Follower(rig.layer, target, strategy);
            Verifier verifier = new Verifier(rig, follower, result);
            follower.install();
            verifier.install();
            scenario.motion.start(rig, () -> {
                verifier.motionStopped();
                after(400, () -> {
                    verifier.finish();
                    follower.uninstall();
                    verifier.uninstall();
                    finished.countDown();
                });
            });
        });
        await(finished);
        return result;
    }

    // ==================== Follower (the code under test) ====================

    /**
     * Keeps a spotlight and a card on the target with one strategy.
     */
    private static final class Follower {

        final Pane layer;
        final Node target;
        final Strategy strategy;
        final HolePath hole = new HolePath();
        final Region card = new Region();
        Bounds applied;
        double appliedWidth = -1.0;
        double appliedHeight = -1.0;
        int writes;
        long readNanos;
        int reads;

        private final Runnable postLayout = this::refresh;
        private final ChangeListener<Object> listener = (obs, oldValue, newValue) -> refresh();
        private RXTreeShowingProperty showing;
        private final AnimationTimer timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                refresh();
            }
        };

        Follower(Pane layer, Node target, Strategy strategy) {
            this.layer = layer;
            this.target = target;
            this.strategy = strategy;
            card.setManaged(false);
            card.setMouseTransparent(true);
            card.setBackground(new Background(new BackgroundFill(Color.web("#fffbe6"), new CornerRadii(4), Insets.EMPTY)));
            card.resize(CARD_WIDTH, CARD_HEIGHT);
        }

        void install() {
            layer.getChildren().addAll(hole.path, card);
            switch (strategy) {
                case POST_LAYOUT:
                    layer.getScene().addPostLayoutPulseListener(postLayout);
                    break;
                case LISTENERS:
                    target.boundsInParentProperty().addListener(listener);
                    target.localToSceneTransformProperty().addListener(listener);
                    layer.layoutBoundsProperty().addListener(listener);
                    layer.localToSceneTransformProperty().addListener(listener);
                    showing = new RXTreeShowingProperty(target);
                    showing.addListener(listener);
                    break;
                case TIMER:
                default:
                    timer.start();
                    break;
            }
            refresh();
        }

        void uninstall() {
            layer.getScene().removePostLayoutPulseListener(postLayout);
            target.boundsInParentProperty().removeListener(listener);
            target.localToSceneTransformProperty().removeListener(listener);
            layer.layoutBoundsProperty().removeListener(listener);
            layer.localToSceneTransformProperty().removeListener(listener);
            if (showing != null) {
                showing.removeListener(listener);
                showing.dispose();
            }
            timer.stop();
            layer.getChildren().removeAll(hole.path, card);
        }

        void refresh() {
            long start = System.nanoTime();
            Bounds rect = visibleRect(target, layer);
            readNanos += System.nanoTime() - start;
            reads++;
            double w = layer.getWidth();
            double h = layer.getHeight();
            if (same(rect, applied) && w == appliedWidth && h == appliedHeight) {
                return;
            }
            applied = rect;
            appliedWidth = w;
            appliedHeight = h;
            writes++;
            hole.update(w, h, rect);
            if (rect == null) {
                card.relocate((w - CARD_WIDTH) / 2.0, (h - CARD_HEIGHT) / 2.0);
            } else {
                double x = Math.max(0.0, Math.min(rect.getMinX(), w - CARD_WIDTH));
                double y = rect.getMaxY() + PADDING + CARD_GAP;
                if (y + CARD_HEIGHT > h) {
                    y = rect.getMinY() - PADDING - CARD_GAP - CARD_HEIGHT;
                }
                card.relocate(x, y);
            }
        }
    }

    // ==================== Verifier ====================

    /**
     * Last post-layout listener of the scene: what it sees is what gets synchronized for
     * rendering in this pulse.
     */
    private static final class Verifier {

        final Rig rig;
        final Follower follower;
        final Result result;
        boolean moving = true;
        int pulsesAfterStop;
        private final Runnable check = this::check;

        Verifier(Rig rig, Follower follower, Result result) {
            this.rig = rig;
            this.follower = follower;
            this.result = result;
        }

        void install() {
            rig.scene.addPostLayoutPulseListener(check);
        }

        void uninstall() {
            rig.scene.removePostLayoutPulseListener(check);
        }

        void motionStopped() {
            moving = false;
        }

        void check() {
            if (!moving) {
                pulsesAfterStop++;
                return;
            }
            result.frames++;
            if (partlyClipped(follower.target, follower.layer)) {
                result.clippedFrames++;
            }
            if (trace != null) {
                trace.add(String.format(Locale.ROOT, "%6.1f ms  pulse  layer %.0f  applied %.0f  truth %s",
                        (System.nanoTime() - TRACE_START) / 1e6, follower.layer.getWidth(), follower.appliedWidth,
                        describe(visibleRect(follower.target, follower.layer))));
            }
            double error = error(follower);
            if (error > TOLERANCE) {
                result.mismatches++;
                result.maxError = Math.max(result.maxError, error);
            }
        }

        void finish() {
            result.writes = follower.writes;
            result.pulsesAfterStop = pulsesAfterStop;
            result.settled = error(follower) <= TOLERANCE;
        }

        private static double error(Follower follower) {
            Bounds truth = visibleRect(follower.target, follower.layer);
            Bounds applied = follower.applied;
            double sizeError = Math.max(Math.abs(follower.layer.getWidth() - follower.appliedWidth),
                    Math.abs(follower.layer.getHeight() - follower.appliedHeight));
            if (truth == null || applied == null) {
                return truth == applied ? sizeError : Double.POSITIVE_INFINITY;
            }
            double e = Math.max(Math.abs(truth.getMinX() - applied.getMinX()), Math.abs(truth.getMinY() - applied.getMinY()));
            e = Math.max(e, Math.abs(truth.getMaxX() - applied.getMaxX()));
            e = Math.max(e, Math.abs(truth.getMaxY() - applied.getMaxY()));
            return Math.max(e, sizeError);
        }
    }

    // ==================== Geometry ====================

    /**
     * The part of the target that can be seen, in the host's coordinates: its layout bounds
     * cut by the clip of every node from the target up to the scene root. {@code null} when the
     * target is not in the host's scene, it or an ancestor is not visible, or nothing is left.
     */
    static Bounds visibleRect(Node target, Node host) {
        if (target == null || host == null || target.getScene() == null || target.getScene() != host.getScene()) {
            return null;
        }
        Bounds rect = target.getLayoutBounds();
        Node node = target;
        while (true) {
            if (!node.isVisible()) {
                return null;
            }
            Node clip = node.getClip();
            if (clip != null) {
                rect = intersect(rect, clip.getBoundsInParent());
                if (rect == null) {
                    return null;
                }
            }
            Parent parent = node.getParent();
            if (parent == null) {
                break;
            }
            rect = node.localToParent(rect);
            node = parent;
        }
        rect = host.sceneToLocal(node.localToScene(rect));
        if (rect == null || rect.getWidth() <= 0.0 || rect.getHeight() <= 0.0) {
            return null;
        }
        return rect;
    }

    private static Bounds intersect(Bounds a, Bounds b) {
        double minX = Math.max(a.getMinX(), b.getMinX());
        double minY = Math.max(a.getMinY(), b.getMinY());
        double maxX = Math.min(a.getMaxX(), b.getMaxX());
        double maxY = Math.min(a.getMaxY(), b.getMaxY());
        if (maxX <= minX || maxY <= minY) {
            return null;
        }
        return new BoundingBox(minX, minY, maxX - minX, maxY - minY);
    }

    static boolean partlyClipped(Node target, Node host) {
        Bounds visible = visibleRect(target, host);
        if (visible == null || target.getScene() == null) {
            return false;
        }
        Bounds full = host.sceneToLocal(target.localToScene(target.getLayoutBounds()));
        return visible.getHeight() < full.getHeight() - TOLERANCE || visible.getWidth() < full.getWidth() - TOLERANCE;
    }

    private static boolean same(Bounds a, Bounds b) {
        if (a == null || b == null) {
            return a == b;
        }
        return a.getMinX() == b.getMinX() && a.getMinY() == b.getMinY()
                && a.getWidth() == b.getWidth() && a.getHeight() == b.getHeight();
    }

    /**
     * A full-layer mask with one rounded hole: an outer rectangle and an inner rounded
     * rectangle in one even-odd path. Updating moves the existing elements; no node is created.
     */
    static final class HolePath {

        final Path path = new Path();
        private final MoveTo outerStart = new MoveTo();
        private final LineTo outer1 = new LineTo();
        private final LineTo outer2 = new LineTo();
        private final LineTo outer3 = new LineTo();
        private final MoveTo innerStart = new MoveTo();
        private final LineTo top = new LineTo();
        private final ArcTo topRight = arc();
        private final LineTo right = new LineTo();
        private final ArcTo bottomRight = arc();
        private final LineTo bottom = new LineTo();
        private final ArcTo bottomLeft = arc();
        private final LineTo left = new LineTo();
        private final ArcTo topLeft = arc();

        HolePath() {
            path.setFillRule(FillRule.EVEN_ODD);
            path.setFill(Color.rgb(0, 0, 0, 0.32));
            path.setStroke(null);
            path.setManaged(false);
            path.getElements().addAll(outerStart, outer1, outer2, outer3, new ClosePath(),
                    innerStart, top, topRight, right, bottomRight, bottom, bottomLeft, left, topLeft, new ClosePath());
        }

        private static ArcTo arc() {
            ArcTo arc = new ArcTo();
            arc.setSweepFlag(true);
            return arc;
        }

        void update(double width, double height, Bounds rect) {
            outerStart.setX(0.0);
            outerStart.setY(0.0);
            outer1.setX(width);
            outer1.setY(0.0);
            outer2.setX(width);
            outer2.setY(height);
            outer3.setX(0.0);
            outer3.setY(height);
            double x;
            double y;
            double w;
            double h;
            if (rect == null) {
                x = width / 2.0;
                y = height / 2.0;
                w = 0.0;
                h = 0.0;
            } else {
                x = rect.getMinX() - PADDING;
                y = rect.getMinY() - PADDING;
                w = rect.getWidth() + 2.0 * PADDING;
                h = rect.getHeight() + 2.0 * PADDING;
            }
            double r = Math.min(RADIUS, Math.min(w, h) / 2.0);
            innerStart.setX(x + r);
            innerStart.setY(y);
            top.setX(x + w - r);
            top.setY(y);
            corner(topRight, r, x + w, y + r);
            right.setX(x + w);
            right.setY(y + h - r);
            corner(bottomRight, r, x + w - r, y + h);
            bottom.setX(x + r);
            bottom.setY(y + h);
            corner(bottomLeft, r, x, y + h - r);
            left.setX(x);
            left.setY(y + r);
            corner(topLeft, r, x + r, y);
        }

        private static void corner(ArcTo arc, double r, double x, double y) {
            arc.setRadiusX(r);
            arc.setRadiusY(r);
            arc.setX(x);
            arc.setY(y);
        }
    }

    // ==================== Extra sections ====================

    private void idleSection() {
        report.append("## 静止时的 pulse\n\n");
        report.append("目标不动时，每种策略装上后 1 秒内这个场景走了多少个 pulse（没有任何运动，窗口也不动）。\n\n");
        report.append("| 策略 | 1 秒内 pulse |\n|---|---|\n");
        for (Strategy strategy : Strategy.values()) {
            int[] pulses = new int[1];
            CountDownLatch done = new CountDownLatch(1);
            fx(() -> rig.reset());
            waitPulses(6);
            fx(() -> {
                Follower follower = new Follower(rig.layer, rig.rowTarget, strategy);
                follower.install();
                Runnable counter = () -> pulses[0]++;
                after(200, () -> {
                    rig.scene.addPostLayoutPulseListener(counter);
                    after(1000, () -> {
                        rig.scene.removePostLayoutPulseListener(counter);
                        follower.uninstall();
                        done.countDown();
                    });
                });
            });
            await(done);
            report.append("| ").append(strategy.label).append(" | ").append(pulses[0]).append(" |\n");
        }
        report.append('\n');
    }

    private void clipSection() {
        report.append("## 裁剪求交是否算对\n\n");
        report.append("先找到一个目标只露出一部分的位置（逐步改参数并立即布局，直到目标被某个视口裁掉一块），"
                + "再把目标的布局矩形和每个 ScrollPane 视口（`.viewport` 节点）在场景里的矩形直接求交，"
                + "和沿父链按 clip 求交的结果比较。\n\n");
        report.append("| 情况 | 找到的位置 | 视口直接求交 | 沿父链按 clip 求交 | 一致 |\n|---|---|---|---|---|\n");
        clipRow("外层视口下沿裁掉目标的一部分", r -> r.clipTarget, r -> new ScrollPane[]{r.outer}, (r, step) -> {
            r.outer.setVvalue(0.0);
            r.bottomFiller.setPrefHeight(step * 2.0);
            return "底部占位高 " + fmt(step * 2.0);
        });
        clipRow("嵌套：外层视口上沿裁掉内层里的目标", r -> r.innerTarget, r -> new ScrollPane[]{r.outer, r.inner},
                (r, step) -> {
                    r.bottomFiller.setPrefHeight(0.0);
                    r.inner.setVvalue(0.5);
                    r.outer.setVvalue(0.3 + step * 0.001);
                    return "外层 vvalue " + String.format(Locale.ROOT, "%.3f", r.outer.getVvalue());
                });
        report.append('\n');
    }

    @FunctionalInterface
    private interface ClipStep {
        String apply(Rig rig, int step);
    }

    private void clipRow(String name, Function<Rig, Node> target, Function<Rig, ScrollPane[]> scrollPanes,
                         ClipStep stepper) {
        String[] cells = fxGet(() -> {
            rig.reset();
            Node node = target.apply(rig);
            for (int step = 0; step < 600; step++) {
                String where = stepper.apply(rig, step);
                rig.root.applyCss();
                rig.root.layout();
                Bounds expected = node.localToScene(node.getLayoutBounds());
                for (ScrollPane scroll : scrollPanes.apply(rig)) {
                    Node viewport = scroll.lookup(".viewport");
                    Bounds vp = viewport.localToScene(viewport.getLayoutBounds());
                    expected = expected == null ? null : intersect(expected, vp);
                }
                Bounds full = rig.layer.sceneToLocal(node.localToScene(node.getLayoutBounds()));
                Bounds expectedInLayer = expected == null ? null : rig.layer.sceneToLocal(expected);
                if (expectedInLayer == null || expectedInLayer.getHeight() >= full.getHeight() - TOLERANCE) {
                    continue;
                }
                Bounds walked = visibleRect(node, rig.layer);
                boolean equal = walked != null
                        && Math.abs(expectedInLayer.getMinY() - walked.getMinY()) <= TOLERANCE
                        && Math.abs(expectedInLayer.getMaxY() - walked.getMaxY()) <= TOLERANCE
                        && Math.abs(expectedInLayer.getMinX() - walked.getMinX()) <= TOLERANCE
                        && Math.abs(expectedInLayer.getMaxX() - walked.getMaxX()) <= TOLERANCE;
                return new String[]{where, describe(expectedInLayer) + "（目标全高 " + fmt(full.getHeight()) + "）",
                        describe(walked), equal ? "是" : "**否**"};
            }
            return new String[]{"没找到部分被裁的位置", "—", "—", "—"};
        });
        report.append("| ").append(name).append(" | ").append(cells[0]).append(" | ").append(cells[1])
                .append(" | ").append(cells[2]).append(" | ").append(cells[3]).append(" |\n");
    }

    private void costSection() {
        report.append("## 读一次可见矩形的耗时\n\n");
        double[] perCall = fxGet(() -> {
            rig.reset();
            Node[] targets = {rig.rowTarget, rig.innerTarget, rig.layoutTarget};
            long start = System.nanoTime();
            int calls = 0;
            for (int i = 0; i < 20000; i++) {
                visibleRect(targets[i % targets.length], rig.layer);
                calls++;
            }
            long nanos = System.nanoTime() - start;
            int depth = 0;
            for (Node n = rig.innerTarget; n != null; n = n.getParent()) {
                depth++;
            }
            return new double[]{nanos / (double) calls / 1000.0, depth};
        });
        report.append(String.format(Locale.ROOT, "平均每次 %.2f µs（20000 次，三个目标轮流；最深的目标到场景根共 %d 层）。"
                + "每个 pulse 只读一次。\n", perCall[0], (int) perCall[1]));
    }

    private static String describe(Bounds b) {
        if (b == null) {
            return "无（不可见）";
        }
        return "y " + fmt(b.getMinY()) + "–" + fmt(b.getMaxY()) + "，高 " + fmt(b.getHeight());
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    // ==================== Interactive ====================

    private void openInteractive() {
        rig = new Rig();
        rig.stage.setTitle("TourFollowProbe — scroll, resize, watch the hole (post-layout strategy)");
        RXSmoothScrollSupport.install(rig.outer);
        rig.stage.show();
        Follower follower = new Follower(rig.layer, rig.rowTarget, Strategy.POST_LAYOUT);
        follower.install();
        Button next = new Button("Next target");
        Node[] targets = {rig.rowTarget, rig.innerTarget, rig.centeredTarget, rig.layoutTarget};
        int[] index = {0};
        Follower[] current = {follower};
        next.setOnAction(event -> {
            current[0].uninstall();
            index[0] = (index[0] + 1) % targets.length;
            current[0] = new Follower(rig.layer, targets[index[0]], Strategy.POST_LAYOUT);
            current[0].install();
        });
        rig.topBar.getChildren().add(0, next);
        rig.stage.setOnHidden(event -> Platform.exit());
    }

    // ==================== Rig ====================

    private static final class Rig {

        static final double WIDTH = 760.0;
        static final double HEIGHT = 560.0;

        final Stage stage = new Stage();
        final StackPane root = new StackPane();
        final Pane layer = new Pane();
        final Scene scene = new Scene(root, WIDTH, HEIGHT);
        final HBox topBar = new HBox(8.0);
        final Region spacer = new Region();
        final Button layoutTarget = new Button("Layout target");
        final Button animTarget = new Button("Animated");
        final HBox animGroup = new HBox(new Button("Group target"));
        final Button groupTarget = (Button) animGroup.getChildren().get(0);
        final Button sizeTarget = new Button("Size");
        final VBox hideBox = new VBox(new Button("Hide target"));
        final Button hideTarget = (Button) hideBox.getChildren().get(0);
        final VBox removeBox = new VBox(new Button("Remove target"));
        final Button removeTarget = (Button) removeBox.getChildren().get(0);
        final ScrollPane outer = new ScrollPane();
        final ScrollPane inner = new ScrollPane();
        final Button rowTarget = new Button("Row target");
        final Button clipTarget = new Button("Clip target");
        final Button innerTarget = new Button("Inner target");
        final Region bottomFiller = new Region();
        final Button centeredTarget = new Button("Centered target");

        Rig() {
            spacer.setMinWidth(0.0);
            topBar.setPadding(new Insets(8.0));
            topBar.setAlignment(Pos.CENTER_LEFT);
            topBar.getChildren().addAll(spacer, layoutTarget, animTarget, animGroup, sizeTarget, hideBox, removeBox);

            VBox innerRows = new VBox(4.0);
            for (int i = 0; i < 20; i++) {
                innerRows.getChildren().add(i == 10 ? innerTarget : new Label("Inner row " + i));
            }
            inner.setContent(innerRows);
            inner.setPrefViewportHeight(120.0);
            inner.setMaxWidth(300.0);

            VBox rows = new VBox(4.0);
            rows.setPadding(new Insets(8.0));
            for (int i = 0; i < 60; i++) {
                Node row;
                if (i == 12) {
                    row = clipTarget;
                } else if (i == 25) {
                    row = rowTarget;
                } else if (i == 35) {
                    row = inner;
                } else {
                    row = new Label("Row " + i);
                }
                rows.getChildren().add(row);
            }
            outer.setContent(rows);
            outer.setFitToWidth(true);

            HBox bottomBar = new HBox(centeredTarget);
            bottomBar.setAlignment(Pos.CENTER);
            bottomBar.setPadding(new Insets(8.0));
            VBox bottom = new VBox(bottomFiller, bottomBar);
            bottomFiller.setMinHeight(0.0);

            BorderPane content = new BorderPane(outer);
            content.setTop(topBar);
            content.setBottom(bottom);

            layer.setPickOnBounds(false);
            layer.setMouseTransparent(true);
            root.getChildren().addAll(content, layer);
            stage.setScene(scene);
            stage.setX(80.0);
            stage.setY(80.0);
        }

        void reset() {
            stage.setWidth(WIDTH);
            spacer.setPrefWidth(0.0);
            animTarget.setTranslateX(0.0);
            animGroup.setTranslateX(0.0);
            sizeTarget.setPrefWidth(80.0);
            hideBox.setVisible(true);
            if (!topBar.getChildren().contains(removeBox)) {
                topBar.getChildren().add(removeBox);
            }
            bottomFiller.setPrefHeight(0.0);
            outer.setVvalue(0.0);
            inner.setVvalue(0.0);
        }
    }

    // ==================== FX thread helpers ====================

    private void fx(Runnable action) {
        fxGet(() -> {
            action.run();
            return null;
        });
    }

    private <T> T fxGet(Supplier<T> action) {
        Object[] box = new Object[1];
        RuntimeException[] failure = new RuntimeException[1];
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                box[0] = action.get();
            } catch (RuntimeException ex) {
                failure[0] = ex;
            } finally {
                latch.countDown();
            }
        });
        await(latch);
        if (failure[0] != null) {
            throw failure[0];
        }
        @SuppressWarnings("unchecked")
        T value = (T) box[0];
        return value;
    }

    private void waitPulses(int count) {
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> frames(count, i -> {
        }, latch::countDown));
        await(latch);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(FX_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for the FX thread");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(ex);
        }
    }
}
