package com.github.umbra.conkrete.concurrency;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;

import com.github.umbra.conkrete.output.Result;

@org.jspecify.annotations.NullMarked
public abstract class Task {
    /** 
     * A latch used to define when the task is finished. The value of the latch also indicates its status. Whenever the caller uses the {@link #await()} method
     * they are actually, awaiting the latch to be complete. <br/>
     * <ul>
     *      <li> 2 = Task has not started or has been executed yet </li>
     *      <li> 1 = Task has started and is actively executing </li>
     *      <li> 0 = Task has finished and is complete </li>
     * </ul>
     */
    private CountDownLatch latch = new CountDownLatch(2);

    @Nullable
    private Result result;

    @Nullable 
    private Task next;

    @Nullable
    private Task previous;

    protected abstract void run();


    public boolean isWaiting(){ return status() == Status.WAITING; }
    public boolean isRunning(){ return status() == Status.RUNNING; }
    public boolean isFinished(){ return status() == Status.FINISHED; }

    public Status status(){
        switch ((int) latch.getCount()){
            case 2: return Status.WAITING;
            case 1: return Status.RUNNING;
            case 0: return Status.FINISHED;
            default: return Status.FINISHED; // This will never execute
        }
    }

    public Result result(){
        switch (status()){
            case WAITING: return new Result(new TaskNotStartedException());
            case RUNNING: return new Result(new TaskNotFinishedException());
            default: return Objects.requireNonNull(result);
        }
    }


    public static enum Status {
        WAITING,
        RUNNING,
        FINISHED
    }

    public static class ChainState {
        /** 
         * A thread safe executor map that's used by the tasks to know which executor services they are assigned to. It's used to control the flow of task execution when they chains
         * are run asynchronously. It's also what makes executor switching possible.
         */
        private ConcurrentHashMap<Integer, ExecutorService> executorMap;
        /** A reference to the head task of the chain. */
        private Task headTask;
        /** A reference to the tail task of the chain. */
        private Task tailTask;
        /** The current status of the entire chain. Not just a single task. */
        private Status status;
        /** A simple boolean that denotes whether a task chain was ran asynchronously or not */
        private boolean ranAsync;

        /** Keeps track of how many tasks are inside a task chain. This gets set as a task chain is constructed. */
        private int chainSize;
        /** Keeps track of how many tasks are completed during a task chain's execution. */
        private AtomicInteger tasksCompleted;
    }


    public static class TaskNotStartedException extends RuntimeException {
        public TaskNotStartedException() { super("Task has not been started yet. Cannot get result."); }
        public TaskNotStartedException(String message){ super(message); }
        public TaskNotStartedException(Throwable throwable){ super(throwable); }
        public TaskNotStartedException(String message, Throwable throwable){ super(message, throwable); }
    }

    public static class TaskNotFinishedException extends RuntimeException {
        public TaskNotFinishedException() { super("Task has not finished executing. Cannot get result."); }
        public TaskNotFinishedException(String message){ super(message); }
        public TaskNotFinishedException(Throwable throwable){ super(throwable); }
        public TaskNotFinishedException(String message, Throwable throwable){ super(message, throwable); }
    }
}
