package io.github.leewyatt.rxcontrols.samples.test;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.event.Event;
import javafx.event.EventTarget;
import javafx.event.EventType;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.PopupControl;
import javafx.scene.control.Skin;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.util.converter.DefaultStringConverter;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 运行 PopoverFocusKeyProbe.main，程序参数填 -o popover-windows.md
 * Automated check of focus and key ownership for an anchored popup that takes focus.
 *
 * <p>Runs scripted scenarios against a plain {@link PopupControl} configured the way the
 * library's internal popup support configures it (auto-hide on, Escape not handled by the
 * window, the closing outside press not consumed, shown against the trigger as owner node)
 * with Escape closed by a handler on the popup scene, and prints a Markdown report. Each
 * scenario switches between the candidate rules for where focus goes on open, whether keys
 * the content leaves unconsumed are stopped (and where), and how focus is restored on close.
 *
 * <p>Input is injected where the toolkit hands it over once the operating system has
 * delivered it to the focused window: key events go to the focus owner of that window's
 * scene (or the scene itself), mouse events to the node under the pointer. From there on the
 * owner window forwards keys to the popup and passes unconsumed ones back exactly as it does
 * for real input. Not covered: the operating system choosing which window receives keys,
 * input methods, and pointer capture during drags.
 *
 * <p>Arguments: {@code -v} appends each scenario's event log; {@code -o <file>} also writes
 * the report to that file (UTF-8).
 */
public final class PopoverFocusKeyProbe {

    // ==================== Options ====================

    private enum FocusMode {
        FIRST_TRAVERSABLE("A 第一个可遍历节点"),
        CARD("B 卡片本身"),
        NONE("C 不送焦点");

        private final String label;

