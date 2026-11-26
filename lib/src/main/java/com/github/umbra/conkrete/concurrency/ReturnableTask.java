package com.github.umbra.conkrete.concurrency;

import com.github.umbra.conkrete.output.DataResult;

// TODO - Update documentation

/**
 * A simple interface used to generalize tasks that have some kind of output data. It allows all returnable tasks to follow one structure.
 * @param <R>
 */
public interface ReturnableTask<R> extends Promise.Controller<R>  {
    /**
     * Directly returns a {@link DataResult} instance that illustrates how the task went during execution. If the task has not finished running when this is called
     * it will await the task and return the result object when it is ready. The same behavior applies to a task that has not been started. It will await the task
     * until it has been started and has finished executing.
     * @return A result instance holding the success, possible errors, and the produced data of the returnable task.
     */
    public DataResult<R> result();

    public R data();
}
