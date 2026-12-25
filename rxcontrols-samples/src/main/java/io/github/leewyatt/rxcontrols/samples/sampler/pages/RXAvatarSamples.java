package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXBadge;
import io.github.leewyatt.rxcontrols.samples.support.SampleAuthor;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.image.Image;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.PORTRAIT;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.SHIBA;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.fixedWidth;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.text;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.MediaKit.wrapped;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.SampleImages.image;

/**
 * The RXAvatar page: an overlapping team stack, the image / initials / icon fallback,
 * sizes, rounded squares, a contact list with presence and a comment thread.
 */
public final class RXAvatarSamples {

    private RXAvatarSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXAvatar.description"),
                List.of(example("RXAvatar.usage1"),
                        example("RXAvatar.usage2")),
                List.of(
                        SampleCard.medium(example("RXAvatar.teamStack.title"),
                                example("RXAvatar.teamStack.hint"),
                                teamStack()),
                        SampleCard.medium(example("RXAvatar.sizes.title"),
                                example("RXAvatar.sizes.hint"),
                                sizes()),
                        SampleCard.large(example("RXAvatar.fallbacks.title"),
                                example("RXAvatar.fallbacks.hint"),
                                fallbacks()),
                        SampleCard.large(example("RXAvatar.roundedSquares.title"),
                                example("RXAvatar.roundedSquares.hint"),
                                squares()),
                        SampleCard.medium(example("RXAvatar.contacts.title"),
                                example("RXAvatar.contacts.hint"),
                                contacts()),
                        SampleCard.medium(example("RXAvatar.commentThread.title"),
                                example("RXAvatar.commentThread.hint"),
                                thread())),
                MediaKit.STYLESHEET);
    }

    // ==================== Team stack ====================

    private static Node teamStack() {
        HBox stack = new HBox(-12.0,
                ringed(photo(PORTRAIT, 48.0)),
                ringed(initials("LW", "teal", 48.0)),
                ringed(photo(SHIBA, 48.0)),
                ringed(initials("MK", "violet", 48.0)),
                ringed(initials("JS", "orange", 48.0)),
                ringed(initials("+5", "more", 48.0)));
        stack.setAlignment(Pos.CENTER);
        VBox box = new VBox(10.0, stack, text(ui("RXAvatar.designTeam10Members"), "muted"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private static Node ringed(RXAvatar avatar) {
        StackPane ring = new StackPane(avatar);
        ring.getStyleClass().add("avatar-ring");
        return ring;
    }

    // ==================== Fallbacks ====================

    private static Node fallbacks() {
        RXAvatar broken = new RXAvatar(new Image("file:/missing/lee-wyatt.png", true));
        broken.setText("LW");
        broken.getStyleClass().addAll("rose", fontClass(56.0));
        broken.setPrefSize(56.0, 56.0);
        RXAvatar icon = new RXAvatar();
        icon.setPrefSize(56.0, 56.0);
        HBox row = new HBox(22.0,
                labeled(photo(PORTRAIT, 56.0), ui("RXAvatar.image")),
                labeled(initials("LW", "indigo", 56.0), ui("RXAvatar.text")),
                labeled(broken, ui("RXAvatar.brokenLink")),
                labeled(icon, ui("RXAvatar.nothingSet")));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static Node labeled(Node node, String caption) {
        VBox box = new VBox(8.0, node, text(caption, "muted"));
        box.setAlignment(Pos.CENTER);
        return box;
    }

    // ==================== Sizes ====================

    private static Node sizes() {
        HBox row = new HBox(10.0, initials("LW", "sky", 24.0), initials("LW", "sky", 32.0),
                initials("LW", "sky", 40.0), initials("LW", "sky", 56.0), initials("LW", "sky", 64.0));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    // ==================== Rounded squares ====================

    private static Node squares() {
        HBox row = new HBox(16.0,
                labeled(square(initials("DS", "violet", 56.0), 14.0), ui("common.design")),
                labeled(square(initials("MK", "amber", 56.0), 14.0), ui("common.marketing")),
                labeled(square(photo(SHIBA, 56.0), 14.0), ui("RXAvatar.mascot")),
                labeled(square(photo(PORTRAIT, 56.0), 28.0), ui("RXAvatar.arc28")));
        row.setAlignment(Pos.CENTER);
        return row;
    }

    private static RXAvatar square(RXAvatar avatar, double arc) {
        avatar.setShapeType(RXAvatar.ShapeType.SQUARE);
        avatar.setArcWidth(arc);
        avatar.setArcHeight(arc);
        return avatar;
    }

    // ==================== Contacts ====================

    private static Node contacts() {
        VBox list = new VBox(12.0,
                contact(photo(PORTRAIT, 40.0), SampleAuthor.NAME, SampleAuthor.X_HANDLE, "success"),
                contact(initials("AN", "teal", 40.0), "Ana Novak", ui("common.productDesigner"), "warning"),
                contact(initials("TO", "pink", 40.0), "Tom Okafor", ui("RXAvatar.supportLead"), "info"));
        return fixedWidth(list, 230.0);
    }

    private static Node contact(RXAvatar avatar, String name, String detail, String status) {
        RXBadge badge = new RXBadge(avatar);
        badge.setVariant(RXBadge.Variant.DOT);
        badge.setOverlap(RXBadge.Overlap.CIRCULAR);
        badge.setPosition(RXBadge.Position.BOTTOM_END);
        badge.getStyleClass().addAll("presence", status);
        VBox names = new VBox(1.0, text(name, "copy-strong"), text(detail, "muted"));
        HBox row = new HBox(12.0, badge, names);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    // ==================== Comment thread ====================

    private static Node thread() {
        Node first = comment(photo(PORTRAIT, 32.0), SampleAuthor.NAME, ui("common.2H"),
                ui("RXAvatar.theNewPaletteReadsMuchBetter"));
        Node reply = comment(initials("AN", "teal", 28.0), "Ana Novak", ui("common.1H"),
                ui("RXAvatar.agreedShippingItWithTheNext"));
        VBox.setMargin(reply, new Insets(0, 0, 0, 42.0));
        VBox thread = new VBox(12.0, first, reply);
        return fixedWidth(thread, 260.0);
    }

    private static Node comment(RXAvatar avatar, String name, String age, String body) {
        HBox head = new HBox(6.0, text(name, "copy-strong"), text(age, "muted"));
        head.setAlignment(Pos.BASELINE_LEFT);
        VBox texts = new VBox(2.0, head, wrapped(body, "copy"));
        HBox row = new HBox(10.0, avatar, texts);
        row.setAlignment(Pos.TOP_LEFT);
        return row;
    }

    // ==================== Helpers ====================

    private static RXAvatar photo(String path, double size) {
        RXAvatar avatar = new RXAvatar(image(path));
        avatar.setPrefSize(size, size);
        return avatar;
    }

    private static RXAvatar initials(String value, String color, double size) {
        RXAvatar avatar = new RXAvatar();
        avatar.setText(value);
        avatar.getStyleClass().addAll(color, fontClass(size));
        avatar.setPrefSize(size, size);
        return avatar;
    }

    private static String fontClass(double size) {
        if (size < 30.0) {
            return "size-xs";
        }
        if (size < 38.0) {
            return "size-sm";
        }
        if (size < 46.0) {
            return "size-md";
        }
        if (size < 64.0) {
            return "size-lg";
        }
        return "size-xl";
    }
}
