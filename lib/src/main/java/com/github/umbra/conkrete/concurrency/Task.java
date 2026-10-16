package com.github.umbra.conkrete.concurrency;

import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jspecify.annotations.Nullable;

import com.github.umbra.conkrete.output.Result;
import com.github.umbra.internal.LibraryExecutor;

@org.jspecify.annotations.NullMarked
public class Task {
    private static final int LATCH_START_VALUE = 1;

    private State state;

    private CountDownLatch latch;

    private @Nullable ExecutorService executor;

    private @Nullable Result result;

    private @Nullable Task previous;
    
    private @Nullable Task next;

    public Task(){
        this.latch = new CountDownLatch(LATCH_START_VALUE);
        this.state = new State(this, this);
    }

    Task(@Nullable State state){
        this.latch = new CountDownLatch(LATCH_START_VALUE);
        this.state = state != null ? state : new State(this, this);
    }

    Task overrideState(Task task, State state){ // TODO - Make this propogate
        task.state = state;
        return this;
    }

    protected void run(){}
    protected void reset(){}

    protected void success(){
        finishWithResult(new Result(Result.Status.SUCCEEDED));
    }

    protected void fail(Exception exception){
        TaskException parent = new TaskException("Task failed with an exception. Exception is provided below.");
        parent.addSuppressed(exception);
        finishWithResult(new Result(parent));
    }

    protected void finishWithResult(Result result){
        this.result = result;
        latch.countDown();
    }

    public boolean isRunning(){ return status() == Status.RUNNING; }
    public boolean isWaiting(){ return status() == Status.WAITING && result == null; }
    public boolean isFinished(){ return status() == Status.WAITING && result != null; }

    public Status status(){ return state.isRunning.get() ? Status.RUNNING : Status.WAITING; }

    public Result result() throws IllegalStateException {
        if (latch.getCount() <= 0 || !state.isRunning.get()) return Objects.requireNonNull(result);
        else throw new IllegalStateException("Cannot get a result from a task that's still running. Make sure to await the task before getting the result.");
    }

    public @Nullable ExecutorService executor(){ return executor; }

    public Task await(){
        try { latch.await(); }
        catch (InterruptedException e) {}

        return this;
    }

    @SuppressWarnings("null")
    public Task runAsync(){
        guardRunningAction();

        if (state.needsReset) propogateReset();
        state.ranAsync = true;
        state.needsReset = true;

        state.headTask.executor = Objects.requireNonNullElse(
            state.headTask.executor,
            LibraryExecutor.shared()
        );
        state.headTask.executor.execute(state.headTask::runTask);

        return this;
    }

    public Task runSync(){
        guardRunningAction();
        
        if (state.needsReset) propogateReset();
        state.ranAsync = false;
        state.needsReset = true;

        state.headTask.runTask();

        return this;
    }

    private void guardRunningAction(){
        if (!state.isRunning.compareAndSet(false, true)) 
            throw new IllegalStateException("Task is already running elsewhere, cannot run the same task instance in multiple threads.");
    }

    @SuppressWarnings("null")
    private void runTask(){
        try { run(); }
        catch (Exception err){ fail(err); }

        // If the code is finished, but the latch isn't triggered. That means a callback is being used by the implementor (presumably). Wait
        // for the callback to finish.
        try { latch.await(); }
        // If the task was interrupted before it could complete via a latch interruption. Store the error and stop the chain.
        catch (InterruptedException err){ 
            fail( new TaskInterruptedException("Task was unexpectadely interrupted") );     
        }

        if (next == null){
            if (this == state.tailTask) state.isRunning.set(false);
            return;
        }

        if (result.failed() && !state.ignoreFailures) propogateFailure(result);
        else if (!state.ranAsync || next.executor == null) next.runTask();
        else next.executor.execute(next::runTask);
    }

    private void propogateFailure(Result result){
        Task current = this;
        do {
            current.finishWithResult(result);
            current = current.next;
        } while (current != null && current != state.tailTask);
    }

    private void propogateReset(){
        if (this != state.tailTask){
            state.tailTask.propogateReset();
            state.needsReset = false;
        }

        Task current = this;
        do {
            current.latch = new CountDownLatch(LATCH_START_VALUE);
            current.result = null;
            current.reset();
            current = current.previous;
        } while (current != null && current != state.headTask);
    }

    public Task useExecutor(ExecutorService executor){
        this.executor = executor;
        return this;
    }

    public Task changeThread(){
        Task current = this;
        do {
            if (current.executor == null)
                current = current.previous;
            else {
                executor = current.executor;
                break;
            }
        } while (current != null && current != state.headTask);
        return this;
    }

    public Task ignoreFailures(){
        state.ignoreFailures = true;
        return this;
    }

    public static enum Status {
        WAITING,
        RUNNING
    }   

    protected static class State {
        protected Task headTask;
        protected Task tailTask;
        protected boolean ranAsync;
        protected boolean needsReset;
        protected boolean ignoreFailures;
        protected AtomicBoolean isRunning;

        public State(Task headTask, Task tailTask){
            this.headTask = headTask;
            this.tailTask = tailTask;
            this.ranAsync = false;
            this.needsReset = false;
            this.ignoreFailures = false;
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
