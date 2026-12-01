package com.github.umbra.conkrete.concurrency;

import org.jspecify.annotations.Nullable;

import com.github.umbra.conkrete.output.DataResult;
import com.github.umbra.conkrete.output.Result;

// TODO - Update documentation

/**
 * Takes the current behavior of Task and allows it to output some kind of data. Similar to how a function returns a value by itself.
 * 
 * @param <R>
 */
@org.jspecify.annotations.NullMarked
public class ReturnableTask<R> extends Task {

    // Accepts injected state instances for chaining
    ReturnableTask(@Nullable State state){
        super(state);
    }

    /**
     * Directly returns a {@link DataResult} instance that illustrates how the task went during execution. n exception will be thrown if this is called before the
     * task is finished executing. The proper way to get the result from a task you're not sure is finished is to await it and get the result.
     * <pre>{@code
     * DataResult<String> result = task.await().result();
     * }</pre>
     * @return A result instance holding the success, possible errors, and the produced data of the returnable task.
     */
    @Override
    @SuppressWarnings("unchecked")
    public DataResult<R> result(){
        return (DataResult<R>) super.result();
    }

    public R data() {
        return await().result().require("Cannot get data from a failed returnable task").data();
    }

    @Override
    protected void success() {
        throw new UnsupportedOperationException("A returnable task cannot be successfully completed without an output value");
    }

    /**
     * Completes the task with output data. A null value fails the task; use {@link java.util.Optional}
     * to represent an intentional absence.
     * @param data Non-null output data
     */
    protected void success(R data){
        if (data == null) {
            fail(new NullPointerException("Data output from returnable task cannot be null."));
            return;
        }
        finishResult(new DataResult<R>(data));
    }

    @Override
    protected void fail(Exception exception) {
        TaskException parent = new TaskException("Task failed with an exception. Exception is provided below.");
        parent.addSuppressed(exception);
        finishResult(new DataResult<R>(parent));
    }

    @Override
    protected void finishResult(Result result) {
        throw new UnsupportedOperationException("Cannot finish a returnable task with a Result instance. A DataResult must be used");
    }

    protected void finishResult(DataResult<R> result) {
        super.finishResult(result);
    }

    @Override
    public ReturnableTask<R> await() throws TaskInterruptedException {
        super.await();
        return this;
    }
}
