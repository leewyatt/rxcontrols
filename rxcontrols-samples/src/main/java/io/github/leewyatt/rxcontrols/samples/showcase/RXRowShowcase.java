package io.github.leewyatt.rxcontrols.samples.showcase;

import io.github.leewyatt.rxcontrols.RXImageView;
import io.github.leewyatt.rxcontrols.layout.RXBreakpoint;
import io.github.leewyatt.rxcontrols.layout.RXBreakpointProfile;
import io.github.leewyatt.rxcontrols.layout.RXCol;
import io.github.leewyatt.rxcontrols.layout.RXColSpec;
import io.github.leewyatt.rxcontrols.layout.RXRow;
import io.github.leewyatt.rxcontrols.samples.support.RXShowcaseApplication;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.image.Image;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.List;

/**
 * Showcase application for {@link RXRow} and {@link RXCol}.
 *
 * <p>Exercises the Row/Col layout surface: profile, columns, width, gutter,
 * row gap, justify, align, base span, offset, order, responsive order,
 * responsive hidden, and the structural layout animation. The preview keeps the row in a horizontally scrollable
 * viewport so breakpoint boundaries can be tested without resizing the window.</p>
 *
 * <p>For a compact standalone demo see {@link io.github.leewyatt.rxcontrols.samples.demo.RXRowDemo}.</p>
 */
public class RXRowShowcase extends RXShowcaseApplication {

    private static final double[] WIDTH_PRESETS = {
            360.0, 575.0, 576.0, 767.0, 768.0, 991.0, 992.0,
            1199.0, 1200.0, 1399.0, 1400.0, 1599.0, 1600.0, 1919.0, 1920.0
    };

    private RXRow row;
    private RXCol summaryCol;
    private RXCol imageCol;
    private RXCol regionCol;
    private RXCol shapeCol;
    private RXCol baseCol;
    private ProfilePreset profilePreset = ProfilePreset.ANT_DESIGN;
    private Slider baseSpanSlider;
    private Slider mdOffsetSlider;
    private Slider mdOrderSlider;
    private CheckBox hideImageLgBox;

    // ==================== Showcase wiring ====================

    @Override
    protected String title() {
        return "RXRow";
    }

    @Override
    protected String subtitle() {
        return "Container-width responsive Row and Col layout";
    }

    @Override
    protected String windowTitle() {
        return "RXRow Showcase";
    }

    @Override
    protected double sceneWidth() {
        return 1180.0;
    }

    @Override
    protected double sceneHeight() {
        return 740.0;
    }

    @Override
    protected double controlPaneWidth() {
        return 450.0;
    }

    @Override
    protected String stylesheetPath() {
        return getClass().getResource("rx-row-showcase.css").toExternalForm();
    }

