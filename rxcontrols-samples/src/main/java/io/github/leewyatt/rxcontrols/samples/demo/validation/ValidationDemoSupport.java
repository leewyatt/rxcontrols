package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * 本包几个校验 Demo 共用的辅助方法：页面标题、带说明文字的字段行、
 * 外面套着 {@code RXOverlayPane} 的场景，以及一个假装在服务器上查用户名的服务。
 *
 * <p>这里没有任何校验逻辑，校验相关的代码都写在各个 Demo 里。
 * 唯一和校验有关的是 {@link #scene(Parent, double, double)}：
 * 它把页面放进 {@code RXOverlayPane}，校验的提示卡和图标都需要它。</p>
 */
final class ValidationDemoSupport {

    /** 假服务认为"已被占用"的用户名。 */
    static final Set<String> TAKEN_NAMES = Set.of("admin", "alice", "bob", "guest", "root", "test", "user");

    private ValidationDemoSupport() {
    }

    /**
     * 创建 Demo 顶部的标题和一段说明文字。
     *
     * @param title       标题
     * @param description 这个 Demo 演示什么、可以试试什么
     * @return 页头
     */
    static VBox header(String title, String description) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("title");
        Label descriptionLabel = new Label(description);
        descriptionLabel.getStyleClass().add("description");
        descriptionLabel.setWrapText(true);
        descriptionLabel.setMinHeight(Region.USE_PREF_SIZE);
        VBox header = new VBox(4.0, titleLabel, descriptionLabel);
        header.getStyleClass().add("header");
        return header;
    }

    /**
     * 在字段上方放一行说明文字。
     *
     * @param caption 说明文字
     * @param field   字段
     * @return 这一行
     */
    static VBox row(String caption, Node field) {
        Label label = new Label(caption);
        label.setLabelFor(field);
        VBox row = new VBox(4.0, label, field);
        row.getStyleClass().add("field-row");
        return row;
    }

    /**
     * 创建 Demo 的场景。页面放在 {@code RXOverlayPane} 里，这一步对校验很重要：
     * <ul>
     *   <li>提示卡和字段图标画在 {@code RXOverlayPane} 上，没有它就不显示，
     *       并在日志里警告一次；</li>
     *   <li>本库的样式表跟着本库的节点一起加载。{@code TextField}、{@code ComboBox}
     *       这类 JavaFX 原生控件只有放在本库的容器里，出错时才会画出红框。</li>
     * </ul>
     *
     * @param page   页面
     * @param width  场景宽度
     * @param height 场景高度
     * @return 场景
     */
    static Scene scene(Parent page, double width, double height) {
        page.getStyleClass().add("validation-demo");
        Scene scene = new Scene(new RXOverlayPane(page), width, height);
        scene.getStylesheets().add(ValidationDemoSupport.class.getResource("validation-demo.css").toExternalForm());
        return scene;
    }

    /**
     * 假装去服务器问一个用户名是否可用。答复要等半秒到一秒，
     * 慢网络时要等三秒。
     *
     * <p>返回的是 {@link CompletableFuture}：方法立刻返回，答案稍后在别的线程里给出。
     * 校验器的异步规则（{@code asyncRule}）要的正是这种"稍后才有答案"的对象。</p>
     *
     * @param name 用户名
     * @param slow 是否模拟慢网络
     * @return 用户名可用时以 {@code true} 完成
     */
    static CompletableFuture<Boolean> isFree(String name, boolean slow) {
        long delay = slow ? 3000 : ThreadLocalRandom.current().nextLong(500, 1001);
        return CompletableFuture.supplyAsync(
                () -> !TAKEN_NAMES.contains(name.toLowerCase(Locale.ROOT)),
                CompletableFuture.delayedExecutor(delay, TimeUnit.MILLISECONDS));
    }
}
