package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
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
 * Uses icons in a compact network settings form where a hint card would cover nearby rows.
 * Each field with a problem shows an icon just inside its right edge. Hovering over it
 * displays the reason in a tooltip.
 *
 * <p>An exclamation mark in a circle indicates an error. An exclamation mark in a
 * triangle indicates a warning. A port below 1024 raises a warning and still allows Apply.</p>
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
        // Check for a missing value before checking the format. Evaluation stops at the first
        // error, so an empty field shows only "Enter an IP address". A predicate can call a
        // helper: !isIpv4(text) reports an error when the address is invalid.
        RXValueCheck<String> addressCheck = validator.check(address.textProperty())
                .errorIf(String::isBlank, "Enter an IP address")
                .errorIf(text -> !isIpv4(text), "Enter four numbers from 0 to 255, such as 192.168.1.20");
        RXValueCheck<String> maskCheck = validator.check(mask.textProperty())
                .errorIf(String::isBlank, "Enter a subnet mask")
                .errorIf(text -> !isIpv4(text), "Enter a mask such as 255.255.255.0");
        RXValueCheck<String> gatewayCheck = validator.check(gateway.textProperty())
                .errorIf(String::isBlank, "Enter a gateway")
                .errorIf(text -> !isIpv4(text), "Enter an address such as 192.168.1.1");
        // This field is optional. Starting the predicate with !text.isBlank() && checks the
        // format only when the user has entered a value.
        RXValueCheck<String> dnsCheck = validator.check(dns.textProperty())
                .errorIf(text -> !text.isBlank() && !isIpv4(text),
                        "Enter an address such as 8.8.8.8, or leave it empty");
        // The second rule runs only if the first passes, so parsePort(text) returns a number
        // here. warnIf shows a yellow triangle and still allows validate() to return true.
        RXValueCheck<String> portCheck = validator.check(port.textProperty())
                .errorIf(text -> parsePort(text) == null, "Enter a port from 1 to 65535")
                .warnIf(text -> parsePort(text) < 1024, "Ports below 1024 need administrator rights");

        // hintCardVisible(false) puts messages in the icon tooltips. By default each icon is
        // centred on the top-right corner and extends outside the field. CENTER_RIGHT anchors
        // it at the midpoint of the right edge. The -14.0 horizontal offset then moves it left
        // by about one icon width at the default font size. This keeps the icon inside the
        // field so the grid needs no extra space. Increase the offset magnitude for larger icons.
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
            // validate() reveals all checks. It returns true if there are only warnings.
            if (validator.validate()) {
                result.setText("Settings applied (nothing was changed)");
            } else {
                result.setText("Fix the fields marked in red");
                // Focus the first field with an error.
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Press Apply: the port gets a warning that does not block. "
                + "Then try 192.168.1.300 or a port of 0, and point at an icon to read why.");
        hint.setWrapText(true);

        VBox page = new VBox(14.0, hint, grid, apply, result);
        page.setPadding(new Insets(24.0));

        // Place the page inside an RXOverlayPane so it can draw the icons, just as it draws hint cards.
        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 360.0));
        stage.setTitle("Validation - Icons only");
        stage.show();
    }

    @Override
    public void stop() {
        // Dispose of the feedback and validator to release their field and input listeners.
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

    // Returns null unless the text is an integer between 1 and 65535, inclusive.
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
