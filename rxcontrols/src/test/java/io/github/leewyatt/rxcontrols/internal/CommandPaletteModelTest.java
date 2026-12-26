package io.github.leewyatt.rxcontrols.internal;

import io.github.leewyatt.rxcontrols.RXCommand;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.DefaultSection;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.Kind;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.Row;
import io.github.leewyatt.rxcontrols.internal.CommandPaletteModel.Snapshot;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.ListChangeListener;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exercises the rules of the command palette without a toolkit: which commands a query
 * finds and in which order, which row is active after every kind of change, the level below
 * the root and the recent commands.
 *
 * <p>The commands are two pages and two groups of settings. Each is known by one letter:
 * S and D are pages, T (theme) has P and N, M (page transition) has F.</p>
 */
class CommandPaletteModelTest {

    private final CommandPaletteModel model = new CommandPaletteModel(3);

    private final RXCommand s = command("RXSwitchButton", "Navigation", "toggle", "开关", "sb");
    private final RXCommand d = command("RXDashboardPane", "Navigation", "board", "看板");
    private final RXCommand t = command("Change theme", "Appearance", "主题");
    private final RXCommand p = command("Switch to Primer Dark", null, "night", "深色");
    private final RXCommand n = command("Switch to Nord Dark", null, "night", "深色");
    private final RXCommand m = command("Change page transition", "Appearance", "动画");
    private final RXCommand f = command("Fade", null, "淡入淡出");

    CommandPaletteModelTest() {
        t.getChildren().addAll(p, n);
        m.getChildren().add(f);
        model.getCommands().addAll(s, d, t, m);
        model.open();
    }

    private static RXCommand command(String text, String section, String... keywords) {
        RXCommand command = new RXCommand(text, event -> {
        });
        command.setSection(section);
        command.getKeywords().addAll(keywords);
        return command;
    }

    private String letter(RXCommand command) {
        return command == s ? "S" : command == d ? "D" : command == t ? "T" : command == p ? "P"
                : command == n ? "N" : command == m ? "M" : command == f ? "F" : command.getText();
    }

    private String rows() {
        return model.getSnapshot().rows().stream().map(row -> letter(row.command())).collect(Collectors.joining());
    }

    private String active() {
        Row row = model.getSnapshot().activeRow();
        return row == null ? "" : letter(row.command());
    }

    private Object sectionOf(RXCommand command) {
        return model.getSnapshot().rows().stream().filter(row -> row.command() == command)
                .findFirst().orElseThrow().section();
    }

    private Row rowOf(RXCommand command) {
        return model.getSnapshot().rows().stream().filter(row -> row.command() == command)
                .findFirst().orElseThrow();
    }

    // Runs a command as the palette does, once the user has chosen it.
    private void run(RXCommand command) {
        model.open();
        model.setQuery(command.getText());
        Row row = rowOf(command);
        assertTrue(model.canRun(row));
        model.close();
        model.addRecent(row);
    }

    // ==================== Search ====================

    @ParameterizedTest
    @CsvSource(value = {
            "'', SDTM, S", "switch, SPN, S", "swb, S, S", "dark, PN, P", "night, PN, P", "开关, S, S",
            "fade, F, F", "zzzz, '', ''", "theme, T, T",
            // Compared without regard to case, to full-width forms and to blanks around it.
            "'  DARK ', PN, P", "ｓｗｉｔｃｈ, SPN, S",
            // A heading and the text of the parent are not searched, and words are not split.
            "navigation, '', ''", "theme dark, '', ''",
            // Typed text is not a pattern.
            "., '', ''", "(, '', ''"})
    void findsTheSameRowsForTheSameQuery(String query, String rows, String active) {
        model.setQuery(query);
        assertEquals(rows, rows());
        assertEquals(active, active());
    }

    @Test
    void ranksEqualTextThenEqualKeywordThenContainedTextThenContainedKeyword() {
        RXCommand keywordContains = command("First", null, "xsbx");
        RXCommand textContains = command("Usb", null);
        RXCommand textEquals = command("SB", null);
        model.getCommands().setAll(keywordContains, textContains, s, textEquals);
        model.setQuery("sb");
        assertEquals(List.of(textEquals, s, textContains, keywordContains),
                model.getSnapshot().rows().stream().map(Row::command).toList());
        assertEquals(List.of(true, false, true, false),
                model.getSnapshot().rows().stream().map(Row::titleHit).toList());
    }

