package org.powernukkitx.utils;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.powernukkitx.PowerNukkitX;
import org.powernukkitx.Server;
import org.powernukkitx.plugin.Plugin;
import org.powernukkitx.plugin.PluginManager;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Writes a self-contained text report to {@code crash-reports/} when the server dies or stops responding,
 * so the user can attach one file to a bug report instead of copying console output.
 * <p>
 * The report contains the server and Java versions, the operating system, memory usage, the loaded plugins,
 * {@code server.properties} with sensitive values masked, the throwable or thread dump that caused it and the
 * last lines of {@code logs/server.log}. Every section is collected independently: a failure in one of them is
 * written into the report instead of aborting it.
 * <p>
 * Safe to call from any thread. Writing never throws; a failure is logged and {@code null} is returned.
 */
@Slf4j
public final class CrashReport {
    static final String DIRECTORY = "crash-reports";
    static final int LOG_TAIL_LINES = 100;
    static final String MASK = "<hidden>";

    private static final Pattern SENSITIVE_KEY = Pattern.compile("(?i).*(pass|secret|token|key|webhook).*");
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");

    private CrashReport() {
    }

    /**
     * Writes a crash report into {@code <dataPath>/crash-reports/}.
     *
     * @param dataPath   the server data directory, normally {@link PowerNukkitX#DATA_PATH}
     * @param reason     one line describing why the report was written
     * @param cause      the throwable that killed the server, or {@code null} when there is none (watchdog)
     * @param threadDump a thread dump already taken by the caller, or {@code null} to take a fresh one
     * @return the written file, or {@code null} if it could not be written
     */
    public static @Nullable Path write(@NotNull Path dataPath, @NotNull String reason, @Nullable Throwable cause, @Nullable String threadDump) {
        LocalDateTime now = LocalDateTime.now();
        String content = build(dataPath, reason, cause, threadDump, now);
        try {
            Path directory = dataPath.resolve(DIRECTORY);
            Files.createDirectories(directory);
            Path file = directory.resolve("crash-" + FILE_TIME.format(now) + ".txt");
            for (int i = 1; Files.exists(file); i++) {
                file = directory.resolve("crash-" + FILE_TIME.format(now) + "-" + i + ".txt");
            }
            Files.writeString(file, content, StandardCharsets.UTF_8);
            log.error("A crash report was written to {}", file.toAbsolutePath());
            return file;
        } catch (IOException | RuntimeException e) {
            log.error("Failed to write the crash report", e);
            return null;
        }
    }

    static @NotNull String build(@NotNull Path dataPath, @NotNull String reason, @Nullable Throwable cause, @Nullable String threadDump, @NotNull LocalDateTime time) {
        StringBuilder report = new StringBuilder(16 * 1024);
        report.append("---- PowerNukkitX crash report ----\n")
                .append("Time: ").append(time).append('\n')
                .append("Reason: ").append(reason).append('\n')
                .append("Please attach this file to your report: https://github.com/PowerNukkitX/PowerNukkitX/issues/new\n")
                .append("Passwords, tokens and keys are hidden, but the log lines below can contain player names and IP addresses.\n")
                .append("Read the file before posting it publicly.\n\n");

        section(report, "System", () -> system(new StringBuilder()));
        section(report, "Plugins", CrashReport::plugins);
        section(report, "server.properties", () -> serverProperties(dataPath));
        if (cause != null) {
            section(report, "Cause", () -> ExceptionUtils.getStackTrace(cause));
        }
        section(report, "Threads", () -> threadDump != null ? threadDump : threadDump());
        section(report, "Last " + LOG_TAIL_LINES + " log lines", () -> logTail(dataPath.resolve("logs").resolve("server.log")));
        return report.toString();
    }

    private interface SectionContent {
        String get() throws Exception;
    }

    private static void section(StringBuilder report, String title, SectionContent content) {
        report.append("---- ").append(title).append(" ----\n");
        try {
            report.append(content.get());
        } catch (Throwable t) {
            report.append("Could not collect this section: ").append(t).append('\n');
        }
        report.append('\n');
    }

