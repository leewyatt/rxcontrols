package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXCheckBox;
import io.github.leewyatt.rxcontrols.RXTransferView;
import javafx.beans.binding.Bindings;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/** Shows project members in a horizontal layout and a meeting agenda in a vertical layout. */
public final class RXTransferViewSamples {

    private record Member(String id, String name, String department) {
    }

    private RXTransferViewSamples() {
    }

    /** @return the project membership and meeting agenda examples */
    public static SampleContent create() {
        return new SampleContent(
                example("RXTransferView.description"),
                List.of(example("RXTransferView.usage1"),
                        example("RXTransferView.usage2")),
                List.of(
                        SampleCard.canvas(example("RXTransferView.projectMembers.title"),
                                example("RXTransferView.projectMembers.hint"),
                                projectMembers()),
                        SampleCard.wide(example("RXTransferView.verticalLayout.title"),
                                example("RXTransferView.verticalLayout.hint"),
                                meetingAgenda())),
                null);
    }

    private static Node projectMembers() {
        List<Member> directory = List.of(
                new Member("01", "Alex", ui("common.sales")),
                new Member("02", "Alex", ui("common.design")),
                new Member("03", "Mei", ui("common.design")),
                new Member("04", "Lin", ui("common.design")),
                new Member("05", "Bo", ui("common.sales")),
                new Member("06", "Sam", ui("common.design")));
        RXTransferView<Member, String> view = new RXTransferView<>(Member::id);
        view.setSourceHeaderText(ui("RXTransferView.availablePeople"));
        view.setTargetHeaderText(ui("RXTransferView.projectMembers"));
        view.setConverter(new StringConverter<>() {
            @Override
            public String toString(Member member) {
                return member.id() + " · " + member.name() + " / " + member.department();
            }

            @Override
            public Member fromString(String text) {
                throw new UnsupportedOperationException();
            }
        });
        view.setFilterFactory(query -> {
            String term = query.toLowerCase(Locale.ROOT);
            return member -> member.name().toLowerCase(Locale.ROOT).contains(term)
                    || member.department().toLowerCase(Locale.ROOT).contains(term);
        });
        view.setSearchPromptText(ui("RXTransferView.nameOrDepartment"));
        view.load(directory, List.of("05", "06"));

        Label result = new Label();
        result.textProperty().bind(Bindings.createStringBinding(
                () -> ui("RXTransferView.assignedIds").formatted(String.join(", ", view.getTargetKeys())),
                view.targetKeysProperty()));
        result.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(result, Priority.ALWAYS);
        RXCheckBox showReorderButtons = new RXCheckBox(ui("RXTransferView.showReorderButtons"));
        showReorderButtons.setSelected(true);
        view.sourceReorderableProperty().bind(showReorderButtons.selectedProperty());
        view.targetReorderableProperty().bind(showReorderButtons.selectedProperty());
        HBox header = new HBox(16, result, showReorderButtons);
        header.setAlignment(Pos.CENTER_LEFT);
        Label instructions = new Label(ui("RXTransferView.useTheMiddleArrowsToMove"));
        instructions.setWrapText(true);
        VBox example = new VBox(14, header, instructions, view);
        VBox.setVgrow(view, Priority.ALWAYS);
        return example;
    }

    private static Node meetingAgenda() {
        RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
        view.setOrientation(Orientation.VERTICAL);
        view.setSourceHeaderText(ui("RXTransferView.availableTopics"));
        view.setTargetHeaderText(ui("RXTransferView.meetingAgenda"));
        view.setSearchable(false);
        view.load(List.of(ui("RXTransferView.projectUpdates"), ui("RXTransferView.customerFeedback"), ui("common.designReview"),
                        ui("RXTransferView.releasePlan"), ui("RXTransferView.budget"), ui("RXTransferView.nextSteps")),
                List.of(ui("RXTransferView.projectUpdates"), ui("RXTransferView.releasePlan"), ui("RXTransferView.nextSteps")));
        return view;
    }
}
