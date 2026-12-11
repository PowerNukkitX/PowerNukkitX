package org.powernukkitx.utils;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

class CrashReportTest {

    @TempDir
    Path dataPath;

    @Test
    void writesReportWithCauseConfigAndLogTail() throws Exception {
        Files.writeString(dataPath.resolve("server.properties"),
                "motd=Hello\nrcon.password=hunter2\nxbox-auth=true\n", StandardCharsets.UTF_8);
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
        Assertions.assertTrue(report.contains("motd=Hello"));
        Assertions.assertTrue(report.contains("xbox-auth=true"));
        Assertions.assertTrue(report.contains("rcon.password=" + CrashReport.MASK));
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
        Assertions.assertTrue(report.contains("---- server.properties ----\nNot found"));
    }

    @Test
    void maskOnlyTouchesSensitiveKeysWithAValue() {
        Assertions.assertEquals("server-port=19132", CrashReport.maskProperty("server-port=19132"));
        Assertions.assertEquals("api-token=" + CrashReport.MASK, CrashReport.maskProperty("api-token=abc"));
        Assertions.assertEquals("rcon.password=", CrashReport.maskProperty("rcon.password="));
        Assertions.assertEquals("#password=abc", CrashReport.maskProperty("#password=abc"));
    }

    @Test
    void jvmSystemPropertiesWithSecretsAreMasked() {
        Assertions.assertEquals(
                List.of("-Xmx4G", "-Ddb.password=" + CrashReport.MASK, "-Dpnx.logs.dir=logs", "-XX:+UseZGC"),
                CrashReport.maskJvmArguments(List.of("-Xmx4G", "-Ddb.password=secret", "-Dpnx.logs.dir=logs", "-XX:+UseZGC")));
    }
}
