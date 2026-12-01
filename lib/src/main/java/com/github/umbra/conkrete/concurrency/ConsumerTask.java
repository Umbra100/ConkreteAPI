package com.github.umbra.conkrete.concurrency;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import com.github.umbra.conkrete.concurrency.Promise.SingleInputPromise;
import com.github.umbra.conkrete.output.Result;

// TODO - Perform smoke tests and fix potential bugs
// TODO - Add unit tests
// TODO - Document code

/**
 * Built-in task that allows you to run code without creating a dedicated task class. {@link ConsumerTask} is designed for code that
 * takes a single value of input data, and doesn't output anything. It's naming comes from the {@link Consumer} functional interface used for 
 * lambdas.
 * <br/>
 * <br/>
 * Tasks that accept input have a number of "use" methods that configure what the task takes as its input data. Each "use" method is followed
 * by an indicator for which argument (or parameter) it targets. For example, {@link #useFirst(Supplier)} tells the task to use a supplier as
 * input for its <b>first</b> argument.
 * <br/>
 * <br/>
 * Takes in either a {@link Consumer} action or a {@link SingleInputPromise} and wraps it so it can be used in the Task API. Allowing it to be
 * ran asynchronously or chained to other tasks.
 * </br/>
 * </br/>
 * 
 * Creating an instance of this task can be via its factory methods:
 * <ul>
 *      <li>{@link #fromAction(Consumer)}</li>
 *      <li>{@link #fromPromise(SingleInputPromise)}</li>
 * </ul>
 * Here is an example of creating one from a {@link Consumer} action:
 * <pre>{@code
 * var task = ConsumerTask.fromAction(str -> {
 *      System.out.println(str);
 * });
 * 
 * task.useFirst("Hello World"); // Define the input that the task uses on execution
 * task.runAsync();
 * }</pre>
 * 
 * And here is an example of creating it from a {@link SingleInputPromise}. Useful for code that involves callback functions.
 * <pre>{@code
 * var task = SupplierTask.fromPromise((t, str) -> {
 *      funcWithCallback(() -> {
 *          System.out.println(str);
 *          t.success();
 *      })
 * });
 * 
 * task.useFirst("Hello World"); // Define the input that the task uses on execution
 * task.runAsync();
 * }</pre>
 * @param <P> Data type of the input data that is inputted into the task
 */
@org.jspecify.annotations.NullMarked
public class ConsumerTask<P> extends Task implements ParamaterizedTask.SingleInputTask<P> {
    /** Promise used for running the actual task with input */
    private @Nullable Promise<Void> runtimePromise = null;
    /** Promise used to extract and get the input data for the task */
    private @Nullable Promise<P> inputPromise = null;
    /** Raw input data that gets set after {@link #inputPromise} has been executed */
    private @Nullable P input = null;
    /** Boolean flag that tells whether or not the input has been defined for the task */
    private boolean hasInputBeenSet = false;

    // Accepts injected state instances for chaining
    ConsumerTask(@Nullable State state){
        super(state);
    }

    @Override
    @SuppressWarnings("null")
    protected void run() {
        Objects.requireNonNull(inputPromise, "Input for consumer task was not defined, cannot run");
 
        // Gets the input value to use for the task execution
        ConsumerInputController<P> inputController = new ConsumerInputController<P>(this);
        inputPromise.run(inputController);

        Objects.requireNonNull(input, "Tried to run consumer task with null input");

        // Uses the input and runs the task
        ConsumerRuntimeController runtimeController = new ConsumerRuntimeController(this);
        runtimePromise.run(runtimeController);
    }

    @Override
    public SingleInputTask<P> useFirst(P arg) {
        if (hasInputBeenSet) throw new IllegalStateException("Input for consumer task has already been set. Cannot be set to another value.");

        inputPromise = task -> task.success(arg);
        hasInputBeenSet = true;
        return this;
    }


    @Override
    public SingleInputTask<P> useFirst(Supplier<P> supplier) {
        if (hasInputBeenSet) throw new IllegalStateException("Input for consumer task has already been set. Cannot be set to another value.");

        inputPromise = task -> task.success(supplier.get());
        hasInputBeenSet = true;
        return this;
    }


