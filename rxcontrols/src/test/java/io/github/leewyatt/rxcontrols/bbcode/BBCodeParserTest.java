package io.github.leewyatt.rxcontrols.bbcode;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.github.leewyatt.rxcontrols.bbcode.BBCodeText.parse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * What each tag means to {@link BBCodeParser}.
 */
class BBCodeParserTest {

    // ==================== Formatting ====================

    @ParameterizedTest
    @CsvSource({
            "[b]x[/b], p(<b>x)", "[strong]x[/strong], p(<b>x)", "[i]x[/i], p(<i>x)", "[em]x[/em], p(<i>x)",
            "[u]x[/u], p(<u>x)", "[ins]x[/ins], p(<u>x)", "[s]x[/s], p(<s>x)", "[strike]x[/strike], p(<s>x)",
            "[del]x[/del], p(<s>x)", "[sub]x[/sub], p(<sub>x)", "[sup]x[/sup], p(<super>x)",
            "[ispoiler]x[/ispoiler], p(<hidden>x)", "[highlight]x[/highlight], p(<mark>x)",
            "[bgcolor=red]x[/bgcolor], p(<mark0xff0000ff>x)", "[font=Courier New]x[/font], p(<Courier New>x)",
            "'[font=Fira Code, monospace]x[/font]', p(<Fira Code>x)", "[icode]a[b]c[/icode], p(<code>a[b]c)",
            "[B]x[/b], p(<b>x)", "[b][i][u]x[/u][/i][/b], p(<biu>x)", "[b ]x[/b ], p(<b>x)"})
    void formatsText(String text, String expected) {
        assertEquals(expected, parse(text));
    }

    @ParameterizedTest
    @CsvSource({"red, 0xff0000ff", "#0f0, 0x00ff00ff", "#0000ff, 0x0000ffff", "00f, 0x0000ffff", "\"red\", 0xff0000ff",
            "'rgb(1,2,3)', 0x010203ff", "'rgba(0, 0, 255, 0.5)', 0x0000ff80"})
    void readsColors(String value, String expected) {
        assertEquals("p(<" + expected + ">x)", parse("[color=" + value + "]x[/color]"));
    }

    @ParameterizedTest
    @CsvSource({"1, x0.7", "5, x1.5", "7, x2.2", "+1, x1.2", "-1, x0.85", "20, 20.0px", "150, x1.5", "80%, x0.8",
            "20px, 20.0px", "12pt, 16.0px", "1.5em, x1.5", "x-large, x1.5", "900, x4.0", "400px, 72.0px", "8, 8.0px"})
    void readsFontSizes(String value, String expected) {
        assertEquals("p(<" + expected + ">x)", parse("[size=" + value + "]x[/size]"));
    }

    @Test
    void formatsAcrossParagraphsItemsAndBlocks() {
        assertEquals("p(<b>a) p(<b>b)", parse("[b]a\n\nb[/b]"));
        assertEquals("disc[p(<b>a)][p(<b>c)]", parse("[list][*][b]a[*]c[/b][/list]"));
        assertEquals("p(<b>a) quote(p(<b>q)) p(<b>c)", parse("[b]a[quote]q[/quote]c[/b]"));
    }

    @Test
    void endsCrossedTagsWhereTheyAreClosed() {
        assertEquals("p(<bi>x<i>y)", parse("[b][i]x[/b]y[/i]"));
        assertEquals("quote(p(<b>x)) p(<b>y)", parse("[quote][b]x[/quote]y[/b]"));
    }

    @Test
    void theInnermostValueCounts() {
        assertEquals("p(<0xff0000ff>a<0x0000ffff>b<0xff0000ff>c)",
                parse("[color=red]a[color=blue]b[/color]c[/color]"));
    }

    // ==================== Links and images ====================

