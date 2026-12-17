package org.powernukkitx.logging;

import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.appender.RollingRandomAccessFileAppender;
import org.apache.logging.log4j.core.appender.rolling.CompositeTriggeringPolicy;
import org.apache.logging.log4j.core.appender.rolling.DefaultRolloverStrategy;
import org.apache.logging.log4j.core.appender.rolling.SizeBasedTriggeringPolicy;
import org.apache.logging.log4j.core.appender.rolling.TriggeringPolicy;
import org.apache.logging.log4j.core.appender.rolling.action.DeleteAction;
import org.apache.logging.log4j.core.appender.rolling.action.IfFileName;
import org.apache.logging.log4j.core.config.ConfigurationSource;
import org.apache.logging.log4j.core.config.xml.XmlConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Loads the production {@code log4j2.xml} in an isolated {@link LoggerContext} and checks that the
 * rotation and retention settings are resolved from system properties.
 */
class LogRotationConfigTest {

    private static final String[] PROPERTIES = {
            "pnx.logs.dir", "pnx.logs.maxFileSize", "pnx.logs.maxFilesPerDay",
            "pnx.logs.retentionDays", "pnx.logs.maxTotalSize"
    };

    private static final Path PRODUCTION_CONFIG = Path.of("src", "main", "resources", "log4j2.xml");

    @TempDir
    Path logDir;

    private LoggerContext context;

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.stop();
        }
        for (String property : PROPERTIES) {
            System.clearProperty(property);
        }
    }

    private RollingRandomAccessFileAppender loadFileAppender() throws Exception {
        context = new LoggerContext("LogRotationConfigTest");
        // The test classpath shadows log4j2.xml with src/test/resources, so read the production file directly
        try (InputStream in = Files.newInputStream(PRODUCTION_CONFIG)) {
            XmlConfiguration configuration = new XmlConfiguration(context, new ConfigurationSource(in));
            context.start(configuration);
        }
        RollingRandomAccessFileAppender appender = context.getConfiguration().getAppender("File");
        Assertions.assertNotNull(appender, "File appender must exist");
        return appender;
    }

    private static SizeBasedTriggeringPolicy sizePolicy(RollingRandomAccessFileAppender appender) {
        TriggeringPolicy policy = appender.getManager().getTriggeringPolicy();
        Assertions.assertInstanceOf(CompositeTriggeringPolicy.class, policy);
        return Arrays.stream(((CompositeTriggeringPolicy) policy).getTriggeringPolicies())
                .filter(SizeBasedTriggeringPolicy.class::isInstance)
                .map(SizeBasedTriggeringPolicy.class::cast)
                .findFirst()
                .orElseThrow(() -> new AssertionError("SizeBasedTriggeringPolicy missing"));
    }

    @Test
    void defaultsApplyWhenNothingIsConfigured() throws Exception {
        System.setProperty("pnx.logs.dir", logDir.toString());
        RollingRandomAccessFileAppender appender = loadFileAppender();

        Assertions.assertEquals(logDir.resolve("server.log").toString(), Path.of(appender.getFileName()).toString());
        Assertions.assertEquals(100L * 1024 * 1024, sizePolicy(appender).getMaxFileSize());

        DefaultRolloverStrategy strategy = (DefaultRolloverStrategy) appender.getManager().getRolloverStrategy();
        Assertions.assertEquals(20, strategy.getMaxIndex());
        Assertions.assertTrue(strategy.getCustomActions().stream().anyMatch(DeleteAction.class::isInstance),
                "archives must have a Delete retention action");
    }

    @Test
    void systemPropertiesOverrideDefaults() throws Exception {
        System.setProperty("pnx.logs.dir", logDir.toString());
        System.setProperty("pnx.logs.maxFileSize", "10 MB");
        System.setProperty("pnx.logs.maxFilesPerDay", "5");
        RollingRandomAccessFileAppender appender = loadFileAppender();

        Assertions.assertEquals(10L * 1024 * 1024, sizePolicy(appender).getMaxFileSize());
        Assertions.assertEquals(5, ((DefaultRolloverStrategy) appender.getManager().getRolloverStrategy()).getMaxIndex());
        Assertions.assertTrue(appender.getFilePattern().startsWith(logDir.toString()),
                "archives must be written next to server.log");
    }

    @Test
    void retentionOnlyDeletesServerArchives() throws Exception {
        System.setProperty("pnx.logs.dir", logDir.toString());
        RollingRandomAccessFileAppender appender = loadFileAppender();

        Assertions.assertEquals("server-%d{yyyy-MM-dd}-%i.log.gz", Path.of(appender.getFilePattern()).getFileName().toString());
        DeleteAction delete = ((DefaultRolloverStrategy) appender.getManager().getRolloverStrategy()).getCustomActions().stream()
                .filter(DeleteAction.class::isInstance)
                .map(DeleteAction.class::cast)
                .findFirst()
                .orElseThrow();
        IfFileName nameCondition = delete.getPathConditions().stream()
                .filter(IfFileName.class::isInstance)
                .map(IfFileName.class::cast)
                .findFirst()
                .orElseThrow();
        Assertions.assertEquals("glob:server-*.log.gz", nameCondition.getSyntaxAndPattern());
    }
}