    @Test
    void looksForScatteredLettersOnlyInTheTextAndOnlyWhenNothingElseMatches() {
        RXCommand keywordOnly = command("Other", null, "s-w-b");
        RXCommand emoji = command("A \uD83D\uDE00 smile \uD83D\uDE80 b", null);
        model.getCommands().addAll(keywordOnly, emoji);
        model.setQuery("swb");
        assertEquals("S", rows());
        assertFalse(rowOf(s).titleHit());
        model.setQuery("\uD83D\uDE00\uD83D\uDE80b");
        assertSame(emoji, model.getSnapshot().activeRow().command());
        // Half of a supplementary character is no match.
        model.setQuery("\uD83D\uDE80\uD83D\uDE00");
        assertEquals("", rows());
    }

    @Test
    void keywordsAreComparedOneByOneAndFollowTheirList() {
        model.setQuery("toggle 开关");
        assertEquals("", rows());
        s.getKeywords().addAll(null, " ", "Toggle 开关");
        assertEquals("S", rows());
        assertEquals("", active(), "a change of the commands must not choose a row");
        s.getKeywords().clear();
        assertEquals("", rows());
    }

    // ==================== Structure ====================

    @Test
    void ignoresWhatHasNoPlaceUntilItGetsOne() {
        RXCommand grandchild = command("Deep", null);
        RXCommand nested = command("Nested", null);
        nested.getChildren().add(grandchild);
        t.getChildren().addAll(null, p, t, nested);
        model.getCommands().addAll(null, s, n);
        assertEquals("SDTM", rows());
        model.setQuery("e");
        assertFalse(rows().contains("Deep") || rows().contains("Nested"));
        nested.getChildren().clear();
        assertTrue(rows().contains("Nested"));
    }

    @Test
    void untitledCommandsAndTheirChildrenAreLeftOutUntilTheyHaveAText() {
        t.setText(" \u3000");
        s.setText(null);
        assertEquals("DM", rows());
        model.setQuery("dark");
        assertEquals("", rows());
        t.setText("Theme");
        assertEquals("PN", rows());
    }

    @Test
    void commandsWithoutAnActionAreListedButCannotBeChosen() {
        s.setOnAction(null);
        t.getChildren().forEach(child -> child.setText(""));
        model.open();
        assertEquals("SDTM", rows());
        assertFalse(rowOf(s).available());
        // Still a command with children, so its own handler does not count.
        assertFalse(rowOf(t).available());
        assertTrue(rowOf(t).branch());
        assertEquals("D", active());
        t.getChildren().clear();
        assertTrue(rowOf(t).available());
        assertFalse(rowOf(t).branch());
    }

    @Test
    void aDisabledParentDisablesItsChildren() {
        t.setDisable(true);
        model.setQuery("dark");
        assertEquals("PN", rows());
        assertEquals("", active());
        model.move(true);
        model.point(p);
        assertEquals("", active());
        t.setDisable(false);
        assertEquals("", active());
        model.move(true);
        assertEquals("P", active());
    }

    // ==================== Active row ====================

    @Test
    void movesOverDisabledRowsAndStopsAtTheEnds() {
        d.setDisable(true);
        m.setDisable(true);
        model.move(true);
        assertEquals("T", active());
        long revision = model.getSnapshot().revision();
        model.move(true);
        assertEquals(revision, model.getSnapshot().revision());
        model.move(false);
        model.move(false);
        assertEquals("S", active());
    }

    @Test
    void withoutAnActiveRowItStartsFromTheEndItMovesFrom() {
        model.getCommands().remove(s);
        assertEquals("", active());
        model.move(false);
        assertEquals("M", active());
        model.getCommands().remove(m);
        model.move(true);
        assertEquals("D", active());
    }

    @Test
    void keepsTheActiveRowThroughChangesThatLeaveItsActionAlone() {
        model.move(true);
        d.setText("Dashboard");
        d.setGraphic(null);
        d.setSection("Pages");
        model.getCommands().setAll(m, d, t);
        assertEquals("MDT", rows());
        assertEquals("D", active());
        assertEquals(1, model.getSnapshot().active());
    }

