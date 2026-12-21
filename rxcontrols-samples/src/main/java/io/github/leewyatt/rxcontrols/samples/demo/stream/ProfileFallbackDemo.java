package io.github.leewyatt.rxcontrols.samples.demo.stream;

import io.github.leewyatt.rxcontrols.RXAvatar;
import io.github.leewyatt.rxcontrols.RXButton;
import io.github.leewyatt.rxcontrols.RXTextField;
import io.github.leewyatt.rxcontrols.RXTextView;
import io.github.leewyatt.rxcontrols.utils.stream.RXStreams;
import io.github.leewyatt.rxcontrols.utils.stream.RXSubscription;
import javafx.application.Application;
import javafx.event.ActionEvent;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * A profile lookup that never breaks. {@code onErrorReturn} replaces a failed lookup with a fallback profile, so
 * the card shows a placeholder instead of an error, and the next lookup works as usual.
 */
public class ProfileFallbackDemo extends Application {

    private static final Profile FALLBACK = new Profile("?", "Unknown user", "Profile unavailable",
            "This profile could not be loaded. Other names still work.");
    private static final Map<String, Profile> PROFILES = Map.of(
            "alice", new Profile("AM", "Alice Martin", "Product designer",
                    "Draws interfaces on paper first and in JavaFX second."),
            "bob", new Profile("BC", "Bob Chen", "Backend engineer",
                    "Keeps the servers fast and the logs quiet."),
            "carla", new Profile("CD", "Carla Diaz", "Release manager",
                    "Ships on Thursdays, never on Fridays."));

    private record Profile(String initials, String name, String role, String bio) {
    }

    private RXSubscription subscription = RXSubscription.EMPTY;

    @Override
    public void start(Stage primaryStage) {
        RXTextField userField = new RXTextField("alice");
        userField.setPromptText("User name");
        HBox.setHgrow(userField, Priority.ALWAYS);
        RXButton loadButton = new RXButton("Load profile");
        HBox lookupBar = new HBox(8.0, userField, loadButton);
        lookupBar.setAlignment(Pos.CENTER_LEFT);

        RXAvatar avatar = new RXAvatar();
        avatar.setPrefSize(48.0, 48.0);
        Label nameLabel = new Label();
        nameLabel.getStyleClass().add("title");
        Label roleLabel = new Label();
        roleLabel.getStyleClass().add("hint");
        HBox identity = new HBox(12.0, avatar, new VBox(2.0, nameLabel, roleLabel));
        identity.setAlignment(Pos.CENTER_LEFT);
        RXTextView bioView = new RXTextView();
        VBox card = new VBox(identity, bioView);
        card.getStyleClass().add("result-card");

        Label statusLabel = new Label();
        statusLabel.getStyleClass().add("hint");

        subscription = RXStreams.merge(
                        RXStreams.events(loadButton, ActionEvent.ACTION),
                        RXStreams.events(userField, ActionEvent.ACTION))
                .map(event -> userField.getText().trim())
                .startWith(userField.getText().trim())
                .doOnNext(user -> statusLabel.setText("Loading \"" + user + "\"..."))
                .switchMapAsync(ProfileFallbackDemo::loadProfile)
                .onErrorReturn(FALLBACK)
                .subscribe(profile -> {
                    avatar.setText(profile.initials());
                    nameLabel.setText(profile.name());
                    roleLabel.setText(profile.role());
                    bioView.setText(profile.bio());
                    statusLabel.setText(profile == FALLBACK ? "The lookup failed; showing the fallback" : "Loaded");
                });

        VBox root = new VBox(DemoSupport.header("Fallback on failure",
                "Try alice, bob or carla. An empty name or a name that contains \"error\" fails on purpose; "
                        + "the card then shows the fallback, and the next lookup works as usual."),
                lookupBar, card, statusLabel);
        root.getStyleClass().add("stream-demo");

        primaryStage.setScene(DemoSupport.scene(root, 460.0, 360.0));
        primaryStage.setTitle("RXStreams - Fallback");
        primaryStage.show();
    }

    private static CompletableFuture<Profile> loadProfile(String user) {
        return CompletableFuture.supplyAsync(() -> {
            DemoSupport.sleep(300, 600);
            String key = user.toLowerCase(Locale.ROOT);
            if (key.isEmpty() || key.contains("error")) {
                throw new IllegalStateException("No profile for \"" + user + "\"");
            }
            Profile known = PROFILES.get(key);
            if (known != null) {
                return known;
            }
            String name = Character.toUpperCase(user.charAt(0)) + user.substring(1);
            return new Profile(name.substring(0, 1), name, "Member", name + " has not written a bio yet.");
        });
    }

    @Override
    public void stop() {
        subscription.unsubscribe();
    }

    /**
     * Launches the demo.
     *
     * @param args the command line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }
}
