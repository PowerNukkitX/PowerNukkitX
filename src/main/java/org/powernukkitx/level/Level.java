package org.powernukkitx.level;

import org.cloudburstmc.protocol.bedrock.data.payload.move.MoveActorDeltaData;
import org.cloudburstmc.protocol.bedrock.data.payload.move.PositionMode;
import org.powernukkitx.Player;
import org.powernukkitx.PlayerHandle;
import org.powernukkitx.Server;
import org.powernukkitx.api.NonComputationAtomic;
import org.powernukkitx.block.*;
import org.powernukkitx.block.customblock.BlockDataDriven;
import org.powernukkitx.block.customblock.CustomBlock;
import org.powernukkitx.block.customblock.CustomBlockDefinition;
import org.powernukkitx.block.customblock.CustomBlockDefinition.BlockTickSettings;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.block.property.enums.PortalAxis;
import org.powernukkitx.blockentity.BlockEntity;
import org.powernukkitx.blockentity.BlockEntityMobSpawner;
import org.powernukkitx.blockentity.BlockEntitySpawnable;
import org.powernukkitx.config.category.GameplaySettings;
import org.powernukkitx.config.category.LevelSettings;
import org.powernukkitx.event.level.ChunkTickEvent;
import org.powernukkitx.level.enderdragon.EndDragonFight;
import org.powernukkitx.level.portal.PortalManager;
import org.powernukkitx.level.tickingarea.TickingArea;
import org.powernukkitx.level.tickingarea.manager.TickingAreaManager;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityAsyncPrepare;
import org.powernukkitx.entity.EntityID;
import org.powernukkitx.entity.EntityIntelligent;
import org.powernukkitx.entity.EntityQueryOptions;
import org.powernukkitx.entity.item.EntityAreaEffectCloud;
import org.powernukkitx.entity.item.EntityFireworksRocket;
import org.powernukkitx.entity.item.EntityItem;
import org.powernukkitx.entity.item.EntityPainting;
import org.powernukkitx.entity.item.EntityXpOrb;
import org.powernukkitx.entity.projectile.EntityProjectile;
import org.powernukkitx.entity.weather.EntityLightningBolt;
import org.powernukkitx.event.block.BlockBreakEvent;
import org.powernukkitx.event.block.BlockChangeEvent;
import org.powernukkitx.event.block.BlockPlaceEvent;
import org.powernukkitx.event.block.BlockUpdateEvent;
import org.powernukkitx.event.level.ChunkLoadEvent;
import org.powernukkitx.event.level.ChunkUnloadEvent;
import org.powernukkitx.event.level.LevelSaveEvent;
import org.powernukkitx.event.level.LevelUnloadEvent;
import org.powernukkitx.event.level.SpawnChangeEvent;
import org.powernukkitx.event.level.ThunderChangeEvent;
import org.powernukkitx.event.level.WeatherChangeEvent;
import org.powernukkitx.event.player.PlayerInteractEvent;
import org.powernukkitx.event.player.PlayerInteractEvent.Action;
import org.powernukkitx.event.weather.LightningStrikeEvent;
import org.powernukkitx.inventory.BlockInventoryHolder;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.level.format.Chunk;
import org.powernukkitx.level.format.ChunkSection;
import org.powernukkitx.level.format.ChunkFinalizationState;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.format.LevelConfig;
import org.powernukkitx.level.format.LevelProvider;
import org.powernukkitx.level.format.LevelProviderFactory;
import org.powernukkitx.level.format.LevelProviderManager;
import org.powernukkitx.level.format.ReflectiveLevelProviderFactory;
import org.powernukkitx.level.format.UnsafeChunk;
import org.powernukkitx.level.format.leveldb.LevelDBProvider;
import org.powernukkitx.level.generator.BiomedGenerator;
import org.powernukkitx.level.generator.ChunkGenerationManager;
import org.powernukkitx.level.generator.ChunkGenerationState;
import org.powernukkitx.level.lighting.InitialLightingManager;
import org.powernukkitx.level.lighting.RuntimeLightingManager;
import org.powernukkitx.level.lighting.SubChunkLightUpdate;
import org.powernukkitx.level.generator.Generator;
import org.powernukkitx.level.generator.biome.BiomePicker;
import org.powernukkitx.level.generator.holder.ObjectHolder;
import org.powernukkitx.level.particle.DestroyBlockParticle;
import org.powernukkitx.level.particle.Particle;
import org.powernukkitx.level.redstone.circuit.CircuitSystem;
import org.powernukkitx.level.structure.StructureNeighborUpdates;
import org.powernukkitx.level.updater.chunk.NeighborAwareChunkUpgrader;
import org.powernukkitx.level.util.EntityQueryUtils;
import org.powernukkitx.level.util.SimpleTickCachedBlockStore;
import org.powernukkitx.level.util.TickCachedBlockStore;
import org.powernukkitx.level.vibration.SimpleVibrationManager;
import org.powernukkitx.level.vibration.VibrationEvent;
import org.powernukkitx.level.vibration.VibrationManager;
import org.powernukkitx.level.vibration.VibrationType;
import org.powernukkitx.level.village.VillageManager;
import org.powernukkitx.math.*;
import org.powernukkitx.math.BlockFace.Plane;
import org.powernukkitx.metadata.BlockMetadataStore;
import org.powernukkitx.metadata.MetadataValue;
import org.powernukkitx.metadata.Metadatable;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.FloatTag;
import org.powernukkitx.nbt.tag.ListTag;
import org.powernukkitx.network.process.cache.ClientBlobCacheManager;
import org.powernukkitx.plugin.InternalPlugin;
import org.powernukkitx.plugin.Plugin;
import org.powernukkitx.registry.Registries;
import org.powernukkitx.scheduler.BlockUpdateScheduler;
import org.powernukkitx.scheduler.RandomBlockUpdateScheduler;
import org.powernukkitx.scheduler.ServerScheduler;
import org.powernukkitx.utils.*;
import org.powernukkitx.utils.collection.nb.Int2ObjectNonBlockingMap;
import org.powernukkitx.utils.collection.nb.Long2ObjectNonBlockingMap;
import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.*;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.AbilitiesIndex;
import org.cloudburstmc.protocol.bedrock.data.ActorBlockSyncMessageId;
import org.cloudburstmc.protocol.bedrock.data.BlockChangeEntry;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.LevelEventType;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.data.biome.BiomeDefinitionData;
import org.cloudburstmc.protocol.bedrock.data.payload.clock.InitializeRegistryData;
import org.cloudburstmc.protocol.bedrock.data.payload.clock.SyncStateData;
import org.cloudburstmc.protocol.bedrock.data.payload.clock.SyncWorldClockStateData;
import org.cloudburstmc.protocol.bedrock.data.payload.clock.TimeMarkerData;
import org.cloudburstmc.protocol.bedrock.data.payload.clock.WorldClockData;
import org.cloudburstmc.protocol.bedrock.data.payload.common.DimensionType;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.ItemUsePredictedResult;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.ItemUseTriggerType;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.transaction.data.ItemUseInventoryTransaction;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.awt.*;
import java.io.File;
import java.lang.ref.SoftReference;
import java.util.*;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiPredicate;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.PooledByteBufAllocator;

import static org.powernukkitx.utils.Utils.dynamic;

/**
 * @author MagicDroidX (Nukkit Project)
 */
@Slf4j
public class Level implements Metadatable, LiquidUpdateAccess {
    // region finals - number finals
    public static final Level[] EMPTY_ARRAY = new Level[0];
    public static final int BLOCK_UPDATE_NORMAL = 1;
    public static final int BLOCK_UPDATE_RANDOM = 2;
    public static final int BLOCK_UPDATE_SCHEDULED = 3;
    public static final int BLOCK_UPDATE_WEAK = 4;
    public static final int BLOCK_UPDATE_TOUCH = 5;
    public static final int BLOCK_UPDATE_REDSTONE = 6;
    public static final int BLOCK_UPDATE_TICK = 7;
    public static final int BLOCK_UPDATE_MOVED = dynamic(1_000_000);
    public static final int TIME_DAY = 0;
    public static final int TIME_NOON = 6000;
    public static final int TIME_SUNSET = 12000;
    public static final int TIME_NIGHT = 14000;
    public static final int TIME_MIDNIGHT = 18000;
    public static final int TIME_SUNRISE = 23000;
    public static final int TIME_FULL = 24000;

    private static final long OVERWORLD_CLOCK_ID = 7194480507151251734L;

    private static final List<TimeMarkerData> OVERWORLD_TIME_MARKERS = List.of(
            createTimeMarker(2625810911898139949L, "minecraft:sunrise", 23000, 24000),
            createTimeMarker(4918950784056990566L, "minecraft:night", 13000, 24000),
            createTimeMarker(6827470627776846754L, "minecraft:noon", 6000, 24000),
            createTimeMarker(-7184653752370368672L, "minecraft:midnight", 18000, 24000),
            createTimeMarker(-4807795260250801598L, "minecraft:day", 1000, 24000),
            createTimeMarker(-1781951082890426794L, "minecraft:sunset", 12000, 24000)
    );

    public static final int DIMENSION_OVERWORLD = 0;
    public static final int DIMENSION_NETHER = 1;
    public static final int DIMENSION_THE_END = 2;
    public static final int DIMENSION_MIN_CUSTOM = 1000;
    public static final int MAX_BLOCK_CACHE = 512; // Lower values use less memory
    private static final int LCG_CONSTANT = 1013904223;
    public static int COMPRESSION_LEVEL = 8;
    private static int levelIdCounter = 1;
    private static int chunkLoaderCounter = 1;

    private static final Set<String> ADVANCED_WORLD_START_COUNTS =
            ConcurrentHashMap.newKeySet();

    public static final int CHUNK_SIZE = 16;
    private static final double INV_CHUNK_SIZE = 1.0d / CHUNK_SIZE;
    // endregion finals - number finals

    private static final float[] MOON_BRIGHTNESS_PER_PHASE = {1f, 0.75f, 0.5f, 0.25f, 0f, 0.25f, 0.5f, 0.75f};

    private static final Set<String> randomTickBlocks = new HashSet<>(64);  // The blocks that can randomly tick
    private static final ThreadLocal<Entity[]> ENTITY_BUFFER = ThreadLocal.withInitial(() -> new Entity[512]);

    static {
        randomTickBlocks.add(BlockID.GRASS_BLOCK);
        randomTickBlocks.add(BlockID.FARMLAND);
        randomTickBlocks.add(BlockID.MYCELIUM);
        randomTickBlocks.add(BlockID.ACACIA_SAPLING);
        randomTickBlocks.add(BlockID.CHERRY_SAPLING);
        randomTickBlocks.add(BlockID.SPRUCE_SAPLING);
        randomTickBlocks.add(BlockID.BAMBOO_SAPLING);
        randomTickBlocks.add(BlockID.OAK_SAPLING);
        randomTickBlocks.add(BlockID.JUNGLE_SAPLING);
        randomTickBlocks.add(BlockID.DARK_OAK_SAPLING);
        randomTickBlocks.add(BlockID.BIRCH_SAPLING);
        randomTickBlocks.add(BlockID.ACACIA_LEAVES);
        randomTickBlocks.add(BlockID.AZALEA_LEAVES);
        randomTickBlocks.add(BlockID.BIRCH_LEAVES);
        randomTickBlocks.add(BlockID.AZALEA_LEAVES_FLOWERED);
        randomTickBlocks.add(BlockID.CHERRY_LEAVES);
        randomTickBlocks.add(BlockID.DARK_OAK_LEAVES);
        randomTickBlocks.add(BlockID.JUNGLE_LEAVES);
        randomTickBlocks.add(BlockID.MANGROVE_LEAVES);
        randomTickBlocks.add(BlockID.OAK_LEAVES);
        randomTickBlocks.add(BlockID.SPRUCE_LEAVES);
        randomTickBlocks.add(BlockID.SNOW_LAYER);
        randomTickBlocks.add(BlockID.ICE);
        randomTickBlocks.add(BlockID.FLOWING_LAVA);
        randomTickBlocks.add(BlockID.LAVA);
        randomTickBlocks.add(BlockID.CACTUS);
        randomTickBlocks.add(BlockID.BEETROOT);
        randomTickBlocks.add(BlockID.CARROTS);
        randomTickBlocks.add(BlockID.POTATOES);
        randomTickBlocks.add(BlockID.PITCHER_CROP);
        randomTickBlocks.add(BlockID.MELON_STEM);
        randomTickBlocks.add(BlockID.PUMPKIN_STEM);
        randomTickBlocks.add(BlockID.WHEAT);
        randomTickBlocks.add(BlockID.REEDS);
        randomTickBlocks.add(BlockID.RED_MUSHROOM);
        randomTickBlocks.add(BlockID.BROWN_MUSHROOM);
        randomTickBlocks.add(BlockID.NETHER_WART);
        randomTickBlocks.add(BlockID.FIRE);
        randomTickBlocks.add(BlockID.LIT_REDSTONE_ORE);
        randomTickBlocks.add(BlockID.COCOA);
        randomTickBlocks.add(BlockID.VINE);
        randomTickBlocks.add(BlockID.BRAIN_CORAL_FAN);
        randomTickBlocks.add(BlockID.BUBBLE_CORAL_FAN);
        randomTickBlocks.add(BlockID.DEAD_BRAIN_CORAL_FAN);
        randomTickBlocks.add(BlockID.DEAD_BUBBLE_CORAL_FAN);
        randomTickBlocks.add(BlockID.DEAD_FIRE_CORAL_FAN);
        randomTickBlocks.add(BlockID.DEAD_HORN_CORAL_FAN);
        randomTickBlocks.add(BlockID.DEAD_TUBE_CORAL_FAN);
        randomTickBlocks.add(BlockID.FIRE_CORAL_FAN);
        randomTickBlocks.add(BlockID.HORN_CORAL_FAN);
        randomTickBlocks.add(BlockID.TUBE_CORAL_FAN);
        randomTickBlocks.add(BlockID.KELP);
        randomTickBlocks.add(BlockID.SWEET_BERRY_BUSH);
        randomTickBlocks.add(BlockID.TURTLE_EGG);
        randomTickBlocks.add(BlockID.BAMBOO);
        randomTickBlocks.add(BlockID.CRIMSON_NYLIUM);
        randomTickBlocks.add(BlockID.WARPED_NYLIUM);
        randomTickBlocks.add(BlockID.TWISTING_VINES);
        randomTickBlocks.add(BlockID.CHORUS_FLOWER);
        randomTickBlocks.add(BlockID.COPPER_BLOCK);
        randomTickBlocks.add(BlockID.EXPOSED_COPPER);
        randomTickBlocks.add(BlockID.WEATHERED_COPPER);
        randomTickBlocks.add(BlockID.WAXED_COPPER);
        randomTickBlocks.add(BlockID.CUT_COPPER);
        randomTickBlocks.add(BlockID.EXPOSED_CUT_COPPER);
        randomTickBlocks.add(BlockID.WEATHERED_CUT_COPPER);
        randomTickBlocks.add(BlockID.CUT_COPPER_STAIRS);
        randomTickBlocks.add(BlockID.EXPOSED_CUT_COPPER_STAIRS);
        randomTickBlocks.add(BlockID.WEATHERED_CUT_COPPER_STAIRS);
        randomTickBlocks.add(BlockID.CUT_COPPER_SLAB);
        randomTickBlocks.add(BlockID.EXPOSED_CUT_COPPER_SLAB);
        randomTickBlocks.add(BlockID.WEATHERED_CUT_COPPER_SLAB);
        randomTickBlocks.add(BlockID.DOUBLE_CUT_COPPER_SLAB);
        randomTickBlocks.add(BlockID.EXPOSED_DOUBLE_CUT_COPPER_SLAB);
        randomTickBlocks.add(BlockID.WEATHERED_DOUBLE_CUT_COPPER_SLAB);
        randomTickBlocks.add(BlockID.COPPER_BARS);
        randomTickBlocks.add(BlockID.EXPOSED_COPPER_BARS);
        randomTickBlocks.add(BlockID.WEATHERED_COPPER_BARS);
        randomTickBlocks.add(BlockID.COPPER_GRATE);
        randomTickBlocks.add(BlockID.EXPOSED_COPPER_GRATE);
        randomTickBlocks.add(BlockID.WEATHERED_COPPER_GRATE);
        randomTickBlocks.add(BlockID.COPPER_CHAIN);
        randomTickBlocks.add(BlockID.EXPOSED_COPPER_CHAIN);
        randomTickBlocks.add(BlockID.WEATHERED_COPPER_CHAIN);
        randomTickBlocks.add(BlockID.COPPER_CHEST);
        randomTickBlocks.add(BlockID.EXPOSED_COPPER_CHEST);
        randomTickBlocks.add(BlockID.WEATHERED_COPPER_CHEST);
        randomTickBlocks.add(BlockID.COPPER_GOLEM_STATUE);
        randomTickBlocks.add(BlockID.EXPOSED_COPPER_GOLEM_STATUE);
        randomTickBlocks.add(BlockID.WEATHERED_COPPER_GOLEM_STATUE);
        randomTickBlocks.add(BlockID.COPPER_LANTERN);
        randomTickBlocks.add(BlockID.EXPOSED_COPPER_LANTERN);
        randomTickBlocks.add(BlockID.WEATHERED_COPPER_LANTERN);
        randomTickBlocks.add(BlockID.LIGHTNING_ROD);
        randomTickBlocks.add(BlockID.EXPOSED_LIGHTNING_ROD);
        randomTickBlocks.add(BlockID.WEATHERED_LIGHTNING_ROD);
        randomTickBlocks.add(BlockID.COPPER_BULB);
        randomTickBlocks.add(BlockID.EXPOSED_COPPER_BULB);
        randomTickBlocks.add(BlockID.WEATHERED_COPPER_BULB);
        randomTickBlocks.add(BlockID.COPPER_DOOR);
        randomTickBlocks.add(BlockID.EXPOSED_COPPER_DOOR);
        randomTickBlocks.add(BlockID.WEATHERED_COPPER_DOOR);
        randomTickBlocks.add(BlockID.COPPER_TRAPDOOR);
        randomTickBlocks.add(BlockID.EXPOSED_COPPER_TRAPDOOR);
        randomTickBlocks.add(BlockID.WEATHERED_COPPER_TRAPDOOR);
        randomTickBlocks.add(BlockID.CHISELED_COPPER);
        randomTickBlocks.add(BlockID.EXPOSED_CHISELED_COPPER);
        randomTickBlocks.add(BlockID.WEATHERED_CHISELED_COPPER);
        randomTickBlocks.add(BlockID.BUDDING_AMETHYST);
        randomTickBlocks.add(BlockID.POINTED_DRIPSTONE);
        randomTickBlocks.add(BlockID.CAVE_VINES);
        randomTickBlocks.add(BlockID.CAVE_VINES_BODY_WITH_BERRIES);
        randomTickBlocks.add(BlockID.CAVE_VINES_HEAD_WITH_BERRIES);
        randomTickBlocks.add(BlockID.TORCHFLOWER_CROP);
        randomTickBlocks.add(BlockID.CLOSED_EYEBLOSSOM);
        randomTickBlocks.add(BlockID.OPEN_EYEBLOSSOM);
        randomTickBlocks.add(BlockID.WEEPING_VINES);
        randomTickBlocks.add(BlockID.WATER);
        randomTickBlocks.add(BlockID.MANGROVE_PROPAGULE);
        randomTickBlocks.add(BlockID.SULFUR_SPIKE);
        randomTickBlocks.add(BlockID.ICICLE);
    }

    private record PendingActorLink(long vehicleUniqueId, int linkId) {
    }

    /**
     * Advances the WorldStartCount once per world folder.
     */
    public void advanceWorldStartCount() {
        if (!ADVANCED_WORLD_START_COUNTS.add(this.folderPath)) return;
        LevelProvider levelProvider = requireProvider();
        if (!(levelProvider instanceof LevelDBProvider levelDBProvider)) return;
        long worldStartCount = levelDBProvider.getLevelData().getWorldStartCount() & 0xffffffffL;
        levelDBProvider.getLevelData().setWorldStartCount((worldStartCount - 1L) & 0xffffffffL);
        LevelDBProvider.writeLevelDat(this.folderPath, levelDBProvider.getLevelData());
    }

    /**
     * Returns the next server-global persistent ActorUniqueID.
     *
     * @return the next persistent ActorUniqueID
     */
    public long getNewUniqueID() {
        return this.server.getNewActorUniqueId();
    }

    /**
     * Returns the resolved chunk ticking radius for this level.
     */
    public int getChunkTickRadius() {
        return chunkTickRadius;
    }

    @NonComputationAtomic
    public final Long2ObjectNonBlockingMap<Entity> updateEntities = new Long2ObjectNonBlockingMap<>();
    @NonComputationAtomic
    private final Long2ObjectNonBlockingMap<BlockEntity> blockEntities = new Long2ObjectNonBlockingMap<>();
    @NonComputationAtomic
    private final Long2ObjectNonBlockingMap<Player> players = new Long2ObjectNonBlockingMap<>();
    @NonComputationAtomic
    private final Long2ObjectNonBlockingMap<Entity> entities = new Long2ObjectNonBlockingMap<>();
    /** Chunk loads started by {@link #getChunkAsync(int, int, boolean)} that have not finished yet. */
    private final Long2ObjectNonBlockingMap<CompletableFuture<IChunk>> pendingChunkLoads = new Long2ObjectNonBlockingMap<>();
    @NonComputationAtomic
    private final Long2ObjectNonBlockingMap<Entity> entitiesByUniqueId = new Long2ObjectNonBlockingMap<>();
    private final ConcurrentHashMap<Long, ConcurrentLinkedQueue<PendingActorLink>> pendingActorLinks = new ConcurrentHashMap<>();
    private final ConcurrentLinkedQueue<BlockEntity> updateBlockEntities = new ConcurrentLinkedQueue<>();
    /**
     * Membership index for {@link #updateBlockEntities}. The queue keeps the tick order, but
     * {@code contains} on it is a linear walk, and scheduling an update ran that walk over every
     * queued block entity on a level that can hold thousands of them.
     */
    private final Set<BlockEntity> updateBlockEntitySet = ConcurrentHashMap.newKeySet();
    /**
     * Server-wide count of chunks that have finished generating, across all levels. Incremented once per completed
     * generation (async and sync paths). Used by {@code /debug genrate} to report chunk generation throughput.
     */
    public static final AtomicLong GENERATED_CHUNK_COUNT = new AtomicLong();
    private final Server server;
    private final EndDragonFight endDragonFight;
    private final PortalManager portalManager;
    private final int levelId;
    // Loaders still remain single-threaded
    private final Int2ObjectOpenHashMap<ChunkLoader> loaders = new Int2ObjectOpenHashMap<>();
    private final Int2IntMap loaderCounter = new Int2IntOpenHashMap();
    /*
     * <ChunkIndex,<ChunkLoader ID,ChunkLoader>>
     */
    private final Long2ObjectNonBlockingMap<Map<Integer, ChunkLoader>> chunkLoaders = new Long2ObjectNonBlockingMap<>();
    private final Long2IntOpenHashMap chunkViewReferences = new Long2IntOpenHashMap();
    private final Long2IntOpenHashMap generationTaskReferences = new Long2IntOpenHashMap();
    private final Map<UUID, LongOpenHashSet> tickingAreaChunkViews = new HashMap<>();
    // Computation atomicity may be required in addChunkPacket(int, int, DataPacket)
    private final ConcurrentHashMap<Long, Deque<BedrockPacket>> chunkPackets = new ConcurrentHashMap<>();
    /**
     * Chunk entity snapshots shared by AI sensors during the parallel AI phase, {@code null} outside of it,
     * see {@link #getSensorEntities(int, int)}.
     */
    private volatile Long2ObjectNonBlockingMap<Entity[]> sensorEntitySnapshots;
    @NonComputationAtomic
    private final LongArraySet unloadingChunks = new LongArraySet();
    private final Long2ObjectNonBlockingMap<Long> unloadQueue = new Long2ObjectNonBlockingMap<>();
    @NonComputationAtomic
    private final Long2ObjectNonBlockingMap<TickCachedBlockStore> tickCachedBlocks = new Long2ObjectNonBlockingMap<>();
    private final LongSet highLightChunks = new LongOpenHashSet();
    // Avoid OOM, gc'd references result in whole chunk being sent (possibly higher cpu)
    private final Long2ObjectOpenHashMap<SoftReference<Int2ObjectOpenHashMap<Object>>> changedBlocks = new Long2ObjectOpenHashMap<>();
    // Storing the vector is redundant
    private final Object changeBlocksPresent = new Object();
    // Storing extra blocks past 512 is redundant
    private final Int2ObjectOpenHashMap<Object> changeBlocksFullMap = new Int2ObjectOpenHashMap<>() {
        @Override
        public int size() {
            return Character.MAX_VALUE;
        }
    };
    private final Queue<QueuedUpdate> normalUpdateQueue = new ConcurrentLinkedDeque<>();
    private record ChunkSendRequest(Player player, ClientBlobCacheManager.TransferBatch cacheTransferBatch) {
    }

    @NonComputationAtomic
    private final Long2ObjectNonBlockingMap<Int2ObjectNonBlockingMap<ChunkSendRequest>> chunkSendQueue = new Long2ObjectNonBlockingMap<>();
    private final Long2IntMap chunkTickList = new Long2IntOpenHashMap();
    private final CircuitSystem circuitSystem = new CircuitSystem();
    private final LongSet legacyStateChunks = new LongOpenHashSet();
    private final LongSet legacyStateRetries = new LongOpenHashSet();
    private final VibrationManager vibrationManager = new SimpleVibrationManager(this);
    private final VillageManager villageManager = new VillageManager(this);
    public boolean stopTime;
    public int skyLightSubtracted;
    public int sleepTicks = 0;
    public int noSleepNights = 0;
    public int tickRateTime = 0;
    /**
     * Duration of the last level tick in nanoseconds. Millisecond-resolution
     * {@link #tickRateTime} is useless for budgets below 1 ms at high tick rates.
     */
    public long tickRateTimeNanos = 0;
    public int tickRateCounter = 0;
    /** The thread inside {@link #doTick(int)} right now, or null between ticks. */
    private volatile Thread tickingThread;
    /**
     * When the tps is too low, the tps optimization delay rises; compute-intensive tasks should only run once every this many ticks
     */
    public int tickRateOptDelay = 1;
    public GameRules gameRules;
    private AtomicReference<LevelProvider> provider;
    private final AtomicBoolean closing = new AtomicBoolean();
    private DynamicProperties dynamicProperties;
    /// Cumulative world game time in ticks. Stored as a long (the provider persists it as a long)
    private long time;
    private long nextTimeSendMillis;
    private final String name;
    private final String folderPath;
    private Vector3 mutableBlock;
    private boolean autoSave;
    private BlockMetadataStore blockMetadata;
    private final Vector3 temporalVector;
    private final int chunkTickRadius;
    private final int chunksPerTicks;
    private final boolean clearChunksOnTick;
    private final Generator generator;
    private final ChunkGenerationManager chunkGenerationManager;
    private final Class<? extends Generator> generatorClass;
    private BiomePicker biomePicker;
    private ObjectHolder generatorObjectHolder;
    private int randomTickState = ThreadLocalRandom.current().nextInt();
    private int tickRate;
    private long levelCurrentTick = 0;
    private long tickTime = System.currentTimeMillis();
    private final Long2ObjectMap<IntOpenHashSet> blockLightQueue = Long2ObjectMaps.synchronize(new Long2ObjectOpenHashMap<>(8));

    private final InitialLightingManager initialLightingManager;
    private final RuntimeLightingManager runtimeLightingManager;

    private final int dimensionCount;
    private volatile Level netherPortalDestination;
    private volatile Level endPortalDestination;
    /// base tick system
    @Getter
    private final GameLoop baseTickGameLoop;
    /// sub tick system
    private ScheduledFuture<?> subTickTask;
    private final GameLoop subTickGameLoop;
    //Scheduler
    @Getter
    ServerScheduler scheduler;
    /// antiXray system
    private AntiXraySystem antiXraySystem;
    private GameplaySettings gameplaySettings;
    /** Chunk hashes covered by ticking areas of this level; rebuilt when the ticking-area version changes. */
    private LongOpenHashSet tickingAreaChunkHashes;
    /** Resolved chunk set for tick-all mode ({@code chunksPerTicks < 0}); see tickAllChunksCached. */
    private IChunk[] cachedTickChunks;
    /**
     * Chunk hash to the number of chunk loaders whose tick radius covers it, maintained
     * incrementally as loaders move rather than rebuilt from scratch. Purely geometric: it says
     * nothing about whether a chunk is loaded, which is applied later by
     * {@link #resolveTickChunks}. That separation is what lets a chunk loading or unloading
     * invalidate only the resolved array instead of forcing a full re-expansion.
     */
    private final Long2IntOpenHashMap loaderCoverage = new Long2IntOpenHashMap();
    /** {@link #loaderCoveragePosition} value meaning "this loader contributes no coverage yet". */
    private static final long COVERAGE_ABSENT = Long.MIN_VALUE;
    /**
     * Loader id to the chunk position its {@link #loaderCoverage} contribution was applied for.
     * Absent loaders report {@link #COVERAGE_ABSENT} rather than fastutil's default of zero,
     * which is indistinguishable from a real position - {@code chunkHash(0, 0)} is also zero.
     */
    private final Int2LongOpenHashMap loaderCoveragePosition = newCoveragePositionMap();
    /** Scratch for {@link #refreshLoaderCoverage}, so the radius work happens off the loaders monitor. */
    private final LongArrayList coverageRemovals = new LongArrayList();
    private final LongArrayList coverageAdditions = new LongArrayList();
    /** Set on chunk load/unload (any thread) so the tick-all cache rebuilds next tick. */
    private volatile boolean tickChunkCacheDirty = true;
    /**
     * {@link TickingAreaManager#getVersion()} the {@link #tickingAreaChunkHashes} were built
     * from. Owned by {@link #refreshTickingAreaHashes}; the tick-all cache check reads it too,
     * which is safe because that refresh runs inside the resolve it triggers.
     */
    private long tickingAreaHashesVersion = -1;
    /**
     * Whether the previous tick's entity loop saw an {@link EntityAsyncPrepare}; gates the
     * compute-pool dispatch in {@link #doTick(int)}. Starts true so the first tick dispatches.
     */
    private boolean hasAsyncPrepareEntities = true;

    /// measured level tick rate: actual doTick calls per wall-clock second (~1s window)
    private long tpsWindowStartMillis;
    private int tpsWindowTicks;
    private volatile float measuredTps;

    /// weather system
    private boolean raining = false;
    private float rainLevel = 0.0f;
    private int rainTime = 0;
    private boolean thundering = false;
    private float lightningLevel = 0.0f;
    private int thunderTime = 0;

    ///

    public Level(Server server, String name, String path, int dimSum, Class<? extends LevelProvider> provider, LevelConfig.GeneratorConfig generatorConfig) {
        this(server, name, path, dimSum,
                new ReflectiveLevelProviderFactory(LevelProviderManager.getProviderName(provider), provider),
                generatorConfig);
    }

    public Level(Server server, String name, String path, int dimSum, LevelProviderFactory providerFactory, LevelConfig.GeneratorConfig generatorConfig) {
        this.levelId = levelIdCounter++;
        this.dimensionCount = dimSum;
        this.blockMetadata = new BlockMetadataStore(this);
        this.server = server;
        this.initialLightingManager = new InitialLightingManager(this);
        this.runtimeLightingManager = new RuntimeLightingManager(this);
        this.gameplaySettings = server.getSettings().gameplaySettings();
        this.autoSave = server.getAutoSave();
        this.generatorClass = Registries.GENERATOR.get(generatorConfig.name());
        if (generatorClass == null) {
            throw new NullPointerException("Can't find generator for " + generatorConfig.name() + " The level " + name + " can't be load!");
        }
        try {
            this.generator = generatorClass.getConstructor(DimensionData.class, Map.class).newInstance(
                    generatorConfig.dimensionData(),
                    generatorConfig.preset()
            );
            this.generator.setLevel(Level.this);
        } catch (Throwable e) {
            throw new RuntimeException(e);
        }

        try {
            this.provider = new AtomicReference<>(providerFactory.create(this, path));
        } catch (Exception e) {
            throw new LevelException("Level provider " + providerFactory.getName() + " failed to open " + path, e);
        }

        this.chunkGenerationManager = new ChunkGenerationManager(this, this.generator);
        LevelProvider levelProvider = requireProvider();
        LevelDBProvider levelDBProvider = levelProvider instanceof LevelDBProvider provider ? provider : null;
        this.dynamicProperties = levelDBProvider != null ? levelDBProvider.getStorage().getDynamicProperties() : null;
        this.portalManager = levelDBProvider != null ? levelDBProvider.getStorage().getPortalManager() : null;
        this.endDragonFight = levelDBProvider != null && levelProvider.isTheEnd() ? new EndDragonFight(this, levelDBProvider.getStorage()) : null;

        //to be changed later as the Dim0 will be deleted to be put in a config.json file of the world
        log.info(this.server.getLanguage().tr("nukkit.level.preparing", TextFormat.GREEN + name + TextFormat.RESET));
        levelProvider.updateLevelName(name);
        if (this.generator instanceof BiomedGenerator biomedGenerator) {
            this.biomePicker = biomedGenerator.createBiomePicker(this);
        }
        this.generatorObjectHolder = this.generator.createObjectHolder(this);
        if (generatorConfig.enableAntiXray()) {
            this.setAntiXrayEnabled(true);
            antiXraySystem.reinitAntiXray(false);

            antiXraySystem.setFakeOreDenominator(switch (generatorConfig.antiXrayMode()) {
                case HIGH -> 4;
                case MEDIUM -> 8;
                default -> 16;
            });
            antiXraySystem.setPreDeObfuscate(generatorConfig.preDeobfuscate());
        }

        this.name = name;
        this.folderPath = path;
        this.time = levelProvider.getTime();

        this.rainLevel = MathHelper.clamp(levelProvider.getRainLevel(), 0.0f, 1.0f);
        this.raining = this.rainLevel > 0.0f || levelProvider.isRaining();
        if (this.raining && this.rainLevel == 0.0f) {
            this.rainLevel = 1.0f;
        }
        this.rainTime = this.requireProvider().getRainTime();
        if (this.rainTime <= 0) {
            setRainTime(ThreadLocalRandom.current().nextInt(168000) + 12000);
        }

        this.lightningLevel = MathHelper.clamp(levelProvider.getLightningLevel(), 0.0f, 1.0f);
        this.thundering = this.lightningLevel > 0.0f || levelProvider.isThundering();
        if (this.thundering && this.lightningLevel == 0.0f) {
            this.lightningLevel = 1.0f;
        }
        this.thunderTime = levelProvider.getThunderTime();
        if (this.thunderTime <= 0) {
            setThunderTime(ThreadLocalRandom.current().nextInt(168000) + 12000);
        }
        this.noSleepNights = levelProvider.getNoSleepNight();
        this.levelCurrentTick = levelProvider.getCurrentTick();
        this.chunkTickRadius = Math.min(this.server.getViewDistance(), Math.max(1, this.server.getSettings().chunkSettings().tickRadius()));
        this.chunksPerTicks = this.server.getSettings().chunkSettings().chunksPerTicks();
        this.clearChunksOnTick = this.server.getSettings().chunkSettings().clearTickList();
        this.chunkTickList.clear();
        this.temporalVector = new Vector3(0, 0, 0);
        // Share the server's async pool: a dedicated pool per level would cost WORKERS threads for
        // every world, none of which is busy enough to justify its own.
        this.scheduler = new ServerScheduler(this.server.getScheduler().getAsyncTaskThreadPool());
        this.tickRate = 1;

        this.skyLightSubtracted = this.calculateSkylightSubtracted(1);
        final String levelName = getName();
        baseTickGameLoop = GameLoop.builder()
                .onTick(loop -> {
                    try {
                        if (!this.players.isEmpty() || this.hasTickingAreas()) {
                            this.doTick(loop);
                            for (Player player : this.players.values()) {
                                player.flushOutbound();
                            }
                        } else {
                            this.scheduler.mainThreadHeartbeat(loop.getTick());
                        }
                    } catch (Throwable t) {
                        log.error("Error in base-tick for level {}", this.getName(), t);
                    }
                })
                .onStop(() -> log.debug("{} BaseTick is closed!", levelName))
                .loopCountPerSec(server.getBaseTps())
                .build();
        subTickGameLoop = GameLoop.builder()
                .onTick(this::subTick)
                .onStop(() -> log.debug("{} SubTick is closed!", levelName))
                .loopCountPerSec(20)
                .build();
    }

    public static boolean canRandomTick(String blockId) {
        return randomTickBlocks.contains(blockId);
    }

    public static void setCanRandomTick(String blockId, boolean newValue) {
        if (newValue) {
            randomTickBlocks.add(blockId);
        } else {
            randomTickBlocks.remove(blockId);
        }
    }

    public static long chunkHash(int x, int z) {
        return (((long) x) << 32) | (z & 0xffffffffL);
    }

    public static long blockHash(int x, int y, int z, Level level) {
        if (!level.isYInRange(y)) {
            throw new IllegalArgumentException("Y coordinate y is out of range!");
        }
        return (((long) x & (long) 0b111111111111111111111111111) << 37) | ((long) (level.ensureY(y) + 64) << 28) | ((long) z & (long) 0xFFFFFFF);
    }

    public static BlockVector3 unhashBlock(long hash) {
        int z = (int) (hash & 0xFFFFFFF);
        int y = (int) ((hash >>> 28) & 0x1FF) - 64;
        int x = (int) ((hash >>> 37) & 0x7FFFFFF);

        return new BlockVector3(x, y, z);
    }

    /**
     * Packs the coordinates within a chunk for layer zero. Coordinates are truncated toward zero.
     *
     * @param x world X coordinate
     * @param y world Y coordinate, clamped to the level's height bounds
     * @param z world Z coordinate
     * @param level level supplying the height bounds
     * @return the packed coordinates with the signed Y coordinate in the low 16 bits
     */
    public static int localBlockHash(double x, double y, double z, @NotNull Level level) {
        byte hi = (byte) (((int) x & 15) + (((int) z & 15) << 4));
        int lo = level.ensureY((int) y);
        return (hi & 0xFF) << 16 | (lo & 0xFFFF);
    }

    /**
     * Packs the coordinates within a chunk along with the block layer.
     *
     * @param x world X coordinate
     * @param y world Y coordinate, clamped to the level's height bounds
     * @param z world Z coordinate
     * @param layer block layer, of which the low seven bits are stored
     * @param level level supplying the height bounds
     * @return the packed coordinates and layer with the signed Y coordinate in the low 16 bits
     */
    public static int localBlockHash(int x, int y, int z, int layer, @NotNull Level level) {
        byte hi = (byte) ((x & 15) + ((z & 15) << 4));
        int lo = level.ensureY(y);
        return ((layer & 127) << 24) | (hi & 0xFF) << 16 | (lo & 0xFFFF);
    }

    /**
     * Decodes the world coordinates from a chunk hash and a local block hash.
     *
     * @param chunkHash chunk coordinates packed by {@link #chunkHash(int, int)}
     * @param blockHash local coordinates packed by {@link #localBlockHash(int, int, int, int, Level)}
     * @param level level supplying the height bounds
     * @return the world position with Y clamped to the level's height bounds
     */
    public static @NotNull Vector3 getBlockXYZ(long chunkHash, int blockHash, @NotNull Level level) {
        int hi = (byte) (blockHash >>> 16);
        int y = level.ensureY((short) blockHash);
        int x = (hi & 0xF) + (getHashX(chunkHash) << 4);
        int z = ((hi >> 4) & 0xF) + (getHashZ(chunkHash) << 4);
        return new Vector3(x, y, z);
    }

    public static int chunkBlockHash(int x, int y, int z) {
        return (x << 13) | (z << 9) | (y + 64); // to support 384-height worlds, y needs an extra bit for storage
    }

    /**
     * Get chunkX from chunk hash
     *
     * @param hash the hash
     * @return the hash x
     */
    public static int getHashX(long hash) {
        return (int) (hash >> 32);
    }

    /**
     * Get chunkZ from chunk hash
     *
     * @param hash the hash
     * @return the hash x
     */
    public static int getHashZ(long hash) {
        return (int) hash;
    }

    public static Vector3 getBlockXYZ(BlockVector3 hash) {
        return new Vector3(hash.x, hash.y, hash.z);
    }

    public static int generateChunkLoaderId(ChunkLoader loader) {
        if (loader.getLoaderId() == 0) {
            return chunkLoaderCounter++;
        } else {
            throw new IllegalStateException("ChunkLoader has a loader id already assigned: " + loader.getLoaderId());
        }
    }

    /**
     * Returns the level-scoped dynamic properties.
     *
     * @return level dynamic properties
     */
    public DynamicProperties getDynamicProperties() {
        if (dynamicProperties == null) {
            throw new IllegalStateException("Dynamic Properties are not supported by this level provider");
        }
        return dynamicProperties;
    }

    /**
     * Removes a dynamic property.
     *
     * @param key property key
     * @return this level
     */
    public Level removeDynamicProperty(String key) {
        getDynamicProperties().remove(Server.getDefaultDynamicPropertiesGroupUUID(), key);
        return this;
    }

    /**
     * Removes all dynamic properties from this level.
     *
     * @return this level
     */
    public Level clearDynamicProperties() {
        getDynamicProperties().clear(Server.getDefaultDynamicPropertiesGroupUUID());
        return this;
    }

    /**
     * Sets a numeric dynamic property.
     *
     * @param key property key
     * @param value property value
     * @return this level
     */
    public Level setDynamicProperty(String key, Double value) {
        getDynamicProperties().set(Server.getDefaultDynamicPropertiesGroupUUID(), key, value);
        return this;
    }

    /**
     * Sets an integer dynamic property.
     *
     * @param key property key
     * @param value property value
     * @return this level
     */
    public Level setDynamicProperty(String key, Integer value) {
        return setDynamicProperty(key, value == null ? null : value.doubleValue());
    }

    /**
     * Sets a float dynamic property.
     *
     * @param key property key
     * @param value property value
     * @return this level
     */
    public Level setDynamicProperty(String key, Float value) {
        return setDynamicProperty(key, value == null ? null : value.doubleValue());
    }

    /**
     * Sets a boolean dynamic property.
     *
     * @param key property key
     * @param value property value
     * @return this level
     */
    public Level setDynamicProperty(String key, Boolean value) {
        getDynamicProperties().set(Server.getDefaultDynamicPropertiesGroupUUID(), key, value);
        return this;
    }

    /**
     * Sets a string dynamic property.
     *
     * @param key property key
     * @param value property value
     * @return this level
     */
    public Level setDynamicProperty(String key, String value) {
        getDynamicProperties().set(Server.getDefaultDynamicPropertiesGroupUUID(), key, value);
        return this;
    }

    /**
     * Sets a vector dynamic property.
     *
     * @param key property key
     * @param value property value
     * @return this level
     */
    public Level setVec3DynamicProperty(String key, Vector3 value) {
        getDynamicProperties().setVec3(Server.getDefaultDynamicPropertiesGroupUUID(), key, value);
        return this;
    }

    /**
     * Returns a numeric dynamic property.
     *
     * @param key property key
     * @return property value, or {@code null} when absent
     */
    public Double getDoubleDynamicProperty(String key) {
        return getDynamicProperties().getDouble(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    /**
     * Returns an integer dynamic property.
     *
     * @param key property key
     * @return property value, or {@code null} when absent
     */
    public Integer getIntDynamicProperty(String key) {
        return getDynamicProperties().getInt(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    /**
     * Returns a float dynamic property.
     *
     * @param key property key
     * @return property value, or {@code null} when absent
     */
    public Float getFloatDynamicProperty(String key) {
        return getDynamicProperties().getFloat(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    /**
     * Returns a boolean dynamic property.
     *
     * @param key property key
     * @return property value, or {@code null} when absent
     */
    public Boolean getBoolDynamicProperty(String key) {
        return getDynamicProperties().getBoolean(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    /**
     * Returns a string dynamic property.
     *
     * @param key property key
     * @return property value, or {@code null} when absent
     */
    public String getStringDynamicProperty(String key) {
        return getDynamicProperties().getString(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    /**
     * Returns a vector dynamic property.
     *
     * @param key property key
     * @return property value, or {@code null} when absent
     */
    public Vector3 getVec3DynamicProperty(String key) {
        return getDynamicProperties().getVec3(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    public int getTickRate() {
        return tickRate;
    }

    public void setTickRate(int tickRate) {
        this.tickRate = tickRate;
    }

    public int getTickRateTime() {
        return tickRateTime;
    }

    public int recalcTickOptDelay() {
        if (tickRateTimeNanos > server.getNanosPerTick() * 4 / 5) {
            return Math.min(tickRateOptDelay << 1, 8);
        } else if (tickRateOptDelay == 1) {
            return 1;
        } else {
            return tickRateOptDelay >> 1;
        }
    }

    public boolean isHighLightChunk(int chunkX, int chunkZ) {
        return highLightChunks.contains(Level.chunkHash(chunkX, chunkZ));
    }

    public void initLevel() {
        if (this.endDragonFight != null) {
            this.endDragonFight.initialize();
        }
        this.gameRules = this.requireProvider().getGamerules();
        Position spawn = this.getSpawnLocation();
        IChunk spawnChunk = getChunk(spawn.getChunkX(), spawn.getChunkZ(), true);
        if (!(spawnChunk instanceof Chunk concreteChunk) || !concreteChunk.isGenerationComplete()) {
            this.generateChunk(spawn.getChunkX(), spawn.getChunkZ());
        }
        subTickGameLoop.setRunning(true);
        this.subTickTask = getServer().getLevelTickExecutor().scheduleAtFixedRate(() -> {
            try {
                if (this.players.isEmpty() && !this.hasTickingAreas() && this.chunkSendQueue.isEmpty()) return;
                subTickGameLoop.tick();
            } catch (Throwable t) {
                log.error("Error in sub-tick for level {}", this.getName(), t);
            }
        }, 0, 50, TimeUnit.MILLISECONDS);
        if (getServer().isLevelThreadMode()) {
            // Dedicated thread instead of a scheduled executor: executor timers have
            // millisecond granularity and cannot pace tick periods below 1 ms
            baseTickGameLoop.startThread("Level Thread - " + this.getName());
        }
        log.info(this.server.getLanguage().tr("nukkit.level.init", TextFormat.GREEN + this.getName() + TextFormat.RESET));
    }

    public Generator getGenerator() {
        return generator;
    }

    /**
     * Returns the End dragon fight manager for this level.
     *
     * @return End dragon fight manager, or {@code null} when unavailable
     */
    @Nullable
    public EndDragonFight getEndDragonFight() {
        return endDragonFight;
    }

    /**
     * Returns the portal manager for this level.
     *
     * @return portal manager, or {@code null} when unavailable
     */
    @Nullable
    public PortalManager getPortalManager() {
        return portalManager;
    }

    public BlockMetadataStore getBlockMetadata() {
        return this.blockMetadata;
    }

    public Server getServer() {
        return server;
    }

    /**
     * Returns the initial chunk lighting manager.
     *
     * @return initial lighting manager
     */
    @ApiStatus.Internal
    public InitialLightingManager getInitialLightingManager() {
        return initialLightingManager;
    }

    /**
     * Returns the runtime lighting manager.
     *
     * @return runtime lighting manager
     */
    @ApiStatus.Internal
    public RuntimeLightingManager getRuntimeLightingManager() {
        return runtimeLightingManager;
    }

    /**
     * Flushes pending runtime lighting work.
     */
    public void flushRunTimeLighting() {
        runtimeLightingManager.flush();
    }

    public final LevelProvider getProvider() {
        return provider.get();
    }

    /**
     * Returns the level provider if it exists. Tries to close and unregister the level and then throw an exception if it doesn't.
     *
     * @throws LevelException If the level is already closed
     */
    @NotNull
    public final LevelProvider requireProvider() {
        LevelProvider levelProvider = getProvider();
        if (levelProvider == null) {
            LevelException levelException = new LevelException("The level \"" + getFolderPath() + "\" is already closed (have no providers)");
            try {
                close();
            } catch (Exception e) {
                levelException.addSuppressed(e);
            }
            throw levelException;
        }
        return levelProvider;
    }

    public final int getId() {
        return this.levelId;
    }

    public void close() {
        this.closing.set(true);

        if (isThreadRunning()) {
            this.baseTickGameLoop.stop();
            // Wake the loop thread from its inter-tick wait so it can exit promptly
            this.baseTickGameLoop.interruptThread();
            this.subTickGameLoop.stop();
            if (this.subTickTask != null) {
                this.subTickTask.cancel(false);
            }
            // Ensure any concurrent tick has finished before removing level resources
            synchronized (this.baseTickGameLoop.getTickLock()) {
                synchronized (this.subTickGameLoop.getTickLock()) {
                    if (this.provider.get() != null) {
                        remove();
                    }
                }
            }
        } else {
            remove();
        }
    }

    private void remove() {
        this.subTickGameLoop.stop();
        this.scheduler.cancelAllTasks();
        this.scheduler.mainThreadHeartbeat(this.getTick() + 10000);
        this.server.getLevels().remove(this.levelId);
        LevelProvider levelProvider = this.provider.get();
        if (levelProvider != null && this.getAutoSave()) {
            this.save(true);
        }
        this.scheduler.close();
        if (levelProvider != null) {
            if (this.scheduler.hasPendingAsyncTasks()) {
                // Work that outlived the drain timeout may still read the provider, so it stays open
                log.error("Level {} keeps its provider open, asynchronous work is still running", getName());
                return;
            }
            levelProvider.close();
        }
        this.provider.set(null);
        this.blockMetadata = null;
    }

    public void addSound(Vector3 pos, Sound sound) {
        this.addSound(pos, sound.getSound(), 1, 1, (Player[]) null);
    }

    public void addSound(Vector3 pos, Sound sound, float volume, float pitch) {
        this.addSound(pos, sound.getSound(), volume, pitch, (Player[]) null);
    }

    public void addSound(Vector3 pos, Sound sound, float volume, float pitch, Collection<Player> players) {
        this.addSound(pos, sound.getSound(), volume, pitch, players != null ? players.toArray(Player.EMPTY_ARRAY) : null);
    }

    public void addSound(Vector3 pos, Sound sound, float volume, float pitch, Player... players) {
        this.addSound(pos, sound.getSound(), volume, pitch, players);
    }

    public void addSound(Vector3 pos, String soundName) {
        this.addSound(pos, soundName, 1, 1, (Player[]) null);
    }

    public void addSound(Vector3 pos, String soundName, float volume, float pitch) {
        this.addSound(pos, soundName, volume, pitch, (Player[]) null);
    }

    public void addSound(Vector3 pos, String soundName, float volume, float pitch, Collection<Player> players) {
        this.addSound(pos, soundName, volume, pitch, players != null ? players.toArray(Player.EMPTY_ARRAY) : null);
    }

    public void addSound(Vector3 pos, String soundName, float volume, float pitch, Player... players) {
        Preconditions.checkArgument(volume >= 0 && volume <= 1, "Sound volume must be between 0 and 1");
        Preconditions.checkArgument(pitch >= 0, "Sound pitch must be higher or equal to 0");

        final PlaySoundPacket packet = new PlaySoundPacket();
        packet.setName(soundName);
        packet.setPosition(pos.toNetwork());
        packet.setVolume(volume);
        packet.setPitch(pitch);

        if (players == null || players.length == 0) {
            addChunkPacket(pos.getFloorX() >> 4, pos.getFloorZ() >> 4, packet);
        } else {
            Server.broadcastPacket(players, packet);
        }
    }

    public void stopSound(Vector3 pos, String soundName) {
        this.stopSound(pos, soundName, (Player[]) null);
    }

    public void stopSound(Vector3 pos, String soundName, Collection<Player> players) {
        this.stopSound(pos, soundName, players != null ? players.toArray(Player.EMPTY_ARRAY) : null);
    }

    public void stopSound(Vector3 pos, String soundName, Player... players) {
        final StopSoundPacket packet = new StopSoundPacket();
        packet.setSoundName(soundName);
        if (soundName == null || soundName.isEmpty()) {
            packet.setStopAllSounds(true);
        }

        if (players == null || players.length == 0) {
            addChunkPacket(pos.getFloorX() >> 4, pos.getFloorZ() >> 4, packet);
        } else {
            Server.broadcastPacket(players, packet);
        }
    }

    public void playMusic(String trackName) {
        this.playMusic(trackName, 1, 0, MusicRepeatMode.PLAY_ONCE, (Player[]) null);
    }

    public void playMusic(String trackName, float volume, float fadeSeconds, MusicRepeatMode repeatMode) {
        this.playMusic(trackName, volume, fadeSeconds, repeatMode, (Player[]) null);
    }

    /**
     * Immediately starts a music track, replacing the currently playing one.
     *
     * @param trackName  the name of the music track, for example {@code record.pigstep}
     * @param volume     the volume of the track, between 0 and 1
     * @param fadeSeconds the duration of the fade between the previous track and this one, between 0 and 10
     * @param repeatMode how the track should be repeated
     * @param players    the players who should hear the music, all players of this level when null or empty
     */
    public void playMusic(String trackName, float volume, float fadeSeconds, MusicRepeatMode repeatMode, Player... players) {
        this.sendMusicEvent(LevelEvent.PLAY_CUSTOM_MUSIC, musicTag(trackName, volume, fadeSeconds, repeatMode), players);
    }

    public void queueMusic(String trackName) {
        this.queueMusic(trackName, 1, 0, MusicRepeatMode.PLAY_ONCE, (Player[]) null);
    }

    public void queueMusic(String trackName, float volume, float fadeSeconds, MusicRepeatMode repeatMode) {
        this.queueMusic(trackName, volume, fadeSeconds, repeatMode, (Player[]) null);
    }

    /**
     * Queues a music track, it starts once the currently playing track has finished.
     *
     * @see #playMusic(String, float, float, MusicRepeatMode, Player...)
     */
    public void queueMusic(String trackName, float volume, float fadeSeconds, MusicRepeatMode repeatMode, Player... players) {
        this.sendMusicEvent(LevelEvent.QUEUE_CUSTOM_MUSIC, musicTag(trackName, volume, fadeSeconds, repeatMode), players);
    }

    public void stopMusic() {
        this.stopMusic(0, (Player[]) null);
    }

    public void stopMusic(float fadeSeconds) {
        this.stopMusic(fadeSeconds, (Player[]) null);
    }

    /**
     * Stops the currently playing music track and clears the queue.
     *
     * @param fadeSeconds the duration of the fade out, between 0 and 10
     * @param players     the players the music should be stopped for, all players of this level when null or empty
     */
    public void stopMusic(float fadeSeconds, Player... players) {
        Preconditions.checkArgument(fadeSeconds >= 0 && fadeSeconds <= 10, "Music fade seconds must be between 0 and 10");

        this.sendMusicEvent(LevelEvent.STOP_CUSTOM_MUSIC, new CompoundTag().putFloat("fadeSeconds", fadeSeconds), players);
    }

    public void setMusicVolume(float volume) {
        this.setMusicVolume(volume, (Player[]) null);
    }

    /**
     * Changes the volume of the currently playing music track.
     *
     * @param volume  the volume of the track, between 0 and 1
     * @param players the players the volume should be changed for, all players of this level when null or empty
     */
    public void setMusicVolume(float volume, Player... players) {
        Preconditions.checkArgument(volume >= 0 && volume <= 1, "Music volume must be between 0 and 1");

        this.sendMusicEvent(LevelEvent.SET_MUSIC_VOLUME, new CompoundTag().putFloat("volume", volume), players);
    }

    private static CompoundTag musicTag(String trackName, float volume, float fadeSeconds, MusicRepeatMode repeatMode) {
        Preconditions.checkNotNull(trackName, "trackName");
        Preconditions.checkArgument(volume >= 0 && volume <= 1, "Music volume must be between 0 and 1");
        Preconditions.checkArgument(fadeSeconds >= 0 && fadeSeconds <= 10, "Music fade seconds must be between 0 and 10");

        return new CompoundTag()
                .putString("trackName", trackName)
                .putFloat("volume", volume)
                .putFloat("fadeSeconds", fadeSeconds)
                .putBoolean("repeatMode", repeatMode.isLooping());
    }

    private void sendMusicEvent(LevelEventType type, CompoundTag data, Player... players) {
        final LevelEventGenericPacket packet = new LevelEventGenericPacket();
        packet.setType(type);
        packet.setTag(data.toNetwork());

        if (players == null || players.length == 0) {
            Server.broadcastPacket(this.players.values(), packet);
        } else {
            Server.broadcastPacket(players, packet);
        }
    }

    public void addLevelEvent(LevelEventType type, int data) {
        addLevelEvent(type, data, null);
    }

    public void addLevelEvent(LevelEventType type, int data, Vector3 pos) {
        if (pos == null) {
            addLevelEvent(type, data, 0, 0, 0);
        } else {
            addLevelEvent(type, data, (float) pos.x, (float) pos.y, (float) pos.z);
        }
    }

    public void addLevelEvent(LevelEventType type, int data, float x, float y, float z) {
        final LevelEventPacket packet = new LevelEventPacket();
        packet.setType(type);
        packet.setPosition(org.cloudburstmc.math.vector.Vector3f.from(x, y, z));
        packet.setData(data);

        this.addChunkPacket(NukkitMath.floorFloat(x) >> 4, NukkitMath.floorFloat(z) >> 4, packet);
    }

    public void addLevelEvent(Vector3 pos, LevelEventType type) {
        this.addLevelEvent(pos, type, 0);
    }

    public void addLevelEvent(Vector3 pos, LevelEventType type, int data) {
        final LevelEventPacket packet = new LevelEventPacket();
        packet.setType(type);
        packet.setPosition(pos.toNetwork());
        packet.setData(data);

        addChunkPacket(pos.getFloorX() >> 4, pos.getFloorZ() >> 4, packet);
    }

    public void addLevelEvent(Vector3 pos, LevelEventType type, CompoundTag data) {
        final LevelEventGenericPacket packet = new LevelEventGenericPacket();
        packet.setType(type);
        packet.setTag(data.toNetwork());

        this.addChunkPacket(pos.getChunkX(), pos.getChunkZ(), packet);
    }

    public void addLevelSoundEvent(Vector3 pos, SoundEvent type, int data, int entityType) {
        addLevelSoundEvent(pos, type, data, entityType, false, false);
    }

    public void addLevelSoundEvent(Vector3 pos, SoundEvent type, int data, int entityType, boolean isBaby, boolean isGlobal) {
        String identifier = Registries.ENTITY.getEntityIdentifier(entityType);
        if (identifier == null) identifier = ":";
        addLevelSoundEvent(pos, type, data, identifier, isBaby, isGlobal);
    }

    public void addLevelSoundEvent(Vector3 pos, SoundEvent type) {
        this.addLevelSoundEvent(pos, type, -1);
    }

    /**
     * Broadcasts sound to players
     *
     * @param pos  position where sound should be played
     * @param type ID of the sound from {@link LevelSoundEventPacket}
     * @param data generic data that can affect sound
     */
    public void addLevelSoundEvent(Vector3 pos, SoundEvent type, int data) {
        this.addLevelSoundEvent(pos, type, data, ":", false, false);
    }

    /**
     * Broadcasts a LevelSound to players,use LevelSoundEventPacket
     *
     * @param pos        the pos
     * @param type       the sound type id,get from{@link LevelSoundEventPacket}
     * @param data       the extra data,default -1
     * @param identifier the identifier,default ":"
     * @param isBaby     the is baby,default false
     * @param isGlobal   the is global,default false
     */
    public void addLevelSoundEvent(Vector3 pos, SoundEvent type, int data, String identifier, boolean isBaby, boolean isGlobal) {
        final LevelSoundEventPacket packet = new LevelSoundEventPacket();
        packet.setSoundEvent(type);
        packet.setPosition(pos.toNetwork());
        packet.setData(data);
        packet.setActorIdentifier(identifier);
        packet.setActorUniqueId(pos instanceof Entity entity ? entity.uniqueIdLong() : -1L);
        packet.setBaby(isBaby);
        packet.setGlobal(isGlobal);

        this.addChunkPacket(pos.getFloorX() >> 4, pos.getFloorZ() >> 4, packet);
    }

    public void addParticle(Particle particle) {
        this.addParticle(particle, (Player[]) null);
    }

    public void addParticle(Particle particle, Player player) {
        this.addParticle(particle, new Player[]{player});
    }

    public void addParticle(Particle particle, Collection<Player> players) {
        this.addParticle(particle, players.toArray(Player.EMPTY_ARRAY));
    }

    public void addParticle(Particle particle, Player[] players) {
        BedrockPacket[] packets = particle.encode();

        if (players == null) {
            if (packets != null) {
                for (BedrockPacket packet : packets) {
                    this.addChunkPacket((int) particle.x >> 4, (int) particle.z >> 4, packet);
                }
            }
        } else {
            if (packets != null) {
                for (var p : packets) {
                    Server.broadcastPacket(players, p);
                }
            }
        }
    }

    public void addParticleEffect(Vector3 pos, ParticleEffect effect) {
        this.addParticleEffect(pos, effect, -1L);
    }

    public void addParticleEffect(Vector3 pos, ParticleEffect effect, long uniqueEntityId) {
        this.addParticleEffect(pos, effect, uniqueEntityId, (MolangVariableMap) null);
    }

    public void addParticleEffect(Vector3 pos, ParticleEffect effect, long uniqueEntityId, MolangVariableMap molangVariables) {
        this.addParticleEffect(pos, effect, uniqueEntityId, molangVariables, (Player[]) null);
    }

    public void addParticleEffect(Vector3 pos, ParticleEffect effect, long uniqueEntityId, MolangVariableMap molangVariables, Collection<Player> players) {
        this.addParticleEffect(pos.asVector3f(), effect.getIdentifier(), uniqueEntityId, molangVariables, players != null ? players.toArray(Player.EMPTY_ARRAY) : null);
    }

    public void addParticleEffect(Vector3 pos, ParticleEffect effect, long uniqueEntityId, MolangVariableMap molangVariables, Player... players) {
        this.addParticleEffect(pos.asVector3f(), effect.getIdentifier(), uniqueEntityId, molangVariables, players);
    }

    public void addParticleEffect(Vector3 pos, String effectName) {
        this.addParticleEffect(pos, effectName, -1L);
    }

    public void addParticleEffect(Vector3 pos, String effectName, long uniqueEntityId) {
        this.addParticleEffect(pos, effectName, uniqueEntityId, (MolangVariableMap) null);
    }

    public void addParticleEffect(Vector3 pos, String effectName, long uniqueEntityId, MolangVariableMap molangVariables) {
        this.addParticleEffect(pos, effectName, uniqueEntityId, molangVariables, (Player[]) null);
    }

    public void addParticleEffect(Vector3 pos, String effectName, long uniqueEntityId, MolangVariableMap molangVariables, Collection<Player> players) {
        this.addParticleEffect(pos.asVector3f(), effectName, uniqueEntityId, molangVariables, players != null ? players.toArray(Player.EMPTY_ARRAY) : null);
    }

    public void addParticleEffect(Vector3 pos, String effectName, long uniqueEntityId, MolangVariableMap molangVariables, Player... players) {
        this.addParticleEffect(pos.asVector3f(), effectName, uniqueEntityId, molangVariables, players);
    }

    public void addParticleEffect(Vector3f pos, String identifier, long uniqueEntityId, MolangVariableMap molangVariables, Player... players) {
        final SpawnParticleEffectPacket packet = new SpawnParticleEffectPacket();
        packet.setActorId(uniqueEntityId);
        packet.setDimensionId(DimensionType.from(this.getDimension()));
        packet.setPosition(pos.toNetwork());
        packet.setEffectName(identifier);
        packet.setMolangVariables(
                molangVariables == null ? Optional.empty() : Optional.of(molangVariables.isEmpty() ? "[]" : molangVariables.toJson())
        );

        if (players == null || players.length == 0) {
            addChunkPacket(pos.getFloorX() >> 4, pos.getFloorZ() >> 4, packet);
        } else {
            Server.broadcastPacket(players, packet);
        }
    }

    public boolean getAutoSave() {
        return this.autoSave;
    }

    public void setAutoSave(boolean autoSave) {
        this.autoSave = autoSave;
    }

    public boolean unload() {
        return this.unload(false);
    }

    public boolean unload(boolean force) {
        LevelUnloadEvent ev = new LevelUnloadEvent(this);

        if (this == this.server.getDefaultLevel() && !force) {
            ev.setCancelled();
        }

        this.server.getPluginManager().callEvent(ev);

        if (!force && ev.isCancelled()) {
            return false;
        }

        log.info(this.server.getLanguage().tr("nukkit.level.unloading",
                TextFormat.GREEN + this.getName() + TextFormat.WHITE));
        Level defaultLevel = this.server.getDefaultLevel();

        for (Player player : this.getPlayers().values().toArray(Player.EMPTY_ARRAY)) {
            if (this == defaultLevel || defaultLevel == null) {
                player.close(player.getLeaveMessage(), "Forced default level unload");
            } else {
                player.teleport(this.server.getDefaultLevel().getSafeSpawn());
            }
        }

        if (this == defaultLevel) {
            this.server.setDefaultLevel(null);
        }

        this.close();
        return true;
    }

    public Map<Integer, Player> getChunkPlayers(int chunkX, int chunkZ) {
        long index = Level.chunkHash(chunkX, chunkZ);
        Map<Integer, ChunkLoader> loaders = this.chunkLoaders.get(index);
        if (loaders == null || loaders.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Integer, Player> result = null;
        for (Map.Entry<Integer, ChunkLoader> e : loaders.entrySet()) {
            if (e.getValue() instanceof Player p && p.getPlayerChunkManager().isSentChunk(index)) {
                if (result == null) {
                    result = new HashMap<>(loaders.size());
                }
                result.put(e.getKey(), p);
            }
        }
        return result == null ? Collections.emptyMap() : result;
    }

    public Player[] getChunkPlayerArray(int chunkX, int chunkZ) {
        long index = Level.chunkHash(chunkX, chunkZ);
        Map<Integer, ChunkLoader> loaders = this.chunkLoaders.get(index);
        if (loaders == null || loaders.isEmpty()) {
            return Player.EMPTY_ARRAY;
        }
        int count = 0;
        Player[] result = new Player[loaders.size()];
        for (ChunkLoader loader : loaders.values()) {
            if (loader instanceof Player p && p.getPlayerChunkManager().isSentChunk(index)) {
                result[count++] = p;
            }
        }
        if (count == 0) {
            return Player.EMPTY_ARRAY;
        }
        return count == result.length ? result : Arrays.copyOf(result, count);
    }

    public ChunkLoader[] getChunkLoaders(int chunkX, int chunkZ) {
        long index = Level.chunkHash(chunkX, chunkZ);
        if (this.chunkLoaders.containsKey(index)) {
            return this.chunkLoaders.get(index).values().toArray(ChunkLoader.EMPTY_ARRAY);
        } else {
            return ChunkLoader.EMPTY_ARRAY;
        }
    }

    public void addChunkPacket(int chunkX, int chunkZ, BedrockPacket packet) {
        long index = Level.chunkHash(chunkX, chunkZ);
        Deque<BedrockPacket> packets = chunkPackets.computeIfAbsent(index, i -> new ConcurrentLinkedDeque<>());
        packets.add(packet);
    }

    public void registerChunkLoader(ChunkLoader loader, int chunkX, int chunkZ) {
        this.registerChunkLoader(loader, chunkX, chunkZ, true);
    }

    public void registerChunkLoader(ChunkLoader loader, int chunkX, int chunkZ, boolean autoLoad) {
        int hash = loader.getLoaderId();
        long index = Level.chunkHash(chunkX, chunkZ);
        Map<Integer, ChunkLoader> loaders = this.chunkLoaders.get(index);
        if (loaders == null) {
            loaders = new ConcurrentHashMap<>();
            this.chunkLoaders.put(index, loaders);
        }
        if (loaders.containsKey(hash)) {
            return;
        }

        synchronized (this.loaders) {
            loaders.put(hash, loader);
            if (!this.loaders.containsKey(hash)) {
                this.loaderCounter.put(hash, 1);
                this.loaders.put(hash, loader);
            } else {
                this.loaderCounter.put(hash, this.loaderCounter.get(hash) + 1);
            }
        }

        this.cancelUnloadChunkRequest(chunkX, chunkZ);

        if (autoLoad) {
            this.loadChunk(chunkX, chunkZ);
        }
    }

    public boolean unregisterChunkLoader(ChunkLoader loader, int chunkX, int chunkZ, boolean isSafeUnload) {
        int loaderId = loader.getLoaderId();
        long chunkHash = Level.chunkHash(chunkX, chunkZ);

        Map<Integer, ChunkLoader> chunkLoadersIndex = this.chunkLoaders.get(chunkHash);
        if (chunkLoadersIndex != null) {
            ChunkLoader oldLoader = chunkLoadersIndex.remove(loaderId);
            if (oldLoader != null) {
                boolean becameEmpty = chunkLoadersIndex.isEmpty();
                if (becameEmpty) {
                    this.chunkLoaders.remove(chunkHash);
                }

                synchronized (this.loaders) {
                    int count = this.loaderCounter.get(loaderId);
                    if (--count <= 0) {
                        this.loaderCounter.remove(loaderId);
                        this.loaders.remove(loaderId);
                    } else {
                        this.loaderCounter.put(loaderId, count);
                    }
                }
                return becameEmpty ? this.unloadChunkRequest(chunkX, chunkZ, isSafeUnload) : true;
            }
            return false;
        }
        return false;
    }

    public boolean unregisterChunkLoader(ChunkLoader loader, int chunkX, int chunkZ) {
        return unregisterChunkLoader(loader, chunkX, chunkZ, true);
    }

    /**
     * Updates the physical chunk view supporting a ticking area.
     *
     * @param area ticking area
     */
    @ApiStatus.Internal
    public void updateTickingAreaChunkView(TickingArea area) {
        Preconditions.checkArgument(area.getLevelName().equals(this.getName()), "Ticking area belongs to another level");
        Preconditions.checkArgument(
                area.getDimensionId() == this.getDimensionData().getDimensionId(),
                "Ticking area belongs to another dimension");

        if (area.getChunks().isEmpty()) {
            removeTickingAreaChunkView(area.getUuid());
            return;
        }

        List<TickingArea.ChunkPos> bounds = area.minAndMaxChunkPos();
        TickingArea.ChunkPos min = bounds.get(0);
        TickingArea.ChunkPos max = bounds.get(1);
        ChunkBuildOrderPolicy.SupportBounds support =
                ChunkBuildOrderPolicy.createSupportBounds(min.x, min.z, max.x, max.z);

        LongOpenHashSet next = new LongOpenHashSet();
        for (int x = support.minX(); x <= support.maxX(); x++) {
            for (int z = support.minZ(); z <= support.maxZ(); z++) {
                next.add(chunkHash(x, z));
            }
        }

        boolean acquiredChunkView = false;

        synchronized (this.tickingAreaChunkViews) {
            LongOpenHashSet previous = this.tickingAreaChunkViews.get(area.getUuid());

            LongIterator iterator = next.longIterator();
            while (iterator.hasNext()) {
                long hash = iterator.nextLong();
                if (previous == null || !previous.contains(hash)) {
                    retainChunkView(hash);
                    acquiredChunkView = true;
                }
            }

            this.tickingAreaChunkViews.put(area.getUuid(), next);

            if (previous != null) {
                iterator = previous.longIterator();
                while (iterator.hasNext()) {
                    long hash = iterator.nextLong();
                    if (!next.contains(hash)) {
                        releaseChunkView(hash);
                    }
                }
            }
        }

        if (acquiredChunkView) {
            completeChunkViewAcquisition();
        }
    }

    /**
     * Releases the physical chunk view supporting a ticking area.
     *
     * @param areaId ticking-area UUID
     */
    @ApiStatus.Internal
    public void removeTickingAreaChunkView(UUID areaId) {
        synchronized (this.tickingAreaChunkViews) {
            LongOpenHashSet chunks = this.tickingAreaChunkViews.remove(areaId);
            if (chunks == null) return;

            LongIterator iterator = chunks.longIterator();
            while (iterator.hasNext()) {
                releaseChunkView(iterator.nextLong());
            }
        }
    }

    /**
     * Returns whether a coordinate is retained by the active physical chunk view.
     *
     * @param hash chunk hash
     * @return whether the physical view currently retains the chunk
     */
    @ApiStatus.Internal
    public boolean isChunkViewRetained(long hash) {
        synchronized (this.chunkViewReferences) {
            return this.chunkViewReferences.containsKey(hash);
        }
    }

    /**
     * Creates a temporary physical chunk view for prewarming persisted chunks.
     * The caller must close the view when the destination player view takes ownership.
     *
     * @return temporary chunk prewarm view
     */
    @ApiStatus.Internal
    public ChunkPrewarmView beginChunkPrewarm() {
        Preconditions.checkState(!this.isClosing(), "Level is closing");
        return new ChunkPrewarmView(this);
    }

    /**
     * Temporarily retains existing chunks for runtime CFRD and lighting initialization.
     *
     * @author Curse
     */
    @ApiStatus.Internal
    public static final class ChunkPrewarmView implements AutoCloseable {
        private final Level level;
        private final LongOpenHashSet retained = new LongOpenHashSet();
        private boolean closed;

        private ChunkPrewarmView(Level level) {
            this.level = level;
        }

        /**
         * Retains a storage-resolved chunk without requesting new terrain generation.
         *
         * @return true if the persisted chunk was retained
         */
        public synchronized boolean retainLoadedChunk(int x, int z) {
            if (closed || level.isClosing()) return false;

            long hash = Level.chunkHash(x, z);
            Chunk chunk;

            synchronized (level) {
                if (level.isClosing()) return false;

                IChunk loaded = level.getChunkIfLoaded(x, z);
                if (!(loaded instanceof Chunk candidate) || candidate.isDiscarded()
                        || !candidate.isStorageResolved()
                        || candidate.getGenerationState().getNativeId() < ChunkGenerationState.NEEDS_CFRD.getNativeId()) {
                    return false;
                }

                if (!retained.add(hash)) return true;

                synchronized (level.chunkViewReferences) {
                    level.chunkViewReferences.addTo(hash, 1);
                }
                level.cancelUnloadChunkRequest(hash);
                chunk = candidate;
            }

            try {
                if (chunk.isGenerationComplete()) {
                    chunk.setAvailable(true);
                } else {
                    level.chunkGenerationManager.onChunkViewAcquired(chunk);
                    level.completeChunkViewAcquisition();
                }
                return true;
            } catch (RuntimeException | Error e) {
                retained.remove(hash);
                level.releaseChunkView(hash);
                throw e;
            }
        }

        /**
         * Returns whether a retained chunk can be published to the client.
         *
         * @return true if generation, lighting and lifecycle availability are ready
         */
        public synchronized boolean isReady(int x, int z) {
            if (closed || !retained.contains(Level.chunkHash(x, z))) return false;

            IChunk loaded = level.getChunkIfLoaded(x, z);
            return loaded instanceof Chunk chunk
                    && !chunk.isDiscarded()
                    && chunk.isStorageResolved()
                    && chunk.isInitiated()
                    && chunk.isGenerationComplete()
                    && chunk.isLightingReady()
                    && chunk.isAvailable();
        }

        @Override
        public synchronized void close() {
            if (closed) return;
            closed = true;

            LongIterator iterator = retained.longIterator();
            while (iterator.hasNext()) {
                level.releaseChunkView(iterator.nextLong());
            }
            retained.clear();
        }
    }

    void retainChunkView(long hash) {
        boolean firstReference;
        synchronized (this.chunkViewReferences) {
            firstReference = this.chunkViewReferences.addTo(hash, 1) == 0;
        }

        if (firstReference) {
            this.cancelUnloadChunkRequest(hash);
        }

        acquireChunkView(hash);
    }

    /**
     * Re-acquires a chunk the view already retains. A loaded chunk that finished generating and is
     * available has nothing left to restore, so it is skipped: the view keeps it loaded, and its
     * neighbours are re-evaluated whenever one of them advances.
     */
    void reacquireChunkView(long hash) {
        if (this.getPhysicalChunkIfLoaded(getHashX(hash), getHashZ(hash)) instanceof Chunk chunk
                && !chunk.isDiscarded() && chunk.isGenerationComplete() && chunk.isAvailable()) {
            return;
        }
        acquireChunkView(hash);
    }

    private void acquireChunkView(long hash) {
        int chunkX = getHashX(hash);
        int chunkZ = getHashZ(hash);
        IChunk acquired = this.requireProvider().acquireChunk(chunkX, chunkZ);

        if (acquired != null) {
            this.chunkGenerationManager.onChunkViewAcquired(acquired);
        }
    }

    void completeChunkViewAcquisition() {
        this.chunkGenerationManager.onChunkViewAcquisitionComplete();
    }

    /**
     * Retains a chunk while an asynchronous generation operation owns it.
     *
     * @param hash chunk hash
     */
    @ApiStatus.Internal
    public void retainGenerationTask(long hash) {
        synchronized (this.generationTaskReferences) {
            this.generationTaskReferences.addTo(hash, 1);
        }
        this.cancelUnloadChunkRequest(hash);
    }

    /**
     * Releases generation-task ownership of a chunk.
     *
     * @param hash chunk hash
     */
    @ApiStatus.Internal
    public void releaseGenerationTask(long hash) {
        boolean lastReference = false;

        synchronized (this.generationTaskReferences) {
            int references = this.generationTaskReferences.get(hash);
            if (references <= 0) return;

            if (references == 1) {
                this.generationTaskReferences.remove(hash);
                lastReference = true;
            } else {
                this.generationTaskReferences.put(hash, references - 1);
            }
        }

        if (lastReference && !this.isClosing() && !this.isChunkInUse(hash)) {
            this.unloadChunkRequest(getHashX(hash), getHashZ(hash), true);
        }
    }

    void releaseChunkView(long hash) {
        boolean lastReference = false;
        synchronized (this.chunkViewReferences) {
            int references = this.chunkViewReferences.get(hash);
            if (references <= 0) return;

            if (references == 1) {
                this.chunkViewReferences.remove(hash);
                lastReference = true;
            } else {
                this.chunkViewReferences.put(hash, references - 1);
            }
        }

        if (lastReference) {
            this.unloadChunkRequest(getHashX(hash), getHashZ(hash), true);
        }
    }

    public GameplaySettings getGameplaySettings() {
        return gameplaySettings;
    }

    public void checkTime() {
        if (!gameplaySettings.enableDaylightCycle()) {
            return;
        }
        if (!this.stopTime && this.gameRules.getBoolean(GameRule.DO_DAYLIGHT_CYCLE)) {
            long prior = this.time;
            this.time += tickRate;
            if (prior % TIME_FULL > TIME_NIGHT && this.time % TIME_FULL < TIME_DAY) this.noSleepNights++;
        }
    }

    public void sendTime(Player... players) {
        final SyncWorldClockStateData clockState = new SyncWorldClockStateData();
        clockState.setClockId(OVERWORLD_CLOCK_ID);
        clockState.setTime((int) this.time);
        clockState.setPaused(this.isWorldClockPaused());

        final SyncStateData syncState = new SyncStateData();
        syncState.getClockData().add(clockState);

        final SyncWorldClocksPacket packet = new SyncWorldClocksPacket();
        packet.setData(syncState);

        for (Player player : players) {
            player.sendPacketImmediately(packet);
        }
    }

    public void sendTime() {
        this.sendTime(this.players.values().toArray(Player.EMPTY_ARRAY));
    }

    public void sendWorldClock(Player player) {
        final WorldClockData worldClock = new WorldClockData();
        worldClock.setId(OVERWORLD_CLOCK_ID);
        worldClock.setName("minecraft:overworld");
        worldClock.setTime((int) this.time);
        worldClock.setPaused(this.isWorldClockPaused());
        worldClock.getTimeMarkers().addAll(OVERWORLD_TIME_MARKERS);

        final InitializeRegistryData registryData = new InitializeRegistryData();
        registryData.getClockData().add(worldClock);

        final SyncWorldClocksPacket packet = new SyncWorldClocksPacket();
        packet.setData(registryData);

        player.sendPacketImmediately(packet);
    }

    public GameRules getGameRules() {
        return gameRules;
    }

    public void releaseTickCachedBlocks() {
        var iterator = this.tickCachedBlocks.values().iterator();
        while (iterator.hasNext()) {
            var store = iterator.next();
            if (store.isCachedStoreEmpty()) {
                iterator.remove();
            } else {
                store.clearCachedStore();
            }
        }
    }

    private void doTick(GameLoop gameLoop) {
        if (getProvider() == null) return; // level is closing
        try {
            tickAndAdjustTickRate(gameLoop.getTick());
        } catch (Exception e) {
            log.error("Failed to tick levelThread for {}", getName(), e);
        }
    }

    /**
     * Runs one base tick through {@link #doTick(int)}, records its duration in {@link #tickRateTime} and
     * {@link #tickRateTimeNanos}, and, with {@code level-settings.autoTickRate}, adapts {@link #getTickRate()}
     * against {@link Server#getNanosPerTick()}. Called from the main loop in shared mode and from this level's
     * own thread in level thread mode, so both modes measure and throttle the same way.
     * <p>
     * Must only be called by the thread that owns this level's tick; calling it from anywhere else ticks the
     * level concurrently with its owner.
     *
     * @param currentTick the tick counter of the thread driving this level
     */
    @ApiStatus.Internal
    public void tickAndAdjustTickRate(int currentTick) {
        long tickStartNanos = System.nanoTime();
        doTick(currentTick);
        long tickNanos = System.nanoTime() - tickStartNanos;
        int tickMs = (int) (tickNanos / 1_000_000L);
        this.tickRateTime = tickMs;
        this.tickRateTimeNanos = tickNanos;
        if ((currentTick & 511) == 0) {
            this.tickRateOptDelay = recalcTickOptDelay();
        }

        LevelSettings levelSettings = this.server.getSettings().levelSettings();
        if (!levelSettings.autoTickRate()) {
            return;
        }
        int baseTickRate = levelSettings.baseTickRate();
        long nanosPerTick = this.server.getNanosPerTick();
        if (tickNanos < nanosPerTick && this.getTickRate() > baseTickRate) {
            int r;
            this.setTickRate(r = this.getTickRate() - 1);
            if (r > baseTickRate) {
                this.tickRateCounter = this.getTickRate();
            }
            log.debug("Raising level \"{}\" tick rate to {} ticks", this.getName(), this.getTickRate());
        } else if (tickNanos >= nanosPerTick) {
            int autoTickRateLimit = levelSettings.autoTickRateLimit();
            if (this.getTickRate() == baseTickRate) {
                this.setTickRate(Math.max(baseTickRate + 1, (int) Math.min(autoTickRateLimit, tickNanos / nanosPerTick)));
                log.debug("Level \"{}\" took {}ms, setting tick rate to {} ticks", this.getName(), tickMs, this.getTickRate());
            } else if ((tickNanos / this.getTickRate()) >= nanosPerTick && this.getTickRate() < autoTickRateLimit) {
                this.setTickRate(this.getTickRate() + 1);
                log.debug("Level \"{}\" took {}ms, setting tick rate to {} ticks", this.getName(), tickMs, this.getTickRate());
            }
            this.tickRateCounter = this.getTickRate();
        }
    }

    /**
     * Phase names for the per-tick timing breakdown, index-aligned with
     * {@link #tickPhaseNanosAccum}. Shown by /debug mspt.
     */
    public static final String[] TICK_PHASE_NAMES = {
            "heartbeat", "blockLight", "timeWeather", "mobSpawn", "blockUpdates",
            "entities", "blockEntities", "tickChunks", "netSync", "cleanup"
    };
    private final long[] tickPhaseNanosAccum = new long[TICK_PHASE_NAMES.length];
    private final long[] tickPhaseNanosMax = new long[TICK_PHASE_NAMES.length];
    private long tickPhaseSampleCount;
    /**
     * Phase timing is off by default — the 11 nanoTime calls and per-tick array cost real
     * budget at high tick rates. Armed by /debug mspt, disarmed when it reads with reset.
     */
    private volatile boolean tickPhaseProfiling;

    public void setTickPhaseProfiling(boolean enabled) {
        this.tickPhaseProfiling = enabled;
    }

    public boolean isTickPhaseProfiling() {
        return tickPhaseProfiling;
    }

    /**
     * Average nanoseconds spent per tick in each {@link #TICK_PHASE_NAMES} phase since the
     * last reset. Written by the level tick thread without synchronization — values are
     * diagnostics, not exact accounting. Returns zeros while profiling is not armed
     * ({@link #setTickPhaseProfiling}).
     *
     * @param reset clear the accumulators after reading
     */
    public long[] snapshotTickPhaseAvgNanos(boolean reset) {
        long samples = Math.max(1, tickPhaseSampleCount);
        long[] avg = new long[tickPhaseNanosAccum.length];
        for (int i = 0; i < avg.length; i++) {
            avg[i] = tickPhaseNanosAccum[i] / samples;
        }
        if (reset) {
            Arrays.fill(tickPhaseNanosAccum, 0L);
            tickPhaseSampleCount = 0;
        }
        return avg;
    }

    /**
     * Worst single-tick duration per phase since the last reset. Distinguishes a phase
     * that is uniformly expensive from one whose average is driven by rare spikes.
     */
    public long[] snapshotTickPhaseMaxNanos(boolean reset) {
        long[] max = tickPhaseNanosMax.clone();
        if (reset) {
            Arrays.fill(tickPhaseNanosMax, 0L);
        }
        return max;
    }

    public void doTick(int currentTick) {
        if (getProvider() == null) return; // level is closing

        this.tickTime = System.currentTimeMillis();
        this.tpsWindowTicks++;
        long tpsElapsed = this.tickTime - this.tpsWindowStartMillis;
        if (tpsElapsed >= 1000) {
            this.measuredTps = this.tpsWindowStartMillis == 0 ? 0f : this.tpsWindowTicks * 1000f / tpsElapsed;
            this.tpsWindowStartMillis = this.tickTime;
            this.tpsWindowTicks = 0;
        }
        final boolean prof = this.tickPhaseProfiling;
        final long[] phase = prof ? new long[TICK_PHASE_NAMES.length] : null;
        long phaseStart = prof ? System.nanoTime() : 0;
        try {
            this.tickingThread = Thread.currentThread();
            getScheduler().mainThreadHeartbeat(currentTick);
            if (prof) phase[0] = -phaseStart + (phaseStart = System.nanoTime());
            updateBlockLight();
            if (prof) phase[1] = -phaseStart + (phaseStart = System.nanoTime());
            this.checkTime();
            if (this.tickTime >= nextTimeSendMillis) {
                this.sendTime();
                nextTimeSendMillis = this.tickTime + 12_800L;
            }

            // check highlighted chunks (the 3x3 chunks around players)
            if ((currentTick & 127) == 0) { // checking once every 127 ticks is reasonable
                highLightChunks.clear();
                for (var player : this.players.values()) {
                    if (player.isOnline()) {
                        int chunkX = player.getChunkX();
                        int chunkZ = player.getChunkZ();
                        for (int dx = -1; dx <= 1; dx++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                highLightChunks.add(Level.chunkHash(chunkX + dx, chunkZ + dz));
                            }
                        }
                    }
                }
            }
            float previousRainLevel = this.rainLevel;
            checkWeather();

            if (this.getDimension() == DIMENSION_OVERWORLD && gameRules.getBoolean(GameRule.DO_WEATHER_CYCLE) && this.getProvider() instanceof LevelDBProvider levelDBProvider) {
                levelDBProvider.tickBiomeSnowAccumulation(previousRainLevel, this.rainLevel);
            }

            if (gameplaySettings.enableDaylightCycle() || gameplaySettings.enableWeather() || (currentTick & 127) == 0) {
                this.skyLightSubtracted = this.calculateSkylightSubtracted(1);
            }

            this.levelCurrentTick++;
            if (this.endDragonFight != null) {
                this.endDragonFight.tick();
            }
            if (prof) phase[2] = -phaseStart + (phaseStart = System.nanoTime());

            if (gameplaySettings.enableEntitySpawning() && getGameRules().getBoolean(GameRule.DO_MOB_SPAWNING)) {
                if (countDespawnableEntities() < Server.getInstance().getSettings().levelSettings().entitySpawnCap()) {
                    doMobSpawningNearPlayers();
                }
            }
            if (prof) phase[3] = -phaseStart + (phaseStart = System.nanoTime());

            this.deriveLegacyChunkStates();

            while (!this.normalUpdateQueue.isEmpty()) {
                QueuedUpdate queuedUpdate = this.normalUpdateQueue.poll();
                Block block = getBlock(queuedUpdate.block, queuedUpdate.block.layer);
                int chunkX = block.getFloorX() >> 4;
                int chunkZ = block.getFloorZ() >> 4;
                long hash = chunkHash(chunkX, chunkZ);

                // Only tick if the chunk is in use, helps to keep block ticks in sync when reload chunk
                if (isChunkInUse(hash)) {
                    boolean cancelled = false;
                    if (!BlockUpdateEvent.getHandlers().isEmpty()) {
                        BlockUpdateEvent event = new BlockUpdateEvent(block);
                        this.server.getPluginManager().callEvent(event);
                        cancelled = event.isCancelled();
                    }

                    if (!cancelled) {
                        try {
                            block.onUpdate(BLOCK_UPDATE_NORMAL);
                            if (queuedUpdate.neighbor != null) {
                                block.onNeighborChange(queuedUpdate.neighbor.getOpposite());
                            }
                        } catch (Exception | StackOverflowError e) {
                            log.error("Error updating block {} at {}, {}, {} in level {}", block.getId(), block.getFloorX(), block.getFloorY(), block.getFloorZ(), this.getName(), e);
                        }
                    }
                }
            }
            if (prof) phase[4] = -phaseStart + (phaseStart = System.nanoTime());
            if (!this.updateEntities.isEmpty()) {
                // skip unless previous tick's serial loop saw entity implementing EntityAsyncPrepare
                if (this.hasAsyncPrepareEntities) {
                    this.beginSensorSnapshots();
                    try {
                        updateEntities.keySet()
                            .longParallelStream().forEach(id -> {
                                Entity entity = this.updateEntities.get(id);
                                if (entity != null && entity.isAlive() && entity.isInitialized() && entity instanceof EntityAsyncPrepare entityAsyncPrepare) {
                                    try {
                                        entityAsyncPrepare.asyncPrepare(getTick());
                                    } catch (Exception e) {
                                    }
                                }
                            });
                    } finally {
                        this.endSensorSnapshots();
                    }
                }
                boolean seenAsyncPrepare = false;
                var entityIterator = this.updateEntities.fastKeyIterator();
                while (entityIterator.hasNext()) {
                    long id = entityIterator.nextLong();
                    Entity entity = this.updateEntities.get(id);
                    if (entity instanceof EntityIntelligent intelligent) {
                        if (intelligent.getBehaviorGroup() == null) {
                            this.updateEntities.remove(id);
                            continue;
                        }
                    }
                    if (entity == null) {
                        this.updateEntities.remove(id);
                        continue;
                    }
                    if (entity.getLevel() != this) {
                        // The entity switched level (e.g. cross-level teleport racing this tick);
                        // it must only be ticked by its new level's thread, with that level's clock.
                        this.updateEntities.remove(id);
                        continue;
                    }
                    if (entity instanceof EntityAsyncPrepare) {
                        seenAsyncPrepare = true;
                    }
                    boolean keepTicking;
                    try {
                        keepTicking = !entity.closed && entity.onUpdate(currentTick);
                    } catch (Exception | StackOverflowError e) {
                        if (entity instanceof Player player) {
                            player.handleTickFailure(e);
                            keepTicking = true;
                        } else {
                            log.error("Error ticking entity {} (runtime id {}) in level {}", entity.getIdentifier(), id, this.getName(), e);
                            keepTicking = false;
                        }
                    }
                    if (!keepTicking) {
                        this.updateEntities.remove(id);
                    }
                }
                this.hasAsyncPrepareEntities = seenAsyncPrepare;
            }
            if (prof) phase[5] = -phaseStart + (phaseStart = System.nanoTime());
            this.updateBlockEntities.removeIf(blockEntity -> {
                synchronized (blockEntity) {
                    try {
                        if (!blockEntity.closed && blockEntity.getLevel() == this && blockEntity.onUpdate()) {
                            return false;
                        }
                    } catch (Exception | StackOverflowError e) {
                        log.error("Error ticking block entity {} at {}, {}, {} in level {}", blockEntity.getSaveId(), blockEntity.getFloorX(), blockEntity.getFloorY(), blockEntity.getFloorZ(), this.getName(), e);
                    }
                }
                this.updateBlockEntitySet.remove(blockEntity);
                return true;
            });
            this.vibrationManager.tick();
            if (prof) phase[6] = -phaseStart + (phaseStart = System.nanoTime());

            this.tickChunks();
            if (prof) phase[7] = -phaseStart + (phaseStart = System.nanoTime());
            if (!this.changedBlocks.isEmpty()) {
                synchronized (changedBlocks) {
                    if (!this.changedBlocks.isEmpty()) {
                    if (!this.players.isEmpty()) {
                        var iter = changedBlocks.long2ObjectEntrySet().fastIterator();
                        while (iter.hasNext()) {
                            var entry = iter.next();
                            long index = entry.getLongKey();
                            var blocks = entry.getValue().get();
                            int chunkX = Level.getHashX(index);
                            int chunkZ = Level.getHashZ(index);
                            if (blocks == null || blocks.size() > MAX_BLOCK_CACHE) {
                                IChunk chunk = this.getChunk(chunkX, chunkZ);
                                if (chunk == null) continue;
                                chunk.reObfuscateChunk();
                                for (Player p : this.getChunkPlayerArray(chunkX, chunkZ)) {
                                    p.onChunkChanged(chunk);
                                }
                            } else {
                                Player[] playerArray = this.getChunkPlayerArray(chunkX, chunkZ);

                                if (isAntiXrayEnabled()) {
                                    var antiXrayBlocks = new Int2ObjectOpenHashMap<Object>(blocks.size());

                                    for (int blockHash : blocks.keySet()) {
                                        antiXrayBlocks.put(blockHash & 0x00FFFFFF, changeBlocksPresent);
                                    }

                                    antiXraySystem.obfuscateSendBlocks(index, playerArray, antiXrayBlocks);
                                } else {
                                    this.sendChangedBlocks(index, playerArray, blocks);
                                }
                            }
                        }
                    }
                    this.changedBlocks.clear();
                    }
                }
            }
            if (this.sleepTicks > 0 && --this.sleepTicks <= 0) {
                this.checkSleep();
            }

            if (!this.chunkPackets.isEmpty()) {
                for (var entry : this.chunkPackets.entrySet()) {
                    long index = entry.getKey();
                    int chunkX = Level.getHashX(index);
                    int chunkZ = Level.getHashZ(index);
                    Player[] chunkPlayers = this.getChunkPlayerArray(chunkX, chunkZ);
                    if (chunkPlayers.length > 0) {
                        for (var pk : entry.getValue()) {
                            Server.broadcastPacket(chunkPlayers, pk);
                        }
                    }
                }
                this.chunkPackets.clear();
            }

            if (gameRules.isStale()) {
                synchronized (gameRules) {
                    if (gameRules.isStale()) {
                        final GameRulesChangedPacket packet = new GameRulesChangedPacket();
                        packet.getRulesData().getRulesList().addAll(this.gameRules.toNetwork());

                        List<Player> recipients = new ArrayList<>();
                        for (Level level : this.server.getLevels().values()) {
                            if (level.gameRules == this.gameRules) recipients.addAll(level.players.values());
                        }
                        Server.broadcastPacket(recipients.toArray(Player.EMPTY_ARRAY), packet);
                        gameRules.refresh();
                    }
                }
            }
            if (prof) phase[8] = -phaseStart + (phaseStart = System.nanoTime());
        } catch (Exception e) {
            log.error(getServer().getLanguage().tr("nukkit.level.tickError",
                    this.getFolderPath(), Utils.getExceptionMessage(e)), e);
            e.printStackTrace();
        } finally {
            if (prof) phaseStart = System.nanoTime();
            releaseTickCachedBlocks();
            if (prof) {
                phase[9] = System.nanoTime() - phaseStart;
                for (int i = 0; i < phase.length; i++) {
                    this.tickPhaseNanosAccum[i] += phase[i];
                    if (phase[i] > this.tickPhaseNanosMax[i]) {
                        this.tickPhaseNanosMax[i] = phase[i];
                    }
                }
                this.tickPhaseSampleCount++;
            }
            this.tickingThread = null;
        }
    }

    /**
     * Whether {@link #doTick(int)} is running right now on a thread other than the caller's. Only ever true
     * in level thread mode, where each level ticks on its own thread.
     */
    @ApiStatus.Internal
    public boolean isTickedByAnotherThread() {
        Thread thread = this.tickingThread;
        return thread != null && thread != Thread.currentThread();
    }

    private void doMobSpawningNearPlayers() {
        if (this.players.isEmpty() || this.chunkTickRadius < 4) return;
        final int spawnChunkRadius = Math.min(this.chunkTickRadius, 8);
        final LongOpenHashSet visited = new LongOpenHashSet();
        for (Player player : this.players.values()) {
            if (!player.isOnline()) continue;
            final int pcx = player.getChunkX();
            final int pcz = player.getChunkZ();
            for (int dx = -spawnChunkRadius; dx <= spawnChunkRadius; dx++) {
                for (int dz = -spawnChunkRadius; dz <= spawnChunkRadius; dz++) {
                    final int cx = pcx + dx;
                    final int cz = pcz + dz;
                    if (!visited.add(chunkHash(cx, cz))) continue;
                    final IChunk chunk = getChunkIfLoaded(cx, cz);
                    if (chunk != null) chunk.doMobSpawning();
                }
            }
        }
    }

    private int countDespawnableEntities() {
        int count = 0;
        for (Entity entity : this.entities.values()) {
            if (entity.despawnable) count++;
        }
        return count;
    }

    private void checkWeather() {
        if (!gameplaySettings.enableWeather()) {
            if (isRaining() && !setRaining(false)) {
                this.raining = false;
                this.rainLevel = 0.0f;
            }
            if (isThundering() && !setThundering(false)) {
                this.thundering = false;
                this.lightningLevel = 0.0f;
            }
            return;
        }
        if (gameRules.getBoolean(GameRule.DO_WEATHER_CYCLE)) {
            if (isRaining()) {
                final boolean thundering = this.thundering;
                for (Player player : this.players.values()) {
                    if (player.getShownWeather() != WeatherDisplay.NONE) {
                        continue;
                    }
                    final LevelEventPacket levelEventPacketStartRain = new LevelEventPacket();
                    levelEventPacketStartRain.setType(LevelEvent.START_RAINING);
                    levelEventPacketStartRain.setPosition(org.cloudburstmc.math.vector.Vector3f.ZERO);
                    levelEventPacketStartRain.setData(weatherLevelData(this.rainLevel));
                    player.sendPacket(levelEventPacketStartRain);
                    if (thundering) {
                        final LevelEventPacket levelEventPacketStartThunder = new LevelEventPacket();
                        levelEventPacketStartThunder.setType(LevelEvent.START_THUNDERSTORM);
                        levelEventPacketStartThunder.setData(weatherLevelData(this.lightningLevel));
                        levelEventPacketStartThunder.setPosition(org.cloudburstmc.math.vector.Vector3f.ZERO);
                        player.sendPacket(levelEventPacketStartThunder);
                        player.setShownWeather(WeatherDisplay.THUNDER);
                    } else {
                        player.setShownWeather(WeatherDisplay.RAIN);
                    }
                }
            }
            // Tick Weather
            if (this.getDimension() == DIMENSION_OVERWORLD) {
                if (getDayTime() == tickRate) {
                    setRaining(false);
                    setThundering(false);
                }

                this.rainTime--;
                if (this.rainTime <= 0) {
                    if (!this.setRaining(!this.raining)) {//if raining,set false
                        setRaining(!raining);// and if event cancel,revert raining change
                    }
                }

                this.thunderTime--;
                if (this.thunderTime <= 0) {
                    if (!this.setThundering(!this.thundering)) {
                        setThundering(!thundering);
                    }
                }

                if (this.isThundering()) {
                    final Map<Long, IChunk> chunks = getChunks();
                    if (chunks instanceof Long2ObjectOpenHashMap<IChunk> fastChunks) {
                        final ObjectIterator<? extends Long2ObjectMap.Entry<IChunk>> iter = fastChunks.long2ObjectEntrySet().fastIterator();
                        while (iter.hasNext()) {
                            Long2ObjectMap.Entry<IChunk> entry = iter.next();
                            performThunder(entry.getLongKey(), entry.getValue());
                        }
                    } else {
                        for (Map.Entry<Long, IChunk> entry : getChunks().entrySet()) {
                            performThunder(entry.getKey(), entry.getValue());
                        }
                    }
                }
            }
        } else {
            if (isRaining()) {
                setRaining(false);
            }
            if (isThundering()) {
                setThundering(false);
            }
        }
    }

    /**
     * Returns the Nether portal destination for this level.
     *
     * @return configured or dimension-resolved destination level
     */
    public @Nullable Level getNetherPortalDestination() {
        Level destination = this.netherPortalDestination;
        if (destination != null) return destination;
        return getDimensionDestinationLevel(getDimension() == DIMENSION_NETHER ? DIMENSION_OVERWORLD : DIMENSION_NETHER);
    }

    /**
     * Sets an explicit Nether portal destination.
     *
     * @param destination destination level, or {@code null} to use dimension resolution
     */
    public void setNetherPortalDestination(@Nullable Level destination) {
        this.netherPortalDestination = destination;
    }

    /**
     * Returns the End portal destination for this level.
     *
     * @return configured or dimension-resolved destination level
     */
    public @Nullable Level getEndPortalDestination() {
        Level destination = this.endPortalDestination;
        if (destination != null) return destination;
        return getDimensionDestinationLevel(getDimension() == DIMENSION_THE_END ? DIMENSION_OVERWORLD : DIMENSION_THE_END);
    }

    /**
     * Sets an explicit End portal destination.
     *
     * @param destination destination level, or {@code null} to use dimension resolution
     */
    public void setEndPortalDestination(@Nullable Level destination) {
        this.endPortalDestination = destination;
    }

    public Level getDimensionDestinationLevel(int dimension) {
        if (dimensionCount > 1) {
            for (Level level : getServer().getLevels().values()) {
                if (level.getFolderPath().equals(this.getFolderPath())) {
                    if (level.getDimension() == dimension) return level;
                }
            }
        }
        return null;
    }

    /**
     * Spawn lightning when thunder
     */
    private void performThunder(long index, IChunk chunk) {
        if (areNeighboringChunksLoaded(index)) return;
        if (ThreadLocalRandom.current().nextInt(100000) == 0) {
            int bits = this.getRandomTickState() >> 2;

            int chunkX = chunk.getX() * 16;
            int chunkZ = chunk.getZ() * 16;
            Vector3 vector = this.adjustPosToNearbyEntity(new Vector3(chunkX + (bits & 0xf), 0, chunkZ + (bits >> 8 & 0xf)));

            int biome = this.getBiomeId(vector.getFloorX(), 70, vector.getFloorZ());
            if (Registries.BIOME.get(biome).second().getDownfall() <= 0) {
                return;
            }

            var b = this.getBlock(vector.getFloorX(), vector.getFloorY(), vector.getFloorZ());
            if (b.getProperties() != BlockTallGrass.PROPERTIES && !(b instanceof BlockFlowingWater))
                vector.y += 1;
            CompoundTag nbt = new CompoundTag()
                    .putList("Pos", new ListTag<FloatTag>().add(new FloatTag(vector.x))
                            .add(new FloatTag(vector.y)).add(new FloatTag(vector.z)))
                    .putList("Motion", new ListTag<FloatTag>().add(new FloatTag(0))
                            .add(new FloatTag(0)).add(new FloatTag(0)))
                    .putList("Rotation", new ListTag<FloatTag>().add(new FloatTag(0))
                            .add(new FloatTag(0)));

            EntityLightningBolt bolt = new EntityLightningBolt(chunk, nbt);
            LightningStrikeEvent ev = new LightningStrikeEvent(this, bolt);
            getServer().getPluginManager().callEvent(ev);
            if (!ev.isCancelled()) {
                bolt.spawnToAll();
            } else {
                bolt.setEffect(false);
            }

            this.addLevelSoundEvent(vector, SoundEvent.THUNDER, -1, Registries.ENTITY.getEntityNetworkId(EntityID.LIGHTNING_BOLT));
            this.addLevelSoundEvent(vector, SoundEvent.EXPLODE, -1, Registries.ENTITY.getEntityNetworkId(EntityID.LIGHTNING_BOLT));
        }
    }

    public Vector3 adjustPosToNearbyEntity(Vector3 pos) {
        pos.y = this.getHighestBlockAt(pos.getFloorX(), pos.getFloorZ());
        AxisAlignedBB axisalignedbb = new SimpleAxisAlignedBB(pos.x, pos.y, pos.z, pos.getX(), isOverWorld() ? 320 : 255, pos.getZ()).expand(3, 3, 3);
        List<Entity> list = new ArrayList<>();

        for (Entity entity : this.getCollidingEntities(axisalignedbb)) {
            if (entity.isAlive() && canBlockSeeSky(entity)) {
                list.add(entity);
            }
        }

        if (!list.isEmpty()) {
            return list.get(ThreadLocalRandom.current().nextInt(list.size())).getPosition();
        } else {
            if (pos.getY() == -1) {
                pos = pos.up(2);
            }

            return pos;
        }
    }

    public void checkSleep() {
        if (this.players.isEmpty()) {
            return;
        }

        int playerCount = 0;
        int sleepingPlayerCount = 0;
        for (Player p : this.getPlayers().values()) {
            playerCount++;
            if (p.isSleeping()) {
                sleepingPlayerCount++;
            }
        }

        if (playerCount > 0 && sleepingPlayerCount * 100 / playerCount >= this.gameRules.getInteger(GameRule.PLAYERS_SLEEPING_PERCENTAGE)) {
            int time = (int) (this.getTime() % Level.TIME_FULL);

            if (isNight() || isThundering()) {
                this.setTime(this.getTime() + Level.TIME_FULL - time);

                for (Player p : this.getPlayers().values()) {
                    p.stopSleep(false);
                }
                this.noSleepNights = 0;
            }
        }
    }

    public void sendBlockExtraData(int x, int y, int z, int id, int data) {
        this.sendBlockExtraData(x, y, z, id, data, this.getChunkPlayers(x >> 4, z >> 4).values());
    }

    public void sendBlockExtraData(int x, int y, int z, int id, int data, Collection<Player> players) {
        sendBlockExtraData(x, y, z, id, data, players.toArray(Player.EMPTY_ARRAY));
    }

    public void sendBlockExtraData(int x, int y, int z, int id, int data, Player[] players) {
        final LevelEventPacket pk = new LevelEventPacket();
        pk.setType(LevelEvent.SET_DATA);
        pk.setPosition(org.cloudburstmc.math.vector.Vector3f.from(x + 0.5f, y + 0.5f, z + 0.5f));
        pk.setData((data << 8) | id);

        Server.broadcastPacket(players, pk);
    }

    public void sendBlocks(Player[] target, Vector3[] blocks) {
        this.sendBlocks(target, blocks, null, 0);
        this.sendBlocks(target, blocks, null, 1);
    }

    public void sendBlocks(Player[] target, Vector3[] blocks, Set<UpdateBlockPacket.Flag> flags) {
        this.sendBlocks(target, blocks, flags, 0);
        this.sendBlocks(target, blocks, flags, 1);
    }

    public void sendBlocks(Player[] target, Vector3[] blocks, Set<UpdateBlockPacket.Flag> flags, boolean optimizeRebuilds) {
        this.sendBlocks(target, blocks, flags, 0, optimizeRebuilds);
        this.sendBlocks(target, blocks, flags, 1, optimizeRebuilds);
    }

    public void sendBlocks(Player[] target, Vector3[] blocks, Set<UpdateBlockPacket.Flag> flags, int dataLayer) {
        this.sendBlocks(target, blocks, flags, dataLayer, false);
    }

    public void sendBlocks(Player[] target, Vector3[] blocks, Set<UpdateBlockPacket.Flag> flags, int dataLayer, boolean optimizeRebuilds) {
        int size = 0;
        for (Vector3 block : blocks) {
            if (block != null) size++;
        }
        var packets = new ArrayList<BedrockPacket>(size);
        LongSet chunks = null;
        if (optimizeRebuilds) {
            chunks = new LongOpenHashSet();
        }
        for (Vector3 b : blocks) {
            if (b == null) {
                continue;
            }
            boolean first = !optimizeRebuilds;

            if (optimizeRebuilds) {
                long index = Level.chunkHash((int) b.x >> 4, (int) b.z >> 4);
                if (!chunks.contains(index)) {
                    chunks.add(index);
                    first = true;
                }
            }

            final UpdateBlockPacket updateBlockPacket = new UpdateBlockPacket();
            updateBlockPacket.setBlockPosition(Vector3i.from(b.x, b.y, b.z));
            if (flags != null && first) {
                updateBlockPacket.getFlags().addAll(flags);
            } else {
                updateBlockPacket.getFlags().add(UpdateBlockPacket.Flag.UNUSED);
            }
            updateBlockPacket.setLayer(dataLayer);
            int runtimeId;
            if (b instanceof Block block) {
                runtimeId = block.getRuntimeId();
                if (block instanceof BlockEntityHolder<?> holder && holder.getBlockEntity() instanceof BlockEntitySpawnable spawnable) {
                    packets.add(spawnable.getSpawnPacket());
                }
            } else if (b instanceof Vector3WithRuntimeId vRid) {
                if (dataLayer == 0) {
                    runtimeId = vRid.getRuntimeIdLayer0();
                } else {
                    runtimeId = vRid.getRuntimeIdLayer1();
                }
            } else {
                int hash = getBlockRuntimeId((int) b.x, (int) b.y, (int) b.z, dataLayer);
                if (hash == Integer.MIN_VALUE) {
                    continue;
                }
                runtimeId = hash;
            }
            updateBlockPacket.setDefinition(new RuntimeBlockDefinition(runtimeId));
            packets.add(updateBlockPacket);
        }
        for (var p : packets) {
            Server.broadcastPacket(target, p);
        }
    }

    private void sendChangedBlocks(long chunkIndex, Player[] target, Int2ObjectOpenHashMap<Object> blocks) {
        if (target.length == 0 || blocks.isEmpty()) return;

        Map<Integer, List<Integer>> changesBySubChunk = new HashMap<>();

        for (int blockHash : blocks.keySet()) {
            Vector3 position = getBlockXYZ(chunkIndex, blockHash, this);
            int subChunkY = position.getFloorY() >> 4;
            changesBySubChunk.computeIfAbsent(subChunkY, ignored -> new ArrayList<>()).add(blockHash);
        }

        int chunkX = getHashX(chunkIndex);
        int chunkZ = getHashZ(chunkIndex);

        for (Map.Entry<Integer, List<Integer>> subChunkEntry : changesBySubChunk.entrySet()) {
            final UpdateSubChunkBlocksPacket packet = new UpdateSubChunkBlocksPacket();
            packet.setSubChunkBlockPosition(Vector3i.from(chunkX << 4, subChunkEntry.getKey() << 4, chunkZ << 4));

            Vector3 singlePosition = null;
            int singleLayer = 0;
            int validChanges = 0;

            for (int blockHash : subChunkEntry.getValue()) {
                int layer = (blockHash >>> 24) & 0x7f;
                Vector3 position = getBlockXYZ(chunkIndex, blockHash, this);
                int runtimeId = getBlockRuntimeId(position.getFloorX(), position.getFloorY(), position.getFloorZ(), layer);
                if (runtimeId == Integer.MIN_VALUE) continue;

                validChanges++;
                singlePosition = position;
                singleLayer = layer;

                BlockChangeEntry blockChange = new BlockChangeEntry(
                                                        Vector3i.from(position.getFloorX(), position.getFloorY(), position.getFloorZ()),
                                                        new RuntimeBlockDefinition(runtimeId), 3, -1, ActorBlockSyncMessageId.NONE);

                if (layer == 1) {
                    packet.getExtraBlocks().add(blockChange);
                } else {
                    packet.getStandardBlocks().add(blockChange);
                }
            }

            if (validChanges == 0) continue;

            if (validChanges == 1) {
                this.sendBlocks(target, new Vector3[]{singlePosition}, UpdateBlockPacket.FLAG_ALL, singleLayer);
                continue;
            }

            Server.broadcastPacket(target, packet);
        }
    }

    private void tickChunks() {
        TickingAreaManager areaManager = this.server.getTickingAreaManager();
        long areaVersion = areaManager != null ? areaManager.getVersion() : 0;
        boolean hasTickingAreas = areaManager != null && areaManager.hasAreas();
        if (this.chunksPerTicks == 0 || (this.loaders.isEmpty() && !hasTickingAreas)) {
            this.chunkTickList.clear();
            this.cachedTickChunks = null;
            this.loaderCoverage.clear();
            this.loaderCoveragePosition.clear();
            return;
        }

        int tickSpeed = gameplaySettings.enableBlockRandomTicking()
                ? gameRules.getInteger(GameRule.RANDOM_TICK_SPEED) : 0;

        if (this.chunksPerTicks < 0) {
            tickAllChunksCached(areaManager, hasTickingAreas, areaVersion, tickSpeed);
            return;
        }
        this.cachedTickChunks = null;

        int chunksPerLoader = Math.min(200, Math.max(1, (int) (((double) (this.chunksPerTicks - this.loaders.size()) / this.loaders.size() + 0.5))));
        int range = Math.min(3 + chunksPerLoader / 30, this.chunkTickRadius);
        ThreadLocalRandom random = ThreadLocalRandom.current();

        // Resolved once: the selection loop below can run hundreds of attempts per loader per tick,
        // and this was a call on every one of them.
        LevelProvider tickProvider = requireProvider();

        synchronized (this.loaders) {
            for (ChunkLoader loader : this.loaders.values()) {
                int chunkX = (int) loader.getX() >> 4;
                int chunkZ = (int) loader.getZ() >> 4;

                long index = Level.chunkHash(chunkX, chunkZ);
                int existingLoaders = Math.max(0, this.chunkTickList.getOrDefault(index, 0));
                this.chunkTickList.put(index, existingLoaders + 1);

                int attempts = 0;
                int added = 0;
                int maxAttempts = Math.max(chunksPerLoader * 4, (range * 2 + 1) * (range * 2 + 1));

                while (added < chunksPerLoader && attempts++ < maxAttempts) {
                    int dx = random.nextInt((range * 2) + 1) - range;
                    int dz = random.nextInt((range * 2) + 1) - range;
                    long hash = Level.chunkHash(dx + chunkX, dz + chunkZ);

                    if (this.chunkTickList.containsKey(hash)) {
                        continue;
                    }

                    if (tickProvider.isChunkLoaded(hash)) {
                        this.chunkTickList.put(hash, -1);
                    }

                    added++;
                }
            }
        }

        appendTickingAreaChunks(areaManager, hasTickingAreas, areaVersion);

        synchronized (this.chunkTickList) {
            if (!this.chunkTickList.isEmpty()) {
                ObjectIterator<Long2IntMap.Entry> iter = this.chunkTickList.long2IntEntrySet().iterator();
                while (iter.hasNext()) {
                    Long2IntMap.Entry entry = iter.next();
                    long index = entry.getLongKey();
                    boolean tickingAreaChunk =
                            this.tickingAreaChunkHashes != null && this.tickingAreaChunkHashes.contains(index);

                    int chunkX = getHashX(index);
                    int chunkZ = getHashZ(index);

                    // Neighbour check first. getChunk(..., false) on an unloaded chunk goes to the
                    // provider and can read LevelDB, which is wasted when the neighbours are missing.
                    if (!tickingAreaChunk && !areNeighboringChunksLoaded(index)) {
                        iter.remove();
                        continue;
                    }

                    IChunk chunk = this.getChunk(chunkX, chunkZ, false);
                    if (chunk == null) {
                        iter.remove();
                        continue;
                    }

                    if (entry.getIntValue() <= 0) {
                        iter.remove();
                        if (tickingAreaChunk && !isTickingAreaChunkReady(chunk)) continue;
                    }

                    tickChunk(chunk, tickSpeed);
                }
            }
        }
        if (this.clearChunksOnTick) {
            this.chunkTickList.clear();
        }
    }

    /**
     * Ticks the cached tick-all chunk set, rebuilding it when a loader crossed a chunk
     * border, a chunk loaded or unloaded, or ticking areas changed.
     */
    private void tickAllChunksCached(TickingAreaManager areaManager, boolean hasTickingAreas, long areaVersion, int tickSpeed) {
        boolean coverageChanged = refreshLoaderCoverage();
        if (this.cachedTickChunks == null || this.tickChunkCacheDirty || areaVersion != this.tickingAreaHashesVersion || coverageChanged) {
            this.tickChunkCacheDirty = false;
            resolveTickChunks(areaManager, hasTickingAreas, areaVersion);
        }
        for (IChunk chunk : this.cachedTickChunks) {
            if (!chunk.isLoaded()) continue;

            long index = chunk.getIndex();
            if (this.tickingAreaChunkHashes != null && this.tickingAreaChunkHashes.contains(index) && !this.loaderCoverage.containsKey(index) && !isTickingAreaChunkReady(chunk)) {
                continue;
            }

            tickChunk(chunk, tickSpeed);
        }
    }

    private static boolean isTickingAreaChunkReady(IChunk chunk) {
        return chunk instanceof Chunk concreteChunk
                && concreteChunk.isGenerationComplete()
                && concreteChunk.isAvailable();
    }

    private static Int2LongOpenHashMap newCoveragePositionMap() {
        Int2LongOpenHashMap map = new Int2LongOpenHashMap();
        map.defaultReturnValue(COVERAGE_ABSENT);
        return map;
    }

    private boolean refreshLoaderCoverage() {
        this.coverageRemovals.clear();
        this.coverageAdditions.clear();
        synchronized (this.loaders) {
            for (Int2ObjectMap.Entry<ChunkLoader> entry : this.loaders.int2ObjectEntrySet()) {
                ChunkLoader loader = entry.getValue();
                long position = Level.chunkHash((int) loader.getX() >> 4, (int) loader.getZ() >> 4);
                long previous = this.loaderCoveragePosition.put(entry.getIntKey(), position);
                if (previous == position) {
                    continue;
                }
                if (previous != COVERAGE_ABSENT) {
                    this.coverageRemovals.add(previous);
                }
                this.coverageAdditions.add(position);
            }
            if (this.loaderCoveragePosition.size() != this.loaders.size()) {
                ObjectIterator<Int2LongMap.Entry> iterator = this.loaderCoveragePosition.int2LongEntrySet().iterator();
                while (iterator.hasNext()) {
                    Int2LongMap.Entry entry = iterator.next();
                    if (!this.loaders.containsKey(entry.getIntKey())) {
                        this.coverageRemovals.add(entry.getLongValue());
                        iterator.remove();
                    }
                }
            }
        }
        if (this.coverageRemovals.isEmpty() && this.coverageAdditions.isEmpty()) {
            return false;
        }
        for (int i = 0; i < this.coverageRemovals.size(); i++) {
            applyCoverage(this.coverageRemovals.getLong(i), -1);
        }
        for (int i = 0; i < this.coverageAdditions.size(); i++) {
            applyCoverage(this.coverageAdditions.getLong(i), 1);
        }
        return true;
    }

    /**
     * Adds or withdraws one loader's tick-radius square from {@link #loaderCoverage}. A chunk
     * drops out only once no loader covers it, so overlapping loaders cannot uncover each other.
     *
     * @param centre the loader's chunk position
     * @param delta  {@code 1} to add coverage, {@code -1} to withdraw it
     */
    private void applyCoverage(long centre, int delta) {
        int chunkX = getHashX(centre);
        int chunkZ = getHashZ(centre);
        for (int dx = -this.chunkTickRadius; dx <= this.chunkTickRadius; dx++) {
            long xPart = ((long) (chunkX + dx)) << 32;
            for (int dz = -this.chunkTickRadius; dz <= this.chunkTickRadius; dz++) {
                long hash = xPart | ((chunkZ + dz) & 0xffffffffL);
                if (this.loaderCoverage.addTo(hash, delta) + delta <= 0) {
                    this.loaderCoverage.remove(hash);
                }
            }
        }
    }

    /** Turns the covered chunk hashes, plus any ticking areas, into the array the tick iterates. */
    private void resolveTickChunks(TickingAreaManager areaManager, boolean hasTickingAreas, long areaVersion) {
        refreshTickingAreaHashes(areaManager, hasTickingAreas, areaVersion);

        List<IChunk> resolved = new ArrayList<>(this.loaderCoverage.size());
        LongIterator covered = this.loaderCoverage.keySet().iterator();
        while (covered.hasNext()) {
            addResolvedTickChunk(covered.nextLong(), resolved);
        }
        if (this.tickingAreaChunkHashes != null) {
            LongIterator areaChunks = this.tickingAreaChunkHashes.iterator();
            while (areaChunks.hasNext()) {
                long index = areaChunks.nextLong();
                if (!this.loaderCoverage.containsKey(index)) {
                    addResolvedTickChunk(index, resolved);
                }
            }
        }

        IChunk[] target = this.cachedTickChunks;
        if (target == null || target.length != resolved.size()) {
            target = new IChunk[resolved.size()];
        }
        this.cachedTickChunks = resolved.toArray(target);
    }

    /**
     * Adds a covered chunk to the tick set if it is loaded, and either sits in a ticking area or
     * has its neighbours loaded.
     * <p>
     * Coverage is geometric, so unloaded chunks reach here; the single {@code getChunk} lookup
     * runs first to reject them before the four-lookup neighbour check.
     */
    private void addResolvedTickChunk(long index, List<IChunk> resolved) {
        if (!ChunkTickEvent.getHandlers().isEmpty()) {
            ChunkTickEvent event = new ChunkTickEvent(this, index);
            getServer().getPluginManager().callEvent(event);
            if (event.isCancelled()) return;
        }
        if (!(this.tickingAreaChunkHashes != null && this.tickingAreaChunkHashes.contains(index))
                && !areNeighboringChunksLoaded(index)) {
            return;
        }
        IChunk chunk = this.getChunk(getHashX(index), getHashZ(index), false);
        if (chunk == null) {
            return;
        }
        resolved.add(chunk);
    }

    /** Rebuilds {@link #tickingAreaChunkHashes} when the ticking-area version moved. */
    private void refreshTickingAreaHashes(TickingAreaManager areaManager, boolean hasTickingAreas, long areaVersion) {
        if (!hasTickingAreas) {
            this.tickingAreaChunkHashes = null;
            this.tickingAreaHashesVersion = areaVersion;
            return;
        }
        if (this.tickingAreaChunkHashes == null || areaVersion != this.tickingAreaHashesVersion) {
            this.tickingAreaHashesVersion = areaVersion;
            var hashes = new LongOpenHashSet();
            for (TickingArea area : areaManager.getAllTickingArea()) {
                if (!this.getName().equals(area.getLevelName())) {
                    continue;
                }
                for (TickingArea.ChunkPos pos : area.getChunks()) {
                    hashes.add(Level.chunkHash(pos.x, pos.z));
                }
            }
            this.tickingAreaChunkHashes = hashes;
        }
    }

    private void appendTickingAreaChunks(TickingAreaManager areaManager, boolean hasTickingAreas, long areaVersion) {
        refreshTickingAreaHashes(areaManager, hasTickingAreas, areaVersion);
        if (this.tickingAreaChunkHashes == null) {
            return;
        }
        LevelProvider provider = requireProvider();
        for (long hash : this.tickingAreaChunkHashes) {
            if (!this.chunkTickList.containsKey(hash) && provider.isChunkLoaded(hash)) {
                this.chunkTickList.put(hash, -1);
            }
        }
    }

    /** Per-chunk tick work: entity update scheduling, scheduled block updates, random ticks. */
    private void tickChunk(IChunk chunk, int tickSpeed) {
        if (chunk.hasEntities()) {
            for (Entity entity : chunk.getEntities().values()) {
                entity.scheduleUpdate();
            }
        }

        chunk.getBlockUpdateScheduler().tick(this.getCurrentTick());

        if (tickSpeed <= 0) return;

        if (requireProvider() instanceof LevelDBProvider levelDBProvider) {
            levelDBProvider.tickBiomeSnowPrecipitation(chunk, tickSpeed);
        }

        long randomTick = chunk.getRandomBlockUpdateScheduler().getLastTick() + tickSpeed;
        chunk.getRandomBlockUpdateScheduler().tick(randomTick);

        for (ChunkSection section : chunk.getSections()) {
            if (section == null || section.isEmpty()) {
                continue;
            }
            for (int i = 0; i < tickSpeed; ++i) {
                int bits = this.getRandomTickState();
                int x = bits & 0x0f;
                int y = bits >>> 8 & 0x0f;
                int z = bits >>> 16 & 0x0f;
                BlockState state = section.getBlockState(x, y, z);
                if (state != null && randomTickBlocks.contains(state.getIdentifier())) {
                    if (Block.isTickingDisabled(this, state.getIdentifier())) {
                        continue;
                    }
                    Block block = Block.get(state, this, (chunk.getX() << 4) + x, (section.y() << 4) + y, (chunk.getZ() << 4) + z);
                    block.setLevel(this);
                    try {
                        block.onUpdate(BLOCK_UPDATE_RANDOM);
                    } catch (Exception | StackOverflowError e) {
                        log.error("Error random ticking block {} at {}, {}, {} in level {}", block.getId(), block.getFloorX(), block.getFloorY(), block.getFloorZ(), this.getName(), e);
                    }
                }
            }
        }
    }

    public boolean save() {
        return this.save(false);
    }

    public boolean save(boolean force) {
        if (!this.getAutoSave() && !force) {
            return false;
        }

        this.server.getPluginManager().callEvent(new LevelSaveEvent(this));

        LevelProvider levelProvider = this.requireProvider();
        levelProvider.setTime(this.time);
        levelProvider.setRaining(this.raining);
        levelProvider.setRainLevel(this.rainLevel);
        levelProvider.setRainTime(this.rainTime);
        levelProvider.setThundering(this.thundering);
        levelProvider.setLightningLevel(this.lightningLevel);
        levelProvider.setThunderTime(this.thunderTime);
        levelProvider.setNoSleepNight(this.noSleepNights);
        levelProvider.setCurrentTick(this.levelCurrentTick);
        levelProvider.setGameRules(this.gameRules);
        if (this.portalManager != null) this.portalManager.save();
        if (this.endDragonFight != null) this.endDragonFight.save();
        this.saveChunks();
        levelProvider.saveLevelData();
        return true;
    }

    public void saveChunks() {
        requireProvider().saveChunks();
    }

    public void updateComparatorOutputLevel(Vector3 v) {
        updateComparatorOutputLevelSelective(v, true);
    }

    public void updateComparatorOutputLevelSelective(Vector3 v, boolean observer) {
        for (BlockFace face : Plane.HORIZONTAL) {
            temporalVector.setComponentsAdding(v, face);

            if (!this.isChunkLoaded((int) temporalVector.x >> 4, (int) temporalVector.z >> 4)) {
                continue;
            }
            Block block1 = this.getBlock(temporalVector);

            if (BlockID.OBSERVER.equals(block1.getId())) {
                if (observer) {
                    block1.onNeighborChange(face.getOpposite());
                }
            } else if (BlockRedstoneDiode.isDiode(block1)) {
                block1.onUpdate(BLOCK_UPDATE_REDSTONE);
            } else if (block1.isNormalBlock()) {
                block1 = this.getBlock(temporalVector.setComponentsAdding(temporalVector, face));

                if (BlockRedstoneDiode.isDiode(block1)) {
                    block1.onUpdate(BLOCK_UPDATE_REDSTONE);
                }
            }
        }

        if (!observer) {
            return;
        }

        for (BlockFace face : Plane.VERTICAL) {
            Block block1 = this.getBlock(temporalVector.setComponentsAdding(v, face));

            if (BlockID.OBSERVER.equals(block1.getId())) {
                block1.onNeighborChange(face.getOpposite());
            }
        }
    }

    public void updateAround(Vector3 pos) {
        Block block = getBlock(pos);
        for (BlockFace face : BlockFace.getValues()) {
            final Block side = block.getSideAtLayer(0, face);
            normalUpdateQueue.add(new QueuedUpdate(side, face));
            // Layer 1 is the waterlogging layer and is air nearly everywhere. Queueing an update for
            // it unconditionally built a Block through the registry's reflective constructor, per
            // face, per propagation step, for something that would then do nothing.
            if (getBlockState(side.getFloorX(), side.getFloorY(), side.getFloorZ(), 1, false) != BlockAir.STATE) {
                normalUpdateQueue.add(new QueuedUpdate(side.getLevelBlockAtLayer(1), face));
            }
        }
    }

    @ApiStatus.Internal
    public Queue<QueuedUpdate> getNormalUpdateQueue() {
        return normalUpdateQueue;
    }

    public void neighborChangeAroundImmediately(int x, int y, int z) {
        neighborChangeAroundImmediately(new Vector3(x, y, z));
    }

    /**
     * Immediately sends a neighborChange update to the blocks surrounding the specified position
     *
     * @param pos the specified position
     */
    public void neighborChangeAroundImmediately(Vector3 pos) {
        int px = pos.getFloorX();
        int py = pos.getFloorY();
        int pz = pos.getFloorZ();
        for (var face : BlockFace.getValues()) {
            // The neighbour is genuinely needed here, but the Vector3 that addressed it was not.
            getBlock(px + face.getXOffset(), py + face.getYOffset(), pz + face.getZOffset())
                    .onNeighborChange(face.getOpposite());
        }
    }

    public void updateAroundObserver(Vector3 pos) {
        int px = pos.getFloorX();
        int py = pos.getFloorY();
        int pz = pos.getFloorZ();
        for (var face : BlockFace.getValues()) {
            int x = px + face.getXOffset();
            int y = py + face.getYOffset();
            int z = pz + face.getZOffset();
            // Observers are rare, so resolve the state first: the old shape allocated a Vector3 and
            // a Block per face only to read an identifier off them.
            if (!BlockID.OBSERVER.equals(getBlockState(x, y, z, 0, false).getIdentifier())) {
                continue;
            }
            getBlock(x, y, z).onNeighborChange(face.getOpposite());
        }
    }

    public void updateAround(int x, int y, int z) {
        updateAround(new Vector3(x, y, z));
    }

    /**
     * Schedules a persisted random block update.
     *
     * @param block block to update
     * @param pos block position
     * @param delay update delay in ticks
     */
    public void scheduleRandomUpdate(Block block, Vector3 pos, int delay) {
        this.scheduleRandomUpdate(block, pos, delay, 0, true);
    }

    /**
     * Schedules a persisted random block update.
     *
     * @param block block to update
     * @param pos block position
     * @param delay update delay in ticks
     * @param priority update priority
     */
    public void scheduleRandomUpdate(Block block, Vector3 pos, int delay, int priority) {
        this.scheduleRandomUpdate(block, pos, delay, priority, true);
    }

    /**
     * Schedules a persisted random block update.
     *
     * @param block block to update
     * @param pos block position
     * @param delay update delay in ticks
     * @param priority update priority
     * @param checkArea whether the target chunk must already be loaded
     */
    public void scheduleRandomUpdate(Block block, Vector3 pos, int delay, int priority, boolean checkArea) {
        int chunkX = NukkitMath.floorDouble(pos.x) >> 4;
        int chunkZ = NukkitMath.floorDouble(pos.z) >> 4;

        if (block.getId().equals(BlockID.AIR) || (checkArea && !this.isChunkLoaded(chunkX, chunkZ))) return;

        IChunk chunk = this.getChunk(chunkX, chunkZ, false);
        if (chunk == null) return;
        long tick = chunk.getRandomBlockUpdateScheduler().getLastTick() + Math.max(delay, 1);
        RandomBlockUpdateScheduler scheduler = chunk.getRandomBlockUpdateScheduler();

        if (!scheduler.contains(pos, block)) {
            scheduler.add(block, pos, tick, priority, true);
        }
    }

    public void scheduleUpdate(Block pos, int delay) {
        this.scheduleUpdate(pos, pos, delay, 0, true);
    }

    public void scheduleUpdate(Block pos, int delay, boolean checkBlockWhenUpdate) {
        this.scheduleUpdate(pos, pos, delay, 0, true, checkBlockWhenUpdate);
    }

    public void scheduleUpdate(Block block, Vector3 pos, int delay) {
        this.scheduleUpdate(block, pos, delay, 0, true);
    }

    public void scheduleUpdate(Block block, Vector3 pos, int delay, int priority) {
        this.scheduleUpdate(block, pos, delay, priority, true);
    }

    public void scheduleUpdate(Block block, Vector3 pos, int delay, int priority, boolean checkArea) {
        this.scheduleUpdate(block, pos, delay, priority, checkArea, true);
    }

    public void scheduleUpdate(Block block, Vector3 pos, int delay, int priority, boolean checkArea, boolean checkBlockWhenUpdate) {
        int chunkX = NukkitMath.floorDouble(pos.x) >> 4;
        int chunkZ = NukkitMath.floorDouble(pos.z) >> 4;
        if (block.getId().equals(BlockID.AIR) || (checkArea && !this.isChunkLoaded(chunkX, chunkZ))) {
            return;
        }

        IChunk chunk = this.getChunk(chunkX, chunkZ, false);
        if (chunk == null) {
            return;
        }

        long tick = delay + getCurrentTick();
        BlockUpdateScheduler scheduler = chunk.getBlockUpdateScheduler();

        boolean isRedstoneDiode = block instanceof BlockRedstoneDiode;
        if (isRedstoneDiode) {
            Vector3 floor = pos.floor();
            if (!this.isConcurrentSchedule(floor, block, tick, delay) && !this.isBlockTickPending(floor, block)) {
                scheduler.add(block, pos, tick, priority, checkBlockWhenUpdate);
            }
        } else {
            scheduler.add(block, pos, tick, priority, checkBlockWhenUpdate);
        }
    }

    public boolean cancelScheduledUpdate(Vector3 pos, Block block) {
        IChunk chunk = this.getChunk(NukkitMath.floorDouble(pos.x) >> 4, NukkitMath.floorDouble(pos.z) >> 4, false);
        return chunk != null && chunk.getBlockUpdateScheduler().remove(pos, block);
    }

    public boolean isUpdateScheduled(Vector3 pos, Block block) {
        IChunk chunk = this.getChunk(NukkitMath.floorDouble(pos.x) >> 4, NukkitMath.floorDouble(pos.z) >> 4, false);
        return chunk != null && chunk.getBlockUpdateScheduler().contains(pos, block);
    }

    public boolean isConcurrentSchedule(Vector3 pos, Block block, long targetTick, int delay) {
        IChunk chunk = this.getChunk(NukkitMath.floorDouble(pos.x) >> 4, NukkitMath.floorDouble(pos.z) >> 4, false);
        return chunk != null && chunk.getBlockUpdateScheduler().isConcurrentSchedule(pos, block, targetTick, delay);
    }

    public boolean isBlockTickPending(Vector3 pos, Block block) {
        IChunk chunk = this.getChunk(NukkitMath.floorDouble(pos.x) >> 4, NukkitMath.floorDouble(pos.z) >> 4, false);
        return chunk != null && chunk.getBlockUpdateScheduler().isBlockTickPending(pos, block);
    }

    public Set<BlockUpdateEntry> getPendingBlockUpdates(IChunk chunk) {
        return chunk.getBlockUpdateScheduler().getPendingBlockUpdates();
    }

    public Set<BlockUpdateEntry> getPendingBlockUpdates(AxisAlignedBB boundingBox) {
        Set<BlockUpdateEntry> pending = new HashSet<>();
        int minChunkX = NukkitMath.floorDouble(boundingBox.getMinX()) >> 4;
        int maxChunkX = NukkitMath.floorDouble(boundingBox.getMaxX()) >> 4;
        int minChunkZ = NukkitMath.floorDouble(boundingBox.getMinZ()) >> 4;
        int maxChunkZ = NukkitMath.floorDouble(boundingBox.getMaxZ()) >> 4;
        for (int x = minChunkX; x <= maxChunkX; x++) {
            for (int z = minChunkZ; z <= maxChunkZ; z++) {
                IChunk chunk = this.getChunk(x, z, false);
                if (chunk != null) {
                    pending.addAll(chunk.getBlockUpdateScheduler().getPendingBlockUpdates(boundingBox));
                }
            }
        }
        return pending;
    }

    public List<Block> scanBlocks(@NotNull AxisAlignedBB bb, @NotNull BiPredicate<BlockVector3, BlockState> condition) {
        BlockVector3 min = new BlockVector3(NukkitMath.floorDouble(bb.getMinX()), NukkitMath.floorDouble(bb.getMinY()), NukkitMath.floorDouble(bb.getMinZ()));
        BlockVector3 max = new BlockVector3(NukkitMath.floorDouble(bb.getMaxX()), NukkitMath.floorDouble(bb.getMaxY()), NukkitMath.floorDouble(bb.getMaxZ()));
        ChunkVector2 minChunk = min.getChunkVector();
        ChunkVector2 maxChunk = max.getChunkVector();
        return IntStream.rangeClosed(minChunk.getX(), maxChunk.getX())
                .mapToObj(x -> IntStream.rangeClosed(minChunk.getZ(), maxChunk.getZ()).mapToObj(z -> new ChunkVector2(x, z)))
                .flatMap(Function.identity()).parallel()
                .map(this::getChunk).filter(Objects::nonNull)
                .flatMap(chunk -> chunk.scanBlocks(min, max, condition))
                .collect(Collectors.toList());
    }

    public List<Block> raycastBlocks(Vector3 start, Vector3 end) {
        return raycastBlocks(start, end, true, false, 1, false, false, false);
    }

    public List<Block> raycastBlocks(Vector3 start, Vector3 end, boolean ignoreAir, boolean load, double space) {
        return raycastBlocks(start, end, ignoreAir, load, space, false, false, false);
    }

    public List<Block> raycastBlocks(Vector3 start, Vector3 end, boolean ignoreAir, boolean load, double space, boolean includeLiquidBlocks, boolean includePassableBlocks, boolean stopAtFirstBlocking) {
        List<Block> result = new ArrayList<>();
        if (space <= 0) space = 0.25;

        Vector3 dir = end.subtract(start);
        double length = dir.length();
        if (length == 0) return Collections.unmodifiableList(result);

        Vector3 step = dir.normalize().multiply(space);
        Vector3 cur = start.clone().add(step);
        double traveled = space;
        double stopBefore = Math.max(0, length - space * 0.5);

        int lastBx = Integer.MIN_VALUE, lastBy = Integer.MIN_VALUE, lastBz = Integer.MIN_VALUE;

        while (traveled < stopBefore) {
            int bx = (int) Math.floor(cur.x);
            int by = (int) Math.floor(cur.y);
            int bz = (int) Math.floor(cur.z);

            if (bx != lastBx || by != lastBy || bz != lastBz) {
                Block block = this.getBlock(bx, by, bz, load);

                if (!ignoreAir || (block != null && !block.isAir())) {
                    result.add(block);
                }

                if (blocksBlockSight(block, includeLiquidBlocks, includePassableBlocks)) {
                    if (stopAtFirstBlocking) return Collections.unmodifiableList(result);
                }

                lastBx = bx;
                lastBy = by;
                lastBz = bz;
            }

            cur = cur.add(step);
            traveled += space;
        }
        return Collections.unmodifiableList(result);
    }

    public boolean blocksBlockSight(Block b, boolean includeLiquids, boolean includePassables) {
        return blocksBlockSight(b, includeLiquids, includePassables, false);
    }

    public boolean blocksBlockSight(Block b, boolean includeLiquids, boolean includePassables, boolean includeTransparentBlocks) {
        if (b == null) return false;
        if (b.isAir()) return false;

        if (b instanceof BlockLiquid) {
            return includeLiquids;
        }
        if (b.canPassThrough()) {
            return includePassables;
        }
        if (b.isTransparent()) {
            return includeTransparentBlocks;
        }

        return true;
    }

    public Block[] getCollisionBlocks(AxisAlignedBB bb) {
        return this.getCollisionBlocks(bb, false);
    }

    public Block[] getCollisionBlocks(AxisAlignedBB bb, boolean targetFirst) {
        return getCollisionBlocks(bb, targetFirst, false);
    }

    public Block[] getCollisionBlocks(AxisAlignedBB bb, boolean targetFirst, boolean ignoreCollidesCheck) {
        return getCollisionBlocks(bb, targetFirst, ignoreCollidesCheck, block -> !block.getId().equals(BlockID.AIR));
    }

    public Block[] getCollisionBlocks(AxisAlignedBB bb, boolean targetFirst, boolean ignoreCollidesCheck, Predicate<Block> condition) {
        int minX = NukkitMath.floorDouble(bb.getMinX());
        int minY = NukkitMath.floorDouble(bb.getMinY());
        int minZ = NukkitMath.floorDouble(bb.getMinZ());
        int maxX = NukkitMath.floorDouble(bb.getMaxX());
        int maxY = NukkitMath.floorDouble(bb.getMaxY());
        int maxZ = NukkitMath.floorDouble(bb.getMaxZ());

        List<Block> collides = new ArrayList<>();

        if (targetFirst) {
            for (int z = minZ; z <= maxZ; ++z) {
                for (int x = minX; x <= maxX; ++x) {
                    for (int y = minY; y <= maxY; ++y) {
                        Block block = this.getBlock(this.temporalVector.setComponents(x, y, z), false);
                        if (block != null && condition.test(block) && (ignoreCollidesCheck || block.collidesWithBB(bb))) {
                            return new Block[]{block};
                        }
                    }
                }
            }
        } else {
            for (int z = minZ; z <= maxZ; ++z) {
                for (int x = minX; x <= maxX; ++x) {
                    for (int y = minY; y <= maxY; ++y) {
                        Block block = this.getBlock(this.temporalVector.setComponents(x, y, z), false);
                        if (block != null && condition.test(block) && (ignoreCollidesCheck || block.collidesWithBB(bb))) {
                            collides.add(block);
                        }
                    }
                }
            }
        }

        return collides.toArray(Block.EMPTY_ARRAY);
    }

    public boolean isFullBlock(Vector3 pos) {
        AxisAlignedBB bb;
        if (pos instanceof Block) {
            if (((Block) pos).isSolid()) {
                return true;
            }
            bb = ((Block) pos).getBoundingBox();
        } else {
            bb = this.getBlock(pos).getBoundingBox();
        }

        return bb != null && bb.getAverageEdgeLength() >= 1;
    }

    public Block[] getTickCachedCollisionBlocks(AxisAlignedBB bb) {
        return this.getTickCachedCollisionBlocks(bb, false);
    }

    public Block[] getTickCachedCollisionBlocks(AxisAlignedBB bb, boolean targetFirst) {
        return getTickCachedCollisionBlocks(bb, targetFirst, false);
    }

    public Block[] getTickCachedCollisionBlocks(AxisAlignedBB bb, boolean targetFirst, boolean ignoreCollidesCheck) {
        return getTickCachedCollisionBlocks(bb, targetFirst, ignoreCollidesCheck, block -> !block.getId().equals(BlockID.AIR));
    }

    public Block[] getTickCachedCollisionBlocks(AxisAlignedBB bb, boolean targetFirst, boolean ignoreCollidesCheck, Predicate<Block> condition) {
        int minX = NukkitMath.floorDouble(bb.getMinX());
        int minY = NukkitMath.floorDouble(bb.getMinY());
        int minZ = NukkitMath.floorDouble(bb.getMinZ());
        int maxX = NukkitMath.floorDouble(bb.getMaxX());
        int maxY = NukkitMath.floorDouble(bb.getMaxY());
        int maxZ = NukkitMath.floorDouble(bb.getMaxZ());

        List<Block> collides = new ArrayList<>();

        if (targetFirst) {
            for (int z = minZ; z <= maxZ; ++z) {
                for (int x = minX; x <= maxX; ++x) {
                    for (int y = minY; y <= maxY; ++y) {
                        Block block = this.getTickCachedBlock(this.temporalVector.setComponents(x, y, z), false);
                        if (block != null && condition.test(block) && (ignoreCollidesCheck || block.collidesWithBB(bb))) {
                            return new Block[]{block};
                        }
                    }
                }
            }
        } else {
            for (int z = minZ; z <= maxZ; ++z) {
                for (int x = minX; x <= maxX; ++x) {
                    for (int y = minY; y <= maxY; ++y) {
                        Block block = this.getTickCachedBlock(this.temporalVector.setComponents(x, y, z), false);
                        if (block != null && condition.test(block) && (ignoreCollidesCheck || block.collidesWithBB(bb))) {
                            collides.add(block);
                        }
                    }
                }
            }
        }

        return collides.toArray(Block.EMPTY_ARRAY);
    }

    public AxisAlignedBB[] getCollisionCubes(Entity entity, AxisAlignedBB bb) {
        return this.getCollisionCubes(entity, bb, true);
    }

    public AxisAlignedBB[] getCollisionCubes(Entity entity, AxisAlignedBB bb, boolean entities) {
        return getCollisionCubes(entity, bb, entities, false);
    }

    public AxisAlignedBB[] getCollisionCubes(Entity entity, AxisAlignedBB bb, boolean entities, boolean solidEntities) {
        int minX = NukkitMath.floorDouble(bb.getMinX());
        int minY = NukkitMath.floorDouble(bb.getMinY());
        int minZ = NukkitMath.floorDouble(bb.getMinZ());
        // Block x occupies [x, x+1), so a box ending at 0.8 cannot touch the block at ceil(0.8).
        // ceil combined with an inclusive bound scanned one extra layer on every axis.
        int maxX = NukkitMath.floorDouble(bb.getMaxX());
        int maxY = NukkitMath.floorDouble(bb.getMaxY());
        int maxZ = NukkitMath.floorDouble(bb.getMaxZ());

        List<AxisAlignedBB> collides = new ArrayList<>();

        for (int z = minZ; z <= maxZ; ++z) {
            for (int x = minX; x <= maxX; ++x) {
                for (int y = minY; y <= maxY; ++y) {
                    // Air always passes through, so resolving the state first skips building a Block
                    // for the overwhelming majority of positions in an entity's box.
                    if (getBlockState(x, y, z, 0, false) == BlockAir.STATE) continue;
                    Block block = this.getBlock(this.temporalVector.setComponents(x, y, z), false);
                    if (!block.canPassThrough() && block.collidesWithBB(bb)) {
                        for (AxisAlignedBB collisionBox : block.getCollisionBoxes()) {
                            if (collisionBox.intersectsWith(bb)) {
                                collides.add(collisionBox);
                            }
                        }
                    }
                }
            }
        }

        if (entities || solidEntities) {
            for (Entity ent : this.getCollidingEntities(bb.grow(0.25f, 0.25f, 0.25f), entity)) {
                if (solidEntities && !ent.canPassThrough()) {
                    collides.add(ent.boundingBox.clone());
                }
            }
        }

        return collides.toArray(AxisAlignedBB.EMPTY_ARRAY);
    }

    public List<AxisAlignedBB> fastCollisionCubes(Entity entity, AxisAlignedBB bb) {
        return this.fastCollisionCubes(entity, bb, true);
    }

    public List<AxisAlignedBB> fastCollisionCubes(Entity entity, AxisAlignedBB bb, boolean entities) {
        return fastCollisionCubes(entity, bb, entities, false);
    }

    public List<AxisAlignedBB> fastCollisionCubes(Entity entity, AxisAlignedBB bb, boolean entities, boolean solidEntities) {
        int minX = NukkitMath.floorDouble(bb.getMinX());
        int minY = NukkitMath.floorDouble(bb.getMinY());
        int minZ = NukkitMath.floorDouble(bb.getMinZ());
        // See getCollisionCubes: ceil over-scanned a whole layer per axis.
        int maxX = NukkitMath.floorDouble(bb.getMaxX());
        int maxY = NukkitMath.floorDouble(bb.getMaxY());
        int maxZ = NukkitMath.floorDouble(bb.getMaxZ());

        List<AxisAlignedBB> collides = new ArrayList<>();

        for (int z = minZ; z <= maxZ; ++z) {
            for (int x = minX; x <= maxX; ++x) {
                for (int y = minY; y <= maxY; ++y) {
                    if (getBlockState(x, y, z, 0, false) == BlockAir.STATE) continue;
                    Block block = this.getBlock(this.temporalVector.setComponents(x, y, z), false);
                    if (!block.canPassThrough() && block.collidesWithBB(bb)) {
                        for (AxisAlignedBB collisionBox : block.getCollisionBoxes()) {
                            if (collisionBox.intersectsWith(bb)) {
                                collides.add(collisionBox);
                            }
                        }
                    }
                }
            }
        }

        if (entities || solidEntities) {
            var grownBB = bb.grow(0.25f, 0.25f, 0.25f);
            collides.addAll(this.streamCollidingEntities(grownBB, entity)
                    .filter(ent -> solidEntities && !ent.canPassThrough()).map(ent -> ent.boundingBox.clone()).toList());
        }

        return collides;
    }

    public boolean hasCollision(Entity entity, AxisAlignedBB bb, boolean entities) {
        int minX = NukkitMath.floorDouble(NukkitMath.round(bb.getMinX(), 4));
        int minY = NukkitMath.floorDouble(NukkitMath.round(bb.getMinY(), 4));
        int minZ = NukkitMath.floorDouble(NukkitMath.round(bb.getMinZ(), 4));
        int maxX = NukkitMath.ceilDouble(NukkitMath.round(bb.getMaxX(), 4) - 0.00001);
        int maxY = NukkitMath.ceilDouble(NukkitMath.round(bb.getMaxY(), 4) - 0.00001);
        int maxZ = NukkitMath.ceilDouble(NukkitMath.round(bb.getMaxZ(), 4) - 0.00001);

        for (int z = minZ; z <= maxZ; ++z) {
            for (int x = minX; x <= maxX; ++x) {
                for (int y = minY; y <= maxY; ++y) {
                    Block block = this.getBlock(this.temporalVector.setComponents(x, y, z));
                    if (!block.canPassThrough() && block.collidesWithBB(bb)) {
                        return true;
                    }
                }
            }
        }

        if (entities) {
            return !this.fastCollidingEntities(bb.grow(0.25f, 0.25f, 0.25f), entity).isEmpty();
        }
        return false;
    }

    public int getFullLight(Vector3 pos) {
        IChunk chunk = this.getChunk((int) pos.x >> 4, (int) pos.z >> 4, false);
        int level = 0;
        if (chunk != null) {
            level = chunk.getBlockSkyLight((int) pos.x & 0x0f, ensureY((int) pos.y), (int) pos.z & 0x0f);
            level -= this.skyLightSubtracted;
            if (level < 15) {
                level = Math.max(chunk.getBlockLight(
                                (int) pos.x & 0x0f, ensureY((int) pos.y), (int) pos.z & 0x0f),
                        level);
            }
        }
        return level;
    }

    public int calculateSkylightSubtracted(float tickDiff) {
        float d = 1.0F - (this.getRainLevel() * 5.0F) / 16.0F;
        float e = 1.0F - (this.getLightningLevel() * 5.0F) / 16.0F;
        float f = 0.5F + 2.0F * MathHelper.clamp(MathHelper.cos(this.getCelestialAngle(tickDiff) * 6.2831855F), -0.25F, 0.25F);
        return (int) ((1.0F - f * d * e) * 11.0F);
        /* Old NukkitX Code
        float angle = this.getCelestialAngle(tickDiff);
        float light = 1.0F - (MathHelper.cos(angle * ((float) Math.PI * 2F)) * 2.0F + 0.5F);
        light = MathHelper.clamp(light, 0.0F, 1.0F);
        light = 1.0F - light;
        light = (float) ((double) light * (1.0D - (double) (this.getRainLevel() * 5.0F) / 16.0D));
        light = (float) ((double) light * (1.0D - (double) (this.getLightningLevel() * 5.0F) / 16.0D));
        light = 1.0F - light;
        return (int) (light * 11.0F);
         */
    }

    /**
     * @deprecated use {@link #getRainLevel()}, which matches the name used by the save
     * format and by {@link org.powernukkitx.level.format.LevelProvider}
     */
    @Deprecated(forRemoval = true, since = "3.1.0")
    public float getRainStrength(float tickDiff) {
        return getRainLevel();
    }

    public float getRainLevel() {
        return this.rainLevel;
    }

    /**
     * @deprecated use {@link #getLightningLevel()}, which matches the name used by the save
     * format and by {@link org.powernukkitx.level.format.LevelProvider}
     */
    @Deprecated(forRemoval = true, since = "3.1.0")
    public float getThunderStrength(float tickDiff) {
        return getLightningLevel();
    }

    public float getLightningLevel() {
        return this.lightningLevel;
    }

    public float getCelestialAngle(float tickDiff) {
        return calculateCelestialAngle(getTime(), tickDiff);
    }

    public float calculateCelestialAngle(long time, float tickDiff) {
        int i = (int) (time % 24000L);
        float angle = ((float) i + tickDiff) / 24000.0F - 0.25F;

        if (angle < 0.0F) {
            ++angle;
        }

        if (angle > 1.0F) {
            --angle;
        }

        float f1 = 1.0F - (float) ((Math.cos((double) angle * Math.PI) + 1.0D) / 2.0D);
        angle = angle + (f1 - angle) / 3.0F;
        return angle;
    }

    public int getMoonPhase(long worldTime) {
        return (int) (worldTime / 24000 % 8 + 8) % 8;
    }

    /**
     * Returns how much harder this level currently is than the bare minimum, from 0 to 1. Loot
     * tables scale their chances with it, so a mob spawning with a weapon or a piece of armour is
     * more likely on a hard difficulty and impossible on peaceful and easy.
     *
     * @return the regional difficulty of this level, between 0 and 1
     */
    public float getSpecialMultiplier() {
        int difficulty = this.server.getDifficulty();
        if (difficulty == 0) {
            return 0f;
        }

        float timeFactor = Math.min(Math.max(getTime() - 0.5f, 0f) * 0.25f, 0.25f);
        float moonFactor = Math.min(MOON_BRIGHTNESS_PER_PHASE[getMoonPhase(getTime())] * 0.25f, timeFactor);

        float bonus = moonFactor + (difficulty == 3 ? 0.5f : 0.375f);
        if (difficulty == 1) {
            bonus *= 0.5f;
        }

        float total = (timeFactor + 0.75f + bonus) * difficulty;
        if (total < 2f) {
            return 0f;
        }
        return total <= 4f ? (total - 2f) * 0.5f : 1f;
    }

    public int getBlockRuntimeId(int x, int y, int z) {
        return getBlockRuntimeId(x, y, z, 0);
    }

    public int getBlockRuntimeId(int x, int y, int z, int layer) {
        final var tmp = this.getChunk(x >> 4, z >> 4, false);
        if (tmp == null) {
            return Integer.MIN_VALUE;
        }
        return tmp.getBlockState(x & 0x0f, ensureY(y), z & 0x0f, layer).blockStateHash();
    }

    public Set<Block> getBlockAround(Vector3 pos) {
        Set<Block> around = new HashSet<>();
        Block block = getBlock(pos);
        for (BlockFace face : BlockFace.getValues()) {
            Block side = block.getSideAtLayer(0, face);
            around.add(side);
        }
        return around;
    }

    public Block getTickCachedBlock(Vector3 pos) {
        return getTickCachedBlock(pos, 0);
    }

    public Block getTickCachedBlock(Vector3 pos, int layer) {
        return this.getTickCachedBlock(pos.getFloorX(), pos.getFloorY(), pos.getFloorZ(), layer);
    }

    public Block getTickCachedBlock(Vector3 pos, boolean load) {
        return getTickCachedBlock(pos, 0, load);
    }

    public Block getTickCachedBlock(Vector3 pos, int layer, boolean load) {
        return this.getTickCachedBlock(pos.getFloorX(), pos.getFloorY(), pos.getFloorZ(), layer, load);
    }

    public Block getTickCachedBlock(int x, int y, int z) {
        return getTickCachedBlock(x, y, z, 0);
    }

    public Block getTickCachedBlock(int x, int y, int z, int layer) {
        return getTickCachedBlock(x, y, z, layer, true);
    }

    public Block getTickCachedBlock(int x, int y, int z, boolean load) {
        return getTickCachedBlock(x, y, z, 0, load);
    }

    public Block getTickCachedBlock(int x, int y, int z, int layer, boolean load) {
        // Deliberately not computeIfAbsent: this runs for every block an entity touches every tick,
        // and the two capturing lambdas plus the boxed chunk key cost 672 bytes of garbage per
        // player-sized hitbox scan. The get-then-putIfAbsent shape below allocates nothing on the
        // hit path and keeps the same one-Block-per-position-per-tick guarantee.
        final long chunkKey = Level.chunkHash(x >> 4, z >> 4);

        TickCachedBlockStore store = tickCachedBlocks.get(chunkKey);
        if (store == null) {
            TickCachedBlockStore created = new SimpleTickCachedBlockStore(this);
            TickCachedBlockStore previous = tickCachedBlocks.putIfAbsent(chunkKey, created);
            store = previous != null ? previous : created;
        }

        Block cached = store.getFromCachedStore(x, y, z, layer);
        if (cached != null) return cached;

        Block computed = getBlock(x, y, z, layer, load);
        if (computed == null) return null;
        return store.putIfAbsentInCachedStore(computed, x, y, z, layer);
    }

    public Block getBlock(Vector3 pos) {
        return getBlock(pos, 0);
    }

    public Block getBlock(Vector3 pos, int layer) {
        return this.getBlock(pos.getFloorX(), pos.getFloorY(), pos.getFloorZ(), layer);
    }

    public Block getBlock(Vector3 pos, boolean load) {
        return getBlock(pos, 0, load);
    }

    public Block getBlock(Vector3 pos, int layer, boolean load) {
        return this.getBlock(pos.getFloorX(), pos.getFloorY(), pos.getFloorZ(), layer, load);
    }

    public Block getBlock(int x, int y, int z) {
        return getBlock(x, y, z, 0);
    }

    public Block getBlock(int x, int y, int z, int layer) {
        return getBlock(x, y, z, layer, true);
    }

    public Block getBlock(int x, int y, int z, boolean load) {
        return getBlock(x, y, z, 0, load);
    }

    public Block getBlock(int x, int y, int z, int layer, boolean load) {
        return Registries.BLOCK.get(getBlockState(x, y, z, layer, load), x, y, z, layer, this);
    }

    /**
     * Resolves the block state at a position without materialising a {@link Block}.
     * <p>
     * Every {@code Block} comes out of the registry's reflective constructor, so on scans where most
     * positions turn out to be air - entity collision boxes above all - reading the state first and
     * only building the block for the few non-air hits removes nearly all of that allocation.
     *
     * @return the state, or {@link BlockAir#STATE} when the position is out of range or its chunk is
     * not available, which is what {@link #getBlock(int, int, int, int, boolean)} resolves to there
     */
    public BlockState getBlockState(int x, int y, int z, int layer, boolean load) {
        if (!isYInRange(y)) {
            return BlockAir.STATE;
        }
        int cx = x >> 4;
        int cz = z >> 4;
        IChunk chunk = load ? getChunk(cx, cz) : getChunkIfLoaded(cx, cz);
        if (chunk == null) {
            return BlockAir.STATE;
        }
        if (chunk instanceof Chunk concreteChunk && concreteChunk.getGenerationState().isActive()) {
            return new UnsafeChunk(concreteChunk).getBlockState(x & 0xF, y, z & 0xF, layer);
        }
        return chunk.getBlockState(x & 0xF, y, z & 0xF, layer);
    }

    public String getBlockIdAt(int x, int y, int z) {
        return getBlockIdAt(x, y, z, 0);
    }

    public String getBlockIdAt(int x, int y, int z, int layer) {
        return this.getChunk(x >> 4, z >> 4, true).getBlockState(x & 0x0f, ensureY(y), z & 0x0f, layer).getIdentifier();
    }

    public void updateAllLight(Vector3 pos) {
        this.updateBlockSkyLight((int) pos.x, (int) pos.y, (int) pos.z);
        this.addBlockLightUpdate((int) pos.x, (int) pos.y, (int) pos.z);
    }

    private int getRuntimeDirectSkyStart(IChunk chunk, int localX, int localZ) {
        if (!isOverWorld() || !(chunk instanceof Chunk concreteChunk) || !concreteChunk.isLightingReady()) {
            return Integer.MIN_VALUE;
        }

        return getDirectSkyStartY(chunk, localX, localZ);
    }

    private void queueRuntimeLightingUpdate(IChunk chunk, int x, int y, int z, int layer, BlockState oldState, BlockState newState, int oldSkyStart) {
        if (!(chunk instanceof Chunk concreteChunk) || !concreteChunk.isLightingReady()) return;
        if (layer != 0 && layer != 1) return;

        int localX = x & 0x0f;
        int localZ = z & 0x0f;

        /*
         * The chunk already contains the new state.
         *
         * Reconstruct the old two-layer cell by replacing only the layer
         * changed by this transaction.
         */
        BlockState currentLayer0 = chunk.getBlockState(localX, y, localZ, 0);
        BlockState currentLayer1 = chunk.getBlockState(localX, y, localZ, 1);
        BlockState oldLayer0 = layer == 0 ? oldState : currentLayer0;
        BlockState oldLayer1 = layer == 1 ? oldState : currentLayer1;
        BlockState newLayer0 = layer == 0 ? newState : currentLayer0;
        BlockState newLayer1 = layer == 1 ? newState : currentLayer1;

        int oldPacked0 = BlockLightProperties.packed(oldLayer0);
        int oldPacked1 = BlockLightProperties.packed(oldLayer1);
        int newPacked0 = BlockLightProperties.packed(newLayer0);
        int newPacked1 = BlockLightProperties.packed(newLayer1);
        int oldBlockLight = Math.max(BlockLightProperties.lightLevel(oldPacked0), BlockLightProperties.lightLevel(oldPacked1));
        int newBlockLight = Math.max(BlockLightProperties.lightLevel(newPacked0), BlockLightProperties.lightLevel(newPacked1));
        int oldFilter = Math.max(BlockLightProperties.lightFilter(oldPacked0), BlockLightProperties.lightFilter(oldPacked1));
        int newFilter = Math.max(BlockLightProperties.lightFilter(newPacked0), BlockLightProperties.lightFilter(newPacked1));
        Int2ObjectOpenHashMap<List<SubChunkLightUpdate>> updatesBySection = new Int2ObjectOpenHashMap<>();

        /*
         * BLOCK channel.
         */
        if (oldBlockLight != newBlockLight || oldFilter != newFilter) {
            addRuntimeLightingUpdate(updatesBySection, y >> 4, SubChunkLightUpdate.block(localX, y & 0x0f, localZ, oldBlockLight, newBlockLight, oldFilter, newFilter));
        }

        /*
         * Nether and End have no Overworld-style direct sky source field.
         *
         * Their heightmap still needed the update above, but there is no SKY
         * transaction to enqueue.
         */
        if (isOverWorld() && oldSkyStart != Integer.MIN_VALUE) {

            int newSkyStart = getDirectSkyStartY(chunk, localX, localZ);
            int minHeight = getDimensionData().getMinHeight();
            int maxHeight = getDimensionData().getMaxHeight();

            /*
             * Only cells between the old and new direct-sky boundaries
             * changed source state.
             *
             * Example closing a roof:
             *
             * oldSkyStart = 70
             * newSkyStart = 85
             *
             * y 70..84:
             *
             *     15 -> 0
             */
            int changedStart = Math.max(minHeight, Math.min(oldSkyStart, newSkyStart));
            int changedEnd = Math.min(maxHeight, Math.max(oldSkyStart, newSkyStart) - 1);
            boolean changedCellQueued = false;

            if (changedStart <= changedEnd) {
                for (int blockY = changedStart; blockY <= changedEnd; blockY++) {

                    int oldDirectSky = blockY >= oldSkyStart ? 15 : 0;
                    int newDirectSky = blockY >= newSkyStart ? 15 : 0;
                    int oldSkyFilter;
                    int newSkyFilter;

                    if (blockY == y) {
                        oldSkyFilter = oldFilter;
                        newSkyFilter = newFilter;
                        changedCellQueued = true;
                    } else {
                        int currentFilter = getCombinedLightFilter(chunk, localX, blockY, localZ);
                        oldSkyFilter = currentFilter;
                        newSkyFilter = currentFilter;
                    }

                    addRuntimeLightingUpdate(updatesBySection, blockY >> 4,
                        SubChunkLightUpdate.sky(localX, blockY & 0x0f, localZ, oldDirectSky, newDirectSky, oldSkyFilter, newSkyFilter));
                }
            }

            /*
             * A block below the direct-sky boundary can change attenuation
             * without changing the heightmap at all.
             *
             * Example:
             *
             * cave air -> stone
             *
             * direct source:
             *     0 -> 0
             *
             * filter:
             *     0 -> 15
             *
             * It still requires a SKY removal/repropagation transaction.
             */
            if (!changedCellQueued && oldFilter != newFilter) {
                int oldDirectSky = y >= oldSkyStart ? 15 : 0;
                int newDirectSky = y >= newSkyStart ? 15 : 0;

                addRuntimeLightingUpdate(updatesBySection, y >> 4,
                        SubChunkLightUpdate.sky(localX, y & 0x0f, localZ, oldDirectSky, newDirectSky, oldFilter, newFilter));
            }
        }

        if (updatesBySection.isEmpty()) return;

        runtimeLightingManager.queueUpdates(chunk.getX(), chunk.getZ(), updatesBySection);
    }

    private static void addRuntimeLightingUpdate(Int2ObjectOpenHashMap<List<SubChunkLightUpdate>> updatesBySection, int sectionY, SubChunkLightUpdate update) {
        List<SubChunkLightUpdate> updates = updatesBySection.get(sectionY);

        if (updates == null) {
            updates = new ArrayList<>();
            updatesBySection.put(sectionY, updates);
        }

        updates.add(update);
    }

    private static int getCombinedLightFilter(IChunk chunk, int localX, int y, int localZ) {
        BlockState layer0 = chunk.getBlockState(localX, y, localZ, 0);
        BlockState layer1 = chunk.getBlockState(localX, y, localZ, 1);

        int filter0 = BlockLightProperties.lightFilter(BlockLightProperties.packed(layer0));
        int filter1 = BlockLightProperties.lightFilter(BlockLightProperties.packed(layer1));

        return Math.max(filter0, filter1);
    }

    private int getDirectSkyStartY(IChunk chunk, int localX, int localZ) {
        return chunk.getHeightMap(localX, localZ);
    }

    /**
     * Updates skylight for the entire vertical column at (x, z) by scanning from world top down,
     * setting values according to block transparency and attenuation, stopping at the first solid block.
     */
    public void updateBlockSkyLight(int x, int y, int z) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;

        IChunk chunk = getChunkIfLoaded(chunkX, chunkZ);

        if (chunk == null) return;

        int minY = getDimensionData().getMinHeight();
        int maxY = getDimensionData().getMaxHeight();
        int lcx = x & 0xF;
        int lcz = z & 0xF;
        UnsafeChunk unsafeChunk = chunk instanceof Chunk concreteChunk && concreteChunk.getGenerationState().isActive()
                ? new UnsafeChunk(concreteChunk) : null;
        int level = 15;

        int _y = maxY;
        for (; _y >= minY; _y--) {
            BlockState state = unsafeChunk == null
                    ? chunk.getBlockState(lcx, _y, lcz, 0)
                    : unsafeChunk.getBlockState(lcx, _y, lcz, 0);
            int packed = BlockLightProperties.packed(state);
            if (!BlockLightProperties.isTransparent(packed)) {
                level = 0;
            } else if (BlockLightProperties.diffusesSkyLight(packed)) {
                level--;
            } else {
                level -= BlockLightProperties.lightLevel(packed);
            }
            //if(_y != height && !block.canPassThrough() && block.up().canPassThrough()) addSkyLightUpdate(x, _y+1, z); ToDo: Light Spread
            if (level <= 0) {
                level = 0;
                break;
            }
            chunk.setBlockSkyLight(lcx, _y, lcz, level);
        }

        for (; _y >= minY; _y--) {
            chunk.setBlockSkyLight(lcx, _y, lcz, 0);
        }
    }

    /**
     * Returns the highest block skylight level available in the positions adjacent to the specified block coordinates.
     */
    public int getHighestAdjacentBlockSkyLight(int x, int y, int z) {
        int[] lightLevels = new int[]{
                getBlockSkyLightAt(x + 1, y, z),
                getBlockSkyLightAt(x - 1, y, z),
                getBlockSkyLightAt(x, y + 1, z),
                getBlockSkyLightAt(x, y - 1, z),
                getBlockSkyLightAt(x, y, z + 1),
                getBlockSkyLightAt(x, y, z - 1),
        };

        int maxValue = lightLevels[0];
        for (int i = 1; i < lightLevels.length; i++) {
            if (lightLevels[i] > maxValue) {
                maxValue = lightLevels[i];
            }
        }

        return maxValue;
    }

    public void updateBlockLight() {
        if (this.blockLightQueue.isEmpty()) {
            return;
        }
        Long2ObjectMap<IntOpenHashSet> pendingBlockLight = new Long2ObjectOpenHashMap<>(8);
        synchronized (this.blockLightQueue) {
            pendingBlockLight.putAll(this.blockLightQueue);
            this.blockLightQueue.clear();
        }

        try {
            LongArrayFIFOQueue lightPropagationQueue = new LongArrayFIFOQueue();
            LongArrayFIFOQueue lightRemovalQueue = new LongArrayFIFOQueue();
            IntArrayFIFOQueue lightRemovalLevel = new IntArrayFIFOQueue();
            LongOpenHashSet visited = new LongOpenHashSet();
            LongOpenHashSet removalVisited = new LongOpenHashSet();

            var iter = pendingBlockLight.long2ObjectEntrySet().iterator();
            while (iter.hasNext()) {
                var entry = iter.next();
                long index = entry.getLongKey();
                var blocks = entry.getValue();

                if (blocks == null || blocks.isEmpty()) continue;

                int chunkX = Level.getHashX(index);
                int chunkZ = Level.getHashZ(index);
                int bx = chunkX << 4;
                int bz = chunkZ << 4;
                var blockIter = blocks.intIterator();
                while (blockIter.hasNext()) {
                    int blockHash = blockIter.nextInt();
                    int hi = (byte) (blockHash >>> 16);
                    int y = ensureY((short) blockHash);
                    int x = (hi & 0xF) + bx;
                    int z = ((hi >> 4) & 0xF) + bz;
                    IChunk chunk = getChunk(x >> 4, z >> 4, false);
                    if (chunk != null) {
                        int lcx = x & 0xF;
                        int lcz = z & 0xF;
                        int oldLevel = chunk.getBlockLight(lcx, y, lcz);
                        int newLevel = BlockLightProperties.lightLevel(BlockLightProperties.packed(chunk.getBlockState(lcx, y, lcz)));
                        if (oldLevel != newLevel) {
                            this.setBlockLightAt(x, y, z, newLevel);
                            long blockPosHash = Hash.hashBlock(x, y, z);
                            if (newLevel < oldLevel) {
                                removalVisited.add(blockPosHash);
                                lightRemovalQueue.enqueue(blockPosHash);
                                lightRemovalLevel.enqueue(oldLevel);
                            } else {
                                visited.add(blockPosHash);
                                lightPropagationQueue.enqueue(blockPosHash);
                            }
                        }
                    }
                }
            }

            while (!lightRemovalQueue.isEmpty()) {
                long node = lightRemovalQueue.dequeueLong();
                int lightLevel = lightRemovalLevel.dequeueInt();
                int x = Hash.hashBlockX(node);
                int y = Hash.hashBlockY(node);
                int z = Hash.hashBlockZ(node);

                this.computeRemoveBlockLight(x - 1, y, z, lightLevel, lightRemovalQueue, lightRemovalLevel, lightPropagationQueue, removalVisited, visited);
                this.computeRemoveBlockLight(x + 1, y, z, lightLevel, lightRemovalQueue, lightRemovalLevel, lightPropagationQueue, removalVisited, visited);
                this.computeRemoveBlockLight(x, y - 1, z, lightLevel, lightRemovalQueue, lightRemovalLevel, lightPropagationQueue, removalVisited, visited);
                this.computeRemoveBlockLight(x, y + 1, z, lightLevel, lightRemovalQueue, lightRemovalLevel, lightPropagationQueue, removalVisited, visited);
                this.computeRemoveBlockLight(x, y, z - 1, lightLevel, lightRemovalQueue, lightRemovalLevel, lightPropagationQueue, removalVisited, visited);
                this.computeRemoveBlockLight(x, y, z + 1, lightLevel, lightRemovalQueue, lightRemovalLevel, lightPropagationQueue, removalVisited, visited);
            }

            while (!lightPropagationQueue.isEmpty()) {
                long node = lightPropagationQueue.dequeueLong();

                int x = Hash.hashBlockX(node);
                int y = Hash.hashBlockY(node);
                int z = Hash.hashBlockZ(node);
                int lightLevel = this.getBlockLightAt(x, y, z) - BlockLightProperties.lightFilter(BlockLightProperties.packed(getBlockStateAt(x, y, z)));

                if (lightLevel >= 1) {
                    this.computeSpreadBlockLight(x - 1, y, z, lightLevel, lightPropagationQueue, visited);
                    this.computeSpreadBlockLight(x + 1, y, z, lightLevel, lightPropagationQueue, visited);
                    this.computeSpreadBlockLight(x, y - 1, z, lightLevel, lightPropagationQueue, visited);
                    this.computeSpreadBlockLight(x, y + 1, z, lightLevel, lightPropagationQueue, visited);
                    this.computeSpreadBlockLight(x, y, z - 1, lightLevel, lightPropagationQueue, visited);
                    this.computeSpreadBlockLight(x, y, z + 1, lightLevel, lightPropagationQueue, visited);
                }
            }
        } catch (Throwable e) {
            log.error("Error while updating block light", e);
            e.printStackTrace();
        }
    }

    private void computeRemoveBlockLight(int x, int y, int z, int currentLight, LongArrayFIFOQueue queue,
                                         IntArrayFIFOQueue levelQueue, LongArrayFIFOQueue spreadQueue,
                                         LongOpenHashSet visited, LongOpenHashSet spreadVisited) {
        int current = this.getBlockLightAt(x, y, z);
        long index = Hash.hashBlock(x, y, z);
        if (current != 0 && current < currentLight) {
            this.setBlockLightAt(x, y, z, 0);
            if (current > 1) {
                if (visited.add(index)) {
                    queue.enqueue(index);
                    levelQueue.enqueue(current);
                }
            }
        } else if (current >= currentLight) {
            if (spreadVisited.add(index)) {
                spreadQueue.enqueue(index);
            }
        }
    }

    private void computeSpreadBlockLight(int x, int y, int z, int currentLight, LongArrayFIFOQueue queue,
                                         LongOpenHashSet visited) {
        int current = this.getBlockLightAt(x, y, z);
        long index = Hash.hashBlock(x, y, z);

        if (current < currentLight - 1) {
            this.setBlockLightAt(x, y, z, currentLight);

            if (visited.add(index)) {
                if (currentLight > 1) {
                    queue.enqueue(index);
                }
            }
        }
    }

    public void addBlockLightUpdate(int x, int y, int z) {
        long index = chunkHash(x >> 4, z >> 4);
        synchronized (blockLightQueue) {
            IntOpenHashSet blockSet = blockLightQueue.get(index);
            if (blockSet == null) {
                blockSet = new IntOpenHashSet();
                blockLightQueue.put(index, blockSet);
            }
            blockSet.add(Level.localBlockHash(x, y, z, this));
        }
    }

    public boolean setBlock(Vector3 pos, Block block) {
        return setBlock(pos, 0, block);
    }

    public boolean setBlock(Vector3 pos, int layer, Block block) {
        return this.setBlock(pos, layer, block, false);
    }

    public boolean setBlock(Vector3 pos, Block block, boolean direct) {
        return this.setBlock(pos, 0, block, direct);
    }

    public boolean setBlock(Vector3 pos, int layer, Block block, boolean direct) {
        return this.setBlock(pos, layer, block, direct, true);
    }

    public boolean setBlock(Vector3 pos, Block block, boolean direct, boolean update) {
        return setBlock(pos, 0, block, direct, update);
    }

    public boolean setBlock(Vector3 pos, int layer, Block block, boolean direct, boolean update) {
        return setBlock(pos.getFloorX(), pos.getFloorY(), pos.getFloorZ(), layer, block, direct, update);
    }

    public boolean setBlock(int x, int y, int z, Block block, boolean direct, boolean update) {
        return setBlock(x, y, z, 0, block, direct, update);
    }

    /**
     * Sets a block at the specified position and determines whether to immediately synchronize changes to clients or perform block update tick.
     *
     * @param x      The x-coordinate of the block.
     * @param y      The y-coordinate of the block. Must be within the valid range.
     * @param z      The z-coordinate of the block.
     * @param layer  The block layer to set, used for handling layered blocks like water (e.g., blocks beneath water).
     * @param block  The block to be set.
     * @param direct Whether to immediately synchronize changes to clients
     * @param update Whether to perform update on block, such as lighting, event, cause around update etc.
     * @return True if the block was successfully set, otherwise false.
     */
    public boolean setBlock(int x, int y, int z, int layer, Block block, boolean direct, boolean update) {
        if (!isYInRange(y) || layer < 0 || layer > this.requireProvider().getMaximumLayer()) return false;

        BlockState state = block.getBlockState();
        IChunk chunk = this.getChunk(x >> 4, z >> 4, true);
        int oldSkyStart = getRuntimeDirectSkyStart(chunk, x & 0x0f, z & 0x0f);
        BlockState statePrevious = chunk.getAndSetBlockState(x & 0x0f, y, z & 0x0f, state, layer);

        if (state == statePrevious) return false;

        block.x = x;
        block.y = y;
        block.z = z;
        block.level = this;
        block.layer = layer;

        Block blockPrevious = statePrevious.toBlock();
        blockPrevious.x = x;
        blockPrevious.y = y;
        blockPrevious.z = z;
        blockPrevious.level = this;
        blockPrevious.layer = layer;

        if (!BlockChangeEvent.getHandlers().isEmpty()) {
            this.server.getPluginManager().callEvent(new BlockChangeEvent(block, blockPrevious));
        }

        if (layer == 0) {
            this.villageManager.onBlockChange(blockPrevious, block);
        }

        int cx = x >> 4;
        int cz = z >> 4;
        long index = Level.chunkHash(cx, cz);

        if (direct) {
            Player[] chunkPlayers = this.getChunkPlayerArray(cx, cz);
            if (isAntiXrayEnabled() && block.isTransparent()) {
                this.sendBlocks(chunkPlayers, new Vector3[]{block.add(-1), block.add(1), block.add(0, -1), block.add(0, 1), block.add(0, 0, 1), block.add(0, 0, -1)}, UpdateBlockPacket.FLAG_ALL_PRIORITY);
            }
            this.sendBlocks(chunkPlayers, new Block[]{block}, UpdateBlockPacket.FLAG_ALL_PRIORITY, block.layer);
            if (blockPrevious instanceof CustomBlock && block.isAir()) { //hack: For some reason, we have to send the same packet twice if the previous block was custom and the new block is air.
                this.sendBlocks(chunkPlayers, new Block[]{block}, UpdateBlockPacket.FLAG_ALL_PRIORITY, block.layer);
            }
        } else {
            addBlockChange(index, x, y, z, layer);
        }

        if (update) {
            queueRuntimeLightingUpdate(chunk, x, y, z, layer, statePrevious, state, oldSkyStart);

            BlockUpdateEvent ev = null;
            if (!BlockUpdateEvent.getHandlers().isEmpty()) {
                ev = new BlockUpdateEvent(block);
                this.server.getPluginManager().callEvent(ev);
            }
            if (ev == null || !ev.isCancelled()) {
                if (!this.entities.isEmpty()) {
                    for (Entity entity : this.fastNearbyEntities(new SimpleAxisAlignedBB(x - 1, y - 1, z - 1, x + 1, y + 1, z + 1))) {
                        entity.scheduleUpdate();
                    }
                }

                if (ev != null) {
                    block = ev.getBlock();
                }
                block.onUpdate(BLOCK_UPDATE_NORMAL);
                block.getLevelBlockAtLayer(layer == 0 ? 1 : 0).onUpdate(BLOCK_UPDATE_NORMAL);
                this.updateAround(x, y, z);

                if (block.hasComparatorInputOverride()) {
                    this.updateComparatorOutputLevel(block);
                }
            }
        }

        blockPrevious.afterRemoval(block, update);

        if (layer == 0 && !(block instanceof BlockLiquid) && !(blockPrevious instanceof BlockLiquid)
                && chunk.getBlockState(x & 0xF, y, z & 0xF, 1) != BlockAir.STATE) {
            BlockLiquid.normalizeWaterloggedLayer(this, x, y, z);
        }

        CustomBlockDefinition def = block.getCustomDefinition();
        if (def != null && def.tickSettings() != null) {
            BlockTickSettings tick = def.tickSettings();
            int min = tick.minTicks();
            int max = tick.maxTicks();

            if (min <= max) {
                int delay = (min == max) ? max : ThreadLocalRandom.current().nextInt(min, max + 1);
                block.getLevel().scheduleUpdate(block, delay);
            } else {
                log.error("Invalid tick range for block '{}': min {} > max {}", block.getId(), min, max);
            }
        }
        return true;
    }

    public void breakBlock(Block block) {
        if (block.isValid() && block.level == this) {
            this.setBlock(block, Block.get(Block.AIR));
            Position position = block.add(0.5, 0.5, 0.5);
            this.addParticle(new DestroyBlockParticle(position, block));
            this.getVibrationManager().callVibrationEvent(new VibrationEvent(null, position, VibrationType.BLOCK_DESTROY));
        }
    }

    /**
     * Recomputes the states blocks derive from their surroundings in the chunks that were loaded
     * since the last tick. Worlds written before those states existed hold the default in their
     * place, which leaves stairs, fences, panes and walls unconnected until something else happens
     * to update them.
     */
    private void deriveLegacyChunkStates() {
        final long[] pending;
        final long[] retries;
        synchronized (this.legacyStateChunks) {
            if (this.legacyStateChunks.isEmpty() && this.legacyStateRetries.isEmpty()) {
                return;
            }
            pending = this.legacyStateChunks.toLongArray();
            retries = this.legacyStateRetries.toLongArray();
            this.legacyStateChunks.clear();
            this.legacyStateRetries.clear();
        }

        for (long hash : retries) {
            this.deriveChunkStates(getHashX(hash), getHashZ(hash));
        }

        for (long hash : pending) {
            final int chunkX = getHashX(hash);
            final int chunkZ = getHashZ(hash);
            // a neighbour that was waiting on this chunk can be finished now, so it is retried too
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    this.deriveChunkStates(chunkX + dx, chunkZ + dz);
                }
            }
        }
    }

    private void deriveChunkStates(int chunkX, int chunkZ) {
        final LevelProvider provider = this.getProvider();
        if (provider == null) {
            return;
        }
        final long hash = chunkHash(chunkX, chunkZ);
        final IChunk chunk = provider.getLoadedChunk(hash);
        if (chunk == null) {
            return;
        }
        if (chunk instanceof Chunk generated) {
            final Boolean legacy = generated.tryHasLegacyStates();
            if (legacy == null) {
                synchronized (this.legacyStateChunks) {
                    this.legacyStateRetries.add(hash);
                }
                return;
            }
            if (!legacy) {
                return;
            }
        } else if (!chunk.hasLegacyStates()) {
            return;
        }
        // blocks on the chunk edge derive their state from the chunk next to it, so the chunk is
        // left alone until everything around it is there to read
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (provider.getLoadedChunk(chunkHash(chunkX + dx, chunkZ + dz)) == null) {
                    return;
                }
            }
        }
        chunk.markStatesUpgraded();

        final int baseX = chunkX << 4;
        final int baseZ = chunkZ << 4;
        for (ChunkSection section : chunk.getSections()) {
            if (section == null || section.isEmpty()
                    || !section.blockLayer()[0].anyInPalette(state -> state.toBlock() instanceof StateDeriving)) {
                continue;
            }
            final int baseY = section.y() << 4;
            for (int x = 0; x < 16; x++) {
                for (int y = 0; y < 16; y++) {
                    for (int z = 0; z < 16; z++) {
                        if (!(section.getBlockState(x, y, z, 0).toBlock() instanceof StateDeriving deriving)) {
                            continue;
                        }
                        final Block block = (Block) deriving;
                        block.x = baseX + x;
                        block.y = baseY + y;
                        block.z = baseZ + z;
                        block.level = this;
                        block.layer = 0;
                        if (deriving.autoConfigureState()) {
                            // no neighbour update: the state was only ever wrong on disk, but the
                            // players holding the chunk already got the wrong one and need the fix
                            this.setBlock(block.getFloorX(), block.getFloorY(), block.getFloorZ(), 0, block, true, false);
                        }
                    }
                }
            }
        }
    }

    private void addBlockChange(int x, int y, int z, int layer) {
        long index = Level.chunkHash(x >> 4, z >> 4);
        addBlockChange(index, x, y, z, layer);
    }

    private void addBlockChange(long index, int x, int y, int z, int layer) {
        synchronized (changedBlocks) {
            SoftReference<Int2ObjectOpenHashMap<Object>> current = changedBlocks.computeIfAbsent(index, k -> new SoftReference<>(new Int2ObjectOpenHashMap<>()));
            var currentMap = current.get();
            if (currentMap != changeBlocksFullMap && currentMap != null) {
                if (currentMap.size() > MAX_BLOCK_CACHE) {
                    this.changedBlocks.put(index, new SoftReference<>(changeBlocksFullMap));
                } else {
                    currentMap.put(Level.localBlockHash(x, y, z, layer, this), changeBlocksPresent);
                }
            }
        }
    }

    public void dropItem(Vector3 source, Item item) {
        this.dropItem(source, item, null);
    }

    public void dropItem(Vector3 source, Item item, Vector3 motion) {
        this.dropItem(source, item, motion, 10);
    }

    public void dropItem(Vector3 source, Item item, Vector3 motion, int delay) {
        this.dropItem(source, item, motion, false, delay);
    }

    public void dropItem(Vector3 source, Item item, Vector3 motion, boolean dropAround, int delay) {
        if (!gameplaySettings.enableItemDrops()) {
            return;
        }
        if (item.isNull()) {
            return;
        }

        for (Item stack : splitOversizedStack(item)) {
            Vector3 stackMotion = motion == null ? randomDropMotion(dropAround) : motion;
            EntityItem itemEntity = (EntityItem) Entity.createEntity(Entity.ITEM,
                    this.getChunk((int) source.getX() >> 4, (int) source.getZ() >> 4, true),
                    Entity.getDefaultNBT(source, stackMotion, new Random().nextFloat() * 360, 0)
                            .putShort("Health", (short) 5)
                            .putShort("Age", 0)
                            .putCompound("Item", ItemHelper.write(stack))
                            .putLong("OwnerID", -1L)
            );

            if (itemEntity != null) {
                itemEntity.setPickupDelay(delay);
                itemEntity.setShouldDespawn(stack.shouldDespawn());
                itemEntity.spawnToAll();
            }
        }
    }

    private static Vector3 randomDropMotion(boolean dropAround) {
        if (dropAround) {
            float f = ThreadLocalRandom.current().nextFloat() * 0.5f;
            float f1 = ThreadLocalRandom.current().nextFloat() * ((float) Math.PI * 2);

            return new Vector3(-MathHelper.sin(f1) * f, 0.20000000298023224, MathHelper.cos(f1) * f);
        }
        return new Vector3(ThreadLocalRandom.current().nextDouble() * 0.2 - 0.1, 0.2,
                ThreadLocalRandom.current().nextDouble() * 0.2 - 0.1);
    }

    /**
     * Splits a stack that holds more items than it is allowed to into several valid stacks, because the client
     * cannot handle item entities holding more than the maximum stack size and disconnects when it receives one.
     *
     * @return the resulting stacks, without any item loss
     */
    private static List<Item> splitOversizedStack(Item item) {
        int maxStackSize = item.getMaxStackSize();
        if (maxStackSize <= 0 || item.getCount() <= maxStackSize) {
            return Collections.singletonList(item);
        }

        int remaining = item.getCount();
        List<Item> stacks = new ArrayList<>((remaining + maxStackSize - 1) / maxStackSize);
        while (remaining > 0) {
            int count = Math.min(maxStackSize, remaining);
            Item stack = item.clone();
            stack.setCount(count);
            stacks.add(stack);
            remaining -= count;
        }
        return stacks;
    }

    public @Nullable EntityItem[] dropItemAndGetEntities(@NotNull Vector3 source, @NotNull Item item) {
        return this.dropItemAndGetEntities(source, item, null);
    }

    public @Nullable EntityItem[] dropItemAndGetEntities(@NotNull Vector3 source, @NotNull Item item, @Nullable Vector3 motion) {
        return this.dropItemAndGetEntities(source, item, motion, 10);
    }

    public @Nullable EntityItem[] dropItemAndGetEntities(@NotNull Vector3 source, @NotNull Item item, @Nullable Vector3 motion, int delay) {
        return this.dropItemAndGetEntities(source, item, motion, false, delay, -1L);
    }

    /**
     * Drops an item with a persistent owner ActorUniqueID.
     *
     * @param source drop position
     * @param item item to drop
     * @param motion initial motion, or {@code null} for default motion
     * @param delay pickup delay
     * @param ownerId owner ActorUniqueID
     * @return created item entities, or {@code null} when item drops are disabled
     */
    public @Nullable EntityItem[] dropItemAndGetEntities(@NotNull Vector3 source, @NotNull Item item, @Nullable Vector3 motion, int delay, long ownerId) {
        return this.dropItemAndGetEntities(source, item, motion, false, delay, ownerId);
    }

    /**
     * @return the dropped item entity, or the first one if the stack had to be split into several entities
     */
    public @Nullable EntityItem[] dropItemAndGetEntities(@NotNull Vector3 source, @NotNull Item item, @Nullable Vector3 motion, boolean dropAround, int delay) {
        return this.dropItemAndGetEntities(source, item, motion, dropAround, delay, -1L);
    }

    /**
     * Drops an item and returns all created item entities.
     *
     * @param source drop position
     * @param item item to drop
     * @param motion initial motion, or {@code null} for generated motion
     * @param dropAround whether generated motion should scatter the item
     * @param delay pickup delay
     * @param ownerId owner ActorUniqueID
     * @return created item entities, or {@code null} when item drops are disabled
     */
    public @Nullable EntityItem[] dropItemAndGetEntities(@NotNull Vector3 source, @NotNull Item item, @Nullable Vector3 motion, boolean dropAround, int delay, long ownerId) {
        if (!gameplaySettings.enableItemDrops()) {
            return null;
        }
        if (item.isNull()) {
            return null;
        }
        List<EntityItem> itemEntities = new ArrayList<>();
        for (Item stack : splitOversizedStack(item)) {
            Vector3 stackMotion = motion == null ? randomDropMotion(dropAround) : motion;
            CompoundTag itemTag = ItemHelper.write(stack);
            EntityItem itemEntity = (EntityItem) Entity.createEntity(Entity.ITEM,
                    this.getChunk((int) source.getX() >> 4, (int) source.getZ() >> 4, true),
                    new CompoundTag().putList("Pos", new ListTag<FloatTag>().add(new FloatTag(source.getX()))
                                    .add(new FloatTag(source.getY())).add(new FloatTag(source.getZ())))
                            .putList("Motion", new ListTag<FloatTag>().add(new FloatTag(stackMotion.x))
                                    .add(new FloatTag(stackMotion.y)).add(new FloatTag(stackMotion.z)))
                            .putList("Rotation", new ListTag<FloatTag>()
                                    .add(new FloatTag(ThreadLocalRandom.current().nextFloat() * 360))
                                    .add(new FloatTag(0)))
                            .putShort("Health", 5)
                            .putShort("Age", 0)
                            .putCompound("Item", itemTag)
                            .putLong("OwnerID", ownerId));

            if (itemEntity != null) {
                itemEntity.setPickupDelay(delay);
                itemEntity.setShouldDespawn(stack.shouldDespawn());
                itemEntity.spawnToAll();
                itemEntities.add(itemEntity);
            }
        }

        return itemEntities.toArray(EntityItem[]::new);
    }

    public Item useBreakOn(@NotNull Vector3 vector) {
        return this.useBreakOn(vector, null);
    }

    public Item useBreakOn(@NotNull Vector3 vector, @Nullable Item item) {
        return this.useBreakOn(vector, item, null);
    }

    public Item useBreakOn(@NotNull Vector3 vector, @Nullable Item item, @Nullable Player player) {
        return this.useBreakOn(vector, item, player, false);
    }

    public Item useBreakOn(@NotNull Vector3 vector, @Nullable Item item, @Nullable Player player, boolean createParticles) {
        return useBreakOn(vector, null, item, player, createParticles);
    }

    public Item useBreakOn(@NotNull Vector3 vector, @Nullable BlockFace face, @Nullable Item item, @Nullable Player player, boolean createParticles) {
        return useBreakOn(vector, face, item, player, createParticles, false);
    }

    public Item useBreakOn(@NotNull Vector3 vector, @Nullable BlockFace face, @Nullable Item item, @Nullable Player player, boolean createParticles, boolean immediateDestroy) {
        if (vector instanceof Block b) {
            return useBreakOn(b, b.layer, face, item, player, createParticles, immediateDestroy);
        } else {
            return useBreakOn(vector, 0, face, item, player, createParticles, immediateDestroy);
        }
    }

    public Item useBreakOn(@NotNull Vector3 vector, int layer, @Nullable BlockFace face, @Nullable Item item, @Nullable Player player, boolean createParticles, boolean immediateDestroy) {
        if (player != null && player.getGamemode() > 2) {
            return null;
        }

        Block target = this.getBlock(vector, layer);

        if (player != null && !target.isBlockChangeAllowed(player)) {
            return null;
        }

        Item[] drops;
        int dropExp = target.getDropExp();

        if (item == null) {
            item = Item.AIR;
        }

        if (!target.isBreakable(vector, layer, face, item, player)) {
            return null;
        }

        boolean isSilkTouch = target.isSilkTouch(vector, layer, face, item, player) ||
                (item.getEnchantment(Enchantment.ID_SILK_TOUCH) != null && item.applyEnchantments());

        if (player != null) {
            Item[] eventDrops;
            if (immediateDestroy || player.isCreative()) {
                eventDrops = Item.EMPTY_ARRAY;
            } else if (isSilkTouch && target.canSilkTouch()) {
                eventDrops = new Item[]{target.toItem()};
            } else {
                eventDrops = target.getDrops(item);
            }

            if (immediateDestroy) {
                drops = eventDrops;
            } else {
                if (!player.getAdventureSettings().get(AbilitiesIndex.MINE))
                    return null;

                // The purpose of using calculateBreakTimeNotInAir is to obtain the player's digging time on land. If the digging time is less
                // than this time, the player is considered cheating.
                double breakTime = target.calculateBreakTimeNotInAir(item, player);
                // For custom blocks, since users can freely set the mining time on the client side, it is inaccurate to use the mining time
                // calculated by the server hardness to determine whether it is a fastBreak.
                CustomBlockDefinition def = target.getCustomDefinition();
                if (def != null) {
                    var comp = def.nbt().getCompound("components");
                    if (comp.contains("minecraft:destructible_by_mining")) {
                        var clientBreakTime = comp.getCompound("minecraft:destructible_by_mining").getFloat("value");
                        breakTime = Math.min(breakTime, clientBreakTime);
                    }
                }
                if (player.isCreative() && breakTime > 0.15) {
                    breakTime = 0.15;
                }
                breakTime -= 0.15;
                //thisBreak-lastBreak < breakTime-1000ms = the player is hacker (fastBreak)
                boolean fastBreak = Long.sum(player.lastBreak, (long) (breakTime * 1000)) > Long.sum(System.currentTimeMillis(), 1000);
                BlockBreakEvent ev = new BlockBreakEvent(player, target, face, item, eventDrops, player.isCreative(), fastBreak);
                if (!player.isOp() && isInSpawnRadius(target)) {
                    ev.setCancelled();
                } else if (!ev.getInstaBreak() && ev.isFastBreak()) {
                    ev.setCancelled();
                }

                this.server.getPluginManager().callEvent(ev);
                if (ev.isCancelled()) {
                    return null;
                }

                if (!ev.getInstaBreak() && ev.isFastBreak()) {
                    return null;
                }

                player.lastBreak = System.currentTimeMillis();

                drops = ev.getDrops();
                dropExp = ev.getDropExp();
            }
        } else if (isSilkTouch) {
            drops = new Item[]{target.toItem()};
        } else {
            drops = target.getDrops(item);
        }

        Block above = this.getBlock(new Vector3(target.x, target.y + 1, target.z), 0);
        if (above != null) {
            if (above.getId().equals(BlockID.FIRE)) {
                this.setBlock(above, Block.get(BlockID.AIR), true);
            }
        }

        if (createParticles) {
            Map<Integer, Player> players = this.getChunkPlayers((int) target.x >> 4, (int) target.z >> 4);
            if (player != null && immediateDestroy) {
                players.remove(player.getLoaderId());
            }
            this.addParticle(new DestroyBlockParticle(target.add(0.5), target), players.values());
        }

        // Close BlockEntity before we check onBreak
        if (layer == 0) {
            BlockEntity blockEntity = this.getBlockEntity(target);
            if (blockEntity != null) {
                blockEntity.onBreak(isSilkTouch);
                blockEntity.close();

                this.updateComparatorOutputLevel(target);
            }
        }

        target.onBreak(item);

        this.getVibrationManager().callVibrationEvent(new VibrationEvent(player, target.add(0.5, 0.5, 0.5), VibrationType.BLOCK_DESTROY));

        item.useOn(target);
        if (item.isTool() && item.getDamage() >= item.getMaxDurability()) {
            if (player != null) {
                addSound(player, Sound.RANDOM_BREAK);
            }
            item = Item.AIR;
        }

        if (this.gameRules.getBoolean(GameRule.DO_TILE_DROPS)) {
            if (!isSilkTouch && (player != null && ((player.isSurvival() || player.isAdventure() || immediateDestroy))) && dropExp > 0) {
                this.dropExpOrb(vector.add(0.5, 0.5, 0.5), dropExp);
            }

            for (Item drop : drops) {
                if (drop.getCount() > 0) {
                    this.dropItem(vector.add(0.5, 0.5, 0.5), drop);
                }
            }
        }
        return item;
    }

    public void dropExpOrb(Vector3 source, int exp) {
        dropExpOrb(source, exp, null);
    }

    public void dropExpOrb(Vector3 source, int exp, Vector3 motion) {
        dropExpOrb(source, exp, motion, 10);
    }

    public void dropExpOrb(Vector3 source, int exp, Vector3 motion, int delay) {
        dropExpOrbAndGetEntities(source, exp, motion, delay);
    }

    public List<EntityXpOrb> dropExpOrbAndGetEntities(Vector3 source, int exp) {
        return dropExpOrbAndGetEntities(source, exp, null);
    }

    public List<EntityXpOrb> dropExpOrbAndGetEntities(Vector3 source, int exp, Vector3 motion) {
        return dropExpOrbAndGetEntities(source, exp, motion, 10);
    }

    public List<EntityXpOrb> dropExpOrbAndGetEntities(Vector3 source, int exp, Vector3 motion, int delay) {
        if (!gameplaySettings.enableXpOrbs()) {
            return Collections.emptyList();
        }
        Random rand = ThreadLocalRandom.current();
        List<Integer> drops = EntityXpOrb.splitIntoOrbSizes(exp);
        List<EntityXpOrb> entities = new ArrayList<>(drops.size());
        for (int split : drops) {
            CompoundTag nbt = Entity.getDefaultNBT(source, motion == null ? new Vector3(
                            (rand.nextDouble() * 0.2 - 0.1) * 2,
                            rand.nextDouble() * 0.4,
                            (rand.nextDouble() * 0.2 - 0.1) * 2) : motion,
                    rand.nextFloat() * 360f, 0);

            nbt.putShort("Age", 0);
            nbt.putInt("experience value", split); // Yes, BDS keep the field name with a space. We must keep to BDS map compatibility.

            EntityXpOrb entity = (EntityXpOrb) Entity.createEntity(Entity.XP_ORB, this.getChunk(source.getChunkX(), source.getChunkZ()), nbt);
            if (entity != null) {
                entities.add(entity);
                entity.spawnToAll();
            }
        }
        return entities;
    }

    public void resyncBlocksFor(@NotNull Player player, @NotNull Block... blocks) {
        if (blocks.length == 0) {
            return;
        }
        Map<BlockVector3, Block> unique = new LinkedHashMap<>();
        for (Block block : blocks) {
            unique.putIfAbsent(block.asBlockVector3(), block);
        }
        Player[] players = {player};
        Block[] layer0 = new Block[unique.size()];
        Block[] layer1 = new Block[unique.size()];
        int i = 0;
        for (Block block : unique.values()) {
            layer0[i] = getBlock(block);
            layer1[i] = block.getLevelBlockAtLayer(1);
            i++;
        }
        sendBlocks(players, layer0, UpdateBlockPacket.FLAG_ALL_PRIORITY);
        sendBlocks(players, layer1, UpdateBlockPacket.FLAG_ALL_PRIORITY, 1);
    }

    public Item useItemOn(Vector3 vector, Item item, BlockFace face, ItemUseInventoryTransaction data) {
        return this.useItemOn(vector, item, face, data, null);
    }

    public Item useItemOn(Vector3 vector, Item item, BlockFace face, ItemUseInventoryTransaction data, Player player) {
        return this.useItemOn(vector, item, face, data, player, true);
    }

    public Item useItemOn(Vector3 vector, Item item, BlockFace face, ItemUseInventoryTransaction data, Player player, boolean playSound) {
        Block target = this.getBlock(vector);
        Block block = replacesTarget(item, target) ? target : (target.getSnowloggingLevel() > 0 && item.getBlock() instanceof BlockSnowLayer ? target : target.getSide(face));

        float fx = data.getClickPosition().getX();
        float fy = data.getClickPosition().getY();
        float fz = data.getClickPosition().getZ();

        if (item.getBlock() instanceof BlockScaffolding && face == BlockFace.UP && block.getId().equals(BlockID.SCAFFOLDING)) {
            while (block instanceof BlockScaffolding) {
                block = block.up();
            }
        }
        //handle height limit
        if (!isYInRange((int) block.y)) {
            return null;
        }
        //handle height limit in nether
        if (block.y > 127 && this.getDimension() == DIMENSION_NETHER) {
            return null;
        }

        if (target.isAir()) {
            return null;
        }

        boolean isInteractionTrigger = data.getTriggerType() == ItemUseTriggerType.PLAYER_INPUT;

        if (player == null) {
            if (!target.isAir() && target.canBeActivated() && target.onActivate(item, null, face, fx, fy, fz)) {
                if (item.isTool() && item.getDamage() >= item.getMaxDurability()) {
                    item = Item.AIR;
                }
                return item;
            }
        } else {
            PlayerInteractEvent ev = new PlayerInteractEvent(player, item, target, face, target.isAir() ? Action.RIGHT_CLICK_AIR : (isInteractionTrigger ? Action.RIGHT_CLICK_BLOCK : Action.RIGHT_HOLD_BLOCK));
            if (player.getGamemode() > 2 || (!player.isOp() && isInSpawnRadius(target))) {
                ev.setCancelled();
            }
            this.server.getPluginManager().callEvent(ev);
            if (isInteractionTrigger) {
                new PlayerHandle(player).setInteract();
            }

            if (!ev.isCancelled()) {
                target.onTouch(vector, item, face, fx, fy, fz, player, ev.getAction());
                boolean throttledFertilizer = item.isFertilizer() && !player.isFertilizerCoolDownEnd();
                if (!throttledFertilizer && (ev.getAction() == Action.RIGHT_CLICK_BLOCK || ev.getAction() == Action.RIGHT_HOLD_BLOCK) && target.canBeActivated() && target.onActivate(item, player, face, fx, fy, fz)) {
                    if (item.isFertilizer()) {
                        player.resetFertilizerCoolDown();
                    }
                    if (item.isTool() && item.getDamage() >= item.getMaxDurability()) {
                        addSound(player, Sound.RANDOM_BREAK);
                        item = Item.AIR;
                    }
                    boolean placesBlock = item.canBePlaced() || item.getBlockPlacerTargetBlock() != null;
                    if (placesBlock && block.canBeReplaced() && data.getClientInteractPrediction() == ItemUsePredictedResult.SUCCESS) {
                        resyncBlocksFor(player, block);
                    }
                    return item;
                }

                if (item.canBeActivated() && item.onActivate(this, player, block, target, face, fx, fy, fz)) {
                    if (item.getCount() <= 0) {
                        item = Item.AIR;
                        return item;
                    }
                }
            } else {
                return null;
            }
        }

        if (data.getClientInteractPrediction() == ItemUsePredictedResult.SUCCESS || isPlacementFiltered(item)) {
            return placeBlock(item, face, fx, fy, fz, player, playSound, block, target);
        }
        return item;
    }

    /**
     * Clients predict a pack block's placement filter as failing where the dedicated server, which decides
     * by the filter itself, places the block. Such placements are left to the filter.
     */
    private static boolean isPlacementFiltered(Item item) {
        return item.canBePlaced() && item.getBlock() instanceof BlockDataDriven dataDriven && dataDriven.hasPlacementFilter();
    }

    /**
     * A liquid-clipped item treats liquid as a surface, so it places on top of the liquid instead of into it.
     */
    private static boolean replacesTarget(Item item, Block target) {
        return target.canBeReplaced() && !(target instanceof BlockLiquid && item.isLiquidClipped());
    }

    private Block beforePlaceBlock(Item item, BlockFace face, Block block, Block target) {
        Block hand;

        if (item.canBePlaced()) {
            hand = item.getBlock();
            hand.position(block);
        } else {
            Block blockToPlace = item.getBlockPlacerTargetBlock();
            if (blockToPlace == null) return null;
            List<String> useOn = item.getCustomDefinition().getBlockPlacerData().useOn();
            if (!useOn.isEmpty() && !useOn.contains(target.getId())) return null;
            hand = blockToPlace;
            hand.position(block);
        }

        // Check for valid placement conditions
        if (!(block.canBeReplaced() ||
                (block.getSnowloggingLevel() > 0 && hand instanceof BlockSnowLayer) ||
                (hand instanceof BlockSlab && hand.getId().equals(block.getId())) ||
                hand instanceof BlockCandle)) {
            return null;
        }

        // To place the ladder, we should set the direction of the hand in advance so that the calculation of whether it
        // collides with the entity can be accurate.
        if (hand instanceof BlockLadder) {
            if (target instanceof BlockLadder) {
                hand.setPropertyValue(CommonBlockProperties.FACING_DIRECTION, face.getOpposite().getIndex());
            } else {
                hand.setPropertyValue(CommonBlockProperties.FACING_DIRECTION, face.getIndex());
            }
        }

        // cause bug (eg: frog_spawn) (and I don't know what this is for)
        if (!(hand instanceof BlockFrogSpawn) && replacesTarget(item, target)) {
            block = target;
            hand.position(block);
        }

        return hand;
    }

    @Nullable
    private Item placeBlock(Item item, BlockFace face, float fx, float fy, float fz, Player player, boolean playSound, Block block, Block target) {
        final Block hand = beforePlaceBlock(item, face, block, target);
        if (hand == null) return null;
        if (!(hand instanceof BlockSlab) && !hand.canPassThrough() && hand.getBoundingBox() != null
                && this.isBlockPlacementObstructed(hand.getBoundingBox(), player)) {
            return null;
        }

        if (player != null) {
            BlockPlaceEvent event = new BlockPlaceEvent(player, hand, block, target, item);
            if (!block.isBlockPlacementAllowed(player, item, target)) {
                event.setCancelled();
            }
            if (!player.isOp() && isInSpawnRadius(target)) {
                event.setCancelled();
            }

            this.server.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                return null;
            }
        }

        if (hand.getWaterloggingLevel() == 0 && hand.canBeFlowedInto() && (block instanceof BlockLiquid || block.getLevelBlockAtLayer(1) instanceof BlockLiquid)) {
            return null;
        }

        if ((block instanceof BlockLiquid) && ((BlockLiquid) block).usesWaterLogging()) {
            this.setBlock(block, 1, block, false, false);
            this.setBlock(block, 0, Block.get(BlockID.AIR), false, false);
            this.scheduleUpdate(block, 1);
        }

        if (!hand.place(item, block, target, face, fx, fy, fz, player)) {
            this.setBlock(block, 0, block, true, false);
            this.setBlock(block, 1, Block.get(BlockID.AIR), true, false);
            return null;
        }

        if (player != null) {
            if (!player.isCreative()) {
                item.setCount(item.getCount() - 1);
            }
        }

        if (playSound) {
            this.addLevelSoundEvent(hand, SoundEvent.PLACE, hand.getRuntimeId());
        }

        if (item.getCount() <= 0) {
            item = Item.AIR;
        }

        this.getVibrationManager().callVibrationEvent(new VibrationEvent(player, block.add(0.5, 0.5, 0.5), VibrationType.BLOCK_PLACE));
        return item;
    }

    public boolean isInSpawnRadius(Vector3 vector3) {
        int distance = this.server.getSettings().gameplaySettings().spawnProtection();
        if (distance > -1) {
            Vector2 t = new Vector2(vector3.x, vector3.z);
            Vector2 s = new Vector2(this.getSpawnLocation().x, this.getSpawnLocation().z);
            return t.distance(s) <= distance;
        }
        return false;
    }

    public Entity getEntity(long entityId) {
        return this.entities.containsKey(entityId) ? this.entities.get(entityId) : null;
    }

    /**
     * Returns a loaded entity by persistent ActorUniqueID.
     *
     * @param uniqueId actor unique ID
     * @return matching entity, or {@code null} when not loaded
     */
    public Entity getEntityByUniqueId(long uniqueId) {
        return this.entitiesByUniqueId.get(uniqueId);
    }

    /**
     * Restores or queues a persisted actor riding link.
     *
     * @param vehicle vehicle entity
     * @param passengerUniqueId passenger ActorUniqueID
     * @param linkId persisted link index
     */
    public void queueActorLink(Entity vehicle, long passengerUniqueId, int linkId) {
        if (vehicle == null || vehicle.closed) return;
        if (passengerUniqueId == 0 || passengerUniqueId == vehicle.uniqueIdLong()) return;
        if (linkId < 0) return;

        Entity passenger = this.entitiesByUniqueId.get(passengerUniqueId);
        if (passenger != null) {
            vehicle.restoreActorLink(passenger, linkId);
            return;
        }

        PendingActorLink pendingLink = new PendingActorLink(vehicle.uniqueIdLong(), linkId);

        this.pendingActorLinks.compute(
                passengerUniqueId,
                (ignored, queue) -> {
                    if (queue == null) queue = new ConcurrentLinkedQueue<>();
                    queue.add(pendingLink);
                    return queue;
                }
        );

        passenger = this.entitiesByUniqueId.get(passengerUniqueId);
        if (passenger != null) resolvePendingActorLinks(passenger);
    }

    private void resolvePendingActorLinks(Entity passenger) {
        if (passenger == null || passenger.closed) return;

        long passengerUniqueId = passenger.uniqueIdLong();
        if (passengerUniqueId == 0) return;

        ConcurrentLinkedQueue<PendingActorLink> pending = this.pendingActorLinks.remove(passengerUniqueId);

        if (pending == null) return;

        PendingActorLink link;
        while ((link = pending.poll()) != null) {
            Entity vehicle = this.entitiesByUniqueId.get(link.vehicleUniqueId());
            if (vehicle == null || vehicle.closed || vehicle == passenger) continue;

            vehicle.restoreActorLink(passenger, link.linkId());
        }
    }

    private void removePendingActorLinksForVehicle(long vehicleUniqueId) {
        if (vehicleUniqueId == 0) return;

        for (Map.Entry<Long, ConcurrentLinkedQueue<PendingActorLink>> entry : this.pendingActorLinks.entrySet()) {
            ConcurrentLinkedQueue<PendingActorLink> queue = entry.getValue();
            queue.removeIf(link -> link.vehicleUniqueId() == vehicleUniqueId);
            if (queue.isEmpty()) this.pendingActorLinks.remove(entry.getKey(), queue);
        }
    }

    /**
     * Retrieves all entities currently in this level.
     * <p>
     * This method does not apply any filtering — it simply returns every entity loaded
     * in the world. If you want to filter by type, tags, distance, or location, use
     * {@link #getEntities(EntityQueryOptions)} with an {@link EntityQueryOptions} instance.
     *
     * <pre>
     * Example: Get all entities in the world {@code
     * Entity[] all = level.getEntities();
     * }
     * </pre>
     *
     * @return An array of all loaded entities in the level.
     */
    public Entity[] getEntities() {
        return entities.values().toArray(Entity.EMPTY_ARRAY);
    }

    /**
     * Retrieves a list of entities that match the given {@link EntityQueryOptions}.
     * <p>
     * This is the preferred method for spatial or attribute-based queries.
     * You can filter by:
     * <ul>
     *     <li>Exact location or radius</li>
     *     <li>Bounding box volume</li>
     *     <li>Entity class</li>
     *     <li>Name tag</li>
     *     <li>Tags (include/exclude)</li>
     *     <li>Custom predicates</li>
     * </ul>
     *
     * <pre>
     * Example: Find the closest zombie within 10 blocks {@code
     * List<Entity> result = level.getEntities(
     *     new EntityQueryOptions()
     *         .location(player)
     *         .maxDistance(10)
     *         .typeClass(Zombie.class)
     *         .closest(1)
     * );
     * Zombie zombie = result.isEmpty() ? null : (Zombie) result.get(0);
     * }
     * </pre>
     *
     * @param o The query options to apply.
     * @return A list of entities matching the filters.
     */
    public List<Entity> getEntities(EntityQueryOptions o) {
        return getEntities(o, new ArrayList<>(32));
    }

    /**
     * Retrieves all entities within a spherical radius of the given location.
     * <p>
     * This is a shorthand for a distance-based query and is equivalent to:
     * <pre>
     * getEntities(new EntityQueryOptions()
     *     .location(center)
     *     .maxDistance(radius)
     *     .loadChunks(loadChunks)
     * );
     * </pre>
     *
     * <pre>
     * Example: Get all entities within 5 blocks of a position {@code
     * List<Entity> nearby = level.getEntities(player, 5, false);
     * }
     * </pre>
     *
     * @param center     The center position for the search.
     * @param radius     The search radius in blocks.
     * @param loadChunks If true, loads chunks that are not already loaded.
     * @return A list of entities within the specified radius.
     */
    public List<Entity> getEntities(Vector3 center, double radius, boolean loadChunks) {
        return getEntities(new EntityQueryOptions()
                .location(center)
                .maxDistance(radius)
                .loadChunks(loadChunks));
    }

    /**
     * Retrieves entities matching the given {@link EntityQueryOptions},
     * writing results into the provided output list.
     *
     * <pre>
     * Example: Reuse an output list for performance {@code
     * List<Entity> buffer = new ArrayList<>();
     * EntityQueryOptions opts = new EntityQueryOptions()
     *     .location(player)
     *     .maxDistance(10);
     *
     * level.getEntities(opts, buffer);
     * for (Entity e : buffer) {
     *     // process entity
     * }
     * buffer.clear(); // ready for next query
     * }
     * </pre>
     *
     * @param o   The query options to apply.
     * @param out The list to store matching entities in.
     * @return The same list instance passed in {@code out}, now filled with results.
     */
    public List<Entity> getEntities(EntityQueryOptions o, List<Entity> out) {
        out.clear();

        if (o == null) {
            out.addAll(this.entities.values());
            return out;
        }

        boolean hasLocation = (o.location != null);
        boolean hasVolume = (hasLocation && o.volume != null);
        boolean hasRadius = (hasLocation && o.maxDistance != null);
        boolean exactLocationMatch = (hasLocation && o.exactLocationMatch);

        boolean needsLocation =
                (o.volume != null) ||
                        (o.maxDistance != null) ||
                        (o.minDistance != null) ||
                        (o.closest != null && o.closest > 0) ||
                        (o.farthest != null && o.farthest > 0);

        if (needsLocation && !hasLocation) {
            log.error("EntityQueryOptions requires location() when using volume, minDistance, maxDistance, closest, or farthest.");
            return out;
        }

        if (hasLocation
                && o.volume == null
                && o.maxDistance == null
                && o.minDistance == null
                && (o.closest == null || o.closest <= 0)
                && (o.farthest == null || o.farthest <= 0)
                && !exactLocationMatch) {
            exactLocationMatch = true;
        }

        boolean hasNonSpatialFilters =
                (o.tags != null && !o.tags.isEmpty()) ||
                        (o.excludeTags != null && !o.excludeTags.isEmpty()) ||
                        (o.typeClass != null) ||
                        (o.nameTagEquals != null) ||
                        (o.predicate != null) ||
                        (o.families != null && !o.families.isEmpty()) ||
                        (o.excludeFamilies != null && !o.excludeFamilies.isEmpty());

        if (exactLocationMatch) {
            int cx = NukkitMath.floorDouble(o.location.x * INV_CHUNK_SIZE);
            int cz = NukkitMath.floorDouble(o.location.z * INV_CHUNK_SIZE);

            Map<Long, Entity> map = this.getChunkEntities(cx, cz, o.loadChunks);
            if (map != null && !map.isEmpty()) {
                int lx = NukkitMath.floorDouble(o.location.x);
                int ly = NukkitMath.floorDouble(o.location.y);
                int lz = NukkitMath.floorDouble(o.location.z);

                for (Entity e : map.values()) {
                    if (e != null && e.getFloorX() == lx && e.getFloorY() == ly && e.getFloorZ() == lz) {
                        out.add(e);
                    }
                }
            }

            if (!out.isEmpty() && hasNonSpatialFilters) {
                EntityQueryUtils.filterNonSpatial(out, o);
            }
            EntityQueryUtils.applyOrderingAndLimits(out, o.location, o);
            return out;
        }

        if (!hasVolume && !hasRadius) {
            out.addAll(this.entities.values());

            if (hasLocation && (o.minDistance != null || o.maxDistance != null)) {
                EntityQueryUtils.filterByDistanceBand(out, o.location, o.minDistance, o.maxDistance);
            }

            if (!out.isEmpty() && hasNonSpatialFilters) {
                EntityQueryUtils.filterNonSpatial(out, o);
            }
            EntityQueryUtils.applyOrderingAndLimits(out, o.location, o);
            return out;
        }

        double startX, startZ, endX, endZ;
        if (hasVolume) {
            double vx = Math.max(0.0, o.volume.x);
            double vz = Math.max(0.0, o.volume.z);
            startX = o.location.x;
            endX = o.location.x + vx;
            startZ = o.location.z;
            endZ = o.location.z + vz;

            startX -= o.margin;
            endX += o.margin;
            startZ -= o.margin;
            endZ += o.margin;
        } else if (hasRadius) {
            double r = Math.max(0.0, o.maxDistance);
            double scanPad = Math.min(o.margin, r);
            startX = o.location.x - (r + scanPad);
            endX = o.location.x + (r + scanPad);
            startZ = o.location.z - (r + scanPad);
            endZ = o.location.z + (r + scanPad);
        } else {
            out.addAll(this.entities.values());
            if (hasLocation && (o.minDistance != null || o.maxDistance != null)) {
                EntityQueryUtils.filterByDistanceBand(out, o.location, o.minDistance, o.maxDistance);
            }
            if (!out.isEmpty() && hasNonSpatialFilters) {
                EntityQueryUtils.filterNonSpatial(out, o);
            }
            EntityQueryUtils.applyOrderingAndLimits(out, o.location, o);
            return out;
        }

        int minCX = NukkitMath.floorDouble(startX * INV_CHUNK_SIZE);
        int maxCX = NukkitMath.ceilDouble(endX * INV_CHUNK_SIZE);
        int minCZ = NukkitMath.floorDouble(startZ * INV_CHUNK_SIZE);
        int maxCZ = NukkitMath.ceilDouble(endZ * INV_CHUNK_SIZE);

        EntityQueryUtils.ChunkQuery chunk = new EntityQueryUtils.ChunkQuery(
                minCX, maxCX, minCZ, maxCZ, o.loadChunks
        );

        EntityQueryUtils.SpatialFilter filter = new EntityQueryUtils.SpatialFilter()
                .withCenter(o.location)
                .withDistanceBand(o.minDistance, o.maxDistance);

        if (hasVolume) {
            double vx = Math.max(0.0, o.volume.x);
            double vy = Math.max(0.0, o.volume.y);
            double vz = Math.max(0.0, o.volume.z);

            double vMinX = o.location.x;
            double vMaxX = o.location.x + vx;
            double vMinY = o.location.y;
            double vMaxY = o.location.y + vy;
            double vMinZ = o.location.z;
            double vMaxZ = o.location.z + vz;

            filter.withCuboid(vMinX, vMaxX, vMinY, vMaxY, vMinZ, vMaxZ);
        }

        EntityQueryUtils.collectEntitiesInChunks(this, chunk, filter, out);

        if (!out.isEmpty() && hasNonSpatialFilters) {
            EntityQueryUtils.filterNonSpatial(out, o);
        }
        EntityQueryUtils.applyOrderingAndLimits(out, o.location, o);
        return out;
    }

    public Entity[] getCollidingEntities(AxisAlignedBB bb) {
        return this.getCollidingEntities(bb, null);
    }

    /** Mutable cursor so the per-column visitor can append into the shared result buffer. */
    private static final class EntityBuffer {
        private int index;
        private ArrayList<Entity> overflow;
    }

    /**
     * Visits the entities of one chunk column whose Y could put them inside {@code bb}.
     * <p>
     * Chunk granularity alone is far too coarse for these queries: finding what is within a few
     * blocks of a player used to walk every entity in a 16 x 16 x 384 column, which is exactly the
     * shape that degrades near item piles and mob farms. Chunk implementations that keep a section
     * index answer from it; anything else falls back to the full entity map, so the result set is
     * the same either way.
     */
    private void forEachEntityInColumn(int chunkX, int chunkZ, AxisAlignedBB bb, boolean loadChunks,
                                       java.util.function.Consumer<Entity> action) {
        IChunk chunk = loadChunks ? this.getChunk(chunkX, chunkZ) : this.getChunkIfLoaded(chunkX, chunkZ);
        if (chunk == null) {
            return;
        }
        if (chunk instanceof org.powernukkitx.level.format.Chunk concreteChunk) {
            concreteChunk.forEachEntityInYRange(bb.getMinY(), bb.getMaxY(), action);
            return;
        }
        for (Entity ent : chunk.getEntities().values()) {
            action.accept(ent);
        }
    }

    public Entity[] getCollidingEntities(AxisAlignedBB bb, Entity entity) {
        int index = 0;

        ArrayList<Entity> overflow = null;

        if (entity == null || entity.canCollide()) {
            int minX = NukkitMath.floorDouble((bb.getMinX() - 2) / 16);
            // ceil looks like it over scans a column, but entities sit in the chunk of their center,
            // so a wide one (dragon, scaled mob) one chunk over can still reach into bb
            int maxX = NukkitMath.ceilDouble((bb.getMaxX() + 2) / 16);
            int minZ = NukkitMath.floorDouble((bb.getMinZ() - 2) / 16);
            int maxZ = NukkitMath.ceilDouble((bb.getMaxZ() + 2) / 16);

            EntityBuffer buffer = new EntityBuffer();
            // One visitor for the whole query, not one per column
            java.util.function.Consumer<Entity> collect = ent -> {
                if ((entity == null || (ent != entity && entity.canCollideWith(ent)))
                        && ent.boundingBox.intersectsWith(bb)) {
                    buffer.overflow = addEntityToBuffer(buffer.index, buffer.overflow, ent);
                    buffer.index++;
                }
            };
            for (int x = minX; x <= maxX; ++x) {
                for (int z = minZ; z <= maxZ; ++z) {
                    forEachEntityInColumn(x, z, bb, false, collect);
                }
            }
            index = buffer.index;
            overflow = buffer.overflow;
        }

        return getEntitiesFromBuffer(index, overflow);
    }

    /**
     * Checks whether an entity stands in the way of a block placed in the given box. Projectiles,
     * dropped items, experience orbs, area effect clouds, fireworks, paintings, entities without
     * collision and the placing player never block a placement.
     *
     * @param bb     the box the placed block would fill
     * @param player the player placing the block, or {@code null} when no player is involved
     * @return {@code true} when at least one entity blocks the placement
     */
    public boolean isBlockPlacementObstructed(AxisAlignedBB bb, @Nullable Player player) {
        for (Entity e : this.getCollidingEntities(bb)) {
            if (e instanceof EntityProjectile || e instanceof EntityItem || e instanceof EntityXpOrb || e instanceof EntityAreaEffectCloud ||
                    e instanceof EntityFireworksRocket || e instanceof EntityPainting || e == player ||
                    !e.isCollisionEnabled()) {
                continue;
            }
            return true;
        }
        return false;
    }

    /**
     * Returns only the {@link EntityItem} instances whose bounding box intersects {@code bb}.
     * <p>
     * Same chunk range and intersection test as {@link #getCollidingEntities(AxisAlignedBB)}, but skips every
     * non-item entity and allocates nothing when there is no item to return.
     *
     * @param bb the area to search
     * @return matching item entities, or an empty list (never null)
     */
    public List<EntityItem> getCollidingItemEntities(AxisAlignedBB bb) {
        int minX = NukkitMath.floorDouble((bb.getMinX() - 2) / 16);
        int maxX = NukkitMath.ceilDouble((bb.getMaxX() + 2) / 16);
        int minZ = NukkitMath.floorDouble((bb.getMinZ() - 2) / 16);
        int maxZ = NukkitMath.ceilDouble((bb.getMaxZ() + 2) / 16);

        List<EntityItem> result = null;

        for (int x = minX; x <= maxX; ++x) {
            for (int z = minZ; z <= maxZ; ++z) {
                IChunk chunk = this.getChunkIfLoaded(x, z);
                if (chunk == null) {
                    continue;
                }
                for (Entity ent : chunk.getEntities().values()) {
                    if (ent instanceof EntityItem item && !item.isClosed()
                            && item.boundingBox.intersectsWith(bb)) {
                        if (result == null) {
                            result = new ArrayList<>();
                        }
                        result.add(item);
                    }
                }
            }
        }

        return result == null ? Collections.emptyList() : result;
    }

    public List<Entity> fastCollidingEntities(AxisAlignedBB bb) {
        return this.fastCollidingEntities(bb, null);
    }

    public List<Entity> fastCollidingEntities(AxisAlignedBB bb, Entity entity) {
        var result = new ArrayList<Entity>();

        if (entity == null || entity.canCollide()) {
            int minX = NukkitMath.floorDouble((bb.getMinX() - 2) / 16);
            int maxX = NukkitMath.ceilDouble((bb.getMaxX() + 2) / 16);
            int minZ = NukkitMath.floorDouble((bb.getMinZ() - 2) / 16);
            int maxZ = NukkitMath.ceilDouble((bb.getMaxZ() + 2) / 16);

            for (int x = minX; x <= maxX; ++x) {
                for (int z = minZ; z <= maxZ; ++z) {
                    for (var each : this.getChunkEntities(x, z, false).values()) {
                        if ((entity == null || (each != entity && entity.canCollideWith(each)))
                                && each.boundingBox.intersectsWith(bb)) {
                            result.add(each);
                        }
                    }
                }
            }
        }

        return result;
    }

    public Stream<Entity> streamCollidingEntities(AxisAlignedBB bb, Entity entity) {
        if (entity == null || entity.canCollide()) {
            int minX = NukkitMath.floorDouble((bb.getMinX() - 2) / 16);
            int maxX = NukkitMath.ceilDouble((bb.getMaxX() + 2) / 16);
            int minZ = NukkitMath.floorDouble((bb.getMinZ() - 2) / 16);
            int maxZ = NukkitMath.ceilDouble((bb.getMaxZ() + 2) / 16);

            var allEntities = new ArrayList<Entity>();

            for (int x = minX; x <= maxX; ++x) {
                for (int z = minZ; z <= maxZ; ++z) {
                    allEntities.addAll(this.getChunkEntities(x, z, false).values());
                }
            }

            return allEntities.stream().filter(each -> (entity == null || (each != entity && entity.canCollideWith(each)))
                    && each.boundingBox.intersectsWith(bb));
        } else {
            return Stream.empty();
        }
    }

    public Entity[] getNearbyEntitiesSafe(AxisAlignedBB bb) {
        return this.getNearbyEntitiesSafe(bb, null);
    }

    public Entity[] getNearbyEntitiesSafe(AxisAlignedBB bb, Entity entity) {
        return getNearbyEntitiesSafe(bb, entity, false);
    }

    public Entity[] getNearbyEntitiesSafe(AxisAlignedBB bb, Entity entity, boolean loadChunks) {
        Entity[] found = getNearbyEntities(bb, entity, loadChunks);
        int count = 0;
        for (Entity e : found) {
            if (e != null) {
                count++;
            }
        }
        if (count == found.length) {
            return found;
        }
        Entity[] result = new Entity[count];
        int i = 0;
        for (Entity e : found) {
            if (e != null) {
                result[i++] = e;
            }
        }
        return result;
    }

    public Entity[] getNearbyEntities(AxisAlignedBB bb) {
        return this.getNearbyEntities(bb, null);
    }

    public Entity[] getNearbyEntities(AxisAlignedBB bb, Entity entity) {
        return getNearbyEntities(bb, entity, false);
    }

    public Entity[] getNearbyEntities(AxisAlignedBB bb, Entity entity, boolean loadChunks) {
        int index = 0;

        int minX = NukkitMath.floorDouble((bb.getMinX() - 2) * 0.0625);
        int maxX = NukkitMath.ceilDouble((bb.getMaxX() + 2) * 0.0625);
        int minZ = NukkitMath.floorDouble((bb.getMinZ() - 2) * 0.0625);
        int maxZ = NukkitMath.ceilDouble((bb.getMaxZ() + 2) * 0.0625);

        ArrayList<Entity> overflow = null;

        EntityBuffer buffer = new EntityBuffer();
        for (int x = minX; x <= maxX; ++x) {
            for (int z = minZ; z <= maxZ; ++z) {
                forEachEntityInColumn(x, z, bb, loadChunks, ent -> {
                    if (ent != null && ent != entity && ent.boundingBox.intersectsWith(bb)) {
                        buffer.overflow = addEntityToBuffer(buffer.index, buffer.overflow, ent);
                        buffer.index++;
                    }
                });
            }
        }

        return getEntitiesFromBuffer(buffer.index, buffer.overflow);
    }

    public List<Entity> fastNearbyEntities(AxisAlignedBB bb) {
        return this.fastNearbyEntities(bb, null);
    }

    public List<Entity> fastNearbyEntities(AxisAlignedBB bb, Entity entity) {
        return fastNearbyEntities(bb, entity, false);
    }

    public List<Entity> fastNearbyEntities(AxisAlignedBB bb, Entity entity, boolean loadChunks) {
        int minX = NukkitMath.floorDouble((bb.getMinX() - 2) * 0.0625);
        int maxX = NukkitMath.ceilDouble((bb.getMaxX() + 2) * 0.0625);
        int minZ = NukkitMath.floorDouble((bb.getMinZ() - 2) * 0.0625);
        int maxZ = NukkitMath.ceilDouble((bb.getMaxZ() + 2) * 0.0625);

        var result = new ArrayList<Entity>();

        for (int x = minX; x <= maxX; ++x) {
            for (int z = minZ; z <= maxZ; ++z) {
                for (var ent : this.getChunkEntities(x, z, loadChunks).values()) {
                    if (ent != entity && ent.boundingBox.intersectsWith(bb)) {
                        result.add(ent);
                    }
                }
            }
        }

        return result;
    }

    private ArrayList<Entity> addEntityToBuffer(int index, ArrayList<Entity> overflow, Entity ent) {
        Entity[] buf = ENTITY_BUFFER.get();
        if (index < buf.length) {
            buf[index] = ent;
        } else {
            if (overflow == null) overflow = new ArrayList<>(1024);
            overflow.add(ent);
        }
        return overflow;
    }

    private Entity[] getEntitiesFromBuffer(int index, ArrayList<Entity> overflow) {
        if (index == 0) return Entity.EMPTY_ARRAY;
        Entity[] buf = ENTITY_BUFFER.get();
        Entity[] copy;
        if (overflow == null) {
            copy = Arrays.copyOfRange(buf, 0, index);
            Arrays.fill(buf, 0, index, null);
        } else {
            copy = new Entity[buf.length + overflow.size()];
            System.arraycopy(buf, 0, copy, 0, buf.length);
            Arrays.fill(buf, null);
            for (int i = 0; i < overflow.size(); i++) {
                copy[buf.length + i] = overflow.get(i);
            }
        }
        return copy;
    }

    @NonComputationAtomic
    public Map<Long, BlockEntity> getBlockEntities() {
        return blockEntities;
    }

    public BlockEntity getBlockEntityById(long blockEntityId) {
        return this.blockEntities.containsKey(blockEntityId) ? this.blockEntities.get(blockEntityId) : null;
    }

    @NonComputationAtomic
    public Map<Long, Player> getPlayers() {
        return players;
    }

    public Map<Integer, ChunkLoader> getLoaders() {
        return loaders;
    }

    public BlockEntity getBlockEntity(Vector3 pos) {
        return getBlockEntity(pos.asBlockVector3());
    }

    public BlockEntity getBlockEntity(BlockVector3 pos) {
        IChunk chunk = this.getChunk(pos.x >> 4, pos.z >> 4, false);

        if (chunk != null) {
            return chunk.getTile(pos.x & 0x0f, ensureY(pos.y), pos.z & 0x0f);
        }

        return null;
    }

    public BlockEntity getBlockEntityIfLoaded(Vector3 pos) {
        IChunk chunk = this.getChunkIfLoaded((int) pos.x >> 4, (int) pos.z >> 4);

        if (chunk != null) {
            return chunk.getTile((int) pos.x & 0x0f, ensureY((int) pos.y), (int) pos.z & 0x0f);
        }

        return null;
    }

    public Map<Long, Entity> getChunkEntities(int X, int Z) {
        return getChunkEntities(X, Z, true);
    }

    public Map<Long, Entity> getChunkEntities(int X, int Z, boolean loadChunks) {
        IChunk chunk = loadChunks ? this.getChunk(X, Z) : this.getChunkIfLoaded(X, Z);
        return chunk != null ? chunk.getEntities() : Collections.emptyMap();
    }

    /**
     * Entities of a loaded chunk, for AI sensors that scan the chunks around a mob.
     * <p>
     * While this level runs the parallel AI phase of its tick, every sensor that scans the same chunk gets the
     * same array, copied from the chunk the first time it is asked for during that phase, so hundreds of mobs
     * looking at the same chunks no longer walk its entity map once each. Outside that phase every call
     * returns a fresh copy.
     * <p>
     * Behaviours running in the same phase can spawn or remove entities: a spawned entity is seen from the
     * next tick on, and a removed one can still be in the array, so callers must skip closed entities.
     * <p>
     * Safe to call from the AI worker threads of this level. Does not load chunks.
     *
     * @return the entities of the chunk, or an empty array if it is not loaded; the array must not be modified
     */
    @ApiStatus.Internal
    public Entity[] getSensorEntities(int chunkX, int chunkZ) {
        Long2ObjectNonBlockingMap<Entity[]> snapshots = this.sensorEntitySnapshots;
        if (snapshots == null) {
            return copyChunkEntities(chunkX, chunkZ);
        }
        long index = Level.chunkHash(chunkX, chunkZ);
        Entity[] snapshot = snapshots.get(index);
        if (snapshot == null) {
            snapshot = copyChunkEntities(chunkX, chunkZ);
            Entity[] raced = snapshots.putIfAbsent(index, snapshot);
            if (raced != null) {
                snapshot = raced;
            }
        }
        return snapshot;
    }

    /**
     * Starts sharing chunk snapshots between sensors, see {@link #getSensorEntities(int, int)}. Called by the level
     * tick before the parallel AI phase; public only so benchmarks can drive it.
     */
    @ApiStatus.Internal
    public void beginSensorSnapshots() {
        this.sensorEntitySnapshots = new Long2ObjectNonBlockingMap<>();
    }

    /**
     * Stops sharing chunk snapshots and drops them. A sensor that still holds the previous map finishes with it,
     * it is never cleared under its feet.
     */
    @ApiStatus.Internal
    public void endSensorSnapshots() {
        this.sensorEntitySnapshots = null;
    }

    private Entity[] copyChunkEntities(int chunkX, int chunkZ) {
        IChunk chunk = this.getChunkIfLoaded(chunkX, chunkZ);
        if (chunk == null) {
            return Entity.EMPTY_ARRAY;
        }
        Map<Long, Entity> entities = chunk.getEntities();
        return entities.isEmpty() ? Entity.EMPTY_ARRAY : entities.values().toArray(Entity.EMPTY_ARRAY);
    }

    public Map<Long, BlockEntity> getChunkBlockEntities(int X, int Z) {
        IChunk chunk;
        return (chunk = this.getChunk(X, Z)) != null ? chunk.getBlockEntities() : Collections.emptyMap();
    }

    public void setBlockStateAt(int x, int y, int z, BlockState state) {
        setBlockStateAt(x, y, z, 0, state);
    }

    public BlockState getBlockStateAt(int x, int y, int z, int layer) {
        return this.getChunk(x >> 4, z >> 4, true).getBlockState(x & 0x0f, ensureY(y), z & 0x0f, layer);
    }

    public BlockState getBlockStateAt(int x, int y, int z) {
        return getBlockStateAt(x, y, z, 0);
    }

    public void setBlockStateAt(int x, int y, int z, int layer, BlockState state) {
        IChunk chunk = this.getChunk(x >> 4, z >> 4, true);
        int blockY = ensureY(y);
        int oldSkyStart = getRuntimeDirectSkyStart(chunk, x & 0x0f, z & 0x0f);
        BlockState statePrevious = chunk.getBlockState(x & 0x0f, blockY, z & 0x0f, layer);
        chunk.setBlockState(x & 0x0f, blockY, z & 0x0f, state, layer);

        if (chunk instanceof Chunk concreteChunk && concreteChunk.isGenerationComplete() && concreteChunk.isAvailable()) {
            addBlockChange(x, y, z, layer);
        }

        temporalVector.setComponents(x, y, z);

        queueRuntimeLightingUpdate(chunk, x, blockY, z, layer, statePrevious, state, oldSkyStart);
    }

    /**
     * @param x the x
     * @param y the y
     * @param z the z
     * @return The block skylight at this location
     */
    public int getBlockSkyLightAt(int x, int y, int z) {
        return this.getChunk(x >> 4, z >> 4, true).getBlockSkyLight(x & 0x0f, ensureY(y), z & 0x0f);
    }

    public void setBlockSkyLightAt(int x, int y, int z, int level) {
        this.getChunk(x >> 4, z >> 4, true).setBlockSkyLight(x & 0x0f, ensureY(y), z & 0x0f, level & 0x0f);
    }

    /**
     * @param x the x
     * @param y the y
     * @param z the z
     * @return The block light at this location
     */
    public int getBlockLightAt(int x, int y, int z) {
        return this.getChunk(x >> 4, z >> 4, true).getBlockLight(x & 0x0f, ensureY(y), z & 0x0f);
    }

    public void setBlockLightAt(int x, int y, int z, int level) {
        this.getChunk(x >> 4, z >> 4, true).setBlockLight(x & 0x0f, ensureY(y), z & 0x0f, level & 0x0f);
    }

    public int getBiomeId(int x, int y, int z) {
        return this.getChunk(x >> 4, z >> 4, true).getBiomeId(x & 0x0f, y, z & 0x0f);
    }

    public void setBiomeId(int x, int y, int z, int biomeId) {
        this.getChunk(x >> 4, z >> 4, true).setBiomeId(x & 0x0f, y, z & 0x0f, biomeId);
    }

    public int getHeightMap(int x, int z) {
        return this.getChunk(x >> 4, z >> 4, true).getHeightMap(x & 0x0f, z & 0x0f);
    }

    public void setHeightMap(int x, int z, int value) {
        this.getChunk(x >> 4, z >> 4, true).setHeightMap(x & 0x0f, z & 0x0f, value);
    }

    public BiomePicker getBiomePicker() {
        return this.biomePicker;
    }

    public int pickBiome(int x, int y, int z) {
        return getBiomePicker().pick(x, y, z).getBiomeId();
    }

    public ObjectHolder getGeneratorObjectHolder() {
        return this.generatorObjectHolder;
    }

    public Map<Long, IChunk> getChunks() {
        return requireProvider().getLoadedChunks();
    }

    public IChunk getChunkIfLoaded(int chunkX, int chunkZ) {
        IChunk chunk = this.getPhysicalChunkIfLoaded(chunkX, chunkZ);

        if (chunk instanceof Chunk concreteChunk
                && (!concreteChunk.isStorageResolved() || !concreteChunk.isInitiated())) {
            return null;
        }

        return chunk;
    }

    /**
     * Returns the physical chunk object even while its storage/runtime initialization is pending.
     *
     * @param chunkX chunk X
     * @param chunkZ chunk Z
     * @return physical chunk, or {@code null}
     */
    @ApiStatus.Internal
    public IChunk getPhysicalChunkIfLoaded(int chunkX, int chunkZ) {
        long index = Level.chunkHash(chunkX, chunkZ);
        return this.requireProvider().getLoadedChunk(index);
    }

    /**
     * Set chunk to the level provider
     */
    public void setChunk(int chunkX, int chunkZ, @NotNull IChunk chunk) {
        IChunk oldChunk = this.getChunk(chunkX, chunkZ, false);

        if (oldChunk != chunk) {
            long index = Level.chunkHash(chunkX, chunkZ);
            Map<Long, Entity> oldEntities = oldChunk != null ? oldChunk.getEntities() : Collections.emptyMap();

            Map<Long, BlockEntity> oldBlockEntities = oldChunk != null ? oldChunk.getBlockEntities() : Collections.emptyMap();

            //move oldChunk to new Chunk
            if (!oldEntities.isEmpty()) {
                // Detach first. Removing from the old chunk after attaching to the new one resets
                // the section index the new chunk just assigned, and the entity ends up unindexed.
                for (Entity entity : new ArrayList<>(oldEntities.values())) {
                    oldChunk.removeEntity(entity);
                    chunk.addEntity(entity);
                    entity.chunk = chunk;
                }
            }

            if (!oldBlockEntities.isEmpty()) {
                Iterator<Map.Entry<Long, BlockEntity>> iter = oldBlockEntities.entrySet().iterator();
                while (iter.hasNext()) {
                    Map.Entry<Long, BlockEntity> entry = iter.next();
                    BlockEntity blockEntity = entry.getValue();
                    chunk.addBlockEntity(blockEntity);
                    iter.remove();
                    oldChunk.removeBlockEntity(blockEntity);
                    blockEntity.chunk = chunk;
                }
            }

            this.requireProvider().setChunk(chunkX, chunkZ, chunk);
            chunk.setChanged();
            if (!this.isChunkInUse(index)) {
                this.unloadChunkRequest(chunkX, chunkZ);
            } else {
                chunk.reObfuscateChunk();
                for (ChunkLoader loader : this.getChunkLoaders(chunkX, chunkZ)) {
                    loader.onChunkChanged(chunk);
                }
            }
        }
    }

    public int getHighestBlockAt(Vector2 vector) {
        return getHighestBlockAt(vector.getFloorX(), vector.getFloorY());
    }

    public int getHighestBlockAt(int x, int z) {
        return this.getChunk(x >> 4, z >> 4, true).getHeightMap(x & 0x0f, z & 0x0f) - 1;
    }

    protected static final BlockColor VOID_BLOCK_COLOR = BlockColor.VOID_BLOCK_COLOR;

    public BlockColor getMapColorAt(int x, int z) {
        var color = VOID_BLOCK_COLOR.toAwtColor();

        var block = getMapColoredBlockAt(x, z);
        if (block == null)
            return VOID_BLOCK_COLOR;

        //where there is a height difference along the z axis, the color gets darker or lighter
        color = block.getColor().toAwtColor();

        var up = block.getSide(BlockFace.UP);
        var up1 = block.getSideAtLayer(1, BlockFace.UP);
        if (up instanceof BlockFlowingWater || up1 instanceof BlockFlowingWater) {
            var r1 = color.getRed();
            var g1 = color.getGreen();
            var b1 = color.getBlue();
            BiomeDefinitionData data = Registries.BIOME.get(getBiomeId(block.getFloorX(), block.getFloorY(), block.getFloorZ())).second();
            int colorInt = data.getMapWaterColor().getRGB();
            int r = (int) ((((colorInt >> 16) & 0xff) / 255.0f) + BlockColor.WATER_BLOCK_COLOR.getRed() * 3) / 4;
            int g = (int) ((((colorInt >> 8) & 0xff) / 255.0f) + BlockColor.WATER_BLOCK_COLOR.getGreen() * 3) / 4;
            int b = (int) ((((colorInt) & 0xff) / 255.0f) + BlockColor.WATER_BLOCK_COLOR.getBlue() * 3) / 4;
            int a = (int) (((colorInt >> 24) & 0xff) / 255.0f);
            BlockColor WATER_BLOCK_COLOR = new BlockColor(r, g, b, a);
            if (block.y < 62) {
                var depth = 62 - block.y;
                if (depth > 96) return WATER_BLOCK_COLOR;
                b1 = WATER_BLOCK_COLOR.getBlue();
                var radio = (depth / 96.0);
                if (radio < 0.9) radio = 0.9;
                r1 += (WATER_BLOCK_COLOR.getRed() - r1) * radio;
                g1 += (WATER_BLOCK_COLOR.getGreen() - g1) * radio;
            } else {
                b1 = WATER_BLOCK_COLOR.getBlue();
                r1 += (WATER_BLOCK_COLOR.getRed() - r1) * 0.5;
                g1 += (WATER_BLOCK_COLOR.getGreen() - g1) * 0.5;
            }
            color = new Color(r1, g1, b1);
        }
        if (block.isTransparent()) {
            int y = block.getFloorY();
            float light = 0.5f;
            int r = (int) (color.getRed() * light);
            int g = (int) (color.getGreen() * light);
            int b = (int) (color.getBlue() * light);
            color = new Color(r, g, b);
        }
        var nzy = getMapColoredBlockAt(x, z - 1);
        if (nzy == null)
            return block.getColor();
        if (nzy.getFloorY() > block.getFloorY()) {
            color = darker(color, 0.875 - Math.min(5, nzy.getFloorY() - block.getFloorY()) * 0.05);
        } else if (nzy.getFloorY() < block.getFloorY()) {
            color = brighter(color, 0.875 - Math.min(5, block.getFloorY() - nzy.getFloorY()) * 0.05);
        }

        return new BlockColor(color.getRed(), color.getGreen(), color.getBlue(), color.getAlpha());
    }

    protected Color brighter(Color source, double factor) {
        int r = source.getRed();
        int g = source.getGreen();
        int b = source.getBlue();
        int alpha = source.getAlpha();

        int i = (int) (1.0 / (1.0 - factor));
        if (r == 0 && g == 0 && b == 0) {
            return new Color(i, i, i, alpha);
        }
        if (r > 0 && r < i) r = i;
        if (g > 0 && g < i) g = i;
        if (b > 0 && b < i) b = i;

        return new Color(Math.min((int) (r / factor), 255),
                Math.min((int) (g / factor), 255),
                Math.min((int) (b / factor), 255),
                alpha);
    }

    protected Color darker(Color source, double factor) {
        return new Color(Math.max((int) (source.getRed() * factor), 0),
                Math.max((int) (source.getGreen() * factor), 0),
                Math.max((int) (source.getBlue() * factor), 0),
                source.getAlpha());
    }

    protected Block getMapColoredBlockAt(int x, int z) {
        var chunk = getChunk(x >> 4, z >> 4);
        if (chunk == null) return null;
        var chunkX = x & 0xF;
        var chunkZ = z & 0xF;
        int y = chunk.getHeightMap(chunkX, chunkZ);
        while (y >= getMinHeight()) {
            Block block = getBlock(x, y, z);
            BlockColor color = block.getColor();
            if (color == null) return null;
            if (color.getAlpha() == 0 && color.getTint() == BlockColor.Tint.NONE) {
                y--;
            } else {
                return block;
            }
        }
        return null;
    }

    public boolean isChunkLoaded(int x, int z) {
        return this.requireProvider().isChunkLoaded(x, z);
    }

    /**
     * Returns whether a loaded chunk is inside an active player or ticking-area radius.
     *
     * @param x chunk X
     * @param z chunk Z
     * @return whether the chunk is ticking
     */
    public boolean isChunkTicking(int x, int z) {
        if (this.chunksPerTicks == 0 || !this.isChunkLoaded(x, z)) return false;

        long radiusSquared = (long) this.chunkTickRadius * this.chunkTickRadius;
        for (Player player : this.players.values()) {
            long dx = x - (player.getFloorX() >> 4);
            long dz = z - (player.getFloorZ() >> 4);
            if (dx * dx + dz * dz <= radiusSquared) return true;
        }

        TickingAreaManager areaManager = this.server.getTickingAreaManager();
        return areaManager != null && areaManager.getTickingAreaByChunk(this.getName(), new TickingArea.ChunkPos(x, z)) != null;
    }

    private boolean areNeighboringChunksLoaded(long hash) {
        LevelProvider levelProvider = this.requireProvider();
        return levelProvider.isChunkLoaded(hash + 1) &&
                levelProvider.isChunkLoaded(hash - 1) &&
                levelProvider.isChunkLoaded(hash + (1L << 32)) &&
                levelProvider.isChunkLoaded(hash - (1L << 32));
    }

    public boolean isChunkGenerated(int x, int z) {
        IChunk chunk = this.getChunk(x, z);
        return chunk != null && chunk.getFinalizationState() != ChunkFinalizationState.NEEDS_INSTATICKING;
    }

    public boolean isChunkPopulated(int x, int z) {
        IChunk chunk = this.getChunk(x, z);
        return chunk != null && chunk.getFinalizationState() == ChunkFinalizationState.DONE;
    }

    public Position getSpawnLocation() {
        return Position.fromObject(this.requireProvider().getSpawn(), this);
    }

    public void setSpawnLocation(Vector3 pos) {
        Position previousSpawn = this.getSpawnLocation();
        this.requireProvider().setSpawn(pos);
        this.server.getPluginManager().callEvent(new SpawnChangeEvent(this, previousSpawn));
        Position spawn = this.getSpawnLocation();
        for (Player player : this.getPlayers().values()) {
            if (player.getSpawn().second() == null || player.getSpawn().second() == Player.SpawnPointType.WORLD) {
                player.setSpawn(spawn, Player.SpawnPointType.WORLD);
            }
        }
    }

    public Position getFuzzySpawnLocation() {
        return this.getFuzzySpawnLocation(Math.max(0, gameRules.getInteger(GameRule.SPAWN_RADIUS)));
    }

    public Position getFuzzySpawnLocation(int radius) {
        Position spawn = getSpawnLocation();

        if (radius > 0) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            int negativeFlags = random.nextInt(4);

            spawn = spawn.add(
                    radius * random.nextDouble() * ((negativeFlags & 1) > 0 ? -1 : 1),
                    0,
                    radius * random.nextDouble() * ((negativeFlags & 2) > 0 ? -1 : 1)
            );
        }

        return spawn;
    }

    public void requestChunk(int x, int z, Player player) {
        this.requestChunk(x, z, player, null);
    }

    /**
     * Queues a chunk send request with an optional blob-cache transfer batch.
     *
     * @param x chunk X
     * @param z chunk Z
     * @param player requesting player
     * @param cacheTransferBatch cache transfer batch, or {@code null}
     */
    public void requestChunk(int x, int z, Player player, ClientBlobCacheManager.TransferBatch cacheTransferBatch) {
        Preconditions.checkArgument(player.getLoaderId() > 0, player.getName() + " has no chunk loader");
        long index = Level.chunkHash(x, z);
        ClientBlobCacheManager.TransferBatch previousBatch = null;

        synchronized (this.chunkSendQueue) {
            Int2ObjectNonBlockingMap<ChunkSendRequest> requests = this.chunkSendQueue.get(index);

            if (requests == null) {
                requests = new Int2ObjectNonBlockingMap<>();
                this.chunkSendQueue.put(index, requests);
            }

            final ChunkSendRequest previous = requests.put(player.getLoaderId(), new ChunkSendRequest(player, cacheTransferBatch));

            if (previous != null) {
                previousBatch = previous.cacheTransferBatch();
            }
        }

        if (previousBatch != null &&
            previousBatch != cacheTransferBatch) {
            previousBatch.complete();
        }
    }

    private boolean isCurrentChunkSendRequest(long index, ChunkSendRequest request) {
        synchronized (this.chunkSendQueue) {
            final Int2ObjectNonBlockingMap<ChunkSendRequest> requests = this.chunkSendQueue.get(index);
            return requests != null && requests.get(request.player().getLoaderId()) == request;
        }
    }

    private boolean completeChunkSendRequest(long index, ChunkSendRequest request) {
        ClientBlobCacheManager.TransferBatch completedBatch = null;

        synchronized (this.chunkSendQueue) {
            final Int2ObjectNonBlockingMap<ChunkSendRequest> requests = this.chunkSendQueue.get(index);
            if (requests == null) return false;
            final int loaderId = request.player().getLoaderId();
            if (requests.get(loaderId) != request) return false;
            requests.remove(loaderId);

            if (requests.isEmpty()) {
                this.chunkSendQueue.remove(index);
            }

            completedBatch = request.cacheTransferBatch();
        }

        if (completedBatch != null) {
            completedBatch.complete();
        }

        return true;
    }

    boolean trySendChunk(Chunk chunk, Player player) {
        final int x = chunk.getX();
        final int z = chunk.getZ();
        final long index = chunkHash(x, z);

        if (!player.isConnected()) return false;
        if (chunk.isDiscarded() || this.getChunkIfLoaded(x, z) != chunk) return false;

        final boolean generationReady = chunk.isGenerationComplete();
        final boolean lightingReady = generationReady && chunk.isLightingReady();

        if (!generationReady || !lightingReady) {
            prepareChunkLightingForSend(x, z, false);
            return false;
        }

        if (!chunk.isAvailable()) return false;

        ByteBuf inlineChunkData = null;
        LevelProvider.SubChunkRequestData subChunkModeData = null;
        ByteBuf subChunkModeInlineData = null;
        ClientBlobCacheManager.TransferBuilder cacheTransfer = null;
        boolean closeCacheTransfer = false;

        try {
            final boolean useSubChunkRequestSystem =
                    this.requireProvider() instanceof LevelDBProvider &&
                    player.getClientChainData() != null &&
                    player.getClientChainData().isCompatibleWithClientSideChunkGen();

            final LevelChunkPacket levelChunkPacket = new LevelChunkPacket();
            levelChunkPacket.setChunkX(x);
            levelChunkPacket.setChunkZ(z);
            levelChunkPacket.setDimension(DimensionType.from(this.getDimensionData().getDimensionId()));

            if (useSubChunkRequestSystem) {
                subChunkModeData = this.requireProvider().requestSubChunkModeData(x, z);
                final boolean cacheSupported = ClientBlobCacheManager.isEnabled(player.getSession());

                if (cacheSupported) {
                    cacheTransfer = ClientBlobCacheManager.tryStartTransfer(player.getSession());
                    if (cacheTransfer == null) return false;
                    closeCacheTransfer = true;
                }

                levelChunkPacket.setSubChunksCount(0);
                levelChunkPacket.setClientNeedsToRequestSubChunks(true);
                levelChunkPacket.setClientRequestSubChunkLimit(subChunkModeData.requestLimit());
                levelChunkPacket.setCacheEnabled(cacheSupported);

                if (cacheSupported) {
                    final ClientBlobCacheManager.Blob biomeBlob = ClientBlobCacheManager.rememberBlob(subChunkModeData.biomeData());
                    cacheTransfer.add(biomeBlob);
                    levelChunkPacket.getCacheBlobs().add(biomeBlob.id());
                    levelChunkPacket.setSerializedChunkData(subChunkModeData.borderBlockData().retainedDuplicate());
                } else {
                    subChunkModeInlineData = PooledByteBufAllocator.DEFAULT.ioBuffer(
                            subChunkModeData.biomeData().readableBytes() + subChunkModeData.borderBlockData().readableBytes());
                    subChunkModeInlineData.writeBytes(
                            subChunkModeData.biomeData(),
                            subChunkModeData.biomeData().readerIndex(),
                            subChunkModeData.biomeData().readableBytes());
                    subChunkModeInlineData.writeBytes(
                            subChunkModeData.borderBlockData(),
                            subChunkModeData.borderBlockData().readerIndex(),
                            subChunkModeData.borderBlockData().readableBytes());
                    levelChunkPacket.setSerializedChunkData(subChunkModeInlineData.retainedDuplicate());
                }
            } else {
                final var pair = this.requireProvider().requestChunkData(x, z);
                inlineChunkData = pair.first();
                levelChunkPacket.setSubChunksCount(pair.second());
                levelChunkPacket.setClientNeedsToRequestSubChunks(false);
                levelChunkPacket.setClientRequestSubChunkLimit(null);
                levelChunkPacket.setCacheEnabled(false);
                levelChunkPacket.setSerializedChunkData(inlineChunkData.retainedDuplicate());
            }

            if (!player.getPlayerChunkManager().isInRadiusChunk(index)) return false;
            if (!chunk.isAvailable() || chunk.isDiscarded() || this.getChunkIfLoaded(x, z) != chunk) return false;

            player.sendChunk(x, z, levelChunkPacket);
            if (!player.getPlayerChunkManager().isSentChunk(index)) return false;
            if (!useSubChunkRequestSystem) {
                sendChunkBlockEntities(chunk, player);
            }
            return true;
        } finally {
            if (closeCacheTransfer
                    && cacheTransfer != null
                    && player.getPlayerChunkManager().isSentChunk(index)) {
                cacheTransfer.close();
            }

            if (inlineChunkData != null) {
                inlineChunkData.release();
            }

            if (subChunkModeInlineData != null) {
                subChunkModeInlineData.release();
            }

            if (subChunkModeData != null) {
                subChunkModeData.biomeData().release();
                subChunkModeData.borderBlockData().release();
            }
        }
    }

    public void subTick(GameLoop currentTick) {
        try {
            processChunkRequest();

            if (currentTick.getTick() % 5 == 0) {
                getServer().getComputeThreadPool().execute(() -> doLevelGarbageCollection(false));
            }
        } catch (Exception e) {
            getServer().getLogger().error("Subtick Thread for level " + getFolderName() + " failed.", e);
        }
    }

    private void processChunkRequest() {
        if (getProvider() == null) return;
        for (long index : this.chunkSendQueue.keySet()) {
            int x = getHashX(index);
            int z = getHashZ(index);
            final Int2ObjectNonBlockingMap<ChunkSendRequest> requests;
            synchronized (this.chunkSendQueue) {
                requests = this.chunkSendQueue.get(index);
            }
            if (requests != null) {
                boolean hasCurrentRequest = false;

                for (ChunkSendRequest request : new ArrayList<>(requests.values())) {
                    Player requestPlayer = request.player();

                    if (requestPlayer.isConnected()
                            && requestPlayer.getPlayerChunkManager().isInServerViewChunk(index)) {
                        hasCurrentRequest = true;
                        continue;
                    }

                    requestPlayer.getPlayerChunkManager().cancelInFlightChunk(index);
                    completeChunkSendRequest(index, request);
                }

                if (!hasCurrentRequest) continue;

                IChunk chunk = this.getChunk(x, z);
                Chunk concreteChunk = chunk instanceof Chunk loadedChunk ? loadedChunk : null;
                boolean generationReady = concreteChunk != null && concreteChunk.isGenerationComplete();
                boolean lightingReady = generationReady && concreteChunk.isLightingReady();

                if (generationReady && concreteChunk.isAvailable() && lightingReady) {
                    final List<ChunkSendRequest> requestsToSend;

                    synchronized (this.chunkSendQueue) {
                        final Int2ObjectNonBlockingMap<ChunkSendRequest> currentRequests = this.chunkSendQueue.get(index);

                        if (currentRequests == null || currentRequests.isEmpty()) continue;

                        requestsToSend = new ArrayList<>(currentRequests.values());
                    }
                    ByteBuf inlineChunkData = null;
                    int inlineSubChunkCount = 0;

                    LevelProvider.SubChunkRequestData subChunkModeData = null;
                    ByteBuf subChunkModeInlineData = null;
                    ClientBlobCacheManager.Blob subChunkModeBiomeBlob = null;

                    try {
                        for (ChunkSendRequest request : requestsToSend) {
                            final Player player = request.player();

                            if (!isCurrentChunkSendRequest(index, request)) continue;

                            final ClientBlobCacheManager.TransferBatch cacheTransferBatch = request.cacheTransferBatch();
                            ClientBlobCacheManager.TransferBuilder cacheTransfer = cacheTransferBatch == null ? null : cacheTransferBatch.getTransfer();
                            boolean closeCacheTransfer = false;

                            try {
                                if (!player.isConnected()) {
                                    player.getPlayerChunkManager().cancelInFlightChunk(index);
                                    completeChunkSendRequest(index, request);
                                    continue;
                                }
                                final boolean useSubChunkRequestSystem =
                                        this.requireProvider() instanceof LevelDBProvider &&
                                        player.getClientChainData() != null &&
                                        player.getClientChainData().isCompatibleWithClientSideChunkGen();

                                final LevelChunkPacket levelChunkPacket;
                                levelChunkPacket = new LevelChunkPacket();
                                levelChunkPacket.setChunkX(x);
                                levelChunkPacket.setChunkZ(z);
                                levelChunkPacket.setDimension(DimensionType.from(this.getDimensionData().getDimensionId()));

                                if (useSubChunkRequestSystem) {
                                    if (subChunkModeData == null) {
                                        subChunkModeData = this.requireProvider().requestSubChunkModeData(x, z);
                                    }

                                    final boolean cacheSupported = ClientBlobCacheManager.isEnabled(player.getSession());

                                    if (cacheSupported && cacheTransfer == null) {
                                        cacheTransfer = ClientBlobCacheManager.tryStartTransfer(player.getSession());

                                        if (cacheTransfer == null) continue;

                                        closeCacheTransfer = true;
                                    }

                                    final boolean cacheEnabled = cacheSupported && cacheTransfer != null;

                                    levelChunkPacket.setSubChunksCount(0);
                                    levelChunkPacket.setClientNeedsToRequestSubChunks(true);
                                    levelChunkPacket.setClientRequestSubChunkLimit(subChunkModeData.requestLimit());
                                    levelChunkPacket.setCacheEnabled(cacheEnabled);

                                    if (cacheEnabled) {
                                        if (subChunkModeBiomeBlob == null) {
                                            subChunkModeBiomeBlob = ClientBlobCacheManager.rememberBlob(subChunkModeData.biomeData());
                                        }

                                        cacheTransfer.add(subChunkModeBiomeBlob);
                                        levelChunkPacket.getCacheBlobs().add(subChunkModeBiomeBlob.id());
                                        levelChunkPacket.setSerializedChunkData(subChunkModeData.borderBlockData().retainedDuplicate());
                                    } else {
                                        if (subChunkModeInlineData == null) {
                                            subChunkModeInlineData = PooledByteBufAllocator.DEFAULT
                                                                        .ioBuffer(subChunkModeData.biomeData().readableBytes() + subChunkModeData.borderBlockData().readableBytes());

                                            subChunkModeInlineData.writeBytes(
                                                subChunkModeData.biomeData(),
                                                subChunkModeData.biomeData().readerIndex(), subChunkModeData.biomeData().readableBytes());

                                            subChunkModeInlineData.writeBytes(
                                                subChunkModeData.borderBlockData(),
                                                subChunkModeData.borderBlockData().readerIndex(),
                                                subChunkModeData.borderBlockData().readableBytes()
                                            );
                                        }

                                        levelChunkPacket.setSerializedChunkData(subChunkModeInlineData.retainedDuplicate());
                                    }
                                } else {
                                    if (inlineChunkData == null) {
                                        final var pair = this.requireProvider().requestChunkData(x, z);
                                        inlineChunkData = pair.first();
                                        inlineSubChunkCount = pair.second();
                                    }

                                    levelChunkPacket.setSubChunksCount(inlineSubChunkCount);
                                    levelChunkPacket.setClientNeedsToRequestSubChunks(false);
                                    levelChunkPacket.setClientRequestSubChunkLimit(null);
                                    levelChunkPacket.setCacheEnabled(false);
                                    levelChunkPacket.setSerializedChunkData(inlineChunkData.retainedDuplicate());
                                }

                                if (!player.getPlayerChunkManager().isInRadiusChunk(index)) {
                                    player.getPlayerChunkManager().cancelInFlightChunk(index);
                                    completeChunkSendRequest(index, request);
                                    continue;
                                }

                                if (!concreteChunk.isAvailable() || concreteChunk.isDiscarded() || this.getChunkIfLoaded(x, z) != concreteChunk) {
                                    continue;
                                }

                                player.sendChunk(x, z, levelChunkPacket);

                                if (player.getPlayerChunkManager().isSentChunk(index)) {
                                    if (!useSubChunkRequestSystem) {
                                        sendChunkBlockEntities(chunk, player);
                                    }
                                    completeChunkSendRequest(index, request);
                                }
                            } finally {
                                if (closeCacheTransfer && cacheTransfer != null) {
                                    cacheTransfer.close();
                                }
                            }
                        }
                    } finally {
                        if (inlineChunkData != null) {
                            inlineChunkData.release();
                        }

                        if (subChunkModeInlineData != null) {
                            subChunkModeInlineData.release();
                        }

                        if (subChunkModeData != null) {
                            subChunkModeData.biomeData().release();
                            subChunkModeData.borderBlockData().release();
                        }
                    }
                } else if (concreteChunk != null && (!generationReady || !lightingReady)) {
                    prepareChunkLightingForSend(x, z, false);
                } else if (chunk == null) {
                    prepareChunkLightingForSend(x, z, false);
                }
            }
        }
    }

    /**
     * Sends the spawn packets of a chunk's spawnable block entities to one player, which the
     * client needs in addition to the NBT carried by the chunk packet before some block
     * entities render.
     */
    private void sendChunkBlockEntities(IChunk chunk, Player player) {
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            if (blockEntity instanceof BlockEntitySpawnable spawnable) {
                if (blockEntity instanceof BlockEntityMobSpawner spawner && !spawner.hasSpawnEntityType()) {
                    continue;
                }
                spawnable.spawnTo(player);
            }
        }
    }

    public void removeEntity(Entity entity) {
        if (entity.getLevel() != this) {
            throw new LevelException("Invalid Entity level");
        }

        if (entity instanceof Player p) {
            this.players.remove(entity.runtimeId());
            this.players.remove(entity.runtimeId());
            this.checkSleep();
        } else {
            entity.close();
        }

        this.entities.remove(entity.runtimeId());
        this.updateEntities.remove(entity.runtimeId());

        long uniqueId = entity.uniqueIdLong();
        if (uniqueId != 0) {
            if (this.entitiesByUniqueId.get(uniqueId) == entity) {
                this.entitiesByUniqueId.remove(uniqueId);
            }

            removePendingActorLinksForVehicle(uniqueId);
        }
    }

    public void addEntity(Entity entity) {
        if (entity.getLevel() != this) {
            throw new LevelException("Invalid Entity level");
        }

        long uniqueId = entity.uniqueIdLong();

        if (uniqueId != 0) {
            Entity existing = this.entitiesByUniqueId.putIfAbsent(uniqueId, entity);

            if (existing instanceof Player player && !player.isConnected() && this.entitiesByUniqueId.replace(uniqueId, existing, entity)) {
                existing = null;
            }

            if (existing != null && existing != entity) {
                throw new DuplicateActorUniqueIdException(uniqueId);
            }
        }

        if (entity instanceof Player p) {
            this.players.put(entity.runtimeId(), p);
            this.players.put(entity.runtimeId(), p);
            p.setShownWeather(WeatherDisplay.NONE);
        }

        this.entities.put(entity.runtimeId(), entity);

        if (uniqueId != 0) {
            resolvePendingActorLinks(entity);
        }
    }

    public void addBlockEntity(BlockEntity blockEntity) {
        if (blockEntity.getLevel() != this) {
            throw new LevelException("Invalid Block Entity level");
        }
        blockEntities.put(blockEntity.getId(), blockEntity);
    }

    public void scheduleBlockEntityUpdate(BlockEntity entity) {
        Preconditions.checkNotNull(entity, "entity");
        Preconditions.checkArgument(entity.getLevel() == this, "BlockEntity is not in this level");
        if (updateBlockEntitySet.add(entity)) {
            updateBlockEntities.add(entity);
        }
    }

    /**
     * Diagnostics: number of block entities currently queued for per-tick updates.
     */
    public int getPendingBlockEntityUpdateCount() {
        return updateBlockEntitySet.size();
    }

    /** Diagnostics: total block entities registered in this level. */
    public int getBlockEntityCount() {
        return blockEntities.size();
    }

    /** Diagnostics: total entities registered in this level. */
    public int getEntityCount() {
        return entities.size();
    }

    public void removeBlockEntity(BlockEntity entity) {
        Preconditions.checkNotNull(entity, "entity");
        Preconditions.checkArgument(entity.getLevel() == this, "BlockEntity is not in this level");
        blockEntities.remove(entity.getId());
        if (updateBlockEntitySet.remove(entity)) {
            updateBlockEntities.remove(entity);
        }
    }

    /**
     * Whether the chunk is in use, spawn chunks, chunks in the tick area, and chunks with {@link ChunkLoader} are considered in use
     *
     * @param x the chunk x
     * @param z the chunk z
     * @return the boolean
     */
    public boolean isChunkInUse(int x, int z) {
        return isChunkInUse(Level.chunkHash(x, z));
    }

    /**
     * Whether the chunk is in use, spawn chunks, chunks in the tick area, and chunks with {@link ChunkLoader} are considered in use
     *
     * @param hash chunk hash value from {@link #chunkHash(int, int)}
     * @return the boolean
     */
    public boolean isChunkInUse(long hash) {
        if (isSpawnChunk(getHashX(hash), getHashZ(hash))) {
            return true;
        }

        synchronized (this.chunkViewReferences) {
            if (this.chunkViewReferences.containsKey(hash)) return true;
        }

        synchronized (this.generationTaskReferences) {
            if (this.generationTaskReferences.containsKey(hash)) return true;
        }

        var tickingAreaManager = getServer().getTickingAreaManager();
        if (tickingAreaManager != null && tickingAreaManager.getTickingAreaByChunk(this.getName(), new TickingArea.ChunkPos(getHashX(hash), getHashZ(hash))) != null) {
            return true;
        }
        Map<Integer, ChunkLoader> integerChunkLoaderMap = this.chunkLoaders.get(hash);
        if (integerChunkLoaderMap != null) {
            return this.chunkLoaders.containsKey(hash) && !integerChunkLoaderMap.isEmpty();
        } else return false;
    }

    public IChunk getChunk(int chunkX, int chunkZ) {
        return this.getChunk(chunkX, chunkZ, false);
    }

    public IChunk getChunk(@NotNull ChunkVector2 pos) {
        return getChunk(pos.getX(), pos.getZ(), false);
    }

    public IChunk getChunk(int chunkX, int chunkZ, boolean create) {
        long index = Level.chunkHash(chunkX, chunkZ);
        IChunk chunk = this.requireProvider().getLoadedChunk(index);
        if (chunk == null) {
            chunk = this.forceLoadChunk(index, chunkX, chunkZ, create);
        } else if (!chunk.isInitiated()
                && isChunkStorageResolved(chunk)
                && initializeLoadedChunk(index, chunkX, chunkZ, chunk)) {
            chunkGenerationManager.onChunkLoaded(chunk);
        }
        return chunk;
    }

    public @NotNull IChunk getOrGenerateChunk(int chunkX, int chunkZ) {
        IChunk chunk = this.getChunk(chunkX, chunkZ, true);

        if (chunk instanceof Chunk concreteChunk
                && concreteChunk.getGenerationState() == ChunkGenerationState.NEEDS_GENERATION
                && !this.isChunkGenerating(chunkX, chunkZ)) {
            this.syncGenerateChunk(chunkX, chunkZ);
            chunk = this.getChunk(chunkX, chunkZ, true);
        }

        return chunk;
    }

    public CompletableFuture<IChunk> getChunkAsync(int chunkX, int chunkZ) {
        return this.getChunkAsync(chunkX, chunkZ, false);
    }

    public CompletableFuture<IChunk> getChunkAsync(@NotNull ChunkVector2 pos) {
        return getChunkAsync(pos.getX(), pos.getZ(), false);
    }


    public CompletableFuture<IChunk> getChunkAsync(int chunkX, int chunkZ, boolean create) {
        long index = Level.chunkHash(chunkX, chunkZ);
        LevelProvider levelProvider = this.provider.get();
        if (levelProvider != null) {
            IChunk loaded = levelProvider.getLoadedChunk(index);
            if (loaded != null) {
                if (!loaded.isInitiated()
                        && isChunkStorageResolved(loaded)
                        && initializeLoadedChunk(index, chunkX, chunkZ, loaded)) {
                    chunkGenerationManager.onChunkLoaded(loaded);
                }
                return CompletableFuture.completedFuture(loaded);
            }
        }
        if (create) {
            return CompletableFuture.supplyAsync(() -> this.loadChunkOffThread(index, chunkX, chunkZ, true),
                this.server.getChunkIoExecutor());
        }

        // Every requester of a chunk shares one load, so players joining around the same spot do not
        // each queue a read of it
        final CompletableFuture<IChunk> pending = this.pendingChunkLoads.get(index);
        if (pending != null) {
            return pending.copy();
        }
        final CompletableFuture<IChunk> load = new CompletableFuture<>();
        final CompletableFuture<IChunk> existing = this.pendingChunkLoads.putIfAbsent(index, load);
        if (existing != null) {
            return existing.copy();
        }
        try {
            this.server.getChunkIoExecutor().execute(() -> {
                try {
                    load.complete(this.loadChunkOffThread(index, chunkX, chunkZ, false));
                } catch (Throwable t) {
                    load.completeExceptionally(t);
                } finally {
                    this.pendingChunkLoads.remove(index, load);
                }
            });
        } catch (RejectedExecutionException e) {
            this.pendingChunkLoads.remove(index, load);
            load.completeExceptionally(e);
        }
        return load.copy();
    }

    private IChunk loadChunkOffThread(long index, int chunkX, int chunkZ, boolean create) {
        IChunk chunk = this.requireProvider().getLoadedChunk(index);
        if (chunk == null) {
            chunk = this.forceLoadChunk(index, chunkX, chunkZ, create);
        }
        return chunk;
    }


    public boolean loadChunk(int x, int z) {
        return this.loadChunk(x, z, true);
    }

    public boolean loadChunk(int x, int z, boolean generate) {
        long index = Level.chunkHash(x, z);
        if (this.requireProvider().isChunkLoaded(index)) {
            return true;
        }
        return forceLoadChunk(index, x, z, generate) != null;
    }

    private static boolean isChunkStorageResolved(IChunk chunk) {
        return !(chunk instanceof Chunk concreteChunk) || concreteChunk.isStorageResolved();
    }

    /**
     * Acquires a physical chunk for generation without forcing storage resolution on the caller thread.
     *
     * @param chunkX chunk X
     * @param chunkZ chunk Z
     * @return acquired chunk
     */
    @ApiStatus.Internal
    public IChunk acquireGenerationChunk(int chunkX, int chunkZ) {
        long index = Level.chunkHash(chunkX, chunkZ);
        IChunk chunk = this.requireProvider().acquireChunk(chunkX, chunkZ);

        if (chunk != null && !this.isChunkInUse(index)) {
            this.unloadQueue.put(index, (Long) System.currentTimeMillis());
        }

        return chunk;
    }

    /**
     * Initializes an acquired chunk after its storage state has been resolved.
     *
     * @param chunk acquired chunk
     */
    @ApiStatus.Internal
    public void initializeAcquiredChunk(Chunk chunk) {
        if (chunk.isDiscarded() || !chunk.isStorageResolved()) return;
        if (this.getPhysicalChunkIfLoaded(chunk.getX(), chunk.getZ()) != chunk) return;

        initializeLoadedChunk(chunk.getIndex(), chunk.getX(), chunk.getZ(), chunk);
    }

    private boolean initializeLoadedChunk(long index, int x, int z, IChunk chunk) {
        if (!isChunkStorageResolved(chunk) || chunk.isInitiated()) return false;

        if (chunk.getProvider() == null) {
            this.unloadChunk(x, z, false);
            return false;
        }

        synchronized (chunk) {
            if (chunk.isInitiated()) return false;
            chunk.initChunk();
            if (!chunk.isInitiated()) return false;
        }

        NeighborAwareChunkUpgrader.tryUpgradeAround(this, x, z);
        StructureNeighborUpdates.retryAround(this, x, z);
        this.tickChunkCacheDirty = true;
        synchronized (this.legacyStateChunks) {
            this.legacyStateChunks.add(index);
        }
        this.server.getPluginManager().callEvent(
                new ChunkLoadEvent(chunk, chunk.getFinalizationState() == ChunkFinalizationState.NEEDS_INSTATICKING));

        if (this.isChunkInUse(index)) {
            this.unloadQueue.remove(index);
            for (ChunkLoader loader : this.getChunkLoaders(x, z)) {
                loader.onChunkLoaded(chunk);
            }
        } else {
            this.unloadQueue.put(index, (Long) System.currentTimeMillis());
        }

        return true;
    }

    private IChunk forceLoadChunk(long index, int x, int z, boolean generate) {
        IChunk chunk = this.requireProvider().getChunk(x, z, generate);
        if (chunk == null) {
            if (generate) {
                throw new IllegalStateException("Could not create new Chunk");
            }
            return null;
        }

        if (!isChunkStorageResolved(chunk)) {
            return chunk;
        }

        if (initializeLoadedChunk(index, x, z, chunk)) {
            chunkGenerationManager.onChunkLoaded(chunk);
        }

        return chunk;
    }

    private void queueUnloadChunk(int x, int z) {
        long index = Level.chunkHash(x, z);
        this.unloadQueue.put(index, (Long) System.currentTimeMillis());
    }

    public boolean unloadChunkRequest(int x, int z) {
        return this.unloadChunkRequest(x, z, true);
    }

    /**
     * submit an unload chunk request.
     *
     * @param x    the x
     * @param z    the z
     * @param safe if true,will check the chunk whether is used
     * @return whether the request commit was successful
     */
    public boolean unloadChunkRequest(int x, int z, boolean safe) {
        if (safe && this.isChunkInUse(x, z)) {
            return false;
        }

        this.queueUnloadChunk(x, z);

        return true;
    }

    public void cancelUnloadChunkRequest(int x, int z) {
        this.cancelUnloadChunkRequest(Level.chunkHash(x, z));
    }

    public void cancelUnloadChunkRequest(long hash) {
        this.unloadQueue.remove(hash);
    }

    public boolean unloadChunk(int x, int z) {
        return this.unloadChunk(x, z, true);
    }

    public boolean unloadChunk(int x, int z, boolean safe) {
        return this.unloadChunk(x, z, safe, true);
    }

    /**
     * Unload chunk from memory
     *
     * @param safe    check the chunk if is used
     * @param trySave Whether to try to save the chunk
     */
    public synchronized boolean unloadChunk(int x, int z, boolean safe, boolean trySave) {
        if (safe && this.isChunkInUse(x, z)) {
            return false;
        }

        IChunk chunk = this.getPhysicalChunkIfLoaded(x, z);
        if (chunk == null) {
            return true;
        }

        boolean initiated = chunk.isInitiated();

        if (initiated && chunk.getProvider() != null) {
            ChunkUnloadEvent ev = new ChunkUnloadEvent(chunk);
            this.server.getPluginManager().callEvent(ev);
            if (ev.isCancelled()) {
                return false;
            }
        }

        try {
            LevelProvider levelProvider = this.requireProvider();

            if (initiated) {
                if (trySave && this.getAutoSave()) {
                    int entities = 0;
                    for (Entity e : chunk.getEntities().values()) {
                        if (e instanceof Player) {
                            continue;
                        }
                        ++entities;
                    }

                    if (chunk.hasChanged() || !chunk.getBlockEntities().isEmpty() || entities > 0) {
                        for (BlockEntity be : chunk.getBlockEntities().values()) {
                            if (!be.closed) {
                                be.saveNBT();
                                be.serializationSnapshot = be.getNbt().copy();
                            }
                        }
                        for (Entity e : chunk.getEntities().values()) {
                            if (!(e instanceof Player) && !e.closed) {
                                e.saveNBT();
                                e.serializationSnapshot = e.getNbt().copy();
                            }
                        }
                        levelProvider.setChunk(x, z, chunk);
                        levelProvider.saveChunk(x, z);
                    }
                }

                for (ChunkLoader loader : this.getChunkLoaders(x, z)) {
                    loader.onChunkUnloaded(chunk);
                }
            }

            if (!levelProvider.unloadChunk(x, z, safe)) {
                return false;
            }

            // The per-tick block cache is keyed by chunk, so an unloaded chunk would otherwise keep
            // its entry - and the Block objects it holds - alive until something touched it again.
            this.tickCachedBlocks.remove(Level.chunkHash(x, z));
            this.circuitSystem.removeChunk(x, z);
            this.tickChunkCacheDirty = true;
            return true;
        } catch (Exception e) {
            log.error(this.server.getLanguage().tr("nukkit.level.chunkUnloadError", e.toString()), e);
            return false;
        }
    }

    public boolean isSpawnChunk(int x, int z) {
        Vector3 spawn = this.requireProvider().getSpawn();
        int spawnCX = spawn.getFloorX() >> 4;
        int spawnCZ = spawn.getFloorZ() >> 4;
        return x == spawnCX && z == spawnCZ;
    }

    public Position getSafeSpawn() {
        int spawnRadius = Math.max(0, gameRules.getInteger(GameRule.SPAWN_RADIUS));
        Position worldSpawn = this.getSpawnLocation().add(0.5, 0, 0.5);

        if (spawnRadius == 0) {
            Position safeSpawn = this.getSafeSpawnAtColumn(worldSpawn, true);
            return safeSpawn != null ? safeSpawn : worldSpawn;
        }

        for (int attempt = 0; attempt < 16; attempt++) {
            Position randomizedSpawn = this.getFuzzySpawnLocation(spawnRadius);
            Position safeSpawn = this.getSafeSpawnAtColumn(randomizedSpawn, true);

            if (safeSpawn != null) {
                return safeSpawn;
            }
        }

        return getSafeSpawn(worldSpawn, spawnRadius, true);
    }

    public Position getSafeSpawn(Vector3 spawn) {
        if (spawn == null) {
            return getSafeSpawn();
        }

        return getSafeSpawn(spawn, getServer().getSettings().playerSettings().spawnRadius());
    }

    public Position getSafeSpawn(Vector3 spawn, int horizontalMaxOffset) {
        return getSafeSpawn(spawn, horizontalMaxOffset, true);
    }

    public Position getSafeSpawn(Vector3 spawn, int horizontalMaxOffset, boolean allowWaterUnder) {
        return getSafeSpawn(spawn, horizontalMaxOffset, allowWaterUnder, true);
    }

    public Position getSafeSpawn(Vector3 spawn, int horizontalMaxOffset, boolean allowWaterUnder, boolean checkHighest) {
        if (spawn == null) {
            return getSafeSpawn();
        }
        if (standable(spawn, allowWaterUnder))
            return Position.fromObject(spawn, this);

        int maxY = getDimensionData().getMaxHeight();
        int minY = getDimensionData().getMinHeight();

        int count = 0;

        int checkHeight = (int) Math.max(Math.abs(minY - spawn.y), Math.abs(maxY - spawn.y));
        for (int r = 1; r <= checkHeight; r++) {
            int horizontalLimit = Math.min(r, horizontalMaxOffset);
            for (int dx = -r; dx <= r; dx++) {
                for (int dy = -r; dy <= r; dy++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) != horizontalLimit && Math.abs(dy) != r && Math.abs(dz) != horizontalLimit)
                            continue;
                        Position checkLoc = Position.fromObject(spawn, this).add(dx, dy, dz);
                        count++;
                        if (count > 10000) {
                            log.debug("cannot find a safe spawn around {}. Too many attempts!", spawn.asBlockVector3());
                            if (checkHighest)
                                return getSafeSpawn(spawn.setY(getHighestBlockAt((int) spawn.getX(), (int) spawn.getZ())), horizontalMaxOffset, allowWaterUnder, false);
                            else
                                return Position.fromObject(spawn, this);
                        }
                        if (standable(checkLoc, allowWaterUnder)) return checkLoc;
                    }
                }
            }
        }

        log.debug("cannot find a safe spawn around {}!", spawn.asBlockVector3());
        return Position.fromObject(spawn, this);
    }

    private Position getSafeSpawnAtColumn(Vector3 spawn, boolean allowWaterUnder) {
        if (spawn == null) {
            return null;
        }

        Position spawnPosition = Position.fromObject(spawn, this);

        if (standable(spawnPosition, allowWaterUnder)) {
            return spawnPosition;
        }

        int highestY = getHighestBlockAt(spawn.getFloorX(), spawn.getFloorZ());
        Position highestPosition = Position.fromObject(spawn.setY(highestY), this);

        if (standable(highestPosition, allowWaterUnder)) {
            return highestPosition;
        }

        int maxY = getDimensionData().getMaxHeight();
        int minY = getDimensionData().getMinHeight();

        for (int offset = 1; offset <= maxY - minY; offset++) {
            int upY = highestY + offset;
            if (upY <= maxY) {
                Position checkUp = Position.fromObject(new Vector3(spawn.x, upY, spawn.z), this);

                if (standable(checkUp, allowWaterUnder)) {
                    return checkUp;
                }
            }

            int downY = highestY - offset;
            if (downY >= minY) {
                Position checkDown = Position.fromObject(new Vector3(spawn.x, downY, spawn.z), this);

                if (standable(checkDown, allowWaterUnder)) {
                    return checkDown;
                }
            }

            if (upY > maxY && downY < minY) {
                break;
            }
        }

        return null;
    }

    public boolean standable(Vector3 vec) {
        return standable(vec, false);
    }

    public boolean standable(Vector3 vec, boolean allowWaterUnder) {
        return standable(vec, allowWaterUnder, true);
    }

    public boolean standable(Vector3 vec, boolean allowWaterUnder, boolean loadChunks) {
        Position pos = Position.fromObject(vec, this);
        Block blockUnder = pos.add(0, -1, 0).getLevelBlock(0, loadChunks);
        if (blockUnder.canPassThrough() && !(allowWaterUnder && blockUnder instanceof BlockFlowingWater)) return false;
        Block block = pos.getLevelBlock(0, loadChunks);
        if (!block.isAir() && !block.canPassThrough()) return false;
        Block blockUpper = pos.add(0, 1, 0).getLevelBlock(0, loadChunks);
        return blockUpper.isAir() || blockUpper.canPassThrough();
    }

    public boolean isTicked() {
        if (getServer().isLevelThreadMode()) {
            return baseTickGameLoop.isRunning();
        } else return this.server.getLevels().containsKey(this.levelId);
    }

    public boolean isThreadRunning() {
        return baseTickGameLoop.isThreadAlive() || (subTickTask != null && !subTickTask.isDone());
    }

    /**
     * Returns whether this level is shutting down.
     *
     * @return whether level teardown has started
     */
    @ApiStatus.Internal
    public boolean isClosing() {
        return closing.get();
    }

    public boolean hasTickingAreas() {
        var manager = getServer().getTickingAreaManager();
        if (manager == null) return false;
        for (var area : manager.getAllTickingArea()) {
            if (area.getLevelName().equals(this.getName())) return true;
        }
        return false;
    }

    /**
     * Get the elapsed game time for this level (accumulates continuously)
     *
     * @return the elapsed game time for this level
     */
    public long getTime() {
        return time;
    }

    /**
     * Get the current day time, derived from the elapsed game time of this level
     *
     * @return the current day time of this level
     * @see #getTime()
     */
    public int getDayTime() {
        return (int) (this.getTime() % Level.TIME_FULL);
    }

    /**
     * Get the current day, derived from the elapsed game time of this level
     *
     * @return the current day of this level
     * @see #getTime()
     */
    public int getDay() {
        return (int) (this.getTime() / Level.TIME_FULL);
    }

    public boolean isDay() {
        return (getDayTime() < 13184 || getDayTime() > 22800);
    }

    public boolean isNight() {
        return (getDayTime() > 13184 && getDayTime() < 22800);
    }

    private static TimeMarkerData createTimeMarker(long id, String name, int time, int period) {
        final TimeMarkerData marker = new TimeMarkerData();
        marker.setId(id);
        marker.setName(name);
        marker.setTime(time);
        marker.setPeriod(period);
        return marker;
    }

    public boolean isWorldClockPaused() {
        return false;
    }

    /**
     * Set the elapsed game time for this level
     */
    public void setTime(long time) {
        if (isRaining()) {
            if (getTime() % TIME_FULL != time % TIME_FULL) {
                //Day changed
                setRaining(false);
                setThundering(false);
            }
        }
        this.time = time;
        this.skyLightSubtracted = this.calculateSkylightSubtracted(1);
        this.sendTime();
    }

    public boolean isDaytime() {
        return this.skyLightSubtracted < 4;
    }

    public long getCurrentTick() {
        return this.levelCurrentTick;
    }

    public String getName() {
        return this.name;
    }

    public String getFolderPath() {
        return this.folderPath;
    }

    public String getFolderName() {
        return new File(folderPath).getName();
    }

    public void stopTime() {
        this.stopTime = true;
        this.sendTime();
    }

    public void startTime() {
        this.stopTime = false;
        this.sendTime();
    }

    public long getSeed() {
        return this.requireProvider().getSeed();
    }

    public void setSeed(int seed) {
        this.requireProvider().setSeed(seed);
    }

    public void regenerateChunk(int x, int z) {
        ChunkLoader[] chunkLoadersCopy = getChunkLoaders(x, z);
        IChunk chunk = this.requireProvider().getChunk(x, z);
        chunk.setFinalizationState(ChunkFinalizationState.NEEDS_INSTATICKING);
        this.unloadChunk(x, z, false);
        this.cancelUnloadChunkRequest(x, z);
        for (var loader : chunkLoadersCopy) {
            if (loader instanceof Player player) {
                player.onChunkChanged(chunk);
            }
        }
    }

    public void syncRegenerateChunk(int x, int z) {
        ChunkLoader[] chunkLoadersCopy = getChunkLoaders(x, z);
        IChunk chunk = this.requireProvider().getChunk(x, z);
        chunk.setFinalizationState(ChunkFinalizationState.NEEDS_INSTATICKING);
        this.unloadChunk(x, z, false);
        this.cancelUnloadChunkRequest(x, z);

        final LevelProvider levelProvider = requireProvider();
        syncGenerateChunk(x, z);
        levelProvider.setChunk(x, z, this.getChunk(x, z));

        for (var loader : chunkLoadersCopy) {
            if (loader instanceof Player player) {
                player.onChunkChanged(chunk);
            }
        }
    }

    /**
     * Ensures a chunk continues toward network-ready generation state.
     *
     * @param chunkX chunk X
     * @param chunkZ chunk Z
     * @param force whether generation is explicitly requested
     * @return whether generation and initial lighting are complete
     */
    @ApiStatus.Internal
    public boolean prepareChunkLightingForSend(int chunkX, int chunkZ, boolean force) {
        IChunk loadedChunk = getChunkIfLoaded(chunkX, chunkZ);
        if (loadedChunk instanceof Chunk chunk) {
            if (chunk.isGenerationComplete() && chunk.isLightingReady()) return true;
            if (!force && !chunk.claimViewRequest(this.getTick())) return false;
        }

        chunkGenerationManager.requestView(chunkX, chunkZ);
        return false;
    }

    public boolean isChunkGenerating(int x, int z) {
        return this.chunkGenerationManager.isGenerating(x, z);
    }

    public void generateChunk(int x, int z) {
        generateChunk(x, z, false);
    }

    public void generateChunk(int x, int z, boolean force) {
        this.chunkGenerationManager.request(x, z, force);
    }

    public void syncGenerateChunk(int x, int z) {
        IChunk chunk = this.getChunk(x, z, true);

        if (chunk instanceof Chunk concreteChunk && concreteChunk.isGenerationComplete()) return;

        if (chunk instanceof Chunk concreteChunk
                && concreteChunk.getGenerationState() == ChunkGenerationState.NEEDS_GENERATION
                && this.getChunkLoaders(x, z).length == 0) {
            if (this.isChunkGenerating(x, z)) {
                this.chunkGenerationManager.requestTerrain(x, z).join();
            } else {
                this.chunkGenerationManager.generateTerrainSynchronously(chunk);
            }

            return;
        }

        this.chunkGenerationManager.request(x, z, true).join();
    }

    /**
     * Synchronously runs the complete generation pipeline for a chunk.
     *
     * @param x chunk X
     * @param z chunk Z
     */
    @ApiStatus.Internal
    public void syncGenerateChunkFully(int x, int z) {
        this.chunkGenerationManager.request(x, z, true).join();
    }

    private final AtomicBoolean inGarbageCollectionProcess = new AtomicBoolean(false);

    /**
     * Run server memory garbage collection asynchronously
     */
    public void doLevelGarbageCollection(boolean force) {
        if(!inGarbageCollectionProcess.compareAndSet(false, true)) return;
        try {
            //gcBlockInventoryMetaData
            for (var entry : new HashMap<>(this.getBlockMetadata().getBlockMetadataMap()).entrySet()) {
                String key = entry.getKey();
                String[] split = key.split(":", 4);
                if (split.length < 4) {
                    continue;
                }
                String metadataKey = split[3];
                Map<Plugin, MetadataValue> value = entry.getValue();
                if (metadataKey.equals(BlockInventoryHolder.KEY) && value.containsKey(InternalPlugin.INSTANCE)) {
                    Block block = getBlock(Integer.parseInt(split[0]), Integer.parseInt(split[1]), Integer.parseInt(split[2]), false);
                    if (!(block instanceof BlockInventoryHolder)) {
                        this.getBlockMetadata().removeMetadata(block, metadataKey, InternalPlugin.INSTANCE);
                    }
                }
            }

            // remove all invaild block entities.
            if (!blockEntities.isEmpty()) {
                var iter = blockEntities.values().iterator();
                while (iter.hasNext()) {
                    BlockEntity blockEntity = iter.next();
                    if (blockEntity != null) {
                        if (!blockEntity.isValid()) {
                            iter.remove();
                            blockEntity.close();
                        }
                    } else {
                        iter.remove();
                    }
                }
            }

        for (Entity entity : this.entities.values()) {
            if (!isChunkLoaded(entity.getChunkX(), entity.getChunkZ())) {
                removeEntity(entity);
            }
        }

            //gcDeadChunks
            final long now = System.nanoTime();
            for (Map.Entry<Long, ? extends IChunk> entry : requireProvider().getLoadedChunks().entrySet()) {
                long index = entry.getKey();
                IChunk chunk = entry.getValue();
                if (chunk instanceof Chunk concreteChunk) {
                    concreteChunk.expireNetworkPayloads(now);
                }
                if (!this.unloadQueue.containsKey(index)) {
                    int X = chunk.getX();
                    int Z = chunk.getZ();
                    this.unloadChunkRequest(X, Z, true);
                }
            }
            long next = this.tickTime + 50;
            long current = System.currentTimeMillis();
            if (next - 5 > current || force) {
                long allocated = (next - current) - 1;
                boolean forceUnload = force;
                if(!forceUnload) {
                    double maxChunkLength = 0;
                    for(Player player : getPlayers().values()) maxChunkLength += Math.PI * Math.pow(player.getViewDistance(), 2);
                    float margin = getServer().getSettings().performanceSettings().forceGCpercentage();
                    if(maxChunkLength > 0 && this.unloadQueue.size() > maxChunkLength * margin) forceUnload = true;
                }
                this.unloadChunks(allocated, forceUnload);
            }
        } finally {
            inGarbageCollectionProcess.set(false);
        }
    }

    public void unloadChunks() {
        this.unloadChunks(false);
    }

    public void unloadChunks(boolean force) {
        this.unloadChunks(16, force);
    }


    private void unloadChunks(long allocatedTime, boolean force) {
        long now = System.currentTimeMillis();
        while (!this.unloadQueue.isEmpty() && (System.currentTimeMillis() - now < allocatedTime || force)) {
            int unloaded = this.unloadChunksAndCount(force ? 256 : 16, force);
            if (unloaded <= 0) {
                break;
            }
        }
    }

    public void unloadChunks(int maxUnload, boolean force) {
        this.unloadChunksAndCount(maxUnload, force);
    }

    private int unloadChunksAndCount(int maxUnload, boolean force) {
        int unloaded = 0;

        if (!this.unloadQueue.isEmpty()) {
            long now = System.currentTimeMillis();

            LongList toRemove = new LongArrayList();
            for (var entry : unloadQueue.fastEntrySet()) {
                long index = entry.getLongKey();
                if (isChunkInUse(index)) {
                    continue;
                }
                if (!force) {
                    long time = entry.getValue();
                    if (maxUnload <= 0) {
                        break;
                    } else if (time > (now - Server.getInstance().getSettings().levelSettings().chunkUnloadDelay())) {
                        continue;
                    }
                } else if (maxUnload <= 0) {
                    break;
                }

                maxUnload--;
                toRemove.add(index);
            }

            int size = toRemove.size();
            if(size > 0) {
                Set<IChunk> chunksToSave = toRemove.stream()
                        .map(index -> getChunkIfLoaded(getHashX(index), getHashZ(index)))
                        .filter(Objects::nonNull)
                        .collect(Collectors.toUnmodifiableSet());

                if (!chunksToSave.isEmpty() && getAutoSave()) {
                    for (IChunk c : chunksToSave) {
                        if (!c.hasChanged()) {
                            continue;
                        }
                        for (BlockEntity be : c.getBlockEntities().values()) {
                            if (!be.closed) {
                                be.saveNBT();
                                be.serializationSnapshot = be.getNbt().copy();
                            }
                        }
                        for (Entity e : c.getEntities().values()) {
                            if (!(e instanceof Player) && !e.closed) {
                                e.saveNBT();
                                e.serializationSnapshot = e.getNbt().copy();
                            }
                        }
                    }
                    // Serialized on this thread: waiting on the compute pool would tie the tick to
                    // world generation, which keeps that pool busy while players join
                    requireProvider().saveChunks(chunksToSave, this.server.getChunkIoExecutor());
                }

                for (int i = 0; i < size; i++) {
                    long index = toRemove.getLong(i);
                    int X = getHashX(index);
                    int Z = getHashZ(index);

                    if (this.unloadChunk(X, Z, true, false)) {
                        this.unloadQueue.remove(index);
                        unloaded++;
                    }
                }
            }
        }

        return unloaded;
    }

    @Override
    public void setMetadata(String metadataKey, MetadataValue newMetadataValue) {
        this.server.getLevelMetadata().setMetadata(this, metadataKey, newMetadataValue);
    }

    @Override
    public List<MetadataValue> getMetadata(String metadataKey) {
        return this.server.getLevelMetadata().getMetadata(this, metadataKey);
    }

    @Override
    public MetadataValue getMetadata(String metadataKey, Plugin plugin) {
        return this.server.getLevelMetadata().getMetadata(this, metadataKey, plugin);
    }

    @Override
    public boolean hasMetadata(String metadataKey) {
        return this.server.getLevelMetadata().hasMetadata(this, metadataKey);
    }

    @Override
    public boolean hasMetadata(String metadataKey, Plugin plugin) {
        return this.server.getLevelMetadata().hasMetadata(this, metadataKey, plugin);
    }

    @Override
    public void removeMetadata(String metadataKey, Plugin owningPlugin) {
        this.server.getLevelMetadata().removeMetadata(this, metadataKey, owningPlugin);
    }

    public void addPlayerMovement(Entity entity, double x, double y, double z, double yaw, double pitch, double headYaw) {
        final MovePlayerPacket packet = new MovePlayerPacket();
        packet.setPlayerRuntimeID(entity.runtimeId());
        packet.setPosition(org.cloudburstmc.math.vector.Vector3f.from(x, y, z));
        packet.setRotation(org.cloudburstmc.math.vector.Vector3f.from(pitch, yaw, headYaw));
        if (entity.riding != null) {
            packet.setRidingRuntimeID(entity.riding.runtimeId());
            packet.setPositionMode(PositionMode.ONLY_HEAD_ROT);
        } else {
            packet.setPositionMode(PositionMode.NORMAL);
        }

        Server.broadcastPacket(entity.getViewers().values(), packet);
    }

    public void addEntityMovement(Entity entity, double x, double y, double z, double yaw, double pitch, double headYaw) {
        final MoveActorDeltaPacket packet = new MoveActorDeltaPacket();
        final MoveActorDeltaData data = new MoveActorDeltaData();
        data.setActorRuntimeID(entity.runtimeId());

        if (entity.lastX != x) {
            data.setNewPositionX((float) x);
            packet.getFlags().add(MoveActorDeltaPacket.Flag.HAS_X);
        }
        if (entity.lastY != y) {
            data.setNewPositionY((float) y);
            packet.getFlags().add(MoveActorDeltaPacket.Flag.HAS_Y);
        }
        if (entity.lastZ != z) {
            data.setNewPositionZ((float) z);
            packet.getFlags().add(MoveActorDeltaPacket.Flag.HAS_Z);
        }
        if (entity.lastPitch != pitch) {
            data.setRotationX((float) pitch);
            packet.getFlags().add(MoveActorDeltaPacket.Flag.HAS_PITCH);
        }
        if (entity.lastYaw != yaw) {
            data.setRotationY((float) yaw);
            packet.getFlags().add(MoveActorDeltaPacket.Flag.HAS_YAW);
        }
        if (entity.lastHeadYaw != headYaw) {
            data.setRotationYHead((float) headYaw);
            packet.getFlags().add(MoveActorDeltaPacket.Flag.HAS_HEAD_YAW);
        }
        data.setOnGround(entity.onGround);

        packet.setMoveData(data);

        Server.broadcastPacket(entity.getViewers().values(), packet);
    }

    public boolean isRaining() {
        return this.raining;
    }

    public boolean setRaining(boolean raining) {
        WeatherChangeEvent ev = new WeatherChangeEvent(this, raining);
        this.getServer().getPluginManager().callEvent(ev);

        if (ev.isCancelled()) {
            return false;
        }

        if (!raining && this.thundering && !setThundering(false)) {
            return false;
        }

        this.raining = raining;
        this.rainLevel = raining
                ? ThreadLocalRandom.current().nextFloat() * 0.5f + 0.3f
                : 0.0f;

        final LevelEventPacket pk = new LevelEventPacket();
        if (raining) {
            pk.setType(LevelEvent.START_RAINING);
            int time = ThreadLocalRandom.current().nextInt(12000) + 12000;// These numbers are from Minecraft
            pk.setData(weatherLevelData(this.rainLevel));
            setRainTime(time);
        } else {
            pk.setType(LevelEvent.STOP_RAINING);
            setRainTime(ThreadLocalRandom.current().nextInt(168000) + 12000);
        }
        pk.setPosition(org.cloudburstmc.math.vector.Vector3f.ZERO);

        for (var p : this.getPlayers().values()) {
            p.setShownWeather(raining
                    ? (this.thundering ? WeatherDisplay.THUNDER : WeatherDisplay.RAIN)
                    : WeatherDisplay.NONE);
            p.sendPacket(pk);
        }

        return true;
    }

    public int getRainTime() {
        return this.rainTime;
    }


    public void setRainTime(int rainTime) {
        this.rainTime = rainTime;
    }

    public boolean isThundering() {
        return isRaining() && this.thundering;
    }

    public boolean setThundering(boolean thundering) {
        ThunderChangeEvent ev = new ThunderChangeEvent(this, thundering);
        this.getServer().getPluginManager().callEvent(ev);

        if (ev.isCancelled()) {
            return false;
        }

        if (thundering && !isRaining() && !setRaining(true)) {
            return false;
        }

        this.thundering = thundering;
        this.lightningLevel = thundering
                ? ThreadLocalRandom.current().nextFloat() * 0.4f + 0.3f
                : 0.0f;
        if (thundering) {
            this.rainLevel = 1.0f;
        }

        final LevelEventPacket pk = new LevelEventPacket();
        final LevelEventPacket rainPk;
        // These numbers are from Minecraft
        if (thundering) {
            rainPk = new LevelEventPacket();
            rainPk.setType(LevelEvent.START_RAINING);
            rainPk.setData(weatherLevelData(this.rainLevel));
            rainPk.setPosition(org.cloudburstmc.math.vector.Vector3f.ZERO);

            pk.setType(LevelEvent.START_THUNDERSTORM);
            int time = ThreadLocalRandom.current().nextInt(12000) + 3600;
            pk.setData(weatherLevelData(this.lightningLevel));
            setThunderTime(time);
        } else {
            rainPk = null;
            pk.setType(LevelEvent.STOP_THUNDERSTORM);
            setThunderTime(ThreadLocalRandom.current().nextInt(168000) + 12000);
        }
        pk.setPosition(org.cloudburstmc.math.vector.Vector3f.ZERO);

        for (var p : this.getPlayers().values()) {
            p.setShownWeather(thundering
                    ? WeatherDisplay.THUNDER
                    : (this.raining ? WeatherDisplay.RAIN : WeatherDisplay.NONE));
            if (rainPk != null) {
                p.sendPacket(rainPk);
            }
            p.sendPacket(pk);
        }

        return true;
    }

    public int getThunderTime() {
        return this.thunderTime;
    }

    public void setThunderTime(int thunderTime) {
        this.thunderTime = thunderTime;
    }

    public void sendWeather(Player[] players) {
        if (players == null) {
            players = this.getPlayers().values().toArray(Player.EMPTY_ARRAY);
        }

        final LevelEventPacket pk = new LevelEventPacket();
        if (this.isRaining()) {
            pk.setType(LevelEvent.START_RAINING);
            pk.setData(weatherLevelData(this.rainLevel));
        } else {
            pk.setType(LevelEvent.STOP_RAINING);
        }
        pk.setPosition(org.cloudburstmc.math.vector.Vector3f.ZERO);

        Server.broadcastPacket(players, pk);

        if (this.isThundering()) {
            pk.setType(LevelEvent.START_THUNDERSTORM);
            pk.setData(weatherLevelData(this.lightningLevel));
        } else {
            pk.setType(LevelEvent.STOP_THUNDERSTORM);
        }
        pk.setPosition(org.cloudburstmc.math.vector.Vector3f.ZERO);

        Server.broadcastPacket(players, pk);

        final WeatherDisplay shown;
        if (this.isThundering()) {
            shown = WeatherDisplay.THUNDER;
        } else if (this.isRaining()) {
            shown = WeatherDisplay.RAIN;
        } else {
            shown = WeatherDisplay.NONE;
        }
        for (Player player : players) {
            player.setShownWeather(shown);
        }
    }

    public void sendWeather(Player player) {
        if (player != null) {
            this.sendWeather(new Player[]{player});
        }
    }

    public void sendWeather(Collection<Player> players) {
        if (players == null) {
            players = this.getPlayers().values();
        }
        this.sendWeather(players.toArray(Player.EMPTY_ARRAY));
    }

    private static int weatherLevelData(float level) {
        return (int) Math.ceil(MathHelper.clamp(level, 0.0f, 1.0f) * 65535.0f);
    }

    public final DimensionData getDimensionData() {
        return generator.getDimensionData();
    }

    public int getDimension() {
        return getDimensionData().getDimensionId();
    }

    public int getDimensionCount() {
        return dimensionCount;
    }

    public final boolean isOverWorld() {
        return getDimension() == 0;
    }

    public final boolean isNether() {
        return getDimension() == 1;
    }

    public final boolean isTheEnd() {
        return getDimension() == 2;
    }

    public final boolean isYInRange(int y) {
        return y >= getMinHeight() && y <= getMaxHeight();
    }

    public boolean canBlockSeeSky(Vector3 pos) {
        return this.getHighestBlockAt(pos.getFloorX(), pos.getFloorZ()) < pos.getY();
    }

    /**
     * Minimum height where blocks can be placed
     */
    public int getMinHeight() {
        return getDimensionData().getMinHeight();
    }

    /**
     * The maximum height at which blocks can be placed
     */
    public int getMaxHeight() {
        return getDimensionData().getMaxHeight();
    }

    public int getStrongPower(Vector3 pos, BlockFace direction) {
        return this.getBlock(pos).getStrongPower(direction);
    }

    public int getStrongPower(Vector3 pos) {
        // The old guard built a Block purely to run an instanceof, and did so even when pos already
        // was one, because || only short-circuits on a true left side.
        if (pos instanceof Block block) {
            if (block instanceof BlockPistonBase) return 0;
        } else if (this.getBlock(pos) instanceof BlockPistonBase) {
            return 0;
        }

        int i = 0;
        for (BlockFace face : BlockFace.getValues()) {
            i = Math.max(i, this.getStrongPower(temporalVector.setComponentsAdding(pos, face), face));

            if (i >= 15) {
                return i;
            }
        }

        return i;
    }

    public boolean isSidePowered(Vector3 pos, BlockFace face) {
        return this.getRedstonePower(pos, face) > 0;
    }

    /**
     * Get the block redstone power can output.
     *
     * @param pos  the block pos
     * @param face Only be used on block with not isNormalBlock, such as redstone torch
     */
    public int getRedstonePower(Vector3 pos, BlockFace face) {
        Block block;

        if (pos instanceof Block b) {
            block = b;
        } else {
            block = this.getBlock(pos);
        }

        // target is a power source for projectile hits, but it still conducts like any solid block
        if (block instanceof BlockTarget) {
            return Math.max(block.getWeakPower(face), this.getStrongPower(pos));
        }

        return block.isNormalBlock() ? this.getStrongPower(pos) : block.getWeakPower(face);
    }

    public boolean isBlockPowered(Vector3 pos) {
        for (BlockFace face : BlockFace.getValues()) {
            if (this.getRedstonePower(temporalVector.setComponentsAdding(pos, face), face) > 0) {
                return true;
            }
        }

        return false;
    }

    public int isBlockIndirectlyGettingPowered(Vector3 pos) {
        int power = 0;

        for (BlockFace face : BlockFace.getValues()) {
            int blockPower = this.getRedstonePower(temporalVector.setComponentsAdding(pos, face), face);

            if (blockPower >= 15) {
                return 15;
            }

            if (blockPower > power) {
                power = blockPower;
            }
        }

        return power;
    }

    public boolean isAreaLoaded(AxisAlignedBB bb) {
        if (bb.getMaxY() < (isOverWorld() ? -64 : 0) || bb.getMinY() >= (isOverWorld() ? 320 : 256)) {
            return false;
        }
        int minX = NukkitMath.floorDouble(bb.getMinX()) >> 4;
        int minZ = NukkitMath.floorDouble(bb.getMinZ()) >> 4;
        int maxX = NukkitMath.floorDouble(bb.getMaxX()) >> 4;
        int maxZ = NukkitMath.floorDouble(bb.getMaxZ()) >> 4;

        for (int x = minX; x <= maxX; ++x) {
            for (int z = minZ; z <= maxZ; ++z) {
                if (!this.isChunkLoaded(x, z)) {
                    return false;
                }
            }
        }

        return true;
    }

    public int getRandomTickState() {
        int value = (this.randomTickState += 0x9E3779B9);

        value ^= value >>> 16;
        value *= 0x85EBCA6B;
        value ^= value >>> 13;
        value *= 0xC2B2AE35;
        value ^= value >>> 16;

        return value;
    }

    public boolean createPortal(Block target) {
        if (this.getDimension() == DIMENSION_THE_END) return false;
        int maxPortalSize = 23;
        if (this.createPortalAtBase(target, maxPortalSize)) {
            return true;
        }

        return this.createPortalBelow(target.asBlockVector3(), maxPortalSize);
    }

    private boolean createPortalBelow(BlockVector3 vector, int maxPortalSize) {
        for (int offset = 0; offset < maxPortalSize; offset++) {
            Block block = this.getBlock(vector.subtract(0, offset, 0).asVector3());
            if (block.getId().equals(BlockID.OBSIDIAN)) {
                return this.createPortalAtBase(block, maxPortalSize);
            } else if (!block.isAir()) {
                return false;
            }
        }
        return false;
    }

    private boolean createPortalAtBase(Block target, int maxPortalSize) {
        if (!target.getId().equals(BlockID.OBSIDIAN)) {
            return false;
        }
        final int targX = target.getFloorX();
        final int targY = target.getFloorY();
        final int targZ = target.getFloorZ();
        //check if there's air above (at least 3 blocks)
        for (int i = 1; i < 4; i++) {
            if (!this.getBlock(targX, targY + i, targZ).isAir()) {
                return false;
            }
        }
        int sizePosX = 0;
        int sizeNegX = 0;
        int sizePosZ = 0;
        int sizeNegZ = 0;
        for (int i = 1; i < maxPortalSize; i++) {
            if (this.getBlock(targX + i, targY, targZ).getId().equals(BlockID.OBSIDIAN)) {
                sizePosX++;
            } else {
                break;
            }
        }
        for (int i = 1; i < maxPortalSize; i++) {
            if (this.getBlock(targX - i, targY, targZ).getId().equals(BlockID.OBSIDIAN)) {
                sizeNegX++;
            } else {
                break;
            }
        }
        for (int i = 1; i < maxPortalSize; i++) {
            if (this.getBlock(targX, targY, targZ + i).getId().equals(BlockID.OBSIDIAN)) {
                sizePosZ++;
            } else {
                break;
            }
        }
        for (int i = 1; i < maxPortalSize; i++) {
            if (this.getBlock(targX, targY, targZ - i).getId().equals(BlockID.OBSIDIAN)) {
                sizeNegZ++;
            } else {
                break;
            }
        }
        //plus one for target block
        int sizeX = sizePosX + sizeNegX + 1;
        int sizeZ = sizePosZ + sizeNegZ + 1;
        if (sizeX >= 2 && sizeX <= maxPortalSize) {
            //start scan from 1 block above base
            //find pillar or end of portal to start scan
            int scanX = targX;
            int scanY = targY + 1;
            int scanZ = targZ;
            for (int i = 0; i < sizePosX + 1; i++) {
                //this must be air
                if (!this.getBlock(scanX + i, scanY, scanZ).isAir()) {
                    return false;
                }
                if (this.getBlock(scanX + i + 1, scanY, scanZ).getId().equals(BlockID.OBSIDIAN)) {
                    scanX += i;
                    break;
                }
            }
            //make sure that the above loop finished
            if (!this.getBlock(scanX + 1, scanY, scanZ).getId().equals(BlockID.OBSIDIAN)) {
                return false;
            }

            int innerWidth = 0;
            LOOP:
            for (int i = 0; i < maxPortalSize - 2; i++) {
                String id = this.getBlock(scanX - i, scanY, scanZ).getId();
                switch (id) {
                    case BlockID.AIR:
                        innerWidth++;
                        break;
                    case BlockID.OBSIDIAN:
                        break LOOP;
                    default:
                        return false;
                }
            }
            int innerHeight = 0;
            LOOP:
            for (int i = 0; i < maxPortalSize - 2; i++) {
                String id = this.getBlock(scanX, scanY + i, scanZ).getId();
                switch (id) {
                    case BlockID.AIR:
                        innerHeight++;
                        break;
                    case BlockID.OBSIDIAN:
                        break LOOP;
                    default:
                        return false;
                }
            }
            if (!(innerWidth <= maxPortalSize - 2
                    && innerWidth >= 2
                    && innerHeight <= maxPortalSize - 2
                    && innerHeight >= 3)) {
                return false;
            }

            for (int height = 0; height < innerHeight + 1; height++) {
                if (height == innerHeight) {
                    for (int width = 0; width < innerWidth; width++) {
                        if (!this.getBlock(scanX - width, scanY + height, scanZ).getId().equals(BlockID.OBSIDIAN)) {
                            return false;
                        }
                    }
                } else {
                    if (!this.getBlock(scanX + 1, scanY + height, scanZ).getId().equals(BlockID.OBSIDIAN)
                            || !this.getBlock(scanX - innerWidth, scanY + height, scanZ).getId().equals(BlockID.OBSIDIAN)) {
                        return false;
                    }

                    for (int width = 0; width < innerWidth; width++) {
                        if (!this.getBlock(scanX - width, scanY + height, scanZ).isAir()) {
                            return false;
                        }
                    }
                }
            }

            for (int width = 0; width < innerWidth; width++) {
                if (!this.getBlock(scanX - width, scanY - 1, scanZ).getId().equals(BlockID.OBSIDIAN)) {
                    return false;
                }
            }

            for (int height = 0; height < innerHeight; height++) {
                for (int width = 0; width < innerWidth; width++) {
                    this.setBlock(new Vector3(scanX - width, scanY + height, scanZ), Block.get(BlockID.PORTAL).setPropertyValue(CommonBlockProperties.PORTAL_AXIS, PortalAxis.X));
                }
            }

            if (portalManager != null) {
                portalManager.registerPortal(this, new BlockVector3(scanX - innerWidth + 1, scanY, scanZ), innerWidth, innerHeight, 1, 0);
            }
            this.addSound(target, Sound.FIRE_IGNITE);
            return true;
        } else if (sizeZ >= 2 && sizeZ <= maxPortalSize) {
            //start scan from 1 block above base
            //find pillar or end of portal to start scan
            int scanX = targX;
            int scanY = targY + 1;
            int scanZ = targZ;
            for (int i = 0; i < sizePosZ + 1; i++) {
                //this must be air
                if (!this.getBlock(scanX, scanY, scanZ + i).isAir()) {
                    return false;
                }
                if (this.getBlock(scanX, scanY, scanZ + i + 1).getId().equals(BlockID.OBSIDIAN)) {
                    scanZ += i;
                    break;
                }
            }
            //make sure that the above loop finished
            if (!this.getBlock(scanX, scanY, scanZ + 1).getId().equals(BlockID.OBSIDIAN)) {
                return false;
            }

            int innerWidth = 0;
            LOOP:
            for (int i = 0; i < maxPortalSize - 2; i++) {
                String id = this.getBlock(scanX, scanY, scanZ - i).getId();
                switch (id) {
                    case BlockID.AIR:
                        innerWidth++;
                        break;
                    case BlockID.OBSIDIAN:
                        break LOOP;
                    default:
                        return false;
                }
            }
            int innerHeight = 0;
            LOOP:
            for (int i = 0; i < maxPortalSize - 2; i++) {
                String id = this.getBlock(scanX, scanY + i, scanZ).getId();
                switch (id) {
                    case BlockID.AIR:
                        innerHeight++;
                        break;
                    case BlockID.OBSIDIAN:
                        break LOOP;
                    default:
                        return false;
                }
            }
            if (!(innerWidth <= maxPortalSize - 2
                    && innerWidth >= 2
                    && innerHeight <= maxPortalSize - 2
                    && innerHeight >= 3)) {
                return false;
            }

            for (int height = 0; height < innerHeight + 1; height++) {
                if (height == innerHeight) {
                    for (int width = 0; width < innerWidth; width++) {
                        if (!this.getBlock(scanX, scanY + height, scanZ - width).getId().equals(BlockID.OBSIDIAN)) {
                            return false;
                        }
                    }
                } else {
                    if (!this.getBlock(scanX, scanY + height, scanZ + 1).getId().equals(BlockID.OBSIDIAN)
                            || !this.getBlock(scanX, scanY + height, scanZ - innerWidth).getId().equals(BlockID.OBSIDIAN)) {
                        return false;
                    }

                    for (int width = 0; width < innerWidth; width++) {
                        if (!this.getBlock(scanX, scanY + height, scanZ - width).isAir()) {
                            return false;
                        }
                    }
                }
            }

            for (int width = 0; width < innerWidth; width++) {
                if (!this.getBlock(scanX, scanY - 1, scanZ - width).getId().equals(BlockID.OBSIDIAN)) {
                    return false;
                }
            }

            for (int height = 0; height < innerHeight; height++) {
                for (int width = 0; width < innerWidth; width++) {
                    this.setBlock(new Vector3(scanX, scanY + height, scanZ - width), Block.get(BlockID.PORTAL).setPropertyValue(CommonBlockProperties.PORTAL_AXIS, PortalAxis.Z));
                }
            }

            if (portalManager != null) {
                portalManager.registerPortal(this, new BlockVector3(scanX, scanY, scanZ - innerWidth + 1), innerWidth, innerHeight, 0, 1);
            }
            this.addSound(target, Sound.FIRE_IGNITE);
            return true;
        }

        return false;
    }

    public boolean isRayCollidingWithBlocks(double srcX, double srcY, double srcZ, double dstX, double dstY, double dstZ, double stepSize) {
        Vector3 direction = new Vector3(dstX - srcX, dstY - srcY, dstZ - srcZ);
        if (direction.x == 0.0 && direction.y == 0.0 && direction.z == 0.0) {
            return false;
        }

        double length = direction.length();
        Vector3 normalizedDirection = direction.divide(length);

        for (double t = 0.0; t < length; t += stepSize) {
            double rayX = srcX + normalizedDirection.x * t;
            double rayY = srcY + normalizedDirection.y * t;
            double rayZ = srcZ + normalizedDirection.z * t;
            int x = NukkitMath.floorDouble(rayX);
            int y = NukkitMath.floorDouble(rayY);
            int z = NukkitMath.floorDouble(rayZ);

            Block block = getBlock(x, y, z);
            if (block != null && !block.canPassThrough() && block.getCollisionBoundingBox() != null) {
                AxisAlignedBB bb = block.getCollisionBoundingBox();
                if (bb.isVectorInside(rayX, rayY, rayZ)) {
                    return true;
                }
            }
        }

        return false; // No collision with any blocks
    }

    public float getBlockDensity(Vector3 source, AxisAlignedBB boundingBox) {
        if (boundingBox.isVectorInside(source)) {
            return 1.0f;
        }

        double diffX = boundingBox.getMaxX() - boundingBox.getMinX();
        double diffY = boundingBox.getMaxY() - boundingBox.getMinY();
        double diffZ = boundingBox.getMaxZ() - boundingBox.getMinZ();
        double xInterval = 1 / (diffX * 2 + 1);
        double yInterval = 1 / (diffY * 2 + 1);
        double zInterval = 1 / (diffZ * 2 + 1);

        if (xInterval < 0.0 || yInterval < 0.0 || zInterval < 0.0) {
            return 0.0f;
        }

        double xOffset = boundingBox.getMinX() + (1 - Math.floor(1 / xInterval) * xInterval) / 2;
        double yOffset = boundingBox.getMinY();
        double zOffset = boundingBox.getMinZ() + (1 - Math.floor(1 / zInterval) * zInterval) / 2;

        int visibleBlocks = 0;
        int totalBlocks = 0;

        for (float x = 0; x <= 1; x = (float) ((double) x + xInterval)) {
            final double fromX = Math.fma(x, diffX, xOffset);
            for (float y = 0; y <= 1; y = (float) ((double) y + yInterval)) {
                final double fromY = Math.fma(y, diffY, yOffset);
                for (float z = 0; z <= 1; z = (float) ((double) z + zInterval)) {
                    totalBlocks++;
                    final double fromZ = Math.fma(z, diffZ, zOffset);

                    if (!this.isRayCollidingWithBlocks(source.x, source.y, source.z, fromX, fromY, fromZ, 0.3)) {
                        visibleBlocks++;
                    }
                }
            }
        }
        return (float) visibleBlocks / (float) totalBlocks;
    }

    public CircuitSystem getCircuitSystem() {
        return this.circuitSystem;
    }

    public VibrationManager getVibrationManager() {
        return this.vibrationManager;
    }

    public VillageManager getVillageManager() {
        return this.villageManager;
    }

    public int ensureY(final int y) {
        return Math.max(Math.min(y, getDimensionData().getMaxHeight()), getDimensionData().getMinHeight());
    }

    /**
     * Is anti-xray enabled.
     */
    public boolean isAntiXrayEnabled() {
        return this.antiXraySystem != null;
    }

    public int getTick() {
        return getServer().isLevelThreadMode() ? this.getBaseTickGameLoop().getTick() : getServer().getTick();
    }

    /**
     * Actual level ticks executed per wall-clock second, sampled over a ~1-second window.
     * Unlike {@link GameLoop#getTps()} (a per-tick capacity estimate clamped to the target),
     * this reflects what the loop really achieved. 0 until the first window completes.
     */
    public float getMeasuredTps() {
        return measuredTps;
    }

    /**
     * enable the anti-xray system.
     */
    public void setAntiXrayEnabled(boolean antiXrayEnabled) {
        if (antiXrayEnabled) {
            if (antiXraySystem == null) {
                this.antiXraySystem = new AntiXraySystem(this);
            }
        } else {
            this.antiXraySystem = null;
        }
    }

    public AntiXraySystem getAntiXraySystem() {
        return antiXraySystem;
    }

    @Override
    public String toString() {
        return "Level{" +
                "name='" + name + '\'' +
                ", dimension=" + getDimension() +
                '}';
    }

    @AllArgsConstructor
    @Data
    public static class QueuedUpdate {
        @NotNull
        private Block block;
        private BlockFace neighbor;
    }

    @ApiStatus.Internal
    public enum WeatherDisplay {
        NONE,
        RAIN,
        THUNDER
    }

    /**
     * Returns the Nether coordinate scale for this level.
     * Delegates to the LevelProvider for custom portal ratios
     * Falls back to the vanilla default of 8 if the provider does not expose it.
     */
    public int getNetherScale() {
        LevelProvider provider = this.requireProvider();
        if (provider instanceof LevelDBProvider dbProvider) {
            return dbProvider.getNetherScale();
        }
        return 8;
    }
}
