package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXBorderBeam;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXRibbonBadge;
import io.github.leewyatt.rxcontrols.RXSwitchButton;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Paint;
import javafx.scene.paint.Stop;
import javafx.util.Duration;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.AMBER;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.LIME;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.ORANGE;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.PINK;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.ROSE;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.SKY;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.TEAL;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.VIOLET;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.fixedWidth;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.iconBadge;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.plain;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.solid;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.spacer;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MotionKit.wrapped;
/**
 * The RXBorderBeam page: a highlighted pricing plan, a deployment card whose beams run
 * while the job runs, a "what's new" panel with a counterclockwise beam, a panel that
 * lights up on hover and search fields that glow while focused.
 */
public final class RXBorderBeamSamples {

    private static final double PLAN_WIDTH = 160.0;

    private RXBorderBeamSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXBorderBeam.description"),
                List.of(
                        SampleCard.wide(example("RXBorderBeam.highlightedPlan.title"),
                                example("RXBorderBeam.highlightedPlan.hint"),
                                plans()),
                        SampleCard.medium(example("RXBorderBeam.runningJob.title"),
                                example("RXBorderBeam.runningJob.hint"),
                                deploy()),
                        SampleCard.medium(example("RXBorderBeam.whatSNew.title"),
                                example("RXBorderBeam.whatSNew.hint"),
                                news()),
                        SampleCard.medium(example("RXBorderBeam.hoverToLightUp.title"),
                                example("RXBorderBeam.hoverToLightUp.hint"),
                                hover()),
                        SampleCard.medium(example("RXBorderBeam.focusedField.title"),
                                example("RXBorderBeam.focusedField.hint"),
                                fields())),
                MotionKit.STYLESHEET);
    }

    // ==================== Highlighted plan ====================

    private static Node plans() {
        RXBorderBeam starter = planBeam(
                plan(ui("common.starter"), 0, ui("RXBorderBeam.forTryingThingsOut"), "sky",
                        List.of(ui("RXBorderBeam.3Projects"), ui("RXBorderBeam.personalCalendar"),
                                ui("RXBorderBeam.communityHelp")), false),
                gradient(SKY, TEAL));
        starter.activeProperty().bind(starter.hoverProperty());

        RXBorderBeam pro = planBeam(
                plan(ui("common.pro"), 12, ui("RXBorderBeam.forGrowingTeams"), "violet",
                        List.of(ui("RXBorderBeam.unlimitedProjects"), ui("RXBorderBeam.sharedCalendars"),
                                ui("RXBorderBeam.prioritySupport")), true),
                gradient(VIOLET, PINK));
        pro.cycleDurationProperty().bind(Bindings.when(pro.hoverProperty())
                .then(Duration.seconds(4.5))
                .otherwise(RXBorderBeam.DEFAULT_CYCLE_DURATION));

        // The ribbon lies over the card instead of in it, so the three plans line up inside.
        RXRibbonBadge recommended = new RXRibbonBadge(pro, ui("common.hot"));
        recommended.setRibbonOffset(15);
        recommended.getStyleClass().add("recommended");

        RXBorderBeam business = planBeam(
                plan(ui("common.business"), 29, ui("RXBorderBeam.forWholeCompanies"), "teal",
                        List.of(ui("RXBorderBeam.everythingInPro"), ui("RXBorderBeam.singleSignOn"), ui("RXBorderBeam.auditLog")), false),
                gradient(TEAL, LIME));
        business.activeProperty().bind(business.hoverProperty());

        HBox row = new HBox(14.0, starter, recommended, business);
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static RXBorderBeam planBeam(Node content, Paint fill) {
        RXBorderBeam beam = new RXBorderBeam(content);
        beam.setBeamFill(fill);
        beam.setBeamCount(2);
        beam.setLineWidth(2.0);
        beam.setBeamSize(140.0);
        return beam;
    }

    private static Node plan(String name, int price, String audience, String color, List<String> features,
                             boolean recommended) {
        VBox plan = new VBox(6.0);
        plan.getStyleClass().add("plan");
        HBox amount = new HBox(4.0, text(ui("common.dollarAmount").formatted(price), "price"), text(ui("common.perMonth"), "muted"));
        amount.setAlignment(Pos.BASELINE_LEFT);
        plan.getChildren().addAll(text(name, "plan-name", color), amount, wrapped(audience, "muted"));
        for (String feature : features) {
            HBox line = new HBox(6.0, icon("check-icon", color), wrapped(feature, "copy"));
            line.setAlignment(Pos.CENTER_LEFT);
            plan.getChildren().add(line);
        }
        RXButton choose = recommended ? solid(ui("RXBorderBeam.choosePro"), "violet") : plain(ui("RXBorderBeam.choose"));
        choose.setMaxWidth(Double.MAX_VALUE);
        plan.getChildren().addAll(spacer(), choose);
        plan.setPrefWidth(PLAN_WIDTH);
        return plan;
    }

    // ==================== Focused field ====================

    private static Node fields() {
        VBox box = new VBox(14.0,
                field(ui("RXBorderBeam.searchFiles"), "search-icon", TEAL),
                field(ui("RXBorderBeam.askTheAssistant"), "spark-icon", VIOLET));
        return fixedWidth(box, 240.0);
    }

    private static Node field(String prompt, String iconClass, Color color) {
        TextField input = new TextField();
        input.setPromptText(prompt);
        HBox.setHgrow(input, Priority.ALWAYS);
        HBox line = new HBox(8.0, icon(iconClass), input);
        line.setAlignment(Pos.CENTER_LEFT);
        line.getStyleClass().add("field-box");

        RXBorderBeam beam = new RXBorderBeam(line);
        beam.setBeamFill(color);
        beam.setBeamSize(35);
        beam.setLineWidth(1.5);
        beam.activeProperty().bind(input.focusedProperty());
        return beam;
    }

    // ==================== What's new ====================

    private static Node news() {
        HBox head = new HBox(10.0, iconBadge("gift-icon", "orange"), text(ui("RXBorderBeam.whatSNewIn42"), "copy-strong"));
        head.setAlignment(Pos.CENTER_LEFT);
        VBox panel = new VBox(head);
        panel.getStyleClass().add("feature-panel");

        RXBorderBeam beam = new RXBorderBeam(panel);
        beam.setBeamFill(gradient(ORANGE, AMBER));
        beam.setReverse(true);
        beam.setCycleDuration(Duration.seconds(10.0));
        beam.setLineWidth(2.0);
        beam.setBeamSize(60.0);
        return fixedWidth(beam, 250.0);
    }

    // ==================== Hover ====================

    private static Node hover() {
        HBox head = new HBox(10.0, iconBadge("touch-icon", "rose"), text(ui("RXBorderBeam.hoverOverMe"), "copy-strong"));
        head.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(head);
        card.getStyleClass().add("feature-panel");

        RXBorderBeam beam = new RXBorderBeam(card);
        beam.setBeamFill(gradient(ROSE, AMBER));
        beam.setBeamSize(60.0);
        beam.setLineWidth(2.0);
        beam.activeProperty().bind(beam.hoverProperty());
        return fixedWidth(beam, 250.0);
    }

    // ==================== Running job ====================

    private static Node deploy() {
        Label status = text(ui("RXBorderBeam.deployingV24"), "muted");
        RXSwitchButton running = new RXSwitchButton();
        running.setSelected(true);
        running.selectedProperty().addListener((obs, old, on) ->
                status.setText(on ? ui("RXBorderBeam.deployingV24") : ui("common.paused")));

        HBox head = new HBox(10.0, iconBadge("upload-icon", "lime"),
                new VBox(2.0, text("api-gateway", "copy-strong"), status), spacer(), running);
        head.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(head);
        card.getStyleClass().add("feature-panel");

        RXBorderBeam beam = new RXBorderBeam(card);
        beam.setBeamFill(gradient(LIME, TEAL));
        beam.setBeamCount(3);
        beam.setBeamSize(60.0);
        beam.setLineWidth(2.0);
        beam.setCycleDuration(Duration.seconds(2.0));
        beam.activeProperty().bind(running.selectedProperty());
        beam.setMaxWidth(Region.USE_PREF_SIZE);
        return fixedWidth(beam, 250.0);
    }

    // ==================== Helpers ====================

    private static Paint gradient(Color from, Color to) {
        return new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE, new Stop(0, from), new Stop(1, to));
    }
}
