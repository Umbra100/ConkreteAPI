// Author: Carson Angell
// Version: 1.0.0
// Date: 5/5/2026

package com.github.umbra.conkrete.concurrency;

import org.jspecify.annotations.NonNull;

// TODO - Go over documentation comments and add:
// - Explanations for using/handling exceptions.
// - Expected behavior of calling context doesn't match the return type. (Example: returnable promise succeeds with void)

/**
 * A functional interface that mimics how promises work in JavaScript/TypeScript. It uses success and failing methods to end a promise's
 * execution. This promise interfaces will get wrapped in a Task instance and work with the normal Task API. It models a different type of code execution 
 * that is specifically compatible with callback functions. These promises work by injecting a {@code Task} instance into the lambda handler. The
 * implementor uses that instance to decide when the promise's execution is considered finished.
 * 
 * For example, this is how a promise is implemented that returns nothing. Or a "void promise":
 * <pre>
 * {@code
 * Promise<Void> promise = (task) -> {
 *      System.out.println("Hello World");
 *      task.success();
 * }
 * }
 * </pre>
 * 
 * And this is how a promise is implemented where it returns something. Like a String:
 * <pre>
 * {@code
 * Promise<String> promise = (task) > {
 *      String returnValue = "Some kind of data";
 *      task.success(returnValue);
 * }
 * }
 * </pre>
 * 
 * The execution code for the promises can also throw exceptions or complete with a 
 */
@FunctionalInterface
public interface Promise<R> {
    /**
     * A method that determines what the promise is supposed to execute. This is where the body of the promise is supposed to go.
     * Use the promise controller to end the task. Either by completing it with a value or ending it by throwing an exception.
     * Use its methods to control the promise.
     * @param task Promise controller object to control when and how the promise ends.
     */
    public void run(Controller<R> task);

    /** Small wrapper interface to control when the promise ends and what it returns. Use this to handle the promise. */
    public static interface Controller<R> {
        /**
         * Completes the promise with no return value. Basically treating the promise as a "void" return type. If this promise is expected and 
         * intialized to return something, and it doesn't. It may cause errors down the line if chained tasks depend on the result of the promise.
         * For example if a promise is initialized like so {@code new Promise<String>()}, and the promise calls {@code controller.complete()}. Meaning
         * it was configured to return nothing, despite expecting a String to be returned. It may cause issues depending on your implementation.
         */
        public void success();

        /**
         * Complete the promise with a return value. It can be null or an actual value. But it must match the type of the promise's generic type.
         * Think of this as returning a value in a method.
         * @param returnValue Value to return from the promise's execution.
         */
        public void success(R returnValue);

        /**
         * Ends the promise with an exception. Think of this as throwing an exception normally in a method. But for a promise.
         * @param exception Exception to handle and end the promise with.
         */
        public void fail(@NonNull Exception exception);
    }

    public static interface SingleInputPromise<R, P1> extends Promise<R> {
        void run(Controller<R> task, P1 input);

        @Override
        default void run(Controller<R> task) {
            throw new UnsupportedOperationException("Cannot run an input promise with no input value");
        }
    }

    public static interface DoubleInputPromise<R, P1, P2> extends Promise<R> {
        void run(Controller<R> task, P1 input1, P2 input2);

        @Override
        default void run(Controller<R> task) {
            throw new UnsupportedOperationException("Cannot run an input promise with no input value");
        }
    }

    public static interface TripleInputPromise<R, P1, P2, P3> extends Promise<R> {
        void run(Controller<R> task, P1 input1, P2 input2, P3 input3);

        @Override
        default void run(Controller<R> task) {
            throw new UnsupportedOperationException("Cannot run an input promise with no input value");
        }
    }

    public static interface QuadInputPromise<R, P1, P2, P3, P4> extends Promise<R> {
        void run(Controller<R> task, P1 input1, P2 input2, P3 input3, P4 input4);

        @Override
        default void run(Controller<R> task) {
            throw new UnsupportedOperationException("Cannot run an input promise with no input value");
        }
    }

    /** Simple exception class to differentiate promise exceptions from normal exceptions. */
    public static class PromiseException extends RuntimeException {
        public PromiseException(String message){ super(message); }
    }
}
