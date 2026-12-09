package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 只用图标：排得很密的网络设置表。提示卡会盖住下面几行，所以这里不用提示卡，
 * 改为每个有问题的字段在右端内侧显示一个图标，原因写在图标的 tooltip 里（鼠标停在图标上显示）。
 *
 * <p>图标的形状表示问题的种类：圆形里一个感叹号是错误，三角形里一个感叹号是警告。
 * 端口小于 1024 只给警告，不阻止 Apply。</p>
 */
public class IconsNetworkSettingsDemo extends Application {

    private static final Pattern IPV4 = Pattern.compile("(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        TextField address = new TextField("192.168.1.20");
        TextField mask = new TextField("255.255.255.0");
        TextField gateway = new TextField("192.168.1.1");
        TextField dns = new TextField();
        dns.setPromptText("Optional");
        TextField port = new TextField("80");

        validator = new RXValidator();
        // 先判"必填"，再判格式。规则遇到第一个错误就停，所以空着时只提示 "Enter an IP address"。
        // 方法引用 IconsNetworkSettingsDemo::isIpv4 也可以当条件用：返回 true 表示通过。
        RXValueCheck<String> addressCheck = validator.check(address.textProperty())
                .rule(text -> !text.isBlank(), "Enter an IP address")
                .rule(IconsNetworkSettingsDemo::isIpv4, "Enter four numbers from 0 to 255, such as 192.168.1.20");
        RXValueCheck<String> maskCheck = validator.check(mask.textProperty())
                .rule(text -> !text.isBlank(), "Enter a subnet mask")
                .rule(IconsNetworkSettingsDemo::isIpv4, "Enter a mask such as 255.255.255.0");
        RXValueCheck<String> gatewayCheck = validator.check(gateway.textProperty())
                .rule(text -> !text.isBlank(), "Enter a gateway")
                .rule(IconsNetworkSettingsDemo::isIpv4, "Enter an address such as 192.168.1.1");
        // 选填字段：空着算通过，填了才检查格式。
        RXValueCheck<String> dnsCheck = validator.check(dns.textProperty())
                .rule(text -> text.isBlank() || isIpv4(text), "Enter an address such as 8.8.8.8, or leave it empty");
        // 第一条不通过时第二条不会运行，所以第二条里 parsePort(text) 一定不是 null。
        // 第二条返回的是警告：字段显示黄色的三角图标，但 validate() 仍然返回 true。
        RXValueCheck<String> portCheck = validator.check(port.textProperty())
                .rule(text -> parsePort(text) != null, "Enter a port from 1 to 65535")
                .rule(text -> parsePort(text) >= 1024
                        ? null : RXValidationMessage.warning("Ports below 1024 need administrator rights"));

        // hintCardVisible(false)：关掉提示卡，消息只在图标的 tooltip 里。
        // 图标默认以字段的右上角为中心，会超出字段一点。这里把它放进字段里面：
        // iconPosition(Pos.CENTER_RIGHT) 让图标以字段右边的中点为中心，
        // iconOffset(-14.0, 0.0) 再把它向左挪 14 像素（默认字号下大约一个图标宽），
        // 图标就整个落在字段的右端内侧。字号变大、图标变大时，这个偏移量也要跟着调大。
        // 这样表格不用给图标留空间。
        feedback = new RXValidationFeedback()
                .hintCardVisible(false)
                .iconPosition(Pos.CENTER_RIGHT)
                .iconOffset(-14.0, 0.0)
                .show(addressCheck, address)
                .show(maskCheck, mask)
                .show(gatewayCheck, gateway)
                .show(dnsCheck, dns)
                .show(portCheck, port);

        GridPane grid = new GridPane();
        grid.setHgap(12.0);
        grid.setVgap(8.0);
        grid.addRow(0, new Label("IP address"), address);
        grid.addRow(1, new Label("Subnet mask"), mask);
        grid.addRow(2, new Label("Gateway"), gateway);
        grid.addRow(3, new Label("DNS server"), dns);
        grid.addRow(4, new Label("Port"), port);

        Label result = new Label();
        Button apply = new Button("Apply");
        apply.setDefaultButton(true);
        apply.setOnAction(event -> {
            // validate()：揭示所有检查项，返回是否通过。只有警告时也返回 true。
            if (validator.validate()) {
                result.setText("Settings applied (nothing was changed)");
            } else {
                result.setText("Fix the fields marked in red");
                // 焦点移到第一个有错误的字段。
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Press Apply: the port gets a warning that does not block. "
                + "Then try 192.168.1.300 or a port of 0, and point at an icon to read why.");
        hint.setWrapText(true);

        VBox page = new VBox(14.0, hint, grid, apply, result);
        page.setPadding(new Insets(24.0));

        // 图标和提示卡一样画在 RXOverlayPane 上，页面要放在它里面。
        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 360.0));
        stage.setTitle("Validation - Icons only");
        stage.show();
    }

    @Override
    public void stop() {
        // 释放反馈和校验器：它们都在监听字段和输入。
        feedback.dispose();
        validator.dispose();
    }

    private static boolean isIpv4(String text) {
        Matcher matcher = IPV4.matcher(text.strip());
        if (!matcher.matches()) {
            return false;
        }
        for (int i = 1; i <= 4; i++) {
            if (Integer.parseInt(matcher.group(i)) > 255) {
                return false;
            }
        }
        return true;
    }

    // 不是 1 到 65535 之间的整数时返回 null。
    private static Integer parsePort(String text) {
        try {
            int value = Integer.parseInt(text.strip());
            return value >= 1 && value <= 65535 ? value : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
