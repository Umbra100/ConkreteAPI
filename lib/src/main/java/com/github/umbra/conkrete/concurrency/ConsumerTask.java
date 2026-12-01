package com.github.umbra.conkrete.concurrency;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

// TODO - Perform smoke tests and fix potential bugs
// TODO - Add unit tests
// TODO - Document code

@org.jspecify.annotations.NullMarked
public class ConsumerTask<P> extends Task implements ParamaterizedTask.SingleInputTask<P> {
    private @Nullable Promise<Void> runtimePromise = null;
    private @Nullable Promise<P> inputPromise = null;
    private @Nullable P input = null;
    private boolean hasInputBeenSet = false;

    // Accepts injected state instances for chaining
    ConsumerTask(@Nullable State state){
        super(state);
    }

    @SuppressWarnings("null")
    @Override
    protected void run() {
        Objects.requireNonNull(inputPromise, "Input for consumer task was not defined, cannot run");

        ConsumerInputController<P> inputController = new ConsumerInputController<P>(this);
        inputPromise.run(inputController);

        Objects.requireNonNull(input, "Tried to run consumer task with null input");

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
            task.await();
            var result = ((ReturnableTask<P>) task).result();

            if (result.failed())
                t.fail(new TaskException("Cannot use data from a failed task in ConsumerTask"));
            
            if (result.check(d -> d != null).failed())
                t.fail(new TaskException("Input data for ConsumeTask cannot be a null value"));
            
            t.success(result.data());
        };
        hasInputBeenSet = true;
        return this;
    }


    // -- Factory Methods --
    @SuppressWarnings("null")
    public static <T> ConsumerTask<T> fromAction(Consumer<T> action){
        ConsumerTask<T> task = new ConsumerTask<T>(null);

        task.runtimePromise = t -> {
            action.accept(task.input);
            t.success();
        };

        return task;
    }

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
