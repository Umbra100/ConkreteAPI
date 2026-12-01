package com.github.umbra.conkrete.concurrency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.github.umbra.conkrete.output.Result;

// Disclosure -> This unit test suite was made with the help of VSCode Copilot.

@SuppressWarnings("null")
class TaskTest {
    private static class CompletingTask extends Task {
        // Track execution and reset counts so repeated-run behavior is observable.
        private final AtomicInteger executions = new AtomicInteger();
        private final AtomicInteger resets = new AtomicInteger();

        @Override
        protected void run() {
            executions.incrementAndGet();
            success();
        }

        @Override
        protected void reset() {
            resets.incrementAndGet();
        }

        void completeWith(Result result) {
            finishResult(result);
        }

        void completeWithFailure(Exception exception) {
            fail(exception);
        }
    }

    private static class BlockingTask extends Task {
        // entered confirms the worker has started; release keeps it running while status and await are checked.
        private final CountDownLatch entered = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);
        private final AtomicReference<String> threadName = new AtomicReference<>();

        @Override
        protected void run() {
            threadName.set(Thread.currentThread().getName());
            entered.countDown();
            try {
                release.await();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                fail(new Task.TaskInterruptedException("blocking task interrupted", exception));
                return;
            }
            success();
        }

        void release() {
            release.countDown();
        }