    @Override
    protected Node createPreview() {
        row = new RXRow();
        row.getStyleClass().add("showcase-row");
        row.setPadding(new Insets(16.0));
        row.setGutter(16.0);
        row.setRowGap(16.0);
        row.setPrefWidth(768.0);
        row.setMinWidth(Region.USE_PREF_SIZE);
        row.setMaxWidth(Region.USE_PREF_SIZE);

        summaryCol = createCol("Summary", createStatusButton("Open"));
        imageCol = createCol("Image", createImageView());
        regionCol = createCol("Region", createRegionBlock());
        shapeCol = createCol("Shape", createShape());
        baseCol = createCol("Base span", createStatusButton("Base"));
        row.getChildren().addAll(summaryCol, imageCol, regionCol, shapeCol, baseCol);
        applyProfileSpecs(true);

        StackPane rowFrame = new StackPane(row);
        rowFrame.getStyleClass().add("row-frame");
        rowFrame.setAlignment(Pos.TOP_LEFT);
        rowFrame.setMinWidth(Region.USE_PREF_SIZE);
        rowFrame.setMaxWidth(Region.USE_PREF_SIZE);

        ScrollPane scroll = new ScrollPane(rowFrame);
        scroll.getStyleClass().add("row-scroll");
        scroll.setFitToWidth(false);
        scroll.setFitToHeight(false);
        scroll.setPrefViewportWidth(660.0);
        scroll.setPrefViewportHeight(430.0);

        Label activeLabel = new Label();
        activeLabel.getStyleClass().add("status-label");
        activeLabel.textProperty().bind(Bindings.createStringBinding(() -> {
            RXBreakpoint breakpoint = row.getActiveBreakpoint();
            if (breakpoint == null) {
                return "breakpoint ?";
            }
            return breakpoint.cssName() + " >= "
                    + Math.round(row.getBreakpointProfile().minWidthOf(breakpoint));
        }, row.activeBreakpointProperty()));

        Label widthLabel = new Label();
        widthLabel.getStyleClass().add("status-label");
        widthLabel.textProperty().bind(Bindings.format("row %.0f px", row.prefWidthProperty()));

        HBox status = new HBox(8.0, activeLabel, widthLabel);
        status.getStyleClass().add("status-strip");
        status.setAlignment(Pos.CENTER_LEFT);

        VBox preview = new VBox(12.0, status, scroll);
        preview.getStyleClass().add("responsive-preview");
        preview.setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        return preview;
    }

    @Override
    protected List<Section> createSections() {
        return List.of(
                section("Profile", buildProfileGrid()),
                section("Row", buildRowGrid()),
                section("Animation", buildAnimationControls()),
                section("Base span card", buildBaseSpanControls()),
                section("Image card", buildImageControls()),
                section("Shape card", buildShapeControls()));
    }

    // ==================== Sections ====================

    private Node buildProfileGrid() {
        ComboBox<ProfilePreset> profileBox = new ComboBox<>();
        profileBox.getItems().setAll(ProfilePreset.values());
        profileBox.setValue(profilePreset);
        profileBox.setMaxWidth(Double.MAX_VALUE);

        Slider columnsSlider = createSlider(4.0, 24.0, profilePreset.columnCount());
        configureIntegerSlider(columnsSlider);
        columnsSlider.setMajorTickUnit(4.0);
        columnsSlider.valueProperty().addListener((obs, oldV, newV) -> {
            row.setColumnCount(newV.intValue());
            configureMdOffsetSlider();
            applyProfileSpecs(false);
            syncBaseSpanSlider();
        });
        Label columnsValue = createValueLabel(columnsSlider, "%.0f");

        Slider widthSlider = createSlider(320.0, 1920.0, row.getPrefWidth());
        widthSlider.setMajorTickUnit(400.0);
        widthSlider.setShowTickMarks(true);
        row.prefWidthProperty().bind(widthSlider.valueProperty());
        Label widthValue = createValueLabel(widthSlider, "%.0f px");

        profileBox.valueProperty().addListener((obs, oldPreset, newPreset) -> {
            if (newPreset == null) {
                return;
            }
            profilePreset = newPreset;
            row.setBreakpointProfile(newPreset.profile());
            columnsSlider.setValue(newPreset.columnCount());
            applyProfileSpecs(true);
            syncBaseSpanSlider();
            syncBaseSpanValue();
            configureMdOffsetSlider();
        });

        Label activeValue = new Label();
        activeValue.getStyleClass().add("value-label");
        activeValue.setMinWidth(VALUE_LABEL_MIN_WIDTH);
        activeValue.setAlignment(Pos.CENTER_RIGHT);
        activeValue.textProperty().bind(Bindings.createStringBinding(() -> {
            RXBreakpoint breakpoint = row.getActiveBreakpoint();
            return breakpoint == null ? "" : breakpoint.cssName();
        }, row.activeBreakpointProperty()));

        FlowPane presetButtons = new FlowPane(6.0, 6.0);
        presetButtons.setAlignment(Pos.CENTER_LEFT);
        for (double preset : WIDTH_PRESETS) {
            Button button = new Button(String.format("%.0f", preset));
            button.setOnAction(e -> widthSlider.setValue(preset));
            presetButtons.getChildren().add(button);
        }

        return createGrid(
                row("Profile", profileBox),
                row("Columns", columnsSlider, columnsValue),
                row("Width", widthSlider, widthValue),
                row("Active", activeValue),
                row("Presets", presetButtons));
    }

