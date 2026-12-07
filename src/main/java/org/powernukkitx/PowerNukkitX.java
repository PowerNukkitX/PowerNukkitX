package org.powernukkitx;

import org.powernukkitx.wizard.SetupWizard;
import org.powernukkitx.wizard.WizardConfig;
import com.google.common.base.Preconditions;
import io.netty.util.ResourceLeakDetector;
import io.netty.util.internal.logging.InternalLoggerFactory;
import io.netty.util.internal.logging.Log4J2LoggerFactory;
import joptsimple.OptionParser;
import joptsimple.OptionSet;
import joptsimple.OptionSpec;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LoggerContext;
import org.apache.logging.log4j.core.config.Configuration;
import org.apache.logging.log4j.core.config.LoggerConfig;
import org.powernukkitx.config.ServerSettings;
import org.powernukkitx.config.YamlSnakeYamlConfigurer;
import org.powernukkitx.registry.RegistryCache;
import org.powernukkitx.utils.CrashReport;
import eu.okaeri.configs.ConfigManager;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.powernukkitx.utils.Utils.dynamic;

/*
 * ______                      _   _       _    _    _ _  __   __
 * | ___ \                    | \ | |     | |  | |  (_) | \ \ / /
 * | |_/ /____      _____ _ __|  \| |_   _| | _| | ___| |_ \ V /
 * |  __/ _ \ \ /\ / / _ \ '__| . ` | | | | |/ / |/ / | __|/   \
 * | | | (_) \ V  V /  __/ |  | |\  | |_| |   <|   <| | |_/ /^\ \
 * \_|  \___/ \_/\_/ \___|_|  \_| \_/\__,_|_|\_\_|\_\_|\__\/   \/
 *
 */

/**
 * The launcher class of PNX, including the {@code main} function.
 *
 * @author MagicDroidX(code) @ Nukkit Project
 * @author Fenxie Dama (javadoc) @ Nukkit Project
 * @since Nukkit 1.0 | Nukkit API 1.0.0
 */
@Slf4j
public class PowerNukkitX {
    public final static Properties GIT_INFO = getGitInfo();
    public final static String VERSION = getVersion();
    public final static String CODENAME = dynamic("PowerNukkitX");
    public final static String GIT_COMMIT = getGitCommit();
    public final static String API_VERSION = dynamic("3.0.6");
    public final static String PATH = System.getProperty("user.dir") + "/";
    public final static String DATA_PATH = System.getProperty("user.dir") + "/";
    public final static String PLUGIN_PATH = DATA_PATH + "plugins";
    public static final long START_TIME = System.currentTimeMillis();
    public static boolean ANSI = true;
    public static boolean TITLE = false;
    public static boolean shortTitle = requiresShortTitle();
    public static int DEBUG = 1;
    public static int CHROME_DEBUG_PORT = -1;
    public static List<String> JS_DEBUG_LIST = new LinkedList<>();

    private static FileChannel instanceLockChannel;
    private static FileLock instanceLock;

