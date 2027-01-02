package org.powernukkitx.utils;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.powernukkitx.Server;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.level.Level;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

class CrashReportTest {

    @TempDir
    Path dataPath;

    @Test
    void writesReportWithCauseConfigAndLogTail() throws Exception {
        Files.writeString(dataPath.resolve("pnx.yml"),
                "settings:\n  motd: Hello\n  rconPassword: hunter2\n  xboxAuth: true\n", StandardCharsets.UTF_8);
        Path logs = Files.createDirectories(dataPath.resolve("logs"));
        List<String> logLines = new ArrayList<>();
        for (int i = 0; i < CrashReport.LOG_TAIL_LINES + 20; i++) {
            logLines.add("log line " + i);
        }
        Files.write(logs.resolve("server.log"), logLines, StandardCharsets.UTF_8);

        Path file = CrashReport.write(dataPath, "test crash", new IllegalStateException("boom"), null);

        Assertions.assertNotNull(file);
        Assertions.assertEquals(dataPath.resolve(CrashReport.DIRECTORY), file.getParent());
        String report = Files.readString(file, StandardCharsets.UTF_8);
        Assertions.assertTrue(report.contains("Reason: test crash"));
        Assertions.assertTrue(report.contains("Java: " + System.getProperty("java.version")));
        Assertions.assertTrue(report.contains("IllegalStateException: boom"));
        Assertions.assertTrue(report.contains("  motd: Hello"));
        Assertions.assertTrue(report.contains("  xboxAuth: true"));
        Assertions.assertTrue(report.contains("  rconPassword: " + CrashReport.MASK));
        Assertions.assertFalse(report.contains("---- server.properties ----"), "no legacy section when the file is gone");
        Assertions.assertFalse(report.contains("hunter2"), "secrets must not leak into the report");
        Assertions.assertTrue(report.contains("log line " + (CrashReport.LOG_TAIL_LINES + 19)));
        Assertions.assertFalse(report.contains("log line 19\n"), "only the last lines are kept");
        Assertions.assertTrue(report.contains("Current Thread:"), "a thread dump is taken when none is given");
    }

    @Test
    void secondReportInTheSameSecondDoesNotOverwriteTheFirst() {
        Path first = CrashReport.write(dataPath, "first", null, "dump");
        Path second = CrashReport.write(dataPath, "second", null, "dump");

        Assertions.assertNotNull(first);
        Assertions.assertNotNull(second);
        Assertions.assertNotEquals(first, second);
    }

    @Test
    void missingFilesAreReportedInsteadOfFailing() throws Exception {
        String report = CrashReport.build(dataPath, "no files", null, "given dump", java.time.LocalDateTime.now());

        Assertions.assertTrue(report.contains("given dump"));
        Assertions.assertTrue(report.contains("---- pnx.yml ----\nNot found"));
    }

    @Test
    void maskOnlyTouchesSensitiveKeysWithAValue() {
        Assertions.assertEquals("server-port=19132", CrashReport.maskProperty("server-port=19132"));
        Assertions.assertEquals("api-token=" + CrashReport.MASK, CrashReport.maskProperty("api-token=abc"));
        Assertions.assertEquals("rcon.password=", CrashReport.maskProperty("rcon.password="));
        Assertions.assertEquals("#password=abc", CrashReport.maskProperty("#password=abc"));
        Assertions.assertEquals("rcon.password: " + CrashReport.MASK, CrashReport.maskProperty("rcon.password: abc"));
        Assertions.assertEquals("  apiKey: " + CrashReport.MASK, CrashReport.maskProperty("  apiKey: abc"));
        Assertions.assertEquals("  # token: abc", CrashReport.maskProperty("  # token: abc"));
    }

    @Test
    void leftoverServerPropertiesIsMaskedToo() throws Exception {
        Files.writeString(dataPath.resolve("server.properties"), "rcon.password=hunter2\n", StandardCharsets.UTF_8);

        String report = CrashReport.build(dataPath, "legacy", null, "dump", java.time.LocalDateTime.now());

        Assertions.assertTrue(report.contains("rcon.password=" + CrashReport.MASK));
        Assertions.assertFalse(report.contains("hunter2"));
    }