    @Test
    void makesLinks() {
        assertEquals("p(<->http://a.com/?b=1>x)", parse("[url=http://a.com/?b=1]x[/url]"));
        assertEquals("p(<->http://a.com>http://a.com)", parse("[url] http://a.com [/url]"));
        assertEquals("p(<->https://www.a.com>www.a.com)", parse("[url]www.a.com[/url]"));
        assertEquals("p(<->https://a.com:8080/b>x)", parse("[url=a.com:8080/b]x[/url]"));
        assertEquals("p(<->mailto:a@b.c>a@b.c)", parse("[email]a@b.c[/email]"));
        assertEquals("p(<->mailto:a@b.c>x)", parse("[email=mailto:a@b.c]x[/email]"));
        assertEquals("p(<->http://a.com/?id[]=1&b=2>x)", parse("[url=http://a.com/?id[]=1&b=2]x[/url]"));
        assertEquals("p(<->http://a.com>http://a.com)", parse("[url=]http://a.com[/url]"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[url=javascript:alert(1)]x[/url]", "[url=JaVaScRiPt:x]x[/url]",
            "[url=file:///etc/x]x[/url]",
            "[url=data:text/html,x]x[/url]", "[url=/topic/4]x[/url]", "[url]not an address[/url]",
            "[url=http://a.com/ b]x[/url]", "[email]nobody[/email]", "[img]javascript:x[/img]",
            "[img]file:///x.png[/img]",
            "[color=nocolor]x[/color]", "[color=red;-fx-font-size:90px]x[/color]", "[color]x[/color]",
            "[size=big]x[/size]", "[size=0]x[/size]", "[font=a;b]x[/font]"})
    void showsTagsWithUnusableValuesAsText(String text) {
        BBCodeDocument document = BBCodeParser.getDefault().parse(text);

        assertEquals(text, document.toPlainText());
        assertEquals(List.of(BBCodeWarning.Type.INVALID_VALUE),
                document.warnings().stream().map(BBCodeWarning::type).toList());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "see http://a.com. | p(see <->http://a.com>http://a.com.)",
            "(http://a.com/x_(y)) | p((<->http://a.com/x_(y)>http://a.com/x_(y)))",
            "www.a.com, b | p(<->https://www.a.com>www.a.com, b)",
            "www.a.com\u00a0b | p(<->https://www.a.com>www.a.com\u00a0b)",
            "HTTPS://A.com | p(<->HTTPS://A.com>HTTPS://A.com)",
            "见http://a.com/b，好 | p(见<->http://a.com/b>http://a.com/b，好)",
            "看http://a.com这个网站 | p(看<->http://a.com>http://a.com这个网站)",
            "www.a.com:80这个 | p(<->https://www.a.com:80>www.a.com:80这个)",
            "http://a.com——b | p(<->http://a.com>http://a.com——b)",
            "http://a.org/wiki/中文 | p(<->http://a.org/wiki/中文>http://a.org/wiki/中文)",
            "http://例え.jp/x | p(<->http://例え.jp/x>http://例え.jp/x)",
            "http://www.例え.jp/x | p(<->http://www.例え.jp/x>http://www.例え.jp/x)",
            "xhttp://a.com | p(xhttp://a.com)",
            "[b]http://a.com[/b] | p(<b->http://a.com>http://a.com)",
            "[icode]http://a.com[/icode] | p(<code>http://a.com)",
            "[noparse]http://a.com[/noparse] | p(http://a.com)",
            "[url=http://b.com]http://a.com[/url] | p(<->http://b.com>http://a.com)"})
    void findsAddressesInTheText(String text, String expected) {
        assertEquals(expected, parse(text));
    }

    @Test
    void readsImages() {
        assertEquals("p({img http://a/i.png})", parse("[img]http://a/i.png[/img]"));
        assertEquals("p({img http://a/i.png 100x50})", parse("[img=100x50]http://a/i.png[/img]"));
        assertEquals("p({img http://a/i.png=A b 10x20})",
                parse("[img width=10 height=20px alt=\"A b\"]http://a/i.png[/img]"));
        assertEquals("p({img http://a/i.png=text})", parse("[img=http://a/i.png]text[/img]"));
        assertEquals("p({img http://a/i.png})", parse("[img src=\"http://a/i.png\"][/img]"));
        assertEquals("p(<->http://a.com>{img http://a/i.png})",
                parse("[url=http://a.com][img]http://a/i.png[/img][/url]"));
    }

    @Test
    void anUnclosedImageLeavesTheTextUpToTheNextOneAlone() {
        assertEquals("p([img]<->http://a/1.png>http://a/1.png) p(<b>b {img http://a/2.png}c)",
                parse("[img]http://a/1.png\n\n[b]b[/b] [img]http://a/2.png[/img]c"));
        assertEquals("p([img src=http://a/1.png] a {img http://a/2.png}c)",
                parse("[img src=http://a/1.png] a [img]http://a/2.png[/img]c"));
        assertEquals("p({img http://a/1.png=a [1]})", parse("[img=http://a/1.png]a [1][/img]"));
    }

    @Test
    void readsAnImageInItsAddress() {
        String address = "data:image/png;base64," + "iVBORw0K".repeat(1000);
        BBCodeParser parser = BBCodeParser.builder().imageSchemes("data").build();
        assertEquals("p({img " + address + "})", BBCodeText.of(parser.parse("[img]" + address + "[/img]")));
    }

