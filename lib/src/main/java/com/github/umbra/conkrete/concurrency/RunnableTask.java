package com.github.umbra.conkrete.concurrency;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Built-in task that allows you to run code without creating a dedicated task class. {@link RunnableTask} is designed for code that
 * doesn't take input data, nor does it output data. It's naming comes from the {@link Runnable} functional interface used for 
 * lambdas.
 * <br/>
 * <br/>
 * Takes in either a {@link Runnable} action or a {@link Promise} and wraps it so it can be used in the Task API. Allowing it to be
 * ran asynchronously or chained to other tasks.
 * </br/>
 * </br/>
 * 
 * Creating an instance of this task can be via its factory methods:
 * <ul>
 *      <li>{@link #fromAction(Runnable)}</li>
 *      <li>{@link #fromPromise(Promise)}</li>
 * </ul>
 * Here is an example of creating one from a {@link Runnable} action:
 * <pre>{@code
 * var task = RunnableTask.fromAction(() -> {
 *      // This code can be run asynchronously.
 * });
 * 
 * task.runAsync();
 * task.await();
 * }</pre>
 * 
 * And here is an exammple of creating it from a {@link Promise}. Useful for code that involves callback functions.
 * <pre>{@code
 * var task = RunnableTask.fromPromise(t -> {
 *      funcWithCallback(() -> {
 *          t.success();
 *      })
 * });
 * 
 * task.runAsync();
 * task.await();
 * }</pre>
 */
@org.jspecify.annotations.NullMarked
public class RunnableTask extends Task {
    /** Promise to run inside the task */
    private @Nullable Promise<Void> promise;

    // Accepts injected state instances for chaining
    RunnableTask(@Nullable State state){
        super(state);
    }

    @Override
    @SuppressWarnings("null")
    protected void run() {
        Objects.requireNonNull(promise, "Tried to execute RunnableTask with a null Promise");
        RunnableController controller = new RunnableController(this);
        promise.run(controller);
    }


    // -- Factory Methods --
    /**
     * Creates a runnable task from a {@link Runnable} functional interface (lambda). Task finished when the action
     * finished executing.
     * <br/>
     * <br/>
     * <pre>{@code
     * var task = RunnableTask.fromAction(() -> {
     *      System.out.println("Hello World!");
     *      // Task finishes when the lambda goes out of scope
     * });
     * 
     * task.runAsync();
     * task.await();
     * }</pre>
     * @param action What action to wrap inside the task and run.
     * @return A task instance that runs the action
     * @see Runnable
     */
    public static RunnableTask fromAction(Runnable action){
        RunnableTask task = new RunnableTask(null);
        // Wraps the runnable action inside a promise so the task doesn't have to handle different execution types.
        task.promise = t -> {
            action.run();
            t.success();
        };

        return task;
    }    

    /**
     * Creates a runnable task instance from a promise. Useful to making tasks that are compatible with callback functions.
     * The reason that the promise needs to have a {@link Void} return type, is to match the return type of the
     * runnable task (which is nothing). This allows the promise to be compatible the Task API and be executed accordingly.
     * <br/>
     * <br/>
     * <pre>{@code
     * var task = RunnableTask.fromPromise(t -> {
     *      funcWithCallback(() -> {
     *          System.out.println("Hello World!");
     *          t.success(); // Task finishes manually when an ending function is called.
     *      })
     * });
     * 
     * task.runAsync();
     * task.await();
     * }</pre>
     * @param promise Promise to execute in the task
     * @return A task instance that runs the promise
     * @see Runnable
     */
    public static RunnableTask fromPromise(Promise<Void> promise){
        RunnableTask task = new RunnableTask(null);
        task.promise = promise;

        return task;
    }


    
    // -- Promise Controller --
    // Controller used for callback functions in the promise
    private static class RunnableController implements Promise.Controller<Void> {
        private RunnableTask task;

        private RunnableController(RunnableTask task){
            this.task = task;
        }

        @Override
        public void success() {
            task.success();
        }

        @Override
        public void success(@Nullable Void returnValue) {
            throw new IllegalStateException("Runnable tasks cannot be completed with a returned output value. They are void.");
        }

        @Override
        public void fail(Exception exception) {
            task.fail(exception);
        }
    }
}
