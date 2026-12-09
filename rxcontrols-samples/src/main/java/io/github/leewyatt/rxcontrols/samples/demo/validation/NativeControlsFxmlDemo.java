package io.github.leewyatt.rxcontrols.samples.demo.validation;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;

/**
 * 用 FXML 声明的表单，字段全是 JavaFX 原生控件（文本框、下拉框、日期选择器、
 * 数字微调框、复选框），FXML 的根节点是 {@code RXOverlayPane}。
 *
 * <p>校验代码不在这个类里，而在控制器 {@link ProjectFormController} 的 {@code initialize()} 中。
 * 这个类只负责加载 FXML，并在窗口关闭时让控制器释放校验器。</p>
 *
 * <p>为什么根节点要用 {@code RXOverlayPane}：提示卡和字段图标画在它上面；
 * 而且本库的样式表随本库的节点一起加载，原生控件只有放在本库的容器里，
 * 出错时才会显示红框。</p>
 */
public class NativeControlsFxmlDemo extends Application {

    private ProjectFormController controller;

    @Override
    public void start(Stage primaryStage) throws IOException {
        // 加载 FXML 时，FXMLLoader 会创建控制器，注入 @FXML 字段，再调用它的 initialize()，
        // 校验器就是在那里建好的。
        FXMLLoader loader = new FXMLLoader(getClass().getResource("project-form.fxml"));
        Parent root = loader.load();
        controller = loader.getController();

        primaryStage.setScene(new Scene(root, 420.0, 560.0));
        primaryStage.setTitle("RXValidator - JavaFX Controls and FXML");
        primaryStage.show();
    }

    @Override
    public void stop() {
        // 窗口关闭时让控制器释放反馈和校验器。
        controller.dispose();
    }
}