    @Test
    void dropsTheActiveRowOnceItStandsForSomethingElse() {
        // The same place and text, another command.
        model.getCommands().set(0, command("RXSwitchButton", "Navigation"));
        assertEquals("", active());

        model.move(true);
        model.move(true);
        assertEquals("D", active());
        d.setOnAction(event -> {
        });
        assertEquals("", active());

        model.point(d);
        d.getChildren().add(command("Child", null));
        assertEquals("", active());
        d.getChildren().clear();

        model.point(d);
        d.setDisable(true);
        assertEquals("", active());

        model.setQuery("fade");
        assertEquals("F", active());
        m.getChildren().remove(f);
        t.getChildren().add(f);
        assertEquals("F", rows());
        assertEquals("", active());
    }

    @Test
    void aRowShownEarlierRunsOnlyWhileItStandsForTheSameAction() {
        model.setQuery("dark");
        Row row = model.getSnapshot().activeRow();
        assertTrue(model.canRun(row));
        model.close();
        assertTrue(model.canRun(row));
        t.setDisable(true);
        assertFalse(model.canRun(row));
        t.setDisable(false);
        p.setText("Dark");
        assertTrue(model.canRun(row));
        p.setText("");
        assertFalse(model.canRun(row));
        p.setText("Dark");
        t.getChildren().remove(p);
        assertFalse(model.canRun(row));
        m.getChildren().add(p);
        assertFalse(model.canRun(row));
    }

    @Test
    void followsABoundDisable() {
        SimpleBooleanProperty blocked = new SimpleBooleanProperty();
        s.disableProperty().bind(blocked);
        model.open();
        for (int i = 0; i < 2; i++) {
            blocked.set(true);
            assertFalse(rowOf(s).available());
            blocked.set(false);
            assertTrue(rowOf(s).available());
        }
    }

    // ==================== Level ====================

    @Test
    void goesIntoACommandAndBackToWhereItWas() {
        model.setQuery("CHANGE");
        model.move(true);
        assertEquals("M", active());
        model.move(false);
        model.enter(m);
        assertEquals("", model.getSnapshot().query());
        assertSame(t, model.getSnapshot().level());
        assertEquals("PN", rows());
        assertEquals("P", active());
        assertNull(sectionOf(p));
        model.setQuery("nord");
        assertEquals("N", rows());
        model.setQuery("fade");
        assertEquals("", rows());

        assertTrue(model.back());
        Snapshot back = model.getSnapshot();
        assertEquals(Kind.BACK, back.kind());
        assertEquals("CHANGE", back.query());
        assertEquals("TM", rows());
        assertEquals("T", active());
        assertEquals(1, back.first());
        assertFalse(model.back());
    }

    @Test
    void onlyACommandWithChildrenIsEntered() {
        model.enter(null);
        assertNull(model.getSnapshot().level());
        model.point(t);
        p.setDisable(true);
        n.setDisable(true);
        model.enter(null);
        assertEquals("PN", rows());
        assertEquals("", active());
    }

    @Test
    void leavesALevelWhoseCommandIsGone() {
        List<Runnable> changes = List.of(
                () -> model.getCommands().remove(t), () -> t.setDisable(true),
                () -> t.getChildren().clear(), () -> t.setText(""), () -> t.getChildren().forEach(c -> c.setText("")));
        for (Runnable change : changes) {
            model.getCommands().setAll(s, d, t, m);
            t.setText("Change theme");
            t.setDisable(false);
            p.setText("Switch to Primer Dark");
            n.setText("Switch to Nord Dark");
            t.getChildren().setAll(p, n);
            model.open();
            model.setQuery("change");
            model.enter(t);
            assertSame(t, model.getSnapshot().level());
            change.run();
            assertNull(model.getSnapshot().level());
            assertEquals("change", model.getSnapshot().query());
            assertEquals("", active());
        }
    }

    @Test
    void reportingTheSameQueryBackChangesNothing() {
        model.point(t);
        model.enter(null);
        model.move(true);
        long revision = model.getSnapshot().revision();
        model.setQuery("");
        assertEquals(revision, model.getSnapshot().revision());
        assertEquals("N", active());
    }

    // ==================== Sections and recent commands ====================

