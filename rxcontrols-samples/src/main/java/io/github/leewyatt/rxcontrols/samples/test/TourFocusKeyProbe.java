package io.github.leewyatt.rxcontrols.samples.test;

import io.github.leewyatt.rxcontrols.RXDialog;
import io.github.leewyatt.rxcontrols.RXOverlayPane;

import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.event.EventTarget;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ComboBoxBase;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollBar;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.TreeView;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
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
import javafx.stage.Stage;
import javafx.util.converter.DefaultStringConverter;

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
import java.util.function.Supplier;

/**
 * Automated probe of focus and key handling for the planned guided-tour component: a tour
 * layer above the dialogs of an {@link RXOverlayPane}, with a spotlight mask, a shield over
 * the hole and a card with Previous / Next / Close buttons.
 *
 * <p>Each scenario compares how the tour handles keys: not at all, with an event filter on the
 * scene, or with an event handler on the scene. The candidate rules are the same for both:
 * Escape ends the tour, Tab cycles through the card (and the target on an interactive step),
 * Left / Right turn the step while the focus is in the card on a node that does not use
 * arrows itself, and Enter in the card fires the focused button.
 *
 * <p>Keys are fired at the focus owner of the window's scene, where the toolkit hands over
 * system input, so the scene's accelerators and the owner window's forwarding to open popups
 * run as for real input. Not covered: which window the operating system gives the keys to,
 * input methods.
 *
 * <p>Arguments: {@code -o <file>} also writes the report to that file (UTF-8).
 */
public final class TourFocusKeyProbe {

    // ==================== Modes ====================

    private enum Mode {
        NONE("A 不处理按键"),
        FILTER("B 场景 filter"),
        HANDLER("C 场景 handler"),
        FILTER_PLUS("D 场景 filter + 场景 handler 吞掉剩下的 Enter");

        private final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    private static final boolean MAC = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    private static final long FX_TIMEOUT_SECONDS = 20;

    // ==================== State ====================

    private final StringBuilder report = new StringBuilder();
    private final List<String> errors = new ArrayList<>();
    private Rig rig;

