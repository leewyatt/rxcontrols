package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXTransferView;
import javafx.beans.binding.Bindings;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.util.List;
import java.util.Locale;

/** Assigns project members with different rules for adding and returning people. */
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
    private static final List<String> ORIGINAL = List.of("05", "06");
    private static final String INELIGIBLE = "03";
    private static final String OWNER = "05";

    private RXTransferViewSamples() {
    }

    /** @return a project assignment example with a live list of assigned IDs */
    public static SampleContent create() {
        RXTransferView<Member, String> view = new RXTransferView<>(Member::id);
        view.setSourceHeaderText("Available people");
        view.setTargetHeaderText("Project members");
        view.setSourceReorderable(false);
        view.setTargetReorderable(false);
        view.setAddValidator(member -> !member.id().equals(INELIGIBLE));
        view.setRemoveValidator(member -> !member.id().equals(OWNER));
        view.setConverter(new StringConverter<>() {
            @Override
            public String toString(Member member) {
                String role = switch (member.id()) {
                    case INELIGIBLE -> " · On leave";
                    case OWNER -> " · Project owner";
                    default -> "";
                };
                return member.id() + " · " + member.name() + " / " + member.department() + role;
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
        view.load(DIRECTORY, ORIGINAL);

        Label result = new Label();
        result.textProperty().bind(Bindings.createStringBinding(
                () -> "Assigned IDs   " + String.join(", ", view.getTargetKeys()), view.targetKeysProperty()));
        RXButton reset = new RXButton("Reset");
        reset.setOnAction(event -> view.load(DIRECTORY, ORIGINAL));
        HBox header = new HBox(16, result, reset);
        header.setAlignment(Pos.CENTER_LEFT);
        Label instructions = new Label("Search Sales in Project members. Mark Alex from Sales in Available people, "
                + "then search Design there. Check the header box and use the single right arrow.");
        instructions.setWrapText(true);
        VBox example = new VBox(14, header, instructions, view);
        VBox.setVgrow(view, Priority.ALWAYS);
        return new SampleContent(
                "Move people between two searchable lists and keep the assigned IDs in one ordered result.",
                List.of("Use two lists when people need to compare available and assigned items.",
                        "Use a select box for a compact form that does not need independent ordering."),
                List.of(SampleCard.canvas("Project members",
                        "Only 02 and 04 are added. Clear the Sales filter to see them, "
                                + "then return everyone eligible. Bo stays as the project owner.", example)), null);
    }
}
