package io.github.leewyatt.rxcontrols.utils.validation;

import javafx.application.Platform;
import javafx.util.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The six timing scripts of a user name lookup and a Next button, in real
 * time on the JavaFX Application Thread, with the platform's own timers. The
 * lookup is answered from the test thread, the way a background thread
 * answers. Each script reports which names were looked up and with which name
 * the form went on, at the moments that matter; the guarantee is that the
 * form goes on only with a name that was looked up and found free. Two more
 * tests cover the timers: the quiet period and the timeout. No window is
 * opened.
 */
class RXValidatorRealTimeTest {

    private static final long TIMEOUT_SECONDS = 15;
    private static final long QUIET_PERIOD = (long) RXCheck.DEFAULT_ASYNC_DELAY.toMillis();

    private final FakeUsernameService service = new FakeUsernameService();
    private final List<String> navigations = new ArrayList<>();
    private SignUpForm form;
    private RXValidator validator;

    @BeforeAll
    static void startToolkit() {
        try {
            Platform.startup(() -> {
            });
        } catch (IllegalStateException alreadyStarted) {
            // One toolkit per JVM.
        }
        Platform.setImplicitExit(false);
    }

    private void setUpForm() {
        fx(() -> {
            form = new SignUpForm();
            validator = new RXValidator();
            form.install(validator, service);
            form.fillAllButUsername();
            validator.getStatus();
        });
    }

    @AfterEach
    void close() {
        fx(() -> validator.dispose());
    }

    // ==================== Actions ====================

    private void type(String name) {
        fx(() -> form.username.set(name));
    }

    private void clickNext() {
        fx(this::next);
    }

    private void next() {
        validator.validate(outcome -> {
            if (outcome == RXValidationOutcome.PASSED) {
                navigations.add(form.username.get());
            }
        });
    }

    /** Lets more than the quiet period pass, and the timers that became due run. */
    private void passQuietPeriod() {
        sleep(QUIET_PERIOD * 2);
        flush();
    }

    /** Lets the answers that wait for the FX thread arrive. */
    private void deliver() {
        flush();
        flush();
    }

    private void answerOpen(boolean free) {
        service.answerOpen(free);
        deliver();
    }

    private void typeAndVerify(String name) {
        type(name);
        waitFor("the lookup of " + name, () -> service.requests().size() == 1);
        answerOpen(true);
        waitFor(name + " verified", () -> form.usernameCheck.getStatus() == RXValidationStatus.VALID);
    }

    private List<String> navigations() {
        return call(() -> List.copyOf(navigations));
    }

    // ==================== Scripts ====================

    @Test
    void s1_nextInsideTheQuietPeriodChecksTheNewNameAtOnceAndGoesOnOnlyWithIt() {
        setUpForm();
        typeAndVerify("abc");
        fx(() -> {
            form.username.set("abd");
            next();
        });
        List<String> afterClick = navigations();
        int sentByClick = service.requests().size() - 1;
        passQuietPeriod();
        answerOpen(true);
        List<String> afterAnswer = navigations();
        if (afterAnswer.isEmpty()) {
            clickNext();
        }

        assertEquals("lookups=[abc, abd] sentByClick=1 afterClick=[] afterAnswer=[abd] end=[abd]",
                "lookups=" + service.requestedNames() + " sentByClick=" + sentByClick
                        + " afterClick=" + afterClick + " afterAnswer=" + afterAnswer + " end=" + navigations());
    }

    @Test
    void s2a_aLateAnswerForTheOldNameInsideTheQuietPeriodDoesNotLetTheNewNameThrough() {
        setUpForm();
        service.setCancellable(false);
        type("abc");
        waitFor("the lookup of abc", () -> service.requests().size() == 1);
        type("abd");
        service.request(0).answer(true);
        deliver();
        clickNext();
        List<String> afterClick = navigations();
        passQuietPeriod();
        answerOpen(false);

        assertEquals("lookups=[abc, abd] afterClick=[] end=[]",
                "lookups=" + service.requestedNames() + " afterClick=" + afterClick + " end=" + navigations());
    }

    @Test
    void s2b_anAnswerAlreadyQueuedForTheOldNameIsDropped() {
        setUpForm();
        service.setCancellable(false);
        type("abc");
        waitFor("the lookup of abc", () -> service.requests().size() == 1);
        fx(() -> {
            service.request(0).answer(true);
            form.username.set("abd");
            next();
        });
        deliver();
        List<String> afterClick = navigations();
        passQuietPeriod();
        answerOpen(false);

        assertEquals("lookups=[abc, abd] afterClick=[] end=[]",
                "lookups=" + service.requestedNames() + " afterClick=" + afterClick + " end=" + navigations());
    }