    public static void main(String[] args) throws Exception {
        List<String> argList = Arrays.asList(args);
        int out = argList.indexOf("-o");
        String outFile = out >= 0 && out + 1 < args.length ? args[out + 1] : null;

        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        Platform.setImplicitExit(false);

        TourFocusKeyProbe probe = new TourFocusKeyProbe();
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

    private void runAll() {
        fx(() -> {
            Thread.currentThread().setUncaughtExceptionHandler((thread, ex) -> errors.add(ex.toString()));
            rig = new Rig();
            rig.stage.show();
        });
        waitPulses(10);
        header();
        k1();
        k2();
        k3();
        k4();
        k5();
        k6();
        k7();
        k8();
        if (!errors.isEmpty()) {
            report.append("\n## 异常\n\n");
            for (String error : errors) {
                report.append("- ").append(error).append('\n');
            }
        }
        fx(() -> rig.stage.hide());
    }

    private void header() {
        report.append("# V3 焦点与按键探针结果\n\n");
        para("环境：JavaFX " + System.getProperty("javafx.runtime.version") + "，Java "
                + System.getProperty("java.version") + "，" + System.getProperty("os.name") + " "
                + System.getProperty("os.version") + "。");
        para("装置：场景根是一个 StackPane，里面是 `RXOverlayPane`（应用内容和 `RXDialog` 都在它里面）"
                + "和叠在它上面的原型引导层（遮罩、洞上的挡板、卡片），即引导层在对话框之上。"
                + "卡片按钮：Previous（`prev`）、Next（`next`）、Close（`close`）。"
                + "应用工具栏里有文本框 `appField` 和默认按钮 `save`（`setDefaultButton(true)`），场景注册了快捷键 "
                + (MAC ? "Cmd+S" : "Ctrl+S") + "。");
        para("候选规则（B、C 相同，只是挂的位置不同）：Escape 结束引导；Tab 在卡片里循环，交互式步骤把目标也算进去；"
                + "焦点在卡片里、且所在节点自己不用方向键时，左右键翻页；焦点在卡片里时 Enter 触发获得焦点的按钮。其余按键不碰。");
        para("每格的写法：按键后变了什么（焦点 x→y、第几步、引导结束和原因、对话框 / 下拉的开关、计数器、文本、滑块）。"
                + "「无变化」表示这一下什么都没发生。");
        boolean focused = fxGet(() -> rig.stage.isFocused());
        para("测试窗口是否拿到系统焦点：" + (focused ? "是。" : "否（从终端启动的程序在 macOS 上抢不到前台）；"
                + "按键路由不读这个值，不受影响。"));
    }

    // ==================== K1 ====================

    private void k1() {
        progress("K1");
        h2("K1 目标在对话框里：引导的按键处理和对话框谁先");
        para("对话框（`RXDialog`，模态）已打开，焦点在对话框里的 `nameField`；引导是交互式步骤，目标是 `nameField`。");
        table("按键", "A 不处理按键", "B 场景 filter", "C 场景 handler", "D filter + 吞掉剩下的 Enter");
        for (Key key : new Key[]{Key.TAB, Key.ESCAPE, Key.RIGHT, Key.ENTER}) {
            List<String> cells = new ArrayList<>();
            for (Mode mode : Mode.values()) {
                cells.add(step(() -> {
                    rig.openDialog();
                }, mode, true, r -> new Node[]{r.nameField, r.dialogOk}, 0, r -> r.nameField.requestFocus(), key));
            }
            row(key.label, cells);
        }
        endTable();
    }

    // ==================== K2 ====================

    private void k2() {
        progress("K2");
        h2("K2 Tab 循环");
        para("从 `next` 出发连按 6 次 Tab、再从 `next` 出发连按 6 次 Shift+Tab，记录焦点依次落在哪。"
                + "非交互步骤的目标是 `create`；交互式步骤的目标是 `targetBox`（里面有 `targetField` 和 `create`）。");
        table("情况", "Tab ×6", "Shift+Tab ×6");
        for (Mode mode : new Mode[]{Mode.NONE, Mode.FILTER}) {
            for (boolean interactive : new boolean[]{false, true}) {
                String tab = sequence(mode, interactive, Key.TAB);
                String back = sequence(mode, interactive, Key.SHIFT_TAB);
                row(mode.label + "，" + (interactive ? "交互式" : "非交互"), Arrays.asList(tab, back));
            }
        }
        endTable();
    }

    private String sequence(Mode mode, boolean interactive, Key key) {
        StringBuilder out = new StringBuilder("next");
        fx(() -> {
            rig.reset();
            rig.startTour(mode, interactive, interactive ? new Node[]{rig.targetBox, rig.slider}
                    : new Node[]{rig.createButton, rig.slider}, 0);
        });
        waitPulses(3);
        for (int i = 0; i < 6; i++) {
            fx(() -> rig.press(key));
            waitPulses(2);
            out.append(" → ").append(fxGet(() -> name(rig.scene.getFocusOwner())));
        }
        fx(() -> rig.reset());
        return out.toString();
    }

    // ==================== K3 ====================

    private void k3() {
        progress("K3");
        h2("K3 Escape");
        table("焦点在哪", "A 不处理按键", "B 场景 filter", "C 场景 handler");
        escapeRow("卡片的 `next`", r -> new Node[]{r.createButton, r.slider}, false, r -> r.tour.next.requestFocus(), null);
        escapeRow("交互目标 `targetField`（带 TextFormatter，已输入未提交）", r -> new Node[]{r.targetField, r.slider},
                true, r -> r.targetField.requestFocus(), r -> {
                    r.targetField.requestFocus();
                    r.targetField.end();
                    r.press(Key.LETTER_X);
                });
        escapeRow("交互目标 `targetField`（带 TextFormatter，未改动）", r -> new Node[]{r.targetField, r.slider},
                true, r -> r.targetField.requestFocus(), null);
        escapeRow("交互目标 `combo`，下拉已打开", r -> new Node[]{r.combo, r.slider}, true, r -> {
            r.combo.requestFocus();
            r.combo.show();
        }, null);
        endTable();
    }

    private void escapeRow(String name, Function<Rig, Node[]> targets, boolean interactive,
                           Consumer<Rig> focus, Consumer<Rig> beforeKey) {
        List<String> cells = new ArrayList<>();
        for (Mode mode : new Mode[]{Mode.NONE, Mode.FILTER, Mode.HANDLER}) {
            cells.add(step(null, mode, interactive, targets, 0, r -> {
                focus.accept(r);
                if (beforeKey != null) {
                    beforeKey.accept(r);
                }
            }, Key.ESCAPE));
        }
        row(name, cells);
    }

    // ==================== K4 ====================

    private void k4() {
        progress("K4");
        h2("K4 左右方向键");
        table("焦点在哪", "按键", "A 不处理按键", "B 场景 filter");
        arrowRow("卡片的 `next`（第 1 步）", false, r -> r.tour.next.requestFocus(), Key.RIGHT);
        arrowRow("卡片的 `next`（第 2 步）", false, r -> {
            r.tour.show(1);
            r.tour.next.requestFocus();
        }, Key.LEFT);
        arrowRow("交互目标 `targetField`，光标在开头", true, r -> {
            r.targetField.requestFocus();
            r.targetField.positionCaret(0);
        }, Key.RIGHT);
        arrowRow("交互目标 `slider`", true, r -> r.slider.requestFocus(), Key.RIGHT);
        endTable();
    }

    private void arrowRow(String name, boolean interactive, Consumer<Rig> focus, Key key) {
        List<String> cells = new ArrayList<>();
        cells.add(key.label);
        for (Mode mode : new Mode[]{Mode.NONE, Mode.FILTER}) {
            cells.add(step(null, mode, interactive,
                    r -> interactive ? new Node[]{r.targetBox, r.slider, r.list} : new Node[]{r.createButton, r.slider, r.list},
                    0, focus, key));
        }
        row(name, cells);
    }

    // ==================== K5 / K6 ====================

    private void k5() {
        progress("K5");
        h2("K5 Enter / 空格，应用有默认按钮");
        para("应用的 `save` 是默认按钮（在遮罩下面）；`targetField` 有自己的 `onAction`（计入「targetField 的 onAction」）。");
        table("焦点 / 按键", "A 不处理按键", "B 场景 filter", "D filter + 吞掉剩下的 Enter");
        Mode[] modes = {Mode.NONE, Mode.FILTER, Mode.FILTER_PLUS};
        for (Key key : new Key[]{Key.ENTER, Key.SPACE}) {
            List<String> cells = new ArrayList<>();
            for (Mode mode : modes) {
                cells.add(step(null, mode, false, r -> new Node[]{r.createButton, r.slider, r.list}, 0,
                        r -> r.tour.next.requestFocus(), key));
            }
            row("卡片的 `next` / " + key.label, cells);
        }
        List<String> cells = new ArrayList<>();
        for (Mode mode : modes) {
            cells.add(step(null, mode, true, r -> new Node[]{r.targetField, r.slider}, 0,
                    r -> r.targetField.requestFocus(), Key.ENTER));
        }
        row("交互目标 `targetField` / Enter", cells);
        endTable();
    }

    private void k6() {
        progress("K6");
        h2("K6 应用的快捷键");
        para("焦点在卡片的 `next` 上，按场景注册的 " + (MAC ? "Cmd+S" : "Ctrl+S") + "。");
        table("按键", "A 不处理按键", "B 场景 filter");
        List<String> cells = new ArrayList<>();
        for (Mode mode : new Mode[]{Mode.NONE, Mode.FILTER}) {
            cells.add(step(null, mode, false, r -> new Node[]{r.createButton, r.slider}, 0,
                    r -> r.tour.next.requestFocus(), Key.SHORTCUT_S));
        }
        row(Key.SHORTCUT_S.label, cells);
        endTable();
    }

    // ==================== K7 ====================

    private void k7() {
        progress("K7");
        h2("K7 开始时焦点去哪，结束后焦点回哪（B 场景 filter）");
        para("规则：开始时焦点移到 `next`；结束时只有焦点还在卡片里（或没有焦点节点）才还给开始前的节点。");
        table("情况", "开始后焦点", "结束方式", "结束后焦点");
        String[] a = fxGet(() -> {
            rig.reset();
            rig.appField.requestFocus();
            rig.startTour(Mode.FILTER, false, new Node[]{rig.createButton, rig.slider}, 0);
            return new String[]{name(rig.scene.getFocusOwner())};
        });
        waitPulses(2);
        fx(() -> rig.press(Key.ESCAPE));
        waitPulses(3);
        String afterA = fxGet(() -> name(rig.scene.getFocusOwner()));
        row("开始前焦点在 `appField`，用 Escape 结束", Arrays.asList(a[0], "Escape", afterA));

        String[] b = fxGet(() -> {
            rig.reset();
            rig.appField.requestFocus();
            rig.startTour(Mode.FILTER, true, new Node[]{rig.targetBox, rig.slider}, 0);
            String start = name(rig.scene.getFocusOwner());
            rig.click(rig.targetField);
            return new String[]{start, name(rig.scene.getFocusOwner())};
        });
        waitPulses(2);
        fx(() -> rig.tour.end("PROGRAMMATIC"));
        waitPulses(3);
        String afterB = fxGet(() -> name(rig.scene.getFocusOwner()));
        row("开始前焦点在 `appField`；交互步骤里用户点了 `targetField`（焦点到 " + b[1] + "），程序结束",
                Arrays.asList(b[0], "end()", afterB));
        endTable();
        fx(() -> rig.reset());
    }

    // ==================== K8 ====================

    private void k8() {
        progress("K8");
        h2("K8 交互式步骤：目标的动作打开对话框，下一步指向对话框里的节点");
        para("第 1 步目标是 `create`（`advanceOn = ActionEvent.ACTION`，引导用 `addEventHandler` 挂处理器）；"
                + "应用在 `create.setOnAction` 里打开对话框；第 2 步目标是对话框里的 `nameField`。"
                + "用鼠标按下 + 松开点 `create`。对比两种翻页时机：处理器里立刻翻页，和 `Platform.runLater` 翻页。"
                + "「翻页那一刻」记录的是进入第 2 步时对话框和 `nameField` 的状态；"
                + "「400 ms 后」是对话框打开动画（默认 250 ms）结束之后。");
        table("翻页时机", "翻页那一刻：对话框 / nameField 在场景里 / 可见矩形", "400 ms 后：洞是否对准 nameField",
                "400 ms 后焦点");
        for (boolean deferred : new boolean[]{false, true}) {
            String[] atAdvance = new String[1];
            fx(() -> {
                rig.reset();
                rig.startTour(Mode.FILTER, true, new Node[]{rig.createButton, rig.nameField}, 0);
                rig.tour.advanceOn(rig.createButton, ActionEvent.ACTION, deferred, () -> atAdvance[0] =
                        (rig.dialog.isShowing() ? "开" : "关") + " / "
                                + (rig.nameField.getScene() != null ? "是" : "否") + " / "
                                + rect(TourFollowProbe.visibleRect(rig.nameField, rig.layer)));
                rig.click(rig.createButton);
            });
            sleep(400);
            waitPulses(2);
            String[] later = fxGet(() -> {
                Bounds truth = TourFollowProbe.visibleRect(rig.nameField, rig.layer);
                Bounds hole = rig.tour.applied;
                boolean aligned = truth != null && hole != null
                        && Math.abs(truth.getMinX() - hole.getMinX()) < 0.5
                        && Math.abs(truth.getMinY() - hole.getMinY()) < 0.5
                        && Math.abs(truth.getWidth() - hole.getWidth()) < 0.5
                        && Math.abs(truth.getHeight() - hole.getHeight()) < 0.5;
                return new String[]{(aligned ? "是" : "否") + "（第 " + (rig.tour.index + 1) + " 步）",
                        name(rig.scene.getFocusOwner())};
            });
            row(deferred ? "runLater" : "立刻", Arrays.asList(atAdvance[0], later[0], later[1]));
        }
        endTable();
        fx(() -> rig.reset());
        waitPulses(3);
    }

    // ==================== One keyed step ====================

    /**
     * Resets the rig, runs the setup, starts a tour, moves the focus, presses the key and
     * describes what changed.
     */
    private String step(Runnable setup, Mode mode, boolean interactive, Function<Rig, Node[]> targets,
                        int stepIndex, Consumer<Rig> focus, Key key) {
        fx(() -> {
            rig.reset();
            if (setup != null) {
                setup.run();
            }
        });
        sleep(setup != null ? 400 : 0);
        waitPulses(2);
        fx(() -> {
            rig.startTour(mode, interactive, targets.apply(rig), stepIndex);
            focus.accept(rig);
        });
        waitPulses(3);
        Snapshot before = fxGet(() -> rig.snapshot());
        fx(() -> rig.press(key));
        // A dialog's close animation (250 ms by default) has to finish before its focus return.
        sleep(setup != null ? 400 : 200);
        waitPulses(3);
        Snapshot after = fxGet(() -> rig.snapshot());
        fx(() -> rig.reset());
        sleep(setup != null ? 400 : 0);
        waitPulses(2);
        return before.diff(after);
    }

    // ==================== Keys ====================

    private enum Key {
        TAB("Tab", KeyCode.TAB, false, false, ""),
        SHIFT_TAB("Shift+Tab", KeyCode.TAB, true, false, ""),
        ESCAPE("Escape", KeyCode.ESCAPE, false, false, ""),
        RIGHT("→", KeyCode.RIGHT, false, false, ""),
        LEFT("←", KeyCode.LEFT, false, false, ""),
        ENTER("Enter", KeyCode.ENTER, false, false, "\r"),
        SPACE("空格", KeyCode.SPACE, false, false, " "),
        LETTER_X("x", KeyCode.X, false, false, "x"),
        SHORTCUT_S(MAC ? "Cmd+S" : "Ctrl+S", KeyCode.S, false, true, "");

        final String label;
        final KeyCode code;
        final boolean shift;
        final boolean shortcut;
        final String typed;

        Key(String label, KeyCode code, boolean shift, boolean shortcut, String typed) {
            this.label = label;
            this.code = code;
            this.shift = shift;
            this.shortcut = shortcut;
            this.typed = typed;
        }
    }

    // ==================== Snapshot ====================

    private static final class Snapshot {
        String focus;
        String tour;
        boolean dialog;
        boolean comboOpen;
        int save;
        int accelerator;
        int nextFired;
        int prevFired;
        int closeFired;
        int fieldActions;
        String text;
        int caret;
        double slider;

        String diff(Snapshot after) {
            List<String> changes = new ArrayList<>();
            if (!focus.equals(after.focus)) {
                changes.add("焦点 " + focus + "→" + after.focus);
            }
            if (!tour.equals(after.tour)) {
                changes.add("引导 " + tour + "→" + after.tour);
            }
            if (dialog != after.dialog) {
                changes.add(after.dialog ? "对话框打开" : "**对话框关闭**");
            }
            if (comboOpen != after.comboOpen) {
                changes.add(after.comboOpen ? "下拉打开" : "下拉关闭");
            }
            if (save != after.save) {
                changes.add("**默认按钮 save 触发**");
            }
            if (accelerator != after.accelerator) {
                changes.add("快捷键触发");
            }
            if (nextFired != after.nextFired) {
                changes.add("next 触发");
            }
            if (prevFired != after.prevFired) {
                changes.add("prev 触发");
            }
            if (closeFired != after.closeFired) {
                changes.add("close 触发");
            }
            if (fieldActions != after.fieldActions) {
                changes.add("targetField 的 onAction");
            }
            if (!text.equals(after.text)) {
                changes.add("文本 \"" + text + "\"→\"" + after.text + "\"");
            }
            if (caret != after.caret && text.equals(after.text)) {
                changes.add("光标 " + caret + "→" + after.caret);
            }
            if (slider != after.slider) {
                changes.add("滑块 " + fmt(slider) + "→" + fmt(after.slider));
            }
            return changes.isEmpty() ? "无变化" : String.join("；", changes);
        }
    }

    // ==================== Rig ====================

    private final class Rig {

        final Stage stage = new Stage();
        final StackPane root = new StackPane();
        final Pane layer = new Pane();
        final BorderPane content = new BorderPane();
        final RXOverlayPane overlay = new RXOverlayPane(content);
        final Scene scene = new Scene(root, 760.0, 520.0);

        final TextField appField = named(new TextField(), "appField");
        final Button saveButton = named(new Button("Save"), "save");
        final TextField targetField = named(new TextField(), "targetField");
        final TextFormatter<String> formatter = new TextFormatter<>(new DefaultStringConverter(), "abc");
        final Button createButton = named(new Button("Create"), "create");
        final HBox targetBox = named(new HBox(8.0, targetField, createButton), "targetBox");
        final Slider slider = named(new Slider(0, 100, 50), "slider");
        final ListView<String> list = named(new ListView<>(), "list");
        final ComboBox<String> combo = named(new ComboBox<>(), "combo");

        final TextField nameField = named(new TextField(), "nameField");
        final Button dialogOk = named(new Button("OK"), "dialogOk");
        final RXDialog<Void> dialog = new RXDialog<>();

        int saveFired;
        int acceleratorFired;
        int fieldActions;
        Tour tour;

        Rig() {
            saveButton.setDefaultButton(true);
            saveButton.setOnAction(event -> saveFired++);
            HBox toolbar = new HBox(8.0, appField, saveButton);
            toolbar.setPadding(new Insets(8.0));
            targetField.setTextFormatter(formatter);
            targetField.setOnAction(event -> fieldActions++);
            list.getItems().addAll("One", "Two", "Three", "Four", "Five");
            list.setPrefHeight(120.0);
            combo.getItems().addAll("Red", "Green", "Blue");
            combo.getSelectionModel().select(0);
            createButton.setOnAction(event -> openDialog());
            VBox center = new VBox(16.0, targetBox, slider, list, combo);
            center.setPadding(new Insets(16.0));
            center.setAlignment(Pos.TOP_LEFT);
            content.setTop(toolbar);
            content.setCenter(center);

            VBox dialogContent = new VBox(8.0, new Label("Name"), nameField, dialogOk);
            dialogContent.setPadding(new Insets(16.0));
            dialog.setContent(dialogContent);

            layer.setPickOnBounds(false);
            root.getChildren().addAll(overlay, layer);
            scene.getAccelerators().put(new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN),
                    () -> acceleratorFired++);
            stage.setScene(scene);
            stage.setX(100.0);
            stage.setY(100.0);
        }

        void openDialog() {
            if (!dialog.isShowing()) {
                dialog.show(createButton);
            }
        }

        void reset() {
            if (tour != null) {
                tour.end("RESET");
                tour = null;
            }
            if (dialog.isShowing()) {
                dialog.close();
            }
            combo.hide();
            formatter.setValue("abc");
            targetField.setText("abc");
            nameField.setText("");
            slider.setValue(50.0);
            list.getSelectionModel().select(0);
            saveFired = 0;
            acceleratorFired = 0;
            fieldActions = 0;
            appField.requestFocus();
        }

        void startTour(Mode mode, boolean interactive, Node[] targets, int index) {
            tour = new Tour(this, mode, interactive, targets);
            tour.start(index);
        }

        Snapshot snapshot() {
            Snapshot s = new Snapshot();
            s.focus = name(scene.getFocusOwner());
            s.tour = tour == null ? "未开始" : tour.ended != null ? "结束（" + tour.ended + "）" : "第 " + (tour.index + 1) + " 步";
            s.dialog = dialog.isShowing();
            s.comboOpen = combo.isShowing();
            s.save = saveFired;
            s.accelerator = acceleratorFired;
            s.nextFired = tour == null ? 0 : tour.nextFired;
            s.prevFired = tour == null ? 0 : tour.prevFired;
            s.closeFired = tour == null ? 0 : tour.closeFired;
            s.fieldActions = fieldActions;
            s.text = targetField.getText();
            s.caret = targetField.getCaretPosition();
            s.slider = slider.getValue();
            return s;
        }

        /**
         * Fires a key where the toolkit delivers system input: at the scene's focus owner, or
         * at the scene when there is none.
         */
        void press(Key key) {
            deliver(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, "", key.code, key);
            if (!key.typed.isEmpty()) {
                deliver(KeyEvent.KEY_TYPED, key.typed, "", KeyCode.UNDEFINED, key);
            }
            deliver(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, "", key.code, key);
        }

        private void deliver(EventType<KeyEvent> type, String character, String text, KeyCode code, Key key) {
            Node owner = scene.getFocusOwner();
            EventTarget target = owner != null && owner.getScene() == scene ? owner : scene;
            boolean control = key.shortcut && !MAC;
            boolean meta = key.shortcut && MAC;
            Event.fireEvent(target, new KeyEvent(type, character, text, code, key.shift, control, false, meta));
        }

        void click(Node node) {
            Bounds local = node.getBoundsInLocal();
            Point2D sceneXY = node.localToScene(local.getCenterX(), local.getCenterY());
            Point2D screen = node.localToScreen(local.getCenterX(), local.getCenterY());
            mouse(node, MouseEvent.MOUSE_PRESSED, sceneXY, screen, true);
            mouse(node, MouseEvent.MOUSE_RELEASED, sceneXY, screen, false);
            mouse(node, MouseEvent.MOUSE_CLICKED, sceneXY, screen, false);
        }

        private void mouse(Node node, EventType<MouseEvent> type, Point2D sceneXY, Point2D screen, boolean down) {
            Event.fireEvent(node, new MouseEvent(type, sceneXY.getX(), sceneXY.getY(), screen.getX(), screen.getY(),
                    MouseButton.PRIMARY, 1, false, false, false, false, down, false, false,
                    false, false, true, null));
        }
    }

