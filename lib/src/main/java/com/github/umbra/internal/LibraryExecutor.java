package com.github.umbra.internal;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LibraryExecutor {
    private LibraryExecutor() {}

    private static class Holder {
        private static final String THREAD_PREFIX = "conkrete-vt-";
        private static final ExecutorService INSTANCE = Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual().name(THREAD_PREFIX, 0).factory());
    }

    public static ExecutorService shared(){
        return Holder.INSTANCE;
    }
}
