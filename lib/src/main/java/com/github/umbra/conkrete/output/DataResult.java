package com.github.umbra.conkrete.output;

import java.util.Collection;
import java.util.Objects;
import java.util.function.Function;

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


    /**
     * Checks the stored data inside the result object with whatever handler the caller provides. It let's you add extra checks to
     * the returned data to make sure it's valid and meets your requirements. <br/><br/>
     * 
     * For example, let's say I read a JSON file and put the
     * result in a DataResult instance. And I want to ensure that a certain property exists. Normal DataResult instances only check
     * for whether or not data was retrieved, not <em>what</em> the data is. You can use this method to manually check that the
     * JSON property exists through a lambda handler. <br/><br/>
     * 
     * The lambda needs a boolean return type. The boolean should indicate whether or not the data passed the check. You can also
     * throw any exception you want from the handler if its more complex. The method will catch that exception and incorporate it 
     * into the result instance. <br/> <br/>
     * 
     * <b>If a check is failed either by returning false or throwing an error. The data result instance will set its status and stored
     * exception to reflect the handler's output.</b> Meaning if the check fails, the result will say it failed. If the check throws
     * an error, the result will say if failed and store the exception. <b>It's best practice to put {@code .require()} after using checks.</b>
     * <br/> <br/>
     * Checks can also be chained together for more complex evaluations. Here is an example of a chained check. You can also use this as an
     * example of a normal check.
     * 
     * <pre>{@code
     * DataResult<String> result = getGreeting()
            .check(s -> s.contains("Hello"))
            .check(s -> s.contains("World"))
            .require();
     * }</pre>

     * The result object will contain the check details of the first check that's failed and skip the rest. In the example above, if both checks fail. 
     * The result will reflect the failure of the first check ({@code .check(s -> s.contains("Hello"))}) and <b>not</b> the second one. And the second 
     * check would be skipped. If only the second one fails and the first passes, then it will reflect the second one. <br/> <br/>
     * Note that if the result fails before reaching the checks. The checks will be skipped and the result will reflect the original error.
     * @param checker Lambda function used to check the data's validity
     * @return Data result of either the check (if it fails) or the original data (if it passes).
     * @see #checkAll(Collection, Function)
     */
    public DataResult<T> check(Function<T, Boolean> checker) {
        if (!success) return this;

        boolean checkWasSuccessful = false;
        Exception thrownException = null;
        T nonNullData = this.data(); // Ensures that the data is not null and was collected properly.
        
        // Run the handler with an exception guard and store the results
        try { checkWasSuccessful = Objects.requireNonNull( checker.apply(nonNullData), "Returned status from data check cannot be null"); }
        catch (Exception exception){ thrownException = exception; }
        
        // Absorb the check results into this instance.
        if (!checkWasSuccessful){
            DataResultFailedCheckException exception = new DataResultFailedCheckException("Data result failed a manual check. Exception is listed below if one was provided.");
            if (thrownException != null) exception.addSuppressed(thrownException);
            
            this.success = false;
            this.error = exception;
        }
        
        return this;
    }
    

    // Overriden method to adjust the return type.
    @Override
    @SuppressWarnings("unchecked")
    public Result throwError() throws ResultRequiredException {
        return (DataResult<T>) super.throwError();
    }

    // Overriden method to adjust the return type.
    @Override
    @SuppressWarnings("unchecked")
    public DataResult<T> require() throws ResultRequiredException {
        return (DataResult<T>) super.require();
    }

    // Overriden method to adjust the return type.
    @Override
    @SuppressWarnings("unchecked")
    public DataResult<T> require(String reason) throws ResultRequiredException {
        return (DataResult<T>) super.require(reason);
    }
    
    /**
     * Checks the stored data inside every result object with whatever handler the caller provides. It let's you add extra checks to
     * the returned data to make sure it's all valid and meets your requirements. This method only works for result instances that all
     * store the same type or sub-type of data. <br/><br/>
     * 
     * Under the hook, all this method does is call {@link #check(Function)} for every collection item. It does not throw any exceptions when
     * it fails a check. A failure is simply stored in that specific result instance. To assert that you want to throw an exception
     * when one fails. Simple call {@link #requireAll(Collection) Result.requireAll(Collection)} after using this method. Here is an example:
     * 
     * <pre>{@code
     * Collection<DataResult<String>> greetings = getGreetings();
     * 
     * DataResult.checkAll(greetings, s -> s.contains("Hello")); // Check that all greetings contain "Hello"
     * DataResult.checkAll(greetings, s -> s.contains("World")); // Check that all greetings contain "World"
     * DataResult.requireAll(greetings); // Throw an exception if any checks failed
     * }</pre>
     * 
     * @param <E> Type of the data that's being stored in the result instances and that needs to be checked.
     * @param results Collection of result instances to check with the same checker.
     * @param checker Handler that's called on every result instance to check it.
     * @see #check(Function)
     */
    public static <E> void checkAll(Collection<DataResult<E>> results, Function<E, Boolean> checker){
        for (DataResult<E> result : results) result.check(checker);
    }

    /** A specialized runtime exception class used when the caller tries to get data from a failed data result instance. */
    public static class EmptyDataResultException extends RuntimeException {
        public EmptyDataResultException(String message){ super(message); }
        public EmptyDataResultException(Throwable throwable){ super(throwable); }
        public EmptyDataResultException(String message, Throwable throwable){ super(message, throwable); }
    }

    /** A specialized runtime exception class used when the caller tries to get data from a failed data result instance. */
    public static class DataResultFailedCheckException extends RuntimeException {
        public DataResultFailedCheckException(String message){ super(message); }
        public DataResultFailedCheckException(Throwable throwable){ super(throwable); }
        public DataResultFailedCheckException(String message, Throwable throwable){ super(message, throwable); }
    }
}