    @Override
    public SingleInputTask<P> useFirst(Promise<P> promise) {
        if (hasInputBeenSet) throw new IllegalStateException("Input for consumer task has already been set. Cannot be set to another value.");

        inputPromise = promise;
        hasInputBeenSet = true;
        return this;
    }


    @Override
    @SuppressWarnings("null")
    public <T extends Task & ReturnableTask<P>> SingleInputTask<P> useFirst(T task) {
        if (hasInputBeenSet) throw new IllegalStateException("Input for consumer task has already been set. Cannot be set to another value.");

        inputPromise = t -> {
            Result result = task.await().result();

            if (result.failed())
                t.fail(new TaskException("Cannot use data from a failed task in ConsumerTask"));

            P data = task.data();
            
            if (data == null)
                t.fail(new TaskException("Input data for ConsumeTask cannot be a null value"));
            
            t.success(data);
        };
        hasInputBeenSet = true;
        return this;
    }


    // -- Factory Methods --
    /**
     * Creates a consumer task from a {@link Consumer} functional interface (lambda). Task finished when the action
     * finished executing. Value given from the configured input is used as the argument for the consumer.
     * <br/>
     * <br/>
     * 
     * <pre>{@code
     * var task = ConsumerTask.fromAction((String str) -> System.out.println(str));
     * 
     * task.useFirst("Hello World");
     * task.runAsync();
     * }</pre>
     * @param <T> Data type of the input for the consumer
     * @param action What action to wrap inside the task and run.
     * @return A task instance that will now run the action
     * @see Consumer
     */
    @SuppressWarnings("null")
    public static <T> ConsumerTask<T> fromAction(Consumer<T> action){
        ConsumerTask<T> task = new ConsumerTask<T>(null);

        task.runtimePromise = t -> {
            action.accept(task.input); // task.input is set after the input promise is executed.
            t.success();
        };

        return task;
    }

    /**
     * Creates a consumer task instance from a promise. It uses what's called an input promise instead of a traditional promise. 
     * It's simply another functional interface that accepts both the task controller and the input data as arguments. Useful 
     * to making tasks that are compatible with callback functions. Value given from the configured input is used as the 
     * second argument for the input promise.
     * <br/>
     * <br/>
     * 
     * <pre>{@code
     * var task = ConsumerTask.fromPromise((Controller<Void> t, String str) -> {
     *      funcWithCallback(() -> {
     *          System.out.println(str);
     *          t.success();
     *      })
     * });
     * 
     * task.useFirst("Hello World");
     * task.runAsync();
     * }</pre>
     * @param <T> Data type of the input for the consumer
     * @param promise Input promise to use as the task's execution.
     * @return  A task instance that will now run the promise
     * @see SingleInputPromise
     * @see Promise
     */
    @SuppressWarnings("null")
    public static <T> ConsumerTask<T> fromPromise(Promise.SingleInputPromise<Void, T> promise){
        ConsumerTask<T> task = new ConsumerTask<T>(null);

        task.runtimePromise = t -> {
            promise.run(t, task.input);
        };

        return task;
    }



    // -- Promise Controllers --
    // Controller used for the actual running of the consumer task.
    private static class ConsumerRuntimeController implements Promise.Controller<Void> {
        private ConsumerTask<?> task;

        private ConsumerRuntimeController(ConsumerTask<?> task){
            this.task = task;
        }

        @Override
        public void success() {
            task.success();
        }

        @Override
        public void success(@Nullable Void returnValue) {
            throw new IllegalStateException("Consumer tasks cannot be completed with a returned output value. They are void.");
        }

        @Override
        public void fail(Exception exception) {
            task.fail(exception);
        }
    }


    // Controller used for the input data brought to the consumer task
    private static class ConsumerInputController<P> implements Promise.Controller<P> {
        private ConsumerTask<P> task;

        private ConsumerInputController(ConsumerTask<P> task){
            this.task = task;
        }

        @Override
        public void success() {
            throw new IllegalStateException("Input for a consumer task cannot be completed without an output value. Something needs to be given to the consumer. ");
        }

        @Override
        public void success(P returnValue) {
            task.input = returnValue;
        }

        @Override
        public void fail(Exception exception) {
            task.input = null;
            task.fail(exception);
        }
    }
}
