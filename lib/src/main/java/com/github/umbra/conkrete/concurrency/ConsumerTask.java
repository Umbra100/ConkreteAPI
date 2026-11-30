package com.github.umbra.conkrete.concurrency;

import org.jspecify.annotations.Nullable;

@org.jspecify.annotations.NullMarked
public class ConsumerTask<T> extends Task implements ParamaterizedTask.SingleParamTask<T> {
    private @Nullable Promise<Void> promise = null;

    // Accepts injected state instances for chaining
    ConsumerTask(@Nullable State state){
        super(state);
    }

    @Override
    public SingleParamTask<T> useFirst(T arg) {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'useFirst'");
    }
}
