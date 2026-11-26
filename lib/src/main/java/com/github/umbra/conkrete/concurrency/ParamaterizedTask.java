package com.github.umbra.conkrete.concurrency;

// TODO - Add returnable task use methods
// TODO - Add Supplier action use methods
// TODO - Add returnable promise use methods

public interface ParamaterizedTask {
    public static interface SingleParamTask<P1> extends ParamaterizedTask {
        public SingleParamTask<P1> useFirst(P1 arg);
    }

    public static interface DoubleParamTask<P1, P2> extends SingleParamTask<P1> {
        public DoubleParamTask<P1, P2> useSecond(P2 arg);
    }

    public static interface TripleParamTask<P1, P2, P3> extends DoubleParamTask<P1, P2> {
        public TripleParamTask<P1, P2, P3> useThird(P3 arg);
    }

    public static interface QuadParamTask<P1, P2, P3, P4> extends TripleParamTask<P1, P2, P3> {
        public QuadParamTask<P1, P2, P3, P4> useFourth(P4 arg);
    }
}
