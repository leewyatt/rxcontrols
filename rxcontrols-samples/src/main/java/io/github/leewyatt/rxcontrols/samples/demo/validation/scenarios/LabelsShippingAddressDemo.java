package io.github.leewyatt.rxcontrols.samples.demo.validation.scenarios;

import io.github.leewyatt.rxcontrols.RXOverlayPane;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 每个字段下方一个消息 Label：收货地址表单，错误写在所属字段的正下方，和大多数网页表单一样。
 *
 * <p>另外两个要点：</p>
 * <ul>
 *   <li>邮编的格式取决于选的国家，所以邮编的检查项用 {@code dependsOn} 同时监听国家：
 *       换了国家，邮编马上按新国家的格式重新检查；</li>
 *   <li>街道地址里写了邮政信箱（PO Box）只给警告，不阻止提交。</li>
 * </ul>
 */
public class LabelsShippingAddressDemo extends Application {

    private static final Pattern PO_BOX = Pattern.compile("\\bP\\.?\\s*O\\.?\\s*Box\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern FIVE_DIGITS = Pattern.compile("\\d{5}");
    private static final Pattern CANADIAN = Pattern.compile("[A-Za-z]\\d[A-Za-z] ?\\d[A-Za-z]\\d");

    private RXValidator validator;
    private RXValidationFeedback feedback;

    @Override
    public void start(Stage stage) {
        TextField name = new TextField();
        TextField street = new TextField();
        TextField city = new TextField();
        ComboBox<String> country = new ComboBox<>();
        country.getItems().addAll("Canada", "France", "Germany", "United States");
        country.setPromptText("Choose a country");
        country.setMaxWidth(Double.MAX_VALUE);
        TextField postalCode = new TextField();

        // 每个字段一个空的 Label，放在字段正下方，消息由反馈写进去。
        Label nameMessage = new Label();
        Label streetMessage = new Label();
        Label cityMessage = new Label();
        Label countryMessage = new Label();
        Label postalCodeMessage = new Label();

        validator = new RXValidator();
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter the name of the person who receives the parcel");
        // 第二条规则自己返回消息：找到 PO Box 时返回一条警告，否则返回 null（通过）。
        // 警告写进 Label 时用警告色，不阻止提交。
        RXValueCheck<String> streetCheck = validator.check(street.textProperty())
                .rule(text -> !text.isBlank(), "Enter a street address")
                .rule(text -> PO_BOX.matcher(text).find()
                        ? RXValidationMessage.warning("Couriers do not deliver to a PO box; this parcel goes by post")
                        : null);
        RXValueCheck<String> cityCheck = validator.check(city.textProperty())
                .rule(text -> !text.isBlank(), "Enter a city");
        // 下拉框没选时值是 null，Objects::nonNull 表示"必须选一项"。
        RXValueCheck<String> countryCheck = validator.check(country.valueProperty())
                .rule(Objects::nonNull, "Choose a country");
        // 邮编的检查项监听的是邮编文字，dependsOn 再加上国家：国家一变，规则也重新运行。
        // 第二条规则把判断交给 postalCodeProblem，它按国家返回错误或 null。
        RXValueCheck<String> postalCodeCheck = validator.check(postalCode.textProperty())
                .dependsOn(country.valueProperty())
                .rule(text -> !text.isBlank(), "Enter a postal code")
                .rule(text -> postalCodeProblem(country.getValue(), text.strip()));

        // show(检查项, 字段, Label)：这个字段的消息写进指定的 Label，一条消息一行，
        // 不再使用提示卡和图标。没有消息时 Label 是空的。
        // Label 会得到和字段一样的标记，主题按标记给文字上色：错误红色，警告用警告色
        // （前提是 Label 在本库的容器里，这里是 RXOverlayPane）。
        feedback = new RXValidationFeedback()
                .show(nameCheck, name, nameMessage)
                .show(streetCheck, street, streetMessage)
                .show(cityCheck, city, cityMessage)
                .show(countryCheck, country, countryMessage)
                .show(postalCodeCheck, postalCode, postalCodeMessage);

        Label result = new Label();
        Button proceed = new Button("Continue to payment");
        proceed.setDefaultButton(true);
        proceed.setOnAction(event -> {
            // validate()：揭示所有检查项（每个 Label 都写上当前的消息），返回是否通过。
            if (validator.validate()) {
                result.setText("Address saved (nothing was sent)");
            } else {
                result.setText("");
                // 焦点移到第一个有错误的字段。
                feedback.focusFirstBlocking(validator);
            }
        });

        Label hint = new Label("Press Continue to payment with empty fields, or try \"PO Box 12\" as the street "
                + "and a postal code of the wrong shape for the country.");
        hint.setWrapText(true);

        VBox page = new VBox(10.0, hint,
                new VBox(4.0, new Label("Full name"), name, nameMessage),
                new VBox(4.0, new Label("Street address"), street, streetMessage),
                new VBox(4.0, new Label("City"), city, cityMessage),
                new VBox(4.0, new Label("Country"), country, countryMessage),
                new VBox(4.0, new Label("Postal code"), postalCode, postalCodeMessage),
                proceed, result);
        page.setPadding(new Insets(24.0));

        stage.setScene(new Scene(new RXOverlayPane(page), 420.0, 640.0));
        stage.setTitle("Validation - Labels under the fields");
        stage.show();
    }

    @Override
    public void stop() {
        // 释放反馈（清空 Label、撤掉红框）和校验器。
        feedback.dispose();
        validator.dispose();
    }

    // 按国家检查邮编的格式，不对时返回错误，对了返回 null。
    // 还没选国家时返回 null：国家字段自己会报 "Choose a country"，邮编这里不重复报错。
    private static RXValidationMessage postalCodeProblem(String country, String code) {
        if (country == null) {
            return null;
        }
        if (country.equals("Canada")) {
            return CANADIAN.matcher(code).matches() ? null : RXValidationMessage.error("Enter a code such as K1A 0B1");
        }
        if (country.equals("United States")) {
            return FIVE_DIGITS.matcher(code).matches() ? null : RXValidationMessage.error("Enter a 5-digit ZIP code");
        }
        return FIVE_DIGITS.matcher(code).matches() ? null : RXValidationMessage.error("Enter a 5-digit postal code");
    }

    public static void main(String[] args) {
        launch(args);
    }
}
