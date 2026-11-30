package com.github.umbra.conkrete.concurrency;

import java.util.function.Supplier;

public interface ParamaterizedTask {
    public static interface SingleParamTask<P1> extends ParamaterizedTask {
        public SingleParamTask<P1> useFirst(P1 arg);
        public SingleParamTask<P1> useFirst(ReturnableTask<P1> task);
        public SingleParamTask<P1> useFirst(Supplier<P1> supplier);
        public SingleParamTask<P1> useFirst(Promise<P1> promise);
    }

    public static interface DoubleParamTask<P1, P2> extends SingleParamTask<P1> {
        public DoubleParamTask<P1, P2> useSecond(P2 arg);
        public DoubleParamTask<P1, P2> useSecond(ReturnableTask<P1> task);
        public DoubleParamTask<P1, P2> useSecond(Supplier<P1> supplier);
        public DoubleParamTask<P1, P2> useSecond(Promise<P1> promise);
    }

    public static interface TripleParamTask<P1, P2, P3> extends DoubleParamTask<P1, P2> {
        public TripleParamTask<P1, P2, P3> useThird(P3 arg);
        public TripleParamTask<P1, P2, P3> useThird(ReturnableTask<P1> task);
        public TripleParamTask<P1, P2, P3> useThird(Supplier<P1> supplier);
        public TripleParamTask<P1, P2, P3> useThird(Promise<P1> promise);
    }

    public static interface QuadParamTask<P1, P2, P3, P4> extends TripleParamTask<P1, P2, P3> {
        public QuadParamTask<P1, P2, P3, P4> useFourth(P4 arg);
        public QuadParamTask<P1, P2, P3, P4> useFourth(ReturnableTask<P1> task);
        public QuadParamTask<P1, P2, P3, P4> useFourth(Supplier<P1> supplier);
        public QuadParamTask<P1, P2, P3, P4> useFourth(Promise<P1> promise);
    }
}
