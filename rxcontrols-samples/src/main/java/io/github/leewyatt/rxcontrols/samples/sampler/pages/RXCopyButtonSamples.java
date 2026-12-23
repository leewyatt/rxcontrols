package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXCopyButton;
import io.github.leewyatt.rxcontrols.animation.page.AnimBounce;
import io.github.leewyatt.rxcontrols.animation.page.AnimCube;
import io.github.leewyatt.rxcontrols.animation.page.AnimFade;
import io.github.leewyatt.rxcontrols.animation.page.AnimFlip;
import io.github.leewyatt.rxcontrols.animation.page.AnimSlide;
import io.github.leewyatt.rxcontrols.animation.page.AnimWipe;
import io.github.leewyatt.rxcontrols.animation.page.PageAnimation;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * The RXCopyButton page: a copy button on a code block, a choice of swap animations,
 * text and icon-only buttons, a value with an inline button, a success color and
 * copying several formats at once.
 */
public final class RXCopyButtonSamples {

    private static final String SNIPPET = "<dependency>\n"
            + "    <groupId>io.github.leewyatt</groupId>\n"
            + "    <artifactId>rxcontrols</artifactId>\n"
            + "</dependency>";

    private RXCopyButtonSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXCopyButton.description"),
                List.of(example("RXCopyButton.usage1"),
                        example("RXCopyButton.usage2")),
                List.of(
                        SampleCard.wide(example("RXCopyButton.codeBlock.title"),
                                example("RXCopyButton.codeBlock.hint"),
                                codeBlock()),
                        SampleCard.wide(example("RXCopyButton.animatedSwap.title"),
                                example("RXCopyButton.animatedSwap.hint"),
                                animated(ui("common.slide"), new AnimSlide(Orientation.VERTICAL)),
                                animated(ui("common.flip"), new AnimFlip(Orientation.HORIZONTAL)),
                                animated(ui("common.cube"), new AnimCube(Orientation.VERTICAL)),
                                animated(ui("common.bounce"), new AnimBounce(Orientation.VERTICAL)),
                                animated(ui("common.fade"), new AnimFade()),
                                animated(ui("common.wipe"), new AnimWipe())),
                        SampleCard.medium(example("RXCopyButton.textAndIcon.title"),
                                example("RXCopyButton.textAndIcon.hint"),
                                row(copy(ui("common.copyLink"), "https://example.com/r/42"), iconOnly("ORDER-20817"))),
                        SampleCard.medium(example("RXCopyButton.successColor.title"),
                                example("RXCopyButton.successColor.hint"),
                                success()),
                        SampleCard.medium(example("RXCopyButton.inlineWithAValue.title"),
                                example("RXCopyButton.inlineWithAValue.hint"),
                                inline()),
                        SampleCard.medium(example("RXCopyButton.severalFormats.title"),
                                example("RXCopyButton.severalFormats.hint"),
                                richCopy())),
                ButtonIcons.STYLESHEET);
    }

    private static Node row(Node... buttons) {
        HBox row = new HBox(10.0, buttons);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static RXCopyButton copy(String text, String content) {
        RXCopyButton button = new RXCopyButton(text);
        button.setContentFactory(() -> RXCopyButton.textContent(content));
        return button;
    }

    private static RXCopyButton iconOnly(String content) {
        RXCopyButton button = new RXCopyButton();
        button.setCopiedText(null);
        button.setContentFactory(() -> RXCopyButton.textContent(content));
        return button;
    }

    private static Node codeBlock() {
        Label code = new Label(SNIPPET);
        code.getStyleClass().add("code");
        RXCopyButton copy = iconOnly(SNIPPET);
        copy.getStyleClass().add("corner");
        StackPane block = new StackPane(code, copy);
        block.getStyleClass().add("code-block");
        StackPane.setAlignment(code, Pos.CENTER_LEFT);
        StackPane.setAlignment(copy, Pos.TOP_RIGHT);
        block.setPrefWidth(460.0);
        block.setMaxWidth(Region.USE_PREF_SIZE);
        return block;
    }

    private static Node success() {
        RXCopyButton button = copy(ui("RXCopyButton.copyApiKey"), "sk-live-51Hq8wXk");
        button.getStyleClass().add("success");
        button.setCopiedText(ui("RXCopyButton.keyCopied"));
        return button;
    }

    private static Node animated(String name, PageAnimation animation) {
        RXCopyButton button = copy(name, "SPRING-30");
        button.setCopiedText(ui("RXCopyButton.copied"));
        button.setAnimation(animation);
        button.setMinWidth(110.0);
        return button;
    }

    private static Node inline() {
        Label label = new Label(ui("common.order"));
        label.getStyleClass().add("result");
        Label number = new Label("#20817-KX");
        number.getStyleClass().add("order-number");
        HBox row = new HBox(6.0, label, number, iconOnly("20817-KX"));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node richCopy() {
        RXCopyButton button = new RXCopyButton(ui("RXCopyButton.copyAsTable"));
        button.setContentFactory(() -> {
            String plan = ui("RXCopyButton.plan");
            String price = ui("common.price");
            String amount = ui("RXCopyButton.proPrice");
            ClipboardContent content = RXCopyButton.textContent("%s\t%s\nPro\t%s".formatted(plan, price, amount));
            content.putHtml(("<table><tr><th>%s</th><th>%s</th></tr>"
                    + "<tr><td>Pro</td><td>%s</td></tr></table>").formatted(plan, price, amount));
            return content;
        });
        return button;
    }
}
