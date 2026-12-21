package io.github.leewyatt.rxcontrols.samples.sampler.pages;

import io.github.leewyatt.rxcontrols.RXPagination;
import io.github.leewyatt.rxcontrols.RXPagination.DisplayMode;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.text.NumberFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static io.github.leewyatt.rxcontrols.samples.sampler.pages.NavKit.text;

/**
 * Standalone pagination bars showing the three display modes, optional parts, localized
 * labels and two different views of the same paging model.
 */
public final class RXPaginationSamples {

    private static final int TOTAL_ITEMS = 120;
    private static final int START_PAGE = 5;

    private RXPaginationSamples() {
    }

    /**
     * Builds the page content.
     *
     * @return the content
     */
    public static SampleContent create() {
        return new SampleContent(
                "Pick a numbered button, step through pages with the arrows or type a page number.",
                List.of("Use RXPagination on its own when your application manages the content. "
                                + "Several bars can share one RXPaginationModel.",
                        "Use RXPagedPane to connect the bar to a view and handle remote loading, empty results "
                                + "and errors."),
                List.of(
                        SampleCard.large("Numbered pages",
                                "The default bar shows page buttons and arrows. The total, page size selector "
                                        + "and jump field are optional.",
                                pagination(TOTAL_ITEMS, 1)),
                        SampleCard.large("Pages at both ends",
                                "Set boundaryCount to 2 to keep the first two and last two pages visible "
                                        + "as you move through the middle.",
                                boundaryPages()),
                        SampleCard.medium("Compact",
                                "Use the arrows to turn pages. The page number is read-only.",
                                compact(DisplayMode.COMPACT)),
                        SampleCard.medium("Editable compact",
                                "Type a page number. Enter confirms it and Escape discards the edit.",
                                compact(DisplayMode.COMPACT_EDITABLE)),
                        SampleCard.large("Page size selector",
                                "Switch to 20 items per page. Item 41 moves from page 5 to page 3.",
                                pageSizeSelector()),
                        SampleCard.large("Page jumper",
                                "Enter a page number. Try 99 to jump to the last page.",
                                pageJumper()),
                        SampleCard.wide("Localized labels",
                                "Switch languages to compare number formats, page size labels and jump field placement.",
                                localized()),
                        SampleCard.wide("Two bars, one model",
                                "Change the page size above or edit the page below. Both bars follow the same model. "
                                        + "The lower bar uses totalTextFactory to show the current item range.",
                                sharedModel())),
                NavKit.STYLESHEET);
    }

    // ==================== Display modes and optional parts ====================

    private static RXPagination pagination(int totalItems, int page) {
        RXPagination bar = new RXPagination();
        bar.getModel().setTotalItems(totalItems);
        bar.getModel().setCurrentPageIndex(page - 1);
        return bar;
    }

    private static RXPagination boundaryPages() {
        RXPagination bar = pagination(240, 12);
        bar.setBoundaryCount(2);
        return bar;
    }

    private static RXPagination compact(DisplayMode mode) {
        RXPagination bar = pagination(TOTAL_ITEMS, START_PAGE);
        bar.setDisplayMode(mode);
        return bar;
    }

    private static RXPagination pageSizeSelector() {
        RXPagination bar = pagination(TOTAL_ITEMS, START_PAGE);
        bar.setSiblingCount(0);
        bar.getPageSizeOptions().setAll(5, 10, 20, 40);
        bar.setPageSizeSelectorVisible(true);
        return bar;
    }

    private static RXPagination pageJumper() {
        RXPagination bar = pagination(TOTAL_ITEMS, START_PAGE);
        bar.setSiblingCount(0);
        bar.setPageJumperVisible(true);
        return bar;
    }

    private static Node sharedModel() {
        RXPagination top = pagination(117, START_PAGE);
        top.setPageSizeSelectorVisible(true);

        RXPagination bottom = new RXPagination(top.getModel());
        bottom.setDisplayMode(DisplayMode.COMPACT_EDITABLE);
        bottom.setTotalVisible(true);
        bottom.setTotalTextFactory(range -> range.from() + "–" + range.to() + " of " + range.total());
        return column(top, bottom);
    }

    private static VBox column(Node... items) {
        VBox column = new VBox(16.0, items);
        column.setAlignment(Pos.CENTER);
        column.setFillWidth(false);
        return column;
    }

    // ==================== Localized labels ====================