    // ==================== Lines ====================

    @Test
    void splitsTextIntoParagraphs() {
        assertEquals("p(a|b) p(c)", parse("a\nb\n\nc"));
        assertEquals("p(a|b) p(c)", parse("a\r\nb\r\n \t\r\n\r\nc"));
        assertEquals("p(a|b) p(c)", parse("a[br]b[br][br]c"));
        assertEquals("p(a  b)", parse("\n\n  a  b \n"));
        assertEquals("p(a|b) p(c)", parse("  a\n\t b\n\n c"));
        assertEquals("p(　　a|　　b) p(　　c)", parse("　　a\n　　b\n\n　　c"));
        assertSame(BBCodeDocument.empty(), BBCodeParser.getDefault().parse(" \n "));
    }

    @Test
    void readsParagraphsWithTags() {
        assertEquals("p(a) p(b|c) p(d)", parse("[p]a[/p][p][/p][p]b\nc[/p]d"));
        assertEquals("disc[p(a)][p(b)]", parse("[list][*][p]a[/p][/*][*][p]b[/p][/*][/list]"));
        assertEquals("p:center(a) p:right(b)", parse("[center][p]a[/p][p align=right]b[/p][/center]"));
        assertEquals("p(a[p] = b)", parse("a[p] = b"));
    }

    @Test
    void dropsLineBreaksAroundBlocks() {
        assertEquals("p(a) quote(p(b)) p(c)", parse("a\n\n[quote]\nb\n[/quote]\n\nc"));
        assertEquals("disc[p(a)][p(b)] p(c)", parse("[list]\n[*] a\n\n[*] b\n[/list]\nc"));
    }