    private static String system(StringBuilder builder) {
        Runtime runtime = Runtime.getRuntime();
        long mb = 1024L * 1024L;
        builder.append("PowerNukkitX: ").append(PowerNukkitX.VERSION)
                .append(" (git ").append(PowerNukkitX.GIT_COMMIT).append(", API ").append(PowerNukkitX.API_VERSION).append(")\n")
                .append("Java: ").append(System.getProperty("java.version")).append(" (").append(System.getProperty("java.vendor")).append(")\n")
                .append("JVM: ").append(System.getProperty("java.vm.name")).append(' ').append(System.getProperty("java.vm.version")).append('\n')
                .append("OS: ").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version"))
                .append(" (").append(System.getProperty("os.arch")).append(")\n")
                .append("CPUs: ").append(runtime.availableProcessors()).append('\n')
                .append("Memory: ").append((runtime.totalMemory() - runtime.freeMemory()) / mb).append(" MB used, ")
                .append(runtime.totalMemory() / mb).append(" MB allocated, ")
                .append(runtime.maxMemory() / mb).append(" MB max\n")
                .append("JVM arguments: ").append(maskJvmArguments(ManagementFactory.getRuntimeMXBean().getInputArguments())).append('\n');
        return builder.toString();
    }

    private static String plugins() {
        Server server = Server.getInstance();
        PluginManager pluginManager = server == null ? null : server.getPluginManager();
        if (pluginManager == null) {
            return "The server had not loaded plugins yet.\n";
        }
        List<Plugin> plugins = new ArrayList<>(pluginManager.getPlugins().values());
        if (plugins.isEmpty()) {
            return "None\n";
        }
        StringBuilder builder = new StringBuilder();
        for (Plugin plugin : plugins) {
            builder.append(plugin.getDescription().getFullName())
                    .append(plugin.isEnabled() ? "" : " (disabled)")
                    .append('\n');
        }
        return builder.toString();
    }

    static String serverProperties(Path dataPath) throws IOException {
        Path file = dataPath.resolve("server.properties");
        if (!Files.isRegularFile(file)) {
            return "Not found\n";
        }
        StringBuilder builder = new StringBuilder();
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            builder.append(maskProperty(line)).append('\n');
        }
        return builder.toString();
    }

    static List<String> maskJvmArguments(List<String> arguments) {
        List<String> masked = new ArrayList<>(arguments.size());
        for (String argument : arguments) {
            masked.add(argument.startsWith("-D") ? "-D" + maskProperty(argument.substring(2)) : argument);
        }
        return masked;
    }

    static String maskProperty(String line) {
        int separator = line.indexOf('=');
        if (separator < 0 || line.startsWith("#")) {
            return line;
        }
        String key = line.substring(0, separator).trim();
        if (!SENSITIVE_KEY.matcher(key).matches() || line.substring(separator + 1).isBlank()) {
            return line;
        }
        return line.substring(0, separator + 1) + MASK;
    }

    private static String threadDump() {
        StringBuilder builder = new StringBuilder();
        ThreadInfo[] threads = ManagementFactory.getThreadMXBean().dumpAllThreads(true, true);
        for (int i = 0; i < threads.length; i++) {
            if (i != 0) builder.append("------------------------------").append('\n');
            Watchdog.dumpThread(threads[i], builder);
        }
        return builder.toString();
    }

    static String logTail(Path logFile) throws IOException {
        if (!Files.isRegularFile(logFile)) {
            return "Not found\n";
        }
        // Stream the file: server.log can be large, and a decoder that replaces bad bytes keeps a corrupted line from hiding the rest
        ArrayDeque<String> tail = new ArrayDeque<>(LOG_TAIL_LINES);
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(Files.newInputStream(logFile), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (tail.size() == LOG_TAIL_LINES) {
                    tail.removeFirst();
                }
                tail.addLast(line);
            }
        }
        StringBuilder builder = new StringBuilder();
        for (String line : tail) {
            builder.append(line).append('\n');
        }
        return builder.toString();
    }
}
