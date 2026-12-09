package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.utils.validation.RXCheck;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

/**
 * 校验器里套校验器：项目设置分在两个标签页上，每页一个校验器，
 * 两个都被包含（{@code include}）进整个对话框的校验器。
 *
 * <p>Save 检查整个对话框。如果挡住保存的字段在另一个标签页上，先切到那一页，
 * 再把焦点交给那个字段。一个默认配置的反馈（提示卡 + 图标）同时服务两页；
 * 隐藏的那一页，字段图标也跟着隐藏。</p>
 *
 * <p>什么时候用分组：向导的每一步、对话框的每一页，常常需要"只检查这一页"
 * （比如点"下一步"时），也需要"检查全部"（比如点"完成"时）。每页一个校验器，
 * 再用一个校验器把它们包含进来，两种需要都能满足。</p>
 */
public class GroupsSettingsTabsDemo extends Application {

    // 每页一个校验器，再加一个包含两页的整体校验器。三个都存成字段：
    // 关闭窗口时要分别释放，整体校验器的 dispose() 不会顺带释放它包含的子校验器。
    private RXValidator general;
    private RXValidator repository;
    private RXValidator settings;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        RXTextField name = new RXTextField("Atlas");
        TextArea description = new TextArea();
        description.setPrefRowCount(3);
        description.setWrapText(true);
        RXTextField url = new RXTextField();
        url.setPromptText("https://");
        RXTextField branch = new RXTextField("main");

        // "General" 页的校验器，只管这一页的字段。
        general = new RXValidator();
        RXValueCheck<String> nameCheck = general.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter a project name");
        RXValueCheck<String> descriptionCheck = general.check(description.textProperty())
                .rule(text -> text.length() <= 120, "Keep the description under 120 characters");

        // "Repository" 页的校验器。
        repository = new RXValidator();
        RXValueCheck<String> urlCheck = repository.check(url.textProperty())
                .rule(text -> !text.isBlank(), "Enter the address of the repository")
                .rule(text -> text.strip().startsWith("https://"), "Use an address that starts with https://");
        RXValueCheck<String> branchCheck = repository.check(branch.textProperty())
                .rule(text -> !text.isBlank(), "Enter the branch to build");

        // include(子校验器)：把另一个校验器变成这个校验器的一部分。
        // 子校验器的检查项计入 settings 的状态，settings.validate() 会把它们一起检查，
        // getChecks() 和 firstBlockingCheck() 也按添加顺序包含它们（先 General，再 Repository）。
        // 子校验器照样可以单独使用，比如 general.validate() 只检查 General 这一页。
        settings = new RXValidator().include(general).include(repository);

        // 反馈只管"检查项挂在哪个字段上"，不关心检查项属于哪个校验器，
        // 所以一个反馈就能显示两页的所有字段。
        feedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(descriptionCheck, description)
                .show(urlCheck, url)
                .show(branchCheck, branch);

        VBox generalPage = new VBox(14.0,
                new VBox(4.0, new Label("Name"), name),
                new VBox(4.0, new Label("Description"), description));
        generalPage.setPadding(new Insets(16.0));
        VBox repositoryPage = new VBox(14.0,
                new VBox(4.0, new Label("Repository address"), url),
                new VBox(4.0, new Label("Branch"), branch));
        repositoryPage.setPadding(new Insets(16.0));

        Tab generalTab = new Tab("General", generalPage);
        Tab repositoryTab = new Tab("Repository", repositoryPage);
        TabPane tabs = new TabPane(generalTab, repositoryTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        Label result = new Label();
        Button save = new Button("Save");
        save.setDefaultButton(true);
        save.setOnAction(event -> {
            // 检查整个对话框：两页的所有检查项一起揭示、一起判断。
            if (settings.validate()) {
                result.setText("Settings saved (nothing was sent)");
                return;
            }
            result.setText("");
            // firstBlockingCheck()：按添加顺序找到第一个有错误（或没能检查）的检查项。
            // 看它属于哪个子校验器，就知道该切到哪一页。
            // 要先切页再移焦点：在没选中的标签页上，字段是隐藏的，拿不到焦点。
            RXCheck first = settings.firstBlockingCheck();
            tabs.getSelectionModel().select(general.getChecks().contains(first) ? generalTab : repositoryTab);
            // 焦点移到第一个有错误的字段，提示卡随之出现在它下方。
            feedback.focusFirstBlocking(settings);
        });

        Label hint = new Label("Stay on General and press Save: the Repository tab opens, because its address "
                + "is missing. Then clear the name and press Save on the Repository tab.");
        hint.setWrapText(true);

        VBox page = new VBox(12.0, hint, tabs, save, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 420.0));
        stage.setTitle("Validation - Groups on tabs");
        stage.show();
    }

    @Override
    public void stop() {
        // 释放反馈和三个校验器。
        // 校验器的 dispose() 只释放它自己直接添加的检查项，它 include 进来的子校验器会继续工作
        // （子校验器可能还在别处使用）。settings 自己没有检查项，两页的检查项都在子校验器里，
        // 所以 general 和 repository 要分别释放。先释放 settings，它会从两个子校验器上摘下自己。
        feedback.dispose();
        settings.dispose();
        general.dispose();
        repository.dispose();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
