package com.github.umbra.conkrete.concurrency;

import com.github.umbra.conkrete.output.DataResult;

// TODO - Update documentation

/**
 * A simple interface used to generalize tasks that have some kind of output data. It allows all returnable tasks to follow one structure.
 * @param <R>
 */
@org.jspecify.annotations.NullMarked
public interface ReturnableTask<R>  {
    /**
     * Directly returns a {@link DataResult} instance that illustrates how the task went during execution. n exception will be thrown if this is called before the
     * task is finished executing. The proper way to get the result from a task you're not sure is finished is to await it and get the result.
     * <pre>{@code
     * DataResult<String> result = task.await().result();
     * }</pre>
     * @return A result instance holding the success, possible errors, and the produced data of the returnable task.
     */
    // public DataResult<R> result();

    public R data();
}