    // ==================== Tour prototype ====================

    /**
     * The tour under test: mask, shield and card in the tour layer, following the current
     * target after every layout pass, with keys handled as the mode says.
     */
    private static final class Tour {

        final Rig rig;
        final Mode mode;
        final boolean interactive;
        final Node[] targets;
        final TourFollowProbe.HolePath hole = new TourFollowProbe.HolePath();
        final Region shield = new Region();
        final Label title = new Label();
        final Button prev = named(new Button("Previous"), "prev");
        final Button next = named(new Button("Next"), "next");
        final Button close = named(new Button("Close"), "close");
        final VBox card = new VBox(8.0, title, new HBox(8.0, prev, next, close));
        int index;
        String ended;
        Bounds applied;
        int nextFired;
        int prevFired;
        int closeFired;
        Node previousFocus;

        private final Runnable follow = this::refresh;
        private final EventHandler<KeyEvent> keys = this::onKey;
        // Scene handlers run before the scene's accelerators, so an Enter nothing used stops
        // here instead of firing a default button under the mask.
        private final EventHandler<KeyEvent> leftoverEnter = event -> {
            if (event.getCode() == KeyCode.ENTER) {
                event.consume();
            }
        };

        Tour(Rig rig, Mode mode, boolean interactive, Node[] targets) {
            this.rig = rig;
            this.mode = mode;
            this.interactive = interactive;
            this.targets = targets;
            shield.setManaged(false);
            shield.setBackground(new Background(new BackgroundFill(Color.TRANSPARENT, CornerRadii.EMPTY, Insets.EMPTY)));
            shield.setMouseTransparent(interactive);
            card.setManaged(false);
            card.setPadding(new Insets(12.0));
            card.setBackground(new Background(new BackgroundFill(Color.WHITE, new CornerRadii(4.0), Insets.EMPTY)));
            prev.setOnAction(event -> {
                prevFired++;
                show(index - 1);
            });
            next.setOnAction(event -> {
                nextFired++;
                advance();
            });
            close.setOnAction(event -> {
                closeFired++;
                end("CLOSE_BUTTON");
            });
        }