    // ==================== Blocks ====================

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "[quote]q[/quote] | quote(p(q))",
            "[quote=Ada]q[/quote] | quote=Ada(p(q))",
            "[quote=Ada Lovelace post_id=1]q[/quote] | quote=Ada Lovelace(p(q))",
            "[quote=\"Ada\" post_id=1 time=1700000000 user_id=3]q[/quote] | quote=Ada(p(q))",
            "[quote=\"[test] a]b\"]q[/quote] | quote=[test] a]b(p(q))",
            "[quote=\"a \\\"b\\\"\"]q[/quote] | quote=a \"b\"(p(q))",
            "[quote author=Ada link=topic=1.msg2#msg2 date=1700000000]q[/quote] | quote=Ada(p(q))",
            "[quote=\"Ada, post: 1, member: 2\"]q[/quote] | quote=Ada(p(q))",
            "[quote=Ada;123]q[/quote] | quote=Ada(p(q))",
            "[quote=Ada;n123]q[/quote] | quote=Ada(p(q))",
            "[quote author=[Clan] Ada link=topic=1.msg2#msg2 date=1700000000]q[/quote] | quote=[Clan] Ada(p(q))",
            "[quote=[b]Ada[/b]]q[/quote] | quote=Ada(p(q))",
            "[quote=\"[url=http://a.com]Ada[/url]\"]q[/quote] | quote=Ada(p(q))"})
    void readsQuotes(String text, String expected) {
        assertEquals(expected, parse(text));
    }

    @Test
    void keepsCodeAsItIs() {
        assertEquals("code(a[b]x[/b]|  c)", parse("[code]\na[b]x[/b]\n  c\n[/code]"));
        assertEquals("code=java(int x;)", parse("[code=java]int x;[/code]"));
        assertEquals("code=java(int x;)", parse("[code lang=java]int x;[/code]"));
        assertEquals("code=php(echo;)", parse("[php]echo;[/php]"));
    }

    @Test
    void keepsShortCodeAndSpoilersInTheirLine() {
        assertEquals("p(run <code>mvn test first)", parse("run [code]mvn test[/code] first"));
        assertEquals("p(a) code(b) p(c)", parse("a\n[code]b[/code]\nc"));
        assertEquals("disc[code(x)]", parse("[list][*][code]x[/code][/list]"));
        assertEquals("p(a <hidden>b c)", parse("a [spoiler]b[/spoiler] c"));
        assertEquals("spoiler(p(<b>b))", parse("[b][spoiler]b[/spoiler][/b]"));
        assertEquals("p(a) spoiler=T(p(b)) p(c)", parse("a [spoiler=T]b[/spoiler] c"));
        assertEquals("p(a) spoiler(p(b|c))", parse("a [spoiler]b\nc[/spoiler]"));
    }

    @Test
    void aMissingValueIsLikeNone() {
        assertEquals("spoiler(p(x))", parse("[spoiler=]x[/spoiler]"));
        assertEquals("quote(p(x))", parse("[quote=]x[/quote]"));
        assertEquals("disc[p(a)]", parse("[list=][*]a[/list]"));
        assertEquals("disc[p(a)]", parse("[list=\"\"][*]a[/list]"));
        assertEquals("code(x)", parse("[code=\"\"]x[/code]"));
        assertEquals("code(x)", parse("[code lang=]x[/code]"));
    }

    @Test
    void keepsWhatStandsForContentThatIsMissing() {
        assertEquals("spoiler=Soon()", parse("[spoiler=Soon][/spoiler]"));
        assertEquals("quote=Ada()", parse("[quote=Ada][/quote]"));
        assertEquals("", parse("[spoiler][/spoiler][quote][/quote]"));
    }

    @Test
    void readsLists() {
        assertEquals("disc[p(a)][p(b)]", parse("[list][*]a[*]b[/list]"));
        assertEquals("disc[p(a)][p(b)]", parse("[ul][li]a[/li][li]b[/li][/ul]"));
        assertEquals("decimal[p(a)]", parse("[list=1][*]a[/*][/list]"));
        assertEquals("decimal[p(a)]", parse("[olist][*]a[/olist]"));
        assertEquals("decimal3[p(a)]", parse("[ol=3][*]a[/ol]"));
        assertEquals("decimal3[p(a)]", parse("[list type=decimal start=3][*]a[/list]"));
        assertEquals("lower_alpha[p(a)]", parse("[list=a][*]a[/list]"));
        assertEquals("upper_roman[p(a)]", parse("[list=I][*]a[/list]"));
        assertEquals("square[p(a)]", parse("[list=square][*]a[/list]"));
        assertEquals("disc[p(lead)][p(a)]", parse("[list]lead[*]a[/list]"));
    }

    @Test
    void nestsListsWithTheirOwnMarkers() {
        assertEquals("disc[p(a) circle[p(b) square[p(c) square[p(d)]]]][p(e)]",
                parse("[list][*]a[list][*]b[list][*]c[list][*]d[/list][/list][/list][*]e[/list]"));
        assertEquals("decimal[p(a) disc[p(b)]]", parse("[list=1][*]a[list][*]b[/list][/list]"));
    }

    @Test
    void readsTables() {
        assertEquals("table(th[p(A)]th[p(B)])(td2[p(x)])",
                parse("[table]\n[tr][th]A[/th] [th]B[/th][/tr]\n[tr][td colspan=2]x[/td][/tr]\n[/table]"));
        assertEquals("table(td[p(1)]td[p(2)])(td[p(3)])", parse("[table][tr][td]1[td]2[tr][td]3[/table]"));
        assertEquals("table(td[p(x)])(td[p(y)])", parse("[table]x[tr][td]y[/td][/tr][/table]"));
        assertEquals("table(td[p(x)])", parse("[table][tbody][tr][td]x[/td][/tr][/tbody][/table]"));
        assertEquals("table(td[])", parse("[table][tr][td][/td][/tr][/table]"));
    }

    @Test
    void alignsTheContentOfTables() {
        assertEquals("table(td[p:right(1)]td[p:center(2)]td[p(3)])",
                parse("[table][tr][td align=right]1[/td][td align=center]2[/td][td]3[/td][/tr][/table]"));
        assertEquals("table(th[p:right(1)]td[p:left(2)])",
                parse("[table][tr align=right][th]1[/th][td align=left]2[/td][/tr][/table]"));
        assertEquals("table(td[p(1)])", parse("[table][tr][td align=x]1[/td][/tr][/table]"));
    }

    @Test
    void readsHeadingsAndAlignments() {
        assertEquals("h1(T) p(a) h3(U)", parse("[h1]T[/h1]\na\n[heading=3]U[/heading]"));
        assertEquals("p:center(a) p:center(b) p(c)", parse("[center]a\n\nb[/center]c"));
        assertEquals("p:right(a)", parse("[align=right]a[/align]"));
        assertEquals("disc[p:center(a)][p:center(b)]", parse("[list][center][*]a[*]b[/center][/list]"));
        assertEquals("disc[p:center(x)]", parse("[list][center]x[/center][/list]"));
        assertEquals("p(a) indent(p(b))", parse("a[indent]b[/indent]"));
        assertEquals("p(a) rule p(b)", parse("a[hr][/hr]b"));
    }

    @Test
    void movesTheContentInByTheLevelOfAnIndent() {
        assertEquals("indent(indent(p(a) p(b))) p(c)", parse("[indent=2]a\n\nb[/indent]c"));
        assertEquals("indent(indent(indent(p(a)) p(b)))", parse("[indent=2][indent]a[/indent]b[/indent]"));
        assertEquals("disc[indent(indent(p(a)))][p(b)]", parse("[list][*][indent=2]a[/indent][*]b[/list]"));
        for (String value : List.of("1", "0", "-2", "x", "99999999999", "\"\"")) {
            assertEquals("indent(p(a))", parse("[indent=" + value + "]a[/indent]"), value);
        }
        assertEquals("indent(".repeat(10) + "p(a)" + ")".repeat(10) + " p(b)", parse("[indent=99]a[/indent]b"));
        assertEquals("", parse("[indent=3] [/indent]"));
    }

    @Test
    void doesNotParseWhatIsNotToBeParsed() {
        assertEquals("p([b]x[/b]) p(y)", parse("[noparse][b]x[/b]\n\ny[/noparse]"));
        assertEquals("p(<b>[i]x[/i])", parse("[b][plain][i]x[/i][/plain][/b]"));
    }

    // ==================== Mistakes ====================

    @ParameterizedTest
    @ValueSource(strings = {"a[i] = b[0]; c[i] = d[1];", "[b]open", "x [left] y", "[/b] x [/quote]", "[foo]y[/foo]",
            "[foo=1 bar=2]", "[*]a", "[td]x[/td]", "[b", "[]", "[ b]x[/b]", "[0] [x]", "[list of things]", "[quote me]",
            "[b=\"x]y[/b]", "[code]open [i", "[h1]open", "[b\n]x[/b]", "[url=http://a.com]open"})
    void showsWhatIsNotATagAsItWasWritten(String text) {
        assertEquals(text, BBCodeParser.getDefault().parse(text).toPlainText());
    }

    @Test
    void anOpenTagDoesNotTakeTheClosingTagOfAnother() {
        assertEquals("p(a[i] <i>x)", parse("a[i] [i]x[/i]"));
        assertEquals("p(<0xff0000ff>[color=no]x[/color]y)", parse("[color=red][color=no]x[/color]y[/color]"));
    }

    @Test
    void openBlocksGoOnToTheEndOfTheBlockAroundThem() {
        assertEquals("quote(p(a) disc[p(b)]) p(c)", parse("[quote]a[list][*]b[/quote]c"));
        assertEquals("quote=Ada(p(a) p(b))", parse("[quote=Ada]a\n\nb"));
        assertEquals("p([center]a) quote(p(b))", parse("[center]a[quote]b[/quote]"));
    }

    @Test
    void reportsMistakes() {
        BBCodeDocument document = BBCodeParser.getDefault()
                .parse("[b]a [foo]b[/foo] [/i] [*] [color=no]x[/color]");

        assertEquals(List.of(new BBCodeWarning(BBCodeWarning.Type.UNCLOSED_TAG, 0, "[b]"),
                new BBCodeWarning(BBCodeWarning.Type.UNKNOWN_TAG, 5, "[foo]"),
                new BBCodeWarning(BBCodeWarning.Type.UNOPENED_TAG, 18, "[/i]"),
                new BBCodeWarning(BBCodeWarning.Type.MISPLACED_TAG, 23, "[*]"),
                new BBCodeWarning(BBCodeWarning.Type.INVALID_VALUE, 27, "[color=no]")), document.warnings());
        assertTrue(BBCodeParser.getDefault().parse("[b]a[/b] [1] [list][*]b[/list]").warnings().isEmpty());
    }

    // ==================== Settings ====================

    @Test
    void allowsOtherAddresses() {
        BBCodeParser parser = BBCodeParser.builder().linkSchemes("app", "HTTPS").imageSchemes("file").build();

        assertEquals("p(<->app:42>a <->app:42/edit>b)",
                BBCodeText.of(parser.parse("[url=app:42]a[/url] [url=app:42/edit]b[/url]")));
        assertEquals("p(<->app:x>a [url=http://a.com]b[/url] {img file:///i.png})",
                BBCodeText.of(parser.parse("[url=app:x]a[/url] [url=http://a.com]b[/url] [img]file:///i.png[/img]")));
        assertEquals("p([email]a@b.c[/email] http://a.com)",
                BBCodeText.of(parser.parse("[email]a@b.c[/email] http://a.com")));
    }

    @Test
    void resolvesRelativeAddresses() {
        BBCodeParser parser = BBCodeParser.builder().baseUrl("https://forum.example.com/t/1").build();

        assertEquals("p(<->https://forum.example.com/u/2>a<->https://forum.example.com/t/3>b)",
                BBCodeText.of(parser.parse("[url=/u/2]a[/url][url=3]b[/url]")));
        assertEquals("p({img https://forum.example.com/i.png})", BBCodeText.of(parser.parse("[img]/i.png[/img]")));
        assertEquals("p({img https://forum.example.com/t/i.png})", BBCodeText.of(parser.parse("[img]i.png[/img]")));
        assertThrows(IllegalArgumentException.class, () -> BBCodeParser.builder().baseUrl("/t"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "[img src=a/i.png]Map[/img] | p({img http://b.org/t/a/i.png=Map})",
            "[img=a/i.png]Map[/img] | p({img http://b.org/t/a/i.png=Map})",
            "[img=i.png]Map[/img] | p({img http://b.org/t/i.png=Map})",
            "[img=http://a/i.png]Map[/img] | p({img http://a/i.png=Map})",
            "[img=80x60]a/i.png[/img] | p({img http://b.org/t/a/i.png 80x60})",
            "[img=left]a/i.png[/img] | p({img http://b.org/t/a/i.png})",
            "[img=a.b]http://a/i.png[/img] | p({img http://a/i.png})",
            "[img=a/i.png]Photo: Rome[/img] | p({img http://b.org/t/a/i.png=Photo: Rome})",
            "[img=/i/23]Photo:Rome[/img] | p({img http://b.org/i/23=Photo:Rome})",
            "[img=/i/23]http://a/i.png[/img] | p({img http://a/i.png})"})
    void tellsTheAddressOfAnImageFromItsDescription(String text, String expected) {
        assertEquals(expected,
                BBCodeText.of(BBCodeParser.builder().baseUrl("http://b.org/t/1").build().parse(text)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "[img]i.png?v=2026/12/29[/img] | p({img http://b.org/t/i.png?v=2026/12/29})",
            "[img]thumb.php?src=/i.png[/img] | p({img http://b.org/t/thumb.php?src=/i.png})",
            "[img]a.org/i.png?v=1/2[/img] | p({img https://a.org/i.png?v=1/2})",
            "[url=viewtopic.php?t=5]a[/url] | p(<->http://b.org/t/viewtopic.php?t=5>a)",
            "[url=index.php/topic/5]a[/url] | p(<->http://b.org/t/index.php/topic/5>a)",
            "[url=Page.HTML#top]a[/url] | p(<->http://b.org/t/Page.HTML#top>a)",
            "[url=a.org?q=/index.php]a[/url] | p(<->https://a.org?q=/index.php>a)",
            "[url=a.org/index.php]a[/url] | p(<->https://a.org/index.php>a)"})
    void tellsFilesFromHosts(String text, String expected) {
        assertEquals(expected,
                BBCodeText.of(BBCodeParser.builder().baseUrl("http://b.org/t/1").build().parse(text)));
    }

    @Test
    void aFileNameAloneIsNoAddress() {
        assertEquals("p([url=index.php]a[/url])", parse("[url=index.php]a[/url]"));
        assertEquals("p([img]logo.png[/img])", parse("[img]logo.png[/img]"));
        assertEquals("p({img https://a.org/logo.png})", parse("[img]a.org/logo.png[/img]"));
    }

    @Test
    void leavesAddressesInTheTextAlone() {
        assertEquals("p(http://a.com)",
                BBCodeText.of(BBCodeParser.builder().autoLinks(false).build().parse("http://a.com")));
    }

    @Test
    void disablesAndRenamesTags() {
        BBCodeParser parser = BBCodeParser.builder().alias("bold2", "b").disable("i", "size").build();

        assertEquals("p(<b>x[i]y[/i][size=3]z[/size])",
                BBCodeText.of(parser.parse("[bold2]x[/bold2][i]y[/i][size=3]z[/size]")));
        assertEquals("p([em]x[/em])", BBCodeText.of(parser.parse("[em]x[/em]")));
        assertEquals("disc[p(a)]", BBCodeText.of(
                BBCodeParser.builder().disable("ol").build().parse("[ul][*]a[/ul]")));
        for (String name : List.of("code", "list", "heading")) {
            BBCodeDocument document = BBCodeParser.builder().disable(name).build()
                    .parse("[code]a[/code] [pre]b[/pre] [php]c[/php] [ul][*]d[/ul] [ol][*]e[/ol] [h2]f[/h2]");
            Set<String> left = new HashSet<>(List.of("[code]", "[pre]", "[php]", "[ul]", "[ol]", "[h2]"));
            left.removeIf(tag -> !document.toPlainText().contains(tag));
            assertEquals(switch (name) {
                case "code" -> Set.of("[code]", "[pre]", "[php]");
                case "list" -> Set.of("[ul]", "[ol]");
                default -> Set.of("[h2]");
            }, left);
        }
        assertThrows(IllegalArgumentException.class, () -> BBCodeParser.builder().alias("x", "unknown"));
        assertThrows(IllegalArgumentException.class, () -> BBCodeParser.builder().alias("1 2", "b"));
    }

    @Test
    void onlyDisablesTagsThatItKnows() {
        for (String name : List.of("image", "[img]", "")) {
            assertThrows(IllegalArgumentException.class, () -> BBCodeParser.builder().disable("b", name));
        }

        // Tags that are gone already are no mistake
        BBCodeParser parser = BBCodeParser.builder().disable("list", "ul").disable("OL").disable("list")
                .linkTag("user", id -> id).inlineTag("x", BBCodeParser.Content.NONE).alias("y", "x")
                .disable("User", "y").disable("x").build();
        String text = "[ul][*]a[/ul] [user]b[/user] [x] [y]";
        assertEquals(text, parser.parse(text).toPlainText());
    }

    @Test
    void leavesStylesOutUnlessTheyAreAllowed() {
        String text = "[span=warn]a [b]b[/b][/span] [span style=\"-fx-fill: green\"]c[/span] "
                + "[url=http://a.com class=warn style=\"-fx-fill: green\"]d[/url][div=\"note wide\"]e[/div]";
        BBCodeDocument document = BBCodeParser.getDefault().parse(text);

        assertEquals("p(a <b>b c <->http://a.com>d) div(p(e))", BBCodeText.of(document));
        assertEquals(List.of("[span=warn]", "[span style=\"-fx-fill: green\"]",
                "[url=http://a.com class=warn style=\"-fx-fill: green\"]", "[div=\"note wide\"]"),
                document.warnings().stream().map(BBCodeWarning::source).toList());
        assertTrue(document.warnings().stream()
                .allMatch(warning -> warning.type() == BBCodeWarning.Type.STYLE_NOT_ALLOWED));
        assertTrue(BBCodeParser.getDefault().parse("[span]a[/span][div]b[/div]").warnings().isEmpty());
        assertEquals("p([span=warn]a)", parse("[span=warn]a"));
    }

    @Test
    void readsStylesThatAreAllowed() {
        BBCodeParser classes = BBCodeParser.builder().styleClasses(true).build();
        BBCodeParser css = BBCodeParser.builder().inlineStyles(true).build();
        BBCodeParser both = BBCodeParser.builder().styleClasses(true).inlineStyles(true).build();

        String text = "[span=a style=\"x: 1\"]b[/span]";
        assertEquals("p(<.a>b)", BBCodeText.of(classes.parse(text)));
        assertEquals("p(<{x: 1}>b)", BBCodeText.of(css.parse(text)));
        assertEquals("p(<.a{x: 1}>b)", BBCodeText.of(both.parse(text)));
        assertEquals(List.of(1, 1, 0), List.of(classes, css, both).stream()
                .map(parser -> parser.parse(text).warnings().size()).toList());

        assertEquals("p(<.a.b>x)", BBCodeText.of(both.parse("[span class=\"a  b\"]x[/span]")));
        assertEquals("p(<.a>x<.a.b>y<.a>z)", BBCodeText.of(both.parse("[span=a]x[span=\"b a\"]y[/span]z[/span]")));
        assertEquals("p(<{x: 1; y: 2}>x)",
                BBCodeText.of(both.parse("[span style=\"x: 1\"][span style=\"y: 2\"]x[/span][/span]")));
        assertEquals("p(<.a>x) quote(p(<.a>y))", BBCodeText.of(both.parse("[span=a]x[quote]y[/quote][/span]")));
        assertEquals("p(<->http://a.com.b>x <code.a>y<.a> <->http://c.com.a>http://c.com)", BBCodeText.of(
                both.parse("[url=http://a.com class=b]x[/url] [span=a][icode]y[/icode] http://c.com[/span]")));
    }

    @Test
    void readsBlocksWithALook() {
        BBCodeParser parser = BBCodeParser.builder().styleClasses(true).inlineStyles(true).build();

        assertEquals("p(a) div.note.wide{x: 1}(p(b) quote(p(c))) p(d)", BBCodeText.of(
                parser.parse("a[div class=\"note wide\" style=\"x: 1\"]b[quote]c[/quote][/div]d")));
        assertEquals("disc[div.note(p(a))]", BBCodeText.of(parser.parse("[list][*][div=note]a[/div][/list]")));
        assertEquals("div.bar()", BBCodeText.of(parser.parse("[div=bar][/div][div][/div]")));
    }

    @Test
    void aLinkTagCanHaveAStyleClass() {
        BBCodeParser parser = BBCodeParser.builder().linkTag("user", "user-link", id -> "app:" + id).build();

        assertEquals("p(<->app:1.user-link>Ada <->http://a.com>b)",
                BBCodeText.of(parser.parse("[user=1]Ada[/user] [url=http://a.com]b[/url]")));
        assertTrue(parser.parse("[user=1]Ada[/user]").warnings().isEmpty());
        assertThrows(NullPointerException.class, () -> BBCodeParser.builder().linkTag("user", null, id -> id));
    }

    @Test
    void turnsTagsIntoLinks() {
        BBCodeParser parser = BBCodeParser.builder()
                .linkTag("user", id -> id.matches("\\d+") ? "app:user/" + id : null).build();

        assertEquals("p(<->app:user/42>Ada <->app:user/7>7 [user=x]y[/user])",
                BBCodeText.of(parser.parse("[user=42]Ada[/user] [user]7[/user] [user=x]y[/user]")));
    }

    @Test
    void readsTagsOfTheApplication() {
        BBCodeParser parser = BBCodeParser.builder()
                .inlineTag("emoji", BBCodeParser.Content.NONE).inlineTag("math", BBCodeParser.Content.TEXT)
                .inlineTag("badge", BBCodeParser.Content.MARKUP).blockTag("note", BBCodeParser.Content.MARKUP)
                .blockTag("code", BBCodeParser.Content.TEXT).blockTag("toc", BBCodeParser.Content.NONE).build();

        assertEquals("p(a {emoji=smile } {math x[i]} <b>{badge <b>c<bi>d})", BBCodeText.of(
                parser.parse("a [emoji=smile] [math]x[i][/math] [b][badge]c[i]d[/i][/badge][/b]")));
        assertEquals("p(a) note=info(p(b) disc[p(c)]) code(x[b]) toc() p(d)", BBCodeText.of(
                parser.parse("a[note=info]b[list][*]c[/list][/note][code]x[b][/code][toc]d")));
        assertEquals("p([badge]a) quote(p(b)) p([/badge])",
                BBCodeText.of(parser.parse("[badge]a[quote]b[/quote][/badge]")));
    }

    @Test
    void readingATextCreatesNoNodes() {
        BBCodeParser parser = BBCodeParser.builder()
                .inlineTag("emoji", BBCodeParser.Content.TEXT, context -> fail("called for " + context.getTag()))
                .blockTag("note", BBCodeParser.Content.MARKUP, context -> fail("called for " + context.getTag()))
                .build();
        BBCodeParser withoutFactories = BBCodeParser.builder()
                .inlineTag("emoji", BBCodeParser.Content.TEXT).blockTag("note", BBCodeParser.Content.MARKUP).build();

        String text = "a [emoji]smile[/emoji][note]b[/note]";
        assertEquals("p(a {emoji smile}) note(p(b))", BBCodeText.of(parser.parse(text)));
        assertEquals(withoutFactories.parse(text), parser.parse(text));
        assertThrows(NullPointerException.class,
                () -> BBCodeParser.builder().inlineTag("x", BBCodeParser.Content.NONE, null));
        assertThrows(NullPointerException.class,
                () -> BBCodeParser.builder().blockTag("x", BBCodeParser.Content.NONE, null));
    }

    @Test
    void givesTheApplicationWhatIsInATag() {
        BBCodeParser parser = BBCodeParser.builder().blockTag("note", BBCodeParser.Content.MARKUP).build();
        BBCodeBlock.Custom note = (BBCodeBlock.Custom) parser
                .parse("[NOTE=info Title=\"A b\" id=3]x [b]y[/b][list=1][*]z[/list][/note]").blocks().get(0);

        assertEquals(new BBCodeTag("note", "info", Map.of("title", "A b", "id", "3"), "x y\n\n1. z"), note.tag());
    }
}
