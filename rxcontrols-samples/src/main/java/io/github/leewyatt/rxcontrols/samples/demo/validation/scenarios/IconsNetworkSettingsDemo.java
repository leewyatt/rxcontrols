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
 * Icons only: a dense settings grid where a hint card would cover the rows
 * below, so each field carries an icon inside its right end instead, with the
 * reason in the icon's tooltip. A port below 1024 gets a warning, which does
 * not hold Apply up.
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
        RXValueCheck<String> addressCheck = validator.check(address.textProperty())
                .rule(text -> !text.isBlank(), "Enter an IP address")
                .rule(IconsNetworkSettingsDemo::isIpv4, "Enter four numbers from 0 to 255, such as 192.168.1.20");
        RXValueCheck<String> maskCheck = validator.check(mask.textProperty())
                .rule(text -> !text.isBlank(), "Enter a subnet mask")
                .rule(IconsNetworkSettingsDemo::isIpv4, "Enter a mask such as 255.255.255.0");
        RXValueCheck<String> gatewayCheck = validator.check(gateway.textProperty())
                .rule(text -> !text.isBlank(), "Enter a gateway")
                .rule(IconsNetworkSettingsDemo::isIpv4, "Enter an address such as 192.168.1.1");
        RXValueCheck<String> dnsCheck = validator.check(dns.textProperty())
                .rule(text -> text.isBlank() || isIpv4(text), "Enter an address such as 8.8.8.8, or leave it empty");
        RXValueCheck<String> portCheck = validator.check(port.textProperty())
                .rule(text -> parsePort(text) != null, "Enter a port from 1 to 65535")
                .rule(text -> parsePort(text) >= 1024
                        ? null : RXValidationMessage.warning("Ports below 1024 need administrator rights"));

        // The icon sits inside the field's right end, so the grid needs no
        // room for it.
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
            if (validator.validate()) {
                result.setText("Settings applied (nothing was changed)");
            } else {
                result.setText("Fix the fields marked in red");
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Press Apply: the port gets a warning that does not block. "
                + "Then try 192.168.1.300 or a port of 0, and point at an icon to read why.");
        hint.setWrapText(true);

        VBox page = new VBox(14.0, hint, grid, apply, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 360.0));
        stage.setTitle("Validation - Icons only");
        stage.show();
    }

    @Override
    public void stop() {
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