    private static Node localized() {
        RXPagination bar = pagination(1234, START_PAGE);
        bar.setDisplayMode(DisplayMode.COMPACT);
        bar.setTotalVisible(true);
        bar.setPageSizeSelectorVisible(true);
        bar.setPageJumperVisible(true);

        Map<String, PageTexts> translations = translations();
        ComboBox<String> language = new ComboBox<>();
        language.getItems().add("System default");
        language.getItems().addAll(translations.keySet());
        language.setVisibleRowCount(language.getItems().size());
        language.getSelectionModel().selectFirst();
        language.valueProperty().addListener((observable, oldValue, value) -> applyTexts(bar, translations.get(value)));

        Label label = text("Language", "muted");
        label.setLabelFor(language);
        HBox picker = new HBox(10.0, label, language);
        picker.setAlignment(Pos.CENTER);
        return column(picker, bar);
    }

    // The built-in defaults follow the JVM locale. Override just this bar so the other cards keep theirs.
    private static void applyTexts(RXPagination bar, PageTexts texts) {
        if (texts == null) {
            bar.setPreviousButtonText(null);
            bar.setNextButtonText(null);
            bar.setPageJumperText(null);
            bar.setPageFieldAccessibleText(null);
            bar.setTotalTextFactory(null);
            bar.setPageSizeTextFactory(null);
            bar.setPageTextFactory(null);
            return;
        }
        NumberFormat numbers = NumberFormat.getIntegerInstance(Locale.forLanguageTag(texts.tag()));
        bar.setPreviousButtonText(texts.previous());
        bar.setNextButtonText(texts.next());
        bar.setPageJumperText(texts.jumper());
        bar.setPageFieldAccessibleText(texts.field());
        bar.setTotalTextFactory(range -> texts.total().formatted(numbers.format(range.total())));
        bar.setPageSizeTextFactory(texts.size()::formatted);
        bar.setPageTextFactory(texts.page()::formatted);
    }

    private record PageTexts(String tag, String previous, String next, String field, String page,
                             String total, String size, String jumper) {
    }

    private static Map<String, PageTexts> translations() {
        Map<String, PageTexts> texts = new LinkedHashMap<>();
        texts.put("English", new PageTexts("en", "Previous page", "Next page", "Page", "Page %s",
                "Total %s items", "%s / page", "Go to {0}"));
        texts.put("简体中文", new PageTexts("zh-CN", "上一页", "下一页", "页码", "第 %s 页",
                "共 %s 条", "%s 条/页", "跳至 {0} 页"));
        texts.put("繁體中文", new PageTexts("zh-TW", "上一頁", "下一頁", "頁碼", "第 %s 頁",
                "共 %s 筆", "%s 筆/頁", "跳至 {0} 頁"));
        texts.put("日本語", new PageTexts("ja", "前のページ", "次のページ", "ページ", "%s ページ",
                "全 %s 件", "%s 件/ページ", "{0} ページへ移動"));
        texts.put("한국어", new PageTexts("ko", "이전 페이지", "다음 페이지", "페이지", "%s 페이지",
                "총 %s개", "%s / 페이지", "{0} 페이지로 이동"));
        texts.put("Deutsch", new PageTexts("de", "Vorherige Seite", "Nächste Seite", "Seite", "Seite %s",
                "Insgesamt %s Einträge", "%s / Seite", "Gehe zu Seite {0}"));
        texts.put("Español", new PageTexts("es", "Página anterior", "Página siguiente", "Página", "Página %s",
                "Total: %s elementos", "%s / página", "Ir a la página {0}"));
        texts.put("Français", new PageTexts("fr", "Page précédente", "Page suivante", "Page", "Page %s",
                "Total : %s éléments", "%s / page", "Aller à la page {0}"));
        texts.put("Italiano", new PageTexts("it", "Pagina precedente", "Pagina successiva", "Pagina", "Pagina %s",
                "Totale: %s elementi", "%s / pagina", "Vai alla pagina {0}"));
        texts.put("Português (Brasil)", new PageTexts("pt-BR", "Página anterior", "Próxima página", "Página",
                "Página %s", "Total: %s itens", "%s / página", "Ir para a página {0}"));
        texts.put("Svenska", new PageTexts("sv", "Föregående sida", "Nästa sida", "Sida", "Sida %s",
                "Totalt %s objekt", "%s / sida", "Gå till sida {0}"));
        return texts;
    }
}
