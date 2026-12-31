package org.powernukkitx.scheduler;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Verifies async tasks run on named virtual threads and that blocking tasks do not serialise.
 */
public class AsyncPoolTest {

    @Test
    void runsTasksOnNamedVirtualThreads() throws Exception {
        AsyncPool pool = new AsyncPool(2);
        try {
            Thread thread = CompletableFuture.supplyAsync(Thread::currentThread, pool).get(5, TimeUnit.SECONDS);
            Assertions.assertTrue(thread.isVirtual());
            Assertions.assertTrue(thread.getName().startsWith("Nukkit Asynchronous Task Handler #"), thread.getName());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void blockingTasksRunConcurrentlyBeyondCoreSize() throws Exception {
        AsyncPool pool = new AsyncPool(2);
        try {
            int tasks = 200;
            CountDownLatch started = new CountDownLatch(tasks);
            CountDownLatch release = new CountDownLatch(1);
            for (int i = 0; i < tasks; i++) {
                pool.execute(() -> {
                    started.countDown();
                    try {
                        release.await();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
            }
            Assertions.assertTrue(started.await(5, TimeUnit.SECONDS), "every blocking task should be running at once");
            release.countDown();
        } finally {
            pool.shutdownNow();
        }
    }
}
