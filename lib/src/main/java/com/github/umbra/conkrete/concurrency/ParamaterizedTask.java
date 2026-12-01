package com.github.umbra.conkrete.concurrency;

import java.util.function.Supplier;

@org.jspecify.annotations.NullMarked
public interface ParamaterizedTask {
    public static interface SingleInputTask<P1> extends ParamaterizedTask {
        public SingleInputTask<P1> useFirst(P1 arg);
        public SingleInputTask<P1> useFirst(Supplier<P1> supplier);
        public SingleInputTask<P1> useFirst(Promise<P1> promise);
        public <T extends Task & ReturnableTask<P1>> SingleInputTask<P1> useFirst(T task);
    }

    public static interface DoubleInputTask<P1, P2> extends SingleInputTask<P1> {
        public DoubleInputTask<P1, P2> useSecond(P2 arg);
        public DoubleInputTask<P1, P2> useSecond(Supplier<P1> supplier);
        public DoubleInputTask<P1, P2> useSecond(Promise<P1> promise);
        public <T extends Task & ReturnableTask<P1>> DoubleInputTask<P1, P2> useSecond(T task);
    }

    public static interface TripleInputTask<P1, P2, P3> extends DoubleInputTask<P1, P2> {
        public TripleInputTask<P1, P2, P3> useThird(P3 arg);
        public <T extends Task & ReturnableTask<P1>> TripleInputTask<P1, P2, P3> useThird(T task);
        public TripleInputTask<P1, P2, P3> useThird(Supplier<P1> supplier);
        public TripleInputTask<P1, P2, P3> useThird(Promise<P1> promise);
    }

    public static interface QuadInputTask<P1, P2, P3, P4> extends TripleInputTask<P1, P2, P3> {
        public QuadInputTask<P1, P2, P3, P4> useFourth(P4 arg);
        public QuadInputTask<P1, P2, P3, P4> useFourth(Supplier<P1> supplier);
        public QuadInputTask<P1, P2, P3, P4> useFourth(Promise<P1> promise);
        public <T extends Task & ReturnableTask<P1>> QuadInputTask<P1, P2, P3, P4> useFourth(T task);
    }
}