        void start(int startIndex) {
            previousFocus = rig.scene.getFocusOwner();
            rig.layer.getChildren().addAll(hole.path, shield, card);
            rig.scene.addPostLayoutPulseListener(follow);
            if (mode == Mode.FILTER || mode == Mode.FILTER_PLUS) {
                rig.scene.addEventFilter(KeyEvent.KEY_PRESSED, keys);
                if (mode == Mode.FILTER_PLUS) {
                    rig.scene.addEventHandler(KeyEvent.KEY_PRESSED, leftoverEnter);
                }
            } else if (mode == Mode.HANDLER) {
                rig.scene.addEventHandler(KeyEvent.KEY_PRESSED, keys);
            }
            show(startIndex);
        }

        void show(int i) {
            if (i < 0 || i >= targets.length || ended != null) {
                return;
            }
            index = i;
            title.setText("Step " + (i + 1) + " of " + targets.length);
            prev.setVisible(i > 0);
            next.setText(i == targets.length - 1 ? "Finish" : "Next");
            card.applyCss();
            card.autosize();
            refresh();
            next.requestFocus();
        }

        void advance() {
            if (index == targets.length - 1) {
                end("FINISHED");
            } else {
                show(index + 1);
            }
        }

        void end(String reason) {
            if (ended != null) {
                return;
            }
            ended = reason;
            Node owner = rig.scene.getFocusOwner();
            boolean focusInCard = owner == null || isInside(owner, card);
            rig.scene.removePostLayoutPulseListener(follow);
            rig.scene.removeEventFilter(KeyEvent.KEY_PRESSED, keys);
            rig.scene.removeEventHandler(KeyEvent.KEY_PRESSED, keys);
            rig.scene.removeEventHandler(KeyEvent.KEY_PRESSED, leftoverEnter);
            rig.layer.getChildren().removeAll(hole.path, shield, card);
            if (focusInCard && previousFocus != null && previousFocus.getScene() == rig.scene) {
                previousFocus.requestFocus();
            }
        }