    private Node buildRowGrid() {
        Slider gutterSlider = createSlider(0.0, 48.0, row.getGutter());
        row.gutterProperty().bind(gutterSlider.valueProperty());
        Label gutterValue = createValueLabel(gutterSlider, "%.0f px");

        Slider rowGapSlider = createSlider(0.0, 48.0, row.getRowGap());
        row.rowGapProperty().bind(rowGapSlider.valueProperty());
        Label rowGapValue = createValueLabel(rowGapSlider, "%.0f px");

        ComboBox<RXRow.Justify> justifyBox = new ComboBox<>();
        justifyBox.getItems().setAll(RXRow.Justify.values());
        justifyBox.setValue(row.getJustify());
        justifyBox.setMaxWidth(Double.MAX_VALUE);
        row.justifyProperty().bind(justifyBox.valueProperty());

        ComboBox<RXRow.Align> alignBox = new ComboBox<>();
        alignBox.getItems().setAll(RXRow.Align.values());
        alignBox.setValue(row.getAlign());
        alignBox.setMaxWidth(Double.MAX_VALUE);
        row.alignProperty().bind(alignBox.valueProperty());

        return createGrid(
                row("Gutter", gutterSlider, gutterValue),
                row("Row gap", rowGapSlider, rowGapValue),
                row("Justify", justifyBox),
                row("Align", alignBox));
    }

    private Node buildAnimationControls() {
        CheckBox animatedBox = new CheckBox("Animate structural changes");
        animatedBox.setSelected(row.isAnimated());
        row.animatedProperty().bind(animatedBox.selectedProperty());

        Slider durationSlider = createSlider(0.0, 1000.0, row.getAnimationDuration().toMillis());
        durationSlider.valueProperty().addListener((obs, oldV, newV) ->
                row.setAnimationDuration(Duration.millis(newV.doubleValue())));
        Label durationValue = createValueLabel(durationSlider, "%.0f ms");

        Label hint = createHint("Breakpoint, span, offset, order and justify changes glide, and "
                + "hidden cards fade out in place; resizing within a breakpoint, gutter and row gap "
                + "apply immediately.");
        return new VBox(10.0,
                createGrid(row(animatedBox), row("Duration", durationSlider, durationValue)),
                hint);
    }

    private Node buildBaseSpanControls() {
        baseSpanSlider = createSlider(0.0, row.getColumnCount(), baseCol.getSpan());
        configureIntegerSlider(baseSpanSlider);
        baseSpanSlider.valueProperty().addListener((obs, oldV, newV) ->
                baseCol.setSpan(newV.intValue()));
        Label baseSpanValue = createValueLabel(baseSpanSlider, "%.0f");

        Label hint = createHint("");
        hint.textProperty().bind(Bindings.createStringBinding(
                () -> "Each card in the preview is one RXCol. Sets how many of the row's "
                        + row.getColumnCount() + " grid columns the \"Base span\" card occupies. "
                        + "That card has no breakpoint specs, so "
                        + "the value applies at every width; 0 hides the card and frees its "
                        + "slot. A card that no longer fits on the current line wraps to the next.",
                row.columnCountProperty()));

        return new VBox(10.0,
                createGrid(row("Span", baseSpanSlider, baseSpanValue)),
                hint);
    }