    public static void main(String[] args) {
        ResourceLeakDetector.setLevel(ResourceLeakDetector.Level.DISABLED);

        if (!acquireSingleInstanceLock()) {
            log.error("Another PowerNukkitX server is already running in this directory. Only one instance per data directory is allowed.");
            return;
        }

        AtomicBoolean disableSentry = new AtomicBoolean(false);
        disableSentry.set(Boolean.parseBoolean(System.getProperty("disableSentry", "false")));

        Path propertiesPath = Paths.get(DATA_PATH, "server.properties");
        if (!disableSentry.get() && Files.isRegularFile(propertiesPath)) {
            Properties properties = new Properties();
            try (Reader reader = new InputStreamReader(Files.newInputStream(propertiesPath), StandardCharsets.UTF_8)) {
                properties.load(reader);

                String value = properties.getProperty("disable-auto-bug-report", "false");
                if (value.equalsIgnoreCase("on") || value.equals("1")) {
                    value = "true";
                }

                disableSentry.set(Boolean.parseBoolean(value.toLowerCase(Locale.ENGLISH)));
            } catch (IOException e) {
                log.error("Failed to load server.properties to check disable-auto-bug-report.", e);
            }
        }

        // Force IPv4 since Nukkit is not compatible with IPv6
        System.setProperty("java.net.preferIPv4Stack", "true");
        System.setProperty("log4j.skipJansi", "false");

        // Disable memory pooling unless specified
        System.getProperties().putIfAbsent("io.netty.allocator.type", "unpooled");

        // Force Mapped ByteBuffers for LevelDB till fixed.
        System.setProperty("leveldb.mmap", "true");

        // Netty logger for debug info
        InternalLoggerFactory.setDefaultFactory(Log4J2LoggerFactory.INSTANCE);

        Thread.setDefaultUncaughtExceptionHandler((thread, thrown) ->
            log.error("Thread {} died on an uncaught throwable", thread.getName(), thrown));

        // Define args
        OptionParser parser = new OptionParser();
        parser.allowsUnrecognizedOptions();
        OptionSpec<Void> helpSpec = parser.accepts("help", "Shows this page").forHelp();
        OptionSpec<Void> ansiSpec = parser.accepts("disable-ansi", "Disables console coloring");
        OptionSpec<Void> titleSpec = parser.accepts("enable-title", "Enables title at the top of the window");
        OptionSpec<String> vSpec = parser.accepts("v", "Set verbosity of logging").withRequiredArg().ofType(String.class);
        OptionSpec<String> verbositySpec = parser.accepts("verbosity", "Set verbosity of logging").withRequiredArg().ofType(String.class);
        OptionSpec<String> languageSpec = parser.accepts("language", "Set a predefined language").withOptionalArg().ofType(String.class);
        OptionSpec<Void> skipSetupSpec = parser.accepts("skip-setup", "Skip the setup wizard and use default values");
        OptionSpec<Void> acceptLicense = parser.accepts("accept-license", "Accept the license automatically");
        OptionSpec<Integer> chromeDebugPortSpec = parser.accepts("chrome-debug", "Debug javascript using chrome dev tool with specific port.").withRequiredArg().ofType(Integer.class);
        OptionSpec<String> jsDebugPortSpec = parser.accepts("js-debug", "Debug javascript using chrome dev tool with specific port.").withRequiredArg().ofType(String.class);
        OptionSpec<String> serverNameSpec = parser.accepts("server-name", "Set the server name (MOTD)").withRequiredArg().ofType(String.class);
        OptionSpec<Integer> portSpec = parser.accepts("port", "Set the server port").withRequiredArg().ofType(Integer.class);
        OptionSpec<Void> aotTrainSpec = parser.accepts("aot-train", "Load the registries and exit. Run once with -XX:AOTCacheOutput=<file>, then start with -XX:AOTCache=<file> for a faster boot");

        // Parse arguments
        OptionSet options = parser.parse(args);

        if (options.has(helpSpec)) {
            try {
                // Display help page
                parser.printHelpOn(System.out);
            } catch (IOException e) {
                // ignore
            }
            return;
        }

        if (options.has(aotTrainSpec)) {
            trainAotCache();
            return;
        }

        ANSI = !options.has(ansiSpec);
        TITLE = options.has(titleSpec);

        String verbosity = Optional.ofNullable(options.valueOf(vSpec))
                .orElse(options.valueOf(verbositySpec));

        if (verbosity != null) {
            try {
                Level level = Level.valueOf(verbosity);
                PowerNukkitX.setLogLevel(level);
            } catch (Exception e) {
                // ignore
            }
        }

        String language = options.valueOf(languageSpec);
        boolean skipSetup = options.has(skipSetupSpec);
        boolean autoAcceptLicense = options.has(acceptLicense);

        if (options.has(chromeDebugPortSpec)) {
            CHROME_DEBUG_PORT = options.valueOf(chromeDebugPortSpec);
        }

        if (options.has(jsDebugPortSpec)) {
            JS_DEBUG_LIST = Arrays.stream(options.valueOf(jsDebugPortSpec).split(","))
                    .toList();
        }

        String serverName = options.valueOf(serverNameSpec);
        Integer port = options.valueOf(portSpec);

        File legacyNukkit = new File(DATA_PATH + "nukkit.yml");
        File legacyProps = new File(DATA_PATH + "server.properties");
        File configFile = new File(DATA_PATH + "pnx.yml");

        boolean hasLegacyConfig = legacyNukkit.exists() && legacyProps.exists();
        WizardConfig wizardConfig = null;

        if (!configFile.exists() && !hasLegacyConfig && !skipSetup) {
            log.info("First-time setup detected. Running setup wizard...");
            try (SetupWizard wizard = new SetupWizard()) {
                wizardConfig = wizard.run(language, false, autoAcceptLicense, serverName, port);
                if (wizardConfig != null && !wizardConfig.isLicenseAccepted()) {
                    log.error("Setup wizard did not accept the license. Startup cancelled.");
                    return;
                }
                if (wizardConfig != null && wizardConfig.getLanguage() != null) {
                    language = wizardConfig.getLanguage();
                }
            } catch (Exception e) {
                log.error("Failed to run setup wizard", e);
                log.info("Continuing with default configuration...");
                if (language == null) {
                    language = "eng";
                }
            }
        } else if (!configFile.exists() && skipSetup) {
            try (SetupWizard wizard = new SetupWizard()) {
                String lang = (language != null && !language.isEmpty()) ? language : "eng";
                wizard.setBaseLang(new org.powernukkitx.lang.BaseLang(lang));
                if (!autoAcceptLicense && !hasLegacyConfig) {
                    boolean accepted = wizard.acceptLicense(false);
                    if (!accepted) {
                        System.out.println("License not accepted. Exiting.");
                        return;
                    }
                }
            } catch (Exception e) {
                log.error("Failed to display license acceptance dialog", e);
                return;
            }
            wizardConfig = new WizardConfig();
            if (serverName != null && !serverName.isEmpty()) {
                wizardConfig.setMotd(serverName);
            }
            if (port != null) {
                wizardConfig.setPort(port);
            }
        }

        try {
            if (TITLE) {
                System.out.print((char) 0x1b + "]0;PowerNukkitX is starting up..." + (char) 0x07);
            }
            new Server(PATH, DATA_PATH, PLUGIN_PATH, language, wizardConfig);
        } catch (Throwable t) {
            log.error("", t);
            CrashReport.write(Path.of(DATA_PATH), "The server stopped because of an uncaught exception", t, null);
        }

        if (TITLE) {
            System.out.print((char) 0x1b + "]0;Stopping Server..." + (char) 0x07);
        }
        log.info("Stopping other threads");

        for (Thread thread : java.lang.Thread.getAllStackTraces().keySet()) {
            if (!(thread instanceof InterruptibleThread)) {
                continue;
            }
            log.debug("Stopping {} thread", thread.getClass().getSimpleName());
            if (thread.isAlive()) {
                thread.interrupt();
            }
        }

        if (TITLE) {
            System.out.print((char) 0x1b + "]0;Server Stopped" + (char) 0x07);
        }
        LogManager.shutdown();
        Runtime.getRuntime().halt(0); // force exit
    }