        boolean waitUntilEntered() throws InterruptedException {
            return entered.await(2, TimeUnit.SECONDS);
        }
    }

    private static class ThrowingTask extends Task {
        // Wrap checked exceptions as unchecked only so the class can throw different exception types through run().
        private final Exception failure;

        ThrowingTask(Exception failure) {
            this.failure = failure;
        }

        @Override
        protected void run() {
            throwAsUnchecked(failure);
        }

        private void throwAsUnchecked(Exception exception) {
            if (exception instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw new RuntimeException(exception);
        }
    }

    private static class LatchWaitingTask extends Task {
        // record the worker thread so tests can interrupt the latch wait inside runTask().
        private final CountDownLatch entered = new CountDownLatch(1);
        private final AtomicReference<Thread> worker = new AtomicReference<>();

        @Override
        protected void run() {
            worker.set(Thread.currentThread());
            entered.countDown();
        }

        boolean waitUntilEntered() throws InterruptedException {
            return entered.await(2, TimeUnit.SECONDS);
        }
    }

    private static class BaseHookTask extends Task {
        void invokeRun() {
            run();
        }

        void invokeReset() {
            reset();
        }
    }

    // --- Constructors ---
    // -- Public and Package Constructors --
    @Test
    void packageConstructorAcceptsNullStateAndCreatesAState() {
        Task task = new Task((Task.State) null);

        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
    }

    @Test
    void packageConstructorAcceptsAProvidedState() {
        // A shared State is the small piece of setup used internally for standalone tasks and future chains.
        Task head = new Task();
        Task tail = new Task();
        Task.State state = new Task.State(head, tail);

        Task task = new Task(state);

        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
    }

    // --- Status ---
    // -- Initial and Running Status --
    @Test
    void newTaskStartsWaitingAndHasNoExecutor() {
        Task task = new Task();

        assertTrue(task.isWaiting());
        assertFalse(task.isRunning());
        assertFalse(task.isFinished());
        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
    }

    @Test
    void isFinishedReflectsWaitingRunningAndFinishedStates() throws InterruptedException {
        Task waitingTask = new Task();
        BlockingTask runningTask = new BlockingTask();
        CompletingTask finishedTask = new CompletingTask();

        assertFalse(waitingTask.isFinished());

        runningTask.runAsync();
        assertTrue(runningTask.waitUntilEntered());
        assertFalse(runningTask.isFinished());
        runningTask.release();
        runningTask.await();
        assertTrue(runningTask.isFinished());

        finishedTask.runSync();
        assertTrue(finishedTask.isFinished());
    }

    @Test
    void isFinishedIsTrueWhenTaskFails() {
        CompletingTask task = new CompletingTask();

        task.completeWithFailure(new IllegalArgumentException("failed"));

        assertTrue(task.isFinished());
        assertTrue(task.result().failed());
    }

    @Test
    void resultThrowsBeforeTheTaskHasRun() {
        Task task = new Task();

        assertThrows(IllegalStateException.class, task::result);
    }

    @Test
    void baseRunAndResetHooksCanBeInvokedBySubclasses() {
        // The base hooks are empty, so invoking them verifies subclass access and normal no-op behavior.
        BaseHookTask task = new BaseHookTask();

        task.invokeRun();
        task.invokeReset();

        assertTrue(task.isWaiting());
        assertFalse(task.isFinished());
    }

    // --- Results ---
    // -- Success and Failure Results --
    @Test
    void runSyncCreatesSuccessfulResultAndUpdatesStatus() {
        CompletingTask task = new CompletingTask();

        Task returned = task.runSync();

        assertSame(task, returned);
        assertTrue(task.result().success());
        assertEquals(Result.Status.SUCCEEDED, task.result().status());
        assertTrue(task.isFinished());
        assertEquals(1, task.executions.get());
    }

    @Test
    void customResultCanBeInstalledSynchronously() {
        // finishResult() is the common protected path used by success() and fail().
        CompletingTask task = new CompletingTask();
        Result custom = new Result(Result.Status.SUCCEEDED);

        task.completeWith(custom);

        assertSame(custom, task.result());
        assertTrue(task.result().success());
    }

    @Test
    void customFailureResultCanBeInstalledSynchronously() {
        CompletingTask task = new CompletingTask();
        Result customFailure = new Result(new IllegalArgumentException("custom"));

        task.completeWith(customFailure);

        assertSame(customFailure, task.result());
        assertTrue(task.result().failed());
    }

    @Test
    void failWrapsTheOriginalExceptionInTaskException() {
        Exception original = new IllegalArgumentException("invalid input");
        CompletingTask task = new CompletingTask();

        task.completeWithFailure(original);

        Result result = task.result();
        assertInstanceOf(Task.TaskException.class, result.error());
        assertSame(original, result.error().getSuppressed()[0]);
    }

    @Test
    void exceptionsThrownByRunAreConvertedToFailedResult() {
        Exception original = new IllegalArgumentException("invalid input");
        ThrowingTask task = new ThrowingTask(original);

        task.runSync();

        Result result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertEquals(1, result.error().getSuppressed().length);
        assertInstanceOf(RuntimeException.class, result.error().getSuppressed()[0]);
    }

    @Test
    void runtimeExceptionThrownByRunIsPreservedAsSuppressedCause() {
        // fail() preserves the original thrown exception under a TaskException wrapper.
        RuntimeException original = new IllegalStateException("boom");
        ThrowingTask task = new ThrowingTask(original);

        task.runSync();

        assertSame(original, task.result().error().getSuppressed()[0]);
    }

    // --- Execution ---
    // -- Asynchronous Execution --
    @Test
    void runAsyncCompletesAndAwaitsSuccessfully() throws InterruptedException {
        CompletingTask task = new CompletingTask();

        Task returned = task.runAsync();

        returned.await();

        assertSame(task, returned);
        assertTrue(task.result().success());
        assertTrue(task.isFinished());
    }

    @Test
    void runAsyncResetsBeforeASecondExecution() throws InterruptedException {
        CompletingTask task = new CompletingTask();

        task.runAsync().await();
        task.runAsync().await();

        assertEquals(2, task.executions.get());
        assertEquals(1, task.resets.get());
        assertTrue(task.result().success());
    }

    @Test
    void statusIsRunningWhileAnAsyncTaskIsBlocked() throws InterruptedException {
        BlockingTask task = new BlockingTask();

        task.runAsync();

        // Waiting only proves the worker entered; release is withheld until running and result assertions finish.
        assertTrue(task.waitUntilEntered());
        assertTrue(task.isRunning());
        assertFalse(task.isFinished());
        assertFalse(task.isWaiting());
        assertEquals(Task.Status.RUNNING, task.status());
        assertThrows(IllegalStateException.class, task::result);

        task.release();
        task.await();
        assertTrue(task.isFinished());
    }

    @Test
    void runAsyncUsesTheConfiguredExecutor() throws InterruptedException {
        // A named platform thread makes it possible to verify that runAsync() respects useExecutor().
        BlockingTask task = new BlockingTask();
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable ->
                Thread.ofPlatform().name("task-test-executor").unstarted(runnable));

        try {
            task.useExecutor(executor);

            task.runAsync();

            assertTrue(task.waitUntilEntered());
            assertSame(executor, task.executor());
            assertTrue(task.threadName.get().startsWith("task-test-executor"));
            task.release();
            task.await();
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void secondRunIsRejectedWhileTheTaskIsRunning() throws InterruptedException {
        BlockingTask task = new BlockingTask();

        task.runAsync();
        assertTrue(task.waitUntilEntered());

        // The running guard is tested before release so neither call can start a second execution.
        assertThrows(IllegalStateException.class, task::runSync);
        assertThrows(IllegalStateException.class, task::runAsync);

        task.release();
        task.await();
    }

    // --- Awaiting ---
    // -- Timeout and Interruption --
    @Test
    void awaitWithTimeoutReturnsWithoutFinishingBlockedTask() throws InterruptedException {
        BlockingTask task = new BlockingTask();

        task.runAsync();
        assertTrue(task.waitUntilEntered());

        // This short timeout should expire while the task is still intentionally blocked.
        Task returned = task.await(25, TimeUnit.MILLISECONDS);

        assertSame(task, returned);
        assertTrue(task.isRunning());
        assertFalse(task.isFinished());

        task.release();
        task.await();
        assertTrue(task.isFinished());
    }

    @Test
    void awaitForcesCurrentThreadToBeInterruptedAndThrowsTaskInterruptedException()
            throws InterruptedException {
        // Use disabled timeouts so CountDownLatch.await() is interrupted directly.
        BlockingTask task = new BlockingTask();
        task.disableTimeout();
        task.runAsync();
        assertTrue(task.waitUntilEntered());

        AtomicReference<Throwable> caught = new AtomicReference<>();
        Thread awaitingThread = Thread.ofPlatform().start(() -> {
            try {
                task.await();
            } catch (Throwable throwable) {
                caught.set(throwable);
            }
        });

        awaitingThread.join(25);
        awaitingThread.interrupt();
        awaitingThread.join(2_000);

        assertInstanceOf(Task.TaskInterruptedException.class, caught.get());
        assertTrue(awaitingThread.isInterrupted());

        task.release();
        task.await();
    }

    @Test
    void timedAwaitInterruptsTheCallingThreadAndThrowsTaskInterruptedException()
            throws InterruptedException {
        // Interrupt a timed await explicitly to exercise the InterruptedException branch of this overload.
        BlockingTask task = new BlockingTask();
        task.runAsync();
        assertTrue(task.waitUntilEntered());

        AtomicReference<Throwable> caught = new AtomicReference<>();
        Thread awaitingThread = Thread.ofPlatform().start(() -> {
            try {
                task.await(5, TimeUnit.SECONDS);
            } catch (Throwable throwable) {
                caught.set(throwable);
            }
        });

        awaitingThread.join(25);
        awaitingThread.interrupt();
        awaitingThread.join(2_000);

        assertInstanceOf(Task.TaskInterruptedException.class, caught.get());
        assertTrue(awaitingThread.isInterrupted());

        task.release();
        task.await();
    }

    @Test
    void interruptingTheWorkerWhileItIsAwaitingItsLatchFailsTheTask()
            throws InterruptedException {
        // Interrupting runTask() itself should end the task as a TaskInterruptedException result.
        LatchWaitingTask task = new LatchWaitingTask();

        task.runAsync();
        assertTrue(task.waitUntilEntered());
        task.worker.get().interrupt();

        task.await();

        assertFalse(task.isRunning());
        assertTrue(task.isFinished());
        assertTrue(task.result().failed());
        assertInstanceOf(Task.TaskException.class, task.result().error());
        assertInstanceOf(
                Task.TaskInterruptedException.class,
                task.result().error().getSuppressed()[0]);
    }

    // --- Reset ---
    // -- Consecutive Runs --
    @Test
    void resetRunsBeforeASecondSynchronousExecution() {
        CompletingTask task = new CompletingTask();

        task.runSync();
        task.runSync();

        assertEquals(2, task.executions.get());
        assertEquals(1, task.resets.get());
        assertTrue(task.result().success());
    }

    @Test
    void resetClearsAPreviousFailureResult() {
        CompletingTask task = new CompletingTask();
        IllegalArgumentException original = new IllegalArgumentException("first failure");

        // The second run should replace the manually installed failure through the normal reset path.
        task.runSync();
        task.completeWithFailure(original);
        task.runSync();

        assertTrue(task.result().success());
        assertEquals(1, task.resets.get());
    }

    @Test
    void customResultCanReplaceResultFromAnExecution() {
        // finishResult() should leave the supplied Result unchanged regardless of result type.
        CompletingTask task = new CompletingTask();
        Result custom = new Result(new IllegalStateException("custom failure"));

        task.completeWith(custom);

        assertSame(custom, task.result());
        assertTrue(task.result().failed());
    }

    // --- Configuration ---
    // -- Result and Builder Behavior --
    @Test
    void successCreatesRequireableSuccessfulResult() {
        CompletingTask task = new CompletingTask();

        task.runSync();

        assertSame(task.result(), task.result().require());
    }

    @Test
    void failCreatesFailedResultWithTaskException() {
        // Calling fail() directly should produce the same wrapped structure as a thrown exception.
        CompletingTask task = new CompletingTask();
        Exception original = new IllegalArgumentException("invalid");

        task.runSync();
        task.completeWithFailure(original);

        Result result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertSame(original, result.error().getSuppressed()[0]);
    }

    @Test
    void useExecutorReturnsTheSameTaskAndStoresTheExecutor() {
        Task task = new Task();
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            assertSame(task, task.useExecutor(executor));
            assertSame(executor, task.executor());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void ignoreFailuresReturnsTheSameTask() {
        Task task = new Task();

        assertSame(task, task.ignoreFailures());
    }

    @Test
    void disableTimeoutReturnsTheSameTask() {
        Task task = new Task();

        assertSame(task, task.disableTimeout());
    }

    @Test
    void awaitReturnsTheSameTaskWhenFinishedSynchronously() {
        CompletingTask task = new CompletingTask();

        task.runSync();

        assertSame(task, task.await());
        assertSame(task, task.await());
    }

    @Test
    void awaitUsesIndefiniteWaitingWhenTimeoutsAreDisabled() throws InterruptedException {
        CompletingTask task = new CompletingTask();
        task.disableTimeout();

        task.runAsync();
        Task returned = task.await();

        assertSame(task, returned);
        assertTrue(task.result().success());
    }

    // --- Exceptions ---
    // -- Nested Exception Types --
    @Test
    void taskInterruptedExceptionSupportsMessageAndCauseConstructors() {
        Exception cause = new IllegalStateException("cause");

        Task.TaskInterruptedException messageException =
                new Task.TaskInterruptedException("interrupted");
        Task.TaskInterruptedException causeException =
                new Task.TaskInterruptedException(cause);
        Task.TaskInterruptedException bothException =
                new Task.TaskInterruptedException("interrupted", cause);

        assertEquals("interrupted", messageException.getMessage());
        assertSame(cause, causeException.getCause());
        assertEquals("interrupted", bothException.getMessage());
        assertSame(cause, bothException.getCause());
    }

    @Test
    void taskExceptionSupportsMessageAndCauseConstructors() {
        Exception cause = new IllegalArgumentException("cause");

        Task.TaskException messageException = new Task.TaskException("failed");
        Task.TaskException causeException = new Task.TaskException(cause);
        Task.TaskException bothException = new Task.TaskException("failed", cause);

        assertEquals("failed", messageException.getMessage());
        assertSame(cause, causeException.getCause());
        assertEquals("failed", bothException.getMessage());
        assertSame(cause, bothException.getCause());
    }
}