    private Node buildImageControls() {
        hideImageLgBox = new CheckBox("Hide image at lg and wider");
        hideImageLgBox.selectedProperty().addListener((obs, oldV, selected) ->
                updateImageLgSpec());

        Label hint = createHint("");
        hint.textProperty().bind(Bindings.createStringBinding(
                () -> "lg is " + breakpointRangeText(RXBreakpoint.LG) + " for this profile. "
                        + "Checked, the Image card's lg spec sets hidden, and wider "
                        + "breakpoints inherit it: the card is removed from the layout and the "
                        + "following cards move up into its slot. Narrower widths still show it.",
                row.breakpointProfileProperty()));

        return new VBox(10.0, createGrid(row(hideImageLgBox)), hint);
    }

    private Node buildShapeControls() {
        Slider shapeOrderSlider = createSlider(-2.0, 2.0, shapeCol.getOrder());
        configureIntegerSlider(shapeOrderSlider);
        shapeOrderSlider.valueProperty().addListener((obs, oldV, newV) -> {
            shapeCol.setOrder(newV.intValue());
            updateShapeLgSpec();
        });
        Label shapeOrderValue = createValueLabel(shapeOrderSlider, "%.0f");

        Label orderHint = createHint("Each card shows its effective order; lower values "
                + "lay out first and the other cards stay at 0. This slider sets the Shape "
                + "card's base order, which applies at every width unless the md values "
                + "below override it.");

        mdOffsetSlider = createSlider(0.0, mdOffsetMax(), 0.0);
        configureIntegerSlider(mdOffsetSlider);
        mdOffsetSlider.valueProperty().addListener((obs, oldV, newV) -> updateShapeMdSpec());
        Label mdOffsetValue = createValueLabel(mdOffsetSlider, "%.0f");

        mdOrderSlider = createSlider(-2.0, 2.0, 0.0);
        configureIntegerSlider(mdOrderSlider);
        mdOrderSlider.valueProperty().addListener((obs, oldV, newV) -> updateShapeMdSpec());
        Label mdOrderValue = createValueLabel(mdOrderSlider, "%.0f");

        Node mdGrid = createGrid(
                row("md offset", mdOffsetSlider, mdOffsetValue),
                row("md order", mdOrderSlider, mdOrderValue));
        mdGrid.visibleProperty().bind(Bindings.createBooleanBinding(
                () -> row.getActiveBreakpoint() == RXBreakpoint.MD,
                row.activeBreakpointProperty()));
        mdGrid.managedProperty().bind(mdGrid.visibleProperty());

        Label mdHint = createHint("");
        mdHint.textProperty().bind(Bindings.createStringBinding(
                () -> "md is " + breakpointRangeText(RXBreakpoint.MD) + " for this profile. The md controls appear "
                        + "only in that range and override Shape's offset and order there; "
                        + "md order 0 keeps the base order.",
                row.breakpointProfileProperty()));

        return new VBox(10.0,
                createGrid(row("Base order", shapeOrderSlider, shapeOrderValue)),
                orderHint,
                mdGrid,
                mdHint);
    }

    // ==================== Preview helpers ====================

    private RXCol createCol(String title, Node body) {
        RXCol col = new RXCol();
        col.getChildren().add(createTile(title, body, col));
        return col;
    }

    private Node createTile(String title, Node body, RXCol owner) {
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("tile-title");

        Label orderLabel = new Label();
        orderLabel.getStyleClass().add("order-label");
        orderLabel.textProperty().bind(Bindings.createStringBinding(
                () -> "order " + resolveEffectiveOrder(owner),
                row.activeBreakpointProperty(),
                row.breakpointProfileProperty(),
                owner.orderProperty(),
                owner.xsProperty(),
                owner.smProperty(),
                owner.mdProperty(),
                owner.lgProperty(),
                owner.xlProperty(),
                owner.xxlProperty(),
                owner.xxxlProperty()));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(8.0, titleLabel, spacer, orderLabel);
        header.getStyleClass().add("tile-header");

        StackPane bodyPane = new StackPane(body);
        bodyPane.getStyleClass().add("tile-body");

        VBox tile = new VBox(8.0, header, bodyPane);
        tile.getStyleClass().add("tile");
        VBox.setVgrow(bodyPane, Priority.ALWAYS);
        // Tiles compress to whatever width their column gets, so the tile always shows the
        // column itself: labels ellipsize and content wider than the column is clipped.
        header.setMinWidth(0.0);
        bodyPane.setMinWidth(0.0);
        tile.setMinWidth(0.0);
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(tile.widthProperty());
        clip.heightProperty().bind(tile.heightProperty());
        tile.setClip(clip);
        return tile;
    }

