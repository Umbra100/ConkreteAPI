package com.github.umbra.conkrete.output;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/** 
 * A result class that denotes whether an operation was successful or not for the Conkrete library. It does not carry any data that came from the operation it's used for.
 * It's only purpose is to tell you whether or not it was successful, and if not why. This is the standard feedback technique used throughout the library
 * API. It's used to replace traditional try-catch statements for something more readable and easier to parse.
 */
public class Result {
    /** Holds whether or not the operation was a success */
    protected boolean success;
    /** Holds the error messages that were passed to the result object */
    protected @Nullable ArrayList<Exception> errors;

    /**
     * Creates a new result instance with the indicated status for the operation. This constructor does not add any exceptions
     * to the instance. To add exceptions for the result instance to carry, see the other overloaded constructors.
     * @param status Status indicating whether the operation was a success or failed.
     * @throws NullPointerException If status is null, this exception will be thrown
     */
    public Result(@NonNull Status status) throws NullPointerException {
        Objects.requireNonNull(status, "Result status can not be inputted as null");
        setProperties(status == Status.SUCCEEDED, errors);
    }

    /**
     * Creates a new result instance that assumes the operation failed. This constructor adds the exception
     * to the instance and indicates the result as failed.
     * @param error If this is set to null, the exception will not be added.
     */
    public Result(@Nullable Exception error) {
        setProperties(false, error != null ? List.of(error) : null);
    }

    /**
     * Creates a new result instance that assumes the operation failed. This constructor adds the exceptions
     * to the instance and indicates the result as failed.
     * @param error If this is set to null, no exceptions will be added.
     */
    public Result(@Nullable List<Exception> errors){
        setProperties(false, errors);
    }


    /**
     * A helper method that initializes the result object's internal values. Used inside the constructors. It was made so that I didn't have
     * to repeat code inside the overloaded constructors.
     */
    @SuppressWarnings("null")
    private void setProperties(boolean success, @Nullable List<Exception> errors){
        this.success = success;
        
        if (errors == null || errors.size() == 0) return;

        this.errors = new ArrayList<Exception>();
        for (Exception err : errors)
            this.errors.add(err);
    }


    /**
     * A simple function that throws an exception if the result object fails or contains any other exceptions. 
     * An alias of {@link #require()}. Does the exact same this as that method, it's just a more specific naming scheme if you prefer to use it.
     * @return The same result object that this method was called on. Instance is unchanged from the operation.
     * @throws ResultRequiredException
     * @see #require()
     * @see #requireAll(List) Result.requireAll(List)
     */
    public Result throwErrors() throws ResultRequiredException { return require(); }

    /**
     * A simple function that throws an exception if the result object fails or contains any other exceptions. Basically this method is a good way to say "If this operation fails, 
     * I don't want to continue". You can also catch the exception like normal if you have a special protocol for handling errors. If you want to require success on multiple result
     * objects, check the static method inside {@link Result}
     * @return The same result object that this method was called on. Instance is unchanged from the operation.
     * @throws ResultRequiredException The exception will contain the exceptions of the failed result.
     * @see #throwErrors()
     * @see #requireAll(List) Result.requireAll(List)
     */
    @SuppressWarnings("null")
    public Result require() throws ResultRequiredException {
        if (success) return this;

        ResultRequiredException parent = new ResultRequiredException("A Result instance was required to be successful, but wasn't. Exceptions inside the result are listed below if any.");
        for (Exception child : errors)
            parent.addSuppressed(child);

        throw parent;
    }



    /**
     * An alias method for {@code requireAll(List<Result> results)}. The only difference between the two is the naming. Whichever naming is more readable to you, use it.
     * Throws an exception if any of the results failed or contain any errors messages.
     * @param results List of result objects to check over
     * @throws ResultRequiredException The exception will contain the exceptions of the first result it encounters that failed.
     * @see #requireAll(List)
     */
    public static void throwAnyErrors(List<Result> results) throws ResultRequiredException { requireAll(results); }
    /**
     * Throws an exception if any of the results failed or contain any errors messages. Basically this method is a good way to say "If any of these operations fail, 
     * I don't want to continue". You can also catch the exception like normal if you have a special protocol for handling errors. Internally this method simply iterates
     * over the list of results and calls {@link #require()} on each of them.
     * @param results List of result objects to check over
     * @throws ResultRequiredException The exception will contain the exceptions of the first result it encounters that failed.
     * @see #throwAnyErrors(List)
     */
    public static void requireAll(List<Result> results) throws ResultRequiredException {
        int index = 0;
        for (Result result : results) try {
            result.require();
            index++;
        }
        catch (ResultRequiredException child){
            ResultRequiredException parent = new ResultRequiredException("Multiple Result objects were required to be successful, but one found at index " + index + " was not. Exceptions inside the result are listed if any.");
            parent.addSuppressed(child);
            throw parent;
        }
    }
    


    /**
     * A factory method used to create new Result instances. If you prefer the syntax of factory methods over constructors, you can use these.
     * This paramaterless factory method assumes that the operation was a success and is equivilent to the constructor  {@code new Result(Status.SUCCEEDED)}
     * @return A result instance with a success status.
     */
    public static Result success(){
        return new Result(Status.SUCCEEDED);
    }

    /**
     * A factory method used to create new Result instances. If you prefer the syntax of factory methods over constructors, you can use these.
     * This paramaterless factory method assumes that the operation failed and didn't have any exceptions. It's equivilent to the constructor  
     * {@code new Result(Status.FAILED)}
     * @return A result instance with a failed status and no exceptions stored.
     */
    public static Result failed(){
        return new Result(Status.FAILED);
    }

    /**
     * A factory method used to create new Result instances. If you prefer the syntax of factory methods over constructors, you can use these.
     * This factory method assumes that the operation failed and is equivilent to the constructor  {@code new Result(Status.FAILED, error)}
     * @return A result instance with a failed status and the exception stored in it.
     */
    public static Result failed(Exception error){
        return new Result(error);
    }

    /**
     * A factory method used to create new Result instances. If you prefer the syntax of factory methods over constructors, you can use these.
     * This factory method assumes that the operation failed and is equivilent to the constructor  {@code new Result(Status.FAILED, listOfErrors)}
     * @return A result instance with a failed status and the provided exceptions stored in it.
     */
    public static Result failed(List<Exception> errors){
        return new Result(errors);
    }


    /** A specialized runtime exception class used to denote when a result was required to be successful, but wasn't. */
    public static class ResultRequiredException extends RuntimeException {
        public ResultRequiredException(String message){ super(message); }
        public ResultRequiredException(Throwable throwable){ super(throwable); }
        public ResultRequiredException(String message, Throwable throwable){ super(message, throwable); }
    }
    
    /** A simple enum denoting the status of the Result object. It's used to explicitely indicate whether the result is a successful result or a failed one. */
    public static enum Status {
        /** Indicates that the operation was success, and that no exceptions were generated. */
        SUCCEEDED,
        /** Indicates that the operation failed, and possible exceptions were generated. */
        FAILED
    }
}
