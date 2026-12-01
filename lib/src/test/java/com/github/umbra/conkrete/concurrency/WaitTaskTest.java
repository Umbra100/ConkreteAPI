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
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import com.github.umbra.conkrete.output.Result;

// Disclosure -> This unit test suite was made with the help of VSCode Copilot.

@SuppressWarnings("null")
class WaitTaskTest {
    // --- Constructors and Factories ---
    // -- Public Factory --
    @Test
    void waitReturnsWaitingTask() {
        WaitTask task = WaitTask.wait(10, TimeUnit.MILLISECONDS);

        assertTrue(task.isWaiting());
        assertFalse(task.isRunning());
        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
        assertThrows(IllegalStateException.class, task::result);
    }

    // -- Package Constructor --
    @Test
    void packageConstructorAcceptsNullStateAndCreatesAState() {
        WaitTask task = new WaitTask(null);

        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
    }

    @Test
    void packageConstructorAcceptsAProvidedState() {
        // The standalone state is package-internal setup and should not affect wait behavior.
        Task head = new Task();
        Task tail = new Task();
        Task.State state = new Task.State(head, tail);

        WaitTask task = new WaitTask(state);

        assertEquals(Task.Status.WAITING, task.status());
        assertEquals(null, task.executor());
    }

    // --- Synchronous Execution ---
    // -- Duration and Completion --
    @Test
    void runSyncWaitsForMillisecondsBeforeSucceeding() {
        WaitTask task = WaitTask.wait(50, TimeUnit.MILLISECONDS);
        long started = System.nanoTime();

        Task returned = task.runSync();

        long elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        assertSame(task, returned);
        assertTrue(elapsedMillis >= 40);
        assertTrue(task.result().success());
        assertEquals(Result.Status.SUCCEEDED, task.result().status());
        assertFalse(task.isRunning());
        assertTrue(task.isWaiting());
    }

    @Test
    void runSyncWithNanosecondDurationCompletesSuccessfully() {
        WaitTask task = WaitTask.wait(10_000_000, TimeUnit.NANOSECONDS);

        task.runSync();

        assertTrue(task.result().success());
    }

    @Test
    void zeroDurationCompletesImmediately() {
        WaitTask task = WaitTask.wait(0, TimeUnit.MILLISECONDS);

        task.runSync();

        assertTrue(task.result().success());
        assertFalse(task.isRunning());
    }

    @Test
    void negativeDurationCompletesImmediately() {
        WaitTask task = WaitTask.wait(-1, TimeUnit.SECONDS);

        task.runSync();

        assertTrue(task.result().success());
        assertFalse(task.isRunning());
    }

    // --- Asynchronous Execution ---
    // -- Status and Awaiting --
    @Test
    void runAsyncWaitsAndCompletesAsynchronously() throws InterruptedException {
        WaitTask task = WaitTask.wait(100, TimeUnit.MILLISECONDS);

        Task returned = task.runAsync();
        returned.await(2, TimeUnit.SECONDS);

        assertSame(task, returned);
        assertTrue(task.result().success());
        assertFalse(task.isRunning());
    }

    @Test
    void statusIsRunningWhileWaitTaskIsWaiting() throws InterruptedException {
        WaitTask task = WaitTask.wait(250, TimeUnit.MILLISECONDS);

        task.runAsync();

        assertTrue(task.isRunning());
        assertFalse(task.isWaiting());
        assertEquals(Task.Status.RUNNING, task.status());
        assertThrows(IllegalStateException.class, task::result);

        task.await(2, TimeUnit.SECONDS);
        assertFalse(task.isRunning());
        assertTrue(task.result().success());
    }

    @Test
    void timedAwaitCanReturnWhileWaitTaskIsStillRunning() throws InterruptedException {
        WaitTask task = WaitTask.wait(500, TimeUnit.MILLISECONDS);

        task.runAsync();
        Task returned = task.await(25, TimeUnit.MILLISECONDS);

        assertSame(task, returned);
        assertTrue(task.isRunning());

        task.await(2, TimeUnit.SECONDS);
        assertTrue(task.result().success());
    }

