package com.github.umbra.conkrete.concurrency;

import org.junit.jupiter.api.Test;

public class TaskTest {
    @Test 
    void test1(){
        Task test = new TestTask1();
        test.runAsync();
        test.await();
    }


    private class TestTask1 extends Task {
        @Override
        protected void run() {
            System.out.println("Current Thread: " + Thread.currentThread());
            success();
        }
    }
}