    private Node createStatusButton(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("status-button");
        return button;
    }

    private Node createImageView() {
        Image image = new Image(getClass().getResource("/images/scenery/2.png").toExternalForm(), true);
        RXImageView imageView = new RXImageView(image);
        imageView.setPrefSize(200.0, 110.0);
        imageView.setImageRadius(8.0);
        return imageView;
    }

    private Node createRegionBlock() {
        Region region = new Region();
        region.getStyleClass().add("bar-region");
        region.setPrefSize(200.0, 96.0);
        return region;
    }

    private Label createHint(String text) {
        Label hint = new Label(text);
        hint.getStyleClass().add("hint");
        hint.setWrapText(true);
        hint.setMinHeight(Region.USE_PREF_SIZE);
        return hint;
    }

    private Node createShape() {
        Circle circle = new Circle(36.0, Color.web("#4f8cff"));
        circle.setStroke(Color.web("#173b76"));
        circle.setStrokeWidth(3.0);
        return circle;
    }

    // ==================== Responsive spec helpers ====================

    private void applyProfileSpecs(boolean resetBaseSpan) {
        int full = row.getColumnCount();
        int half = Math.max(1, full / 2);
        int third = Math.max(1, full / 3);
        int quarter = Math.max(1, full / 4);

        summaryCol.setXs(RXColSpec.of(full));
        summaryCol.setSm(RXColSpec.of(half));
        summaryCol.setMd(RXColSpec.of(third));
        summaryCol.setLg(RXColSpec.of(quarter));

        imageCol.setXs(RXColSpec.of(full));
        imageCol.setSm(RXColSpec.of(half));
        imageCol.setMd(RXColSpec.of(third));
        updateImageLgSpec();

        regionCol.setXs(RXColSpec.of(full));
        regionCol.setSm(RXColSpec.of(full));
        regionCol.setMd(RXColSpec.of(third));
        regionCol.setLg(RXColSpec.of(half));

        shapeCol.setXs(RXColSpec.of(full));
        shapeCol.setSm(RXColSpec.of(half, 0));
        updateShapeMdSpec();
        updateShapeLgSpec();

        if (resetBaseSpan) {
            baseCol.setSpan(quarter);
        }
    }

    private void updateImageLgSpec() {
        if (imageCol == null) {
            return;
        }
        int quarter = Math.max(1, row.getColumnCount() / 4);
        boolean hideImage = hideImageLgBox != null && hideImageLgBox.isSelected();
        imageCol.setLg(RXColSpec.builder()
                .span(quarter)
                .hidden(hideImage)
                .build());
    }

    private void updateShapeMdSpec() {
        if (shapeCol == null) {
            return;
        }
        int third = Math.max(1, row.getColumnCount() / 3);
        int offset = mdOffsetSlider == null ? 0 : (int) Math.round(mdOffsetSlider.getValue());
        int order = mdOrderSlider == null ? 0 : (int) Math.round(mdOrderSlider.getValue());
        RXColSpec.Builder md = RXColSpec.builder()
                .span(third)
                .offset(offset);
        // An unset md order inherits the base order; writing 0 would pin it and mask the base slider.
        if (order != 0) {
            md.order(order);
        }
        shapeCol.setMd(md.build());
    }

