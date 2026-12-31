package org.powernukkitx.logging;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.ConfigurationSource;
import org.apache.logging.log4j.core.config.xml.XmlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Checks that {@code -Dpnx.logs.format=json} turns every line of {@code server.log} into a valid JSON object,
 * including messages that contain quotes, backslashes and line breaks.
 */
class JsonLogFormatTest {

    // The test classpath shadows log4j2.xml with src/test/resources, so read the production file directly
    private static final Path PRODUCTION_CONFIG = Path.of("src", "main", "resources", "log4j2.xml");

    @TempDir
    Path logDir;

    @AfterEach
    void tearDown() {
        System.clearProperty("pnx.logs.dir");
        System.clearProperty("pnx.logs.format");
    }

    private List<String> logAndReadLines(String message, Throwable throwable) throws Exception {
        System.setProperty("pnx.logs.dir", logDir.toString());
        LoggerContext context = new LoggerContext("JsonLogFormatTest");
        try (InputStream in = Files.newInputStream(PRODUCTION_CONFIG)) {
            context.start(new XmlConfiguration(context, new ConfigurationSource(in)));
        }
        try {
            context.getLogger("org.powernukkitx.Test").warn(message, throwable);
        } finally {
            context.stop();
        }
        return Files.readAllLines(logDir.resolve("server.log"), StandardCharsets.UTF_8);
    }

    @Test
    void jsonFormatWritesOneParsableObjectPerLine() throws Exception {
        System.setProperty("pnx.logs.format", "json");
        String message = "player \"Steve\" said C:\\path\nsecond line";
        List<String> lines = logAndReadLines(message, new IllegalStateException("boom"));

        Assertions.assertEquals(1, lines.size(), "a multi-line message and its stack trace must stay on one line");
        JsonObject json = JsonParser.parseString(lines.getFirst()).getAsJsonObject();
        Assertions.assertEquals(message, json.get("message").getAsString());
        Assertions.assertEquals("WARN", json.get("level").getAsString());
        Assertions.assertEquals("org.powernukkitx.Test", json.get("logger").getAsString());
        Assertions.assertFalse(json.get("thread").getAsString().isEmpty());
        Assertions.assertFalse(json.get("time").getAsString().isEmpty());
        Assertions.assertTrue(json.get("exception").getAsString().contains("IllegalStateException: boom"));
    }

    @Test
    void plainFormatIsKeptByDefault() throws Exception {
        List<String> lines = logAndReadLines("hello", null);

        Assertions.assertEquals(1, lines.size());
        Assertions.assertTrue(lines.getFirst().endsWith("WARN - hello"), lines.getFirst());
    }
}
