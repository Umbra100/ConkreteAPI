package com.github.umbra.conkrete.output;

import org.jspecify.annotations.Nullable;

/** 
 * A result class that denotes whether an operation was successful and yielded some kind of data. If it was successful, it should be created with the data from the operation. And if not,
 * it should contain an exception explaining why the operation was not successful.
 */
@org.jspecify.annotations.NullMarked
public class DataResult<T> extends Result {
    /** Holds the data that the operation outputted */
    protected @Nullable T data;

    /**
     * Creates a result object that assumes the operation succeeded and yielded some data. The status is set to indicate
     * it being successful. And the data is stored in the result instance to be accessed later.
     * @param data What data to store in the successful result instance.
     */
    public DataResult(T data){
        super(Status.SUCCEEDED);
        this.data = data;
    }

    /**
     * Creates a result object that assumes the operation failed and did not yield any data. The status is set to indicate
     * it being failed. And the data is set to null. If something tries to access the data on a failed result, an exception
     * will be thrown.
     * @param error Error to describe why the operation failed. If this is set to null, the exception will not be added. 
     *              But the status will still be set to failed.
     */
    public DataResult(@Nullable Exception error) {
        super(error);
        this.data = null;
    }

    /**
     * Returns the data from the result instance that was given by the corresponding operation.
     * @return Data held inside the result instance from the operation
     * @throws EmptyDataResultException If the operation failed and the result says as much. This exception will be thrown
     *                                  since you cannot get data from a failed operation or result.
     */
    @SuppressWarnings("null")
    public T data() throws EmptyDataResultException {
        if (!success) throw new EmptyDataResultException("Tried to get data from failed DataResult instance.");
        return data;
    }
    

    @Override
    @SuppressWarnings("unchecked")
    public Result throwError() throws ResultRequiredException {
        return (DataResult<T>) super.throwError();
    }

    @Override
    @SuppressWarnings("unchecked")
    public DataResult<T> require() throws ResultRequiredException {
        return (DataResult<T>) super.require();
    }

    /** A specialized runtime exception class used when the caller tries to get data from a failed data result instance. */
    public static class EmptyDataResultException extends RuntimeException {
        public EmptyDataResultException(String message){ super(message); }
        public EmptyDataResultException(Throwable throwable){ super(throwable); }
        public EmptyDataResultException(String message, Throwable throwable){ super(message, throwable); }
    }
}
