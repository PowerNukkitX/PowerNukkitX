package org.powernukkitx.utils;

import org.powernukkitx.Server;
import lombok.extern.slf4j.Slf4j;

import java.lang.management.ManagementFactory;
import java.lang.management.MonitorInfo;
import java.lang.management.ThreadInfo;

@Slf4j
public class Watchdog extends Thread {
    private static final long EXIT_GRACE_MILLIS = 15_000L;
    private static final int BUSY_TIMEOUT_FACTOR = 5;

    private final Server server;
    private final long time;
    public volatile boolean running;

    private long fatalAtMillis;
    private long exitRequestedAtMillis;

    public Watchdog(Server server, long time) {
        this.server = server;
        this.time = time;
        this.running = true;
        this.setName("Watchdog");
        this.setDaemon(true);
        this.setPriority(Thread.MIN_PRIORITY);
    }

    public void kill() {
        running = false;
        interrupt();
    }

    @Override
    public void run() {
        while (this.running || this.fatalAtMillis != 0) {
            //Refresh the advanced network information in watchdog, as this is a time-consuming operation and will block the main thread
            server.getNetwork().resetStatistics();

            long current = server.getNextTick();
            if (this.fatalAtMillis != 0) {
                this.bringDown(System.currentTimeMillis());
            } else if (current != 0) {
                var now = System.currentTimeMillis();
                long diff = now - current;
                long timeout = server.getBusyingTime() == -1 ? time : time * BUSY_TIMEOUT_FACTOR;
                if (diff > timeout) {
                    StringBuilder builder = new StringBuilder(
                            "--------- Server stopped responding --------- (" + Math.round(diff / 1000d) + "s)").append('\n')
                            .append("Please report this to PowerNukkitX:").append('\n')
                            .append(" - https://github.com/PowerNukkitX/PowerNukkitX/issues/new").append('\n')
                            .append("---------------- Main thread ----------------").append('\n');

                    dumpThread(ManagementFactory.getThreadMXBean().getThreadInfo(this.server.getPrimaryThread().threadId(), Integer.MAX_VALUE), builder);

                    builder.append("---------------- All threads ----------------").append('\n');
                    ThreadInfo[] threads = ManagementFactory.getThreadMXBean().dumpAllThreads(true, true);
                    for (int i = 0; i < threads.length; i++) {
                        if (i != 0) builder.append("------------------------------").append('\n');
                        dumpThread(threads[i], builder);
                    }
                    builder.append("---------------------------------------------").append('\n');
                    log.error(builder.toString());
                    this.fatalAtMillis = now;
                    // forceShutdown can block on the same lock as the main thread
                    Thread shutdown = new Thread(this.server::forceShutdown, "Watchdog shutdown");
                    shutdown.setDaemon(true);
                    shutdown.start();
                }
            }
            try {
                sleep(Math.max(time / 4, 1000));
            } catch (InterruptedException interruption) {
                log.error("The Watchdog Thread has been interrupted and is no longer monitoring the server state", interruption);
                running = false;
                return;
            }
        }
        log.warn("Watchdog was stopped");
    }

    private void bringDown(long now) {
        if (now - this.fatalAtMillis < this.time) {
            return;
        }
        if (this.exitRequestedAtMillis == 0) {
            this.exitRequestedAtMillis = now;
            log.error("Server still running {}s after it stopped responding, exiting", Math.round((now - this.fatalAtMillis) / 1000d));
            Thread exit = new Thread(() -> System.exit(1), "Watchdog exit");
            exit.setDaemon(true);
            exit.start();
        } else if (now - this.exitRequestedAtMillis >= EXIT_GRACE_MILLIS) {
            System.err.println("[Watchdog] Exit blocked by a shutdown hook for " + Math.round((now - this.exitRequestedAtMillis) / 1000d) + "s, halting");
            Runtime.getRuntime().halt(1);
        }
    }

    private static void dumpThread(ThreadInfo thread, StringBuilder builder) {
        if (thread == null) {
            builder.append("Attempted to dump a null thread!").append('\n');
            return;
        }
        builder.append("Current Thread: ").append(thread.getThreadName()).append('\n');
        builder.append("\tPID: ").append(thread.getThreadId()).append(" | Suspended: ").append(thread.isSuspended()).append(" | Native: ").append(thread.isInNative()).append(" | State: ").append(thread.getThreadState()).append('\n');
        // Monitors
        if (thread.getLockedMonitors().length != 0) {
            builder.append("\tThread is waiting on monitor(s):").append('\n');
            for (MonitorInfo monitor : thread.getLockedMonitors()) {
                builder.append("\t\tLocked on:").append(monitor.getLockedStackFrame()).append('\n');
            }
        }

        builder.append("\tStack:").append('\n');
        for (var stack : thread.getStackTrace()) {
            builder.append("\t\t").append(stack).append('\n');
        }
    }
}
