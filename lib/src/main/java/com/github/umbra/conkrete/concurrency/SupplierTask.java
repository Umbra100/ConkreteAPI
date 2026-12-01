package com.github.umbra.conkrete.concurrency;

import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.github.umbra.conkrete.output.DataResult;
import com.github.umbra.internal.ResultMappingsUtil;

/**
 * Built-in task that allows you to run code without creating a dedicated task class. {@link SupplierTask} is designed for code that
 * doesn't take input data, but outputs some kind of data. It's naming comes from the {@link Supplier} functional interface used for 
 * lambdas.
 * <br/>
 * <br/>
 * Takes in either a {@link Supplier} action or a {@link Promise} and wraps it so it can be used in the Task API. Allowing it to be
 * ran asynchronously or chained to other tasks.
 * </br/>
 * </br/>
 * 
 * Creating an instance of this task can be via its factory methods:
 * <ul>
 *      <li>{@link #fromAction(Supplier)}</li>
 *      <li>{@link #fromPromise(Promise)}</li>
 * </ul>
 * Here is an example of creating one from a {@link Supplier} action:
 * <pre>{@code
 * var task = SupplierTask.fromAction(() -> {
 *      // This code can be run asynchronously.
 *      return "Hello World"; // 'tash' is now of type SupplierTask<String>; it's inferred from the return statement.
 * });
 * 
 * task.runAsync();
 * System.out.println( task.await().result().data() );
 * }</pre>
 * 
 * And here is an example of creating it from a {@link Promise}. Useful for code that involves callback functions.
 * <pre>{@code
 * var task = SupplierTask.fromPromise(t -> {
 *      funcWithCallback(() -> {
 *          t.success("Hello World!");
 *      })
 * });
 * 
 * task.runAsync();
 * System.out.println( task.await().result().data() );
 * }</pre>
 * @param <R> Data type for the output data of the task (basically the return type).
 */
@org.jspecify.annotations.NullMarked
public class SupplierTask<R> extends Task implements ReturnableTask<R> {
    /** Promise to run inside the task */
    private @Nullable Promise<R> promise = null;
    /** Reference to data that is returned from execution */
    private @Nullable R data = null;

    // Accepts injected state instances for chaining
    SupplierTask(@Nullable State state){
        super(state);
    }

    @Override
    @SuppressWarnings("null")
    protected void run() {
        Objects.requireNonNull(promise, "Tried to execute SupplierTask with a null Promise");
        SupplierController<R> controller = new SupplierController<R>(this);
        promise.run(controller);
    }

    // Override was needed to convert the regular Result instance to a DataResult
    @Override
    @SuppressWarnings("null")
    public @NonNull DataResult<R> result() throws IllegalStateException {
        return ResultMappingsUtil.resultToDataResult(
            super.result(),
            data
        );
    }

    @Override
    public R data() {
        DataResult<R> result = this.result().require("Cannot get data from a failed task using data() method.");
        return result.data();
    }

    // Override was needed thanks to mis-matched return types during usage
    @Override
    public SupplierTask<R> await() throws TaskInterruptedException {
        super.await();
        return this;
    }


    // -- Factory Methods --
    /**
     * Creates a supplier task instance from a {@link Supplier} functional interface (lambda). Task finished when the action
     * finished executing. Value that's returned from the supplier is captured by the task and used as its output.
     * <br/>
     * <br/>
     * 
     * <pre>{@code
     * var task = SupplierTask.fromAction(() -> "Hello World!");
     * 
     * task.runAsync();
     * System.out.println( task.await().result().data() );
     * }</pre>
     * @param <R> Return type of the supplier and output type of the task
     * @param action What action to wrap inside the task and run.
     * @retur A task instance that will now run the action
     * @see Supplier
     */
    public static <R> SupplierTask<R> fromAction(Supplier<R> action){
        SupplierTask<R> task = new SupplierTask<R>(null);
        task.promise = t -> t.success(action.get());
        return task;
    }

    /**
     * Creates a supplier task instance from promise. Useful to making tasks that are compatible with callback functions.
     * Value that's outputted from the promise is captured by the task and used as its output.
     * <br/>
     * <br/>
     * 
     * <pre>{@code
     * var task = SupplierTask.fromPromise(t -> {
     *      funcWithCallback(() -> {
     *          t.success("Hello World!");
     *      })
     * });
     * 
     * task.runAsync();
     * System.out.println( task.await().result().data() );
     * }</pre>
     * @param <R> Return type of the promise and output type of the task
     * @param promise What promise to wrap inside the task and run.
     * @return A task instance that runs the action
     * @see Promise
     */
    public static <R> SupplierTask<R> fromPromise(Promise<R> promise){
        SupplierTask<R> task = new SupplierTask<R>(null);
        task.promise = promise;
        return task;
    }



    // -- Promise Controller --
    // Controller used for callback functions in the promise
    private static class SupplierController<R> implements Promise.Controller<R> {
        private SupplierTask<R> task;

        private SupplierController(SupplierTask<R> task){
            this.task = task;
        }

        @Override
        public void success() {
            throw new IllegalStateException("Supplier tasks cannot be completed without a returned output value.");
        }

        @Override
        public void success(R returnValue) {
            task.data = returnValue;
            task.success();
        }

        @Override
        public void fail(Exception exception) {
            task.data = null;
            task.fail(exception);
        }
    }
}
