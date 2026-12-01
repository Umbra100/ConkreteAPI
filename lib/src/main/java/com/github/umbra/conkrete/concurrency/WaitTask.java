package com.github.umbra.conkrete.concurrency;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

import org.jspecify.annotations.Nullable;

/** Simple task that finishes after a certain amount of time. Good for simulating delays in a task chain or flow. */
public class WaitTask extends Task {
    private long nanos = 0;

    WaitTask(@Nullable State state){
        super(state);
    }

    @Override
    protected void run() {
        // Parks the thread for the duration. It does not block the thread, only parks it.
        LockSupport.parkNanos(nanos);

        // Special interuption handling for wait task.
        if (Thread.currentThread().isInterrupted()) {
            fail(new TaskInterruptedException(
                "Wait task was unexpectedly interrupted before it could complete"));
            return;
        }
        
        success();
    }

    /**
     * Creates a wait task that runs for a certain amount of time before completing. This will park the thread that the task
     * is running on for that duration.
     * @param duration How many units of the TimeUnit chosen in the other parameter. The task will wait for this amount of time before completing.
     * @param timeUnit Unit of time used for the duration value.
     * @return Newly created wait task
     */
    public static WaitTask wait(long duration, TimeUnit timeUnit){
        WaitTask task = new WaitTask(null);
        task.nanos = timeUnit.toNanos(duration);
        return task;
    }
}
