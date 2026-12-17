package org.powernukkitx.scheduler;

import org.powernukkitx.InterruptibleThread;

import java.util.LinkedList;

/**
 * @author MagicDroidX (Nukkit Project)
 * @deprecated unused. Schedule asynchronous work through {@link org.powernukkitx.scheduler.ServerScheduler}.
 */
@Deprecated(since = "3.1.0", forRemoval = true)
public class AsyncWorker extends Thread implements InterruptibleThread {
    private final LinkedList<AsyncTask> stack = new LinkedList<>();

    public AsyncWorker() {
        this.setName("Asynchronous Worker");
    }

    public void stack(AsyncTask task) {
        synchronized (stack) {
            stack.addFirst(task);
        }
    }

    public void unstack() {
        synchronized (stack) {
            stack.clear();
        }
    }

    public void unstack(AsyncTask task) {
        synchronized (stack) {
            stack.remove(task);
        }
    }

    @Override
    public void run() {
        while (true) {
            synchronized (stack) {
                for (AsyncTask task : stack) {
                    if (!task.isFinished()) {
                        task.run();
                    }
                }
            }
            try {
                sleep(5);
            } catch (InterruptedException e) {
                //igonre
            }
        }
    }

}
