package com.github.umbra.conkrete.concurrency;

import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

@org.jspecify.annotations.NullMarked
public class ConsumerTask<T> extends Task implements ParamaterizedTask.SingleInputTask<T> {
    private @Nullable Promise<Void> promise = null;

    // Accepts injected state instances for chaining
    ConsumerTask(@Nullable State state){
        super(state);
    }

    @Override
    public SingleInputTask<T> useFirst(T arg) {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'useFirst'");
    }

    @Override
    public SingleInputTask<T> useFirst(Supplier<T> supplier) {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'useFirst'");
    }

    @Override
    public SingleInputTask<T> useFirst(Promise<T> promise) {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'useFirst'");
    }

    @Override
    public <R extends Task & ReturnableTask<T>> SingleInputTask<T> useFirst(R task) {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'useFirst'");
    }
}