        /**
         * Advances when the target fires the event, right away or after the event has been
         * dispatched; {@code atAdvance} runs when the step changes.
         */
        <E extends Event> void advanceOn(Node target, EventType<E> type, boolean deferred, Runnable atAdvance) {
            EventHandler<E> handler = new EventHandler<E>() {
                @Override
                public void handle(E event) {
                    target.removeEventHandler(type, this);
                    if (deferred) {
                        Platform.runLater(() -> {
                            advance();
                            atAdvance.run();
                        });
                    } else {
                        advance();
                        atAdvance.run();
                    }
                }
            };
            target.addEventHandler(type, handler);
        }

        void refresh() {
            if (ended != null) {
                return;
            }
            Pane layer = rig.layer;
            Bounds rect = TourFollowProbe.visibleRect(targets[index], layer);
            applied = rect;
            hole.update(layer.getWidth(), layer.getHeight(), rect);
            if (rect == null) {
                shield.resizeRelocate(0.0, 0.0, 0.0, 0.0);
                card.relocate((layer.getWidth() - card.getWidth()) / 2.0, (layer.getHeight() - card.getHeight()) / 2.0);
            } else {
                shield.resizeRelocate(rect.getMinX(), rect.getMinY(), rect.getWidth(), rect.getHeight());
                double y = rect.getMaxY() + 14.0;
                if (y + card.getHeight() > layer.getHeight()) {
                    y = rect.getMinY() - 14.0 - card.getHeight();
                }
                card.relocate(Math.max(0.0, Math.min(rect.getMinX(), layer.getWidth() - card.getWidth())), y);
            }
        }

