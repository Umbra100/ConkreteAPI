package com.github.umbra;

import java.util.concurrent.TimeUnit;

import com.github.umbra.conkrete.concurrency.*;
import com.github.umbra.conkrete.concurrency.Promise.Controller;
import com.github.umbra.conkrete.output.*;

@SuppressWarnings("unused")
public class Mockup {
    public static void main(String[] args) {
        var task = ConsumerTask.fromPromise((Controller<Void> t, String str) -> {
            System.out.println(str);
            t.success();
        });

        task.useFirst("Hello World!");
        task.runAsync();
        task.await();
    }
}
