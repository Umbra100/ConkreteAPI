package com.github.umbra.conkrete.concurrency;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

public class TaskTest {
    @Test 
    void test1(){
        Task test = new TestTask1(null);
        test.runAsync();
        test.await();
    }


    private class TestTask1 extends Task {
        public TestTask1(@Nullable State state) {
            super(state);
        }

        @Override
        protected void run() {
            System.out.println("Current Thread: " + Thread.currentThread());
            success();
        }
    }
}
