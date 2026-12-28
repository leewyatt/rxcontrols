package io.github.leewyatt.rxcontrols;

import io.github.leewyatt.rxcontrols.skins.RXSearchFieldSkin;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static io.github.leewyatt.rxcontrols.SearchFieldHarness.runOnFx;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests the suggestion requests of {@link RXSearchField}: answers that arrive late or
 * out of order, what drops an answer in flight, cancellation, the ways a factory can
 * answer, where the highlight and the scroll position go when an answer arrives, and
 * the request delay.
 */
public class RXSearchFieldAsyncTest {

    /**
     * Starts the JavaFX toolkit before constructing controls.
     *
     * @throws InterruptedException if the startup wait is interrupted
     */
    @BeforeAll
    public static void startToolkit() throws InterruptedException {
        SearchFieldHarness.startToolkit();
    }

    // ==================== Order of answers ====================

    @Test
    public void onlyTheAnswerForTheCurrentTextCounts() throws InterruptedException {
        for (boolean newerFirst : new boolean[] {true, false}) {
            runOnFx(() -> {
                SearchFieldHarness<String> h = new SearchFieldHarness<>();
                try {
                    // Plain stages, so the older answer can still complete after it was dropped.
                    List<CompletableFuture<List<String>>> sources = new ArrayList<>();
                    h.field.setSuggestionFactory(query -> {
                        h.queries.add(query);
                        CompletableFuture<List<String>> source = new CompletableFuture<>();
                        sources.add(source);
                        return source.minimalCompletionStage();
                    });
                    h.field.getHistory().setAll("javafx");
                    h.field.setText("ja");
                    assertEquals(List.of("h:javafx"), h.rows(), "recent searches show at once");
                    assertTrue(h.field.isLoading());
                    h.field.setText("java");
                    assertEquals(List.of("ja", "java"), h.queries);
                    assertTrue(h.field.isLoading());

                    if (newerFirst) {
                        sources.get(1).complete(List.of("java 17", "javac"));
                        sources.get(0).complete(List.of("jakarta"));
                    } else {
                        sources.get(0).complete(List.of("jakarta"));
                        assertEquals(List.of("h:javafx"), h.rows(), "the older answer is dropped");
                        assertTrue(h.field.isLoading(), "the current request is still on its way");
                        sources.get(1).complete(List.of("java 17", "javac"));
                    }
                    assertEquals(List.of("h:javafx", "s:java 17", "s:javac"), h.rows());
                    assertFalse(h.field.isLoading());
                    assertNull(h.field.getError());

                    sources.get(0).completeExceptionally(new IOException("late"));
                    assertNull(h.field.getError(), "an older failure is not shown either");
                    assertEquals(List.of("javafx"), h.field.getHistory(), "answers record nothing");
                } finally {
                    h.close();
                }
            });
        }
    }

    @Test
    public void errorContentShowsInPlaceOfTheFailureMessage() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.setText("java");
                h.lastFuture().completeExceptionally(new IOException("offline"));
                assertEquals(List.of("!"), h.rows(), "without rows the popup shows the status alone");
                assertEquals("Couldn't load suggestions", ((Label) h.statusSlot().lookup(".message")).getText());

                Label custom = new Label("Offline");
                h.field.setErrorContent(custom);
                assertSame(h.statusSlot(), custom.getParent(), "set while the failure shows");
                assertNull(h.statusSlot().lookup(".message"));
                assertTrue(h.popupOpen());

                h.field.appendText("f");
                assertNull(h.field.getError(), "typing starts a new round");
                assertFalse(h.popupOpen(), "and nothing is left to show");
                h.lastFuture().complete(List.of("javafx"));
                assertEquals(List.of("s:javafx"), h.rows(), "an answer shows no status");

                h.field.setErrorContent(null);
                assertNull(custom.getParent(), "the node goes back to the application");

                h.field.setErrorContent(custom);
                h.field.setSkin(null);
                assertNull(custom.getParent(), "a removed skin keeps no node of the application");
                assertFalse(h.popupOpen(), "and closes its popup");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void cellFactoryDrawsTheRowsOfThePopup() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.setCellFactory(view -> new RXSearchFieldCell<>() {
                    private final Label recent = new Label();

                    @Override
                    protected void updateHistory(String text) {
                        recent.setText("recent " + text);
                        showHistoryContent(recent);
                    }
                });
                h.field.getHistory().setAll("javafx", "java 17");
                h.pressInField();
                assertEquals(List.of("h:javafx", "h:java 17"), h.rows());
                Label inner = (Label) h.cell(1).lookup(".history-container > .content-slot > .label");
                assertNotNull(inner, "the application's node is in the history row");
                assertEquals("recent java 17", inner.getText());
                assertNotNull(h.cell(1).lookup(".history-container > .remove-button"), "the remove button stays");

