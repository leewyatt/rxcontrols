package io.github.leewyatt.rxcontrols.samples.sampler;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;

/**
 * The components related to the one on a page, in groups: a link, a few words on what sets
 * the component apart, and its badges in a column of their own, so they compare at a
 * glance. The similar ones start with the component of the page itself.
 */
final class SamplerRelatedCard extends GridPane {

    private static final double PREF_WIDTH_LIMIT = 600.0;
    private static final double GROUP_GAP = 10.0;
    private static final double BRIEF_MIN_WIDTH = 120.0;
    private static final double BRIEF_MAX_WIDTH = 310.0;

    private final List<SamplerEntry> entries;
    private final Consumer<SamplerEntry> open;

    SamplerRelatedCard(SamplerEntry page, List<SamplerEntry> entries, Consumer<SamplerEntry> open) {
        this.entries = entries;
        this.open = open;
        getStyleClass().add("related-card");
        ColumnConstraints names = new ColumnConstraints();
        names.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints briefs = new ColumnConstraints();
        briefs.setMinWidth(BRIEF_MIN_WIDTH);
        briefs.setHgrow(Priority.ALWAYS);
        ColumnConstraints badges = new ColumnConstraints();
        badges.setMinWidth(Region.USE_PREF_SIZE);
        getColumnConstraints().setAll(names, briefs, badges);

        for (Map.Entry<SamplerRelation, List<String>> group : SamplerRelations.of(page.key()).entrySet()) {
            Label heading = new Label(group.getKey().title());
            heading.getStyleClass().add("heading");
            if (getRowCount() > 0) {
                setMargin(heading, new Insets(GROUP_GAP, 0.0, 0.0, 0.0));
            }
            add(heading, 0, getRowCount(), 3, 1);
            List<SamplerEntry> rows = new ArrayList<>();
            if (group.getKey() == SamplerRelation.SIMILAR) {
                rows.add(page);
            }
            group.getValue().forEach(key -> rows.add(entry(key)));
            for (SamplerEntry row : rows) {
                addRow(row, row == page, row == rows.get(rows.size() - 1));
            }
        }
    }

    // Wider than this the card would cover the sidebar in a small window; the phrases wrap instead.
    @Override
    protected double computePrefWidth(double height) {
        return Math.min(PREF_WIDTH_LIMIT, super.computePrefWidth(height));
    }

    private SamplerEntry entry(String key) {
        return entries.stream().filter(entry -> entry.key().equals(key)).findFirst().orElseThrow();
    }

    private void addRow(SamplerEntry entry, boolean current, boolean last) {
        // One region behind the three cells draws the line and the fill of the row.
        Region background = new Region();
        background.getStyleClass().add("row");
        if (current) {
            background.getStyleClass().add("current");
        } else if (last) {
            background.getStyleClass().add("last");
        }
        Label brief = new Label(example(entry.key() + ".brief"));
        brief.getStyleClass().add("brief");
        brief.setWrapText(true);
        brief.setMaxWidth(BRIEF_MAX_WIDTH);
        brief.setMinHeight(Region.USE_PREF_SIZE);

        HBox badges = new HBox(4.0);
        badges.getStyleClass().add("badges");
        badges.setAlignment(Pos.CENTER_LEFT);
        for (SamplerBadge badge : entry.badges()) {
            // A group says what is required; a badge would repeat it.
            if (badge != SamplerBadge.OVERLAY_PANE) {
                badges.getChildren().add(badge.createLabel());
            }
        }
        int row = getRowCount();
        add(background, 0, row, 3, 1);
        add(name(entry, current), 0, row);
        if (badges.getChildren().isEmpty()) {
            add(brief, 1, row, 2, 1);
        } else {
            add(brief, 1, row);
            add(badges, 2, row);
        }
    }

    private Node name(SamplerEntry entry, boolean current) {
        if (current) {
            Label name = new Label(entry.name());
            name.getStyleClass().add("name");
            return name;
        }
        Hyperlink link = new Hyperlink(entry.name());
        link.getStyleClass().add("name");
        link.setOnAction(event -> open.accept(entry));
        return link;
    }
}
