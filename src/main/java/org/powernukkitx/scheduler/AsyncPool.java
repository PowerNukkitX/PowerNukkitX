package org.powernukkitx.scheduler;

import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import lombok.extern.slf4j.Slf4j;

/**
 * Runs asynchronous scheduler tasks on virtual threads. A task blocked on I/O releases its carrier
 * thread, so a burst of blocking plugin work no longer creates one platform thread per task.
 * CPU-bound tasks share the carrier threads, one per core.
 *
 * @author Nukkit Project Team
 */
@Slf4j
public class AsyncPool extends ThreadPoolExecutor {

    private static final ThreadFactory THREAD_FACTORY =
            Thread.ofVirtual().name("Nukkit Asynchronous Task Handler #", 1).factory();

    public AsyncPool(int size) {
        super(size, Integer.MAX_VALUE, 30, TimeUnit.SECONDS, new SynchronousQueue<>(), THREAD_FACTORY);
        this.allowCoreThreadTimeOut(true);
    }

    @Override
    protected void afterExecute(Runnable runnable, Throwable throwable) {
        if (throwable != null) {
            log.error("Exception in asynchronous task", throwable);
        }
    }
}