package io.github.leewyatt.rxcontrols;

import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.util.StringConverter;

import java.util.List;
import java.util.function.Function;

/** Mounts the actual transfer skin and addresses controls by their public style classes. */
final class TransferTestSupport<T> {

    static final List<String> FIELDS = List.of("id", "name", "email", "phone", "dept", "city", "country", "created");
    static final List<String> ORDER = List.of("email", "name", "phone", "city", "dept");

    record Member(String id, String name, String team) {
    }

    static final List<Member> MEMBERS = List.of(
            new Member("01", "Alex", "Sales"), new Member("02", "Alex", "Design"),
            new Member("03", "Mei", "Design"), new Member("04", "Lin", "Design"),
            new Member("05", "Bo", "Sales"), new Member("06", "Sam", "Design"));
    static final List<String> ASSIGNED = List.of("05", "06");

    final RXTransferView<T, String> view;
    final RXListView<T> source;
    final RXListView<T> target;
    final RXTextField left;
    final RXTextField right;
    final CheckBox allSource;
    final CheckBox allTarget;
    final RXButton add;
    final RXButton remove;
    final RXButton addAll;
    final RXButton removeAll;
    final RXButton up;
    final RXButton down;
    final Label message;

    @SuppressWarnings("unchecked")
    TransferTestSupport(RXTransferView<T, String> view) {
        this.view = view;
        if (view.getScene() == null) {
            new Scene(new StackPane(view), 840, 510);
        }
        layout();
        source = (RXListView<T>) view.lookup(".source > .rx-list-view");
        target = (RXListView<T>) view.lookup(".target > .rx-list-view");
        left = (RXTextField) view.lookup(".source > .header > .rx-text-field");
        right = (RXTextField) view.lookup(".target > .header > .rx-text-field");
        allSource = (CheckBox) view.lookup(".source > .header > .heading > .check-box");
        allTarget = (CheckBox) view.lookup(".target > .header > .heading > .check-box");
        add = (RXButton) view.lookup(".add-button");
        remove = (RXButton) view.lookup(".remove-button");
        addAll = (RXButton) view.lookup(".add-all-button");
        removeAll = (RXButton) view.lookup(".remove-all-button");
        up = (RXButton) view.lookup(".target-order > .up-button");
        down = (RXButton) view.lookup(".target-order > .down-button");
        message = (Label) view.lookup(".container > .message");
    }

    void layout() {
        view.getScene().getRoot().applyCss();
        view.getScene().getRoot().layout();
    }

    static TransferTestSupport<String> fields() {
        var view = new RXTransferView<String, String>(Function.identity());
        view.setTargetReorderable(true);
        view.load(FIELDS, ORDER);
        return new TransferTestSupport<>(view);
    }

    static TransferTestSupport<Member> members() {
        var view = new RXTransferView<Member, String>(Member::id);
        view.setAddValidator(member -> !member.id().equals("03"));
        view.setRemoveValidator(member -> !member.id().equals("05"));
        view.setConverter(new StringConverter<>() {
            @Override
            public String toString(Member item) {
                return item.name() + " " + item.team();
            }

            @Override
            public Member fromString(String text) {
                throw new AssertionError();
            }
        });
        view.load(MEMBERS, ASSIGNED);
        return new TransferTestSupport<>(view);
    }
}