        // ---- Candidate key rules

        void onKey(KeyEvent event) {
            Node owner = rig.scene.getFocusOwner();
            boolean inCard = owner != null && isInside(owner, card);
            switch (event.getCode()) {
                case ESCAPE:
                    end("ESCAPE");
                    event.consume();
                    break;
                case TAB:
                    cycle(owner, event.isShiftDown());
                    event.consume();
                    break;
                case LEFT:
                case RIGHT:
                    if (inCard && !usesArrows(owner)) {
                        if (event.getCode() == KeyCode.RIGHT) {
                            advance();
                        } else {
                            show(index - 1);
                        }
                        event.consume();
                    }
                    break;
                case ENTER:
                    if (inCard) {
                        if (owner instanceof ButtonBase) {
                            ((ButtonBase) owner).fire();
                        }
                        event.consume();
                    }
                    break;
                default:
                    break;
            }
        }

        private void cycle(Node owner, boolean backward) {
            List<Node> order = new ArrayList<>();
            collect(card, order);
            if (interactive) {
                collect(targets[index], order);
            }
            if (order.isEmpty()) {
                return;
            }
            int at = order.indexOf(owner);
            int to;
            if (backward) {
                to = at <= 0 ? order.size() - 1 : at - 1;
            } else {
                to = at < 0 || at >= order.size() - 1 ? 0 : at + 1;
            }
            order.get(to).requestFocus();
        }

