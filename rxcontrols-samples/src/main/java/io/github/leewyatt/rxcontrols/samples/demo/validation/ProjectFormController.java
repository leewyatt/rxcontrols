package io.github.leewyatt.rxcontrols.samples.demo.validation;

import io.github.leewyatt.rxcontrols.utils.validation.RXValidationFeedback;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidationMessage;
import io.github.leewyatt.rxcontrols.utils.validation.RXValidator;
import io.github.leewyatt.rxcontrols.utils.validation.RXValueCheck;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Objects;

/**
 * {@code project-form.fxml} 的控制器：为 FXML 里声明的 JavaFX 原生控件添加检查项，
 * 并用默认的提示卡和图标显示出来。
 *
 * <p>要点：校验器只认"值"，不认控件。只要控件有一个表示值的属性
 * （{@code textProperty()}、{@code valueProperty()}、{@code selectedProperty()}），
 * 就能用 {@code validator.check(...)} 检查它，原生控件和本库的控件写法完全一样。</p>
 */
public class ProjectFormController {

    private static final int TEAM_PLAN_SEATS = 20;

    @FXML
    private TextField name;
    @FXML
    private ComboBox<String> region;
    @FXML
    private DatePicker start;
    @FXML
    private Spinner<Integer> seats;
    @FXML
    private CheckBox terms;
    @FXML
    private Label result;

    // 一张表单一个校验器。它不依赖界面，可以在字段注入之前就创建好。
    private final RXValidator validator = new RXValidator();
    private RXValidationFeedback feedback;

    // FXMLLoader 注入完所有 @FXML 字段后调用这个方法，此时控件都已就绪，可以建检查项了。
    @FXML
    private void initialize() {
        // 文本框：值是 String，没有文字时是 ""。
        // rule(条件, "文字")：条件为 true 表示通过，否则报这条错误。规则按顺序执行，遇到第一个错误就停。
        RXValueCheck<String> nameCheck = validator.check(name.textProperty())
                .rule(text -> !text.isBlank(), "Enter a project name")
                .rule(text -> text.strip().length() <= 40, "Use at most 40 characters");
        // 下拉框：没选时 valueProperty() 是 null，Objects::nonNull 表示"必须选一项"。
        RXValueCheck<String> regionCheck = validator.check(region.valueProperty())
                .rule(Objects::nonNull, "Choose where the project's data is kept");
        // 日期选择器：值是 LocalDate，没选时是 null。
        // 第一条规则不通过时后面的就不运行了，所以后两条规则拿到的 date 一定不是 null，不用再判空。
        // 第三条用"拿到值、自己返回消息"的写法：周末时返回一条警告，否则返回 null（通过）。
        // 警告会显示出来（黄色），但不阻止提交。
        RXValueCheck<LocalDate> startCheck = validator.check(start.valueProperty())
                .rule(Objects::nonNull, "Pick a start date")
                .rule(date -> !date.isBefore(LocalDate.now()), "The start date cannot be in the past")
                .rule(date -> date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY
                        ? RXValidationMessage.warning("The project starts on a weekend") : null);
        // 数字微调框：值是 Integer。人数超过 20 只给警告，不拦着用户。
        RXValueCheck<Integer> seatsCheck = validator.check(seats.valueProperty())
                .rule(count -> count <= TEAM_PLAN_SEATS ? null
                        : RXValidationMessage.warning("More than " + TEAM_PLAN_SEATS + " seats needs a team plan"));
        // 复选框：值是 Boolean，勾选了才通过。
        RXValueCheck<Boolean> termsCheck = validator.check(terms.selectedProperty())
                .rule(Boolean::booleanValue, "Accept the service terms to continue");

        // show(检查项, 控件)：把检查项挂到控件上。控件出错时加红框、只有警告时加黄框，
        // 消息显示在跟随焦点的提示卡和控件右上角图标的 tooltip 里。
        // 用户在控件里停止输入一秒，或焦点离开控件时，它的消息才显示。
        feedback = new RXValidationFeedback()
                .show(nameCheck, name)
                .show(regionCheck, region)
                .show(startCheck, start)
                .show(seatsCheck, seats)
                .show(termsCheck, terms);
    }

    // FXML 里按钮的 onAction="#create" 调用这个方法。
    @FXML
    private void create() {
        // validate()：显示所有控件的消息，返回整张表单现在是否通过（警告不影响结果）。
        if (validator.validate()) {
            result.setText("Created " + name.getText().strip() + ". (Nothing was sent.)");
        } else {
            result.setText("");
            // 把焦点移到第一个有错误的控件。
            feedback.focusFirstBlocking(validator);
        }
    }

    /**
     * 停止观察表单：释放反馈（撤掉红框、图标和文字）和校验器（不再监听控件的值）。
     * 窗口关闭时调用。
     */
    public void dispose() {
        feedback.dispose();
        validator.dispose();
    }
}