        FocusMode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum Scope {
        NONE("不拦"),
        ACTION_KEYS("只拦空格 / 回车 / 方向键 / Tab"),
        ALL("拦所有未消费的按键");

        private final String label;

        Scope(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum At {
        POPUP_HANDLER("弹层 Scene 的 handler"),
        OWNER_FILTER("锚点 Scene 的 filter");

        private final String label;

        At(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum Condition {
        ALWAYS("无条件"),
        POPUP_HAS_FOCUS_OWNER("弹层 Scene 有焦点节点时"),
        FOCUSED_SINCE_OPEN("本次打开后弹层得到过焦点时");

        private final String label;

        Condition(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private enum Reason {
        ESCAPE, OUTSIDE, PROGRAMMATIC, OWNER_DETACHED
    }

    private static final class Options {
        FocusMode focusMode = FocusMode.FIRST_TRAVERSABLE;
        int focusDelayMs;
        boolean appFocusOnShown;
        boolean guard = true;
        Scope scope = Scope.NONE;
        At at = At.OWNER_FILTER;
        Condition condition = Condition.ALWAYS;
        boolean passModifiers = true;
        boolean passAccelerators;
        boolean escapeClosesUnchangedField;
        boolean restore = true;
        boolean restoreOnlyIfHadFocus = true;
        boolean inDialog;
        boolean textOnly;

        String describe() {
            String f1 = "F1 = " + focusMode
                    + (focusMode == FocusMode.NONE ? ""
                    : "，" + (focusDelayMs == FOCUS_NOW ? "打开后立即送（同步）"
                    : focusDelayMs == 0 ? "下一帧送" : focusDelayMs + "ms 后送")
                    + (focusDelayMs == FOCUS_NOW ? "" : "，复核" + (guard ? "开" : "关")))
                    + (appFocusOnShown ? "；应用在打开回调里把焦点放到普通文本框" : "");
            String f2 = scope == Scope.NONE ? "F2 = 不拦"
                    : "F2 = " + scope + "，位置 = " + at + "，条件 = " + condition
                    + (passModifiers ? "，放行修饰键" : passAccelerators ? "，只放行锚点窗口已注册的快捷键" : "，不放行修饰键");
            if (escapeClosesUnchangedField) {
                f2 += "；Escape：焦点在带 TextFormatter 的文本框且没有可还原的内容时直接关闭";
            }
            String f3 = restore
                    ? "F3 = Escape / 程序关闭时归还" + (restoreOnlyIfHadFocus ? "（仅当弹层曾有焦点）" : "（不论弹层是否有过焦点）")
                    : "F3 = 不归还";
            return (inDialog ? "锚点在对话框里" : "锚点在主窗口里")
                    + (textOnly ? "；弹层内容只有文字（没有可获得焦点的节点）" : "")
                    + "；" + f1 + "；" + f2 + "；" + f3;
        }
    }

    private static Options options(Consumer<Options> setup) {
        Options options = new Options();
        setup.accept(options);
        return options;
    }

    // ==================== Keys ====================

    private static final class Key {
        final String label;
        final KeyCode code;
        final boolean shift;
        final boolean shortcut;

        Key(String label, KeyCode code, boolean shift, boolean shortcut) {
            this.label = label;
            this.code = code;
            this.shift = shift;
            this.shortcut = shortcut;
        }
    }

    private static final boolean MAC = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");

    private static final Key SPACE = new Key("空格", KeyCode.SPACE, false, false);
    private static final Key ENTER = new Key("回车", KeyCode.ENTER, false, false);
    private static final Key UP = new Key("上", KeyCode.UP, false, false);
    private static final Key DOWN = new Key("下", KeyCode.DOWN, false, false);
    private static final Key LEFT = new Key("左", KeyCode.LEFT, false, false);
    private static final Key RIGHT = new Key("右", KeyCode.RIGHT, false, false);
    private static final Key TAB = new Key("Tab", KeyCode.TAB, false, false);
    private static final Key SHIFT_TAB = new Key("Shift+Tab", KeyCode.TAB, true, false);
    private static final Key ESCAPE = new Key("Escape", KeyCode.ESCAPE, false, false);
    private static final Key F4 = new Key("F4", KeyCode.F4, false, false);
    private static final Key SHORTCUT_S = new Key("Shortcut+S", KeyCode.S, false, true);
    private static final Key SHORTCUT_A = new Key("Shortcut+A", KeyCode.A, false, true);
    private static final Key SHORTCUT_Z = new Key("Shortcut+Z", KeyCode.Z, false, true);

    private static final int FOCUS_NOW = -1;
    private static final String HEX_DEFAULT = "#3366ff";
    private static final long SETTLE_MS = 40;

    // ==================== Driver state ====================

    private final StringBuilder report = new StringBuilder();
    private final List<Throwable> errors = new CopyOnWriteArrayList<>();
    private final boolean verbose;
    private Rig rig;
    private boolean ownerFocusOnField;
    private String ownerFieldPreset = "";

    private PopoverFocusKeyProbe(boolean verbose) {
        this.verbose = verbose;
    }

    public static void main(String[] args) throws Exception {
        List<String> argList = Arrays.asList(args);
        boolean verbose = argList.contains("-v");
        int out = argList.indexOf("-o");
        Path outFile = out >= 0 && out + 1 < args.length ? Paths.get(args[out + 1]) : null;

        CountDownLatch started = new CountDownLatch(1);
        Platform.startup(started::countDown);
        started.await();
        Platform.setImplicitExit(false);

        PopoverFocusKeyProbe probe = new PopoverFocusKeyProbe(verbose);
        try {
            probe.runAll();
        } finally {
            Platform.exit();
        }
        System.out.println(probe.report);
        if (outFile != null) {
            try {
                Files.write(outFile, probe.report.toString().getBytes(StandardCharsets.UTF_8));
                System.err.println("报告已写入 " + outFile.toAbsolutePath());
            } catch (IOException ex) {
                System.err.println("写报告失败：" + ex);
            }
        }
    }

    private void runAll() {
        fx(() -> Thread.currentThread().setUncaughtExceptionHandler((thread, ex) -> errors.add(ex)));
        header();
        k1();
        k2();
        k3();
        k4();
        k5();
        k6();
        errorSection();
    }

    // ==================== Report header ====================

    private void header() {
        report.append("# Popover 焦点 / 按键自动检查结果\n\n");
        para("环境：JavaFX " + System.getProperty("javafx.runtime.version") + "，Java "
                + System.getProperty("java.version") + "，" + System.getProperty("os.name") + " "
                + System.getProperty("os.version") + "。");
        para("按键和鼠标事件从 JavaFX 接手系统输入的位置注入：按键发给获得焦点的窗口里 Scene 的焦点节点"
                + "（没有焦点节点时发给 Scene），鼠标事件发给指针下的节点。之后主窗口把按键转给弹层、"
                + "弹层没消费的再交回主窗口，与真实输入走同一段 JavaFX 代码。系统把按键交给哪个窗口、"
                + "输入法、拖动时的指针捕获不在覆盖范围内。");
        para("「按键去向」的取值：**弹层内消费**（弹层里有节点处理了，锚点窗口收不到）；"
                + "**漏到锚点窗口**（弹层没处理，按键继续发给锚点所在窗口的焦点节点）；"
                + "**拦（弹层 handler）**、**漏出→拦（锚点 filter）**（被候选的拦截代码拦下）；"
                + "**未到弹层 Scene**（在弹层窗口里更早被消费，例如内层下拉）；**弹层未开**。"
                + "按下和字符是两个事件，各走各的：按下被消费了，字符仍可能漏出，另记为「字符漏到锚点窗口」。");
        begin(new Options());
        boolean focused = fxGet(() -> rig.stage.isFocused());
        end();
        para("测试窗口是否拿到系统焦点：" + (focused ? "是。"
                : "否（例如 macOS 上从终端启动的程序不能自己抢到前台）。所以下文 isFocused 一律为否，"
                + "界面上也不画焦点框；按键路由不读这个值，不受影响。"));
    }

    // ==================== K1 ====================

    private void k1() {
        progress("K1");
        h2("K1 弹层有焦点时，内容没消费的按键去哪（F2）");
        para("每格开始前：弹层已用鼠标打开，锚点窗口的焦点在触发按钮上（鼠标点按钮时它拿到焦点），"
                + "弹层焦点已放到该行的节点上，滑块值、文本框内容已复原。格里冒号后面是这次按键引起的动作和变化。");
        List<Key> keys = Arrays.asList(SPACE, ENTER, UP, DOWN, LEFT, RIGHT);
        for (boolean inDialog : new boolean[]{false, true}) {
            List<Options> variants = Arrays.asList(
                    options(o -> o.inDialog = inDialog),
                    options(o -> {
                        o.inDialog = inDialog;
                        o.scope = Scope.ACTION_KEYS;
                        o.at = At.POPUP_HANDLER;
                    }),
                    options(o -> {
                        o.inDialog = inDialog;
                        o.scope = Scope.ACTION_KEYS;
                        o.at = At.OWNER_FILTER;
                    }));
            for (Options options : variants) {
                begin(options);
                h3((inDialog ? "对话框" : "主窗口") + " · "
                        + (options.scope == Scope.NONE ? "不拦" : "只拦动作键 @ " + options.at));
                para("设置：" + options.describe() + "。");
                String[] open = run(() -> rig.click(rig.trigger), 0);
                para("鼠标打开：" + open[1] + "。打开后 isFocused："
                        + fxGet(() -> "锚点窗口 = " + yesNo(rig.ownerScene.getWindow().isFocused())
                        + "，触发按钮 = " + yesNo(rig.trigger.isFocused())
                        + "，" + describe(rig.popup.getScene().getFocusOwner()) + " = "
                        + yesNo(rig.popup.getScene().getFocusOwner() != null
                        && rig.popup.getScene().getFocusOwner().isFocused())) + "。");
                matrix(popupTargets(), keys);
                end();
            }
        }

        h3("主窗口 · 锚点窗口的焦点在文本框上");
        para("同上，但每格开始前把锚点窗口的焦点放到主窗口文本框上（例如锚点本身是文本框，"
                + "或程序打开弹层时焦点在文本框里）。看弹层没消费的字符会不会打进这个文本框。");
        ownerFocusOnField = true;
        List<Key> charKeys = Arrays.asList(SPACE, ENTER, new Key("a", KeyCode.A, false, false));
        for (Options options : Arrays.asList(new Options(),
                options(o -> o.scope = Scope.ACTION_KEYS),
                options(o -> o.scope = Scope.ALL))) {
            begin(options);
            para("**" + (options.scope == Scope.NONE ? "不拦" : options.scope + " @ 锚点 filter") + "**："
                    + options.describe() + "。");
            matrix(fxGet(() -> Arrays.<Node>asList(rig.slider, rig.panelButton, rig.plainField)), charKeys);
            end();
        }
        ownerFocusOnField = false;
    }

    // ==================== K2 ====================

    private void k2() {
        progress("K2");
        h2("K2 不送焦点时（F1 = C）：弹层 Scene 里到底有没有焦点节点，主窗口还能不能用");
        para("操作：点锚点窗口文本框，Tab 到触发按钮，空格打开；然后 Shift+Tab、打字、按 Escape。"
                + "「先用 A 打开关闭一次」表示同一个弹层之前以 F1 = A 打开过、按 Escape 关掉，再切到 C。");
        for (boolean openedBefore : new boolean[]{false, true}) {
            Options options = options(o -> o.focusMode = FocusMode.NONE);
            begin(options);
            h3("内容里有可获得焦点的节点 · 不拦 · " + (openedBefore ? "先用 A 打开关闭一次" : "首次打开"));
            para("设置：" + options.describe() + "。");
            if (openedBefore) {
                fx(() -> rig.options.focusMode = FocusMode.FIRST_TRAVERSABLE);
                fx(() -> rig.click(rig.trigger));
                settle();
                fx(() -> rig.key(SHIFT_TAB));
                settle();
                fx(() -> rig.key(ESCAPE));
                settle();
                fx(() -> rig.options.focusMode = FocusMode.NONE);
                para("预备：以 A 打开，Shift+Tab 把弹层焦点移到面板按钮，Escape 关闭。");
            }
            k2Steps();
            end();
        }
        List<Options> textOnly = Arrays.asList(
                options(o -> {
                    o.textOnly = true;
                    o.focusMode = FocusMode.NONE;
                }),
                options(o -> {
                    o.textOnly = true;
                    o.focusMode = FocusMode.NONE;
                    o.scope = Scope.ALL;
                    o.condition = Condition.ALWAYS;
                }),
                options(o -> {
                    o.textOnly = true;
                    o.focusMode = FocusMode.NONE;
                    o.scope = Scope.ALL;
                    o.condition = Condition.POPUP_HAS_FOCUS_OWNER;
                }),
                options(o -> {
                    o.textOnly = true;
                    o.focusMode = FocusMode.NONE;
                    o.scope = Scope.ALL;
                    o.condition = Condition.FOCUSED_SINCE_OPEN;
                }));
        for (Options options : textOnly) {
            begin(options);
            h3("内容只有文字 · " + (options.scope == Scope.NONE ? "不拦"
                    : "拦所有 @ 锚点 filter，条件 = " + options.condition));
            para("设置：" + options.describe() + "。");
            k2Steps();
            end();
        }
    }

    private void k2Steps() {
        seqHeader();
        row("点锚点窗口文本框", () -> rig.click(rig.ownerField));
        row("Tab", () -> rig.key(TAB));
        row("空格（打开）", () -> rig.key(SPACE));
        row("Shift+Tab", () -> rig.key(SHIFT_TAB));
        row("打字 abc", () -> rig.type("abc"));
        row("Escape", () -> rig.key(ESCAPE));
    }

    // ==================== K3 ====================

    private void k3() {
        progress("K3");
        h2("K3 Tab / Shift+Tab 是否在弹层内循环（F1）");
        para("鼠标打开，焦点从滑块开始，连续按 7 次。");
        List<Options> variants = Arrays.asList(
                new Options(),
                options(o -> {
                    o.scope = Scope.ACTION_KEYS;
                    o.at = At.POPUP_HANDLER;
                }),
                options(o -> {
                    o.scope = Scope.ACTION_KEYS;
                    o.at = At.OWNER_FILTER;
                }));
        for (Options options : variants) {
            begin(options);
            h3(options.scope == Scope.NONE ? "不拦" : "只拦动作键 @ " + options.at);
            para("设置：" + options.describe() + "。");
            tableHeader("按键", "焦点依次落在", "按键去向", "锚点窗口焦点");
            tabRow(TAB, 7);
            tabRow(SHIFT_TAB, 7);
            end();
        }
    }

    private void tabRow(Key key, int times) {
        ensureReady(fxGet(() -> rig.slider));
        fx(rig::beginStep);
        Node ownerBefore = fxGet(() -> rig.ownerScene.getFocusOwner());
        List<String> sequence = new ArrayList<>();
        sequence.add(describe(fxGet(() -> rig.popup.getScene().getFocusOwner())));
        for (int i = 0; i < times; i++) {
            fx(() -> rig.key(key));
            settle();
            sequence.add(describe(fxGet(() -> rig.popup.getScene().getFocusOwner())));
        }
        Node ownerAfter = fxGet(() -> rig.ownerScene.getFocusOwner());
        tableRow(key.label + " ×" + times, String.join(" → ", sequence), fxGet(rig::route),
                ownerBefore == ownerAfter ? "未动（" + describe(ownerAfter) + "）"
                        : describe(ownerBefore) + " → " + describe(ownerAfter));
    }

    // ==================== K4 ====================

    private void k4() {
        progress("K4");
        h2("K4 修饰键快捷键（F2 附加问题）");
        para("锚点窗口注册了 Shortcut+S 快捷键（macOS 为 Cmd，Windows 为 Ctrl）。Shortcut+A / Z 是文本框自己的"
                + "全选 / 撤销。没有测复制粘贴，免得改动系统剪贴板。");
        List<Key> keys = Arrays.asList(SHORTCUT_S, SHORTCUT_A, SHORTCUT_Z);
        List<Options> variants = Arrays.asList(
                new Options(),
                options(o -> {
                    o.scope = Scope.ALL;
                    o.passModifiers = true;
                }),
                options(o -> {
                    o.scope = Scope.ALL;
                    o.passModifiers = false;
                }),
                options(o -> o.scope = Scope.ACTION_KEYS),
                options(o -> {
                    o.scope = Scope.ALL;
                    o.passModifiers = false;
                    o.passAccelerators = true;
                }));
        for (Options options : variants) {
            begin(options);
            h3(options.scope == Scope.NONE ? "不拦" : options.scope + " @ 锚点 filter" + modifierRule(options));
            para("设置：" + options.describe() + "。");
            run(() -> rig.click(rig.trigger), 0);
            matrix(fxGet(() -> Arrays.<Node>asList(rig.slider, rig.plainField)), keys);
            end();
        }

        h3("锚点窗口的焦点在文本框上（文本框里有 hello）");
        para("看放行的修饰键会不会作用到锚点窗口的文本框，例如全选它的内容。");
        ownerFocusOnField = true;
        ownerFieldPreset = "hello";
        for (Options options : Arrays.asList(
                options(o -> {
                    o.scope = Scope.ALL;
                    o.passModifiers = true;
                }),
                options(o -> {
                    o.scope = Scope.ALL;
                    o.passModifiers = false;
                    o.passAccelerators = true;
                }))) {
            begin(options);
            para("**拦所有 @ 锚点 filter" + modifierRule(options) + "**：" + options.describe() + "。");
            matrix(fxGet(() -> Arrays.<Node>asList(rig.slider)), keys);
            end();
        }
        ownerFocusOnField = false;
        ownerFieldPreset = "";
    }

    private static String modifierRule(Options options) {
        return options.passModifiers ? "，放行修饰键" : options.passAccelerators ? "，只放行已注册的快捷键" : "，不放行修饰键";
    }

    // ==================== K5 ====================

    private void k5() {
        progress("K5");
        h2("K5 关闭后焦点去哪，以及 Escape 先给内容（F3）");

        scenario("键盘打开 → Escape", new Options(), () -> {
            keyboardOpen();
            row("Escape", () -> rig.key(ESCAPE));
        });
        scenario("键盘打开 → 点锚点窗口文本框", new Options(), () -> {
            keyboardOpen();
            row("点锚点窗口文本框", () -> rig.click(rig.ownerField));
        });
        scenario("键盘打开 → 程序关闭", new Options(), () -> {
            keyboardOpen();
            row("程序调用 hide()", () -> rig.hide(Reason.PROGRAMMATIC));
        });
        scenario("鼠标打开 → Escape", new Options(), () -> {
            row("鼠标点触发按钮", () -> rig.click(rig.trigger));
            row("Escape", () -> rig.key(ESCAPE));
        });
        scenario("F1 = C，键盘打开 → Escape（仅当弹层曾有焦点时归还）",
                options(o -> o.focusMode = FocusMode.NONE), () -> {
                    keyboardOpen();
                    row("Escape", () -> rig.key(ESCAPE));
                });
        scenario("F1 = C，键盘打开 → Escape（不论有没有过焦点都归还）",
                options(o -> {
                    o.focusMode = FocusMode.NONE;
                    o.restoreOnlyIfHadFocus = false;
                }), () -> {
                    keyboardOpen();
                    row("Escape", () -> rig.key(ESCAPE));
                });
        scenario("十六进制框（带 TextFormatter）：改过内容后连按 Escape", new Options(), () -> {
            row("鼠标点触发按钮", () -> rig.click(rig.trigger));
            row("焦点移到十六进制框", () -> rig.hexField.requestFocus());
            row("在末尾输入 a", () -> {
                rig.hexField.end();
                rig.type("a");
            });
            row("Escape", () -> rig.key(ESCAPE));
            row("Escape", () -> rig.key(ESCAPE));
            row("Escape", () -> rig.key(ESCAPE));
        });
        scenario("十六进制框（带 TextFormatter）：没改内容直接 Escape", new Options(), () -> {
            row("鼠标点触发按钮", () -> rig.click(rig.trigger));
            row("焦点移到十六进制框", () -> rig.hexField.requestFocus());
            row("Escape", () -> rig.key(ESCAPE));
        });
        scenario("十六进制框（带 TextFormatter）：候选规则「没有可还原的内容时 Escape 直接关闭」",
                options(o -> o.escapeClosesUnchangedField = true), () -> {
                    row("鼠标点触发按钮", () -> rig.click(rig.trigger));
                    row("焦点移到十六进制框", () -> rig.hexField.requestFocus());
                    row("在末尾输入 a", () -> {
                        rig.hexField.end();
                        rig.type("a");
                    });
                    row("Escape", () -> rig.key(ESCAPE));
                    row("Escape", () -> rig.key(ESCAPE));
                });
        scenario("弹层里的下拉框：F4 打开下拉后按 Escape", new Options(), () -> {
            row("鼠标点触发按钮", () -> rig.click(rig.trigger));
            row("焦点移到下拉框", () -> rig.combo.requestFocus());
            row("F4（打开下拉）", () -> rig.key(F4));
            row("Escape", () -> rig.key(ESCAPE));
            row("Escape", () -> rig.key(ESCAPE));
        });
        scenario("弹层里的下拉框：下拉打开时点锚点窗口文本框", new Options(), () -> {
            row("鼠标点触发按钮", () -> rig.click(rig.trigger));
            row("焦点移到下拉框", () -> rig.combo.requestFocus());
            row("F4（打开下拉）", () -> rig.key(F4));
            row("点锚点窗口文本框", () -> rig.click(rig.ownerField));
        });
        scenario("锚点在对话框：键盘打开 → Escape", options(o -> o.inDialog = true), () -> {
            keyboardOpen();
            row("Escape", () -> rig.key(ESCAPE));
            row("再按 Escape（弹层已关）", () -> rig.key(ESCAPE));
        });
    }

    private void keyboardOpen() {
        row("焦点移到触发按钮", () -> rig.trigger.requestFocus());
        row("空格（打开）", () -> rig.key(SPACE));
    }

    private void scenario(String title, Options options, Runnable steps) {
        begin(options);
        h3(title);
        para("设置：" + options.describe() + "。");
        seqHeader();
        steps.run();
        end();
    }

    // ==================== K6 ====================

    private void k6() {
        progress("K6");
        h2("K6 迟到的送焦点（F1 的复核约束）");
        para("送焦点延迟放大到 300ms，用来看清回调晚到时发生什么。复核 = 仍是同一次打开、仍在显示、"
                + "锚点窗口焦点没变、弹层里还没有按键或点击。");
        for (boolean guard : new boolean[]{false, true}) {
            Options delayed = options(o -> {
                o.focusDelayMs = 300;
                o.guard = guard;
            });
            String suffix = guard ? "（复核开）" : "（复核关）";
            scenario("打开后马上点锚点窗口文本框" + suffix, delayed, () -> {
                row("鼠标点触发按钮", () -> rig.click(rig.trigger));
                row("点锚点窗口文本框", () -> rig.click(rig.ownerField));
                row("等 400ms", null, 400);
            });
            scenario("打开后马上连点两次触发按钮（关、开）" + suffix, delayed, () -> {
                row("鼠标点触发按钮（开 #1）", () -> rig.click(rig.trigger));
                row("点触发按钮（关）", () -> rig.click(rig.trigger));
                row("点触发按钮（开 #2）", () -> rig.click(rig.trigger));
                row("等 500ms", null, 500);
            });
            scenario("打开后马上点弹层里的普通文本框" + suffix, delayed, () -> {
                row("鼠标点触发按钮", () -> rig.click(rig.trigger));
                row("点弹层里的普通文本框", () -> rig.click(rig.plainField));
                row("等 400ms", null, 400);
            });
        }
        for (boolean guard : new boolean[]{false, true}) {
            scenario("下一帧送焦点，正常速度连点触发按钮 7 次" + (guard ? "（复核开）" : "（复核关）"),
                    options(o -> o.guard = guard), () -> {
                        fx(rig::beginStep);
                        for (int i = 0; i < 7; i++) {
                            fx(() -> rig.click(rig.trigger));
                        }
                        settle();
                        String[] cells = fxGet(rig::snapshot);
                        tableRow("连点 7 次", cells[0], cells[1], cells[2], cells[3]);
                    });
        }

        h2("K7 送焦点的时机：打开后立即 vs 下一帧（F1）");
        para("打开后立即 = 弹层显示之后、打开回调之前同步送，不经过 runLater，没有迟到的回调。"
                + "「应用在打开回调里设焦点」模拟应用在 onShown 里自己 requestFocus。");
        scenario("打开后立即送：首次打开、换焦点后关掉再打开", options(o -> o.focusDelayMs = FOCUS_NOW), () -> {
            row("鼠标点触发按钮", () -> rig.click(rig.trigger));
            row("Shift+Tab", () -> rig.key(SHIFT_TAB));
            row("Escape", () -> rig.key(ESCAPE));
            row("鼠标点触发按钮", () -> rig.click(rig.trigger));
            row("等 100ms", null, 100);
        });
        scenario("打开后立即送：键盘打开", options(o -> o.focusDelayMs = FOCUS_NOW), () -> {
            keyboardOpen();
            row("等 100ms", null, 100);
            row("Escape", () -> rig.key(ESCAPE));
        });
        for (int delay : new int[]{0, FOCUS_NOW}) {
            scenario("应用在打开回调里设焦点 · " + (delay == FOCUS_NOW ? "打开后立即送" : "下一帧送（复核开）"),
                    options(o -> {
                        o.focusDelayMs = delay;
                        o.appFocusOnShown = true;
                    }), () -> {
                        row("鼠标点触发按钮", () -> rig.click(rig.trigger));
                        row("等 100ms", null, 100);
                    });
        }
    }

    // ==================== Errors ====================

    private void errorSection() {
        h2("异常");
        if (errors.isEmpty()) {
            para("运行期间没有异常。");
            return;
        }
        for (Throwable error : errors) {
            StringWriter trace = new StringWriter();
            error.printStackTrace(new PrintWriter(trace));
            report.append("```\n").append(trace).append("```\n\n");
        }
    }

    // ==================== Scenario helpers ====================

    private void begin(Options options) {
        fx(() -> rig = new Rig(options));
        pause(150);
        settle();
    }

    private void end() {
        if (verbose) {
            report.append("<details><summary>事件日志</summary>\n\n```\n");
            for (String line : fxGet(() -> new ArrayList<>(rig.events))) {
                report.append(line).append('\n');
            }
            report.append("```\n</details>\n\n");
        }
        fx(rig::dispose);
        settle();
    }

    private List<Node> popupTargets() {
        return fxGet(() -> Arrays.<Node>asList(rig.slider, rig.panelButton, rig.plainField, rig.hexField, rig.combo));
    }

    /**
     * Opens the popup if needed (re-showing a closed dialog first), closes an open
     * dropdown, restores the content values, puts the owner window's focus back where
     * the scenario wants it and moves the popup's focus to the target.
     */
    private void ensureReady(Node target) {
        fx(() -> {
            if (rig.dialog != null && !rig.dialog.isShowing()) {
                rig.dialog.setResult(null);
                rig.dialog.show();
            }
        });
        settle();
        fx(() -> {
            if (rig.combo.isShowing()) {
                rig.combo.hide();
            }
            rig.resetValues();
        });
        settle();
        if (!fxGet(rig.popup::isShowing)) {
            fx(() -> rig.click(rig.trigger));
            settle();
        }
        fx(() -> {
            Node ownerFocus = ownerFocusOnField ? rig.ownerField : rig.trigger;
            if (rig.ownerScene.getFocusOwner() != ownerFocus) {
                ownerFocus.requestFocus();
            }
        });
        settle();
        if (target != null) {
            fx(target::requestFocus);
            settle();
        }
    }

    private void matrix(List<Node> targets, List<Key> keys) {
        List<String> header = new ArrayList<>();
        header.add("焦点 \\ 按键");
        for (Key key : keys) {
            header.add(key.label);
        }
        tableHeader(header.toArray(new String[0]));
        for (Node target : targets) {
            List<String> cells = new ArrayList<>();
            cells.add(describe(target));
            for (Key key : keys) {
                ensureReady(target);
                String[] result = run(() -> rig.key(key), 0);
                cells.add("—".equals(result[1]) ? result[0] : result[0] + "：" + result[1]);
            }
            tableRow(cells.toArray(new String[0]));
        }
    }

    private void seqHeader() {
        tableHeader("步骤", "按键去向", "动作与变化", "弹层", "之后焦点（弹层 / 锚点窗口）");
    }

    private void row(String label, Runnable action) {
        row(label, action, 0);
    }

    private void row(String label, Runnable action, long waitMs) {
        String[] cells = run(action, waitMs);
        tableRow(label, cells[0], cells[1], cells[2], cells[3]);
    }

    private String[] run(Runnable action, long waitMs) {
        try {
            fx(rig::beginStep);
            if (action != null) {
                fx(action);
            }
            if (waitMs > 0) {
                pause(waitMs);
            }
            settle();
            return fxGet(rig::snapshot);
        } catch (RuntimeException ex) {
            errors.add(ex);
            return new String[]{"异常", String.valueOf(ex.getCause() != null ? ex.getCause() : ex), "?", "?"};
        }
    }

    // ==================== Threading ====================

    private void fx(Runnable action) {
        fxGet(() -> {
            action.run();
            return null;
        });
    }

    private <T> T fxGet(Supplier<T> action) {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                result.complete(action.get());
            } catch (Throwable ex) {
                result.completeExceptionally(ex);
            }
        });
        try {
            return result.get(15, TimeUnit.SECONDS);
        } catch (ExecutionException ex) {
            throw new IllegalStateException(ex.getCause());
        } catch (InterruptedException | TimeoutException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * Lets queued runLater tasks (the next-frame focus delivery) and a pulse run.
     */
    private void settle() {
        fx(() -> {
        });
        pause(SETTLE_MS);
        fx(() -> {
        });
    }

    private static void pause(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    // ==================== Report formatting ====================

    private void progress(String section) {
        System.err.println("正在运行 " + section + " ...");
    }

    private void h2(String text) {
        report.append("\n## ").append(text).append("\n\n");
    }

    private void h3(String text) {
        report.append("### ").append(text).append("\n\n");
    }

    private void para(String text) {
        report.append(text).append("\n\n");
    }

    private void tableHeader(String... cells) {
        tableRow(cells);
        StringBuilder line = new StringBuilder("|");
        for (int i = 0; i < cells.length; i++) {
            line.append("---|");
        }
        report.append(line).append('\n');
    }

    private void tableRow(String... cells) {
        StringBuilder line = new StringBuilder("|");
        for (String cell : cells) {
            line.append(' ').append(cell.replace("|", "/").replace("\n", " ")).append(" |");
        }
        report.append(line).append('\n');
    }

    private static String yesNo(boolean value) {
        return value ? "是" : "否";
    }

    private static String describe(Node node) {
        if (node == null) {
            return "无";
        }
        if (node.getId() != null) {
            return node.getId();
        }
        if (node instanceof Labeled && ((Labeled) node).getText() != null) {
            return "按钮「" + ((Labeled) node).getText() + "」";
        }
        return node.getClass().getSimpleName();
    }

    private static String describe(KeyEvent event) {
        String type;
        if (event.getEventType() == KeyEvent.KEY_PRESSED) {
            type = "按下";
        } else if (event.getEventType() == KeyEvent.KEY_RELEASED) {
            type = "松开";
        } else {
            return "字符 '" + event.getCharacter().replace("\r", "\\r").replace("\t", "\\t") + "'";
        }
        StringBuilder text = new StringBuilder(type).append(' ');
        if (event.isShortcutDown()) {
            text.append("Shortcut+");
        }
        if (event.isShiftDown()) {
            text.append("Shift+");
        }
        return text.append(event.getCode()).toString();
    }

    private static Node firstTraversable(Node node) {
        if (node.isFocusTraversable() && node.isVisible() && !node.isDisabled()) {
            return node;
        }
        if (node instanceof Parent) {
            for (Node child : ((Parent) node).getChildrenUnmodifiable()) {
                Node found = firstTraversable(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    // ==================== Rig ====================

    /**
     * One scenario's windows: the main window, an optional dialog that holds the
     * trigger, and the popup with its content. Lives on the FX thread.
     */
    private final class Rig {

        final Options options;
        final List<String> events = new ArrayList<>();

        final Stage stage = new Stage();
        final Scene mainScene;
        Dialog<ButtonType> dialog;
        final Scene ownerScene;
        final Button trigger;
        final TextField ownerField;
        final String ownerName;

        final PopupControl popup = new PopupControl();
        final StackPane card = new StackPane();
        final VBox panel = new VBox(8);
        final Slider slider = new Slider(0, 100, 50);
        final TextField plainField = new TextField();
        final TextField hexField = new TextField();
        final TextFormatter<String> hexFormatter = new TextFormatter<>(new DefaultStringConverter(), HEX_DEFAULT,
                change -> change.getControlNewText().matches("#?[0-9a-fA-F]{0,8}") ? change : null);
        final ComboBox<String> combo = new ComboBox<>();
        final Button panelButton = new Button("面板按钮");

        int openSerial;
        Reason pendingReason;
        boolean hadFocus;
        boolean interactedSinceOpen;
        boolean lastPressByKeyboard;
        boolean tearingDown;

        final List<String> actions = new ArrayList<>();
        final List<String> routes = new ArrayList<>();
        boolean popupSaw;
        boolean popupStopped;
        boolean ownerSaw;
        boolean ownerStopped;
        int typedLeaked;
        int typedStopped;
        boolean showingAtStart;
        Node popupFocusAtStart;
        Node ownerFocusAtStart;
        double sliderAtStart;
        String plainAtStart;
        String hexAtStart;
        String ownerFieldAtStart;
        IndexRange ownerSelectionAtStart;
        Reason reasonThisStep;

        Rig(Options options) {
            this.options = options;
            buildPopup();

            Button mainTrigger = createTrigger("触发按钮");
            TextField mainField = createField("主窗口文本框");
            Button defaultButton = new Button("默认按钮");
            defaultButton.setId("默认按钮");
            defaultButton.setDefaultButton(true);
            defaultButton.setOnAction(e -> action("!!主窗口默认按钮"));
            Button cancelButton = new Button("取消按钮");
            cancelButton.setId("取消按钮");
            cancelButton.setCancelButton(true);
            cancelButton.setOnAction(e -> action("!!主窗口取消按钮"));
            HBox row = new HBox(8, mainField, mainTrigger, defaultButton, cancelButton);
            row.setPadding(new Insets(16));
            mainScene = new Scene(row, 640, 160);
            addAccelerator(mainScene, "主窗口");
            stage.setTitle("Popover 自动检查");
            stage.setScene(mainScene);
            stage.show();
            stage.toFront();
            stage.requestFocus();

            if (options.inDialog) {
                Button dialogTrigger = createTrigger("对话框触发按钮");
                TextField dialogField = createField("对话框文本框");
                dialog = new Dialog<>();
                dialog.initOwner(stage);
                dialog.setTitle("对话框");
                dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
                VBox content = new VBox(10, dialogField, dialogTrigger);
                content.setPadding(new Insets(12));
                dialog.getDialogPane().setContent(content);
                dialog.setOnHidden(e -> action("!!对话框关闭（结果 = "
                        + (dialog.getResult() == null ? "无" : dialog.getResult().getText()) + "）"));
                dialog.show();
                ownerScene = dialog.getDialogPane().getScene();
                addAccelerator(ownerScene, "对话框");
                trigger = dialogTrigger;
                ownerField = dialogField;
                ownerName = "对话框";
            } else {
                ownerScene = mainScene;
                trigger = mainTrigger;
                ownerField = mainField;
                ownerName = "主窗口";
            }
            ownerScene.addEventFilter(KeyEvent.ANY, this::onOwnerKey);
            ownerScene.focusOwnerProperty().addListener((obs, old, owner) ->
                    log(ownerName + "焦点 → " + describe(owner)));
        }

        private void buildPopup() {
            slider.setId("滑块");
            plainField.setId("普通文本框");
            plainField.setPromptText("普通文本框");
            hexField.setId("十六进制框");
            hexField.setTextFormatter(hexFormatter);
            combo.setId("下拉框");
            combo.getItems().addAll("苹果", "梨", "橙子");
            combo.getSelectionModel().selectFirst();
            combo.showingProperty().addListener((obs, old, showing) -> action(showing ? "下拉打开" : "下拉关闭"));
            panelButton.setId("面板按钮");
            panelButton.setOnAction(e -> action("面板按钮 action"));
            if (options.textOnly) {
                panel.getChildren().setAll(new Label("只有文字的弹层内容"), new Label("没有可获得焦点的节点"));
            } else {
                panel.getChildren().setAll(slider, plainField, hexField, combo, panelButton);
            }

            card.setId("卡片");
            card.getChildren().setAll(panel);
            card.setStyle("-fx-background-color: -fx-box-border, -fx-control-inner-background;"
                    + "-fx-background-insets: 0, 1; -fx-background-radius: 4, 3; -fx-padding: 12;");

            popup.setAutoFix(true);
            popup.setAutoHide(true);
            popup.setHideOnEscape(false);
            popup.setConsumeAutoHidingEvents(false);
            popup.setSkin(new Skin<PopupControl>() {
                @Override
                public PopupControl getSkinnable() {
                    return popup;
                }

                @Override
                public Node getNode() {
                    return card;
                }

                @Override
                public void dispose() {
                }
            });
            popup.setOnHidden(e -> onHidden());

            Scene popupScene = popup.getScene();
            popupScene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
                if (popup.isShowing()) {
                    popupSaw = true;
                    interactedSinceOpen = true;
                }
                log("弹层 Scene 收到 " + describe(e) + "（弹层焦点 = " + describe(popupScene.getFocusOwner()) + "）");
            });
            popupScene.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> interactedSinceOpen = true);
            popupScene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
                if (options.escapeClosesUnchangedField && e.getCode() == KeyCode.ESCAPE
                        && nothingToRevert(popupScene.getFocusOwner())) {
                    e.consume();
                    log("弹层 Scene filter：文本框没有可还原的内容，Escape → 关闭");
                    hide(Reason.ESCAPE);
                }
            });
            popupScene.addEventHandler(KeyEvent.ANY, this::onPopupKey);
            popupScene.focusOwnerProperty().addListener((obs, old, owner) -> {
                if (popup.isShowing() && owner != null) {
                    hadFocus = true;
                }
                log("弹层焦点 → " + describe(owner) + (popup.isShowing() ? "" : "（弹层未显示）"));
            });
        }

        private boolean nothingToRevert(Node node) {
            if (!(node instanceof TextInputControl)) {
                return false;
            }
            TextInputControl field = (TextInputControl) node;
            TextFormatter<?> formatter = field.getTextFormatter();
            if (formatter == null) {
                return false;
            }
            return formatter.getValueConverter() == null || Objects.equals(committedText(formatter), field.getText());
        }

        private <V> String committedText(TextFormatter<V> formatter) {
            return formatter.getValueConverter().toString(formatter.getValue());
        }

        private Button createTrigger(String name) {
            Button button = new Button(name);
            button.setId(name);
            button.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> lastPressByKeyboard = false);
            button.addEventFilter(KeyEvent.KEY_PRESSED, e -> lastPressByKeyboard = true);
            button.setOnAction(e -> {
                action(name + " action（" + (lastPressByKeyboard ? "键盘" : "鼠标") + "）");
                toggle(button);
            });
            return button;
        }

        private TextField createField(String name) {
            TextField field = new TextField();
            field.setId(name);
            field.setPromptText(name);
            return field;
        }

        private void addAccelerator(Scene scene, String name) {
            scene.getAccelerators().put(new KeyCodeCombination(KeyCode.S, KeyCombination.SHORTCUT_DOWN),
                    () -> action("!!" + name + "快捷键 Shortcut+S"));
        }

        // ==================== Open / close ====================

        void toggle(Button anchor) {
            if (popup.isShowing()) {
                hide(Reason.PROGRAMMATIC);
            } else {
                show(anchor);
            }
        }

        void show(Button anchor) {
            Bounds bounds = anchor.localToScreen(anchor.getBoundsInLocal());
            popup.show(anchor, bounds.getMinX(), bounds.getMaxY() + 4);
            if (!popup.isShowing()) {
                action("打开失败");
                return;
            }
            int serial = ++openSerial;
            hadFocus = false;
            interactedSinceOpen = false;
            log("== 打开 #" + serial + "，弹层 Scene 已有的焦点节点 = " + describe(popup.getScene().getFocusOwner()));
            boolean sync = options.focusDelayMs == FOCUS_NOW;
            if (options.focusMode != FocusMode.NONE && sync) {
                deliverFocus(serial, ownerScene.getFocusOwner());
            }
            if (options.appFocusOnShown) {
                plainField.requestFocus();
                action("应用的打开回调：焦点 → 普通文本框");
            }
            if (options.focusMode != FocusMode.NONE && !sync) {
                Node ownerFocusAtOpen = ownerScene.getFocusOwner();
                Runnable task = () -> deliverFocus(serial, ownerFocusAtOpen);
                if (options.focusDelayMs == 0) {
                    Platform.runLater(task);
                } else {
                    PauseTransition pause = new PauseTransition(Duration.millis(options.focusDelayMs));
                    pause.setOnFinished(e -> task.run());
                    pause.play();
                }
            }
        }

        void deliverFocus(int serial, Node ownerFocusAtOpen) {
            if (tearingDown) {
                return;
            }
            if (options.guard) {
                String skip = null;
                if (serial != openSerial) {
                    skip = "已不是同一次打开（当前 #" + openSerial + "）";
                } else if (!popup.isShowing()) {
                    skip = "弹层已关闭";
                } else if (ownerScene.getFocusOwner() != ownerFocusAtOpen) {
                    skip = ownerName + "焦点已移到 " + describe(ownerScene.getFocusOwner());
                } else if (interactedSinceOpen) {
                    skip = "弹层里已有按键或点击";
                }
                if (skip != null) {
                    action("送焦点 #" + serial + " 跳过：" + skip);
                    return;
                }
            }
            Node target = options.focusMode == FocusMode.CARD ? card : firstTraversable(panel);
            if (target == null) {
                action("送焦点 #" + serial + "：没有可遍历节点");
                return;
            }
            target.requestFocus();
            action("送焦点 #" + serial + " → " + describe(target)
                    + (popup.isShowing() ? "" : "（弹层已关）")
                    + (serial == openSerial ? "" : "（当前已是 #" + openSerial + "）"));
        }

        void hide(Reason reason) {
            if (!popup.isShowing()) {
                return;
            }
            pendingReason = reason;
            popup.hide();
        }

        private void onHidden() {
            Reason reason = pendingReason;
            if (reason == null) {
                boolean anchorShowing = trigger.getScene() != null && trigger.getScene().getWindow() != null
                        && trigger.getScene().getWindow().isShowing();
                reason = anchorShowing ? Reason.OUTSIDE : Reason.OWNER_DETACHED;
            }
            pendingReason = null;
            reasonThisStep = reason;
            log("== 关闭 #" + openSerial + "，原因 = " + reason + "，弹层曾有焦点 = " + hadFocus);
            if (tearingDown) {
                return;
            }
            boolean restore = options.restore
                    && (reason == Reason.ESCAPE || reason == Reason.PROGRAMMATIC)
                    && (hadFocus || !options.restoreOnlyIfHadFocus);
            if (restore) {
                trigger.requestFocus();
                action("归还焦点 → " + describe(trigger));
            }
        }

        // ==================== Key handling under test ====================

        private void onPopupKey(KeyEvent event) {
            if (event.getEventType() == KeyEvent.KEY_PRESSED && event.getCode() == KeyCode.ESCAPE) {
                event.consume();
                log("弹层 Scene handler：Escape 未被内容消费 → 关闭");
                hide(Reason.ESCAPE);
                return;
            }
            if (options.at == At.POPUP_HANDLER && shouldIntercept(event)) {
                event.consume();
                if (event.getEventType() == KeyEvent.KEY_PRESSED) {
                    popupStopped = true;
                    log("弹层 Scene handler 拦下 " + describe(event));
                }
            }
        }

        private void onOwnerKey(KeyEvent event) {
            if (!popup.isShowing()) {
                return;
            }
            boolean typed = event.getEventType() == KeyEvent.KEY_TYPED;
            if (event.getEventType() == KeyEvent.KEY_PRESSED || typed) {
                if (!typed) {
                    ownerSaw = true;
                }
                log("→ 漏到" + ownerName + "：" + describe(event) + "（焦点 = " + describe(ownerScene.getFocusOwner()) + "）");
            }
            boolean stop = options.at == At.OWNER_FILTER && shouldIntercept(event);
            if (stop) {
                event.consume();
                if (event.getEventType() == KeyEvent.KEY_PRESSED) {
                    ownerStopped = true;
                    log("   被锚点 Scene filter 拦下");
                }
            }
            if (typed) {
                if (stop) {
                    typedStopped++;
                } else {
                    typedLeaked++;
                }
            }
        }

        private boolean shouldIntercept(KeyEvent event) {
            if (options.scope == Scope.NONE || event.getCode() == KeyCode.ESCAPE) {
                return false;
            }
            if (options.condition == Condition.POPUP_HAS_FOCUS_OWNER && popup.getScene().getFocusOwner() == null) {
                return false;
            }
            if (options.condition == Condition.FOCUSED_SINCE_OPEN && !hadFocus) {
                return false;
            }
            if (options.passModifiers
                    && (event.isShortcutDown() || event.isControlDown() || event.isAltDown() || event.isMetaDown())) {
                return false;
            }
            if (options.passAccelerators && event.getEventType() == KeyEvent.KEY_PRESSED) {
                for (KeyCombination accelerator : ownerScene.getAccelerators().keySet()) {
                    if (accelerator.match(event)) {
                        return false;
                    }
                }
            }
            return options.scope == Scope.ALL || isActionKey(event);
        }

        private boolean isActionKey(KeyEvent event) {
            if (event.getEventType() == KeyEvent.KEY_TYPED) {
                String ch = event.getCharacter();
                return " ".equals(ch) || "\r".equals(ch) || "\n".equals(ch) || "\t".equals(ch);
            }
            switch (event.getCode()) {
                case SPACE:
                case ENTER:
                case TAB:
                case UP:
                case DOWN:
                case LEFT:
                case RIGHT:
                    return true;
                default:
                    return false;
            }
        }

        // ==================== Input injection ====================

        void key(Key key) {
            boolean control = key.shortcut && !MAC;
            boolean meta = key.shortcut && MAC;
            String text = textOf(key);
            deliver(KeyEvent.KEY_PRESSED, KeyEvent.CHAR_UNDEFINED, text, key.code, key.shift, control, meta);
            if (!text.isEmpty() && !key.shortcut) {
                deliver(KeyEvent.KEY_TYPED, text, "", KeyCode.UNDEFINED, key.shift, control, meta);
            }
            deliver(KeyEvent.KEY_RELEASED, KeyEvent.CHAR_UNDEFINED, text, key.code, key.shift, control, meta);
        }

        void type(String letters) {
            for (char c : letters.toCharArray()) {
                key(new Key(String.valueOf(c), KeyCode.getKeyCode(String.valueOf(Character.toUpperCase(c))),
                        false, false));
            }
        }

        private String textOf(Key key) {
            switch (key.code) {
                case SPACE:
                    return " ";
                case ENTER:
                    return "\r";
                case TAB:
                    return "\t";
                default:
                    if (key.code.isLetterKey()) {
                        String letter = key.code.getChar();
                        return key.shift ? letter : letter.toLowerCase(Locale.ROOT);
                    }
                    return "";
            }
        }

        /**
         * Fires one key event the way the focused window's scene dispatches system input:
         * at its focus owner, or at the scene when there is none.
         */
        private void deliver(EventType<KeyEvent> type, String character, String text, KeyCode code,
                             boolean shift, boolean control, boolean meta) {
            Node focusOwner = ownerScene.getFocusOwner();
            EventTarget target = focusOwner != null && focusOwner.getScene() == ownerScene ? focusOwner : ownerScene;
            boolean pressed = type == KeyEvent.KEY_PRESSED;
            boolean showing = popup.isShowing();
            if (pressed) {
                popupSaw = false;
                popupStopped = false;
                ownerSaw = false;
                ownerStopped = false;
            }
            Event.fireEvent(target, new KeyEvent(type, character, text, code, shift, control, false, meta));
            if (pressed) {
                routes.add(routeOfLastPress(showing));
            }
        }

        private String routeOfLastPress(boolean showingAtPress) {
            if (!showingAtPress) {
                return "弹层未开";
            }
            if (popupStopped) {
                return "拦（弹层 handler）";
            }
            if (ownerSaw && ownerStopped) {
                return "漏出→拦（锚点 filter）";
            }
            if (ownerSaw) {
                return "漏到锚点窗口";
            }
            if (popupSaw) {
                return "弹层内消费";
            }
            return "未到弹层 Scene";
        }

        void click(Node node) {
            Bounds local = node.getBoundsInLocal();
            Point2D scene = node.localToScene(local.getCenterX(), local.getCenterY());
            Point2D screen = node.localToScreen(local.getCenterX(), local.getCenterY());
            mouse(node, MouseEvent.MOUSE_PRESSED, scene, screen, true);
            mouse(node, MouseEvent.MOUSE_RELEASED, scene, screen, false);
            mouse(node, MouseEvent.MOUSE_CLICKED, scene, screen, false);
        }

        private void mouse(Node node, EventType<MouseEvent> type, Point2D scene, Point2D screen, boolean down) {
            Event.fireEvent(node, new MouseEvent(type, scene.getX(), scene.getY(), screen.getX(), screen.getY(),
                    MouseButton.PRIMARY, 1, false, false, false, false, down, false, false,
                    false, false, true, null));
        }

        // ==================== Step bookkeeping ====================

        void resetValues() {
            slider.setValue(50);
            plainField.setText("");
            hexFormatter.setValue(HEX_DEFAULT);
            hexField.setText(HEX_DEFAULT);
            ownerField.setText(ownerFieldPreset);
            ownerField.deselect();
        }

        void beginStep() {
            actions.clear();
            routes.clear();
            typedLeaked = 0;
            typedStopped = 0;
            reasonThisStep = null;
            showingAtStart = popup.isShowing();
            popupFocusAtStart = popup.getScene().getFocusOwner();
            ownerFocusAtStart = ownerScene.getFocusOwner();
            sliderAtStart = slider.getValue();
            plainAtStart = plainField.getText();
            hexAtStart = hexField.getText();
            ownerFieldAtStart = ownerField.getText();
            ownerSelectionAtStart = ownerField.getSelection();
        }

        /**
         * Returns route, changes, popup state and focus state for the current step.
         */
        String[] snapshot() {
            return new String[]{route(), changes(), popup.isShowing() ? "开 #" + openSerial : "关", focusState()};
        }

        String route() {
            if (routes.isEmpty()) {
                return "—";
            }
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (String route : routes) {
                counts.merge(route, 1, Integer::sum);
            }
            List<String> parts = new ArrayList<>();
            for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                parts.add(entry.getKey() + (entry.getValue() > 1 ? " ×" + entry.getValue() : ""));
            }
            if (typedLeaked > 0) {
                parts.add("字符漏到锚点窗口" + (typedLeaked > 1 ? " ×" + typedLeaked : ""));
            }
            if (typedStopped > 0) {
                parts.add("字符漏出→拦" + (typedStopped > 1 ? " ×" + typedStopped : ""));
            }
            return String.join("，", parts);
        }

        private String changes() {
            List<String> parts = new ArrayList<>(actions);
            if (slider.getValue() != sliderAtStart) {
                parts.add(String.format(Locale.ROOT, "滑块 %.0f→%.0f", sliderAtStart, slider.getValue()));
            }
            if (!Objects.equals(plainAtStart, plainField.getText())) {
                parts.add("普通文本框 = \"" + plainField.getText() + "\"");
            }
            if (!Objects.equals(hexAtStart, hexField.getText())) {
                parts.add("十六进制框 = \"" + hexField.getText() + "\"");
            }
            if (!Objects.equals(ownerSelectionAtStart, ownerField.getSelection())) {
                parts.add(ownerName + "文本框选中 " + ownerField.getSelection().getStart() + "–"
                        + ownerField.getSelection().getEnd());
            }
            if (!Objects.equals(ownerFieldAtStart, ownerField.getText())) {
                parts.add(ownerName + "文本框 = \"" + ownerField.getText() + "\"");
            }
            Node popupFocus = popup.getScene().getFocusOwner();
            if (popupFocus != popupFocusAtStart) {
                parts.add("弹层焦点→" + describe(popupFocus));
            }
            Node ownerFocus = ownerScene.getFocusOwner();
            if (ownerFocus != ownerFocusAtStart) {
                parts.add(ownerName + "焦点→" + describe(ownerFocus));
            }
            if (reasonThisStep != null) {
                parts.add("弹层关（" + reasonThisStep + "）" + (popup.isShowing() ? "后又打开 #" + openSerial : ""));
            } else if (!showingAtStart && popup.isShowing()) {
                parts.add("弹层打开 #" + openSerial);
            }
            return parts.isEmpty() ? "—" : String.join("；", parts);
        }

        private String focusState() {
            return (popup.isShowing() ? "弹层 = " : "弹层（已关）= ") + describe(popup.getScene().getFocusOwner())
                    + " / " + ownerName + " = " + describe(ownerScene.getFocusOwner());
        }

        private void action(String text) {
            actions.add(text);
            log(text);
        }

        private void log(String line) {
            events.add(String.format(Locale.ROOT, "%03d  %s", events.size() + 1, line));
        }

        void dispose() {
            tearingDown = true;
            popup.hide();
            if (dialog != null) {
                dialog.setOnHidden(null);
                dialog.setResult(ButtonType.CANCEL);
                dialog.close();
            }
            stage.close();
        }
    }
}
