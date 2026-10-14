package com.github.umbra.conkrete.concurrency;

import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;

import com.github.umbra.conkrete.output.Result;

@org.jspecify.annotations.NullMarked
public class Task {
    private static final int LATCH_START_VALUE = 1;

    private State state;

    private CountDownLatch latch;

    private @Nullable ExecutorService executor;

    private @Nullable Result result;

    private @Nullable Task previous;
    
    private @Nullable Task next;

    public Task(@Nullable State state){
        this.latch = new CountDownLatch(LATCH_START_VALUE);
        this.state = state != null ? state : new State(this, this);
    }

    protected void run(){}
    protected void resetSelf(){}

    protected void success(){
        result = new Result(Result.Status.SUCCEEDED);
        latch.countDown();
    }

    protected void fail(Exception exception){
        TaskException parent = new TaskException("Task failed with an exception. Exception is provided below.");
        parent.addSuppressed(exception);
        result = new Result(parent);
        latch.countDown();
    }

    public boolean isRunning(){ return status() == Status.RUNNING; }
    public boolean isWaiting(){ return status() == Status.WAITING && result == null; }
    public boolean isFinished(){ return status() == Status.WAITING && result != null; }

    public Status status(){ return state.isRunning.get() ? Status.RUNNING : Status.WAITING; }

    public @Nullable Result result() throws IllegalStateException {
        if (latch.getCount() <= 0 || !state.isRunning.get()) return result;
        else throw new IllegalStateException("Cannot get a result from a task that's still running. Make sure to await the task before getting the result.");
    }

    @SuppressWarnings("null")
    private void runTask(){
        run();

        // If the code is finished, but the latch isn't triggered. That means a callback is being used by the implementor (presumably). Wait
        // for the callback to finish.
        try { latch.await(); }
        // If the task was interrupted before it could complete via a latch interruption. Store the error and stop the chain.
        catch (InterruptedException err){ 
            fail( new TaskInterruptedException("Task was unexpectadely interrupted") ); 
            // TODO - Reset self and return
        }

        // If this task is the tail, return
        if (next == null){
            //TODO - Reset self and return
            return;
        }
        // If we are running the task synchronously, or the next task was configured to run on the same thread. Run the next task synchronously.
        if (!state.ranAsync && next.executor == null){
            next.runTask();
            return;
        }

        // If the chain was ran asynchronously, and the next task was configured to run on a different thread. Switch to that thread and run
        // the next task.
        else next.executor.execute(next::runTask);
    }

    public Task runAsync(){
        if (this != state.headTask) state.headTask.runAsync();

        guardRunningState();
        requireExecutor();

        state.ranAsync = true;
        Objects.requireNonNull(executor).execute(this::runTask);

        return this;
    }

    public Task runSync(){
        if (this != state.headTask) state.headTask.runSync();

        guardRunningState();

        state.ranAsync = false;
        runTask();

        return this;
    }

    private void guardRunningState(){
        if (latch.getCount() <= 0 || !state.isRunning.compareAndSet(false, true)) 
            throw new IllegalStateException("Task is already running elsewhere, cannot run the same task instance in multiple threads.");
    }

    public @Nullable ExecutorService executor(){ return executor; }
    public Task useExecutor(ExecutorService executor){
        this.executor = executor;
        return this;
    }

    @SuppressWarnings("null")
    private void requireExecutor(){
        if (executor != null) return;
        else if (previous != null) executor = previous.executor;
        else executor = ForkJoinPool.commonPool(); //TODO - Change this
    }


    public static enum Status {
        WAITING,
        RUNNING
    }   

    protected static class State {
        protected Task headTask;
        protected Task tailTask;
        protected boolean ranAsync;
        protected AtomicBoolean isRunning;

        public State(Task headTask, Task tailTask){
            this.headTask = headTask;
            this.tailTask = tailTask;
            this.ranAsync = false;
            this.isRunning = new AtomicBoolean(false);
        }
    }

    public static class TaskException extends RuntimeException {
        public TaskException(String message){ super(message); }
        public TaskException(Throwable throwable){ super(throwable); }
        public TaskException(String message, Throwable throwable){ super(message, throwable); }
    }

    public static class TaskInterruptedException extends RuntimeException {
        public TaskInterruptedException(String message){ super(message); }
        public TaskInterruptedException(Throwable throwable){ super(throwable); }
        public TaskInterruptedException(String message, Throwable throwable){ super(message, throwable); }
    }
}
