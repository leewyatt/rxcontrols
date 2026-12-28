package io.github.leewyatt.rxcontrols.bbcode;

import io.github.leewyatt.rxcontrols.bbcode.BBCodeBlock.Marker;
import io.github.leewyatt.rxcontrols.internal.bbcode.DocumentText;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The text of a document without its formatting.
 */
class BBCodeDocumentTest {

    private static String plain(String text) {
        return BBCodeParser.getDefault().parse(text).toPlainText();
    }

    @Test
    void separatesBlocks() {
        assertEquals("T\n\na\nb\n\nc", plain("[h1]T[/h1]a\nb\n\nc"));
        assertEquals("a\n\nAda\nq\n\nr\n\nb", plain("a[quote=Ada]q\n\nr[/quote]b"));
        assertEquals("Title\nx", plain("[spoiler=Title]x[/spoiler]"));
        assertEquals("a", plain("a[hr]"));
        assertEquals("Soon", plain("[spoiler=Soon][/spoiler]"));
    }

    @Test
    void leavesNoGapForBlocksWithoutText() {
        assertEquals("a\n\nb", plain("a[hr]b"));
        assertEquals("a\n\nb", plain("a\n\n[img]http://a/i.png[/img]\n\nb"));
        assertEquals("1. a\n2. \n3. b", plain("[list=1][*]a\n\n[img]http://a/i.png[/img][*][*]b[/list]"));
        assertEquals("\t1\n2\t\t3", plain("[table][tr][td][td]1[tr][td]2[td][td]3[/table]"));

        DocumentText text = DocumentText.of(BBCodeParser.getDefault().parse("a\n\n[img]http://a/i.png[/img]\n\nb"));
        assertEquals(1, text.start(1));
        assertEquals(1, text.end(1));
        assertEquals(3, text.start(2));
    }

    @Test
    void keepsTheMarkersOfLists() {
        assertEquals("1. a\n2. b", plain("[list=1][*]a[*]b[/list]"));
        assertEquals("\u2022 a\n  1. b\n  2. c\n\u2022 d", plain("[list][*]a[list=1][*]b[*]c[/list][*]d[/list]"));
    }

    @Test
    void separatesCellsByTabs() {
        assertEquals("A\tB\n1\t2", plain("[table][tr][th]A[/th][th]B[/th][/tr][tr][td]1[/td][td]2[/td][/tr][/table]"));
    }

    @Test
    void replacesImagesByTheirDescription() {
        assertEquals("a cat b ", plain("a [img alt=cat]http://a/i.png[/img] b [img]http://a/i.png[/img]"));
    }

    @Test
    void knowsWhereThePassagesAre() {
        BBCodeDocument document = BBCodeParser.getDefault()
                .parse("a[quote=Ada]q[/quote][list=1][*]b[*]c[/list][code]d[/code]");
        DocumentText text = DocumentText.of(document);

        List<String> passages = new ArrayList<>();
        for (int i = 0; i < text.passageCount(); i++) {
            passages.add(text.text().substring(text.start(i), text.end(i)));
        }
        assertEquals(List.of("a", "Ada", "q", "b", "c", "d"), passages);
        assertEquals(1, text.firstPassage(1));
        assertEquals(3, text.firstPassage(2));
        assertEquals(6, text.firstPassage(4));
    }

    @ParameterizedTest
    @CsvSource({"DECIMAL, 12, 12", "LOWER_ALPHA, 1, a", "LOWER_ALPHA, 26, z", "UPPER_ALPHA, 27, AA",
            "LOWER_ROMAN, 4, iv", "UPPER_ROMAN, 1999, MCMXCIX", "UPPER_ROMAN, 4000, 4000", "LOWER_ALPHA, 0, 0"})
    void numbersItems(Marker marker, int number, String expected) {
        assertEquals(expected, DocumentText.format(marker, number));
    }
}
