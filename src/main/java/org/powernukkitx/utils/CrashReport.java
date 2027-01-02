package org.powernukkitx.utils;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.exception.ExceptionUtils;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.powernukkitx.PowerNukkitX;
import org.powernukkitx.Server;
import org.powernukkitx.plugin.Plugin;
import org.powernukkitx.plugin.PluginManager;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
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
 * {@code pnx.yml} (and a leftover {@code server.properties}, if any) with sensitive values masked, the throwable or
 * thread dump that caused it and the last lines of {@code server.log}. Every section is collected independently: a failure in one of them is
 * written into the report instead of aborting it.
 * <p>
 * Safe to call from any thread. Writing never throws; a failure is logged and {@code null} is returned.
 */
@Slf4j
public final class CrashReport {
    static final String DIRECTORY = "crash-reports";
    static final int LOG_TAIL_LINES = 100;
    /** Only this much of the end of server.log is read, so a huge log is never loaded while the server is dying. */
    static final int LOG_TAIL_BYTES = 64 * 1024;
    static final String MASK = "<hidden>";

    private static final Pattern SENSITIVE_KEY = Pattern.compile("(?i).*(pass|secret|token|key|webhook).*");
    /** Everything between a scheme or user name and the last {@code @} of a word, as in {@code http://user:password@host}. */
    private static final Pattern USER_INFO = Pattern.compile("([\\w+.%-]+:(?://)?)\\S*@");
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
        // Everything is inside the try: this runs on the watchdog thread too, which must survive to shut the server down
        try {
            LocalDateTime now = LocalDateTime.now();
            String content = build(dataPath, reason, cause, threadDump, now);
            Path directory = dataPath.resolve(DIRECTORY);
            Files.createDirectories(directory);
            String baseName = "crash-" + FILE_TIME.format(now);
            Path file = directory.resolve(baseName + ".txt");
            // CREATE_NEW so two reports written in the same second never truncate each other
            for (int i = 1; ; i++) {
                try {
                    Files.writeString(file, content, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                    break;
                } catch (FileAlreadyExistsException e) {
                    file = directory.resolve(baseName + "-" + i + ".txt");
                }
            }
            log.error("A crash report was written to {}", file.toAbsolutePath());
            return file;
        } catch (Throwable t) {
            try {
                log.error("Failed to write the crash report", t);
            } catch (Throwable ignored) {
                // Logging can fail too, for example when the JVM is out of memory; the caller still has to shut down
            }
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
        section(report, "pnx.yml", () -> maskedConfig(dataPath.resolve("pnx.yml")));
        if (Files.isRegularFile(dataPath.resolve("server.properties"))) {
            section(report, "server.properties", () -> maskedConfig(dataPath.resolve("server.properties")));
        }
        if (cause != null) {
            section(report, "Cause", () -> ExceptionUtils.getStackTrace(cause));
        }
        section(report, "Threads", () -> threadDump != null ? threadDump : threadDump());
        section(report, "Last " + LOG_TAIL_LINES + " log lines", () -> logTail(logFile(dataPath)));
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

    /**
     * The config file line by line, with the value of every key that looks secret replaced. Works for both
     * {@code pnx.yml} ({@code key: value}) and {@code .properties} files ({@code key=value} or {@code key: value}).
     * Lists, nested keys and multiline text below a secret key are left out, and passwords inside URLs are replaced.
     */
    static String maskedConfig(Path file) throws IOException {
        if (!Files.isRegularFile(file)) {
            return "Not found\n";
        }
        StringBuilder builder = new StringBuilder();
        // Column of the secret key whose nested lines are being skipped, -1 outside of one
        int secretColumn = -1;
        boolean announceSkipped = false;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String content = line.stripLeading();
            int column = line.length() - content.length();
            if (secretColumn >= 0 && !content.isEmpty()) {
                // YAML lets the items of a list start in the same column as their key
                if (column > secretColumn || column == secretColumn && content.startsWith("-")) {
                    if (announceSkipped) {
                        builder.append(" ".repeat(secretColumn + 2)).append(MASK).append('\n');
                        announceSkipped = false;
                    }
                    continue;
                }
                // A comment can sit further left without ending the value
                if (!content.startsWith("#")) {
                    secretColumn = -1;
                }
            }
            builder.append(maskProperty(line)).append('\n');
            int separator = separatorOf(line);
            if (separator >= 0 && SENSITIVE_KEY.matcher(line.substring(0, separator)).matches()) {
                while (line.startsWith("- ", column)) {
                    column += 2;
                }
                secretColumn = column;
                announceSkipped = line.substring(separator + 1).isBlank();
            }
        }
        return builder.toString();
    }

    static List<String> maskJvmArguments(List<String> arguments) {
        List<String> masked = new ArrayList<>(arguments.size());
        for (String argument : arguments) {
            masked.add(argument.startsWith("-D") ? "-D" + maskProperty(argument.substring(2)) : maskUserInfo(argument));
        }
        return masked;
    }

    static String maskProperty(String line) {
        int separator = separatorOf(line);
        if (separator < 0 || !SENSITIVE_KEY.matcher(line.substring(0, separator)).matches() || line.substring(separator + 1).isBlank()) {
            return maskUserInfo(line);
        }
        return line.substring(0, separator + 1) + (line.charAt(separator) == ':' ? " " : "") + MASK;
    }

    /** Index of the character between key and value, or -1 if the line is a comment or has no key. */
    private static int separatorOf(String line) {
        if (line.trim().startsWith("#")) {
            return -1;
        }
        int equals = line.indexOf('=');
        int colon = line.indexOf(':');
        return equals < 0 ? colon : colon < 0 ? equals : Math.min(equals, colon);
    }

    private static String maskUserInfo(String text) {
        return USER_INFO.matcher(text).replaceAll("$1" + MASK + "@");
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

    /** {@code server.log} in the directory set by {@code pnx.logs.dir} / {@code PNX_LOGS_DIR}, {@code logs} by default. */
    static Path logFile(Path dataPath) {
        String directory = System.getProperty("pnx.logs.dir");
        if (directory == null || directory.isBlank()) {
            directory = System.getenv("PNX_LOGS_DIR");
        }
        if (directory == null || directory.isBlank()) {
            directory = "logs";
        }
        return dataPath.resolve(directory).resolve("server.log");
    }

    static String logTail(Path logFile) throws IOException {
        if (!Files.isRegularFile(logFile)) {
            return "Not found\n";
        }
        String text;
        boolean fromStart;
        try (SeekableByteChannel channel = Files.newByteChannel(logFile, StandardOpenOption.READ)) {
            long size = channel.size();
            int length = (int) Math.min(size, LOG_TAIL_BYTES);
            fromStart = length == size;
            ByteBuffer buffer = ByteBuffer.allocate(length);
            channel.position(size - length);
            while (buffer.hasRemaining() && channel.read(buffer) > 0) {
                // keep reading until the chunk is full or the file ends
            }
            // new String replaces bad bytes, so a line cut in the middle of a character does not hide the rest
            text = new String(buffer.array(), 0, buffer.position(), StandardCharsets.UTF_8);
        }
        String[] lines = text.split("\r?\n", -1);
        // The first line is cut unless the chunk starts at the beginning of the file; the last one is empty after a final newline
        int first = fromStart ? 0 : 1;
        int last = lines.length > 0 && lines[lines.length - 1].isEmpty() ? lines.length - 1 : lines.length;
        ArrayDeque<String> tail = new ArrayDeque<>(LOG_TAIL_LINES);
        for (int i = Math.max(first, last - LOG_TAIL_LINES); i < last; i++) {
            tail.addLast(lines[i]);
        }
        StringBuilder builder = new StringBuilder();
        for (String line : tail) {
            builder.append(line).append('\n');
        }
        return builder.toString();
    }
}