        private static void collect(Node node, List<Node> out) {
            if (node == null || !node.isVisible() || node.isDisabled()) {
                return;
            }
            if (node.isFocusTraversable()) {
                out.add(node);
                return;
            }
            if (node instanceof Parent) {
                for (Node child : ((Parent) node).getChildrenUnmodifiable()) {
                    collect(child, out);
                }
            }
        }

        private static boolean usesArrows(Node node) {
            return node instanceof TextInputControl || node instanceof Slider || node instanceof ListView
                    || node instanceof TableView || node instanceof TreeView || node instanceof ComboBoxBase
                    || node instanceof Spinner || node instanceof ScrollBar;
        }
    }

    // ==================== Helpers ====================

    private static boolean isInside(Node node, Node container) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n == container) {
                return true;
            }
        }
        return false;
    }

    private static <T extends Node> T named(T node, String id) {
        node.setId(id);
        return node;
    }

    private static String name(Node node) {
        if (node == null) {
            return "（无）";
        }
        for (Node n = node; n != null; n = n.getParent()) {
            if (n.getId() != null) {
                return n == node ? n.getId() : n.getId() + " 内的 " + node.getClass().getSimpleName();
            }
        }
        return node.getClass().getSimpleName();
    }

    private static String rect(Bounds b) {
        if (b == null) {
            return "无";
        }
        return String.format(Locale.ROOT, "%.0f×%.0f @ (%.0f, %.0f)", b.getWidth(), b.getHeight(), b.getMinX(), b.getMinY());
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, "%.1f", v);
    }

    private void progress(String id) {
        System.err.println("Running " + id);
    }

    private void h2(String text) {
        report.append("## ").append(text).append("\n\n");
    }

    private void para(String text) {
        report.append(text).append("\n\n");
    }

    private void table(String... headers) {
        report.append("| ").append(String.join(" | ", headers)).append(" |\n|");
        for (int i = 0; i < headers.length; i++) {
            report.append("---|");
        }
        report.append('\n');
    }

    private void row(String first, List<String> cells) {
        report.append("| ").append(first).append(" | ").append(String.join(" | ", cells)).append(" |\n");
    }

    private void endTable() {
        report.append('\n');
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
                errors.add(ex.toString());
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
        Platform.runLater(() -> new AnimationTimer() {
            private int frames;

            @Override
            public void handle(long now) {
                if (++frames >= count) {
                    stop();
                    latch.countDown();
                }
            }
        }.start());
        await(latch);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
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