    @Test
    void s4a_twoClicksWhileWaitingSendOneLookupAndGoOnOnce() {
        setUpForm();
        type("abc");
        fx(() -> {
            next();
            next();
        });
        passQuietPeriod();
        answerOpen(true);
        List<String> afterAnswer = navigations();
        if (afterAnswer.isEmpty()) {
            clickNext();
        }

        assertEquals("lookups=[abc] afterAnswer=[abc] end=[abc]",
                "lookups=" + service.requestedNames() + " afterAnswer=" + afterAnswer + " end=" + navigations());
    }

    @Test
    void s4b_anEditWhileWaitingStopsTheFormFromGoingOnByItself() {
        setUpForm();
        service.setCancellable(false);
        type("abc");
        clickNext();
        passQuietPeriod();
        type("abd");
        service.request(0).answer(true);
        deliver();
        waitFor("the lookup of abd", () -> service.requests().size() == 2);
        answerOpen(true);
        List<String> afterAnswers = navigations();
        clickNext();

        assertEquals("lookups=[abc, abd] afterAnswers=[] end=[abd]",
                "lookups=" + service.requestedNames() + " afterAnswers=" + afterAnswers + " end=" + navigations());
    }

    @Test
    void s5_nextAfterAFailedLookupAsksAgain() {
        setUpForm();
        type("abc");
        waitFor("the lookup of abc", () -> service.requests().size() == 1);
        service.request(0).fail(new IOException("offline"));
        deliver();
        clickNext();
        List<String> afterFailure = navigations();
        passQuietPeriod();
        answerOpen(true);
        List<String> afterRetry = navigations();
        if (afterRetry.isEmpty()) {
            clickNext();
        }

        assertEquals("lookups=[abc, abc] afterFailure=[] end=[abc]",
                "lookups=" + service.requestedNames() + " afterFailure=" + afterFailure + " end=" + navigations());
    }

    // ==================== Timers ====================

    @Test
    void anEditWithinTheQuietPeriodLooksUpOnlyTheLastName() {
        setUpForm();
        fx(() -> {
            form.username.set("abc");
            form.username.set("abd");
        });
        passQuietPeriod();
        waitFor("a lookup", () -> !service.requests().isEmpty());
        passQuietPeriod();

        assertEquals("lookups=[abd]", "lookups=" + service.requestedNames());
    }

    @Test
    void aLookupWithoutAnAnswerInTimeFailsIsCancelledAndIgnoresItsLateAnswer() {
        setUpForm();
        fx(() -> form.usernameCheck.asyncTimeout(Duration.millis(QUIET_PERIOD)));
        type("abc");
        waitFor("the lookup of abc", () -> service.requests().size() == 1);
        waitFor("the timeout", () -> form.usernameCheck.getStatus() == RXValidationStatus.FAILED);
        String failure = call(() -> form.usernameCheck.getFailure().getClass().getSimpleName());
        boolean cancelRequested = service.request(0).cancelRequested();
        service.request(0).answer(true);
        deliver();

        assertEquals("failure=TimeoutException cancelRequested=true status=FAILED messages=["
                        + SignUpForm.USERNAME_UNCHECKED + "]",
                "failure=" + failure + " cancelRequested=" + cancelRequested
                        + " status=" + call(form.usernameCheck::getStatus)
                        + " messages=" + call(() -> form.usernameCheck.getMessages().stream()
                        .map(RXValidationMessage::text).toList()));
    }

    // ==================== FX thread ====================

    private static void fx(Runnable action) {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Platform.runLater(() -> {
            try {
                action.run();
            } catch (Throwable t) {
                failure.set(t);
            } finally {
                done.countDown();
            }
        });
        try {
            if (!done.await(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                throw new AssertionError("The FX thread did not respond");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
        Throwable thrown = failure.get();
        if (thrown instanceof Error error) {
            throw error;
        }
        if (thrown instanceof RuntimeException runtime) {
            throw runtime;
        }
    }

    private static <T> T call(Supplier<T> supplier) {
        AtomicReference<T> result = new AtomicReference<>();
        fx(() -> result.set(supplier.get()));
        return result.get();
    }

    private static void flush() {
        fx(() -> {
        });
    }

    private static void waitFor(String what, BooleanSupplier condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(TIMEOUT_SECONDS);
        while (System.nanoTime() < deadline) {
            if (call(condition::getAsBoolean)) {
                return;
            }
            sleep(10);
        }
        throw new AssertionError("Not reached within " + TIMEOUT_SECONDS + " s: " + what);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AssertionError(e);
        }
    }
}
