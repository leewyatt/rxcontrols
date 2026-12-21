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

/** Shows project members in a horizontal layout and a meeting agenda in a vertical layout. */
public final class RXTransferViewSamples {

    private record Member(String id, String name, String department) {
    }

    private static final List<Member> DIRECTORY = List.of(
            new Member("01", "Alex", "Sales"),
            new Member("02", "Alex", "Design"),
            new Member("03", "Mei", "Design"),
            new Member("04", "Lin", "Design"),
            new Member("05", "Bo", "Sales"),
            new Member("06", "Sam", "Design"));

    private RXTransferViewSamples() {
    }

    /** @return the project membership and meeting agenda examples */
    public static SampleContent create() {
        return new SampleContent(
                "Move items between two lists and reorder each list independently.",
                List.of("Use two lists when people need to compare available and assigned items.",
                        "Use a select box for a compact form that does not need independent ordering."),
                List.of(
                        SampleCard.canvas("Project members",
                                "Search by name or department. Clear a list's search to reorder it.",
                                projectMembers()),
                        SampleCard.wide("Vertical layout",
                                "Use the middle arrows to move any topic into or out of the agenda. "
                                        + "Use the arrows beside each list to reorder it.",
                                meetingAgenda())),
                null);
    }

    private static Node projectMembers() {
        RXTransferView<Member, String> view = new RXTransferView<>(Member::id);
        view.setSourceHeaderText("Available people");
        view.setTargetHeaderText("Project members");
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
        view.setSearchPromptText("Name or department");
        view.load(DIRECTORY, List.of("05", "06"));

        Label result = new Label();
        result.textProperty().bind(Bindings.createStringBinding(
                () -> "Assigned IDs   " + String.join(", ", view.getTargetKeys()), view.targetKeysProperty()));
        result.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(result, Priority.ALWAYS);
        RXCheckBox showReorderButtons = new RXCheckBox("Show reorder buttons");
        showReorderButtons.setSelected(true);
        view.sourceReorderableProperty().bind(showReorderButtons.selectedProperty());
        view.targetReorderableProperty().bind(showReorderButtons.selectedProperty());
        HBox header = new HBox(16, result, showReorderButtons);
        header.setAlignment(Pos.CENTER_LEFT);
        Label instructions = new Label("Use the middle arrows to move selected people between lists. "
                + "The optional outer arrows change their order.");
        instructions.setWrapText(true);
        VBox example = new VBox(14, header, instructions, view);
        VBox.setVgrow(view, Priority.ALWAYS);
        return example;
    }

    private static Node meetingAgenda() {
        RXTransferView<String, String> view = new RXTransferView<>(Function.identity());
        view.setOrientation(Orientation.VERTICAL);
        view.setSourceHeaderText("Available topics");
        view.setTargetHeaderText("Meeting agenda");
        view.setSearchable(false);
        view.load(List.of("Project updates", "Customer feedback", "Design review",
                        "Release plan", "Budget", "Next steps"),
                List.of("Project updates", "Release plan", "Next steps"));
        return view;
    }
}
