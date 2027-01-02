package io.github.leewyatt.rxcontrols.bbcode;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Text that nobody writes on purpose, and text that somebody does.
 */
class BBCodeRobustnessTest {

    private static final String[] TAGS = {"[b]", "[/b]", "[i]", "[/i]", "[quote]", "[quote=Ada]", "[/quote]", "[list]",
            "[*]", "[/list]", "[li]", "[/li]", "[table]", "[tr]", "[td]", "[/td]", "[/tr]", "[/table]", "[center]",
            "[/center]", "[h1]", "[/h1]", "[code]", "[/code]", "[spoiler]", "[/spoiler]", "[url]", "[url=http://a.com]",
            "[/url]", "[size=5]", "[/size]", "[color=no]", "[/color]", "[hr]", "[br]", "[badge]", "[/badge]", "[note]",
            "[/note]", "[noparse]", "[/noparse]", "[foo]", "[", "]", "[b", "=\"", "\n", "\n\n", " ",
            "[indent]", "[indent=3]", "[/indent]", "[span=a]", "[span style=x:1]", "[/span]", "[div=a]", "[/div]"};

    @Test
    void neverLosesOrRepeatsAWord() {
        BBCodeParser parser = BBCodeParser.builder().inlineTag("badge", BBCodeParser.Content.MARKUP)
                .blockTag("note", BBCodeParser.Content.MARKUP).styleClasses(true).inlineStyles(true).build();
        Random random = new Random(42);
        for (int round = 0; round < 20_000; round++) {
            StringBuilder text = new StringBuilder();
            StringBuilder words = new StringBuilder();
            int length = 1 + random.nextInt(25);
            for (int i = 0; i < length; i++) {
                text.append(TAGS[random.nextInt(TAGS.length)]);
                if (random.nextBoolean()) {
                    text.append("w").append(i).append(';');
                    words.append("w").append(i).append(';');
                }
            }
            String plain = parser.parse(text.toString()).toPlainText();
            assertEquals(words.toString(), plain.replaceAll("(?s)(w\\d+;)|.", "$1"), text::toString);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"[b]", "[quote]", "[list][*]", "[/b]", "[b][/i]", "[table][tr][td]", "[code]", "[url]",
            "[img]",
            "[b=\"", "[quote=a b c ", "[spoiler]x", "[spoiler]x[/spoiler] ", "x[code]y[/code]", "[color=no]", "[",
            "[b][i][/b]", "[span=a b c]", "[div=a]", "[span style=\"x",
            "[badge][x]", "[noparse]", "[quote][spoiler][/quote]", "http://", "((((http://a.com/(", "[center][b]x",
            "[url]a.", "www.a.", "a.", "[email]a@", "www.a.\u4e2d", "[b=[", "[b=[]",
            "[quote=\"[aaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void takesTimeInProportionToTheLength(String part) {
        takesLittleTime(part.repeat(400_000 / part.length()));
        for (String tag : List.of("url", "email", "img", "b", "quote", "icode")) {
            // All of them have the same closing tag in reach
            takesLittleTime("[" + tag + "]" + part.repeat(400_000 / part.length()) + "[/" + tag + "]");
        }
    }

    private static void takesLittleTime(String text) {
        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
            BBCodeDocument document = BBCodeParser.getDefault().parse(text);
            document.toPlainText();
            assertTrue(document.warnings().size() <= BBCodeDocument.MAX_WARNINGS);
        });
    }

    @Test
    void doesNotNestTagsInALineWithoutEnd() {
        BBCodeParser parser = BBCodeParser.builder().inlineTag("badge", BBCodeParser.Content.MARKUP).build();
        BBCodeDocument document = parser.parse("[badge]x".repeat(1_000) + "[/badge]".repeat(1_000));

        int depth = 0;
        List<BBCodeInline> parts = ((BBCodeBlock.Paragraph) document.blocks().get(0)).content();
        while (parts.get(parts.size() - 1) instanceof BBCodeInline.Custom badge) {
            parts = badge.content();
            depth++;
        }
        assertTrue(depth > 10 && depth < 100, "depth " + depth);
        assertEquals("x".repeat(1_000), document.toPlainText());
    }

    @Test
    void doesNotNestBlocksWithoutEnd() {
        BBCodeDocument document = BBCodeParser.getDefault().parse("[quote]a".repeat(10_000));

        int depth = 0;
        List<BBCodeBlock> blocks = document.blocks();
        while (blocks.get(blocks.size() - 1) instanceof BBCodeBlock.Quote quote) {
            blocks = quote.blocks();
            depth++;
        }
        assertEquals(50, depth);
        assertEquals(10_000, document.toPlainText().chars().filter(c -> c == 'a').count());
    }
}
