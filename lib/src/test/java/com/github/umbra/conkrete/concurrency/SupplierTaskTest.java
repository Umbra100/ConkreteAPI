package com.github.umbra.conkrete.concurrency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.github.umbra.conkrete.output.DataResult;
import com.github.umbra.conkrete.output.Result;

// Disclosure -> This unit test suite was made with the help of VSCode Copilot.

@SuppressWarnings("null")
class SupplierTaskTest {
    private static class BlockingSupplier {
        // The latches keep the supplier running while tests inspect status and thread behavior.
        private final CountDownLatch entered = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);
        private final AtomicReference<String> threadName = new AtomicReference<>();

        String get() {
            threadName.set(Thread.currentThread().getName());
            entered.countDown();
            try {
                release.await();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new RuntimeException(exception);
            }
            return "released";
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
    void fromActionReturnsSupplierTaskWithWaitingStatus() {
        SupplierTask<String> task = SupplierTask.fromAction(() -> "value");

        assertTrue(task.isWaiting());
        assertFalse(task.isRunning());
        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
        assertThrows(IllegalStateException.class, task::result);
    }

    // -- Promise Factory --
    @Test
    void fromPromiseReturnsSupplierTaskWithWaitingStatus() {
        SupplierTask<String> task = SupplierTask.fromPromise(controller ->
                controller.success("value"));

        assertTrue(task.isWaiting());
        assertFalse(task.isRunning());
        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
        assertThrows(IllegalStateException.class, task::result);
    }

    // -- Package Constructor --
    @Test
    void packageConstructorAcceptsNullStateAndCreatesAState() {
        SupplierTask<String> task = new SupplierTask<>(null);

        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
        assertThrows(IllegalStateException.class, task::result);
    }

    @Test
    void packageConstructorAcceptsAProvidedState() {
        // Supplying a State models a task that is already part of task-chain setup.
        Task head = new Task();
        Task tail = new Task();
        Task.State state = new Task.State(head, tail);

        SupplierTask<String> task = new SupplierTask<>(state);

        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
    }

    @Test
    void fromActionAcceptsNullButNullActionFailsWhenRun() {
        // Factory methods deliberately accept the callback for deferred execution; its null
        // reference is only observed and converted into a failure when run() executes.
        SupplierTask<String> task = SupplierTask.fromAction(null);

        task.runSync();

        assertTrue(task.result().failed());
        assertInstanceOf(Task.TaskException.class, task.result().error());
        assertInstanceOf(NullPointerException.class,
                task.result().error().getSuppressed()[0]);
    }

    @Test
    void fromPromiseAcceptsNullButNullPromiseFailsWhenRun() {
        // Factory setup does not execute the promise; run() first dereferences it,
        // allowing this test to verify the deferred NullPointerException behavior.
        SupplierTask<String> task = SupplierTask.fromPromise(null);

        task.runSync();

        assertTrue(task.result().failed());
        assertInstanceOf(Task.TaskException.class, task.result().error());
        assertInstanceOf(NullPointerException.class,
                task.result().error().getSuppressed()[0]);
    }

    // --- Action Execution ---
    // -- Synchronous Actions --
    @Test
    void fromActionRunsAndReturnsDataSynchronously() {
        AtomicInteger executions = new AtomicInteger();
        SupplierTask<Integer> task = SupplierTask.fromAction(executions::incrementAndGet);

        Task returned = task.runSync();

        assertSame(task, returned);
        assertEquals(1, executions.get());
        assertTrue(task.result().success());
        assertEquals(Result.Status.SUCCEEDED, task.result().status());
        assertEquals(1, task.result().data());
    }

    @Test
    void actionRunsOnTheCallingThreadForSynchronousExecution() {
        AtomicReference<String> threadName = new AtomicReference<>();
        SupplierTask<String> task = SupplierTask.fromAction(() -> {
            threadName.set(Thread.currentThread().getName());
            return "sync";
        });

        task.runSync();

        assertSame(Thread.currentThread().getName(), threadName.get());
        assertEquals("sync", task.result().data());
    }

    @Test
    void actionReturningNullFailsTheTask() {
        SupplierTask<String> task = SupplierTask.fromAction(() -> null);

        task.runSync();

        assertTrue(task.result().failed());
        assertInstanceOf(Task.TaskException.class, task.result().error());
        assertInstanceOf(NullPointerException.class,
                task.result().error().getSuppressed()[0]);
        assertThrows(DataResult.EmptyDataResultException.class, task.result()::data);
    }

    @Test
    void actionCanReturnOptionalEmptyAsSuccessfulData() {
        SupplierTask<Optional<String>> task =
                SupplierTask.fromAction(Optional::empty);

        task.runSync();

        assertTrue(task.result().success());
        assertEquals(Optional.empty(), task.result().data());
    }

    @Test
    void actionPreservesTheReturnedObjectReference() {
        // An Object-valued supplier verifies that the task stores the exact object
        // reference rather than transforming or copying the returned value.
        AtomicReference<Object> value = new AtomicReference<>(new Object());
        SupplierTask<Object> task = SupplierTask.fromAction(value::get);

        task.runSync();

        assertSame(value.get(), task.result().data());
    }

    @Test
    void runtimeExceptionThrownByActionCreatesFailedTaskResult() {
        RuntimeException original = new IllegalStateException("action failed");
        SupplierTask<String> task = SupplierTask.fromAction(() -> {
            throw original;
        });

        task.runSync();

        // Task.runTask() wraps thrown exceptions in TaskException and preserves the
        // original exception as suppressed so callers retain it for diagnostics.
        DataResult<String> result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertEquals(1, result.error().getSuppressed().length);
        assertSame(original, result.error().getSuppressed()[0]);
        assertThrows(DataResult.EmptyDataResultException.class, result::data);
    }

    @Test
    void checkedExceptionWrappedByActionCreatesFailedTaskResult() {
        // The wrapper exception represents code that returns or throws checked
        // exceptions via an unchecked adapter; it must still become the TaskException.
        RuntimeException original =
                new RuntimeException(new IllegalArgumentException("invalid action"));
        SupplierTask<String> task = SupplierTask.fromAction(() -> {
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
        SupplierTask<Integer> task =
                SupplierTask.fromAction(() -> executions.incrementAndGet());

        Task returned = task.runAsync();
        returned.await();

        assertSame(task, returned);
        assertEquals(1, executions.get());
        assertTrue(task.result().success());
        assertEquals(1, task.result().data());
        assertTrue(task.isFinished());
    }

    @Test
    void statusIsRunningWhileAnActionIsBlocked() throws InterruptedException {
        BlockingSupplier action = new BlockingSupplier();
        SupplierTask<String> task = SupplierTask.fromAction(action::get);

        task.runAsync();

        // Entry proves the worker started; the supplier remains blocked while state,
        // running-status, and pre-completion result access are checked.
        assertTrue(action.waitUntilEntered());
        assertTrue(task.isRunning());
        assertFalse(task.isFinished());
        assertFalse(task.isWaiting());
        assertEquals(Task.Status.RUNNING, task.status());
        assertTimeoutPreemptively(Duration.ofSeconds(1),
                () -> assertThrows(IllegalStateException.class, task::result));

        action.release();
        task.await();

        assertTrue(task.isFinished());
        assertTrue(task.result().success());
        assertEquals("released", task.result().data());
    }

    @Test
    void runAsyncUsesTheConfiguredExecutor() throws InterruptedException {
        BlockingSupplier action = new BlockingSupplier();
        SupplierTask<String> task = SupplierTask.fromAction(action::get);
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable ->
                Thread.ofPlatform().name("supplier-task-test-executor").unstarted(runnable));

        try {
            task.useExecutor(executor);
            task.runAsync();

            assertTrue(action.waitUntilEntered());
            assertSame(executor, task.executor());
            assertTrue(action.threadName.get().startsWith("supplier-task-test-executor"));

            action.release();
            task.await();
            assertEquals("released", task.result().data());
        } finally {
            executor.shutdownNow();
        }
    }

    // --- Promise Execution ---
    // -- Successful Promises --
    @Test
    void promiseCanCompleteSynchronouslyWithAValue() {
        SupplierTask<String> task =
                SupplierTask.fromPromise(controller -> controller.success("promise"));

        task.runSync();

        assertTrue(task.result().success());
        assertEquals(Result.Status.SUCCEEDED, task.result().status());
        assertEquals("promise", task.result().data());
    }

    @Test
    void promiseCompletingSynchronouslyWithNullFailsTheTask() {
        SupplierTask<String> task =
                SupplierTask.fromPromise(controller -> controller.success(null));

        task.runSync();

        assertTrue(task.result().failed());
        assertInstanceOf(Task.TaskException.class, task.result().error());
        assertInstanceOf(NullPointerException.class,
                task.result().error().getSuppressed()[0]);
        assertThrows(DataResult.EmptyDataResultException.class, task.result()::data);
    }

    @Test
    void promiseCallingSuccessWithoutAValueFailsForSupplierTask() {
        // SupplierTask differs from RunnableTask: its completion requires an output value,
        // so controller.success() is an invalid completion and must not report success.
        SupplierTask<String> task =
                SupplierTask.fromPromise(controller -> controller.success());

        task.runSync();

        assertTrue(task.result().failed());
        assertInstanceOf(Task.TaskException.class, task.result().error());
        assertInstanceOf(IllegalStateException.class,
                task.result().error().getSuppressed()[0]);
    }

    // -- Failed Promises --
    @Test
    void promiseFailWrapsTheOriginalException() {
        Exception original = new IllegalArgumentException("promise failed");
        SupplierTask<String> task =
                SupplierTask.fromPromise(controller -> controller.fail(original));

        task.runSync();

        // Failed suppliers must clear any output data; querying data on this
        // DataResult therefore raises EmptyDataResultException instead of returning stale data.
        DataResult<String> result = task.result();
        assertTrue(result.failed());
        assertInstanceOf(Task.TaskException.class, result.error());
        assertEquals(1, result.error().getSuppressed().length);
        assertSame(original, result.error().getSuppressed()[0]);
        assertThrows(DataResult.EmptyDataResultException.class, result::data);
    }

    @Test
    void runtimeExceptionThrownByPromiseCreatesFailedTaskResult() {
        RuntimeException original = new IllegalStateException("promise threw");
        SupplierTask<String> task = SupplierTask.fromPromise(controller -> {
            throw original;
        });

        task.runSync();

        assertTrue(task.result().failed());
        assertInstanceOf(Task.TaskException.class, task.result().error());
        assertSame(original, task.result().error().getSuppressed()[0]);
    }

    @Test
    void checkedExceptionWrappedByPromiseCreatesFailedTaskResult() {
        RuntimeException original =
                new RuntimeException(new IllegalArgumentException("invalid promise"));
        SupplierTask<String> task = SupplierTask.fromPromise(controller -> {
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
        // Retaining the controller lets an asynchronous callback finish the supplier
        // after the promise's run() method has already returned.
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<String>> controllerReference =
                new AtomicReference<>();
        SupplierTask<String> task = SupplierTask.fromPromise(controller -> {
            controllerReference.set(controller);
            callbackReady.countDown();
        });

        task.runAsync();

        assertTrue(callbackReady.await(2, TimeUnit.SECONDS));
        controllerReference.get().success("callback");
        task.await();

        assertTrue(task.result().success());
        assertEquals("callback", task.result().data());
        assertTrue(task.isFinished());
    }

    @Test
    void callbackCompletingWithNullFailsTheTask() throws InterruptedException {
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<String>> controllerReference =
                new AtomicReference<>();
        SupplierTask<String> task = SupplierTask.fromPromise(controller -> {
            controllerReference.set(controller);
            callbackReady.countDown();
        });

        task.runAsync();

        assertTrue(callbackReady.await(2, TimeUnit.SECONDS));
        controllerReference.get().success(null);
        task.await();

        assertTrue(task.result().failed());
        assertInstanceOf(Task.TaskException.class, task.result().error());
        assertInstanceOf(NullPointerException.class,
                task.result().error().getSuppressed()[0]);
        assertThrows(DataResult.EmptyDataResultException.class, task.result()::data);
    }

    @Test
    void callbackFailureCompletesTheTaskWithFailedResult() throws InterruptedException {
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<String>> controllerReference =
                new AtomicReference<>();
        Exception original = new IllegalArgumentException("callback failed");
        SupplierTask<String> task = SupplierTask.fromPromise(controller -> {
            controllerReference.set(controller);
            callbackReady.countDown();
        });

        task.runAsync();

        assertTrue(callbackReady.await(2, TimeUnit.SECONDS));
        controllerReference.get().fail(original);
        task.await();

        assertTrue(task.result().failed());
        assertSame(original, task.result().error().getSuppressed()[0]);
        assertThrows(DataResult.EmptyDataResultException.class,
                task.result()::data);
    }

    // --- Repeated Runs ---
    // -- Consecutive Runs --
    @Test
    void actionCanRunMoreThanOnceSynchronously() {
        AtomicInteger executions = new AtomicInteger();
        SupplierTask<Integer> task =
                SupplierTask.fromAction(() -> executions.incrementAndGet());

        task.runSync();
        task.runSync();

        assertEquals(2, executions.get());
        assertEquals(2, task.result().data());
        assertTrue(task.result().success());
    }

    @Test
    void actionCanRunMoreThanOnceAsynchronously() throws InterruptedException {
        AtomicInteger executions = new AtomicInteger();
        SupplierTask<Integer> task =
                SupplierTask.fromAction(() -> executions.incrementAndGet());

        // Wait for the first execution to finish before starting the second; starting
        // while running would exercise the overlap guard instead of repeat execution.
        task.runAsync().await();
        task.runAsync().await();

        assertEquals(2, executions.get());
        assertEquals(2, task.result().data());
        assertTrue(task.result().success());
    }

    @Test
    void firstPromiseFailureIsReplacedByASecondSuccessfulRun() {
        // A second execution must reset both the result and stored data, otherwise a
        // failed first run could leave stale state even when the second run succeeds.
        AtomicInteger executions = new AtomicInteger();
        SupplierTask<Integer> task = SupplierTask.fromPromise(controller -> {
            if (executions.getAndIncrement() == 0) {
                controller.fail(new IllegalArgumentException("first run"));
            } else {
                controller.success(42);
            }
        });

        task.runSync();
        assertTrue(task.result().failed());

        task.runSync();

        assertEquals(2, executions.get());
        assertTrue(task.result().success());
        assertEquals(42, task.result().data());
    }

    @Test
    void secondRunIsRejectedWhileSupplierTaskIsRunning() throws InterruptedException {
        BlockingSupplier action = new BlockingSupplier();
        SupplierTask<String> task = SupplierTask.fromAction(action::get);

        task.runAsync();
        assertTrue(action.waitUntilEntered());

        // Running-task guards reject overlapping executions before either method can
        // submit or invoke another worker.
        assertThrows(IllegalStateException.class, task::runSync);
        assertThrows(IllegalStateException.class, task::runAsync);

        action.release();
        task.await();
    }

    // --- Awaiting and Timeout ---
    // -- Timeout and Return Values --
    @Test
    void awaitWithTimeoutReturnsWhileCallbackIsStillBlocked() throws InterruptedException {
        // A timed await returning does not cancel or complete the supplier; the callback
        // later supplies the value and the second await verifies completion.
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<String>> controllerReference =
                new AtomicReference<>();
        SupplierTask<String> task = SupplierTask.fromPromise(controller -> {
            controllerReference.set(controller);
            callbackReady.countDown();
        });

        task.runAsync();
        assertTrue(callbackReady.await(2, TimeUnit.SECONDS));

        Task returned = task.await(25, TimeUnit.MILLISECONDS);

        assertSame(task, returned);
        assertTrue(task.isRunning());
        assertFalse(task.isFinished());

        controllerReference.get().success("finished");
        task.await();
        assertTrue(task.isFinished());
        assertEquals("finished", task.result().data());
    }

    @Test
    void awaitReturnsTheSameSupplierTaskWhenFinishedSynchronously() {
        SupplierTask<Integer> task = SupplierTask.fromAction(() -> 7);

        task.runSync();

        assertSame(task, task.await());
        assertSame(task, task.await());
        assertEquals(7, task.result().data());
    }

    @Test
    void awaitUsesIndefiniteWaitingWhenTimeoutsAreDisabled() throws InterruptedException {
        // With timeout disabled, the awaiting thread must remain blocked until the
        // callback releases it rather than timing out on its own.
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<String>> controllerReference =
                new AtomicReference<>();
        SupplierTask<String> task = SupplierTask.fromPromise(controller -> {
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

        controllerReference.get().success("indefinite");
        awaitingThread.join(2_000);

        assertFalse(awaitingThread.isAlive());
        assertEquals(null, caught.get());
        assertEquals("indefinite", task.result().data());
    }

    @Test
    void timedAwaitInterruptThrowsTaskInterruptedException() throws InterruptedException {
        // Interrupting the calling thread exercises the await() catch branch separately
        // from interrupting a supplier's worker thread.
        CountDownLatch callbackReady = new CountDownLatch(1);
        AtomicReference<Promise.Controller<String>> controllerReference =
                new AtomicReference<>();
        SupplierTask<String> task = SupplierTask.fromPromise(controller -> {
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
        awaitingThread.interrupt();
        awaitingThread.join(2_000);

        assertInstanceOf(Task.TaskInterruptedException.class, caught.get());
        assertTrue(awaitingThread.isInterrupted());

        controllerReference.get().success("finished");
        task.await();
    }

    @Test
    void interruptingSupplierWorkerFailsTheTask() throws InterruptedException {
        // The promise blocks inside the worker latch. Interrupting that worker causes
        // the promise to throw, exercising runTask()'s exception-to-result conversion.
        CountDownLatch workerReady = new CountDownLatch(1);
        CountDownLatch promiseEntered = new CountDownLatch(1);
        AtomicReference<Thread> worker = new AtomicReference<>();
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable ->
                Thread.ofPlatform().name("supplier-interruption-test").unstarted(() -> {
                    worker.set(Thread.currentThread());
                    workerReady.countDown();
                    runnable.run();
                }));
        SupplierTask<String> task = SupplierTask.fromPromise(controller -> {
            promiseEntered.countDown();
            try {
                new CountDownLatch(1).await();
            } catch (InterruptedException exception) {
                throw new RuntimeException(exception);
            }
        });

        try {
            task.useExecutor(executor);
            task.runAsync();

            assertTrue(workerReady.await(2, TimeUnit.SECONDS));
            assertTrue(promiseEntered.await(2, TimeUnit.SECONDS));
            worker.get().interrupt();
            task.await();

            assertTrue(task.result().failed());
            assertInstanceOf(Task.TaskException.class, task.result().error());
            assertInstanceOf(RuntimeException.class,
                    task.result().error().getSuppressed()[0]);
        } finally {
            executor.shutdownNow();
        }
    }

    // --- Data Result Behavior ---
    // -- Result API --
    @Test
    void successfulDataResultSupportsRequireAndReturnType() {
        SupplierTask<String> task = SupplierTask.fromAction(() -> "required");

        task.runSync();
        DataResult<String> result = task.result().require();

        assertTrue(result.success());
        assertEquals("required", result.data());
    }

    @Test
    void failedDataResultRequireThrowsResultRequiredException() {
        SupplierTask<String> task =
                SupplierTask.fromAction(() -> { throw new IllegalArgumentException("bad"); });

        task.runSync();

        assertThrows(Result.ResultRequiredException.class, task.result()::require);
    }

    // --- Configuration ---
    // -- Builder Behavior --
    @Test
    void useExecutorReturnsTheSameSupplierTaskAndStoresTheExecutor() {
        SupplierTask<String> task = SupplierTask.fromAction(() -> "value");
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            assertSame(task, task.useExecutor(executor));
            assertSame(executor, task.executor());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void ignoreFailuresReturnsTheSameSupplierTask() {
        SupplierTask<String> task = SupplierTask.fromAction(() -> "value");

        assertSame(task, task.ignoreFailures());
    }

    @Test
    void disableTimeoutReturnsTheSameSupplierTask() {
        SupplierTask<String> task = SupplierTask.fromAction(() -> "value");

        assertSame(task, task.disableTimeout());
    }
}