    private static void trainAotCache() {
        int status = 0;
        try {
            ServerSettings settings = ConfigManager.create(ServerSettings.class, it -> {
                it.withConfigurer(new YamlSnakeYamlConfigurer());
                it.withBindFile(new File(DATA_PATH, "pnx.yml"));
                it.withRemoveOrphans(true);
                it.saveDefaults();
                it.load(true);
            });
            boolean creativeInventoryEnabled = settings.gameplaySettings().enableCreativeInventory();
            boolean recipesEnabled = settings.gameplaySettings().enableRecipes() && creativeInventoryEnabled;
            boolean useRegistryCache = settings.performanceSettings().registryCacheEnabled()
                    && creativeInventoryEnabled && recipesEnabled;
            RegistryCache registryCache = useRegistryCache
                    ? RegistryCache.tryLoad(Path.of(settings.performanceSettings().registryCachePath()))
                    : null;
            Server.startRegistries(ForkJoinPool.commonPool(), registryCache, creativeInventoryEnabled, recipesEnabled).join();
            log.info("AOT training run finished");
        } catch (Throwable t) {
            log.error("AOT training run failed", t);
            status = 1;
        }
        LogManager.shutdown();
        System.exit(status);
    }

    // Holds an exclusive lock on server.lock so a second server started from the same directory or jar refuses to boot.
    private static boolean acquireSingleInstanceLock() {
        try {
            Path lockPath = Paths.get(DATA_PATH, "server.lock");
            instanceLockChannel = FileChannel.open(lockPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
            instanceLock = instanceLockChannel.tryLock();
            if (instanceLock == null) {
                instanceLockChannel.close();
                instanceLockChannel = null;
                return false;
            }
            Runtime.getRuntime().addShutdownHook(new Thread(PowerNukkitX::releaseSingleInstanceLock));
            return true;
        } catch (OverlappingFileLockException e) {
            return false;
        } catch (IOException e) {
            log.error("Failed to acquire single-instance lock", e);
            return false;
        }
    }

    private static void releaseSingleInstanceLock() {
        try {
            if (instanceLock != null) {
                instanceLock.release();
            }
            if (instanceLockChannel != null) {
                instanceLockChannel.close();
            }
        } catch (IOException e) {
            // ignore, JVM is shutting down
        }
    }

    private static boolean requiresShortTitle() {
        //Shorter title for Microsoft Windows 8/2012
        String osName = System.getProperty("os.name").toLowerCase(Locale.ENGLISH);
        return osName.contains("windows") && (osName.contains("windows 8") || osName.contains("2012"));
    }

    private static Properties getGitInfo() {
        try {
            InputStream gitFileStream = PowerNukkitX.class.getModule().getResourceAsStream("git.properties");
            if (gitFileStream == null) {
                return null;
            }
            Properties properties = new Properties();
            try (InputStream in = gitFileStream) {
                properties.load(in);
            }
            return properties;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String getVersion() {
        if (GIT_INFO == null) {
            return "3.0.0-DEV-SNAPSHOT";
        }

        String version = GIT_INFO.getProperty("git.build.version");
        if (version == null || version.isEmpty()) {
            version = GIT_INFO.getProperty("git.commit.id.describe");
        }

        return (version != null && !version.isEmpty() && !version.equals("unspecified")) ? version : "3.0.1-DEV-SNAPSHOT";
    }

    private static String getGitCommit() {
        StringBuilder version = new StringBuilder();
        version.append("git-");
        String commitId;
        if (GIT_INFO == null || (commitId = GIT_INFO.getProperty("git.commit.id.abbrev")) == null) {
            return version.append("null").toString();
        }
        return version.append(commitId).toString();
    }

    public static void setLogLevel(Level level) {
        Preconditions.checkNotNull(level, "level");
        LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
        Configuration log4jConfig = ctx.getConfiguration();
        LoggerConfig loggerConfig = log4jConfig.getLoggerConfig(org.apache.logging.log4j.LogManager.ROOT_LOGGER_NAME);
        loggerConfig.setLevel(level);
        ctx.updateLoggers();
    }

    public static Level getLogLevel() {
        LoggerContext ctx = (LoggerContext) LogManager.getContext(false);
        Configuration log4jConfig = ctx.getConfiguration();
        LoggerConfig loggerConfig = log4jConfig.getLoggerConfig(org.apache.logging.log4j.LogManager.ROOT_LOGGER_NAME);
        return loggerConfig.getLevel();
    }
}