    @Test
    void logTailOnlyReadsTheEndOfALargeLog() throws Exception {
        Path log = dataPath.resolve("server.log");
        StringBuilder content = new StringBuilder();
        int lines = 0;
        while (content.length() < CrashReport.LOG_TAIL_BYTES * 3) {
            content.append("log line ").append(lines++).append('\n');
        }
        Files.writeString(log, content, StandardCharsets.UTF_8);

        String tail = CrashReport.logTail(log);

        String[] tailLines = tail.split("\n");
        Assertions.assertEquals(CrashReport.LOG_TAIL_LINES, tailLines.length);
        Assertions.assertEquals("log line " + (lines - 1), tailLines[tailLines.length - 1]);
        Assertions.assertEquals("log line " + (lines - CrashReport.LOG_TAIL_LINES), tailLines[0]);
    }

    @Test
    void logFileFollowsTheConfiguredLogDirectory() {
        String previous = System.getProperty("pnx.logs.dir");
        try {
            System.setProperty("pnx.logs.dir", "custom-logs");
            Assertions.assertEquals(dataPath.resolve("custom-logs").resolve("server.log"), CrashReport.logFile(dataPath));
        } finally {
            if (previous == null) {
                System.clearProperty("pnx.logs.dir");
            } else {
                System.setProperty("pnx.logs.dir", previous);
            }
        }
    }

    @Test
    void jvmSystemPropertiesWithSecretsAreMasked() {
        Assertions.assertEquals(
                List.of("-Xmx4G", "-Ddb.password=" + CrashReport.MASK, "-Dpnx.logs.dir=logs", "-XX:+UseZGC"),
                CrashReport.maskJvmArguments(List.of("-Xmx4G", "-Ddb.password=secret", "-Dpnx.logs.dir=logs", "-XX:+UseZGC")));
    }

    @Test
    void nestedValuesOfASecretKeyAreLeftOut() throws Exception {
        Path config = Files.writeString(dataPath.resolve("pnx.yml"), """
                network:
                  tokens:
                    - leak-1
                # comment
                    - leak-2
                  privateKey: |
                    leak-3

                    leak-4
                  webhooks:
                  - leak-5
                  servers:
                    - secret:
                        leak-6
                      name: main
                  motd: Hello
                """, StandardCharsets.UTF_8);

        Assertions.assertEquals("""
                network:
                  tokens:
                    <hidden>
                # comment
                  privateKey: <hidden>

                  webhooks:
                    <hidden>
                  servers:
                    - secret:
                        <hidden>
                      name: main
                  motd: Hello
                """, CrashReport.maskedConfig(config));
    }

    @Test
    void passwordsInsideUrlsAreMasked() {
        Assertions.assertEquals("  url: http://<hidden>@host/path", CrashReport.maskProperty("  url: http://user:p@ss@host/path"));
        Assertions.assertEquals("  - turn:<hidden>@host:3478", CrashReport.maskProperty("  - turn:user:password@host:3478"));
        Assertions.assertEquals("  - stun:host:3478", CrashReport.maskProperty("  - stun:host:3478"));
        Assertions.assertEquals("  motd: me @ home", CrashReport.maskProperty("  motd: me @ home"));
        Assertions.assertEquals(
                List.of("-Dhttp.proxy=http://<hidden>@host", "-javaagent:<hidden>@host"),
                CrashReport.maskJvmArguments(List.of("-Dhttp.proxy=http://user:pass@host", "-javaagent:agent.jar=http://user:pass@host")));
    }

    @Test
    @SuppressWarnings("PMD.AvoidAccessibilityAlteration")
    void fatalErrorOnALevelThreadWritesAReport() throws Exception {
        ServerMockFixture.boot();
        Level level = Mockito.spy(ServerMockFixture.level);
        Server server = Mockito.mock(Server.class);
        Mockito.when(server.getDataPath()).thenReturn(dataPath.toString());
        Mockito.doReturn(server).when(level).getServer();
        Mockito.doThrow(new StackOverflowError("level died")).when(level).tickAndAdjustTickRate(Mockito.anyInt());
        Method doTick = Level.class.getDeclaredMethod("doTick", GameLoop.class);
        doTick.setAccessible(true);

        InvocationTargetException thrown = Assertions.assertThrows(InvocationTargetException.class,
                () -> doTick.invoke(level, GameLoop.builder().onTick(loop -> {}).build()));

        Assertions.assertInstanceOf(StackOverflowError.class, thrown.getCause());
        try (Stream<Path> reports = Files.list(dataPath.resolve(CrashReport.DIRECTORY))) {
            Assertions.assertTrue(Files.readString(reports.findFirst().orElseThrow()).contains("StackOverflowError: level died"));
        }
    }
}
