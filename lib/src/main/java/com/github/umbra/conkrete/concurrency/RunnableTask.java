package com.github.umbra.conkrete.concurrency;

import java.util.Objects;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public class RunnableTask extends Task {
    private @Nullable Promise<Void> promise;

    RunnableTask(@Nullable State state){
        super(state);
    }

    @Override
    protected void run() {
        RunnableController controller = new RunnableController(this);
        Objects.requireNonNull(promise).run(controller);
    }

    public static RunnableTask fromAction(Runnable action){
        RunnableTask task = new RunnableTask(null);
        task.promise = t -> {
            action.run();
            t.success();
        };

        return task;
    }    

    public static RunnableTask fromPromise(Promise<Void> promise){
        RunnableTask task = new RunnableTask(null);
        task.promise = promise;

        return task;
    }

    private static class RunnableController implements Promise.Controller<Void> {
        private RunnableTask task;

        public RunnableController(RunnableTask task){
            this.task = task;
        }

        @Override
        public void success() {
            task.success();
        }

        @Override
        public void success(@Nullable Void returnValue) {
            throw new IllegalStateException("Runnable tasks cannot be completed with a returned output value. They are by nature void.");
        }

        @Override
        public void fail(@NonNull Exception exception) {
            task.fail(exception);
        }
    }
}
