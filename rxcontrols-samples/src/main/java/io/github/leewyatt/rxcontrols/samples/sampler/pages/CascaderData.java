package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXCascaderItem;
import io.github.leewyatt.rxcontrols.RXCascaderPath;
import javafx.animation.PauseTransition;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import static io.github.leewyatt.rxcontrols.samples.sampler.Messages.ui;

/**
 * Option trees shared by the RXCascader and RXCascaderView pages, and a loader that
 * answers after a short delay as a server would.
 */
final class CascaderData {

    private static final Duration LOAD_DELAY = Duration.millis(700.0);

    private static final List<String> PEOPLE = List.of(
            "Lee Wyatt", "Mia Chen", "Sam Ortega", "Ada Brooks", "Hana Sato", "Ravi Patel", "Omar Haddad");

    private CascaderData() {
    }

    // Keep to countries, capitals and large cities; leave out any place whose status is disputed.
    // A city whose state would only repeat its name sits directly under its country.
    static List<RXCascaderItem<String>> places() {
        return List.of(
                branch("United States",
                        branch("California", leaves("San Francisco", "Los Angeles", "San Diego")),
                        branch("New York", leaves("New York City", "Buffalo", "Albany")),
                        branch("Washington", leaves("Seattle", "Spokane", "Tacoma"))),
                branch("Canada",
                        branch("Ontario", leaves("Toronto", "Ottawa")),
                        branch("British Columbia", leaves("Vancouver", "Victoria"))),
                branch("China",
                        leaf("Beijing"),
                        leaf("Shanghai"),
                        branch("Guangdong", leaves("Guangzhou", "Shenzhen")),
                        branch("Zhejiang", leaves("Hangzhou", "Ningbo"))),
                branch("Germany",
                        leaf("Berlin"),
                        leaf("Hamburg"),
                        branch("Bavaria", leaves("Munich", "Nuremberg"))),
                branch("India",
                        leaf("New Delhi"),
                        branch("Maharashtra", leaves("Mumbai", "Pune")),
                        branch("Karnataka", leaves("Bengaluru", "Mysuru"))),
                branch("Japan",
                        branch("Kanto", leaves("Tokyo", "Yokohama")),
                        branch("Kansai", leaves("Osaka", "Kyoto", "Kobe"))));
    }

    static List<RXCascaderItem<String>> categories() {
        return List.of(
                branch(ui("common.electronics"),
                        branch(ui("CascaderData.computers"), leaves(ui("common.laptops"), ui("CascaderData.desktops"),
                                ui("CascaderData.monitors"), ui("CascaderData.keyboards"))),
                        branch(ui("common.phones"), leaves(ui("CascaderData.smartphones"), ui("CascaderData.cases"),
                                ui("CascaderData.chargers"))),
                        branch(ui("common.audio"), leaves(ui("common.headphones"), ui("common.speakers")))),
                branch(ui("CascaderData.home"),
                        branch(ui("common.kitchen"), leaves(ui("CascaderData.cookware"), ui("CascaderData.knives"),
                                ui("CascaderData.coffeeMakers"))),
                        branch(ui("CascaderData.furniture"), leaves(ui("CascaderData.chairs"), ui("CascaderData.desks"),
                                ui("CascaderData.shelves")))),
                branch(ui("common.sports"),
                        branch(ui("common.cycling"), leaves(ui("CascaderData.bikes"), ui("CascaderData.helmets"), ui("common.lights"))),
                        branch(ui("common.running"), leaves(ui("CascaderData.shoes"), ui("CascaderData.watches")))));
    }

    static List<RXCascaderItem<String>> regions() {
        return List.of(
                branch(ui("common.europe"), leaves("France", "Germany", "Italy", "Spain", "Netherlands")),
                branch(ui("common.asia"), leaves("China", "India", "Japan", "Singapore", "South Korea")),
                branch(ui("CascaderData.americas"), leaves("United States", "Canada", "Brazil", "Mexico")),
                branch(ui("common.oceania"), leaves("Australia", "New Zealand")));
    }

    /**
     * Departments whose teams and people load on demand.
     */
    static List<RXCascaderItem<String>> departments() {
        List<RXCascaderItem<String>> items = new ArrayList<>();
        for (String name : List.of(ui("common.engineering"), ui("common.design"), ui("common.sales"), ui("common.support"))) {
            items.add(new RXCascaderItem<>(name));
        }
        return items;
    }

    static CompletionStage<List<RXCascaderItem<String>>> loadChildren(RXCascaderItem<String> item) {
        Map<String, List<String>> teams = Map.of(
                ui("common.engineering"), List.of(ui("common.platform"), ui("CascaderData.mobile"), ui("CascaderData.web")),
                ui("common.design"), List.of(ui("common.brand"), ui("common.product"), ui("common.research")),
                ui("common.sales"), List.of(ui("common.europe"), ui("CascaderData.americas"), ui("common.asia")),
                ui("common.support"), List.of(ui("CascaderData.tier1"), ui("CascaderData.tier2"), ui("common.billing")));
        List<RXCascaderItem<String>> children = new ArrayList<>();
        if (item.getParent() == null) {
            for (String team : teams.get(item.getValue())) {
                children.add(new RXCascaderItem<>(team));
            }
        } else {
            int offset = Math.floorMod(item.getValue().hashCode(), PEOPLE.size());
            for (int i = 0; i < 3; i++) {
                RXCascaderItem<String> leaf = new RXCascaderItem<>(PEOPLE.get((offset + i) % PEOPLE.size()));
                leaf.setLeafHint(true);
                children.add(leaf);
            }
        }
        CompletableFuture<List<RXCascaderItem<String>>> future = new CompletableFuture<>();
        PauseTransition delay = new PauseTransition(LOAD_DELAY);
        delay.setOnFinished(event -> future.complete(children));
        delay.play();
        return future;
    }

    static String last(RXCascaderPath<String> path) {
        List<String> values = path.getValues();
        return values.isEmpty() ? "" : values.get(values.size() - 1);
    }

    @SafeVarargs
    static RXCascaderItem<String> branch(String value, RXCascaderItem<String>... children) {
        RXCascaderItem<String> item = new RXCascaderItem<>(value);
        item.getChildren().setAll(children);
        return item;
    }

    static RXCascaderItem<String> leaf(String value) {
        return new RXCascaderItem<>(value);
    }

    @SuppressWarnings("unchecked")
    static RXCascaderItem<String>[] leaves(String... values) {
        RXCascaderItem<String>[] items = new RXCascaderItem[values.length];
        for (int i = 0; i < values.length; i++) {
            items[i] = leaf(values[i]);
        }
        return items;
    }

    static RXCascaderItem<String> find(List<RXCascaderItem<String>> items, String value) {
        for (RXCascaderItem<String> item : items) {
            if (value.equals(item.getValue())) {
                return item;
            }
            RXCascaderItem<String> found = find(item.getChildren(), value);
            if (found != null) {
                return found;
            }
        }
        return null;
    }
}