    @Test
    void runAsyncUsesTheConfiguredExecutor() throws InterruptedException {
        WaitTask task = WaitTask.wait(50, TimeUnit.MILLISECONDS);
        AtomicReference<String> threadName = new AtomicReference<>();
        CountDownLatch entered = new CountDownLatch(1);
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable ->
                Thread.ofPlatform().name("wait-task-test-executor").unstarted(() -> {
                    threadName.set(Thread.currentThread().getName());
                    entered.countDown();
                    runnable.run();
                }));

        try {
            task.useExecutor(executor);

            task.runAsync();

            assertTrue(entered.await(2, TimeUnit.SECONDS));
            assertSame(executor, task.executor());
            assertTrue(threadName.get().startsWith("wait-task-test-executor"));
            task.await(2, TimeUnit.SECONDS);
            assertTrue(task.result().success());
        } finally {
            executor.shutdownNow();
        }
    }

    // --- Repeated Runs ---
    // -- Consecutive Runs --
    @Test
    void waitTaskCanRunMoreThanOnceSynchronously() {
        WaitTask task = WaitTask.wait(10, TimeUnit.MILLISECONDS);

        task.runSync();
        task.runSync();

        assertTrue(task.result().success());
        assertFalse(task.isRunning());
    }

    @Test
    void waitTaskCanRunMoreThanOnceAsynchronously() throws InterruptedException {
        WaitTask task = WaitTask.wait(10, TimeUnit.MILLISECONDS);

        task.runAsync().await(2, TimeUnit.SECONDS);
        task.runAsync().await(2, TimeUnit.SECONDS);

        assertTrue(task.result().success());
        assertFalse(task.isRunning());
    }

    @Test
    void secondRunIsRejectedWhileWaitTaskIsRunning() throws InterruptedException {
        WaitTask task = WaitTask.wait(500, TimeUnit.MILLISECONDS);

        task.runAsync();

        assertThrows(IllegalStateException.class, task::runSync);
        assertThrows(IllegalStateException.class, task::runAsync);

        task.await();
        assertTrue(task.result().success());
    }

    // --- Interruption and Configuration ---
    // -- Worker and Builder Behavior --
    @Test
    void interruptingWaitWorkerFailsTheTask() throws InterruptedException {
        // LockSupport.parkNanos stops promptly when the worker is interrupted; the task fails.
        WaitTask task = WaitTask.wait(5, TimeUnit.SECONDS);
        CountDownLatch workerReady = new CountDownLatch(1);
        AtomicReference<Thread> worker = new AtomicReference<>();
        ExecutorService executor = Executors.newSingleThreadExecutor(runnable ->
                Thread.ofPlatform().name("wait-interruption-test").unstarted(() -> {
                    worker.set(Thread.currentThread());
                    workerReady.countDown();
                    runnable.run();
                }));

        try {
            task.useExecutor(executor);
            task.runAsync();

            assertTrue(workerReady.await(2, TimeUnit.SECONDS));
            worker.get().interrupt();
            task.await();

            assertTrue(task.result().failed());
            assertInstanceOf(Task.TaskException.class, task.result().error());
            assertInstanceOf(
                    Task.TaskInterruptedException.class,
                    task.result().error().getSuppressed()[0]);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void useExecutorReturnsTheSameWaitTaskAndStoresTheExecutor() {
        WaitTask task = WaitTask.wait(1, TimeUnit.MILLISECONDS);
        ExecutorService executor = Executors.newSingleThreadExecutor();

        try {
            assertSame(task, task.useExecutor(executor));
            assertSame(executor, task.executor());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void ignoreFailuresReturnsTheSameWaitTask() {
        WaitTask task = WaitTask.wait(1, TimeUnit.MILLISECONDS);

        assertSame(task, task.ignoreFailures());
    }

    @Test
    void disableTimeoutReturnsTheSameWaitTask() {
        WaitTask task = WaitTask.wait(1, TimeUnit.MILLISECONDS);

        assertSame(task, task.disableTimeout());
    }
}
