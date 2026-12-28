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
            "[indent]", "[/indent]"};

    @Test
    void neverLosesOrRepeatsAWord() {
        BBCodeParser parser = BBCodeParser.builder().inlineTag("badge", BBCodeParser.Content.MARKUP)
                .blockTag("note", BBCodeParser.Content.MARKUP).build();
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
            "[b][i][/b]",
            "[badge][x]", "[noparse]", "[quote][spoiler][/quote]", "http://", "((((http://a.com/(", "[center][b]x"})
    void takesTimeInProportionToTheLength(String part) {
        String text = part.repeat(400_000 / part.length());

        assertTimeoutPreemptively(Duration.ofSeconds(10), () -> {
            BBCodeDocument document = BBCodeParser.getDefault().parse(text);
            document.toPlainText();
            assertTrue(document.warnings().size() <= BBCodeDocument.MAX_WARNINGS);
        });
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