                h.field.setCellFactory(null);
                assertEquals("java 17", ((Label) h.cell(1).lookup(".history-label")).getText(),
                        "without a factory the built-in text is back");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aFailureLeavesTheRecentSearchesUsable() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.getHistory().setAll("javafx");
                h.field.setText("java");
                IOException failure = new IOException("offline");
                h.lastFuture().completeExceptionally(failure);
                assertSame(failure, h.field.getError());
                assertFalse(h.field.isLoading());
                assertEquals(List.of("h:javafx", "!"), h.rows(), "the status shows under the recent searches");

                assertTrue(h.key(KeyCode.DOWN));
                assertTrue(h.key(KeyCode.DOWN));
                assertEquals(-1, h.highlight(), "the status is not a row to highlight");
                assertTrue(h.key(KeyCode.ENTER));
                assertEquals("java", h.submitted.get(0).getQuery(), "Enter still submits the text");
                assertNull(h.field.getError(), "submitting starts a new round");
            } finally {
                h.close();
            }
        });
    }

    // ==================== What drops an answer in flight ====================

    @Test
    public void anAnswerInFlightIsDroppedByEveryRoundEnder() throws InterruptedException {
        assertLateAnswerIgnored("clearing the text", h -> h.field.setText(""));
        assertLateAnswerIgnored("Escape", h -> assertTrue(h.key(KeyCode.ESCAPE)));
        assertLateAnswerIgnored("choosing a recent search", h -> {
            h.key(KeyCode.DOWN);
            h.key(KeyCode.ENTER);
            assertEquals(1, h.submitted.size());
        });
        assertLateAnswerIgnored("losing focus", h -> h.field.blurInPlace());
        assertLateAnswerIgnored("a new history list with the same entries",
                h -> h.field.setHistory(FXCollections.observableArrayList("javafx works")));
        assertLateAnswerIgnored("disposing the skin", h -> h.field.setSkin(null));
    }

    private static void assertLateAnswerIgnored(String action, Consumer<SearchFieldHarness<String>> roundEnder)
            throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.getHistory().setAll("javafx works");
                h.field.setText("java");
                CompletableFuture<List<String>> answer = h.lastFuture();
                roundEnder.accept(h);
                boolean open = h.popupOpen();
                List<String> rows = open ? h.rows() : List.of();
                String text = h.field.getText();
                List<String> history = new ArrayList<>(h.field.getHistory());
                int requests = h.queries.size();
                boolean loading = h.field.isLoading();

                answer.complete(List.of("java 17"));
                assertEquals(open, h.popupOpen(), action + ": the popup is as it was");
                assertEquals(rows, open ? h.rows() : List.of(), action + ": the rows are as they were");
                assertEquals(text, h.field.getText(), action);
                assertEquals(history, h.field.getHistory(), action + ": nothing is recorded");
                assertEquals(requests, h.queries.size(), action);
                assertEquals(loading, h.field.isLoading(), action + ": a new list asks again, the rest do not");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aNewSourceIsAskedAtOnceForTheSameText() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                // A plain stage, so the old source can still answer after it was dropped.
                CompletableFuture<List<String>> oldSource = new CompletableFuture<>();
                h.field.setSuggestionFactory(query -> oldSource.minimalCompletionStage());
                h.field.setText("java");
                assertTrue(h.field.isLoading());

                List<String> newQueries = new ArrayList<>();
                h.field.setSuggestionFactory(query -> {
                    newQueries.add(query);
                    return CompletableFuture.completedFuture(List.of("account B"));
                });
                assertEquals(List.of("java"), newQueries, "the new source is asked without waiting");
                assertEquals(List.of("s:account B"), h.rows());

                oldSource.complete(List.of("account A"));
                assertEquals(List.of("s:account B"), h.rows(), "the old source's answer is dropped");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aSkinReplacedWithARequestInFlightLeavesNothingBehind() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.setText("java");
                CompletableFuture<List<String>> oldAnswer = h.lastFuture();
                h.field.setSkin(new RXSearchFieldSkin<>(h.field) {
                });
                SearchFieldHarness.settle(h.field);
                assertFalse(h.field.isLoading());
                assertTrue(oldAnswer.isCancelled());
                assertFalse(h.popupOpen());

                h.field.setText("kotlin");
                h.lastFuture().complete(List.of("kotlin 2"));
                assertEquals(List.of("s:kotlin 2"), h.rows());
                assertTrue(h.key(KeyCode.ENTER));
                assertEquals(1, h.submitted.size(), "only the new skin submits");
                assertEquals(List.of("kotlin"), h.field.getHistory());
            } finally {
                h.close();
            }
        });
    }

    // ==================== Cancellation and release ====================

    @Test
    public void aSupersededRequestIsCancelled() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.setText("j");
                h.field.setText("ja");
                assertTrue(h.futures.get(0).isCancelled());
                assertFalse(h.futures.get(1).isCancelled());
                h.key(KeyCode.ESCAPE);
                assertTrue(h.futures.get(1).isCancelled());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aStageThatNeverCompletesDoesNotKeepTheField() throws InterruptedException {
        List<NotCancellable<List<String>>> stages = new ArrayList<>();
        AtomicReference<WeakReference<RXSearchField<String>>> ref = new AtomicReference<>();
        runOnFx(() -> {
            SearchFieldHarness.FocusableField<String> field = new SearchFieldHarness.FocusableField<>();
            field.setRequestDelay(Duration.ZERO);
            field.setSuggestionFactory(query -> {
                NotCancellable<List<String>> stage = new NotCancellable<>();
                stages.add(stage);
                return stage;
            });
            Scene scene = new Scene(new StackPane(field), 300, 100);
            SearchFieldHarness.settle(field);
            field.focusInPlace();
            field.setText("java");
            assertTrue(field.isLoading());
            field.blurInPlace();
            assertFalse(field.isLoading());
            ((StackPane) scene.getRoot()).getChildren().clear();
            ref.set(new WeakReference<>(field));
        });
        assertEquals(1, stages.size());
        assertTrue(collected(ref.get()), "the pending stage no longer reaches the field");
        runOnFx(() -> stages.get(0).complete(List.of("late")));
    }

    @Test
    public void aSharedHistoryListDoesNotKeepTheField() throws InterruptedException {
        // One list for every search box of the application outlives each of them.
        ObservableList<String> shared = FXCollections.observableArrayList("javafx");
        AtomicReference<WeakReference<RXSearchField<String>>> ref = new AtomicReference<>();
        runOnFx(() -> {
            SearchFieldHarness.FocusableField<String> field = new SearchFieldHarness.FocusableField<>();
            field.setHistory(shared);
            Scene scene = new Scene(new StackPane(field), 300, 100);
            SearchFieldHarness.settle(field);
            assertTrue(field.getSkin() instanceof RXSearchFieldSkin, "precondition: the skin watches the list");
            ((StackPane) scene.getRoot()).getChildren().clear();
            ref.set(new WeakReference<>(field));
        });
        assertTrue(collected(ref.get()), "the shared list does not reach the field");
        runOnFx(() -> shared.add("kotlin"));
    }

    // A stage whose future cannot be had, so it cannot be cancelled.
    private static final class NotCancellable<T> extends CompletableFuture<T> {

        @Override
        public CompletableFuture<T> toCompletableFuture() {
            throw new UnsupportedOperationException();
        }
    }

    // ==================== Ways to answer ====================

    @Test
    public void everyWayAFactoryCanAnswer() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.field.getHistory().setAll("javafx");

                h.useAnswers(query -> Arrays.asList("java 17", null, "javac"));
                h.field.setText("java");
                assertEquals(List.of("h:javafx", "s:java 17", "s:javac"), h.rows(), "null entries are skipped");
                assertFalse(h.field.isLoading());

                h.useAnswers(query -> List.of());
                h.field.setText("jav");
                assertEquals(List.of("h:javafx"), h.rows(), "an empty answer");
                assertNull(h.field.getError());

                h.field.setSuggestionFactory(query -> null);
                h.field.setText("ja");
                assertEquals(List.of("h:javafx"), h.rows(), "null counts as an empty answer");
                assertFalse(h.field.isLoading());
                assertNull(h.field.getError());

                IllegalStateException thrown = new IllegalStateException("no service");
                h.field.setSuggestionFactory(query -> {
                    throw thrown;
                });
                h.field.setText("j");
                assertSame(thrown, h.field.getError(), "a factory that throws fails the round");
                assertFalse(h.field.isLoading());
                assertEquals(List.of("h:javafx", "!"), h.rows());

                IOException cause = new IOException("offline");
                h.field.setSuggestionFactory(query -> CompletableFuture.<List<String>>completedFuture(List.of())
                        .thenApply(list -> {
                            throw new CompletionException(cause);
                        }));
                h.field.setText("jav");
                assertSame(cause, h.field.getError(), "the wrapping CompletionException is taken off");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void anAnswerFromAnotherThreadArrivesOnTheFxThread() throws InterruptedException {
        AtomicReference<SearchFieldHarness<String>> harness = new AtomicReference<>();
        CountDownLatch delivered = new CountDownLatch(1);
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            harness.set(h);
            h.useFutures();
            h.field.loadingProperty().addListener((obs, was, loading) -> {
                if (!loading) {
                    assertTrue(Platform.isFxApplicationThread());
                    delivered.countDown();
                }
            });
            h.field.setText("java");
        });
        SearchFieldHarness<String> h = harness.get();
        Thread worker = new Thread(() -> h.lastFuture().complete(List.of("java 17")));
        worker.start();
        try {
            assertTrue(delivered.await(5, TimeUnit.SECONDS), "the answer reaches the FX thread");
            runOnFx(() -> assertEquals(List.of("s:java 17"), h.rows()));
        } finally {
            runOnFx(h::close);
        }
    }

    // ==================== Highlight and scroll when an answer arrives ====================

    @Test
    public void aHighlightedRecentSearchStaysAndTheListGoesToTheTop() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.getHistory().setAll("java 8");
                h.field.setText("java");
                h.key(KeyCode.DOWN);
                h.lastFuture().complete(numbered("java", 30));
                assertEquals(0, h.highlight());
                assertEquals("java 8", h.field.getText());
                assertEquals(0, h.list().getVisibleRange().firstIndex());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aHighlightedSuggestionFollowsAnEqualOneInTheNewAnswer() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.setText("jav");
                h.lastFuture().complete(List.of("java", "javac"));
                h.field.setText("java");
                assertEquals(List.of("s:java", "s:javac"), h.rows(), "the last answer stays while typing on");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                assertEquals("javac", h.field.getText());

                List<String> answer = new ArrayList<>(numbered("java", 30));
                answer.add("javac");
                h.lastFuture().complete(answer);
                assertEquals(30, h.highlight(), "the highlight moves to the equal suggestion");
                assertEquals("javac", h.field.getText());
                RXListView.VisibleRange range = h.list().getVisibleRange();
                assertTrue(range.firstIndex() <= 30 && 30 <= range.lastIndex(), "and is scrolled into view");
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aHighlightedSuggestionMissingFromTheNewAnswerGoes() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.setText("jav");
                h.lastFuture().complete(List.of("java", "javac"));
                h.field.setText("java");
                h.key(KeyCode.DOWN);
                h.key(KeyCode.DOWN);
                h.lastFuture().complete(numbered("java", 30));
                assertEquals(-1, h.highlight());
                assertEquals("java", h.field.getText(), "the typed text comes back");
                assertEquals(0, h.list().getVisibleRange().firstIndex());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void withoutAHighlightANewAnswerStartsAtTheTop() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.setText("jav");
                h.lastFuture().complete(numbered("jav", 30));
                h.list().scrollTo(25);
                assertTrue(h.list().getVisibleRange().firstIndex() > 0);
                h.field.setText("java");
                h.lastFuture().complete(numbered("java", 30));
                assertEquals(0, h.list().getVisibleRange().firstIndex());
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void tenThousandSuggestionsAreAllThere() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.getHistory().setAll("javafx", "javac");
                h.field.setText("java");
                h.lastFuture().complete(numbered("java", 10_000));
                List<String> rows = h.rows();
                assertEquals(10_002, rows.size());
                assertEquals("s:java 9999", rows.get(rows.size() - 1));
            } finally {
                h.close();
            }
        });
    }

    // ==================== Request delay ====================

    @Test
    public void zeroOrNegativeDelaysAskAtOnce() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                h.useFutures();
                h.field.setText("j");
                assertEquals(List.of("j"), h.queries);
                h.field.setRequestDelay(Duration.millis(-5));
                h.field.setText("ja");
                assertEquals(List.of("j", "ja"), h.queries);
            } finally {
                h.close();
            }
        });
    }

    @Test
    public void aDelayWaitsForTheLastEditAndNullMeansTheDefault() throws InterruptedException {
        AtomicReference<SearchFieldHarness<String>> harness = new AtomicReference<>();
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            harness.set(h);
            h.useFutures();
            h.field.setRequestDelay(null);
            h.field.setText("j");
            h.field.setText("ja");
            assertTrue(h.queries.isEmpty(), "nothing is asked before the delay");
            assertFalse(h.field.isLoading(), "waiting for the delay is not loading");
        });
        SearchFieldHarness<String> h = harness.get();
        try {
            Thread.sleep(480);
            runOnFx(() -> {
                assertEquals(List.of("ja"), h.queries, "a null delay waits the default; one request, for the last text");
                assertTrue(h.field.isLoading());
            });
        } finally {
            runOnFx(h::close);
        }
    }

    @Test
    public void escapeBeforeTheDelayEndsDropsTheRoundAndDownAsksAtOnce() throws InterruptedException {
        AtomicReference<SearchFieldHarness<String>> harness = new AtomicReference<>();
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            harness.set(h);
            h.useFutures();
            h.field.setRequestDelay(Duration.millis(150));
            h.field.setText("java");
            assertTrue(h.key(KeyCode.ESCAPE), "Escape takes the round the user has not seen yet");
            assertEquals("java", h.field.getText(), "and leaves the text");
            assertFalse(h.field.isLoading());
        });
        SearchFieldHarness<String> h = harness.get();
        try {
            Thread.sleep(400);
            runOnFx(() -> {
                assertTrue(h.queries.isEmpty(), "the dropped round asks for nothing");
                assertTrue(h.key(KeyCode.DOWN));
                assertEquals(List.of("java"), h.queries, "Down asks at once, without the delay");
                assertTrue(h.field.isLoading());
                h.key(KeyCode.DOWN);
                assertEquals(1, h.queries.size(), "not again while the answer is on its way");
                h.lastFuture().complete(List.of());
                assertFalse(h.popupOpen(), "nothing to show");
                h.key(KeyCode.DOWN);
                assertEquals(1, h.queries.size(), "nor once the text has its answer");
                assertTrue(h.key(KeyCode.ESCAPE), "with no round left, Escape clears");
                assertEquals("", h.field.getText());
            });
        } finally {
            runOnFx(h::close);
        }
    }

    @Test
    public void compositionStopsTheDebounceBeforeItsDeadline() throws InterruptedException {
        AtomicReference<SearchFieldHarness<String>> harness = new AtomicReference<>();
        CountDownLatch pastDeadline = new CountDownLatch(1);
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            harness.set(h);
            h.useFutures();
            h.field.setRequestDelay(Duration.millis(40));
            h.field.appendText("ja");
            h.compose("bing");
            PauseTransition later = new PauseTransition(Duration.millis(100));
            later.setOnFinished(event -> pastDeadline.countDown());
            later.play();
        });
        try {
            assertTrue(pastDeadline.await(5, TimeUnit.SECONDS));
            runOnFx(() -> {
                SearchFieldHarness<String> h = harness.get();
                assertTrue(h.queries.isEmpty());
                h.field.setRequestDelay(Duration.ZERO);
                h.commit("并");
                assertEquals(List.of("ja并"), h.queries);
            });
        } finally {
            runOnFx(harness.get()::close);
        }
    }

    @Test
    public void compositionDropsAPendingAnswerAndPreservesACompletedFailure() throws InterruptedException {
        runOnFx(() -> {
            SearchFieldHarness<String> h = new SearchFieldHarness<>();
            try {
                CompletableFuture<List<String>> first = new CompletableFuture<>();
                h.field.setSuggestionFactory(query -> first.minimalCompletionStage());
                h.field.appendText("ja");
                h.compose("bing");
                first.complete(List.of("obsolete"));
                assertFalse(h.field.isLoading());
                assertFalse(h.popupOpen());
                h.useFutures();
                h.commit("并");
                IllegalStateException failure = new IllegalStateException();
                h.lastFuture().completeExceptionally(failure);
                List<String> failedRows = h.rows();
                assertFalse(failedRows.isEmpty());
                h.compose("a");
                assertSame(failure, h.field.getError());
                assertEquals(failedRows, h.rows());
                h.commit("a");
                assertNull(h.field.getError());
                assertFalse(h.popupOpen());
                assertEquals(List.of("ja并", "ja并a"), h.queries);
            } finally {
                h.close();
            }
        });
    }

    // ==================== Helpers ====================

    private static List<String> numbered(String prefix, int count) {
        return IntStream.range(0, count).mapToObj(i -> prefix + " " + i).collect(Collectors.toList());
    }

    private static boolean collected(WeakReference<?> ref) throws InterruptedException {
        for (int i = 0; i < 20 && ref.get() != null; i++) {
            System.gc();
            byte[] pressure = new byte[1 << 20];
            pressure[0] = 1;
            Thread.sleep(50);
            runOnFx(() -> {
            });
        }
        return ref.get() == null;
    }
}
