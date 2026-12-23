package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXCascaderItem;
import io.github.leewyatt.rxcontrols.RXCascaderPath;
import io.github.leewyatt.rxcontrols.RXCascaderView;
import javafx.beans.binding.Bindings;
import javafx.collections.ListChangeListener;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.count;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.example;
import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.CascaderData.find;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.CascaderData.last;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.icon;
import static io.github.leewyatt.rxcontrols.samples.sampler.pages.DataViewKit.text;

/**
 * The RXCascaderView page: a category browser on the page, regions checked with a live
 * summary, people loaded level by level, and dense rows with a disabled branch.
 */
public final class RXCascaderViewSamples {

    private RXCascaderViewSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                example("RXCascaderView.description"),
                List.of(example("RXCascaderView.usage1"),
                        example("RXCascaderView.usage2")),
                List.of(
                        SampleCard.wide(example("RXCascaderView.categoryBrowser.title"),
                                example("RXCascaderView.categoryBrowser.hint"),
                                browser()),
                        SampleCard.wide(example("RXCascaderView.checkRegions.title"),
                                example("RXCascaderView.checkRegions.hint"),
                                regions()),
                        SampleCard.large(example("RXCascaderView.lazyLoading.title"),
                                example("RXCascaderView.lazyLoading.hint"),
                                lazy()),
                        SampleCard.large(example("RXCascaderView.denseRows.title"),
                                example("RXCascaderView.denseRows.hint"),
                                dense())),
                DataViewKit.STYLESHEET);
    }

    // ==================== Category browser ====================

    private static Node browser() {
        RXCascaderView<String> view = new RXCascaderView<>();
        view.getRootItems().setAll(CascaderData.categories());
        view.select(find(view.getRootItems(), ui("common.laptops")));
        view.revealSelectedPath();

        Label result = text("", "body");
        result.textProperty().bind(Bindings.createStringBinding(() -> {
            RXCascaderPath<String> path = view.getSelectedPath();
            return path == null ? ui("RXCascaderView.pickACategory")
                    : ui("RXCascaderView.showPath").formatted(String.join(" › ", path.getValues()));
        }, view.selectedPathProperty()));
        HBox summary = new HBox(8.0, icon("tag-icon"), result);
        summary.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(12.0, view, summary);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    // ==================== Check regions ====================

    private static Node regions() {
        RXCascaderView<String> view = new RXCascaderView<>();
        view.setSelectionMode(SelectionMode.MULTIPLE);
        view.setPrefColumnWidth(160.0);
        view.getRootItems().setAll(CascaderData.regions());
        RXCascaderItem<String> europe = find(view.getRootItems(), ui("common.europe"));
        view.seedChecked(List.of(find(view.getRootItems(), "France"), find(view.getRootItems(), "Italy"),
                find(view.getRootItems(), ui("common.oceania"))));
        view.expand(europe);

        Label selectionCount = text("", "name");
        Runnable refresh = () -> {
            int size = view.getCheckedPaths().size();
            selectionCount.setText(size == 0 ? ui("RXCascaderView.noCountriesChecked")
                    : count("RXCascaderView.countriesChecked", size));
        };
        view.getCheckedPaths().addListener((ListChangeListener<RXCascaderPath<String>>) change -> refresh.run());
        refresh.run();
        VBox box = new VBox(12.0, view, selectionCount);
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }

    // ==================== Lazy loading ====================

    private static Node lazy() {
        RXCascaderView<String> view = new RXCascaderView<>();
        view.setPrefColumnWidth(136.0);
        view.setChildrenLoader(CascaderData::loadChildren);
        view.getRootItems().setAll(CascaderData.departments());
        Label picked = text("", "hint");
        picked.textProperty().bind(Bindings.createStringBinding(() -> {
            RXCascaderPath<String> path = view.getSelectedPath();
            return path == null ? ui("RXCascaderView.openADepartmentToLoadIts")
                    : ui("RXCascaderView.picked").formatted(last(path));
        }, view.selectedPathProperty()));
        view.setMaxWidth(Region.USE_PREF_SIZE);
        VBox box = new VBox(12.0, view, picked);
        box.setMaxWidth(Region.USE_PREF_SIZE);
        return box;
    }

    // ==================== Dense rows ====================

    private static Node dense() {
        RXCascaderView<String> view = new RXCascaderView<>();
        view.getStyleClass().add("dense");
        view.setFixedCellSize(26.0);
        view.setPrefColumnWidth(130.0);
        view.setVisibleRowCount(9);
        view.getRootItems().setAll(CascaderData.places());
        find(view.getRootItems(), "Canada").setDisable(true);
        view.expand(find(view.getRootItems(), "United States"));
        return view;
    }
}
