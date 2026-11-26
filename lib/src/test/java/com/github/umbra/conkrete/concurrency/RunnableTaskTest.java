package com.github.umbra.conkrete.concurrency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.github.umbra.conkrete.output.Result;

// Disclosure -> This unit test suite was made with the help of VSCode Copilot.

@SuppressWarnings("null")
class RunnableTaskTest {
    private static class BlockingAction {
        // The latches keep the worker blocked while tests inspect running status and await behavior.
        private final CountDownLatch entered = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);
        private final AtomicReference<String> threadName = new AtomicReference<>();

        void run() {
            threadName.set(Thread.currentThread().getName());
            entered.countDown();
            try {
                release.await();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(exception);
            }
        }

        void release() {
            release.countDown();
        }

        boolean waitUntilEntered() throws InterruptedException {
            return entered.await(2, TimeUnit.SECONDS);
        }
    }

    // --- Constructors and Factories ---
    // -- Action Factory --
    @Test
    void fromActionReturnsRunnableTaskWithWaitingStatus() {
        RunnableTask task = RunnableTask.fromAction(() -> {});

        assertTrue(task.isWaiting());
        assertFalse(task.isRunning());
        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
        assertThrows(IllegalStateException.class, task::result);
    }

    // -- Promise Factory --
    @Test
    void fromPromiseReturnsRunnableTaskWithWaitingStatus() {
        RunnableTask task = RunnableTask.fromPromise(controller -> controller.success());

        assertTrue(task.isWaiting());
        assertFalse(task.isRunning());
        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
        assertThrows(IllegalStateException.class, task::result);
    }

    // -- Package Constructor --
    @Test
    void packageConstructorAcceptsNullStateAndCreatesAState() {
        RunnableTask task = new RunnableTask(null);

        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
        assertThrows(IllegalStateException.class, task::result);
    }

    @Test
    void packageConstructorAcceptsAProvidedState() {
        // Supplying a State models an existing task chain while remaining usable as a standalone task.
        Task head = new Task();
        Task tail = new Task();
        Task.State state = new Task.State(head, tail);

        RunnableTask task = new RunnableTask(state);

        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
    }

    @Test
    void fromActionAcceptsNullAtTheFactoryButNullActionFailsWhenRun() {
        RunnableTask task = RunnableTask.fromAction(null);

        task.runSync();

        Result result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertEquals(1, result.error().getSuppressed().length);
        assertInstanceOf(NullPointerException.class, result.error().getSuppressed()[0]);
    }

    @Test
    void fromPromiseAcceptsNullAtTheFactoryButNullPromiseFailsWhenRun() {
        RunnableTask task = RunnableTask.fromPromise(null);

        task.runSync();

        Result result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertEquals(1, result.error().getSuppressed().length);
        assertInstanceOf(NullPointerException.class, result.error().getSuppressed()[0]);
    }

    // --- Action Execution ---
    // -- Synchronous Actions --
    @Test
    void fromActionRunsTheActionAndCompletesSynchronously() {
        AtomicInteger executions = new AtomicInteger();
        RunnableTask task = RunnableTask.fromAction(executions::incrementAndGet);

        Task returned = task.runSync();

        assertSame(task, returned);
        assertEquals(1, executions.get());
        assertTrue(task.result().success());
        assertEquals(Result.Status.SUCCEEDED, task.result().status());
        assertFalse(task.isRunning());
        assertTrue(task.isWaiting());
    }

    @Test
    void actionRunsOnTheCallingThreadForSynchronousExecution() {
        // Synchronous execution must stay on the test thread rather than handing work to an executor.
        AtomicReference<String> threadName = new AtomicReference<>();
        RunnableTask task = RunnableTask.fromAction(() ->
                threadName.set(Thread.currentThread().getName()));

        task.runSync();

        assertSame(Thread.currentThread().getName(), threadName.get());
        assertTrue(task.result().success());
    }

    @Test
    void runtimeExceptionThrownByActionCreatesFailedTaskResult() {
        RuntimeException original = new IllegalStateException("action failed");
        RunnableTask task = RunnableTask.fromAction(() -> {
            throw original;
        });

        task.runSync();

        Result result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertEquals(1, result.error().getSuppressed().length);
        assertSame(original, result.error().getSuppressed()[0]);
    }

    @Test
    void checkedExceptionWrappedByActionCreatesFailedTaskResult() {
        RuntimeException original = new RuntimeException(new IllegalArgumentException("invalid action"));
        RunnableTask task = RunnableTask.fromAction(() -> {
            throw original;
        });

        task.runSync();

        assertTrue(task.result().failed());
        assertInstanceOf(Task.TaskException.class, task.result().error());
        assertSame(original, task.result().error().getSuppressed()[0]);
    }

    // -- Asynchronous Actions --
    @Test
    void fromActionRunsAndAwaitCompletesAsynchronously() throws InterruptedException {
        AtomicInteger executions = new AtomicInteger();
        RunnableTask task = RunnableTask.fromAction(executions::incrementAndGet);

        Task returned = task.runAsync();
        returned.await(2, TimeUnit.SECONDS);

        assertSame(task, returned);
        assertEquals(1, executions.get());
        assertTrue(task.result().success());
        assertFalse(task.isRunning());
    }

    @Test
    void statusIsRunningWhileAnActionIsBlocked() throws InterruptedException {
        BlockingAction action = new BlockingAction();
        RunnableTask task = RunnableTask.fromAction(action::run);

        task.runAsync();

        // Entry confirms the worker started; keep it blocked while status and result access are checked.
        assertTrue(action.waitUntilEntered());
        assertTrue(task.isRunning());
        assertFalse(task.isWaiting());
        assertEquals(Task.Status.RUNNING, task.status());
        assertThrows(IllegalStateException.class, task::result);

        action.release();
        task.await(2, TimeUnit.SECONDS);
        assertFalse(task.isRunning());
        assertTrue(task.result().success());
    }

    @Test
    void runAsyncUsesTheConfiguredExecutor() throws InterruptedException {
        // A named platform thread makes it possible to verify that runAsync() respects useExecutor().
        BlockingAction action = new BlockingAction();
        RunnableTask task = RunnableTask.fromAction(action::run);
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable ->
                Thread.ofPlatform().name("runnable-task-test-executor").unstarted(runnable));

        try {
            task.useExecutor(executor);

            task.runAsync();

            assertTrue(action.waitUntilEntered());
            assertSame(executor, task.executor());
            assertTrue(action.threadName.get().startsWith("runnable-task-test-executor"));
            action.release();
            task.await(2, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
    }

    // --- Promise Execution ---
    // -- Successful Promises --
    @Test
    void promiseCanCompleteSynchronouslyWithSuccess() {
        AtomicInteger executions = new AtomicInteger();
        RunnableTask task = RunnableTask.fromPromise(controller -> {
            executions.incrementAndGet();
            controller.success();
        });

        task.runSync();

        assertEquals(1, executions.get());
        assertTrue(task.result().success());
        assertEquals(Result.Status.SUCCEEDED, task.result().status());
    }

    @Test
    void promiseCallingSuccessWithNullValueFailsBecauseRunnableTaskIsVoid() {
        // Void tasks allow success(), but a null value is not a valid Void result.
        RunnableTask task = RunnableTask.fromPromise(controller -> controller.success(null));

        task.runSync();

        Result result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertInstanceOf(
                IllegalStateException.class,
                result.error().getSuppressed()[0]);
    }

    @Test
    void promiseCallingSuccessWithAValueFailsBecauseRunnableTaskIsVoid() {
        // Supplying a non-Void value exercises the cast and failure path for void task results.
        RunnableTask task = RunnableTask.fromPromise(controller ->
                controller.success((Void) (Object) "not void"));

        task.runSync();

        Result result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertInstanceOf(
                ClassCastException.class,
                result.error().getSuppressed()[0]);
    }

    // -- Failed Promises --
    @Test
    void promiseFailWrapsTheOriginalException() {
        Exception original = new IllegalArgumentException("promise failed");
        RunnableTask task = RunnableTask.fromPromise(controller -> controller.fail(original));

        task.runSync();

        Result result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertEquals(1, result.error().getSuppressed().length);
        assertSame(original, result.error().getSuppressed()[0]);
    }

    @Test
    void runtimeExceptionThrownByPromiseCreatesFailedTaskResult() {
        RuntimeException original = new IllegalStateException("promise threw");
        RunnableTask task = RunnableTask.fromPromise(controller -> {
            throw original;
        });

        task.runSync();

        Result result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertSame(original, result.error().getSuppressed()[0]);
    }

    @Test
    void checkedExceptionWrappedByPromiseCreatesFailedTaskResult() {
        RuntimeException original = new RuntimeException(new IllegalArgumentException("invalid promise"));
        RunnableTask task = RunnableTask.fromPromise(controller -> {
            throw original;
        });

        task.runSync();

        assertTrue(task.result().failed());
        assertInstanceOf(Task.TaskException.class, task.result().error());
        assertSame(original, task.result().error().getSuppressed()[0]);
    }

    // -- Callback Promises --
    @Test
    void promiseCanCompleteAfterReturningFromTheRunMethod() throws InterruptedException {
        // Retain the controller so the test can complete the task outside its asynchronous run callback.
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<Void>> controllerReference =
                new AtomicReference<>();
        RunnableTask task = RunnableTask.fromPromise(controller -> {
            controllerReference.set(controller);
            callbackReady.countDown();
        });

        task.runAsync();

        assertTrue(callbackReady.await(2, TimeUnit.SECONDS));
        controllerReference.get().success();
        task.await(2, TimeUnit.SECONDS);

        assertTrue(task.result().success());
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (task.isRunning() && System.nanoTime() < deadline) {
            Thread.sleep(1);
        }
        assertFalse(task.isRunning());
    }

    @Test
    void callbackFailureCompletesTheTaskWithFailedResult() throws InterruptedException {
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<Void>> controllerReference =
                new AtomicReference<>();
        Exception original = new IllegalArgumentException("callback failed");
        RunnableTask task = RunnableTask.fromPromise(controller -> {
            controllerReference.set(controller);
            callbackReady.countDown();
        });

        task.runAsync();

        assertTrue(callbackReady.await(2, TimeUnit.SECONDS));
        controllerReference.get().fail(original);
        task.await(2, TimeUnit.SECONDS);

        assertTrue(task.result().failed());
        assertSame(original, task.result().error().getSuppressed()[0]);
    }

    // --- Repeated Runs ---
    // -- Consecutive Runs --
    @Test
    void actionCanRunMoreThanOnceSynchronously() {
        AtomicInteger executions = new AtomicInteger();
        RunnableTask task = RunnableTask.fromAction(executions::incrementAndGet);

        task.runSync();
        task.runSync();

        assertEquals(2, executions.get());
        assertTrue(task.result().success());
    }

    @Test
    void actionCanRunMoreThanOnceAsynchronously() throws InterruptedException {
        AtomicInteger executions = new AtomicInteger();
        RunnableTask task = RunnableTask.fromAction(executions::incrementAndGet);

        task.runAsync().await(2, TimeUnit.SECONDS);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (task.isRunning() && System.nanoTime() < deadline) {
            Thread.sleep(1);
        }
        task.runAsync().await(2, TimeUnit.SECONDS);

        assertEquals(2, executions.get());
        assertTrue(task.result().success());
    }

    @Test
    void firstPromiseFailureIsReplacedByASecondSuccessfulRun() {
        // The promise fails on run one and succeeds on run two, making stale failure state observable.
        AtomicInteger executions = new AtomicInteger();
        RunnableTask task = RunnableTask.fromPromise(controller -> {
            if (executions.getAndIncrement() == 0) {
                controller.fail(new IllegalArgumentException("first run"));
            } else {
                controller.success();
            }
        });

        task.runSync();
        assertTrue(task.result().failed());

        task.runSync();

        assertEquals(2, executions.get());
        assertTrue(task.result().success());
        assertFalse(task.result().failed());
    }

    @Test
    void secondRunIsRejectedWhileRunnableTaskIsRunning() throws InterruptedException {
        BlockingAction action = new BlockingAction();
        RunnableTask task = RunnableTask.fromAction(action::run);

        task.runAsync();
        assertTrue(action.waitUntilEntered());

        // Both execution overloads must reject an overlapping run before the worker is released.
        assertThrows(IllegalStateException.class, task::runSync);
        assertThrows(IllegalStateException.class, task::runAsync);

        action.release();
        task.await(2, TimeUnit.SECONDS);
    }

    // --- Awaiting and Timeout ---
    // -- Timeout and Return Values --
    @Test
    void awaitWithTimeoutReturnsWhileCallbackIsStillBlocked() throws InterruptedException {
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<Void>> controllerReference =
                new AtomicReference<>();
        RunnableTask task = RunnableTask.fromPromise(controller -> {
            controllerReference.set(controller);
            callbackReady.countDown();
        });

        task.runAsync();
        assertTrue(callbackReady.await(2, TimeUnit.SECONDS));

        // This short timeout expires while the callback is intentionally holding the task open.
        Task returned = task.await(25, TimeUnit.MILLISECONDS);

        assertSame(task, returned);
        assertTrue(task.isRunning());

        controllerReference.get().success();
        task.await(2, TimeUnit.SECONDS);
    }

    @Test
    void awaitReturnsTheSameRunnableTaskWhenFinishedSynchronously() {
        RunnableTask task = RunnableTask.fromAction(() -> {});

        task.runSync();

        assertSame(task, task.await());
        assertSame(task, task.await(1, TimeUnit.SECONDS));
    }

    @Test
    void awaitUsesIndefiniteWaitingWhenTimeoutsAreDisabled() throws InterruptedException {
        // Disabling the timeout lets the waiting thread block until the callback completes it explicitly.
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<Void>> controllerReference =
                new AtomicReference<>();
        RunnableTask task = RunnableTask.fromPromise(controller -> {
            controllerReference.set(controller);
            callbackReady.countDown();
        });
        task.disableTimeout();

        task.runAsync();
        assertTrue(callbackReady.await(2, TimeUnit.SECONDS));

        AtomicReference<Throwable> caught = new AtomicReference<>();
        Thread awaitingThread = Thread.ofPlatform().start(() -> {
            try {
                task.await();
            } catch (Throwable throwable) {
                caught.set(throwable);
            }
        });

        awaitingThread.join(25);
        assertEquals(null, caught.get());
        controllerReference.get().success();
        awaitingThread.join(2_000);

        assertFalse(awaitingThread.isAlive());
        assertEquals(null, caught.get());
        assertTrue(task.result().success());
    }

    @Test
    void timedAwaitInterruptThrowsTaskInterruptedException() throws InterruptedException {
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<Void>> controllerReference =
                new AtomicReference<>();
        RunnableTask task = RunnableTask.fromPromise(controller -> {
            controllerReference.set(controller);
            callbackReady.countDown();
        });

        task.runAsync();
        assertTrue(callbackReady.await(2, TimeUnit.SECONDS));

        AtomicReference<Throwable> caught = new AtomicReference<>();
        Thread awaitingThread = Thread.ofPlatform().start(() -> {
            try {
                task.await(5, TimeUnit.SECONDS);
            } catch (Throwable throwable) {
                caught.set(throwable);
            }
        });

        awaitingThread.join(25);
        // Explicit interruption exercises the timed await overload's InterruptedException branch.
        awaitingThread.interrupt();
        awaitingThread.join(2_000);

        assertInstanceOf(Task.TaskInterruptedException.class, caught.get());
        assertTrue(awaitingThread.isInterrupted());

        controllerReference.get().success();
        task.await(2, TimeUnit.SECONDS);
    }

    // --- Configuration ---
    // -- Builder Behavior --
    @Test
    void useExecutorReturnsTheSameRunnableTaskAndStoresTheExecutor() {
        RunnableTask task = RunnableTask.fromAction(() -> {});
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            assertSame(task, task.useExecutor(executor));
            assertSame(executor, task.executor());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void ignoreFailuresReturnsTheSameRunnableTask() {
        RunnableTask task = RunnableTask.fromAction(() -> {});

        assertSame(task, task.ignoreFailures());
    }

    @Test
    void disableTimeoutReturnsTheSameRunnableTask() {
        RunnableTask task = RunnableTask.fromAction(() -> {});

        assertSame(task, task.disableTimeout());
    }
}