    private void updateShapeLgSpec() {
        if (shapeCol == null) {
            return;
        }
        // lg restates the base offset and order so the md overrides stay inside the md range
        // instead of cascading to every wider breakpoint.
        int quarter = Math.max(1, row.getColumnCount() / 4);
        shapeCol.setLg(RXColSpec.builder()
                .span(quarter)
                .offset(0)
                .order(shapeCol.getOrder())
                .build());
    }

    private String breakpointRangeText(RXBreakpoint breakpoint) {
        RXBreakpointProfile profile = row.getBreakpointProfile();
        List<RXBreakpoint> breakpoints = profile.getBreakpoints();
        int index = breakpoints.indexOf(breakpoint);
        if (index < 0) {
            return "not defined";
        }
        long min = Math.round(profile.minWidthOf(breakpoint));
        if (index == breakpoints.size() - 1) {
            return min + " px and wider";
        }
        long nextMin = Math.round(profile.minWidthOf(breakpoints.get(index + 1)));
        return min + "–" + (nextMin - 1) + " px";
    }

    private int resolveEffectiveOrder(RXCol col) {
        int order = col.getOrder();
        RXBreakpoint active = row.getActiveBreakpoint();
        if (active == null) {
            return order;
        }
        RXBreakpointProfile profile = row.getBreakpointProfile();
        double activeMinWidth = profile.minWidthOf(active);
        for (RXBreakpoint breakpoint : profile.getBreakpoints()) {
            if (profile.minWidthOf(breakpoint) > activeMinWidth) {
                break;
            }
            RXColSpec spec = specFor(col, breakpoint);
            if (spec != null && spec.getOrder() != null) {
                order = spec.getOrder();
            }
        }
        return order;
    }

    private RXColSpec specFor(RXCol col, RXBreakpoint breakpoint) {
        return switch (breakpoint) {
            case XS -> col.getXs();
            case SM -> col.getSm();
            case MD -> col.getMd();
            case LG -> col.getLg();
            case XL -> col.getXl();
            case XXL -> col.getXxl();
            case XXXL -> col.getXxxl();
        };
    }

    private void syncBaseSpanSlider() {
        if (baseSpanSlider == null) {
            return;
        }
        baseSpanSlider.setMax(row.getColumnCount());
        if (baseSpanSlider.getValue() > baseSpanSlider.getMax()) {
            baseSpanSlider.setValue(baseSpanSlider.getMax());
        }
    }

    private void syncBaseSpanValue() {
        if (baseSpanSlider != null) {
            baseSpanSlider.setValue(baseCol.getSpan());
        }
    }

    private void configureMdOffsetSlider() {
        if (mdOffsetSlider == null) {
            return;
        }
        mdOffsetSlider.setMax(mdOffsetMax());
        if (mdOffsetSlider.getValue() > mdOffsetSlider.getMax()) {
            mdOffsetSlider.setValue(mdOffsetSlider.getMax());
        }
    }

    private void configureIntegerSlider(Slider slider) {
        slider.setSnapToTicks(true);
        slider.setMajorTickUnit(1.0);
        slider.setMinorTickCount(0);
        slider.setShowTickMarks(true);
    }

    private double mdOffsetMax() {
        return Math.max(0.0, row.getColumnCount() / 6.0);
    }

    /**
     * Launches the showcase.
     *
     * @param args command-line arguments
     */
    public static void main(String[] args) {
        launch(args);
    }

    private enum ProfilePreset {
        ANT_DESIGN("Ant Design 24", RXBreakpointProfile.ANT_DESIGN),
        ELEMENT("Element 24", RXBreakpointProfile.ELEMENT),
        BOOTSTRAP("Bootstrap 12", RXBreakpointProfile.BOOTSTRAP);

        private final String text;
        private final RXBreakpointProfile profile;

        ProfilePreset(String text, RXBreakpointProfile profile) {
            this.text = text;
            this.profile = profile;
        }

        private RXBreakpointProfile profile() {
            return profile;
        }

        private int columnCount() {
            return profile.getColumnCount();
        }

        @Override
        public String toString() {
            return text;
        }
    }
}