    @Test
    void recentCommandsComeFirstAndOnlyOnce() {
        run(s);
        run(p);
        run(s);
        model.open();
        assertEquals(List.of(s, p), model.getRecentCommands());
        assertEquals("SPDTM", rows());
        assertEquals("S", active());
        assertEquals(DefaultSection.RECENT, sectionOf(p));
        assertSame(t, rowOf(p).parent());
        assertEquals("Navigation", sectionOf(d));
        assertEquals("Appearance", sectionOf(m));
        run(f);
        run(d);
        assertEquals(List.of(d, f, s), model.getRecentCommands());
        model.open();
        model.setQuery("dark");
        assertNull(sectionOf(p));
    }

    @Test
    void headingsAppearOnlyWhenSomethingNeedsOne() {
        for (RXCommand command : model.getCommands()) {
            command.setSection(" ");
        }
        assertNull(sectionOf(s));
        d.setSection("Pages");
        assertEquals(DefaultSection.COMMANDS, sectionOf(s));
        assertEquals("Pages", sectionOf(d));
        d.setSection(null);
        run(f);
        model.open();
        assertEquals(DefaultSection.RECENT, sectionOf(f));
        assertEquals(DefaultSection.COMMANDS, sectionOf(s));
    }

    @Test
    void capacityCutsTheRecentCommandsAndDoesNotBringThemBack() {
        run(s);
        run(d);
        run(p);
        model.setRecentCapacity(2);
        assertEquals(List.of(p, d), model.getRecentCommands());
        model.setRecentCapacity(5);
        assertEquals(List.of(p, d), model.getRecentCommands());
        model.setRecentCapacity(-1);
        assertTrue(model.getRecentCommands().isEmpty());
        run(s);
        assertTrue(model.getRecentCommands().isEmpty());
        model.setRecentCapacity(1);
        run(s);
        model.clearRecents();
        assertTrue(model.getRecentCommands().isEmpty());
    }

    @Test
    void aRecentCommandIsForgottenOnceItIsAnotherAction() {
        List<Runnable> changes = List.of(
                () -> model.getCommands().remove(t), () -> t.getChildren().remove(p),
                () -> p.setOnAction(event -> {
                }), () -> p.getChildren().add(command("Child", null)),
                () -> t.getChildren().set(0, command("Switch to Primer Dark", null)));
        for (Runnable change : changes) {
            p.getChildren().clear();
            t.getChildren().setAll(p, n);
            model.getCommands().setAll(s, d, t, m);
            run(p);
            assertEquals(List.of(p), model.getRecentCommands());
            // The palette is closed here: forgetting must not wait until it opens.
            change.run();
            assertTrue(model.getRecentCommands().isEmpty());
        }
    }

    @Test
    void aDisabledOrRenamedRecentCommandIsKept() {
        run(p);
        p.setDisable(true);
        p.setText("Dark");
        model.open();
        assertEquals("SDTM", rows());
        assertEquals(List.of(p), model.getRecentCommands());
        p.setDisable(false);
        assertEquals("PSDTM", rows());
        assertEquals("S", active());
    }

    @Test
    void recentCommandsReportOneChangeForOneRun() {
        List<String> changes = new ArrayList<>();
        model.getRecentCommands().addListener((ListChangeListener<RXCommand>) change ->
                changes.add(change.getList().stream().map(this::letter).collect(Collectors.joining())));
        run(s);
        run(p);
        run(p);
        d.setText("Dashboard");
        assertEquals(List.of("S", "PS"), changes);
    }

    // ==================== Session ====================

    @Test
    void opensAtTheRootAndClosesWithoutRows() {
        model.point(t);
        model.enter(null);
        model.setQuery("nord");
        model.close();
        assertEquals(Kind.CLOSE, model.getSnapshot().kind());
        assertEquals("", rows());
        s.setText("Switch");
        model.setQuery("dark");
        assertEquals("", rows());
        model.open();
        assertEquals("SDTM", rows());
        assertEquals("S", active());
        assertEquals("", model.getSnapshot().query());
    }

    @Test
    void stopsListeningToCommandsThatWereRemoved() {
        model.getCommands().remove(t);
        long revision = model.getSnapshot().revision();
        t.setText("Other");
        t.getChildren().clear();
        p.setDisable(true);
        p.getKeywords().clear();
        assertEquals(revision, model.getSnapshot().revision());
    }
}
