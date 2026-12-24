package org.powernukkitx;

import org.powernukkitx.block.BlockComposter;
import org.powernukkitx.block.dispenser.DispenseBehaviorRegister;
import org.powernukkitx.command.SimpleCommandMap;
import org.powernukkitx.config.ServerSettings;
import org.powernukkitx.config.YamlSnakeYamlConfigurer;
import org.powernukkitx.entity.Attribute;
import org.powernukkitx.entity.data.profession.Profession;
import org.powernukkitx.event.server.QueryRegenerateEvent;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.lang.BaseLang;
import org.powernukkitx.level.ChunkPublisherBudgetController;
import org.powernukkitx.level.DimensionEnum;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.format.LevelConfig;
import org.powernukkitx.level.format.leveldb.LevelDBProvider;
import org.powernukkitx.network.Network;
import org.powernukkitx.permission.BanList;
import org.powernukkitx.plugin.JavaPluginLoader;
import org.powernukkitx.network.positiontracking.PositionTrackingService;
import org.powernukkitx.network.process.LoginService;
import org.powernukkitx.registry.Registries;
import org.powernukkitx.scheduler.ServerScheduler;
import org.powernukkitx.utils.collection.FreezableArrayManager;
import com.google.common.util.concurrent.Uninterruptibles;
import eu.okaeri.configs.ConfigManager;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.reflect.FieldUtils;
import org.iq80.leveldb.DB;
import org.iq80.leveldb.Options;
import org.iq80.leveldb.impl.Iq80DBFactory;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

/**
 * Minimal but real server + level fixture. Boots every registry, wires a heavily
 * mocked {@link Server} (installed as the singleton) and opens a real LevelDB world
 * from the test resources. Enough runtime to construct entities, block entities and
 * exercise block behaviour that needs a level - none of which the pure unit tests reach.
 * <p>
 * Modelled on the project's original (disabled) GameMockExtension, rebuilt against the
 * current API.
 */
public final class ServerMockFixture {

    public static final Server server;
    public static final Level level;
    public static final TestPluginManager pluginManager;
    public static final Network network;

    private ServerMockFixture() {
    }

    static {
        // Another test in the same fork may have left Mockito state dirty (unfinished
        // stubbing / inline-mock registrations). Flush it so our when(...) calls bind to
        // the right invocations and don't inherit a foreign mock's behaviour.
        try {
            org.mockito.Mockito.framework().clearInlineMocks();
        } catch (Throwable ignore) {
        }
        try {
            org.mockito.Mockito.validateMockitoUsage();
        } catch (Throwable ignore) {
        }

        Registries.ENTITY.init();
        Profession.init();
        Registries.BLOCKENTITY.init();
        Registries.BLOCK.init();
        Enchantment.init();
        Registries.ITEM_RUNTIMEID.init();
        Registries.POTION.init();
        Registries.ITEM.init();
        Registries.BIOME.init();
        Registries.FUEL.init();
        Registries.GENERATE_STAGE.init();
        Registries.GENERATOR.init();
        Registries.POPULATOR.init();
        Registries.GENERATE_FEATURE.init();
        Registries.STRUCTURE_SPAWN_OVERRIDE.init();
        Registries.STRUCTURE.init();
        Registries.EFFECT.init();
        Attribute.init();
        BlockComposter.init();
        DispenseBehaviorRegister.init();

        server = mock(Server.class);
        BanList banList = mock(BanList.class);
        SimpleCommandMap simpleCommandMap = mock(SimpleCommandMap.class);

        ServerScheduler serverScheduler = new ServerScheduler();
        // doReturn(...).when(mock) form is used throughout instead of when(mock.x()) - it
        // does not rely on Mockito's thread-local "last invocation" progress, so a foreign
        // dangling stubbing leaked by another test in the same JVM fork can't derail us.
        doReturn(serverScheduler).when(server).getScheduler();
        doReturn(new LinkedHashMap<>()).when(banList).getEntires();
        doReturn(banList).when(server).getIPBans();
        doReturn(new BaseLang("eng", "src/main/resources/language")).when(server).getLanguage();

        try {
            FieldUtils.writeDeclaredStaticField(Server.class, "instance", server, true);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
        Registries.DIMENSION.init();

        final File settingsFile = new File("nukkit_fixture_" + ProcessHandle.current().pid() + ".yml");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> FileUtils.deleteQuietly(settingsFile)));
        final ServerSettings serverSettings = ConfigManager.create(ServerSettings.class, it -> {
            it.withConfigurer(new YamlSnakeYamlConfigurer());
            it.withBindFile(settingsFile);
            it.withRemoveOrphans(true);
            it.saveDefaults();
            it.load(true);
        });
        doReturn(serverSettings).when(server).getSettings();
        doReturn("1.0.0").when(server).getApiVersion();
        doReturn(java.util.Collections.emptyMap()).when(simpleCommandMap).getCommands();

        pluginManager = new TestPluginManager(server, simpleCommandMap);
        pluginManager.registerInterface(JavaPluginLoader.class);
        doReturn(pluginManager).when(server).getPluginManager();
        pluginManager.loadInternalPlugin();

        FreezableArrayManager freezableArrayManager = new FreezableArrayManager(
                serverSettings.performanceSettings().enable(),
                serverSettings.performanceSettings().slots(),
                serverSettings.performanceSettings().defaultTemperature(),
                serverSettings.performanceSettings().freezingPoint(),
                serverSettings.performanceSettings().absoluteZero(),
                serverSettings.performanceSettings().boilingPoint(),
                serverSettings.performanceSettings().melting(),
                serverSettings.performanceSettings().singleOperation(),
                serverSettings.performanceSettings().batchOperation());
        doReturn(freezableArrayManager).when(server).getFreezableArrayManager();

        doReturn("PNX").when(server).getMotd();
        doReturn(new HashMap<>()).when(server).getOnlinePlayers();
        doReturn(1).when(server).getGamemode();
        doReturn("PNX").when(server).getName();
        doReturn("1.0.0").when(server).getNukkitVersion();
        doReturn("1.0.0").when(server).getGitCommit();
        doReturn(100).when(server).getMaxPlayers();
        doReturn(false).when(server).hasWhitelist();
        doReturn(null).when(server).getTickingAreaManager();
        // Port 0 lets the OS hand each test JVM its own free UDP port. A fixed port would
        // clash when Gradle runs the fork pool in parallel and the listener bind aborts startup.
        doReturn(0).when(server).getPort();
        doReturn("127.0.0.1").when(server).getIp();
        // hmm, Network now loads the NetherNet identity from getDataPath() and a bare mock hands
        // back null there. Temp dir so the generated PEM stays out of the checkout, keys/ isn't ignored
        final File dataDir;
        try {
            dataDir = Files.createTempDirectory("pnx_fixture_data").toFile();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> FileUtils.deleteQuietly(dataDir)));
        doReturn(dataDir.getPath() + "/").when(server).getDataPath();

        final QueryRegenerateEvent queryRegenerateEvent = new QueryRegenerateEvent(server);
        doReturn(queryRegenerateEvent).when(server).getQueryInformation();
        doCallRealMethod().when(server).getNetwork();
        doReturn(false).when(server).getAutoSave();
        doReturn(true).when(server).isRunning();
        doReturn(1).when(server).getTick();
        doReturn(4).when(server).getViewDistance();
        doReturn(20).when(server).getBaseTps();
        doReturn(new ChunkPublisherBudgetController(server)).when(server).getChunkPublisherBudgetController();
        doReturn(java.util.concurrent.Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "fixture-level-tick");
            t.setDaemon(true);
            return t;
        })).when(server).getLevelTickExecutor();

        ForkJoinPool pool = new ForkJoinPool(Runtime.getRuntime().availableProcessors());
        doReturn(pool).when(server).getComputeThreadPool();
        doReturn(new ThreadPoolExecutor(2, 2, 30L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
            Thread t = new Thread(r, "fixture-chunk-io");
            t.setDaemon(true);
            return t;
        })).when(server).getChunkIoExecutor();
        doReturn(new LoginService(serverSettings.networkSettings())).when(server).getLoginService();
        // Persistent actor IDs need a negative high half, as the real allocator hands out; the mock's 0
        // is refused as soon as a generated chunk stores its actors
        final AtomicLong nextActorUniqueId = new AtomicLong();
        doAnswer(invocation -> (-1L << 32) | nextActorUniqueId.incrementAndGet()).when(server).getNewActorUniqueId();
        doReturn(simpleCommandMap).when(server).getCommandMap();
        doReturn(null).when(server).getScoreboardManager();
        try {
            final File positionTrackingDir = new File(
                    PowerNukkitX.DATA_PATH,
                    "position_tracking_db_" + ProcessHandle.current().pid() + "_" + System.nanoTime()
            );
            final DB positionTrackingDB = Iq80DBFactory.factory.open(positionTrackingDir, new Options().createIfMissing(true));
            doReturn(new PositionTrackingService(positionTrackingDB)).when(server).getPositionTrackingService();
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try {
                    positionTrackingDB.close();
                } catch (IOException ignored) {
                }
                FileUtils.deleteQuietly(positionTrackingDir);
            }));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        doNothing().when(server).sendRecipeList(any());

        // Unique per JVM fork - LevelDB takes a process file lock, so a fixed dir would
        // collide when Gradle runs test workers in parallel.
        final String levelName = "newlevel_fixture_" + ProcessHandle.current().pid() + "_" + System.nanoTime();
        final File levelDir = new File("src/test/resources/" + levelName);
        try {
            FieldUtils.writeDeclaredField(server, "levelArray", Level.EMPTY_ARRAY, true);
            FieldUtils.writeDeclaredField(server, "autoSave", false, true);
            network = new Network(server);
            FieldUtils.writeDeclaredField(server, "network", network, true);

            FileUtils.copyDirectory(new File("src/test/resources/level"), levelDir);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        Runtime.getRuntime().addShutdownHook(new Thread(() -> FileUtils.deleteQuietly(levelDir)));

        level = new Level(server, levelName, levelDir.getPath(),
                1, LevelDBProvider.class,
                new LevelConfig.GeneratorConfig("flat", 114514L, false, LevelConfig.AntiXrayMode.LOW,
                        true, DimensionEnum.OVERWORLD.getName(), new HashMap<>()));

        HashMap<Integer, Level> levels = new HashMap<>();
        levels.put(1, level);
        doReturn(levels).when(server).getLevels();
        doReturn(level).when(server).getDefaultLevel();

        CountDownLatch subTickCancelled = new CountDownLatch(1);
        server.getLevelTickExecutor().execute(() -> Uninterruptibles.awaitUninterruptibly(subTickCancelled));
        level.initLevel();
        try {
            ((ScheduledFuture<?>) FieldUtils.readDeclaredField(level, "subTickTask", true)).cancel(false);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        } finally {
            subTickCancelled.countDown();
        }
    }

    /** Force class-load / static-init. */
    public static void boot() {
    }
}
