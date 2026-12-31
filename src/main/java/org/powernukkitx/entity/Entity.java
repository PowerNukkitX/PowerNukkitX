package org.powernukkitx.entity;

import org.powernukkitx.Player;
import org.powernukkitx.PlayerHandle;
import org.powernukkitx.Server;
import org.powernukkitx.command.CommandSender;
import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockAir;
import org.powernukkitx.block.BlockBubbleColumn;
import org.powernukkitx.block.BlockEndPortal;
import org.powernukkitx.block.BlockFence;
import org.powernukkitx.block.BlockFire;
import org.powernukkitx.block.BlockFlowingLava;
import org.powernukkitx.block.BlockFlowingWater;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.block.BlockTurtleEgg;
import org.powernukkitx.blockentity.BlockEntityPistonArm;
import org.powernukkitx.entity.ai.memory.CoreMemoryTypes;
import org.powernukkitx.entity.components.*;
import org.powernukkitx.entity.custom.CustomEntity;
import org.powernukkitx.entity.custom.CustomEntityComponents;
import org.powernukkitx.entity.custom.CustomEntityDefinition;
import org.powernukkitx.entity.data.property.BooleanEntityProperty;
import org.powernukkitx.entity.data.property.EntityProperty;
import org.powernukkitx.entity.data.property.EnumEntityProperty;
import org.powernukkitx.entity.data.property.FloatEntityProperty;
import org.powernukkitx.entity.data.property.IntEntityProperty;
import org.powernukkitx.entity.effect.Effect;
import org.powernukkitx.entity.effect.EffectType;
import org.powernukkitx.entity.item.EntityArmorStand;
import org.powernukkitx.entity.item.EntityItem;
import org.powernukkitx.entity.item.EntityVehicle;
import org.powernukkitx.entity.mob.EntityBoss;
import org.powernukkitx.entity.mob.EntityEnderDragon;
import org.powernukkitx.entity.passive.EntityNpc;
import org.powernukkitx.entity.projectile.EntityProjectile;
import org.powernukkitx.event.Event;
import org.powernukkitx.event.block.FarmLandDecayEvent;
import org.powernukkitx.event.entity.*;
import org.powernukkitx.event.entity.EntityDamageEvent.DamageCause;
import org.powernukkitx.event.entity.EntityPortalEnterEvent.PortalType;
import org.powernukkitx.event.player.PlayerInteractEvent;
import org.powernukkitx.event.player.PlayerInteractEvent.Action;
import org.powernukkitx.event.player.PlayerTeleportEvent;
import org.powernukkitx.inventory.InventoryHolder;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemTotemOfUndying;
import org.powernukkitx.item.enchantment.Enchantment;
import org.powernukkitx.level.GameRule;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Location;
import org.powernukkitx.level.ParticleEffect;
import org.powernukkitx.level.Position;
import org.powernukkitx.level.Sound;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.level.format.leveldb.LevelDBProvider;
import org.powernukkitx.level.generator.ChunkGenerationState;
import org.powernukkitx.level.particle.ExplodeParticle;
import org.powernukkitx.level.particle.HappyVillagerParticle;
import org.powernukkitx.level.vibration.VibrationEvent;
import org.powernukkitx.level.vibration.VibrationType;
import org.powernukkitx.math.AxisAlignedBB;
import org.powernukkitx.math.BlockFace;
import org.powernukkitx.math.MathHelper;
import org.powernukkitx.math.NukkitMath;
import org.powernukkitx.math.SimpleAxisAlignedBB;
import org.powernukkitx.math.Vector2;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.math.Vector3f;
import org.powernukkitx.metadata.MetadataValue;
import org.powernukkitx.metadata.Metadatable;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.FloatTag;
import org.powernukkitx.nbt.tag.ListTag;
import org.powernukkitx.nbt.tag.StringTag;
import org.powernukkitx.network.SharedPacket;
import org.powernukkitx.plugin.Plugin;
import org.powernukkitx.registry.EntityRegistry;
import org.powernukkitx.registry.Registries;
import org.powernukkitx.scheduler.Task;
import org.powernukkitx.tags.ItemTags;
import org.powernukkitx.utils.ChunkException;
import org.powernukkitx.utils.DynamicProperties;
import org.powernukkitx.utils.Hash;
import org.powernukkitx.utils.Identifier;
import org.powernukkitx.utils.PortalHelper;
import org.powernukkitx.utils.TextFormat;
import org.powernukkitx.utils.Utils;

import org.cloudburstmc.math.vector.Vector2f;
import org.cloudburstmc.protocol.bedrock.data.ActorLinkType;
import org.cloudburstmc.protocol.bedrock.data.ActorSwingSource;
import org.cloudburstmc.protocol.bedrock.data.LevelEvent;
import org.cloudburstmc.protocol.bedrock.data.SoundEvent;
import org.cloudburstmc.protocol.bedrock.data.actor.ActorDataMap;
import org.cloudburstmc.protocol.bedrock.data.actor.ActorDataType;
import org.cloudburstmc.protocol.bedrock.data.actor.ActorDataTypes;
import org.cloudburstmc.protocol.bedrock.data.actor.ActorEvent;
import org.cloudburstmc.protocol.bedrock.data.actor.ActorFlags;
import org.cloudburstmc.protocol.bedrock.data.actor.ActorLink;
import org.cloudburstmc.protocol.bedrock.data.actor.MoveActorAbsoluteData;
import org.cloudburstmc.protocol.bedrock.data.actor.PropertySyncData;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import com.google.common.collect.Iterables;
import lombok.extern.slf4j.Slf4j;

import java.awt.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;
import java.util.random.RandomGenerator;

import static org.cloudburstmc.protocol.bedrock.data.actor.ActorDataTypes.AIR_SUPPLY;

/**
 * @author MagicDroidX
 */
@Slf4j
public abstract class Entity extends Location implements Metadatable, EntityID {
    public static final Entity[] EMPTY_ARRAY = new Entity[0];
    protected final ActorDataMap actorDataMap = new ActorDataMap();
    public static AtomicLong entityCount = new AtomicLong(1);
    public final List<Entity> passengers = new ArrayList<>();
    public final AxisAlignedBB offsetBoundingBox = new SimpleAxisAlignedBB(0, 0, 0, 0, 0, 0);
    protected final Map<Integer, Player> hasSpawned = new ConcurrentHashMap<>();
    protected final Map<EffectType, Effect> effects = new ConcurrentHashMap<>();
    /**
     * Who is this entity riding on
     */
    public static final String NBT_LINKS_TAG = "LinksTag";
    public static final String NBT_LINK_ENTITY_ID = "entityID";
    public static final String NBT_LINK_ID = "linkID";
    public final float SEATED_FACTOR = 0.75308642f;
    public Entity riding = null;
    private int passengerCount = 0;
    private final Map<Long, Integer> persistedActorLinkIds = new HashMap<>();
    private boolean actorLinksDirty;
    protected Vector3f seatRawOffset;

    /**
     * Lead system
     */
    protected Entity leashedTo = null;
    protected UUID leashHolderUuid = null;
    protected Vector3 leashKnotPos = null;
    private Vector3 leashFollowTarget = null;
    private static final double LEASH_BREAK_DISTANCE = 10.0;
    private static final long LEASH_HOLDER_RETRY_NANOS = 1_000_000_000L;
    private static final long LEASH_HOLDER_TIMEOUT_NANOS = 5_000_000_000L;
    private long leashHolderMissingNanos;
    private long leashHolderRetryNanos;

    /**
     * The entity is this targeting to
     */
    public Entity targetEntity = null;

    /**
     * Tolerance factor to compute onGround state
     */
    private static final double GROUND_PROBE_DEPTH = 0.06d; // ~1/16 block
    private static final double GROUND_EPS = 1.0e-4;        // tolerant eps for BB rounding

    public final static float DEFAULT_SPEED = 0.1f;
    public final static float DEFAULT_FLYING_SPEED = 0.03f;
    public final static float DEFAULT_UNDER_WATER_SPEED = 0.07f;
    public final static float DEFAULT_LAVA_MOVEMENT_SPEED = 0.05f;
    protected float movementSpeed = (this instanceof EntityLiving) ? DEFAULT_SPEED : 0;
    protected float flyingSpeed = (this instanceof EntityLiving) ? DEFAULT_FLYING_SPEED : 0;
    protected float lavaMovementSpeed = (this instanceof EntityLiving) ? DEFAULT_LAVA_MOVEMENT_SPEED : 0;

    protected static final String NBT_SOUND_VARIANT = "sound_variant";
    public static final String NBT_PNX_CUSTOM = "PNXCustom";
    public static final String PNX_CUSTOM_UUID = "uuid";

    public final static int DEFAULT_HEALTH = 20;

    public IChunk chunk;
    /**
     * Which 16-block Y section of {@link #chunk} this entity is currently indexed under, or -1 when
     * it is not indexed. Maintained by the chunk; see {@code Chunk.updateEntitySection}.
     */
    @ApiStatus.Internal
    public int chunkSectionIndex = -1;
    public List<Block> blocksAround = new ArrayList<>();
    public List<Block> collisionBlocks = new ArrayList<>();
    public List<Block> stepOnBlocks = new ArrayList<>();
    protected LongOpenHashSet lastStepOnBlocks = new LongOpenHashSet();
    public double lastX;
    public double lastY;
    public double lastZ;
    public boolean firstMove = true;
    public double motionX;
    public double motionY;
    public double motionZ;
    protected Float gravity;
    public int deadTicks = 0;
    /**
     * temporalVector，its value has no meaning
     */
    public Vector3 temporalVector;
    public double lastMotionX;
    public double lastMotionY;
    public double lastMotionZ;
    public double lastPitch;
    public double lastYaw;
    public double lastHeadYaw;
    public double pitchDelta;
    public double yawDelta;
    public double headYawDelta;
    public double entityCollisionReduction = 0; // Higher than 0.9 will result a fast collisions
    public AxisAlignedBB boundingBox;
    public boolean onGround;
    public boolean positionChanged;
    public boolean motionChanged;
    public float fallDistance = 0;
    public int ticksLived = 0;
    public int lastUpdate;
    public int fireTicks = 0;
    public int inPortalTicks = 0;
    protected int portalCooldown;
    protected int portalCooldownDuration = 300;
    public int freezingTicks = 0;//0 - 140
    public float scale = 1;
    protected CompoundTag nbt;
    public volatile CompoundTag serializationSnapshot;
    public boolean isCollided = false;
    public boolean isCollidedHorizontally = false;
    public boolean isCollidedVertically = false;
    public int noDamageTicks;
    public boolean justCreated;
    public boolean fireProof;
    public boolean invulnerable;
    public boolean despawnable;
    protected int lastPlayerNearbyTick = 0;
    public double highestPosition;
    public boolean closed = false;
    public boolean noClip = false;
    private boolean collisionEnabled = true;
    /**
     * Set by {@link BlockBubbleColumn} on every tick the entity is inside a column, and cleared once the entity's
     * physics have consumed it. While it is set, the column owns the entity's vertical motion.
     */
    public boolean inBubbleColumn = false;
    /**
     * Legacy PNX entity UUID alias.
     * <p>
     * UUID is no longer generated automatically and is not part of the canonical actor identity.
     *
     * @deprecated Use {@link #uniqueId()} for actor identity or {@link #getUUID()}
     * for optional custom UUID data.
     */
    @Deprecated(since = "3.1.0", forRemoval = true)
    protected UUID entityUniqueId;
    /**
     * Optional custom UUID explicitly managed through the UUID APIs.
     */
    protected UUID entityCustomUUID;
    /**
     * Persistent ActorUniqueID used by modern actor storage.
     */
    protected long uniqueId;
    /**
     * Runtime entity ID used by the current server process.
     */
    protected volatile long runtimeId;

    /**
     * Legacy alias for {@link #runtimeId}.
     *
     * @deprecated Use {@link #runtimeId} internally or {@link #runtimeId()} through the API.
     */
    @Deprecated(since = "3.1.0", forRemoval = true)
    protected volatile long id;
    protected EntityDamageEvent lastDamageCause = null;
    protected int age = 0;
    protected float health = 20;
    protected float absorption = 0;
    /**
     * Player do not use
     */
    protected float ySize = 0;
    protected boolean inEndPortal;
    protected Server server;
    protected boolean isPlayer = this instanceof Player;
    private int maxHealth = 20;
    protected String name;
    private volatile boolean initialized;
    protected volatile boolean saveWithChunk = true;
    private final Map<String, Integer> intProperties = new LinkedHashMap<>();
    private final Map<String, Float> floatProperties = new LinkedHashMap<>();
    private transient volatile PropertySyncData clientSyncPropertiesCache;
    protected final Map<Integer, Attribute> attributes = new HashMap<>();
    private final List<String> definitions = new ArrayList<>();

    protected static final int DEFAULT_SOFT_DESPAWN_DISTANCE = 74;
    protected static final int DEFAULT_HARD_DESPAWN_DISTANCE = 128;
    protected static final int DEFAULT_SOFT_DESPAWN_GRACE_TICKS = 20 * 45;

    /**
     * Entity growth
     */
    public static final String TAG_ENTITY_BIRTH_DATE = "entity_birth_date";
    public static final String TAG_ENTITY_GROW_LEFT = "entity_grow_left";
    public static final String TAG_ENTITY_GROW_PAUSED = "entity_grow_paused";
    public static final String TAG_ENTITY_GROW_LAST_SYNC = "entity_grow_last_sync";
    protected int ticksGrowLeft = -1;
    protected boolean growDirty = false;

    /**
     * Nameable Entity
     */
    protected static final NameableComponent DEFAULT_NAMEABLE = new NameableComponent(true, false);
    protected static final NameableComponent DEFAULT_NOT_NAMEABLE = new NameableComponent(false, false);

    /**
     * Entity Boostable ticks
     */
    protected int boostableTicks = -1;

    private String idConvertToName() {
        var path = getIdentifier().split(":")[1];
        StringBuilder result = new StringBuilder();
        String[] parts = path.split("_");
        for (String part : parts) {
            if (!part.isEmpty()) {
                result.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1)).append(" ");
            }
        }
        this.name = result.toString().trim().intern();
        return this.name;
    }

    public Entity(IChunk chunk, CompoundTag nbt) {
        initEntityProperties(this.getIdentifier());
        if (!(this instanceof Player)) {
            this.init(chunk, nbt);
        }
    }

    /**
     * Returns the persistent entity UniqueID.
     * <p>
     * This ID is persisted across server restarts and is used by actor storage.
     *
     * @return persistent entity ID
     */
    public String uniqueId() {
        return Long.toString(this.uniqueId);
    }

    /**
     * Returns the persistent entity UniqueID as its native numeric value.
     *
     * @return persistent entity ID
     */
    public long uniqueIdLong() {
        return this.uniqueId;
    }

    /**
     * Returns the runtime entity ID.
     * <p>
     * This ID is valid only for the current server runtime and may
     * change after a server restart.
     *
     * @return runtime entity ID
     */
    public long runtimeId() {
        return this.runtimeId;
    }

    /**
     * Returns an NBT copy for creating a distinct new actor.
     * The persistent ActorUniqueID is intentionally not copied.
     *
     * @return NBT copy without the source actor UniqueID
     */
    public CompoundTag copyNBTForNewActor() {
        CompoundTag copy = this.nbt.copy();
        copy.remove("UniqueID");
        return copy;
    }

    /**
     * Sets an optional custom UUID for this entity.
     * <p>
     * This UUID is stored as custom PNX data and is not part of the
     * actor identity. Setting it does not change {@link #uniqueId()} or
     * {@link #runtimeId()}.
     *
     * @param uuid custom UUID to store
     */
    public void setUUID(@NotNull UUID uuid) {
        if (this instanceof EntityHuman) {
            throw new UnsupportedOperationException("EntityHuman UUID is managed by the human/player identity");
        }

        Objects.requireNonNull(uuid, "uuid");

        CompoundTag customData = this.getUuidCustomData();
        customData.putString(PNX_CUSTOM_UUID, uuid.toString());
        this.setUuidCustomData(customData);

        this.entityCustomUUID = uuid;
        this.entityUniqueId = uuid;

        if (this.nbt != null) {
            this.nbt.remove("uuid");
        }
    }

    /**
     * Generates and stores a new optional custom UUID for this entity.
     * <p>
     * This does not change the canonical persistent ActorUniqueID.
     *
     * @return generated custom UUID
     */
    @NotNull
    public UUID generateUUID() {
        if (this instanceof EntityHuman) {
            throw new UnsupportedOperationException("EntityHuman UUID is managed by the human/player identity");
        }

        UUID uuid = UUID.randomUUID();
        this.setUUID(uuid);
        return uuid;
    }

    /**
     * Returns the optional custom UUID associated with this entity.
     *
     * @return custom UUID, or {@code null} when none has been explicitly set
     */
    @Nullable
    public UUID getUUID() {
        return this.entityCustomUUID;
    }

    /**
     * Removes the optional custom UUID from this entity.
     *
     * @return previously stored custom UUID, or {@code null} when none was set
     */
    @Nullable
    public UUID removeUUID() {
        if (this instanceof EntityHuman) {
            throw new UnsupportedOperationException("EntityHuman UUID is managed by the human/player identity");
        }

        UUID previous = this.entityCustomUUID;

        CompoundTag customData = this.getUuidCustomData();
        customData.remove(PNX_CUSTOM_UUID);
        this.setUuidCustomData(customData);

        this.entityCustomUUID = null;
        this.entityUniqueId = null;

        if (this.nbt != null) {
            this.nbt.remove("uuid");
        }

        return previous;
    }

    /**
     * Returns the legacy PNX entity UUID.
     * <p>
     * Entity UUIDs are obsolete as actor identity and are no longer generated
     * automatically. New entities therefore return {@code null} unless a custom
     * UUID has explicitly been assigned.
     * <p>
     * For optional custom UUID data, use:
     * <ul>
     *     <li>{@link #setUUID(UUID)} to set a predefined UUID.</li>
     *     <li>{@link #generateUUID()} to generate and store a UUID.</li>
     *     <li>{@link #getUUID()} to retrieve the custom UUID.</li>
     *     <li>{@link #removeUUID()} to remove and return the custom UUID.</li>
     * </ul>
     * <p>
     * This UUID is not part of the canonical actor identity.
     * Use {@link #uniqueId()} or {@link #uniqueIdLong()} for the persistent
     * server ActorUniqueID instead.
     *
     * @return legacy/custom PNX entity UUID, or {@code null} when none is set
     * @deprecated Use {@link #uniqueId()} for actor identity or {@link #getUUID()}
     * for optional custom UUID data.
     */
    @Deprecated(since = "3.1.0", forRemoval = true)
    public UUID getUniqueId() {
        return this.getUUID();
    }

    /**
     * Returns the runtime entity ID.
     * <p>
     * This ID is valid only for the current server runtime and may
     * change after a server restart.
     *
     * @return runtime entity ID
     * @deprecated Use {@link #runtimeId()} instead.
     */
    @Deprecated(since = "3.1.0", forRemoval = true)
    public long getId() {
        return this.runtimeId;
    }

    /**
     * Create an entity from the entity identifier, like (minecraft:sheep)
     *
     * @param identifier the identifier
     * @param pos        the pos
     * @param args       the args
     * @return the entity
     */
    @Nullable
    public static Entity createEntity(Identifier identifier, @NotNull Position pos, @Nullable Object... args) {
        return createEntity(identifier.toString(), Objects.requireNonNull(pos.getChunk()), getDefaultNBT(pos), args);
    }

    /**
     * Create an entity from entity name, name from {@link Entity#init registerEntities} source code query
     *
     * @param name the name
     * @param pos  the pos
     * @param args the args
     * @return the entity
     */
    @Nullable
    public static Entity createEntity(@NotNull String name, @NotNull Position pos, @Nullable Object... args) {
        return createEntity(name, Objects.requireNonNull(pos.getChunk()), getDefaultNBT(pos), args);
    }

    /**
     * Create an entity from the network id
     *
     * @param type network id
     * @param pos  the pos
     * @param args the args
     * @return the entity
     */
    @Nullable
    public static Entity createEntity(int type, @NotNull Position pos, @Nullable Object... args) {
        String entityIdentifier = Registries.ENTITY.getEntityIdentifier(type);
        if (entityIdentifier == null) return null;
        return createEntity(entityIdentifier, Objects.requireNonNull(pos.getChunk()), getDefaultNBT(pos), args);
    }

    /**
     * Create an entity from the network id
     *
     * @param type  network id
     * @param chunk the chunk
     * @param nbt   the nbt
     * @param args  the args
     * @return the entity
     */
    @Nullable
    public static Entity createEntity(int type, @NotNull IChunk chunk, @NotNull CompoundTag nbt, @Nullable Object... args) {
        String entityIdentifier = Registries.ENTITY.getEntityIdentifier(type);
        if (entityIdentifier == null) return null;
        return Registries.ENTITY.provideEntity(entityIdentifier, chunk, nbt, args);
    }

    @Nullable
    public static Entity createEntity(@NotNull String identifier, @NotNull IChunk chunk, @NotNull CompoundTag nbt, @Nullable Object... args) {
        Identifier.assertValid(identifier);
        return Registries.ENTITY.provideEntity(identifier, chunk, nbt, args);
    }

    /**
     * Creates an entity using a predefined persistent ActorUniqueID.
     * <p>
     * The provided ID is placed into the entity NBT before initialization so
     * the entity uses it from the beginning of its lifecycle, including the
     * spawn event and all subsequent network packets.
     * <p>
     * The caller is responsible for ensuring that the provided ID does not
     * conflict with another persistent actor.
     *
     * @param identifier entity identifier
     * @param pos entity position
     * @param uniqueId predefined persistent ActorUniqueID
     * @param args additional entity constructor arguments
     * @return created entity, or {@code null} when the identifier cannot be resolved
     */
    @Nullable
    public static Entity createEntityWithUniqueId(@NotNull Identifier identifier, @NotNull Position pos, long uniqueId, @Nullable Object... args) {
        return createEntityWithUniqueId(identifier.toString(), Objects.requireNonNull(pos.getChunk()), getDefaultNBT(pos), uniqueId, args);
    }

    /**
     * @see #createEntityWithUniqueId(Identifier, Position, long, Object...)
     */
    @Nullable
    public static Entity createEntityWithUniqueId(@NotNull String identifier, @NotNull Position pos, long uniqueId, @Nullable Object... args) {
        return createEntityWithUniqueId(identifier, Objects.requireNonNull(pos.getChunk()), getDefaultNBT(pos), uniqueId, args);
    }

    /**
     * @see #createEntityWithUniqueId(Identifier, Position, long, Object...)
     */
    @Nullable
    public static Entity createEntityWithUniqueId(int type, @NotNull Position pos, long uniqueId, @Nullable Object... args) {
        String entityIdentifier = Registries.ENTITY.getEntityIdentifier(type);
        if (entityIdentifier == null) return null;
        return createEntityWithUniqueId(entityIdentifier, Objects.requireNonNull(pos.getChunk()), getDefaultNBT(pos), uniqueId, args);
    }

    /**
     * Creates an entity from existing NBT using a predefined persistent ActorUniqueID.
     *
     * @param identifier entity identifier
     * @param chunk entity chunk
     * @param nbt entity NBT
     * @param uniqueId predefined persistent ActorUniqueID
     * @param args additional entity constructor arguments
     * @return created entity
     */
    @Nullable
    public static Entity createEntityWithUniqueId(@NotNull String identifier, @NotNull IChunk chunk, @NotNull CompoundTag nbt, long uniqueId, @Nullable Object... args) {
        if (uniqueId == 0) {
            throw new IllegalArgumentException("Persistent ActorUniqueID cannot be 0");
        }

        nbt.putLong("UniqueID", uniqueId);
        return createEntity(identifier, chunk, nbt, args);
    }

    /**
     * @see #createEntityWithUniqueId(String, IChunk, CompoundTag, long, Object...)
     */
    @Nullable
    public static Entity createEntityWithUniqueId(int type, @NotNull IChunk chunk, @NotNull CompoundTag nbt, long uniqueId, @Nullable Object... args) {
        String entityIdentifier = Registries.ENTITY.getEntityIdentifier(type);
        if (entityIdentifier == null) return null;
        return createEntityWithUniqueId(entityIdentifier, chunk, nbt, uniqueId, args);
    }

    /**
     * Get the identifier of the specified network id entity
     *
     * @return the identifier
     */
    @Nullable
    public static Identifier getIdentifier(int networkID) {
        String entityIdentifier = Registries.ENTITY.getEntityIdentifier(networkID);
        if (entityIdentifier == null) return null;
        return new Identifier(entityIdentifier);
    }

    /**
     * @see #getDefaultNBT(Vector3, Vector3, float, float)
     */
    @NotNull
    public static CompoundTag getDefaultNBT(@NotNull Vector3 pos) {
        return getDefaultNBT(pos, null);
    }

    @NotNull
    public static CompoundTag getDefaultNBT(@NotNull Vector3 pos, @Nullable Vector3 motion) {
        Location loc = pos instanceof Location ? (Location) pos : null;

        if (loc != null) {
            return getDefaultNBT(pos, motion, (float) loc.getYaw(), (float) loc.getPitch());
        }

        return getDefaultNBT(pos, motion, 0, 0);
    }

    /**
     * Get the default NBT of the entity, with information such as position, motion, yaw pitch, etc.
     *
     * @param pos    the pos
     * @param motion the motion
     * @param yaw    the yaw
     * @param pitch  the pitch
     * @return the default nbt
     */
    @NotNull
    public static CompoundTag getDefaultNBT(@NotNull Vector3 pos, @Nullable Vector3 motion, float yaw, float pitch) {
        return new CompoundTag()
                .putList("Pos", new ListTag<FloatTag>()
                        .add(new FloatTag((float) pos.x))
                        .add(new FloatTag((float) pos.y))
                        .add(new FloatTag((float) pos.z)))
                .putList("Motion", new ListTag<FloatTag>()
                        .add(new FloatTag((float) (motion != null ? motion.x : 0)))
                        .add(new FloatTag((float) (motion != null ? motion.y : 0)))
                        .add(new FloatTag((float) (motion != null ? motion.z : 0))))
                .putList("Rotation", new ListTag<FloatTag>()
                        .add(new FloatTag(yaw))
                        .add(new FloatTag(pitch)));
    }

    /**
     * Batch play animation on entity groups<br/>
     * This method is recommended if you need to play the same animation on a large number of entities at the same time,
     * as it only sends packets once for each player, which greatly reduces bandwidth pressure
     *
     * @param animation Animation objects
     * @param entities  Group of entities that need to play animations
     * @param players   Visible Player
     */
    public static void playAnimationOnEntities(EntityAnimation animation, Collection<Entity> entities, Collection<Player> players) {
        var pk = animation.toNetwork();
        entities.forEach(entity -> pk.getRuntimeIds().add(entity.runtimeId()));
        Server.broadcastPacket(players, pk);
    }

    /**
     * @see #playAnimationOnEntities(EntityAnimation, Collection, Collection)
     */
    public static void playAnimationOnEntities(EntityAnimation animation, Collection<Entity> entities) {
        var viewers = new HashSet<Player>();
        entities.forEach(entity -> {
            viewers.addAll(entity.getViewers().values());
            if (entity.isPlayer) viewers.add((Player) entity);
        });
        playAnimationOnEntities(animation, entities, viewers);
    }

    /**
     * Get the identifier of the entity
     *
     * @return the identifier
     */
    @NotNull
    public abstract String getIdentifier();

    /**
     * Returns the ordered Bedrock component-group definition states.
     *
     * @return immutable ordered definition state list
     */
    public List<String> getDefinitions() {
        return List.copyOf(this.definitions);
    }

    /**
     * Returns whether a component-group definition is currently active.
     *
     * @param definition component-group identifier without a state prefix
     * @return whether the definition is active
     */
    public boolean hasDefinition(@NotNull String definition) {
        definition = checkDefinitionIdentifier(definition);
        int index = findDefinitionIndex(definition);
        return index >= 0 && this.definitions.get(index).charAt(0) == '+';
    }

    /**
     * Activates a component-group definition.
     *
     * @param definition component-group identifier without a state prefix
     */
    public void addDefinition(@NotNull String definition) {
        setDefinitionState(checkDefinitionIdentifier(definition), true);
    }

    /**
     * Deactivates a component-group definition while preserving its ordered entry.
     *
     * @param definition component-group identifier without a state prefix
     */
    public void removeDefinition(@NotNull String definition) {
        setDefinitionState(checkDefinitionIdentifier(definition), false);
    }

    private static String checkDefinitionIdentifier(String definition) {
        Preconditions.checkArgument(definition != null && !definition.isBlank(), "definition cannot be null or blank");
        Preconditions.checkArgument(definition.charAt(0) != '+' && definition.charAt(0) != '-', "definition must not include a state prefix");
        return definition;
    }

    private int findDefinitionIndex(String definition) {
        for (int i = this.definitions.size() - 1; i >= 0; i--) {
            String current = this.definitions.get(i);
            if (current.length() != definition.length() + 1) continue;
            char state = current.charAt(0);
            if ((state == '+' || state == '-') && current.regionMatches(1, definition, 0, definition.length())) return i;
        }
        return -1;
    }

    private void setDefinitionState(String definition, boolean active) {
        char state = active ? '+' : '-';
        int index = findDefinitionIndex(definition);

        if (index >= 0 && this.definitions.get(index).charAt(0) == state) return;
        if (index < 0 && !active) return;

        this.definitions.add(state + definition);
        if (this.chunk != null) this.chunk.setChanged();
    }

    public float getCurrentHeight() {
        if (isSwimming()) {
            return getSwimmingHeight();
        } else if (isSneaking()) {
            return getSneakingHeight();
        } else if (isCrawling()) {
            return getCrawlingHeight();
        } else if (this.riding != null) {
            return getSeatingHeight();
        } else {
            return getHeight();
        }
    }

    public float getEyeHeight() {
        return getCurrentHeight() * 0.90f;
    }

    /**
     * Entity Width
     *
     * @return the width
     */
    public float getWidth() {
        if (!hasCollision()) return 0f;
        if (isCustomEntity()) {
            return meta().getCollisionBox(CustomEntityComponents.COLLISION_BOX).width();
        }
        return 0;
    }

    /**
     * Entity Default Height
     *
     * @return the default height
     */
    public float getHeight() {
        if (!hasCollision()) return 0f;
        if (isCustomEntity()) {
            return meta().getCollisionBox(CustomEntityComponents.COLLISION_BOX).height();
        }
        return 0;
    }

    public float getKnockbackResistance() {
        if (isCustomEntity()) {
            return meta().getFloat(CustomEntityComponents.KNOCKBACK_RESISTANCE, 0f);
        }
        return 0f;
    }

    public float getLength() {
        return 0;
    }

    protected double getStepHeight() {
        return 0;
    }

    protected double getStepHeightControlled() {
        return 0;
    }

    protected double getStepHeightJumpPrevented() {
        return 0;
    }

    public boolean canCollide() {
        return this.collisionEnabled;
    }

    /**
     * @return {@code false} if collision was switched off with {@link #setCollisionEnabled(boolean)}
     */
    public boolean isCollisionEnabled() {
        return this.collisionEnabled;
    }

    /**
     * Switches the entity's physical presence on or off without touching anything else about it, e.g. for vanish
     * or custom spectator systems that must not use the spectator game mode.
     * <p>
     * While disabled, {@link #canCollide()} returns {@code false}: the entity neither pushes nor gets pushed by
     * other entities, its own entity collision checks find nothing, it does not obstruct block placement, and
     * clients are told it has no collision ({@link ActorFlags#HAS_COLLISION}). Other entities' projectiles and
     * attacks still hit it, and a player keeps every ability of their game mode. Collision with blocks is
     * unaffected, so the entity does not fall through the world.
     * <p>
     * Entity types whose {@link #canCollide()} is always {@code false} (items, XP orbs, primed TNT...) are not
     * made collidable by enabling it. The state is not saved and resets to enabled when the entity is recreated.
     * Must be called on the thread that ticks the entity's level.
     *
     * @param enabled {@code false} to stop the entity from colliding with other entities
     */
    public void setCollisionEnabled(boolean enabled) {
        if (this.collisionEnabled == enabled) {
            return;
        }
        this.collisionEnabled = enabled;
        this.setDataFlag(ActorFlags.HAS_COLLISION, this.canCollide());
    }

    public float getGravity() {
        return this.gravity != null ? this.gravity : this.getDefaultGravity();
    }

    public void setGravity(float gravity) {
        this.gravity = gravity;
    }

    public void resetGravity() {
        this.gravity = null;
    }

    protected float getDefaultGravity() {
        return 0;
    }

    protected float getDrag() {
        return 0;
    }

    protected float getBaseOffset() {
        return 0;
    }

    public int getFrostbiteInjury() {
        return 1;
    }

    public boolean isPersistent() {
        return !this.despawnable;
    }

    public void setPersistent(boolean persistent) {
        this.despawnable = !persistent;
        if (persistent) nbt.putBoolean("Persistent", true);
        else nbt.remove("Persistent");
    }

    public boolean isInvulnerable() {
        return invulnerable;
    }

    public void setInvulnerable(boolean invulnerable) {
        this.invulnerable = invulnerable;
        this.nbt.putBoolean("Invulnerable", invulnerable);
    }

    /**
     * Entity initialization order, first initialize the Entity class field->Entity constructor->Enter the init method->Call the init Entity method-> subclass field initialization-> subclass constructor
     * <p>
     * The method used to initialize the NBT and entity fields of the entity
     */
    protected void initEntity() {
        // =========================================================
        // Load or generate persistent entity UniqueID
        // =========================================================
        final CompoundTag nbtMap = this.getNbt();
        if (this instanceof Player player) {
            this.uniqueId = this.server.requirePlayerUniqueId(player.getUniqueId(), this.nbt);
        } else {
            if (this.nbt.contains("UniqueID") && this.nbt.getLong("UniqueID") != 0) {
                this.uniqueId = this.nbt.getLong("UniqueID");
            } else {
                this.uniqueId = this.level.getNewUniqueID();
                this.nbt.putLong("UniqueID", this.uniqueId);
            }
        }

        this.entityCustomUUID = this.readCustomUUID();
        this.entityUniqueId = this.entityCustomUUID;

        // =========================================================
        // Initialize entity data defaults first
        // =========================================================
        this.actorDataMap.getOrCreateFlags();
        this.actorDataMap.put(AIR_SUPPLY, nbtMap.getShort("Air"));
        this.actorDataMap.put(ActorDataTypes.AIR_SUPPLY_MAX, (short) 400);
        this.actorDataMap.put(ActorDataTypes.NAME, "");
        this.actorDataMap.put(ActorDataTypes.LEASH_HOLDER, -1L);
        this.actorDataMap.put(ActorDataTypes.SCALE, 1f);
        this.actorDataMap.put(ActorDataTypes.HEIGHT, this.getHeight());
        this.actorDataMap.put(ActorDataTypes.WIDTH, this.getWidth());
        this.actorDataMap.put(ActorDataTypes.STRUCTURAL_INTEGRITY, (int) this.getHealthCurrent());
        this.actorDataMap.put(ActorDataTypes.RESERVED_139, 0L);
        this.actorDataMap.put(ActorDataTypes.NAMEPLATE_RENDER_DISTANCE_MAX, 64.0f);

        // =========================================================
        // Load Effects from NBT
        // =========================================================
        if (this.nbt.contains("ActiveEffects")) {
            ListTag<CompoundTag> effects = nbtMap.getList("ActiveEffects", CompoundTag.class);
            for (CompoundTag e : effects.getAll()) {
                Effect effect = Effect.get(e.getByte("Id"));
                if (effect == null) continue;

                effect.setAmplifier(e.getByte("Amplifier") & 0xFF)
                    .setDuration(e.getInt("Duration"))
                    .setVisible(e.getBoolean("ShowParticles"));

                this.addEffect(effect);
            }
        }

        // =========================================================
        // Load Leash from NBT
        // =========================================================
        if (this.nbt.contains("Leash")) {
            final CompoundTag leash = nbtMap.getCompound("Leash");
            if (leash.contains("UUID")) {
                try {
                    this.leashHolderUuid = UUID.fromString(leash.getString("UUID"));
                } catch (IllegalArgumentException ignored) {
                }
            } else if (leash.contains("X") && leash.contains("Y") && leash.contains("Z")) {
                this.leashKnotPos = new Vector3(leash.getInt("X"), leash.getInt("Y"), leash.getInt("Z"));
            }
        }

        // =========================================================
        // Load Custom name from NBT
        // =========================================================
        if (this.nbt.contains("CustomName")) {
            String name = nbtMap.getString("CustomName");
            if (name != null) {
                this.setNameTag(name);
            }
            if (this.nbt.contains("CustomNameVisible")) {
                this.setNameTagVisible(nbtMap.getBoolean("CustomNameVisible"));
            }
            if (this.nbt.contains("CustomNameAlwaysVisible")) {
                this.setNameTagAlwaysVisible(nbtMap.getBoolean("CustomNameAlwaysVisible"));
            }
        }

        // =========================================================
        // Send initial data + default flags
        // =========================================================
        this.sendData(this.hasSpawned.values().toArray(Player.EMPTY_ARRAY), actorDataMap);
        if (this.isFireImmune()) {
            this.setFireImmune(true);
        }
        this.addDataFlags(EnumSet.of(
                ActorFlags.CAN_WALK,
                ActorFlags.CAN_CLIMB,
                ActorFlags.BREATHING,
                ActorFlags.HAS_COLLISION,
                ActorFlags.HAS_GRAVITY
        ));

        this.applyInitialInputControlFlags();
        this.applyInitialPowerJumpFlags();
    }

    protected final void init(IChunk chunk, CompoundTag nbt) {
        if ((chunk == null || chunk.getProvider() == null)) {
            throw new ChunkException("Invalid garbage Chunk given to Entity");
        }
        this.runtimeId = Entity.entityCount.getAndIncrement();
        this.id = this.runtimeId;
        this.isPlayer = this instanceof Player;
        this.temporalVector = new Vector3();
        this.justCreated = true;
        this.nbt = nbt;

        ListTag<StringTag> definitionsTag = this.nbt.getList("definitions", StringTag.class);
        for (StringTag definition : definitionsTag.getAll()) {
            this.definitions.add(definition.data);
        }
        if (this.definitions.size() == 0) {
            this.definitions.add("+" + this.getIdentifier());
        }

        // Restore entity properties from NBT
        if (this.nbt.containsCompound("properties")) {
            CompoundTag properties = this.nbt.getCompound("properties");

            for (EntityProperty property : EntityProperty.getEntityProperty(this.getIdentifier())) {
                String identifier = property.getIdentifier();

                switch (property) {
                    case FloatEntityProperty ignored -> {
                        if (properties.containsNumber(identifier)) this.floatProperties.put(identifier, properties.getFloat(identifier));
                    }
                    case IntEntityProperty ignored -> {
                        if (properties.containsNumber(identifier)) this.intProperties.put(identifier, properties.getInt(identifier));
                    }
                    case BooleanEntityProperty ignored -> {
                        if (properties.containsNumber(identifier)) this.intProperties.put(identifier, properties.getBoolean(identifier) ? 1 : 0);
                    }
                    case EnumEntityProperty enumProperty -> {
                        if (properties.containsString(identifier)) {
                            int index = enumProperty.findIndex(properties.getString(identifier));
                            if (index >= 0) this.intProperties.put(identifier, index);
                        }
                    }
                    default -> {
                    }
                }
            }
        }

        this.clientSyncPropertiesCache = null;

        this.chunk = chunk;
        this.setLevel(chunk.getProvider().getLevel());
        this.server = chunk.getProvider().getLevel().getServer();
        this.boundingBox = new SimpleAxisAlignedBB(0, 0, 0, 0, 0, 0);

        ListTag<FloatTag> posList = this.nbt.getList("Pos", FloatTag.class);
        ListTag<FloatTag> motionList = this.nbt.getList("Motion", FloatTag.class);
        ListTag<FloatTag> rotationList = this.nbt.getList("Rotation", FloatTag.class);

        this.setPositionAndRotation(
                this.temporalVector.setComponents(
                        posList.size() > 0 ? posList.get(0).data : 0,
                        posList.size() > 1 ? posList.get(1).data : 0,
                        posList.size() > 2 ? posList.get(2).data : 0
                ),
                rotationList.size() > 0 ? rotationList.get(0).data : 0,
                rotationList.size() > 1 ? rotationList.get(1).data : 0
        );

        this.setMotion(this.temporalVector.setComponents(
                motionList.size() > 0 ? motionList.get(0).data : 0,
                motionList.size() > 1 ? motionList.get(1).data : 0,
                motionList.size() > 2 ? motionList.get(2).data : 0
        ));

        this.fallDistance = this.nbt.getFloat("FallDistance");
        this.highestPosition = this.y + this.fallDistance;
        this.fireTicks = this.nbt.getShort("Fire");
        this.portalCooldown = this.nbt.getInt("PortalCooldown");

        if (!this.nbt.contains("Air")) {
            this.nbt.putShort("Air", 400);
        }
        this.onGround = this.nbt.getBoolean("OnGround");
        this.invulnerable = this.nbt.getBoolean("Invulnerable");

        if (this.isPlayer) {
            this.scale = 1f;
            this.despawnable = false;
        } else {
            this.scale = this.nbt.containsNumber("Scale") ? this.nbt.getFloat("Scale") : 1f;
            boolean persistent = (isCustomEntity() && meta().getBoolean(CustomEntityComponents.PERSISTENT, false)) || this.nbt.getBoolean("Persistent");
            this.despawnable = !persistent;
        }
        try {
            this.initEntity();
            if (this.closed || this.initialized) return;
            this.initialized = true;

            this.chunk.addEntity(this);
            this.level.addEntity(this);
            this.restoreActorLinksFromNBT();

            EntitySpawnEvent event = new EntitySpawnEvent(this);
            this.server.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                this.close(false);
            } else {
                this.scheduleUpdate();
                this.lastUpdate = this.level.getTick();
            }
        } catch (Exception e) {
            this.close(false);
            throw e;
        }
    }

    public Set<String> typeFamily() {
        if (isCustomEntity()) {
            return meta().getStringSet(CustomEntityComponents.TYPE_FAMILY);
        }
        return Set.of();
    }

    public final boolean isFamily(String family) {
        return family != null && !family.isEmpty() && typeFamily().contains(family);
    }

    public final boolean isAnyFamily(Collection<String> families) {
        if (families == null || families.isEmpty()) return false;
        Set<String> mine = typeFamily();
        for (String f : families) if (mine.contains(f)) return true;
        return false;
    }

    public final boolean isAllFamilies(Collection<String> families) {
        return families == null || families.isEmpty() || typeFamily().containsAll(families);
    }

    public String getScoreTag() {
        return this.getDataProperty(ActorDataTypes.SCORE, "");
    }

    public void setScoreTag(String score) {
        this.setDataProperty(ActorDataTypes.SCORE, score);
    }

    public boolean isSneaking() {
        return this.getDataFlag(ActorFlags.SNEAKING);
    }

    public void setSneaking(boolean value) {
        boolean changed = this.getActorDataMap().getOrCreateFlags().contains(ActorFlags.SNEAKING) ^ value;

        if (changed) {
            this.getActorDataMap().setFlag(ActorFlags.SNEAKING, value);
        }

        recalculateBoundingBox(false);
        float newHeight = (float) this.getActorDataMap().getOrDefault(ActorDataTypes.HEIGHT, getCurrentHeight());

        if (changed) {
            ActorDataMap delta = new ActorDataMap();
            delta.put(ActorDataTypes.FLAGS, this.getActorDataMap().getFlags());
            delta.putType(ActorDataTypes.HEIGHT, newHeight);
            sendData(this.hasSpawned.values().toArray(Player.EMPTY_ARRAY), delta);
        } else {
            ActorDataMap delta = new ActorDataMap();
            delta.putType(ActorDataTypes.HEIGHT, newHeight);
            sendData(this.hasSpawned.values().toArray(Player.EMPTY_ARRAY), delta);
        }
    }

    public boolean isSwimming() {
        return this.getDataFlag(ActorFlags.SWIMMING);
    }

    public void setSwimming(boolean value) {
        if (isSwimming() == value) {
            return;
        }
        this.setDataFlag(ActorFlags.SWIMMING, value);
        if (Float.compare(getSwimmingHeight(), getHeight()) != 0) {
            recalculateBoundingBox(true);
        }
    }

    public boolean isSprinting() {
        return this.getDataFlag(ActorFlags.SPRINTING);
    }

    public void setSprinting(boolean value) {
        this.setDataFlag(ActorFlags.SPRINTING, value);
    }

    public boolean isCrawling() {
        return this.getDataFlag(ActorFlags.CRAWLING);
    }

    public void setCrawling(boolean value) {
        this.setDataFlag(ActorFlags.CRAWLING, value);
    }

    public boolean isGliding() {
        return this.getDataFlag(ActorFlags.GLIDING);
    }

    public void setGliding(boolean value) {
        this.setDataFlag(ActorFlags.GLIDING, value);
    }

    public boolean isImmobile() {
        return this.getDataFlag(ActorFlags.NO_AI);
    }

    public void setImmobile(boolean value) {
        this.setDataFlag(ActorFlags.NO_AI, value);
    }

    protected boolean shouldStopMotionWhenImmobile() {
        return true;
    }

    public boolean canClimb() {
        return this.getDataFlag(ActorFlags.CAN_CLIMB);
    }

    public void setCanClimb(boolean value) {
        this.setDataFlag(ActorFlags.CAN_CLIMB, value);
    }

    public boolean canClimbWalls() {
        return this.getDataFlag(ActorFlags.WALL_CLIMBING);
    }

    public boolean isWallClimbing() {
        return this.getDataFlag(ActorFlags.WALL_CLIMBING);
    }

    public void setWallClimbing(boolean value) {
        this.setDataFlag(ActorFlags.WALL_CLIMBING, value);
    }

    public float getScale() {
        return this.scale;
    }

    public void setScale(float scale) {
        this.scale = scale;
        this.setDataProperty(ActorDataTypes.SCALE, this.scale);
        this.recalculateBoundingBox();
    }

    public float getSwimmingHeight() {
        return getHeight();
    }

    public float getSneakingHeight() {
        return getHeight();
    }

    public float getCrawlingHeight() {
        return getHeight();
    }

    public float getSeatingHeight() {
        return getHeight() * SEATED_FACTOR;
    }

    public Map<EffectType, Effect> getEffects() {
        return effects;
    }

    public void removeAllEffects() {
        for (Effect effect : effects.values()) {
            this.removeEffect(effect.getType());
        }
    }

    public void removeEffect(EffectType type) {
        if (effects.containsKey(type)) {

            Effect effect = effects.get(type);

            EntityEffectRemoveEvent event = new EntityEffectRemoveEvent(this, effect);
            Server.getInstance().getPluginManager().callEvent(event);

            if (event.isCancelled()) {
                return;
            }

            if (this instanceof Player player && effect.getId() != null) {
                final MobEffectPacket packet = new MobEffectPacket();
                packet.setTargetRuntimeID(player.runtimeId());
                packet.setEffectID(effect.getId());
                packet.setEvent(MobEffectPacket.Event.REMOVE);
                player.sendPacket(packet);
            }

            effect.remove(this);
            effects.remove(type);

            this.recalculateEffectColor();
            this.setDataProperty(ActorDataTypes.VISIBLE_MOB_EFFECTS, computeVisibleMobEffects());
            if (this instanceof EntityLiving) ((EntityLiving) this).recalcMovementSpeedFromEffects();
        }
    }

    public Effect getEffect(EffectType type) {
        return effects.getOrDefault(type, null);
    }

    public boolean hasEffect(EffectType type) {
        return effects.containsKey(type);
    }

    public void addEffect(Effect effect) {
        if (effect == null || !effect.canBeApplied(this)) {
            return;
        }

        Effect oldEffect = this.getEffect(effect.getType());

        EntityEffectUpdateEvent event = new EntityEffectUpdateEvent(this, oldEffect, effect);
        Server.getInstance().getPluginManager().callEvent(event);

        if (event.isCancelled()) {
            return;
        }

        if (oldEffect != null && (
                Math.abs(effect.getAmplifier()) < Math.abs(oldEffect.getAmplifier()) ||
                        (Math.abs(effect.getAmplifier()) == Math.abs(oldEffect.getAmplifier()) &&
                                (oldEffect.getDuration() == -1 || (effect.getDuration() != -1 && effect.getDuration() < oldEffect.getDuration())))
        )) {
            return;
        }

        if (this instanceof Player player && effect.getId() != null) {
            final MobEffectPacket packet = new MobEffectPacket();
            packet.setTargetRuntimeID(player.runtimeId());
            packet.setEffectID(effect.getId());
            packet.setEffectAmplifier(effect.getAmplifier());
            packet.setShowParticles(effect.isVisible());
            packet.setEffectDurationTicks(effect.getDuration());
            packet.setEvent(
                    oldEffect != null ? MobEffectPacket.Event.MODIFY : MobEffectPacket.Event.ADD
            );
            player.sendPacket(packet);
        }

        effect.add(this);
        effects.put(effect.getType(), effect);

        this.recalculateEffectColor();
        this.setDataProperty(ActorDataTypes.VISIBLE_MOB_EFFECTS, computeVisibleMobEffects());
        if (this instanceof EntityLiving) ((EntityLiving) this).recalcMovementSpeedFromEffects();
    }

    public void recalculateBoundingBox() {
        this.recalculateBoundingBox(true);
    }

    public void recalculateBoundingBox(boolean send) {
        float entityHeight = getCurrentHeight();
        float height = entityHeight * this.scale;
        double radius = (this.getWidth() * this.scale) / 2d;
        this.boundingBox.setBounds(
                x - radius,
                y,
                z - radius,

                x + radius,
                y + height,
                z + radius
        );
        // a bigger box (setScale and friends) has to widen the chunk's Y index reach too, but only
        // once the chunk actually indexed us, otherwise the constructor would index a half built entity
        if (this.chunkSectionIndex >= 0) {
            updateChunkSection();
        }

        boolean change = false;
        if (!this.getActorDataMap().containsKey(ActorDataTypes.HEIGHT) || this.getActorDataMap().get(ActorDataTypes.HEIGHT) != entityHeight) {
            change = true;
            this.getActorDataMap().put(ActorDataTypes.HEIGHT, entityHeight);
        }
        if (!this.getActorDataMap().containsKey(ActorDataTypes.WIDTH) || this.getActorDataMap().get(ActorDataTypes.WIDTH) != this.getWidth()) {
            change = true;
            this.getActorDataMap().put(ActorDataTypes.WIDTH, this.getWidth());
        }
        if (send && change) {
            sendData(this.hasSpawned.values().toArray(Player.EMPTY_ARRAY), this.copyEntityData(ActorDataTypes.WIDTH, ActorDataTypes.HEIGHT));
        }
    }

    private ActorDataMap copyEntityData(ActorDataType<?>... types) {
        final ActorDataMap map = new ActorDataMap();
        for (ActorDataType<?> type : types) {
            if (this.actorDataMap.containsKey(type)) {
                map.put(type, this.actorDataMap.get(type));
            }
        }
        return map;
    }

    protected void recalculateEffectColor() {
        int[] color = new int[3];
        int count = 0;
        boolean ambient = true;
        for (Effect effect : effects.values()) {
            if (effect.isVisible()) {
                Color effectColor = effect.getColor();
                color[0] += effectColor.getRed() * effect.getLevel();
                color[1] += effectColor.getGreen() * effect.getLevel();
                color[2] += effectColor.getBlue() * effect.getLevel();
                count += effect.getLevel();
                if (!effect.isAmbient()) {
                    ambient = false;
                }
            }
        }

        if (count > 0) {
            int r = (color[0] / count) & 0xff;
            int g = (color[1] / count) & 0xff;
            int b = (color[2] / count) & 0xff;
            setDataProperties(Map.of(
                    ActorDataTypes.EFFECT_COLOR, (r << 16) + (g << 8) + b,
                    ActorDataTypes.EFFECT_AMBIENCE, ambient ? (byte) 1 : 0
            ));
        } else {
            setDataProperties(Map.of(
                    ActorDataTypes.EFFECT_COLOR, 0,
                    ActorDataTypes.EFFECT_AMBIENCE, (byte) 0
            ));
        }
    }

    private long computeVisibleMobEffects() {
        if (effects == null || effects.isEmpty()) return 0L;

        ArrayList<Effect> list = new ArrayList<>(effects.values());
        list.sort((a, b) -> Integer.compare(
                a.getType() != null && a.getType().id() != null ? a.getType().id() : -1,
                b.getType() != null && b.getType().id() != null ? b.getType().id() : -1
        ));

        long data = 0L;
        int packed = 0;

        for (Effect e : list) {
            if (packed >= 8) break;
            if (e == null || e.getType() == null || e.getType().id() == null) continue;
            if (!e.isVisible()) continue;

            int id = e.getType().id();
            if (id < 0 || id > 63) continue;

            int ambient = e.isAmbient() ? 1 : 0;
            int slotByte = (id & 0x3F) | (ambient << 6);
            data |= ((long) (slotByte & 0xFF)) << (packed * 8);
            packed++;
        }
        return data;
    }

    public void saveNBT() {
        if (!(this instanceof Player)) {
            this.nbt.putString("identifier", this.getIdentifier());
            if (!this.getNameTag().isEmpty()) {
                this.nbt.putString("CustomName", this.getNameTag());
                this.nbt.putBoolean("CustomNameVisible", this.isNameTagVisible());
                this.nbt.putBoolean("CustomNameAlwaysVisible", this.isNameTagAlwaysVisible());
            } else {
                this.nbt.remove("CustomName");
                this.nbt.remove("CustomNameVisible");
                this.nbt.remove("CustomNameAlwaysVisible");
            }
            if (this.uniqueId == 0) {
                this.uniqueId = this.level.getNewUniqueID();
            }
            this.nbt.putLong("UniqueID", this.uniqueId);
            saveActorLinks();
        }

        if (this.definitions.size() == 0) {
            this.definitions.add("+" + this.getIdentifier());
        }
        ListTag<StringTag> definitionsTag = new ListTag<>();
        for (String definition : this.definitions) {
            definitionsTag.add(new StringTag(definition));
        }
        this.nbt.putList("definitions", definitionsTag);

        this.nbt.putList("Pos", new ListTag<FloatTag>()
                .add(new FloatTag((float) this.x))
                .add(new FloatTag((float) this.y))
                .add(new FloatTag((float) this.z))
        );

        if (!this.onGround || (!(this instanceof EntityLiving) && !(this instanceof EntityArmorStand))) {
            this.nbt.putList("Motion", new ListTag<FloatTag>()
                    .add(new FloatTag((float) this.motionX))
                    .add(new FloatTag((float) this.motionY))
                    .add(new FloatTag((float) this.motionZ))
            );
        } else {
            this.nbt.remove("Motion");
        }

        this.nbt.putList("Rotation", new ListTag<FloatTag>()
                .add(new FloatTag((float) this.yaw))
                .add(new FloatTag((float) this.pitch))
        );

        this.nbt.putFloat("FallDistance", this.fallDistance);
        this.nbt.putShort("Fire", this.fireTicks);
        this.nbt.putInt("PortalCooldown", this.portalCooldown);
        this.nbt.putShort("Air", this.getDataProperty(AIR_SUPPLY, (short) 0));
        this.nbt.putBoolean("OnGround", this.onGround);
        this.nbt.putBoolean("Invulnerable", this.invulnerable);
        if (!this.isPlayer) this.nbt.putBoolean("Saddled", this.isSaddled());

        if (!this.isPlayer) {
            if (this.scale != 1f) this.nbt.putFloat("Scale", this.scale);
            else this.nbt.remove("Scale");
            if (this.isPersistent()) this.nbt.putBoolean("Persistent", true);
            else this.nbt.remove("Persistent");
        }

        if (this.leashHolderUuid != null) {
            this.nbt.putCompound("Leash", new CompoundTag()
                    .putString("UUID", this.leashHolderUuid.toString()));
        } else if (this.leashKnotPos != null) {
            this.nbt.putCompound("Leash", new CompoundTag()
                    .putInt("X", this.leashKnotPos.getFloorX())
                    .putInt("Y", this.leashKnotPos.getFloorY())
                    .putInt("Z", this.leashKnotPos.getFloorZ()));
        } else {
            this.nbt.remove("Leash");
        }

        if (!this.effects.isEmpty()) {
            ListTag<CompoundTag> list = new ListTag<>();
            for (Effect effect : this.effects.values()) {
                list.add(new CompoundTag()
                        .putByte("Id", effect.getId())
                        .putByte("Amplifier", effect.getAmplifier())
                        .putInt("Duration", effect.getDuration())
                        .putBoolean("Ambient", false)
                        .putBoolean("ShowParticles", effect.isVisible())
                );
            }

            this.nbt.putList("ActiveEffects", list);
        } else {
            this.nbt.remove("ActiveEffects");
        }

        this.nbt.remove("Attributes");

        boolean hadProperties = this.nbt.containsCompound("properties");
        CompoundTag properties = hadProperties ? this.nbt.getCompound("properties").copy() : new CompoundTag();

        for (EntityProperty property : EntityProperty.getEntityProperty(this.getIdentifier())) {
            String identifier = property.getIdentifier();

            switch (property) {
                case FloatEntityProperty ignored -> properties.putFloat(identifier, this.floatProperties.get(identifier));
                case IntEntityProperty ignored -> properties.putInt(identifier, this.intProperties.get(identifier));
                case BooleanEntityProperty ignored -> properties.putByte(identifier, this.intProperties.get(identifier));
                case EnumEntityProperty enumProperty -> {
                    int index = this.intProperties.get(identifier);
                    if (index >= 0 && index < enumProperty.getEnums().length) properties.putString(identifier, enumProperty.getEnums()[index]);
                }
                default -> { }
            }
        }

        if (!properties.isEmpty() || hadProperties) {
            this.nbt.putCompound("properties", properties);
        }
    }

    /**
     * The pretty name of this entity.
     */
    public String getOriginalName() {
        if (isCustomEntity()) {
            String n = meta().getString(CustomEntityComponents.ORIGINAL_NAME, "");
            if (!n.isEmpty()) return n;
        }
        return name == null ? idConvertToName() : name;
    }

    /**
     * Similar to {@link #getName()}, but if the name is blank or empty it returns the static name instead.
     */
    public final String getVisibleName() {
        String name = getName();
        if (!TextFormat.clean(name).trim().isEmpty()) {
            return name;
        } else {
            return getOriginalName();
        }
    }

    /**
     * The current name used by this entity in the name tag, or the static name if the entity don't have nametag.
     */
    @NotNull
    public String getName() {
        if (this.hasCustomName()) {
            return this.getNameTag();
        } else {
            return this.getOriginalName();
        }
    }

    /**
     * Returns this entity's name as it should be shown to {@code viewer} in command output.
     * <p>
     * The base implementation ignores {@code viewer} and returns {@link #getName()}. {@link Player}
     * overrides this to honor nick display names and the real-name reveal permission.
     *
     * @param viewer the sender the name is being shown to (may be null)
     * @return the viewer-aware name for this entity
     */
    public String getViewableName(CommandSender viewer) {
        return this.getName();
    }

    /**
     * Spawn this entity on the client side so that the player can see it
     *
     * @param player the player
     */
    public void spawnTo(Player player) {
        if (this.closed) return;
        if (!this.hasSpawned.containsKey(player.getLoaderId()) && this.chunk != null && player.getUsedChunks().contains(Level.chunkHash(this.chunk.getX(), this.chunk.getZ()))) {
            this.hasSpawned.put(player.getLoaderId(), player);
            player.sendPacket(createAddEntityPacket());
        }

        if (this.riding != null) {
            this.riding.spawnTo(player);

            final SetActorLinkPacket setActorLinkPacket = new SetActorLinkPacket();
            setActorLinkPacket.setLink(
                    new ActorLink(
                            this.riding.uniqueIdLong(),
                            this.uniqueIdLong(),
                            this.riding.passengers.indexOf(this) == this.riding.getControllingSeatIndex()
                                    ? ActorLinkType.RIDING : ActorLinkType.PASSENGER,
                            true,
                            false,
                            0f
                    )
            );
            player.sendPacket(setActorLinkPacket);
        }
    }

    protected BedrockPacket createAddEntityPacket() {
        final AddActorPacket addActorPacket = new AddActorPacket();
        if (!this.isPlayer && !this.attributes.isEmpty()) {
            var attributesList = addActorPacket.getAttributesList();
            for (Attribute attribute : this.attributes.values()) {
                attributesList.add(attribute.toNetwork());
            }
        }

        addActorPacket.setActorData(this.snapshotActorDataMap());

        int controlSeat = getControllingSeatIndex();
        for (int i = 0; i < this.passengers.size(); i++) {
            final ActorLinkType actorLinkType = (i == controlSeat ? ActorLinkType.RIDING : ActorLinkType.PASSENGER);
            final ActorLink actorLink = new ActorLink(
                    this.uniqueIdLong(),
                    this.passengers.get(i).uniqueIdLong(),
                    actorLinkType,
                    false,
                    false,
                    0f
            );
            addActorPacket.getActorLinks().add(actorLink);
        }
        addActorPacket.setTargetActorID(this.uniqueIdLong());
        addActorPacket.setTargetRuntimeID(this.runtimeId());
        addActorPacket.setActorType(this.getIdentifier());
        addActorPacket.setPosition(this.getPosition().toNetwork());
        addActorPacket.setVelocity(org.cloudburstmc.math.vector.Vector3f.from(this.motionX, this.motionY, this.motionZ));
        addActorPacket.setRotation(Vector2f.from(this.pitch, this.yaw));
        addActorPacket.setHeadRotation((float) this.yaw);
        addActorPacket.setBodyRotation((float) this.yaw);
        final PropertySyncData propertySyncData = this.getClientSyncProperties();
        addActorPacket.getSyncedProperties().getIntProperties().addAll(propertySyncData.getIntProperties());
        addActorPacket.getSyncedProperties().getFloatProperties().addAll(propertySyncData.getFloatProperties());
        return addActorPacket;
    }

    public Map<Integer, Player> getViewers() {
        return hasSpawned;
    }

    public void sendPotionEffects(Player player) {
        for (Effect effect : effects.values()) {
            if (effect.getId() != null) {
                final MobEffectPacket packet = new MobEffectPacket();
                packet.setTargetRuntimeID(this.runtimeId());
                packet.setEffectID(effect.getId());
                packet.setEffectAmplifier(effect.getAmplifier());
                packet.setShowParticles(effect.isVisible());
                packet.setEffectDurationTicks(effect.getDuration());
                packet.setEvent(MobEffectPacket.Event.ADD);
                player.sendPacket(packet);
            }
        }
    }

    public void sendData(Player player) {
        this.sendData(player, null);
    }

    public void sendData(Player player, ActorDataMap data) {
        final SetActorDataPacket packet = new SetActorDataPacket();
        packet.setActorData(data == null || data == this.actorDataMap ? this.snapshotActorDataMap() : data);
        packet.setTargetRuntimeID(this.runtimeId());
        PropertySyncData syncData = this.propertySyncData();
        packet.getSyncedProperties().getFloatProperties().addAll(syncData.getFloatProperties());
        packet.getSyncedProperties().getIntProperties().addAll(syncData.getIntProperties());

        player.sendPacket(packet);
    }

    public void sendData(Player[] players) {
        this.sendData(players, null);
    }

    public void sendData(Player[] players, ActorDataMap data) {
        final SetActorDataPacket packet = new SetActorDataPacket();
        packet.setActorData(data == null || data == this.actorDataMap ? this.snapshotActorDataMap() : data);
        packet.setTargetRuntimeID(this.runtimeId());
        PropertySyncData syncData = this.propertySyncData();
        packet.getSyncedProperties().getFloatProperties().addAll(syncData.getFloatProperties());
        packet.getSyncedProperties().getIntProperties().addAll(syncData.getIntProperties());

        final BedrockPacket shared = SharedPacket.forBroadcast(packet, players.length);
        for (Player player : players) {
            if (player == this) {
                continue;
            }
            player.sendPacket(player.getClass() == Player.class ? shared : packet);
        }
        if (this instanceof Player player) {
            player.sendPacket(player.getClass() == Player.class ? shared : packet);
        }
    }

    public void despawnFrom(Player player) {
        if (this.hasSpawned.containsKey(player.getLoaderId())) {
            final RemoveActorPacket packet = new RemoveActorPacket();
            packet.setTargetActorID(this.uniqueIdLong());
            player.sendPacket(packet);
            this.hasSpawned.remove(player.getLoaderId());
        }
    }

    /**
     * Called when an entity is attacked (i.e. receives an entity damage event. This event can be caused by an attack by another entity, or it can be a natural damage).
     *
     * @param source Record the event of the source of the attack
     * @return Whether the attack was successful
     */
    public boolean attack(EntityDamageEvent source) {

        if(source instanceof EntityDamageByEntityEvent event) {
            if (event.getCause() == DamageCause.ENTITY_ATTACK && event.getDamager() instanceof Player player && this.canCriticalHit(player)) {
                event.setDamage(event.getFinalDamage() * 0.5f, EntityDamageEvent.DamageModifier.CRITICAL);
            }
        }
        source.setDamage(-Math.min(this.getAbsorption(), source.getFinalDamage()), EntityDamageEvent.DamageModifier.ABSORPTION);

        // Fire Protection enchantment implemented
        if ((hasEffect(EffectType.FIRE_RESISTANCE)
                || !this.level.gameRules.getBoolean(GameRule.FIRE_DAMAGE))
                && (source.getCause() == DamageCause.FIRE
                || source.getCause() == DamageCause.FIRE_TICK
                || source.getCause() == DamageCause.LAVA)) {
            return false;
        }

        // Aquatic creatures are immune to drowning
        if (this instanceof EntitySwimmable swimmable && !swimmable.canDrown() && source.getCause() == DamageCause.DROWNING)
            return false;

        // Flying creatures are immune to falls
        if (this instanceof EntityFlyable flyable && !flyable.hasFallingDamage() && source.getCause() == DamageCause.FALL)
            return false;

        // Event callback function
        getServer().getPluginManager().callEvent(source);
        if (source.isCancelled()) {
            return false;
        }

        // Make fire aspect to set the target in fire before dealing any damage so the target is in fire on death even if killed by the first hit
        if (source instanceof EntityDamageByEntityEvent entityDamageByEntityEvent) {
            Enchantment[] enchantments = entityDamageByEntityEvent.getWeaponEnchantments();
            if (enchantments != null) {
                for (Enchantment enchantment : enchantments) {
                    enchantment.doAttack(entityDamageByEntityEvent);
                }
            }
        }

        // Damage absorption implementation
        if (this.absorption > 0) {
            this.setAbsorption(Math.max(0, this.getAbsorption() + source.getDamage(EntityDamageEvent.DamageModifier.ABSORPTION)));
        }

        // Modify the last damage
        setLastDamageCause(source);

        // Calculating blood volume
        float newHealth = getHealthCurrent() - source.getFinalDamage();

        // Only player
        if (newHealth < 1 && this instanceof Player player) {
            if (source.getCause() != DamageCause.VOID && source.getCause() != DamageCause.SUICIDE) {
                boolean totem = false;
                boolean isOffhand = false;
                if (player.getOffhandInventory().getItem(0) instanceof ItemTotemOfUndying) {
                    totem = true;
                    isOffhand = true;
                } else if (player.getInventory().getItemInMainHand() instanceof ItemTotemOfUndying) {
                    totem = true;
                }
                // Resurrection Totem Implementation
                if (totem) {
                    this.getLevel().addLevelEvent(this, LevelEvent.SOUND_TOTEM_USED);
                    this.getLevel().addParticleEffect(this, ParticleEffect.TOTEM);

                    this.extinguish();
                    this.removeAllEffects();
                    this.setHealthCurrent(1);

                    this.addEffect(Effect.get(EffectType.REGENERATION).setDuration(800).setAmplifier(1));
                    this.addEffect(Effect.get(EffectType.FIRE_RESISTANCE).setDuration(800));
                    this.addEffect(Effect.get(EffectType.ABSORPTION).setDuration(100).setAmplifier(1));

                    final ActorEventPacket actorEventPacket = new ActorEventPacket();
                    actorEventPacket.setTargetRuntimeID(this.runtimeId());
                    actorEventPacket.setType(ActorEvent.TALISMAN_ACTIVATE);
                    player.sendPacket(actorEventPacket);

                    if (isOffhand) {
                        player.getOffhandInventory().clear(0, true);
                    } else {
                        player.getInventory().clear(player.getInventory().getHeldItemIndex(), true);
                    }

                    source.setCancelled(true);
                    return false;
                }
            }
        }

        Entity attacker = source instanceof EntityDamageByEntityEvent ? ((EntityDamageByEntityEvent) source).getDamager() : null;

        setHealthCurrent(newHealth);

        if (!(this instanceof EntityArmorStand)) {
            this.level.getVibrationManager().callVibrationEvent(new VibrationEvent(attacker, this.getVector3(), VibrationType.ENTITY_DAMAGE));
        }

        return true;
    }

    public boolean attack(float damage) {
        return this.attack(new EntityDamageEvent(this, DamageCause.CUSTOM, damage));
    }

    protected boolean canCriticalHit(Player player) {
        return player.fallDistance < 0
                && !player.isOnGround()
                && !player.isSwimming()
                && !player.isGliding()
                && !player.isTouchingWater()
                && !player.isInsideOfLava()
                && !player.isOnLadder()
                && !player.hasEffect(EffectType.BLINDNESS)
                && !player.hasEffect(EffectType.LEVITATION)
                && player.getRiding() == null;
    }

    public int getAge() {
        return this.age;
    }

    public int getNetworkId() {
        return Registries.ENTITY.getEntityNetworkId(getIdentifier());
    }

    public boolean isAlive() {
        return this.health > 0;
    }

    public boolean isClosed() {
        return closed;
    }

    public EntityDamageEvent getLastDamageCause() {
        return lastDamageCause;
    }

    public void setLastDamageCause(EntityDamageEvent type) {
        this.lastDamageCause = type;
    }

    public boolean isNpc() {
        return this instanceof EntityNpc;
    }

    public boolean isArmorStand() {
        return this instanceof EntityArmorStand;
    }

    public boolean canCollideWith(Entity entity) {
        return !this.justCreated && this != entity && !this.noClip;
    }

    /**
     * Whether the entity is persisted to disk
     *
     * @return the boolean
     */
    public boolean canBeSavedWithChunk() {
        return saveWithChunk;
    }


    /**
     * Set this entity is persisted to disk
     *
     * @param saveWithChunk value
     */
    public void setCanBeSavedWithChunk(boolean saveWithChunk) {
        this.saveWithChunk = saveWithChunk;
    }

    protected boolean checkObstruction(double x, double y, double z) {
        if (this.level.fastCollisionCubes(this, this.getBoundingBox(), false).isEmpty() || this.noClip) {
            return false;
        }

        int i = NukkitMath.floorDouble(x);
        int j = NukkitMath.floorDouble(y);
        int k = NukkitMath.floorDouble(z);

        double diffX = x - i;
        double diffY = y - j;
        double diffZ = z - k;

        if (!this.level.getBlock(i, j, k).isTransparent()) {
            boolean flag = this.level.getBlock(i - 1, j, k).isTransparent();
            boolean flag1 = this.level.getBlock(i + 1, j, k).isTransparent();
            boolean flag2 = this.level.getBlock(i, j - 1, k).isTransparent();
            boolean flag3 = this.level.getBlock(i, j + 1, k).isTransparent();
            boolean flag4 = this.level.getBlock(i, j, k - 1).isTransparent();
            boolean flag5 = this.level.getBlock(i, j, k + 1).isTransparent();

            int direction = -1;
            double limit = 9999;

            if (flag) {
                limit = diffX;
                direction = 0;
            }

            if (flag1 && 1 - diffX < limit) {
                limit = 1 - diffX;
                direction = 1;
            }

            if (flag2 && diffY < limit) {
                limit = diffY;
                direction = 2;
            }

            if (flag3 && 1 - diffY < limit) {
                limit = 1 - diffY;
                direction = 3;
            }

            if (flag4 && diffZ < limit) {
                limit = diffZ;
                direction = 4;
            }

            if (flag5 && 1 - diffZ < limit) {
                direction = 5;
            }

            double force = ThreadLocalRandom.current().nextDouble() * 0.2 + 0.1;

            if (direction == 0) {
                this.motionX = -force;

                return true;
            }

            if (direction == 1) {
                this.motionX = force;

                return true;
            }

            if (direction == 2) {
                this.motionY = -force;

                return true;
            }

            if (direction == 3) {
                this.motionY = force;

                return true;
            }

            if (direction == 4) {
                this.motionZ = -force;

                return true;
            }

            if (direction == 5) {
                this.motionZ = force;

                return true;
            }
        }

        return false;
    }

    public boolean entityBaseTick() {
        return this.entityBaseTick(1);
    }

    public boolean entityBaseTick(int tickDiff) {
        if (!getServer().isRunning()) return true;
        if (!this.isAlive()) {
            if (this instanceof EntityCreature) {
                this.deadTicks += tickDiff;
                if (this.deadTicks >= 15) {
                    //apply death smoke cloud only if it is a creature
                    var aabb = this.getBoundingBox();
                    for (double x = aabb.getMinX(); x <= aabb.getMaxX(); x += 0.5) {
                        for (double z = aabb.getMinZ(); z <= aabb.getMaxZ(); z += 0.5) {
                            for (double y = aabb.getMinY(); y <= aabb.getMaxY(); y += 0.5) {
                                this.getLevel().addParticle(new ExplodeParticle(new Vector3(x, y, z)));
                            }
                        }
                    }
                    this.despawnFromAll();
                    if (!this.isPlayer) {
                        this.remove();
                    }
                }
                return this.deadTicks < 15;
            } else {
                this.despawnFromAll();
                if (!this.isPlayer) {
                    this.remove();
                }
            }
        }
        if (!this.isPlayer) {
            this.blocksAround = null;
            this.collisionBlocks = null;
        }

        boolean wasJustCreated = this.justCreated;
        this.justCreated = false;
        this.stepOnBlocks = null;

        if (wasJustCreated) {
            this.checkChunks();
            if (this.closed) return false;
        }

        if (riding != null && !riding.isAlive() && riding.isRideable() && (!(riding instanceof EntityLiving living) || !living.deadState || living.deathFinalized)) {
            riding.dismountEntity(this, true, false);
        }
        updatePassengers();

        this.updateLeash(tickDiff);

        // Boostable timer tickdown
        if (this.boostableTicks > -1 && this.isBoostable()) {
            this.boostableTicks -= tickDiff;
            if (this.boostableTicks <= 0) {
                this.boostableTicks = -1;
            }
        }

        if (!this.effects.isEmpty()) {
            for (Effect effect : this.effects.values()) {
                effect.onTick(this);

                if (!effect.isInfinite()) {
                    effect.setDuration(effect.getDuration() - tickDiff);

                    if (effect.getDuration() <= 0) {
                        this.removeEffect(effect.getType());
                    }
                }
            }
        }

        boolean hasUpdate = false;

        this.checkBlockCollision();
        this.checkBlockStepOn();

        if (this.y < (level.getMinHeight() - 18) && this.isAlive()) {
            if (this instanceof Player player) {
                if (!player.isCreative()) this.attack(new EntityDamageEvent(this, DamageCause.VOID, 10));
            } else {
                this.attack(new EntityDamageEvent(this, DamageCause.VOID, 10));
                hasUpdate = true;
            }
        }

        if (this.fireTicks > 0 && this.hasEffect(EffectType.FIRE_RESISTANCE)) fireTicks = 0;
        if (this.fireTicks > 0) {
            if (this.fireProof) {
                this.fireTicks -= 4 * tickDiff;
                if (this.fireTicks < 0) {
                    this.fireTicks = 0;
                }
            } else {
                if (((this.fireTicks % 20) == 0 || tickDiff > 20)) {
                    this.attack(new EntityDamageEvent(this, DamageCause.FIRE_TICK, 1));
                }
                this.fireTicks -= tickDiff;
            }
            if (this.fireTicks <= 0) {
                this.extinguish();
            } else if (!this.fireProof && (!(this instanceof Player player) || !player.isSpectator())) {
                this.setDataFlag(ActorFlags.ON_FIRE);
                hasUpdate = true;
            }
        }

        if (this.noDamageTicks > 0) {
            this.noDamageTicks -= tickDiff;
            if (this.noDamageTicks < 0) {
                this.noDamageTicks = 0;
            }
        }

        if (this.portalCooldown > 0) {
            this.portalCooldown = Math.max(0, this.portalCooldown - tickDiff);
            hasUpdate = true;
        }

        if (this.inPortalTicks == 80 && !isDimensionBound()) { // Handle portal teleport
            EntityPortalEnterEvent ev = new EntityPortalEnterEvent(this, PortalType.NETHER);
            getServer().getPluginManager().callEvent(ev);

            if (!ev.isCancelled() && (level.getDimension() == Level.DIMENSION_OVERWORLD || level.getDimension() == Level.DIMENSION_NETHER)) {
                Position newPos = PortalHelper.convertPosBetweenNetherAndOverworld(this, ev.getDestinationLevel());
                if (newPos != null) {
                    IChunk destChunk = newPos.getChunk();
                    if (destChunk.getGenerationState() != ChunkGenerationState.COMPLETE) {
                        newPos.getLevel().syncGenerateChunk(destChunk.getX(), destChunk.getZ());
                        newPos = PortalHelper.convertPosBetweenNetherAndOverworld(this, ev.getDestinationLevel());
                    }
                    if (newPos != null) {
                        // Use Optional for safer portal search
                        Optional<Position> nearestPortalOpt = PortalHelper.getNearestValidPortal(newPos);
                        if (nearestPortalOpt.isPresent()) {
                            if (teleport(nearestPortalOpt.get().add(0.5, 0, 0.5), PlayerTeleportEvent.TeleportCause.NETHER_PORTAL)) {
                                this.portalCooldown = this.portalCooldownDuration;
                            }
                        } else {
                            final Position finalPos = newPos.add(1.5, 1, 1.5);
                            inPortalTicks = 81;
                            PortalHelper.spawnPortal(newPos);
                            if (teleport(finalPos, PlayerTeleportEvent.TeleportCause.NETHER_PORTAL)) {
                                this.portalCooldown = this.portalCooldownDuration;
                            }
                        }
                    } else {
                        getServer().getLogger().warning("Failed to calculate new Nether position for portal teleport.");
                    }
                } else {
                    getServer().getLogger().warning("Failed to convert position between Nether and Overworld for portal teleport.");
                }
            }
        }
        this.age += tickDiff;
        this.ticksLived += tickDiff;

        // Auto-despawn mobs
        if (!this.isPersistent() && this.isAlive()) {
            final int tickNow = this.level.getTick();
            final int softDistSq = DEFAULT_SOFT_DESPAWN_DISTANCE * DEFAULT_SOFT_DESPAWN_DISTANCE;
            final int hardDistSq = DEFAULT_HARD_DESPAWN_DISTANCE * DEFAULT_HARD_DESPAWN_DISTANCE;

            Player nearest = null;
            double nearestSq = Double.MAX_VALUE;

            if (!this.level.getPlayers().isEmpty()) {
                for (Player p : this.level.getPlayers().values()) {
                    if (!p.isOnline() || p.isSpectator()) continue;
                    double dsq = p.distanceSquared(this);
                    if (dsq < nearestSq) {
                        nearestSq = dsq;
                        nearest = p;
                        if (dsq <= softDistSq) {
                            break;
                        }
                    }
                }
            }

            if (nearest == null) {
                return hasUpdate;
            }

            // Hard distance -> immediate despawn
            if (nearestSq > hardDistSq) {
                this.despawnFromAll();
                this.remove();
                return hasUpdate;
            }

            // Soft distance -> start/consume grace
            if (nearestSq <= softDistSq) {
                this.lastPlayerNearbyTick = tickNow;
            } else {
                if (this.lastPlayerNearbyTick == 0) {
                    this.lastPlayerNearbyTick = tickNow;
                } else if ((tickNow - this.lastPlayerNearbyTick) >= DEFAULT_SOFT_DESPAWN_GRACE_TICKS) {
                    this.despawnFromAll();
                    this.remove();
                    return hasUpdate;
                }
            }
        }

        return hasUpdate;
    }

    public void updateMovement() {
        // This is done for backward compatibility with older plugins.
        if (isImmobile() && shouldStopMotionWhenImmobile()) return; //Do not move when immobile

        if (!enableHeadYaw()) {
            this.headYaw = this.yaw;
        }
        double diffPosition = (this.x - this.lastX) * (this.x - this.lastX) + (this.y - this.lastY) * (this.y - this.lastY) + (this.z - this.lastZ) * (this.z - this.lastZ);
        double diffRotation = (enableHeadYaw() ? (this.headYaw - this.lastHeadYaw) * (this.headYaw - this.lastHeadYaw) : 0) + (this.yaw - this.lastYaw) * (this.yaw - this.lastYaw) + (this.pitch - this.lastPitch) * (this.pitch - this.lastPitch);

        double diffMotion = (this.motionX - this.lastMotionX) * (this.motionX - this.lastMotionX) + (this.motionY - this.lastMotionY) * (this.motionY - this.lastMotionY) + (this.motionZ - this.lastMotionZ) * (this.motionZ - this.lastMotionZ);

        if (diffPosition > 0.0001 || diffRotation > 1.0) { //0.2 ** 2, 1.5 ** 2
            if (diffPosition > 0.0001) {
                if (this.isOnGround()) {
                    this.level.getVibrationManager().callVibrationEvent(new VibrationEvent(this instanceof EntityProjectile projectile ? projectile.shootingEntity : this, this.getVector3(), VibrationType.STEP));
                } else if (this.isTouchingWater()) {
                    this.level.getVibrationManager().callVibrationEvent(new VibrationEvent(this instanceof EntityProjectile projectile ? projectile.shootingEntity : this, this.getVector3(), VibrationType.SWIM));
                }
            }

            this.addMovement(this.x, this.isPlayer ? this.y : this.y + this.getBaseOffset(), this.z, this.yaw, this.pitch, this.headYaw);

            this.lastX = this.x;
            this.lastY = this.y;
            this.lastZ = this.z;

            this.lastPitch = this.pitch;
            this.lastYaw = this.yaw;
            this.lastHeadYaw = this.headYaw;

            this.positionChanged = true;
        } else {
            this.positionChanged = false;
        }

        if (diffMotion > 0.0025 || (diffMotion > 0.0001 && (this.motionX * this.motionX + this.motionY * this.motionY + this.motionZ * this.motionZ) <= 0.0001)) { //0.05 ** 2
            this.lastMotionX = this.motionX;
            this.lastMotionY = this.motionY;
            this.lastMotionZ = this.motionZ;

            this.addMotion(this.motionX, this.motionY, this.motionZ);
        }
    }


    public boolean enableHeadYaw() {
        return false;
    }

    /**
     * Add motion (just sending packet will not make the entity actually move, use {@link #setMotion} if needed)
     *
     * @param x       x
     * @param y       y
     * @param z       z
     * @param yaw     left/right rotation
     * @param pitch   up/down rotation
     * @param headYaw headYaw
     */
    public void addMovement(double x, double y, double z, double yaw, double pitch, double headYaw) {
        this.level.addEntityMovement(this, x, y, z, yaw, pitch, headYaw);
    }

    /**
     * Please note that this method only sends a motion packet to the client and does not actually add the motion value to the entity's motion(x|y|z).<p/>
     * If you want to add to the entity's motion, please directly add the motion value to the entity's motion(x|y|z), like this:<p/>
     * entity.motionX += vector3.x;<p/>
     * entity.motionY += vector3.y;<p/>
     * entity.motionZ += vector3.z;<p/>
     * You should not use this method for player entities!
     */
    public void addMotion(double motionX, double motionY, double motionZ) {
        final SetActorMotionPacket packet = new SetActorMotionPacket();
        packet.setTargetRuntimeID(this.runtimeId());
        packet.setMotion(org.cloudburstmc.math.vector.Vector3f.from(motionX, motionY, motionZ));

        Server.broadcastPacket(this.hasSpawned.values(), packet);
    }


    protected void broadcastMovement(boolean tp) {
        final MoveActorAbsoluteData moveData = new MoveActorAbsoluteData();
        moveData.setActorRuntimeID(this.runtimeId());
        moveData.setOnGround(this.onGround);
        moveData.setTeleported(tp);
        moveData.setPos(this.getPosition().toNetwork().add(0f, this.getBaseOffset(), 0f));
        moveData.setRotation(org.cloudburstmc.math.vector.Vector3f.from(this.pitch, this.yaw, this.headYaw));

        final MoveActorAbsolutePacket packet = new MoveActorAbsolutePacket();
        packet.setMoveData(moveData);

        Server.broadcastPacket(hasSpawned.values(), packet);
    }

    public Vector2 getDirectionPlane() {
        return (new Vector2((float) (-Math.cos(Math.toRadians(this.yaw) - Math.PI / 2)), (float) (-Math.sin(Math.toRadians(this.yaw) - Math.PI / 2)))).normalize();
    }

    public BlockFace getHorizontalFacing() {
        return BlockFace.fromHorizontalIndex(NukkitMath.floorDouble((this.yaw * 4.0F / 360.0F) + 0.5D) & 3);
    }

    public boolean onUpdate(int currentTick) {
        if (this.closed) {
            return false;
        }

        int tickDiff = currentTick - this.lastUpdate;
        if (tickDiff == 0) {
            return false;
        }
        if (tickDiff < 0) {
            // Level threads have independent tick counters; a stale tick from the previous level
            // after a cross-level teleport would otherwise stall this entity permanently.
            tickDiff = 1;
        }
        this.lastUpdate = currentTick;

        boolean hasUpdate = this.entityBaseTick(tickDiff);

        if (!this.isImmobile()) {
            this.updateMovement();
        }

        return hasUpdate;
    }


    /// ///////////////////////////////////////////
    /// /////////// RIDEABLE APIS /////////////////
    /// ///////////////////////////////////////////

    public boolean onRiderInput(Player rider, PlayerAuthInputPacket pk) {
        return false;
    }

    /**
     * Return true if getComponentRideable() is not null.
     */
    public boolean isRideable() {
        return getComponentRideable() != null;
    }

    public boolean isRiding() {
        return this.riding != null;
    }

    public List<Entity> getPassengers() {
        return passengers;
    }

    @SuppressWarnings("null")
    public Entity getPassenger() {
        return Iterables.getFirst(this.passengers, null);
    }

    public boolean isPassenger(Entity entity) {
        return this.passengers.contains(entity);
    }

    public boolean isControlling(Entity entity) {
        Entity rider = getRider();
        return rider != null && rider == entity;
    }

    public boolean hasControllingPassenger() {
        return getRider() != null;
    }

    public Entity getRiding() {
        return riding;
    }

    public Entity getRider() {
        if (this.passengers == null || this.passengers.isEmpty()) return null;

        int seat = this.getControllingSeatIndex();
        if (seat < 0) seat = 0;

        Entity rider = this.passengers.get(seat);
        if (rider == null || !rider.isAlive()) return null;

        return rider;
    }

    /**
     * Returns whether this entity can accept passengers (rideable/vehicle).
     * <p>
     * Default: false
     * Custom entities: true only if minecraft:rideable is present.
     */
    public boolean canBeSaddled() {
        if (isCustomEntity()) {
            return meta().has(CustomEntityComponents.PNX_CAN_BE_SADDLED);
        }
        return false;
    }

    public boolean requireSaddleToMount() {
        return false;
    }

    public boolean canBeChested() {
        return false;
    }

    public boolean isChested() {
        return this.getDataFlag(ActorFlags.CHESTED);
    }

    public void setChest(boolean chested) {
        this.setDataFlag(ActorFlags.CHESTED, chested);
    }

    public boolean isEquine() {
        return false;
    }

    /**
     * Play an animation failed to tame
     */
    public void equinePlayTameFailAnimation() {
        this.getLevel().addLevelSoundEvent(this, SoundEvent.MAD, -1, "minecraft:horse", this.isBaby(), false);
        this.setDataFlag(ActorFlags.STANDING);
    }

    /**
     * Stop playing animation failed to tame
     */
    public void equineStopTameFailAnimation() {
        this.setDataFlag(ActorFlags.STANDING, false);
    }

    /**
     * Gets the maximum number of passengers this entity can hold.
     * <p>
     * Default: 1
     */
    public int getSeatCount() {
        RideableComponent r = getComponentRideable();
        return r != null ? Math.max(1, r.seatCount()) : 1;
    }

    /**
     * Gets the maximum number of passengers this entity can hold.
     * <p>
     * Default: 1
     */
    public String getInteractText() {
        RideableComponent r = getComponentRideable();
        return r != null ? r.interactText() : "action.interact.ride.horse";
    }

    /**
     * Returns passenger max width. If 0, ignored.
     */
    public float getPassengerMaxWidth() {
        RideableComponent r = getComponentRideable();
        return r != null ? r.passengerMaxWidth() : 0.0f;
    }

    /**
     * Returns allowed rider family types (Bedrock rideable family_types).
     */
    public Set<String> getAllowedRiderFamilyTypes() {
        RideableComponent r = getComponentRideable();
        return r != null ? r.familyTypes() : Collections.emptySet();
    }

    /**
     * Checks whether a rider entity is allowed to ride this entity.
     * <p>
     * Default rules:
     * - if allowed set is empty => allow
     * - if allowed contains "player" => allow Player
     * - otherwise rider.typeFamily must intersect allowed set
     */
    public boolean isAllowedRider(Entity rider) {
        Set<String> allowed = getAllowedRiderFamilyTypes();
        if (allowed == null || allowed.isEmpty()) return true;

        if (rider instanceof Player) {
            return allowed.contains("player");
        }

        // typeFamily() exists on many entities (you already use it)
        Set<String> fam = rider.typeFamily();
        if (fam == null || fam.isEmpty()) return false;

        for (String f : fam) {
            if (f == null) continue;
            if (allowed.contains(f)) return true;
        }
        return false;
    }

    public int getControllingSeatIndex() {
        RideableComponent r = getComponentRideable();
        return r != null ? r.controllingSeat() : 0;
    }

    /**
     * Returns the {@link RideableComponent} associated with this entity.
     * <p>
     * The rideable component defines seat configuration, rider interaction rules,
     * and which seat controls entity movement.
     * </p>
     *
     * @return the {@link RideableComponent} if defined for this custom entity,
     * or {@code null} if the entity is not custom or does not have
     * the {@code minecraft:rideable} component.
     */
    public @Nullable RideableComponent getComponentRideable() {
        if (!isCustomEntity()) return null;
        return meta().getRideableComponent(CustomEntityComponents.RIDEABLE);
    }

    /**
     * Return the default base mounted offset for a passenger.
     */
    public Vector3f getMountedOffset(Entity passenger) {
        if (passenger.isPlayer) {
            float standingEyeHeight = passenger.getHeight() * 0.9f;
            float mountedOffsetY = standingEyeHeight * SEATED_FACTOR;
            return new Vector3f(0f, mountedOffsetY, 0f);
        }
        float mountedOffsetY = -passenger.getHeight() * 0.24691358f;
        return new Vector3f(0f, mountedOffsetY, 0f);
    }

    /**
     * Set ride to allow input controls.
     */
    public boolean setInputControls(boolean enabled) {
        if (enabled && !this.canEnableWASDControls()) return false;

        switch (getInputControlType()) {
            case GROUND: {
                this.setDataFlag(ActorFlags.WASD_CONTROLLED, enabled);
                this.setDataFlag(ActorFlags.WASD_FREE_CAMERA_CONTROLLED, false);

                if (enabled) {
                    this.setDataFlag(ActorFlags.DOES_SERVER_AUTH_ONLY_DISMOUNT, false);
                    this.setDataFlag(ActorFlags.CAN_USE_VERTICAL_MOVEMENT_ACTION, false);
                }
                return true;
            }
            case AIR: {
                this.setDataFlag(ActorFlags.WASD_FREE_CAMERA_CONTROLLED, enabled);
                this.setDataFlag(ActorFlags.WASD_CONTROLLED, false);

                if (enabled) {
                    this.setDataFlag(ActorFlags.DOES_SERVER_AUTH_ONLY_DISMOUNT, true);
                    this.setDataFlag(ActorFlags.CAN_USE_VERTICAL_MOVEMENT_ACTION, true);
                    this.setDataFlag(ActorFlags.BODY_ROTATION_ALWAYS_FOLLOWS_HEAD, true);
                    this.setDataFlag(ActorFlags.USES_LEGACY_FRICTION, false);
                } else {
                    this.setDataFlag(ActorFlags.DOES_SERVER_AUTH_ONLY_DISMOUNT, false);
                    this.setDataFlag(ActorFlags.CAN_USE_VERTICAL_MOVEMENT_ACTION, false);
                    this.setDataFlag(ActorFlags.BODY_ROTATION_ALWAYS_FOLLOWS_HEAD, false);
                    this.setDataFlag(ActorFlags.USES_LEGACY_FRICTION, true);
                }
                return true;
            }
            case WATER: {
                this.setDataFlag(ActorFlags.WASD_FREE_CAMERA_CONTROLLED, enabled);
                this.setDataFlag(ActorFlags.WASD_CONTROLLED, false);
                this.setDataFlag(ActorFlags.CAN_USE_VERTICAL_MOVEMENT_ACTION, false);
                this.setDataFlag(ActorFlags.BODY_ROTATION_ALWAYS_FOLLOWS_HEAD, enabled);
                this.setDataFlag(ActorFlags.DOES_SERVER_AUTH_ONLY_DISMOUNT, false);
                return true;
            }
            default:
                return false;
        }
    }

    public boolean canEnableWASDControls() {
        return this.isRideable() && (!this.canBeSaddled() || this.isSaddled());
    }

    public boolean rideCanJump() {
        return this.isRideable() && (this.getRideJumpStrength() > 0f && this.getDataFlag(ActorFlags.CAN_POWER_JUMP));
    }

    public boolean rideHasVerticalMove() {
        return this.isRideable() && this.isAirControlled();
    }

    public boolean isSaddled() {
        return this.getDataFlag(ActorFlags.SADDLED);
    }

    public boolean setSaddle(boolean saddled) {
        if (!this.isRideable()) return false;
        if (!this.canBeSaddled()) return false;

        boolean current = this.getDataFlag(ActorFlags.SADDLED);
        if (current == saddled) return false;

        this.setDataFlag(ActorFlags.SADDLED, saddled);
        return true;
    }

    public boolean removeSaddle() {
        if (!this.isRideable()) return false;
        if (!this.canBeSaddled()) return false;
        if (!this.getDataFlag(ActorFlags.SADDLED)) return false;

        this.setDataFlag(ActorFlags.SADDLED, false);
        return true;
    }

    public boolean setCanPowerJump(boolean enabled) {
        if (enabled && !this.isRideable()) return false;
        this.setDataFlag(ActorFlags.CAN_POWER_JUMP, enabled);
        return true;
    }

    public boolean canPowerJump() {
        return this.getDataFlag(ActorFlags.CAN_POWER_JUMP);
    }

    public boolean setCanDash(boolean enabled) {
        if (enabled && !this.isRideable()) return false;
        this.setDataFlag(ActorFlags.CAN_DASH, enabled);
        return true;
    }

    public void setDashCooldown(boolean value) {
        this.setDataFlag(ActorFlags.HAS_DASH_COOLDOWN, value);
    }

    public boolean hasDashCooldown() {
        return this.getDataFlag(ActorFlags.HAS_DASH_COOLDOWN);
    }

    public boolean canDash() {
        return this.getDataFlag(ActorFlags.CAN_DASH);
    }

    /**
     * Returns runtime state of entity has any WASD controls
     */
    public boolean hasWASDControls() {
        return this.isGroundControlled() || this.isAirControlled();
    }

    /**
     * Returns runtime state of entity if is ground controlled
     */
    public boolean isGroundControlled() {
        return this.getDataFlag(ActorFlags.WASD_CONTROLLED);
    }

    /**
     * Returns runtime state of entity if is air controlled
     */
    public boolean isAirControlled() {
        return this.getDataFlag(ActorFlags.WASD_FREE_CAMERA_CONTROLLED);
    }

    /**
     * Define the default input control type
     */
    public RideableComponent.InputType getInputControlType() {
        return null;
    }


    /// ///////////////////////////////////////////
    /// //////////// MOUNT CHAIN //////////////////
    /// ///////////////////////////////////////////

    public boolean mountEntity(Entity entity) {
        return mountEntity(entity, false);
    }

    /**
     * @deprecated Use {@link #mountEntity(Entity, boolean)}. Link type is derived from seat index.
     */
    @Deprecated
    public boolean mountEntity(Entity entity, ActorLinkType mode) {
        boolean ok = mountEntity(entity, false); // not rider initiated by default
        if (!ok || entity.riding != this) return ok;

        // Preserve legacy intent:
        if (mode == ActorLinkType.RIDING) {
            forcePassengerToSeat(entity, 0);
        } else if (mode == ActorLinkType.PASSENGER) {
            forcePassengerToPassengerSeat(entity);
        }
        // refresh seats/positions/links after forcing
        updatePassengers(true, false);
        return true;
    }

    /**
     * INTERNAL LEGACY COMPATIBILITY HELPER.
     * <p>
     * Forces a passenger to occupy a given seat index (list index).
     * <p>
     * This exists ONLY to preserve behavior of deprecated
     * {@link #mountEntity(Entity, ActorLinkType)} and MUST NOT be exposed
     * to plugins or subclasses.
     * <p>
     * Does not broadcast or reposition passengers; caller must invoke
     * {@link #updatePassengers(boolean, boolean)} afterwards.
     *
     * @return true if passenger order changed
     * Planned removal: after 6 months (>= 2026-08-19).
     */
    @Deprecated(since = "2.0.0", forRemoval = true)
    private boolean forcePassengerToSeat(Entity entity, int seatIndex) {
        if (entity == null) return false;
        int cur = passengers.indexOf(entity);
        if (cur < 0) return false;

        int maxSeat = Math.max(0, passengers.size() - 1);
        int dst = Math.max(0, Math.min(seatIndex, maxSeat));
        if (cur == dst) return false;

        passengers.remove(cur);
        passengers.add(dst, entity);
        return true;
    }

    /**
     * INTERNAL LEGACY COMPATIBILITY HELPER.
     * <p>
     * Forces a passenger to be placed in a non-rider seat (index >= 1),
     * preserving old PASSENGER semantics from
     * {@link #mountEntity(Entity, ActorLinkType)}.
     *
     * @return true if passenger order changed
     * Planned removal: after 6 months (>= 2026-08-19).
     */
    @Deprecated(since = "2.0.0", forRemoval = true)
    private boolean forcePassengerToPassengerSeat(Entity entity) {
        if (entity == null) return false;

        int cur = passengers.indexOf(entity);
        if (cur < 0) return false;

        if (cur != 0) return false;
        if (passengers.size() < 2) return false;

        passengers.remove(0);
        passengers.add(1, entity);
        return true;
    }

    public boolean mountEntity(@NotNull Entity entity, boolean riderInitiated) {
        if (!isRideable() || entity.isSneaking()) return false;

        if (isPassenger(entity) || (entity.riding != null && !entity.riding.dismountEntity(entity, false, false))) {
            return false;
        }

        int seatCount = Math.max(1, getSeatCount());
        if (passengers.size() >= seatCount) return false;

        if (!isAllowedRider(entity)) return false;

        float maxW = getPassengerMaxWidth();
        if (maxW > 0f && entity.getWidth() > maxW) return false;

        EntityVehicleEnterEvent ev = new EntityVehicleEnterEvent(entity, this);
        server.getPluginManager().callEvent(ev);
        if (ev.isCancelled()) return false;

        entity.riding = this;
        entity.setDataFlag(ActorFlags.RIDING, true, false);
        passengers.add(entity);

        if (entity.uniqueIdLong() != 0) {
            this.persistedActorLinkIds.putIfAbsent(entity.uniqueIdLong(), Integer.MAX_VALUE);
        }

        markActorLinksDirty();
        updatePassengers(true, riderInitiated);

        return true;
    }

    protected void updatePassengerPosition(Entity passenger) {
        Vector3f seat = passenger.getSeatPosition(passenger);
        if (seat == null) seat = new Vector3f(0, getHeight() * SEATED_FACTOR, 0);

        double yawRad = Math.toRadians(this.yaw);
        double cos = Math.cos(yawRad);
        double sin = Math.sin(yawRad);

        // rotate local seat X/Z into world X/Z
        double ox = seat.x * cos - seat.z * sin;
        double oz = seat.x * sin + seat.z * cos;

        passenger.setPosition(new Vector3(
                this.x + ox,
                this.y + seat.y,
                this.z + oz
        ));
    }

    public void updatePassengers(boolean sendLinks, boolean riderInitiated) {
        if (passengers.isEmpty()) {
            passengerCount = 0;
            refreshRideMemory();
            return;
        }

        for (Entity passenger : new ArrayList<>(passengers)) {
            if (!passenger.isAlive()) dismountEntity(passenger, sendLinks, false);
        }
        if (passengers.isEmpty()) {
            passengerCount = 0;
            refreshRideMemory();
            return;
        }

        boolean reordered = reorderPassengers(passengers);
        if (reordered) markActorLinksDirty();
        boolean countChanged = (passengers.size() != passengerCount);
        passengerCount = passengers.size();

        if (reordered || riderInitiated || countChanged) {
            applySeatOffsets();
        }
        refreshRideMemory();

        for (Entity p : passengers) {
            updatePassengerPosition(p);
        }

        if (sendLinks || reordered) {
            broadcastLinksForAllPassengers(riderInitiated);
        }
    }

    public void updatePassengers(boolean sendLinks) {
        updatePassengers(sendLinks, false);
    }

    public void updatePassengers() {
        updatePassengers(false, false);
    }

    protected boolean reorderPassengers(List<Entity> passengers) {
        if (passengers.size() < 2) return false;

        int controlSeat = getControllingSeatIndex();
        if (controlSeat < 0) controlSeat = 0;
        if (controlSeat >= passengers.size()) controlSeat = passengers.size() - 1;

        Entity current = passengers.get(controlSeat);

        // Only reorder if controlling seat is not a player and there is a player aboard
        if (current instanceof Player) return false;

        int bestIdx = -1;
        for (int i = 0; i < passengers.size(); i++) {
            if (passengers.get(i) instanceof Player) {
                bestIdx = i;
                break;
            }
        }
        if (bestIdx == -1 || bestIdx == controlSeat) return false;

        Entity best = passengers.remove(bestIdx);
        if (bestIdx < controlSeat) controlSeat--;
        passengers.add(controlSeat, best);
        return true;
    }

    protected void refreshRideMemory() {
        if (!(this instanceof EntityIntelligent ei)) return;

        Entity controller = null;
        int controlSeat = getControllingSeatIndex();
        if (controlSeat < 0) controlSeat = 0;
        if (controlSeat < passengers.size()) controller = passengers.get(controlSeat);

        if (controller != null && controller.isAlive()) {
            ei.getMemoryStorage().put(CoreMemoryTypes.RIDER_NAME, controller.getName());
        } else {
            ei.getMemoryStorage().put(CoreMemoryTypes.RIDER_NAME, null);
        }
    }

    /**
     * Broadcasts the mounted movement of all player passengers.
     */
    public void broadcastMountedPassengerMovements() {
        if (this.passengers.isEmpty()) return;

        for (Entity passenger : List.copyOf(this.passengers)) {
            if (passenger instanceof Player player && player.getRiding() == this) {
                player.broadcastMountedMovement();
            }
        }
    }

    /**
     * Resolves the seat offset to apply to a passenger for a specific seat index.
     */
    public @Nullable RideableComponent.Seat getRideSeatFor(int seatIndex) {
        RideableComponent r = getComponentRideable();
        if (r == null) return null;

        List<RideableComponent.Seat> seats = r.seats();
        if (seats == null || seats.isEmpty()) return null;

        if (seatIndex < 0 || seatIndex >= seats.size()) return null;
        return seats.get(seatIndex);
    }

    public Vector3f getSeatOffsetFor(int seatIndex, Entity passenger) {
        Vector3f seat = null;

        RideableComponent.Seat sm = getRideSeatFor(seatIndex);
        if (sm != null) seat = sm.position();
        if (seat == null) seat = new Vector3f(0f, 0f, 0f);

        Vector3f base = getMountedOffset(passenger);

        return new Vector3f(
                base.x + seat.x,
                base.y + seat.y,
                base.z + seat.z
        );
    }

    protected void applySeatOffsets() {
        for (int i = 0; i < passengers.size(); i++) {
            Entity p = passengers.get(i);

            RideableComponent.Seat sm = getRideSeatFor(i);
            Vector3f seatOffset = getSeatOffsetFor(i, p);

            p.setSeatPosition(seatOffset, false);

            if (sm != null) {
                Vector3f raw = sm.position();
                if (raw == null) raw = new Vector3f(0f, 0f, 0f);
                p.seatRawOffset = raw;

                Float tpc = sm.thirdPersonCameraRadius();
                if (tpc != null) {
                    p.setSeatThirdPersonCameraRadius(tpc, false);
                }

                Float relax = sm.cameraRelaxDistanceSmoothing();
                if (relax != null) {
                    p.setSeatCameraRelaxDistanceSmoothing(relax, false);
                }

                Float lock = sm.lockRiderRotationDegrees();
                boolean bodyFollowsHead = this.getDataFlag(ActorFlags.BODY_ROTATION_ALWAYS_FOLLOWS_HEAD);

                if (lock != null) {
                    p.setSeatLockPassengerRotation(!bodyFollowsHead, false);
                    p.setSeatLockRiderRotationDegrees(lock, false);
                } else {
                    p.setSeatLockPassengerRotation(false, false);
                    p.setSeatLockRiderRotationDegrees(0.0f, false);
                }

                Float rot = sm.rotateRiderByDegrees();
                if (rot != null) {
                    p.setSeatRotationOffset(true, false);
                    p.setSeatRotateRiderByDegrees(rot, false);
                } else {
                    p.setSeatRotationOffset(false, false);
                    p.setSeatRotateRiderByDegrees(0.0f, false);
                }
            }

            p.sendData(this.hasSpawned.values().toArray(Player.EMPTY_ARRAY), p.getSeatDataMap());
        }
    }

    private void restoreActorLinksFromNBT() {
        this.persistedActorLinkIds.clear();

        if (this.nbt == null || this.level == null) return;
        if (!this.nbt.containsList(NBT_LINKS_TAG)) return;

        ListTag<CompoundTag> links = this.nbt.getList(NBT_LINKS_TAG, CompoundTag.class);

        for (CompoundTag link : links.getAll()) {
            if (!link.containsNumber(NBT_LINK_ENTITY_ID)) continue;
            if (!link.containsNumber(NBT_LINK_ID)) continue;

            long passengerUniqueId = link.getLong(NBT_LINK_ENTITY_ID);
            int linkId = link.getInt(NBT_LINK_ID);

            if (passengerUniqueId == 0) continue;
            if (passengerUniqueId == this.uniqueIdLong()) continue;
            if (linkId < 0) continue;

            this.persistedActorLinkIds.merge(passengerUniqueId, linkId, Math::min);
        }

        List<Map.Entry<Long, Integer>> orderedLinks = new ArrayList<>(this.persistedActorLinkIds.entrySet());

        orderedLinks.sort(Comparator
            .comparingInt((Map.Entry<Long, Integer> entry) -> entry.getValue())
            .thenComparingLong(entry -> entry.getKey()));

        for (Map.Entry<Long, Integer> link : orderedLinks) {
            this.level.queueActorLink(this, link.getKey(), link.getValue());
        }
    }

    /**
     * Restores a persisted riding relationship for an actor passenger.
     *
     * @param passenger passenger entity
     * @param linkId persisted actor link index
     * @return whether the relationship was restored
     */
    public boolean restoreActorLink(@NotNull Entity passenger, int linkId) {
        if (this.closed || passenger.closed) return false;
        if (passenger == this) return false;
        if (passenger.level != this.level) return false;
        if (linkId < 0) return false;

        if (passenger.riding != null && passenger.riding != this) return false;

        passenger.riding = this;
        passenger.setDataFlag(ActorFlags.RIDING, true, false);
        this.persistedActorLinkIds.put(passenger.uniqueIdLong(), linkId);

        if (!this.passengers.contains(passenger)) this.passengers.add(passenger);
        this.passengers.sort(Comparator.comparingInt(current -> this.persistedActorLinkIds.getOrDefault(current.uniqueIdLong(), Integer.MAX_VALUE)));
        this.passengerCount = this.passengers.size();

        applySeatOffsets();
        refreshRideMemory();

        for (Entity current : this.passengers) {
            updatePassengerPosition(current);
        }

        return true;
    }

    private void markActorLinksDirty() {
        this.actorLinksDirty = true;
        if (this.chunk != null) this.chunk.setChanged();
    }

    private void saveActorLinks() {
        if (!this.actorLinksDirty && this.nbt.containsList(NBT_LINKS_TAG)) return;
        List<Map.Entry<Long, Integer>> persistedLinks = new ArrayList<>(this.persistedActorLinkIds.entrySet());

        persistedLinks.sort(Comparator
                .comparingInt((Map.Entry<Long, Integer> entry) -> entry.getValue())
                .thenComparingLong(entry -> entry.getKey()));

        ListTag<CompoundTag> links = new ListTag<>();
        Set<Long> writtenUniqueIds = new HashSet<>();
        Map<Long, Integer> normalizedLinkIds = new HashMap<>();

        int linkId = 0;

        for (Entity passenger : this.passengers) {
            if (passenger == null || passenger.closed) continue;

            long passengerUniqueId = passenger.uniqueIdLong();

            if (passengerUniqueId == 0) continue;
            if (!writtenUniqueIds.add(passengerUniqueId)) continue;

            links.add(new CompoundTag()
                        .putLong(NBT_LINK_ENTITY_ID, passengerUniqueId)
                        .putInt(NBT_LINK_ID, linkId));

            normalizedLinkIds.put(passengerUniqueId, linkId);
            linkId++;
        }

        for (Map.Entry<Long, Integer> persistedLink : persistedLinks) {
            long passengerUniqueId = persistedLink.getKey();
            if (writtenUniqueIds.contains(passengerUniqueId)) continue;
            Entity loadedPassenger = this.level != null ? this.level.getEntityByUniqueId(passengerUniqueId ) : null;
            if (loadedPassenger != null && loadedPassenger.riding != this) continue;

            writtenUniqueIds.add(passengerUniqueId);
            links.add(new CompoundTag().putLong(NBT_LINK_ENTITY_ID, passengerUniqueId).putInt(NBT_LINK_ID, linkId));
            normalizedLinkIds.put(passengerUniqueId, linkId);
            linkId++;
        }

        if (links.size() == 0) {
            this.nbt.remove(NBT_LINKS_TAG);
        } else {
            this.nbt.putList(NBT_LINKS_TAG, links);
        }

        this.persistedActorLinkIds.clear();
        this.persistedActorLinkIds.putAll(normalizedLinkIds);
        this.actorLinksDirty = false;
    }

    /// ///////////////////////////////////////////
    /// ////////// DISMOUNT CHAIN /////////////////
    /// ///////////////////////////////////////////

    public boolean dismountEntity(Entity entity) {
        return this.dismountEntity(entity, true, true);
    }

    public boolean dismountEntity(Entity entity, boolean sendLinks) {
        return this.dismountEntity(entity, sendLinks, true);
    }

    public boolean dismountEntity(Entity entity, boolean sendLinks, boolean riderInitiated) {
        int seatIndex = passengers.indexOf(entity);
        Location lookLocation = entity.getLocation();

        EntityVehicleExitEvent ev = new EntityVehicleExitEvent(entity, this);
        server.getPluginManager().callEvent(ev);
        if (ev.isCancelled()) {
            if (seatIndex == 0) {
                broadcastLinkPacket(entity, ActorLinkType.RIDING, riderInitiated);
            } else if (seatIndex != -1) {
                broadcastLinkPacket(entity, ActorLinkType.PASSENGER, riderInitiated);
            }
            return false;
        }

        if (entity instanceof Player p) clearSeatData(p);

        if (sendLinks) {
            broadcastLinkPacket(entity, ActorLinkType.NONE, riderInitiated);
        }

        detachPassenger(entity);

        Vector3 dismount = resolveDismountPosition(entity);
        lookLocation.setComponents(dismount.x, dismount.y, dismount.z);

        if (entity instanceof Player p) {
            p.teleport(lookLocation);
            p.resetFallDistance();
        } else {
            entity.setPosition(dismount);
            entity.setRotation((float) lookLocation.yaw, (float) lookLocation.pitch);
            entity.updateMovement();
        }

        updatePassengers(sendLinks, false);

        if (entity instanceof Player p) p.resetFallDistance();
        return true;
    }

    /**
     * Clears an existing passenger link without firing events or moving the passenger.
     * Used after an accepted dismount or when a vehicle can no longer carry its passenger.
     * @param entity the passenger being detached
     */
    protected void detachPassenger(@NotNull Entity entity) {
        entity.riding = null;
        entity.setDataFlag(ActorFlags.RIDING, false);
        entity.setSeatPosition(new Vector3f(), false);
        entity.seatRawOffset = null;
        passengers.remove(entity);
        persistedActorLinkIds.remove(entity.uniqueIdLong());
        markActorLinksDirty();
    }

    public RideableComponent.DismountMode getDismountMode() {
        RideableComponent r = getComponentRideable();
        return r != null ? r.dismountMode() : RideableComponent.DismountMode.DEFAULT;
    }

    protected Vector3 resolveDismountPosition(Entity passenger) {
        RideableComponent.DismountMode mode = getDismountMode();

        double cx = this.x;
        double cz = this.z;

        switch (mode) {
            case ON_TOP_CENTER: {
                double y = this.y + this.getHeight() + 0.01;
                return new Vector3(cx, y, cz);
            }
            case DEFAULT:
            default: {
                Vector3 found = findValidGroundDismountAround(passenger);
                if (found != null) return found;
                return new Vector3(cx, this.y + 0.5, cz);
            }
        }
    }

    protected Vector3 findValidGroundDismountAround(Entity passenger) {
        final double r = Math.max(0.6, (this.getWidth() * 0.5) + 0.3);

        final double[][] offsets = new double[][]{
                {r, 0}, {-r, 0}, {0, r}, {0, -r},
                {r, r}, {r, -r}, {-r, r}, {-r, -r}
        };

        for (double[] o : offsets) {
            double px = this.x + o[0];
            double pz = this.z + o[1];
            int baseY = (int) Math.floor(this.y);
            Vector3 pos = findGroundSpotAt(px, baseY, pz, passenger);
            if (pos != null) return pos;
        }
        return null;
    }

    protected Vector3 findGroundSpotAt(double x, int y, double z, Entity passenger) {
        final int bx = (int) Math.floor(x);
        final int bz = (int) Math.floor(z);

        final int minStandY = (int) Math.floor(this.y + 0.001);

        for (int dy = 2; dy >= -3; dy--) {
            int fy = y + dy;
            if (fy < minStandY) continue;

            Block ground = this.level.getBlock(bx, fy - 1, bz);
            if (ground == null || !ground.isSolid()) continue;
            if (ground.up().isSolid()) continue;
            if (!hasSpaceToDismount(x, fy, z, passenger)) continue;
            return new Vector3(x, fy + 0.01, z);
        }
        return null;
    }

    protected boolean hasSpaceToDismount(double x, int y, double z, Entity passenger) {
        Block feet = this.level.getBlock((int) Math.floor(x), y, (int) Math.floor(z));
        Block head = this.level.getBlock((int) Math.floor(x), y + 1, (int) Math.floor(z));

        if (feet != null && feet.isSolid()) return false;
        if (head != null && head.isSolid()) return false;

        return true;
    }

    public void clearSeatData(Player passenger) {
        passenger.setSeatCameraRelaxDistanceSmoothing(0.0f, false);
        passenger.setSeatLockPassengerRotation(false, false);
        passenger.setSeatLockRiderRotationDegrees(0.0f, false);
        passenger.setSeatThirdPersonCameraRadius(0.0f, false);
        passenger.setSeatRotationOffset(false, false);
        passenger.setSeatRotateRiderByDegrees(0.0f, false);

        passenger.sendData(passenger, passenger.getSeatDataMap());
    }


    /// ///////////////////////////////////////////
    /// ///// PASSENGER SEAT META SYNC ////////////
    /// ///////////////////////////////////////////

    public Vector3f getSeatPosition(Entity passenger) {
        return Vector3f.fromNetwork(this.getDataProperty(ActorDataTypes.SEAT_OFFSET, this.getSeatOffsetFor(this.passengers.indexOf(passenger), passenger).toNetwork()));
    }

    public void setSeatPosition(Vector3f pos) {
        this.setSeatPosition(pos, true);
    }

    public void setSeatPosition(Vector3f pos, boolean send) {
        if (pos == null) return;
        this.setDataProperty(ActorDataTypes.SEAT_OFFSET, pos.toNetwork(), send);
    }

    public @Nullable Float getSeatThirdPersonCameraRadius() {
        return this.getDataProperty(ActorDataTypes.SEAT_THIRD_PERSON_CAMERA_RADIUS);
    }

    public void setSeatThirdPersonCameraRadius(@Nullable Float v) {
        this.setSeatThirdPersonCameraRadius(v, true);
    }

    public void setSeatThirdPersonCameraRadius(@Nullable Float v, boolean send) {
        if (v == null) return;
        this.setDataProperty(ActorDataTypes.SEAT_THIRD_PERSON_CAMERA_RADIUS, v, send);
    }

    public @Nullable Float getSeatCameraRelaxDistanceSmoothing() {
        return this.getDataProperty(ActorDataTypes.SEAT_CAMERA_RELAX_DISTANCE_SMOOTHING);
    }

    public void setSeatCameraRelaxDistanceSmoothing(@Nullable Float v) {
        this.setSeatCameraRelaxDistanceSmoothing(v, true);
    }

    public void setSeatCameraRelaxDistanceSmoothing(@Nullable Float v, boolean send) {
        if (v == null) return;
        this.setDataProperty(ActorDataTypes.SEAT_CAMERA_RELAX_DISTANCE_SMOOTHING, v, send);
    }

    public @Nullable Float getSeatLockRiderRotationDegrees() {
        return this.getDataProperty(ActorDataTypes.SEAT_LOCK_PASSENGER_ROTATION_DEGREES);
    }

    public void setSeatLockRiderRotationDegrees(@Nullable Float v) {
        this.setSeatLockRiderRotationDegrees(v, true);
    }

    public void setSeatLockRiderRotationDegrees(@Nullable Float v, boolean send) {
        if (v == null) return;
        this.setDataProperty(ActorDataTypes.SEAT_LOCK_PASSENGER_ROTATION_DEGREES, v, send);
    }

    public @Nullable Float getSeatRotateRiderByDegrees() {
        return this.getDataProperty(ActorDataTypes.SEAT_ROTATION_OFFSET_DEGREES);
    }

    public void setSeatRotateRiderByDegrees(@Nullable Float v) {
        this.setSeatRotateRiderByDegrees(v, true);
    }

    public void setSeatRotateRiderByDegrees(@Nullable Float v, boolean send) {
        if (v == null) return;
        this.setDataProperty(ActorDataTypes.SEAT_ROTATION_OFFSET_DEGREES, v, send);
    }

    public void setSeatLockPassengerRotation(boolean value) {
        this.setSeatLockPassengerRotation(value, true);
    }

    public void setSeatLockPassengerRotation(boolean value, boolean send) {
        this.setDataProperty(ActorDataTypes.SEAT_LOCK_PASSENGER_ROTATION, value, send);
    }

    public void setSeatRotationOffset(boolean value) {
        this.setSeatRotationOffset(value, true);
    }

    public void setSeatRotationOffset(boolean value, boolean send) {
        this.setDataProperty(ActorDataTypes.SEAT_ROTATION_OFFSET, value, send);
    }

    protected ActorDataMap getSeatDataMap() {
        ActorDataMap data = new ActorDataMap();

        if (this.actorDataMap.containsKey(ActorDataTypes.SEAT_OFFSET)) {
            data.put(ActorDataTypes.SEAT_OFFSET, this.actorDataMap.get(ActorDataTypes.SEAT_OFFSET));
        }

        if (this.actorDataMap.containsKey(ActorDataTypes.SEAT_THIRD_PERSON_CAMERA_RADIUS)) {
            data.put(ActorDataTypes.SEAT_THIRD_PERSON_CAMERA_RADIUS, this.actorDataMap.get(ActorDataTypes.SEAT_THIRD_PERSON_CAMERA_RADIUS));
        }

        if (this.actorDataMap.containsKey(ActorDataTypes.SEAT_CAMERA_RELAX_DISTANCE_SMOOTHING)) {
            data.put(ActorDataTypes.SEAT_CAMERA_RELAX_DISTANCE_SMOOTHING, this.actorDataMap.get(ActorDataTypes.SEAT_CAMERA_RELAX_DISTANCE_SMOOTHING));
        }

        if (this.actorDataMap.containsKey(ActorDataTypes.SEAT_LOCK_PASSENGER_ROTATION)) {
            data.put(ActorDataTypes.SEAT_LOCK_PASSENGER_ROTATION, this.actorDataMap.get(ActorDataTypes.SEAT_LOCK_PASSENGER_ROTATION));
        }

        if (this.actorDataMap.containsKey(ActorDataTypes.SEAT_LOCK_PASSENGER_ROTATION_DEGREES)) {
            data.put(ActorDataTypes.SEAT_LOCK_PASSENGER_ROTATION_DEGREES, this.actorDataMap.get(ActorDataTypes.SEAT_LOCK_PASSENGER_ROTATION_DEGREES));
        }

        if (this.actorDataMap.containsKey(ActorDataTypes.SEAT_ROTATION_OFFSET)) {
            data.put(ActorDataTypes.SEAT_ROTATION_OFFSET, this.actorDataMap.get(ActorDataTypes.SEAT_ROTATION_OFFSET));
        }

        if (this.actorDataMap.containsKey(ActorDataTypes.SEAT_ROTATION_OFFSET_DEGREES)) {
            data.put(ActorDataTypes.SEAT_ROTATION_OFFSET_DEGREES, this.actorDataMap.get(ActorDataTypes.SEAT_ROTATION_OFFSET_DEGREES));
        }

        return data;
    }

    /// ///////////////////////////////////////////
    /// //////// UPDATE LINK PACKETS //////////////
    /// ///////////////////////////////////////////

    protected void broadcastLinkPacket(Entity rider, ActorLinkType type) {
        broadcastLinkPacket(rider, type, type != ActorLinkType.NONE);
    }

    protected void broadcastLinkPacket(Entity rider, ActorLinkType type, boolean riderInitiated) {
        final SetActorLinkPacket packet = new SetActorLinkPacket();
        packet.setLink(
                new ActorLink(
                        this.uniqueIdLong(),
                        rider.uniqueIdLong(),
                        type,
                        false,
                        riderInitiated,
                        0f
                )
        );
        Server.broadcastPacket(this.hasSpawned.values(), packet);
    }

    protected void broadcastLinksForAllPassengers(boolean riderInitiated) {
        int controlSeat = getControllingSeatIndex();

        for (int i = 0; i < passengers.size(); i++) {
            Entity p = passengers.get(i);
            broadcastLinkPacket(p, i == controlSeat ? ActorLinkType.RIDING : ActorLinkType.PASSENGER, riderInitiated);
        }
    }

    //////////////////////////////////////////////
    /////////// FINISH RIDABLE APIs //////////////
    //////////////////////////////////////////////


    /**
     * Returns the item identifier that can control this entity when held by a rider.
     * <p>
     * This corresponds to the {@code minecraft:item_controllable} component and
     * defines which item allows the rider to steer or trigger special movement
     * behavior (for example, warped fungus on a stick for striders).
     * </p>
     *
     * @return the controlling item identifier, or {@code null} if the entity is
     * not custom or no controllable item is defined.
     */
    public @Nullable String getItemControllable() {
        if (!isCustomEntity()) return null;

        CustomEntityDefinition.Meta.ItemControllable ic = meta().getItemControllable(CustomEntityComponents.ITEM_CONTROLLABLE);
        if (ic == null) return null;

        String v = ic.controlItems();
        return (v == null || v.isBlank()) ? null : v;
    }

    /**
     * Returns the {@link EquippableComponent} associated with this entity.
     * <p>
     * The equippable component defines which equipment slots the entity supports
     * and what items can be equipped into those slots.
     * </p>
     *
     * @return the {@link EquippableComponent} if defined for this custom entity,
     * or {@code null} if the entity is not custom or does not define the
     * {@code minecraft:equippable} component.
     */
    public @Nullable EquippableComponent getComponentEquippable() {
        if (!isCustomEntity()) return null;
        return meta().getEquippableComponent(CustomEntityComponents.EQUIPPABLE);
    }

    /**
     * Returns the {@code minecraft:attack} component definition used by this entity.
     *
     * @return attack component, or {@code null} when not defined
     */
    public @Nullable AttackComponent getComponentAttack() {
        if (!isCustomEntity() || !meta().has(CustomEntityComponents.ATTACK)) return null;
        return meta().getDefinitionAttackComponent(CustomEntityComponents.ATTACK);
    }

    /**
     * Returns the {@code minecraft:attack_damage} component definition used by this entity.
     *
     * @return attack damage component, or {@code null} when not defined
     */
    public @Nullable AttackDamageComponent getComponentAttackDamage() {
        if (!isCustomEntity() || !meta().has(CustomEntityComponents.ATTACK_DAMAGE)) return null;
        return meta().getDefinitionAttackDamageComponent(CustomEntityComponents.ATTACK_DAMAGE);
    }

    /**
     * Returns the {@code minecraft:health} component definition used by this entity.
     *
     * <p>This method defines the initial health model of the entity, including fixed
     * health values and ranged health values used for genetics/randomized initialization.</p>
     *
     * <p>Example (fixed value):</p>
     * <pre>{@code
     * @Override
     * public HealthComponent getComponentHealth() {
     *     return HealthComponent.value(8);
     * }
     * }</pre>
     *
     * <p>Example (range/genetics):</p>
     * <pre>{@code
     * @Override
     * public HealthComponent getComponentHealth() {
     *     return HealthComponent.range(15, 30);
     * }
     * }</pre>
     *
     * @return The resolved health component definition for this entity.
     */
    public HealthComponent getComponentHealth() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.HEALTH)) {
            HealthComponent ht = meta().getDefinitionHealthComponent(CustomEntityComponents.HEALTH);
            if (ht != null) return ht;
        }
        return HealthComponent.defaults();
    }

    /**
     * Applies the initial health attribute state for a non-player entity.
     *
     * <p>This method is intended to run only during initial entity setup. If the entity
     * already has a persisted {@link Attribute#HEALTH} attribute loaded from NBT, the
     * existing values are preserved and no reroll is performed.</p>
     *
     * <p>When the resolved {@link HealthComponent} defines a range, two random values are
     * rolled to generate the entity genetics, which are then stored as
     * {@code defaultMinimum} and {@code defaultMaximum}. The higher value is also used as
     * the initial runtime max health and current health.</p>
     *
     * <p>When the resolved {@link HealthComponent} defines a fixed value, the fixed value
     * is used as the initial runtime max health, default health, and current health.
     */
    protected void applyInitialHealth() {
        if (this.isPlayer) return;

        // 0) Respect persisted NBT (never overwrite / never reroll)
        Attribute existing = this.attributes.get(Attribute.HEALTH);
        if (existing != null) {
            this.health = existing.getValue();
            return;
        }

        // 1) Resolve component health
        HealthComponent health = getComponentHealth();
        if (health == null) return;

        RandomGenerator rnd = RandomGenerator.getDefault();

        float newDefaultMin = 0f;
        float newDefaultMax;
        float resolvedMaxHealth;

        if (health.hasRange()) {
            int value1 = health.resolveSpawnValue(rnd);
            int value2 = health.resolveSpawnValue(rnd);

            newDefaultMin = Math.min(value1, value2);
            newDefaultMax = Math.max(value1, value2);
            resolvedMaxHealth = newDefaultMax;
        } else {
            resolvedMaxHealth = Math.max(1, health.resolveSpawnValue(rnd));
            newDefaultMax = resolvedMaxHealth;
        }

        // 2) Persist attribute
        Attribute attr = Attribute.getAttribute(Attribute.HEALTH);
        if (attr == null) return;

        attr.setMinValue(0f);
        attr.setMaxValue(resolvedMaxHealth);

        attr.setDefaultMaximum(newDefaultMax);
        attr.setDefaultMinimum(newDefaultMin);

        attr.setDefaultValue(resolvedMaxHealth);
        attr.setValue(resolvedMaxHealth);

        this.attributes.put(attr.getId(), attr);
        this.health = resolvedMaxHealth;
    }

    /**
     * Sets the current runtime maximum health of the entity.
     *
     * @param maxHealth The new runtime maximum health value.
     */
    public void setHealthMax(int maxHealth) {
        setMaxHealth(maxHealth);
        return;
    }

    /**
     * @deprecated Since 2.0.0 (2026-02-19).
     * Naming was standardized to {@link #setHealthMax(int)} so health-related methods are grouped
     * consistently under the {@code getHealth...}/{@code setHealth...} naming pattern.
     * <p>
     * Planned removal: after 6 months (>= 2026-08-19). <p>
     * Obs: When removing this method the logic under this must be moved to {@link #setHealthMax(int)}
     */
    @Deprecated(since = "2.0.0", forRemoval = true)
    public void setMaxHealth(int maxHealth) {
        if (this.isPlayer) {
            this.maxHealth = maxHealth;
            return;
        }

        Attribute attr = this.getAttributes().get(Attribute.HEALTH);
        if (attr == null) {
            attr = Attribute.getAttribute(Attribute.HEALTH);
            if (attr == null) return;
        }

        float v = (float) maxHealth;
        attr.setMaxValue(v);
        this.attributes.put(attr.getId(), attr);
    }

    /**
     * Returns the current runtime maximum health of the entity.
     *
     * @return The current runtime maximum health.
     */
    public int getHealthMax() {
        return getMaxHealth();
    }

    /**
     * @deprecated Since 2.0.0 (2026-02-19).
     * Naming was standardized to {@link #getHealthMax()} so health-related methods are grouped
     * consistently under the {@code getHealth...}/{@code setHealth...} naming pattern.
     * <p>
     * Planned removal: after 6 months (>= 2026-08-19). <p>
     * Obs: When removing this method the logic under this must be moved to {@link #getHealthMax()}
     */
    @Deprecated(since = "2.0.0", forRemoval = true)
    public int getMaxHealth() {
        if (this.isPlayer) return maxHealth;

        Attribute attr = this.getAttributes().get(Attribute.HEALTH);
        if (attr != null) return (int) attr.getMaxValue();

        HealthComponent health = getComponentHealth();
        if (health != null) {
            if (health.isFixed()) {
                Integer v = health.value();
                if (v != null && v > 0) return v;
            }

            if (health.hasRange()) {
                Integer max = health.rangeMax();
                if (max != null && max > 0) return max;
            }
        }

        return DEFAULT_HEALTH;
    }

    /**
     * Returns the default/base health value of the entity.
     *
     * <p>For players, this returns the player max health field.</p>
     *
     * <p>For non-player entities, this first reads the persisted/runtime
     * {@link Attribute#HEALTH} default value. If the attribute is not yet initialized, the
     * value is derived from the resolved {@link HealthComponent} definition.</p>
     *
     * @return The default/base health value.
     */
    public int getHealthDefault() {
        if (this.isPlayer) return maxHealth;

        Attribute attr = this.getAttributes().get(Attribute.HEALTH);
        if (attr != null) return (int) attr.getDefaultValue();

        HealthComponent health = getComponentHealth();
        if (health != null) {
            if (health.isFixed()) {
                Integer v = health.value();
                if (v != null && v > 0) return v;
            }

            if (health.hasRange()) {
                Integer max = health.rangeMax();
                if (max != null && max > 0) return max;
            }
        }

        return DEFAULT_HEALTH;
    }

    /**
     * Sets the current runtime health of the entity.
     *
     * <p>If the provided health is less than {@code 1}, the entity is killed if still alive.
     * Otherwise, the value is clamped so it does not exceed the current runtime maximum
     * health.</p>
     *
     * @param health The new current health value.
     */
    public void setHealthCurrent(float health) {
        setHealth(health);
        return;
    }

    /**
     * @deprecated Since 2.0.0 (2026-02-19).
     * Naming was standardized to {@link #setHealthCurrent(float)} so health-related
     * methods follow the {@code setHealth...} naming pattern and are easier to
     * discover through API filtering.
     * <p>
     * Planned removal: after 6 months (>= 2026-08-19). <p>
     * Obs: When removing this method the logic under this must be moved to {@link #setHealthCurrent(float)}
     */
    @Deprecated(since = "2.0.0", forRemoval = true)
    public void setHealth(float health) {
        if (this.health == health) return;

        if (health < 1) {
            if (this.isAlive()) this.kill();
        } else if (health <= this.getHealthMax() || health < this.health) {
            this.health = health;
        } else {
            this.health = this.getHealthMax();
        }

        Attribute attr = this.attributes.get(Attribute.HEALTH);
        if (attr != null) attr.setValue(this.health, true);
        setDataProperty(ActorDataTypes.STRUCTURAL_INTEGRITY, (int) this.health);
    }

    /**
     * Returns the current runtime health of the entity.
     *
     * <p>This value represents the entity live health state used for damage, healing,
     * death handling, and runtime persistence.</p>
     *
     * @return The current runtime health value.
     */
    public float getHealthCurrent() {
        return getHealth();
    }

    /**
     * @deprecated Since 2.0.0 (2026-02-19).
     * Naming was standardized to {@link #getHealthCurrent()} so health-related methods are grouped
     * consistently under the {@code getHealth...}/{@code setHealth...} naming pattern.
     * <p>
     * Planned removal: after 6 months (>= 2026-08-19). <p>
     * Obs: When removing this method the logic under this must be moved to {@link #getHealthCurrent()}
     */
    @Deprecated(since = "2.0.0", forRemoval = true)
    public float getHealth() {
        return health;
    }

    /**
     * Returns the default minimum health genetics value of the entity.
     *
     * <p>If a persisted {@link Attribute#HEALTH} attribute exists, this reads the stored
     * default minimum directly from the attribute.</p>
     *
     * <p>If the attribute is not yet initialized, the value is derived from the resolved
     * {@link HealthComponent}. Fixed health definitions return {@code 0}, while ranged
     * definitions return the configured lower bound.</p>
     *
     * @return The default minimum health genetics value, or {@code 0} when not applicable.
     */
    public float getHealthDefaultMin() {
        Attribute attr = this.getAttributes().get(Attribute.HEALTH);
        if (attr != null) {
            float v = attr.getDefaultMinimum();
            if (Float.isFinite(v) && v >= 0f) return v;
        }

        HealthComponent health = getComponentHealth();
        if (health == null) return 0f;

        if (health.hasRange()) {
            Integer min = health.rangeMin();
            if (min != null && min > 0) return min.floatValue();
        }

        return 0f;
    }

    /**
     * Returns the default maximum health genetics value of the entity.
     *
     * <p>If a persisted {@link Attribute#HEALTH} attribute exists, this reads the stored
     * default maximum directly from the attribute.</p>
     *
     * <p>If the attribute is not yet initialized, the value is derived from the resolved
     * {@link HealthComponent}. Ranged definitions return the configured upper bound, while
     * fixed definitions return the fixed configured value.</p>
     *
     * @return The default maximum health genetics value.
     */
    public float getHealthDefaultMax() {
        Attribute attr = this.getAttributes().get(Attribute.HEALTH);
        if (attr != null) {
            float v = attr.getDefaultMaximum();
            if (Float.isFinite(v) && v > 0f) return v;
        }

        HealthComponent health = getComponentHealth();
        if (health == null) return DEFAULT_HEALTH;

        if (health.hasRange()) {
            Integer max = health.rangeMax();
            if (max != null && max > 0) return max.floatValue();
        }

        if (health.isFixed()) {
            Integer value = health.value();
            if (value != null && value > 0) return value.floatValue();
        }

        return DEFAULT_HEALTH;
    }

    /**
     * Heals the entity using the provided regain health event.
     *
     * @param source The regain health event describing the heal operation.
     */
    public void heal(EntityRegainHealthEvent source) {
        this.server.getPluginManager().callEvent(source);
        if (source.isCancelled()) {
            return;
        }
        this.setHealthCurrent(this.getHealthCurrent() + source.getAmount());
    }

    /**
     * Heals the entity by the specified amount using
     * {@link EntityRegainHealthEvent#CAUSE_REGEN}.
     *
     * @param amount The amount of health to restore.
     */
    public void heal(float amount) {
        this.heal(new EntityRegainHealthEvent(this, amount, EntityRegainHealthEvent.CAUSE_REGEN));
    }

    /**
     * Retrieves the {@link HorseJumpStrengthComponent} definition for this entity.
     *
     * <p>This component defines the horse jump strength configuration used when
     * initializing {@link Attribute#HORSE_JUMP_STRENGTH}. It may represent either
     * a fixed jump strength value or a spawn-time range used to generate genetic
     * variation.</p>
     *
     * <p>The component is only available for custom entities that define
     * {@code minecraft:horse_jump_strength} in their entity metadata.</p>
     *
     * @return the horse jump strength component definition for this entity, or
     * {@code null} if the entity does not define this component.
     */
    protected @Nullable HorseJumpStrengthComponent getComponentHorseJumpStrength() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.HORSE_JUMP_STRENGTH)) {
            HorseJumpStrengthComponent js = meta().getDefinitionJumpStrengthComponent(CustomEntityComponents.HORSE_JUMP_STRENGTH);
            if (js != null) return js;
        }
        return null;
    }

    /**
     * Applies the initial horse jump strength attribute state for a non-player entity.
     *
     * <p>This method is intended to run only during initial entity setup. If the entity
     * already has a persisted {@link Attribute#HORSE_JUMP_STRENGTH} attribute loaded
     * from NBT, the existing values are preserved and no reroll is performed.</p>
     *
     * <p>The jump strength configuration is read from the entity's
     * {@link HorseJumpStrengthComponent}. When the component defines a range,
     * two random values are rolled to generate the entity genetics. These values
     * are stored as {@code defaultMinimum} and {@code defaultMaximum}, representing
     * the genetic jump strength envelope for the entity.</p>
     *
     * <p>The higher of the two rolled values is used as the initial runtime jump
     * strength and is stored as both the attribute default and current value.</p>
     *
     * <p>When the component defines a fixed value, that value is used as the
     * entity's default and current horse jump strength.</p>
     *
     * <p>The resulting values are persisted in the
     * {@link Attribute#HORSE_JUMP_STRENGTH} attribute so that the generated
     * genetics remain consistent across saves.</p>
     */
    protected void applyInitialRideJumpStrength() {
        if (this.isPlayer) return;

        // 0) Respect persisted NBT (never overwrite / never reroll)
        Attribute existing = this.attributes.get(Attribute.HORSE_JUMP_STRENGTH);
        if (existing != null) return;

        // 1) Read meta range
        HorseJumpStrengthComponent jumpStrength = getComponentHorseJumpStrength();
        if (jumpStrength == null) return;

        RandomGenerator rnd = RandomGenerator.getDefault();

        float newDefaultMin = 0f;
        float newDefaultMax;
        float resolvedJumpStrength;

        // 2) Build per-entity genetics
        if (jumpStrength.hasRange()) {
            float value1 = jumpStrength.resolveSpawnValue(rnd);
            float value2 = jumpStrength.resolveSpawnValue(rnd);

            newDefaultMin = Math.min(value1, value2);
            newDefaultMax = Math.max(value1, value2);
            resolvedJumpStrength = newDefaultMax;
        } else {
            resolvedJumpStrength = jumpStrength.resolveSpawnValue(rnd);
            newDefaultMax = resolvedJumpStrength;
        }

        Attribute attr = Attribute.getAttribute(Attribute.HORSE_JUMP_STRENGTH);
        if (attr == null) return;

        // 3) Persist attribute
        attr.setMinValue(0f);
        attr.setMaxValue(resolvedJumpStrength);

        attr.setDefaultMaximum(newDefaultMax);
        attr.setDefaultMinimum(newDefaultMin);

        attr.setDefaultValue(resolvedJumpStrength);
        attr.setValue(resolvedJumpStrength);

        this.attributes.put(attr.getId(), attr);
    }

    /**
     * Returns the current runtime horse jump strength for this entity.
     *
     * <p>This value represents the effective jump strength currently stored in
     * {@link Attribute#HORSE_JUMP_STRENGTH}. If the entity does not have this
     * attribute, {@code 0.0f} is returned.</p>
     *
     * @return the current horse jump strength.
     */
    public float getRideJumpStrength() {
        Attribute attr = this.getAttributes().get(Attribute.HORSE_JUMP_STRENGTH);
        return attr != null ? attr.getValue() : 0.0f;
    }

    /**
     * Returns the current runtime horse jump strength for this entity.
     *
     * <p>This is an alias of {@link #getRideJumpStrength()}.</p>
     *
     * @return the current horse jump strength.
     */
    public float getHorseJumpStrength() {
        return getRideJumpStrength();
    }

    /**
     * Returns the default minimum horse jump strength for this entity.
     *
     * <p>This value represents the lower bound of the jump strength genetics
     * envelope generated during entity initialization. It corresponds to
     * {@link Attribute#getDefaultMinimum()} of
     * {@link Attribute#HORSE_JUMP_STRENGTH}.</p>
     *
     * <p>If the entity does not have a horse jump strength attribute or the
     * value is invalid, {@code 0.0f} is returned.</p>
     *
     * @return the default minimum horse jump strength (genetics bound).
     */
    public float getRideJumpStrengthDefaultMin() {
        Attribute attr = this.getAttributes().get(Attribute.HORSE_JUMP_STRENGTH);
        if (attr != null) {
            float v = attr.getDefaultMinimum();
            if (Float.isFinite(v) && v > 0f) return v;
        }
        return 0.0f;
    }

    /**
     * Returns the default maximum horse jump strength for this entity.
     *
     * <p>This value represents the upper bound of the jump strength genetics
     * envelope generated during entity initialization. It corresponds to
     * {@link Attribute#getDefaultMaximum()} of
     * {@link Attribute#HORSE_JUMP_STRENGTH}.</p>
     *
     * <p>If the entity does not have a horse jump strength attribute or the
     * value is invalid, {@code 0.0f} is returned.</p>
     *
     * @return the default maximum horse jump strength (genetics bound).
     */
    public float getRideJumpStrengthDefaultMax() {
        Attribute attr = this.getAttributes().get(Attribute.HORSE_JUMP_STRENGTH);
        if (attr != null) {
            float v = attr.getDefaultMaximum();
            if (Float.isFinite(v) && v > 0f) return v;
        }
        return 0.0f;
    }

    /**
     * Returns the {@link DashActionComponent} defined for this custom entity.
     * <p>
     * This corresponds to the {@code minecraft:dash} action component and
     * defines dash-related behavior such as cooldowns and movement boosts.
     * </p>
     *
     * @return the {@link DashActionComponent} if defined and not empty,
     * or {@code null} if the entity is not custom or the component
     * is not present.
     */
    public @Nullable DashActionComponent getComponentDashAction() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.DASH_ACTION)) {
            var dash = meta().getDefinitionDashActionComponent(CustomEntityComponents.DASH_ACTION);
            if (dash != null && !dash.isEmpty()) return dash;
        }

        return null;
    }

    /**
     * Returns the {@link BoostableComponent} defined for this custom entity.
     * <p>
     * This corresponds to the {@code minecraft:boostable} component and
     * controls temporary speed boosts that can be triggered while riding
     * the entity.
     * </p>
     *
     * @return the {@link BoostableComponent} if defined and not empty,
     * or {@code null} if the entity is not custom or the component
     * is not present.
     */
    public @Nullable BoostableComponent getComponentBoostable() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.BOOSTABLE)) {
            var boost = meta().getDefinitionBoostableComponent(CustomEntityComponents.BOOSTABLE);
            if (boost != null && !boost.isEmpty()) return boost;
        }

        return null;
    }

    /**
     * Checks whether this entity has the {@code minecraft:boostable} component.
     *
     * @return {@code true} if the entity defines a boostable component,
     * otherwise {@code false}.
     */
    public boolean isBoostable() {
        return getComponentBoostable() != null;
    }

    public int getBoostableTicks() {
        return this.boostableTicks;
    }

    public boolean isBoosting() {
        return this.boostableTicks > 0;
    }

    /**
     * Starts boost using duration in seconds.
     *
     * @param durationSeconds Boost duration in seconds.
     */
    public void setBoostableDuration(float durationSeconds) {
        if (!Float.isFinite(durationSeconds) || durationSeconds <= 0f) {
            this.boostableTicks = -1;
            return;
        }
        this.boostableTicks = Math.max(1, (int) (durationSeconds * 20f));
    }

    /**
     * Stops the current boost immediately.
     */
    public void clearBoostable() {
        this.boostableTicks = -1;
    }

    /**
     * Returns the {@link InventoryComponent} defined for this custom entity.
     * <p>
     * This corresponds to the {@code minecraft:inventory} component and defines
     * the inventory container attached to the entity.
     * </p>
     *
     * @return the {@link InventoryComponent} if defined and not empty,
     * or {@code null} if the entity is not custom or the component
     * is not present.
     */
    public @Nullable InventoryComponent getComponentInventory() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.INVENTORY)) {
            var inv = meta().getDefinitionInventoryComponent(CustomEntityComponents.INVENTORY);
            if (inv != null && !inv.isEmpty()) return inv;
        }

        return null;
    }

    /**
     * Checks whether this entity defines an inventory component.
     *
     * @return {@code true} if the entity has an {@link InventoryComponent},
     * otherwise {@code false}.
     */
    public boolean hasInventory() {
        return getComponentInventory() != null;
    }

    public void updateInventoryFlags() {
        if (!hasInventory()) {
            this.setDataProperty(ActorDataTypes.CONTAINER_TYPE, (byte) 0);
            this.setDataProperty(ActorDataTypes.CONTAINER_SIZE, 0);
            this.setDataProperty(ActorDataTypes.CONTAINER_STRENGTH_MODIFIER, 0);
            this.setDataFlag(ActorFlags.CONTAINER_IS_PRIVATE, false);
            return;
        }

        if ((this instanceof EntityLiving ei) && ei.isTamed()) {
            this.setDataProperty(ActorDataTypes.CONTAINER_TYPE, (byte) getComponentInventory().typeId());
            this.setDataProperty(ActorDataTypes.CONTAINER_SIZE, getComponentInventory().size());
            this.setDataProperty(ActorDataTypes.CONTAINER_STRENGTH_MODIFIER, getComponentInventory().strengthModifier());
            this.setDataFlag(ActorFlags.CONTAINER_IS_PRIVATE, getComponentInventory().isRestrictedToOwner());
            return;
        }

        if (this instanceof EntityVehicle) {
            this.setDataProperty(ActorDataTypes.CONTAINER_TYPE, (byte) getComponentInventory().typeId());
            this.setDataProperty(ActorDataTypes.CONTAINER_SIZE, getComponentInventory().size());
            this.setDataProperty(ActorDataTypes.CONTAINER_STRENGTH_MODIFIER, 0);
            this.setDataFlag(ActorFlags.CONTAINER_IS_PRIVATE, false);
        }
    }

    /**
     * Returns the {@link HomeComponent} defined for this custom entity.
     * <p>
     * This corresponds to the {@code minecraft:home} component and defines
     * the entity's home location behavior and movement restrictions.
     * </p>
     *
     * @return the {@link HomeComponent} if defined and present,
     * or {@code null} if the entity is not custom or the component
     * is not configured.
     */
    public @Nullable HomeComponent getComponentHome() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.HOME)) {
            HomeComponent hm = meta().getDefinitionHomeComponent(CustomEntityComponents.HOME);
            if (hm != null && hm.isPresent()) return hm;
        }
        return null;
    }

    /**
     * Checks whether this entity defines a home component.
     *
     * @return {@code true} if the entity has a {@link HomeComponent},
     * otherwise {@code false}.
     */
    public boolean hasHome() {
        return getComponentHome() != null;
    }

    /**
     * Returns the {@link BreedableComponent} defined for this custom entity.
     * <p>
     * This corresponds to the {@code minecraft:breedable} component and defines
     * breeding rules such as allowed breeding items, cooldowns, and offspring behavior.
     * </p>
     *
     * @return the {@link BreedableComponent} if defined and not empty,
     * or {@code null} if the entity is not custom or the component
     * is not configured.
     */
    public @Nullable BreedableComponent getComponentBreedable() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.BREEDABLE)) {
            BreedableComponent bd = meta().getDefinitionBreedableComponent(CustomEntityComponents.BREEDABLE);
            if (bd != null && !bd.isEmpty()) return bd;
        }
        return null;
    }

    /**
     * Checks whether this entity supports breeding behavior.
     *
     * @return {@code true} if the entity defines a valid {@link BreedableComponent},
     * otherwise {@code false}.
     */
    public boolean isBreedable() {
        BreedableComponent breedable = getComponentBreedable();
        return breedable != null && !breedable.isEmpty();
    }

    /**
     * Checks whether this entity is currently marked as pregnant.
     * <p>
     * This value is stored in the entity AI memory under
     * {@link CoreMemoryTypes#IS_PREGNANT}.
     * </p>
     *
     * @return {@code true} if the entity is pregnant, otherwise {@code false}.
     */
    public boolean isPregnant() {
        if (!(this instanceof EntityIntelligent ei)) return false;
        return ei.getMemoryStorage().get(CoreMemoryTypes.IS_PREGNANT);
    }

    /**
     * Sets the pregnancy state of this entity.
     * <p>
     * This updates both the AI memory and the {@link ActorFlags#IS_PREGNANT}
     * entity data flag for client synchronization.
     * </p>
     *
     * @param value {@code true} to mark the entity as pregnant, otherwise {@code false}.
     */
    public void setPregnant(boolean value) {
        if (!(this instanceof EntityIntelligent ei)) return;
        ei.getMemoryStorage().put(CoreMemoryTypes.IS_PREGNANT, value);
        ei.setDataFlag(ActorFlags.IS_PREGNANT, value);
    }

    /**
     * Checks whether this entity is currently angry.
     * <p>
     * This state is stored in the entity AI memory under
     * {@link CoreMemoryTypes#IS_ANGRY}.
     * </p>
     *
     * @return {@code true} if the entity is angry, otherwise {@code false}.
     */
    public boolean isAngry() {
        if (!(this instanceof EntityIntelligent ei)) return false;
        return ei.getMemoryStorage().get(CoreMemoryTypes.IS_ANGRY);
    }

    /**
     * Sets the angry state of this entity.
     * <p>
     * This updates both the AI memory and the {@link ActorFlags#ANGRY}
     * entity data flag for client synchronization.
     * </p>
     *
     * @param value {@code true} to mark the entity as angry, otherwise {@code false}.
     */
    public void setAngry(boolean value) {
        if (!(this instanceof EntityIntelligent ei)) return;
        ei.getMemoryStorage().put(CoreMemoryTypes.IS_ANGRY, value);
        ei.setDataFlag(ActorFlags.ANGRY, value);
    }

    /**
     * Marks this entity as angry and assigns a specific attack target.
     * <p>
     * The target is stored in the AI memory under
     * {@link CoreMemoryTypes#ATTACK_TARGET}, and the angry state is enabled.
     * </p>
     *
     * @param entity the entity that becomes the attack target.
     */
    public void setAngryOnTarget(Entity entity) {
        if (!(this instanceof EntityIntelligent ei)) return;
        ei.getMemoryStorage().put(CoreMemoryTypes.ATTACK_TARGET, entity);
        ei.getMemoryStorage().put(CoreMemoryTypes.IS_ANGRY, true);
        ei.setDataFlag(ActorFlags.ANGRY, true);
    }

    /**
     * Returns the {@link NameableComponent} defined for this custom entity.
     * <p>
     * This corresponds to the {@code minecraft:nameable} component and controls
     * whether the entity can be renamed with name tags.
     * </p>
     *
     * @return the {@link NameableComponent} if defined and not empty,
     * otherwise a default nameable configuration.
     */
    public NameableComponent getComponentNameable() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.NAMEABLE)) {
            NameableComponent nm = meta().getDefinitionNameableComponent(CustomEntityComponents.NAMEABLE);
            if (nm != null && !nm.isEmpty()) return nm;
        }
        return DEFAULT_NAMEABLE;
    }

    /**
     * Checks whether this entity can be renamed using a name tag.
     *
     * @return {@code true} if name tag renaming is allowed, otherwise {@code false}.
     */
    public boolean isNameable() {
        return getComponentNameable().resolvedAllowNameTagRenaming();
    }

    public boolean hasCustomName() {
        return !this.getNameTag().isEmpty();
    }

    public String getNameTag() {
        return this.getDataProperty(ActorDataTypes.NAME, "");
    }

    public void setNameTag(String name) {
        this.setDataProperty(ActorDataTypes.NAME, name);
    }

    public boolean isNameTagVisible() {
        return this.getDataFlag(ActorFlags.CAN_SHOW_NAME);
    }

    public void setNameTagVisible(boolean value) {
        this.setDataFlag(ActorFlags.CAN_SHOW_NAME, value);
    }

    public boolean isNameTagAlwaysVisible() {
        return this.getDataProperty(ActorDataTypes.NAMETAG_ALWAYS_SHOW, (byte) 0) == 1;
    }

    public void setNameTagAlwaysVisible(boolean value) {
        this.setDataProperty(ActorDataTypes.NAMETAG_ALWAYS_SHOW, value ? (byte) 1 : 0);
    }

    /**
     * Returns the {@link HealableComponent} defined for this custom entity.
     * <p>
     * This corresponds to the {@code minecraft:healable} component and defines
     * which items can restore health to the entity and how healing is applied.
     * </p>
     *
     * @return the {@link HealableComponent} if defined and not empty,
     * or {@code null} if the entity is not custom or the component
     * is not configured.
     */
    public HealableComponent getComponentHealable() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.HEALABLE)) {
            HealableComponent hl = meta().getDefinitionHealableComponent(CustomEntityComponents.HEALABLE);
            if (hl != null && !hl.isEmpty()) return hl;
        }
        return null;
    }

    /**
     * Checks whether this entity supports healing via items.
     *
     * @return {@code true} if the entity defines a valid {@link HealableComponent},
     * otherwise {@code false}.
     */
    public boolean isHealable() {
        HealableComponent healable = getComponentHealable();
        return healable != null && !healable.isEmpty();
    }

    /**
     * Returns the {@link AgeableComponent} defined for this custom entity.
     * <p>
     * This corresponds to the {@code minecraft:ageable} component and defines
     * growth behavior such as baby/adult state transitions and growth timing.
     * </p>
     *
     * @return the {@link AgeableComponent} if defined and not empty,
     * or {@code null} if the entity is not custom or the component
     * is not configured.
     */
    public AgeableComponent getComponentAgeable() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.AGEABLE)) {
            AgeableComponent hl = meta().getDefinitionAgeableComponent(CustomEntityComponents.AGEABLE);
            if (hl != null && !hl.isEmpty()) return hl;
        }
        return null;
    }

    /**
     * Checks whether this entity supports age and growth behavior.
     *
     * @return {@code true} if the entity defines a valid {@link AgeableComponent},
     * otherwise {@code false}.
     */
    public boolean isAgeable() {
        AgeableComponent ageable = getComponentAgeable();
        return ageable != null && !ageable.isEmpty();
    }

    /**
     * Checks whether the growth process of this entity is currently paused.
     * <p>
     * Growth can be paused only for baby entities and is stored in the entity
     * NBT using {@link #TAG_ENTITY_GROW_PAUSED}.
     * </p>
     *
     * @return {@code true} if growth is paused, otherwise {@code false}.
     */
    public final boolean isGrowthPaused() {
        if (!isAgeable() || !isBaby()) return false;
        return this.nbt.contains(TAG_ENTITY_GROW_PAUSED) && this.getNbt().getBoolean(TAG_ENTITY_GROW_PAUSED);
    }

    /**
     * Checks whether this entity is currently a baby.
     *
     * @return {@code true} if the {@link ActorFlags#BABY} data flag is set,
     * otherwise {@code false}.
     */
    public boolean isBaby() {
        return ((Entity) this).getDataFlag(ActorFlags.BABY);
    }

    /**
     * The scale applied to this entity while it is a baby.
     * <p>
     * Baby size is driven entirely by this factor, so {@link #getWidth()} and {@link #getHeight()}
     * must always report the adult dimensions. Override this for entities whose baby form is not
     * half the size of the adult.
     * </p>
     *
     * @return the baby scale factor, {@code 0.5} by default.
     */
    public float getBabyScale() {
        return 0.5f;
    }

    /**
     * Sets whether this entity is a baby.
     * <p>
     * Updates the {@link ActorFlags#BABY} data flag and applies the corresponding scale.
     * For ageable entities, this also initializes or clears growth-related NBT
     * (birthdate, remaining growth ticks, and pause state) and marks growth data as dirty.
     * </p>
     *
     * @param value {@code true} to set as baby, {@code false} to set as adult.
     */
    public void setBaby(boolean value) {
        this.setDataFlag(ActorFlags.BABY, value);
        this.setScale(value ? getBabyScale() : 1f);

        if (this.isAgeable()) {
            if (!value) {
                this.nbt.remove(TAG_ENTITY_GROW_LEFT);
                this.nbt.remove(TAG_ENTITY_GROW_PAUSED);
                ticksGrowLeft = -1;
                growDirty = true;
            } else {
                if (!this.nbt.contains(Entity.TAG_ENTITY_BIRTH_DATE)) {
                    long nowSec = System.currentTimeMillis() / 1000L;
                    this.nbt.putLong(Entity.TAG_ENTITY_BIRTH_DATE, nowSec);
                }
                ticksGrowLeft = -1;
                growDirty = true;
            }
        }
    }

    /**
     * Sets whether growth is paused for this entity.
     * <p>
     * This applies only to baby, ageable entities and is stored in NBT using
     * {@link #TAG_ENTITY_GROW_PAUSED}. Growth data is marked as dirty after updating.
     * </p>
     *
     * @param paused {@code true} to pause growth, {@code false} to resume growth.
     */
    public final void setGrowthPaused(boolean paused) {
        if (!isAgeable() || !isBaby()) return;

        if (paused) {
            this.nbt.putBoolean(TAG_ENTITY_GROW_PAUSED, true);
        } else {
            this.nbt.remove(TAG_ENTITY_GROW_PAUSED);
        }
        growDirty = true;
    }

    public int getBabyGrowTotalTicks() {
        AgeableComponent ageable = getComponentAgeable();
        if (ageable == null || ageable.isEmpty()) return -1;

        float d = ageable.resolvedDuration();
        if (d == -1.0f) return -1;

        int total = (int) (d * 20f);
        if (total < 0) total = 0;
        return total;
    }

    public final int getTicksGrowLeft() {
        if (!isAgeable() || !isBaby()) return -1;
        ensureGrowLoaded();
        return ticksGrowLeft;
    }

    public final void reduceGrowLeft(int ticks) {
        if (!isAgeable() || !isBaby() || isGrowthPaused()) return;

        int total = getBabyGrowTotalTicks();
        if (total == -1) return;

        ensureGrowLoaded();
        if (ticksGrowLeft <= 0) return;

        ticksGrowLeft = Math.max(0, ticksGrowLeft - Math.max(0, ticks));
        growDirty = true;
    }

    protected final void ensureGrowLoaded() {
        if (!isAgeable() || !isBaby()) return;
        if (ticksGrowLeft >= 0) return;

        int total = getBabyGrowTotalTicks();
        if (total == -1) {
            this.nbt.remove(TAG_ENTITY_GROW_LEFT);
            ticksGrowLeft = -1;
            growDirty = false;
            return;
        }

        int left = this.nbt.contains(TAG_ENTITY_GROW_LEFT) ? this.getNbt().getInt(TAG_ENTITY_GROW_LEFT) : total;

        if (left < 0 || left > total) left = total;
        ticksGrowLeft = left;
    }

    public final void babyFeedGrowBoost(Item item) {
        if (!isAgeable() || !isBaby() || isGrowthPaused()) return;
        if (item.isNull()) return;

        AgeableComponent ageable = getComponentAgeable();
        if (ageable == null || ageable.isEmpty()) return;

        int total = getBabyGrowTotalTicks();
        if (total == -1) return;

        ensureGrowLoaded();
        if (ticksGrowLeft <= 0) return;

        String id = item.getId();

        Float growth = null;
        for (AgeableComponent.FeedItem fi : ageable.resolvedFeedItems()) {
            if (fi == null || fi.isEmpty()) continue;
            if (id.equals(fi.item())) {
                growth = fi.resolvedGrowth();
                break;
            }
        }

        total = Math.max(1, total);

        if (growth == null) return;

        int reduce = (int) Math.floor(growth * total);
        reduce = Math.max(1, reduce);

        ticksGrowLeft = Math.max(0, ticksGrowLeft - reduce);
        growDirty = true;
        this.playBabyGrowthParticle();

        if (ticksGrowLeft == 0) {
            setBaby(false);
        }
    }

    protected final void restoreBabyStateFromNbt() {
        if (!isAgeable()) return;

        int total = getBabyGrowTotalTicks();
        if (total == -1) {
            nbt.remove(TAG_ENTITY_GROW_LEFT);
            nbt.remove(TAG_ENTITY_GROW_PAUSED);
            ticksGrowLeft = -1;
            growDirty = false;
            setDataFlag(ActorFlags.BABY, false, false);
            setScale(1f);
            return;
        }

        if (!nbt.contains(TAG_ENTITY_GROW_LEFT)) {
            setDataFlag(ActorFlags.BABY, false, false);
            setScale(1f);
            ticksGrowLeft = -1;
            return;
        }

        int left = this.getNbt().getInt(TAG_ENTITY_GROW_LEFT);

        if (left < 0) left = 0;
        if (left > total) left = total;

        boolean baby = left > 0;

        setDataFlag(ActorFlags.BABY, baby, false);
        setScale(baby ? getBabyScale() : 1f);

        ticksGrowLeft = left;

        if (!baby) {
            nbt.remove(TAG_ENTITY_GROW_PAUSED);
        }
    }

    public final void playBabyGrowthParticle() {
        for (int i = 0; i < 6; i++) {
            this.level.addParticle(
                    new HappyVillagerParticle(
                            this.add(
                                    Utils.rand(-0.3, 0.3),
                                    Utils.rand(0.3, 1.0),
                                    Utils.rand(-0.3, 0.3)
                            )
                    )
            );
        }
    }


    public boolean canSit() {
        return (this instanceof EntityCanSit);
    }

    public boolean isSitting() {
        if (!(this instanceof EntityIntelligent ei)) return false;
        return ei.getMemoryStorage().get(CoreMemoryTypes.IS_SITTING);
    }

    /**
     * Retrieves the {@link MovementComponent} definition for this entity.
     *
     * <p>This component defines the movement speed configuration used when initializing
     * the entity's {@link Attribute#MOVEMENT_SPEED}. It may represent either a fixed
     * movement speed or a spawn-time range used to generate genetic variation.</p>
     *
     * @return the movement component definition for this entity, or {@code null}
     * if the entity does not define a movement component.
     */
    protected @Nullable MovementComponent getComponentMovement() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.MOVEMENT)) {
            MovementComponent mv = meta().getDefinitionMovementComponent(CustomEntityComponents.MOVEMENT);
            if (mv != null) return mv;
        }
        return null;
    }

    /**
     * Applies the initial movement speed attribute state for a non-player entity.
     *
     * <p>This method is intended to run only during initial entity setup. If the entity
     * already has a persisted {@link Attribute#MOVEMENT_SPEED} attribute loaded from NBT,
     * the existing values are preserved and no reroll is performed.</p>
     *
     * <p>When the resolved {@link MovementComponent} defines a range, two random values are
     * rolled to generate the entity genetics. These values are stored as
     * {@code defaultMinimum} and {@code defaultMaximum}, representing the genetic movement
     * envelope for the entity. The higher value is used as the initial runtime movement
     * speed and stored as both the attribute default and current value.</p>
     *
     * <p>When the resolved {@link MovementComponent} defines a fixed value, that value is
     * used as the entity's default and current movement speed.</p>
     *
     * <p>The resolved movement speed is stored in the {@link Attribute#MOVEMENT_SPEED}
     * attribute and cached into {@link #movementSpeed} for fast runtime access by
     * physics and AI systems.</p>
     */
    protected void applyInitialMovementSpeed() {
        if (this.isPlayer) return;

        // 0) If NBT already has it, respect it
        Attribute existing = this.attributes.get(Attribute.MOVEMENT_SPEED);
        if (existing != null) {
            this.movementSpeed = existing.getDefaultValue();
            return;
        }

        MovementComponent movement = getComponentMovement();
        if (movement == null) return;

        RandomGenerator rnd = RandomGenerator.getDefault();

        float newDefaultMin = 0f;
        float newDefaultMax;
        float resolvedSpeed;

        if (movement.hasRange()) {
            float value1 = movement.resolveSpawnValue(rnd);
            float value2 = movement.resolveSpawnValue(rnd);

            newDefaultMin = Math.min(value1, value2);
            newDefaultMax = Math.max(value1, value2);
            resolvedSpeed = newDefaultMax;
        } else {
            resolvedSpeed = movement.resolveSpawnValue(rnd);
            newDefaultMax = resolvedSpeed;
        }

        Attribute attr = Attribute.getAttribute(Attribute.MOVEMENT_SPEED);
        if (attr == null) return;

        attr.setMinValue(0f);
        attr.setMaxValue(resolvedSpeed);

        attr.setDefaultMaximum(newDefaultMax);
        attr.setDefaultMinimum(newDefaultMin);

        attr.setDefaultValue(resolvedSpeed);
        attr.setValue(resolvedSpeed);

        this.attributes.put(attr.getId(), attr);
        this.movementSpeed = resolvedSpeed;
    }

    /**
     * Returns the current runtime movement speed for this entity.
     *
     * <p>This value represents the effective movement speed currently used by
     * physics and AI systems. It reflects the resolved movement speed stored
     * during entity initialization and may differ from the configured default
     * if modified dynamically at runtime.</p>
     *
     * @return the current movement speed.
     */
    public float getMovementSpeed() {
        return this.movementSpeed;
    }

    /**
     * Returns the default movement speed configured for this entity.
     *
     * <p>This method resolves the base movement speed used by the entity,
     * considering both the {@link MovementComponent} configuration and any
     * persisted {@link Attribute#MOVEMENT_SPEED} attribute values.</p>
     *
     * @return the resolved default movement speed for the entity.
     */
    public float getMovementSpeedDefault() {
        return getDefaultSpeed();
    }

    /**
     * @deprecated Since 2.0.0 (2026-02-19).
     * Naming was standardized to {@link #getMovementSpeedDefault()} so movement-related methods are grouped
     * consistently under the {@code getMovement...}/{@code setMovement...} naming pattern.
     * <p>
     * Planned removal: after 6 months (>= 2026-08-19). <p>
     * Obs: When removing this method the logic under this must be moved to {@link #getMovementSpeedDefault()}
     */
    @Deprecated(since = "2.0.0", forRemoval = true)
    public float getDefaultSpeed() {
        if (this.isPlayer) return DEFAULT_SPEED;

        MovementComponent mv = getComponentMovement();
        if (mv != null) {
            if (mv.isFixed()) {
                Float v = mv.value();
                if (v != null) return v;
            }

            if (mv.hasRange()) {
                Attribute attr = this.getAttributes().get(Attribute.MOVEMENT_SPEED);
                if (attr != null) return attr.getDefaultValue();

                Float max = mv.rangeMax();
                if (max != null) return max;
            }
        }

        Attribute attr = this.getAttributes().get(Attribute.MOVEMENT_SPEED);
        if (attr != null) return attr.getDefaultValue();

        return 0f;
    }

    /**
     * Returns the default minimum movement speed for this entity.
     *
     * <p>This value represents the lower bound of the movement genetics
     * envelope generated during entity initialization. It corresponds to
     * {@link Attribute#getDefaultMinimum()} of {@link Attribute#MOVEMENT_SPEED}.</p>
     *
     * <p>If the entity does not have a movement attribute or the value is
     * invalid, {@code 0f} is returned.</p>
     *
     * @return the default minimum movement speed (genetics bound).
     */
    public float getMovementSpeedDefaultMin() {
        Attribute attr = this.getAttributes().get(Attribute.MOVEMENT_SPEED);
        if (attr != null) {
            float v = attr.getDefaultMinimum();
            if (Float.isFinite(v) && v > 0f) return v;
        }
        return 0f;
    }

    /**
     * Returns the default maximum movement speed for this entity.
     *
     * <p>This value represents the upper bound of the movement genetics
     * envelope generated during entity initialization. It corresponds to
     * {@link Attribute#getDefaultMaximum()} of {@link Attribute#MOVEMENT_SPEED}.</p>
     *
     * <p>If the entity does not have a movement attribute or the value is
     * invalid, the entity's resolved default movement speed is returned.</p>
     *
     * @return the default maximum movement speed (genetics bound).
     */
    public float getMovementSpeedDefaultMax() {
        Attribute attr = this.getAttributes().get(Attribute.MOVEMENT_SPEED);
        if (attr != null) {
            float v = attr.getDefaultMaximum();
            if (Float.isFinite(v) && v > 0f) return v;
        }
        return getDefaultSpeed();
    }

    /**
     * Returns the default flying speed for this entity.
     *
     * <p>This value represents the baseline movement speed used when the
     * entity is flying. It is independent of the ground movement speed
     * defined by {@link MovementComponent}.</p>
     *
     * @return the default flying speed.
     */
    public float getDefaultFlyingSpeed() {
        return DEFAULT_FLYING_SPEED;
    }

    /**
     * Returns the default underwater movement speed for this entity.
     *
     * <p>This value represents the baseline movement speed used when the
     * entity moves through water.</p>
     *
     * @return the default underwater movement speed.
     */
    public float getDefaultUnderWaterSpeed() {
        return DEFAULT_UNDER_WATER_SPEED;
    }

    /**
     * Returns the default movement speed for this entity while inside lava.
     *
     * <p>This value represents the baseline movement speed used when the
     * entity moves through lava.</p>
     *
     * @return the default lava movement speed.
     */
    public float getDefaultLavaMovementSpeed() {
        return DEFAULT_LAVA_MOVEMENT_SPEED;
    }

    /**
     * Returns the runtime sprint speed multiplier used by rideable entities.
     *
     * <p>
     * This multiplier is intended for sprint/rider-input behavior, not as a
     * generic entity movement speed value.
     * </p>
     *
     * <p>
     * For custom entities, the value is read from the entity definition using
     * {@link CustomEntityComponents#PNX_SPRINT_MULTIPLIER}.
     * If no value is defined, it falls back to {@code 1.0f}.
     * </p>
     *
     * @return the sprint movement multiplier for this entity
     */
    public float getSprintMultiplier() {
        if (isCustomEntity()) {
            Float sm = meta().getSprintMultiplier(CustomEntityComponents.PNX_SPRINT_MULTIPLIER);
            if (sm != null) return sm;
        }
        return 1.0f;
    }

    /**
     * @deprecated Use {@link #getSprintMultiplier()} instead.
     *
     * <p>
     * Movement multipliers should be implemented in behavior executors.
     * This method is kept for backward compatibility only.
     * Bedrock entity definitions do not store generic movement multipliers;
     * speed scaling is controlled by runtime behaviors such as:
     * follow, tempt, boost, sprint, or rider input.
     * </p>
     *
     * <p>
     * This field is currently used as a server-side tuning knob for
     * legacy entities and will be removed once all movement behaviors
     * implement proper runtime multipliers.
     * </p>
     * <p>
     * Planned removal: after behavior parity is complete (>= 2026-09-05).
     */
    @Deprecated(since = "2.0.0", forRemoval = true)
    @SuppressWarnings("removal")
    public float getSpeedMultiplier() {
        if (isCustomEntity()) {
            Float sm = meta().getSpeedMultiplier(CustomEntityComponents.DEFAULT_MOVEMENT_MULTIPLIER);
            if (sm != null) return sm;
        }
        return 1.0f;
    }

    protected void applyInitialPowerJumpFlags() {
        if (this.isPlayer) return;
        if (!isRideable()) return;
        if (!hasJumpStrength()) return;

        this.setDataFlag(ActorFlags.CAN_POWER_JUMP, true);
        this.actorDataMap.put(ActorDataTypes.CHARGE_AMOUNT, (byte) 0);
    }

    public boolean hasGroundInputControlsMeta() {
        if (!isCustomEntity()) return false;
        return meta().has(CustomEntityComponents.INPUT_GROUND_CONTROLLED);
    }

    public boolean hasAirInputControlsMeta() {
        if (!isCustomEntity()) return false;
        return meta().has(CustomEntityComponents.INPUT_AIR_CONTROLLED);
    }

    protected boolean hasAnyInputControlMeta() {
        return hasGroundInputControlsMeta() || hasAirInputControlsMeta();
    }

    protected void applyInitialInputControlFlags() {
        if (this.isPlayer) return;
        if (!isRideable()) return;
        if (!hasAnyInputControlMeta()) return;

        if (hasAirInputControlsMeta()) {
            this.setDataFlag(ActorFlags.WASD_FREE_CAMERA_CONTROLLED, true, false);
            this.setDataFlag(ActorFlags.WASD_CONTROLLED, false, false);

            this.setDataFlag(ActorFlags.DOES_SERVER_AUTH_ONLY_DISMOUNT, true, false);
            this.setDataFlag(ActorFlags.CAN_USE_VERTICAL_MOVEMENT_ACTION, true, true);
        } else {
            this.setDataFlag(ActorFlags.WASD_CONTROLLED, true, false);
            this.setDataFlag(ActorFlags.WASD_FREE_CAMERA_CONTROLLED, false, false);

            this.setDataFlag(ActorFlags.DOES_SERVER_AUTH_ONLY_DISMOUNT, false, false);
            this.setDataFlag(ActorFlags.CAN_USE_VERTICAL_MOVEMENT_ACTION, false, true);
        }
    }

    /**
     * Relative offset used for attaching follower entities (fishing hook, lead, etc).
     */
    public Vector3f getAttachmentOffset(Entity follower) {
        return new Vector3f(0f, getHeight() * SEATED_FACTOR, 0f);
    }

    /**
     * Returns the {@link TameableComponent} defined for this custom entity.
     * <p>
     * This corresponds to the {@code minecraft:tameable} component and defines
     * taming behavior such as required items and taming conditions.
     * </p>
     *
     * @return the {@link TameableComponent} if defined and not empty,
     * or {@code null} if the entity is not custom or the component
     * is not configured.
     */
    public TameableComponent getComponentTameable() {
        if (isCustomEntity() && meta().has(CustomEntityComponents.TAMEABLE)) {
            TameableComponent tm = meta().getDefinitionTameableComponent(CustomEntityComponents.TAMEABLE);
            if (tm != null && !tm.isEmpty()) return tm;
        }
        return null;
    }

    /**
     * Checks whether this entity supports taming behavior.
     *
     * @return {@code true} if the entity defines a valid {@link TameableComponent},
     * otherwise {@code false}.
     */
    public boolean isTameable() {
        TameableComponent tameable = getComponentTameable();
        return tameable != null && !tameable.isEmpty();
    }

    /**
     * Checks whether this entity is currently tamed.
     *
     * @return {@code true} if the {@link ActorFlags#TAMED} data flag is set,
     * otherwise {@code false}.
     */
    public boolean isTamed() {
        return this.getDataFlag(ActorFlags.TAMED);
    }

    /**
     * Sets the tamed state of this entity.
     * <p>
     * This updates the {@link ActorFlags#TAMED} data flag and stores the
     * corresponding value in the entity NBT.
     * </p>
     *
     * @param value {@code true} to mark the entity as tamed, otherwise {@code false}.
     */
    public void setTamed(boolean value) {
        this.setDataFlag(ActorFlags.TAMED, value);
        this.nbt.putBoolean("Tamed", true);
    }

    /**
     * Returns the owner name of this entity.
     * <p>
     * The owner name is stored in the AI memory under
     * {@link CoreMemoryTypes#OWNER_NAME}.
     * </p>
     *
     * @return the owner's player name, or {@code null} if no owner is assigned.
     */
    public String getOwnerName() {
        if (!(this instanceof EntityIntelligent ei)) return null;
        return ei.getMemoryStorage().get(CoreMemoryTypes.OWNER_NAME);
    }

    /**
     * Sets the owner name for this entity.
     *
     * @param playerName the name of the player that owns the entity,
     *                   or {@code null} to clear the owner.
     */
    public void setOwnerName(@Nullable String playerName) {
        if (this instanceof EntityIntelligent ei) {
            ei.getMemoryStorage().put(CoreMemoryTypes.OWNER_NAME, playerName);
        }
    }

    public void onTameSuccess(Player player) {
        this.setOwnerName(player.getName());
        this.setTamed(true);

        final ActorEventPacket packet = new ActorEventPacket();
        packet.setTargetRuntimeID(this.runtimeId());
        packet.setType(ActorEvent.TAMING_SUCCEEDED);

        player.sendPacket(packet);

        this.saveNBT();
    }

    public void onTameFail(Player player) {
        final ActorEventPacket packet = new ActorEventPacket();
        packet.setTargetRuntimeID(this.runtimeId());
        packet.setType(ActorEvent.TAMING_FAILED);

        player.sendPacket(packet);
    }

    /**
     * Returns the owner player of this entity, if available.
     * <p>
     * The owner is primarily retrieved from the AI memory under
     * {@link CoreMemoryTypes#OWNER}. If the stored reference is not available
     * or the player is offline, the method attempts to resolve the owner using
     * the stored owner name.
     * </p>
     *
     * @return the owning {@link Player} if found and online,
     * otherwise {@code null}.
     */
    @Nullable
    public Player getOwner() {
        if (!(this instanceof EntityIntelligent ei)) return null;

        var owner = ei.getMemoryStorage().get(CoreMemoryTypes.OWNER);
        if (owner == null || !owner.isOnline()) {
            var ownerName = getOwnerName();
            if (ownerName == null) return null;
            owner = this.getServer().getPlayerExact(ownerName);
        }

        return owner;
    }

    public boolean hasOwner() {
        return hasOwner(true);
    }

    public boolean hasOwner(boolean checkOnline) {
        if (checkOnline) {
            return getOwner() != null;
        } else {
            return getOwnerName() != null;
        }
    }

    public final void scheduleUpdate() {
        this.level.updateEntities.put(this.runtimeId(), this);
    }

    public boolean isOnFire() {
        return this.fireTicks > 0;
    }

    public void setOnFire(int seconds) {
        int ticks = seconds * 20;
        if (ticks > this.fireTicks) {
            this.fireTicks = ticks;
        }
    }

    /**
     * Checks whether this entity is immune to fire damage.
     *
     * @return {@code true} if the entity is fire immune, otherwise {@code false}.
     */
    public boolean isFireImmune() {
        return fireProof;
    }

    /**
     * Sets whether this entity is immune to fire damage.
     * <p>
     * This updates both the internal fire-proof state and the
     * {@link ActorFlags#FIRE_IMMUNE} data flag for client synchronization.
     * </p>
     *
     * @param isFireImmune {@code true} to make the entity immune to fire,
     *                     otherwise {@code false}.
     */
    public void setFireImmune(boolean isFireImmune) {
        this.fireProof = isFireImmune;
        this.setDataFlag(ActorFlags.FIRE_IMMUNE, isFireImmune);
    }

    public float getAbsorption() {
        return absorption;
    }

    public void setAbsorption(float absorption) {
        this.absorption = absorption;
        Attribute attribute = this.attributes.computeIfAbsent(Attribute.ABSORPTION, Attribute::getAttribute);
        attribute.setValue(absorption);
        this.syncAttribute(attribute);
    }

    public void syncAttribute(Attribute attribute) {
        final UpdateAttributesPacket packet = new UpdateAttributesPacket();
        packet.setRuntimeID(this.runtimeId());
        packet.getAttributeList().add(attribute.toNetwork());

        Server.broadcastPacket(this.getViewers().values(), packet);
    }

    public void syncAttributes() {
        final UpdateAttributesPacket packet = new UpdateAttributesPacket();
        packet.setRuntimeID(this.runtimeId());
        var attributeList = packet.getAttributeList();
        for (Attribute attribute : this.attributes.values()) {
            if (attribute.isSyncable()) {
                attributeList.add(attribute.toNetwork());
            }
        }
        Server.broadcastPacket(this.getViewers().values(), packet);
    }

    public String[] getSoundVariants() {
        return new String[0];
    }

    public String getRandomSoundVariant() {
        String[] variants = this.getSoundVariants();
        if (variants.length == 0) {
            return null;
        }
        return variants[Utils.rand(0, variants.length - 1)];
    }

    protected void initSoundVariantProperty() {
        String soundVariant;
        if (this.nbt.contains(NBT_SOUND_VARIANT)) {
            soundVariant = this.getNbt().getString(NBT_SOUND_VARIANT);
        } else {
            soundVariant = this.getRandomSoundVariant();
            this.nbt.putString(NBT_SOUND_VARIANT, soundVariant);
        }
        if (soundVariant == null) return;
        this.setEnumEntityProperty("minecraft:sound_variant", soundVariant);
    }

    /**
     * @deprecated Use {@link #canBePushedByEntities()} and/or {@link #canBePushedByPiston()} instead. <p>
     * If custom entitye use simpleBuilder.pusable() to define.
     */
    @Deprecated
    public boolean canBePushed() {
        return canBePushedByPiston();
    }

    public boolean canBePushedByEntities() {
        if (isCustomEntity()) {
            return meta().getPushable(CustomEntityComponents.PUSHABLE).isPushable();
        }
        return true;
    }

    public boolean canBePushedByPiston() {
        if (isCustomEntity()) {
            return meta().getPushable(CustomEntityComponents.PUSHABLE).isPushableByPiston();
        }
        return true;
    }

    public boolean hasCollision() {
        if (isCustomEntity()) {
            return meta().getPhysics(CustomEntityComponents.PHYSICS).hasCollision();
        }
        return true;
    }

    public boolean hasGravity() {
        if (isCustomEntity()) {
            return meta().getPhysics(CustomEntityComponents.PHYSICS).hasGravity();
        }
        return true;
    }

    public boolean pushTowardsClosestSpace() {
        if (isCustomEntity()) {
            return meta().getPhysics(CustomEntityComponents.PHYSICS).pushTowardsClosestSpace();
        }
        return true;
    }

    public BlockFace getDirection() {
        double rotation = this.yaw % 360;
        if (rotation < 0) {
            rotation += 360.0;
        }
        if ((0 <= rotation && rotation < 45) || (315 <= rotation && rotation < 360)) {
            return BlockFace.SOUTH;
        } else if (45 <= rotation && rotation < 135) {
            return BlockFace.WEST;
        } else if (135 <= rotation && rotation < 225) {
            return BlockFace.NORTH;
        } else if (225 <= rotation && rotation < 315) {
            return BlockFace.EAST;
        } else {
            return null;
        }
    }

    public void extinguish() {
        this.fireTicks = 0;
        this.setDataFlag(ActorFlags.ON_FIRE, false);
    }

    public boolean canTriggerWalking() {
        return true;
    }

    public void resetFallDistance() {
        if (this.level != null) {
            this.highestPosition = this.level.getMinHeight();
        } else {
            this.highestPosition = 0;
        }
    }

    public void updateFallDistance() {
        this.fallDistance = (float) (this.highestPosition - this.y);
    }

    protected void updateFallState(boolean onGround) {
        if (onGround) {
            this.updateFallDistance();
            if (fallDistance > 0) {
                // check if we fell into at least 1 block of water
                var lb = this.getLevelBlock();
                var lb2 = this.getLevelBlockAtLayer(1);
                if (this instanceof EntityLiving &&
                        this.riding == null &&
                        !(lb instanceof BlockFlowingWater ||
                                lb instanceof BlockFence ||
                                (lb2 instanceof BlockFlowingWater && lb2.getMaxY() == 1d))) {
                    this.fall(fallDistance);
                }
                this.resetFallDistance();
            }
        }
    }

    public AxisAlignedBB getBoundingBox() {
        return this.boundingBox;
    }

    public void fall(float fallDistance) {
        if (this.hasEffect(EffectType.SLOW_FALLING)) {
            return;
        }

        Location floorLocation = this.floor();
        Block down = this.level.getBlock(floorLocation.down());

        EntityFallEvent event = new EntityFallEvent(this, down, fallDistance);
        this.server.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        fallDistance = event.getFallDistance();

        if ((!this.isPlayer || level.getGameRules().getBoolean(GameRule.FALL_DAMAGE)) && down.useDefaultFallDamage()) {
            int jumpBoost = this.hasEffect(EffectType.JUMP_BOOST) ? this.getEffect(EffectType.JUMP_BOOST).getLevel() : 0;
            boolean rideable = this.isRideable();
            boolean isRideJumping = rideable && (this instanceof EntityPhysical ef) && ef.isRideJumping();
            float jumpReduction = this.canPowerJump() ? this.getRideJumpStrength() : 0f;
            float damage = (float) Math.ceil(fallDistance - 3f - jumpBoost - jumpReduction);

            if (damage > 0) {
                if (!this.isSneaking()) {
                    if (!(this instanceof EntityItem item) ||
                            !ItemTags.getTagSet(item.getIdentifier()).contains(ItemTags.WOOL)) {
                        this.level.getVibrationManager().callVibrationEvent(new VibrationEvent(this, this.getVector3(), VibrationType.HIT_GROUND));
                    }
                }
                if (!rideable || !isRideJumping) {
                    this.attack(new EntityDamageEvent(this, DamageCause.FALL, damage));
                }
            }
        }

        down.onEntityFallOn(this, fallDistance);

        if (fallDistance > 0.75) { //todo: moving these into their own classes (method "onEntityFallOn()")
            if (Block.FARMLAND.equals(down.getId())) {
                if (onPhysicalInteraction(down, false)) {
                    return;
                }
                if (this instanceof EntityFlyable) return;
                var farmEvent = new FarmLandDecayEvent(this, down);
                this.server.getPluginManager().callEvent(farmEvent);
                if (farmEvent.isCancelled()) return;
                this.level.setBlock(down, Block.get(Block.DIRT), false, true);
                return;
            }

            Block floor = this.level.getBlock(floorLocation);

            if (floor instanceof BlockTurtleEgg) {
                if (onPhysicalInteraction(floor, ThreadLocalRandom.current().nextInt(10) >= 3)) {
                    return;
                }
                this.level.useBreakOn(this, null, null, true);
            }
        }
    }

    protected boolean onPhysicalInteraction(Block block, boolean cancelled) {
        Event ev;

        if (this instanceof Player) {
            ev = new PlayerInteractEvent((Player) this, null, block, null, Action.PHYSICAL);
        } else {
            ev = new EntityInteractEvent(this, block);
        }

        ev.setCancelled(cancelled);

        this.server.getPluginManager().callEvent(ev);
        if (this instanceof Player player) new PlayerHandle(player).setInteract();
        return ev.isCancelled();
    }

    public void handleLavaMovement() {
        //todo
    }

    public void moveFlying(float strafe, float forward, float friction) {
        // This is special for Nukkit! :)
        float speed = strafe * strafe + forward * forward;
        if (speed >= 1.0E-4F) {
            speed = MathHelper.sqrt(speed);
            if (speed < 1.0F) {
                speed = 1.0F;
            }
            speed = friction / speed;
            strafe *= speed;
            forward *= speed;
            float nest = MathHelper.sin((float) (this.yaw * 3.1415927F / 180.0F));
            float place = MathHelper.cos((float) (this.yaw * 3.1415927F / 180.0F));
            this.motionX += strafe * place - forward * nest;
            this.motionZ += forward * place + strafe * nest;
        }
    }

    public void onCollideWithPlayer(EntityHuman entityPlayer) {

    }

    public void applyEntityCollision(Entity entity) {
        if (entity.riding != this && !entity.passengers.contains(this)) {
            double dx = entity.x - this.x;
            double dy = entity.z - this.z;
            double dz = NukkitMath.getDirection(dx, dy);

            if (dz >= 0.009999999776482582D) {
                dz = MathHelper.sqrt((float) dz);
                dx /= dz;
                dy /= dz;
                double d3 = 1.0D / dz;

                if (d3 > 1.0D) {
                    d3 = 1.0D;
                }

                dx *= d3;
                dy *= d3;
                dx *= 0.05000000074505806;
                dy *= 0.05000000074505806;
                dx *= 1F + entityCollisionReduction;

                if (this.riding == null) {
                    motionX -= dx;
                    motionZ -= dy;
                }
            }
        }
    }

    public void onStruckByLightning(Entity entity) {
        if (this.attack(new EntityDamageByEntityEvent(entity, this, DamageCause.LIGHTNING, 5))) {
            if (this.fireTicks < 8 * 20) {
                this.setOnFire(8);
            }
        }
    }


    public void onPushByPiston(BlockEntityPistonArm piston) {

    }

    public boolean onInteract(Player player, Item item, Vector3 clickedPos) {
        return onInteract(player, item);
    }

    /**
     * return true if opening inventory, otherwise players inventory will be opnened. <p>
     * If inventory is restricted to owner no inventory UI is opened
     */
    public boolean openInventory(Player player) {
        if (!this.hasInventory()) return false;
        boolean isRestricted = this.getComponentInventory().restrictToOwner();

        if (this.isTamed()) {
            if (isRestricted && !player.getName().equals(getOwnerName())) return false;
            if (this instanceof InventoryHolder io) {
                player.addWindow(io.getInventory());
                return true;
            }
        }
        return false;
    }

    public boolean onInteract(Player player, Item item) {
        this.setPersistent(true);
        return false;
    }

    public boolean canBeLeashed() {
        return false;
    }

    public boolean isLeashed() {
        return this.leashHolderUuid != null
                || this.leashKnotPos != null
                || (this.leashedTo != null && !this.leashedTo.closed && this.leashedTo.isAlive());
    }

    @Nullable
    public Entity getLeashedTo() {
        return this.leashedTo;
    }

    @Nullable
    public Vector3 getLeashKnotPos() {
        return this.leashKnotPos;
    }

    public void setLeashedTo(@Nullable Entity holder) {
        final Entity previous = this.leashedTo;
        this.leashHolderMissingNanos = 0;
        this.leashHolderRetryNanos = 0;
        this.leashedTo = holder;
        this.leashHolderUuid = holder != null && !(holder instanceof EntityLeashKnot)
                ? holder.getUniqueId()
                : null;
        if (holder instanceof EntityLeashKnot knot) {
            final Block fence = knot.getAttachedBlock();
            this.leashKnotPos = new Vector3(fence.getFloorX(), fence.getFloorY(), fence.getFloorZ());
        } else {
            this.leashKnotPos = null;
        }
        this.setDataProperty(ActorDataTypes.LEASH_HOLDER, holder == null ? -1L : holder.getId());
        if (previous instanceof EntityLeashKnot oldKnot && previous != holder) {
            oldKnot.removeIfEmpty();
        }
    }

    /**
     * Transfers entities held by the player to this entity.
     *
     * @return {@code true} when at least one leash was transferred
     */
    public boolean leashEntitiesHeldBy(@Nullable Player player) {
        if (player == null || this.level == null || !this.canBeLeashed() || this.isBaby()) {
            return false;
        }

        boolean transferred = false;
        final AxisAlignedBB search = this.boundingBox.grow(
                LEASH_BREAK_DISTANCE, LEASH_BREAK_DISTANCE, LEASH_BREAK_DISTANCE);
        for (Entity entity : this.level.getNearbyEntities(search, this)) {
            if (entity.getLeashedTo() != player || entity.distance(this) > LEASH_BREAK_DISTANCE) {
                continue;
            }
            entity.setLeashedTo(this);
            entity.setPersistent(true);
            transferred = true;
        }

        if (transferred) {
            this.setPersistent(true);
            this.level.addSound(this, Sound.LEASHKNOT_PLACE);
        }
        return transferred;
    }

    public void unleash(boolean dropItem) {
        if (this.leashedTo == null && this.leashHolderUuid == null && this.leashKnotPos == null) {
            return;
        }
        final Entity previous = this.leashedTo;
        this.leashedTo = null;
        this.leashHolderUuid = null;
        this.leashKnotPos = null;
        this.leashHolderMissingNanos = 0;
        this.leashHolderRetryNanos = 0;
        if (this.leashFollowTarget != null) {
            if (this instanceof EntityIntelligent intelligent) {
                intelligent.setMoveTarget(null);
            }
            this.leashFollowTarget = null;
        }
        this.setDataProperty(ActorDataTypes.LEASH_HOLDER, -1L);
        if (this.isAlive()) {
            this.respawnToAll();
        }
        if (this.level != null) {
            this.level.addSound(this, Sound.LEASHKNOT_BREAK);
            if (dropItem) {
                this.level.dropItem(this, Item.get(Item.LEAD));
            }
        }
        if (previous instanceof EntityLeashKnot oldKnot) {
            oldKnot.removeIfEmpty();
        }
    }

    public boolean useLeadOn(Player player) {
        if (player == null || !this.canBeLeashed()) {
            return false;
        }
        if (this.isLeashed()) {
            if (this.leashedTo == player) {
                this.unleash(true);
                return false;
            }
            if (this.leashedTo instanceof EntityLeashKnot) {
                this.setLeashedTo(player);
                this.setPersistent(true);
                if (this.level != null) {
                    this.level.addSound(this, Sound.LEASHKNOT_PLACE);
                }
                // The knot's existing lead is reused by the player.
                return false;
            }
            return false;
        }
        this.setLeashedTo(player);
        this.setPersistent(true);
        if (this.level != null) {
            this.level.addSound(this, Sound.LEASHKNOT_PLACE);
        }
        return true;
    }

    protected void updateLeash(int tickDiff) {
        if (this.leashedTo == null && this.leashHolderUuid == null && this.leashKnotPos == null) {
            return;
        }
        if (this.leashedTo == null || this.leashedTo.closed) {
            this.leashedTo = null;
            if (this.leashHolderUuid != null) {
                // Use the configured tick duration so retries also respect custom tick rates.
                final long elapsedNanos = Math.max(0, tickDiff) * this.getServer().getNanosPerTick();
                this.leashHolderMissingNanos += elapsedNanos;
                if (this.leashHolderMissingNanos >= LEASH_HOLDER_TIMEOUT_NANOS) {
                    this.unleash(true);
                    return;
                }
                this.leashHolderRetryNanos -= elapsedNanos;
                if (this.leashHolderRetryNanos > 0) {
                    return;
                }
                this.leashHolderRetryNanos = LEASH_HOLDER_RETRY_NANOS;
                Entity holder = this.getServer().getPlayer(this.leashHolderUuid).orElse(null);
                if (holder == null && this.level != null) {
                    final AxisAlignedBB search = this.boundingBox.grow(
                            LEASH_BREAK_DISTANCE, LEASH_BREAK_DISTANCE, LEASH_BREAK_DISTANCE);
                    for (Entity candidate : this.level.getNearbyEntities(search, this)) {
                        if (this.leashHolderUuid.equals(candidate.getUniqueId())) {
                            holder = candidate;
                            break;
                        }
                    }
                }
                if (holder == null || !holder.isAlive() || holder.getLevel() != this.level) {
                    return;
                }
                this.leashedTo = holder;
                this.leashHolderMissingNanos = 0;
                this.leashHolderRetryNanos = 0;
                this.setDataProperty(ActorDataTypes.LEASH_HOLDER, holder.getId());
            } else if (this.leashKnotPos != null) {
                if (this.level == null) {
                    return;
                }
                final int bx = this.leashKnotPos.getFloorX();
                final int by = this.leashKnotPos.getFloorY();
                final int bz = this.leashKnotPos.getFloorZ();
                EntityLeashKnot knot = EntityLeashKnot.getKnotAt(this.level, bx, by, bz);
                if (knot == null) {
                    if (!this.level.isChunkLoaded(bx >> 4, bz >> 4)) {
                        return;
                    }
                    final Block fence = this.level.getBlock(this.leashKnotPos);
                    if (!(fence instanceof BlockFence)) {
                        this.unleash(true);
                        return;
                    }
                    knot = EntityLeashKnot.getOrCreate(fence);
                    if (knot == null) {
                        this.unleash(true);
                        return;
                    }
                }
                this.leashedTo = knot;
                this.setDataProperty(ActorDataTypes.LEASH_HOLDER, knot.getId());
            } else {
                return;
            }
        }
        if (!this.leashedTo.isAlive() || this.leashedTo.level != this.level) {
            this.unleash(true);
            return;
        }
        final double distance = this.distance(this.leashedTo);
        if (distance > LEASH_BREAK_DISTANCE) {
            this.unleash(true);
            return;
        }

        final boolean staticHolder = this.leashedTo instanceof EntityLeashKnot;
        if (staticHolder) {
            if (this.leashFollowTarget != null && this instanceof EntityIntelligent intelligent) {
                intelligent.setMoveTarget(null);
                this.leashFollowTarget = null;
            }
        } else if (this instanceof EntityIntelligent intelligent) {
            if (distance > 2.5) {
                final Location holderLoc = this.leashedTo.getLocation();
                intelligent.setLookTarget(holderLoc);
                final Vector3 floor = holderLoc.floor();
                if (this.leashFollowTarget == null || !this.leashFollowTarget.equals(floor)) {
                    intelligent.setMoveTarget(holderLoc);
                    var behaviorGroup = intelligent.getBehaviorGroup();
                    if (behaviorGroup != null) {
                        behaviorGroup.setForceUpdateRoute(true);
                    }
                    this.leashFollowTarget = floor;
                }
            } else if (this.leashFollowTarget != null) {
                intelligent.setMoveTarget(null);
                this.leashFollowTarget = null;
            }
        }

        if (distance > 6.0) {
            final double dx = (this.leashedTo.x - this.x) / distance;
            final double dy = (this.leashedTo.y - this.y) / distance;
            final double dz = (this.leashedTo.z - this.z) / distance;
            this.setMotion(new Vector3(
                    this.motionX + Math.copySign(dx * dx * 0.4, dx),
                    this.motionY + Math.max(dy, 0.0) * dy * 0.4,
                    this.motionZ + Math.copySign(dz * dz * 0.4, dz)
            ));
        }
    }

    protected boolean switchLevel(Level targetLevel) {
        if (this.closed) {
            return false;
        }

        if (this.isValid()) {
            EntityLevelChangeEvent ev = new EntityLevelChangeEvent(this, this.level, targetLevel);
            this.server.getPluginManager().callEvent(ev);
            if (ev.isCancelled()) {
                return false;
            }

            this.level.removeEntity(this);
            if (this.chunk != null) {
                this.chunk.removeEntity(this);
            }
            this.despawnFromAll();
        }

        this.setLevel(targetLevel);
        this.level.addEntity(this);
        this.chunk = null;
        this.lastUpdate = level.getTick();
        this.blocksAround = null;
        this.collisionBlocks = null;
        return true;
    }

    @Override
    @NotNull
    public Location getLocation() {
        return new Location(this.x, this.y, this.z, this.yaw, this.pitch, this.headYaw, this.level);
    }


    public boolean isTouchingWater() {
        return hasWaterAt(0) || hasWaterAt(this.getEyeHeight());
    }

    public boolean isInsideOfWater() {
        return hasWaterAt(this.getEyeHeight());
    }


    public boolean isUnderBlock() {
        int x = this.getFloorX();
        int y = this.getFloorY();
        int z = this.getFloorZ();
        for (int i = y + 1; i <= this.getLevel().getMaxHeight(); i++) {
            if (!this.getLevel().getBlock(x, i, z).isAir()) {
                return true;
            }
        }
        return false;
    }


    public boolean hasWaterAt(float height) {
        return hasWaterAt(height, false);
    }


    protected boolean hasWaterAt(float height, boolean tickCached) {
        return hasWaterAt(height, tickCached, false);
    }

    /**
     * Whether the entity is in water for the purpose of <em>physics</em>, counting a bubble column as the water it is
     * (the water sits on layer 1 of the column block). {@link #isInsideOfWater()} deliberately excludes columns
     * because it also drives breathing, and a water-breathing mob suffocates in a bubble column rather than breathing
     * in it.
     */
    public boolean isInsideOfWaterPhysics() {
        return hasWaterAt(this.getEyeHeight(), false, true);
    }

    /**
     * @param bubbleColumnCountsAsWater see {@link #isInsideOfWaterPhysics()}
     */
    protected boolean hasWaterAt(float height, boolean tickCached, boolean bubbleColumnCountsAsWater) {
        double y = this.y + height;
        Block block = tickCached ?
                this.level.getTickCachedBlock(this.temporalVector.setComponents(NukkitMath.floorDouble(this.x), NukkitMath.floorDouble(y), NukkitMath.floorDouble(this.z))) :
                this.level.getBlock(this.temporalVector.setComponents(NukkitMath.floorDouble(this.x), NukkitMath.floorDouble(y), NukkitMath.floorDouble(this.z)));

        boolean layer1 = false;
        Block block1 = tickCached ? block.getTickCachedLevelBlockAtLayer(1) : block.getLevelBlockAtLayer(1);
        if ((bubbleColumnCountsAsWater || !(block instanceof BlockBubbleColumn)) && (
                block instanceof BlockFlowingWater
                        || (layer1 = block1 instanceof BlockFlowingWater))) {
            BlockFlowingWater water = (BlockFlowingWater) (layer1 ? block1 : block);
            double f = (block.y + 1) - (water.getFluidHeightPercent() - 0.1111111);
            return y < f;
        }

        return false;
    }

    public boolean isInsideOfSolid() {
        double probeBaseY = this.y;

        if (this.riding != null && this.seatRawOffset != null) {
            probeBaseY = this.riding.y + this.seatRawOffset.y;
        }

        double y = probeBaseY + this.getEyeHeight();
        Block block = this.level.getBlock(
                this.temporalVector.setComponents(
                        NukkitMath.floorDouble(this.x),
                        NukkitMath.floorDouble(y),
                        NukkitMath.floorDouble(this.z))
        );

        AxisAlignedBB bb = block.getBoundingBox();
        return bb != null && block.isSolid() && !block.isTransparent() && bb.isVectorInside(this.x, y, this.z);
    }

    public boolean isInsideOfFire() {
        for (Block block : this.getCollisionBlocks()) {
            if (block instanceof BlockFire) {
                return true;
            }
        }

        return false;
    }

    public <T extends Block> boolean collideWithBlock(Class<T> classType) {
        for (Block block : this.getCollisionBlocks()) {
            if (classType.isInstance(block)) {
                return true;
            }
        }
        return false;
    }

    public boolean isInsideOfLava() {
        for (Block block : this.getCollisionBlocks()) {
            if (block instanceof BlockFlowingLava) {
                return true;
            }
        }

        return false;
    }

    public boolean isOnLadder() {
        Block b = this.getLevelBlock();

        return Block.LADDER.equals(b.getId());
    }

    /**
     * Player do not use
     */
    private static final float Y_SIZE_DAMPING = 0.4F;
    private static final float Y_SIZE_THRESHOLD = 0.05F;
    private static final float Y_SIZE_BOOST = 0.5F;

    private final SimpleAxisAlignedBB moveOriginalBB = new SimpleAxisAlignedBB(0, 0, 0, 0, 0, 0);
    private final SimpleAxisAlignedBB moveSteppedBB = new SimpleAxisAlignedBB(0, 0, 0, 0, 0, 0);

    public boolean move(double dx, double dy, double dz) {
        if (isImmobile() && shouldStopMotionWhenImmobile()) return true; //Do not move when immobile

        if (dx == 0 && dz == 0 && dy == 0) {
            this.onGround = !this.getPosition().setComponents(this.down()).getTickCachedLevelBlock().canPassThrough();
            return true;
        }

        this.ySize *= Y_SIZE_DAMPING;

        double movX = dx;
        double movY = dy;
        double movZ = dz;

        AxisAlignedBB originalBB = this.moveOriginalBB;
        originalBB.setBB(this.boundingBox);

        var list = this.noClip ? AxisAlignedBB.EMPTY_LIST : this.level.fastCollisionCubes(this, this.boundingBox.addCoord(dx, dy, dz), false);

        Vec3 collisionOffsets = applyCollisionOffsets(dx, dy, dz, this.boundingBox, list);
        dx = collisionOffsets.x;
        dy = collisionOffsets.y;
        dz = collisionOffsets.z;

        boolean fallingFlag = (this.onGround || (dy != movY && movY < 0));

        boolean tryStep = this.getStepHeight() > 0 && fallingFlag && this.ySize < Y_SIZE_THRESHOLD && (movX != dx || movZ != dz);

        if (tryStep) {
            double cx = dx;
            double cy = dy;
            double cz = dz;
            dx = movX;
            dy = this.getStepHeight();
            dz = movZ;

            AxisAlignedBB steppedBB = this.moveSteppedBB;
            steppedBB.setBB(this.boundingBox);
            this.boundingBox.setBB(originalBB);

            list = this.level.fastCollisionCubes(this, this.boundingBox.addCoord(dx, dy, dz), false);
            Vec3 stepOffsets = applyCollisionOffsets(dx, dy, dz, this.boundingBox, list);
            dx = stepOffsets.x;
            dy = stepOffsets.y;
            dz = stepOffsets.z;

            double movedLenOld = cx * cx + cz * cz;
            double movedLenNew = dx * dx + dz * dz;

            if (movedLenOld >= movedLenNew) {
                dx = cx;
                dy = cy;
                dz = cz;
                this.boundingBox.setBB(steppedBB);
            } else {
                this.ySize += Y_SIZE_BOOST;
            }
        }

        this.x = (this.boundingBox.getMinX() + this.boundingBox.getMaxX()) / 2;
        this.y = this.boundingBox.getMinY() - this.ySize;
        this.z = (this.boundingBox.getMinZ() + this.boundingBox.getMaxZ()) / 2;

        this.checkChunks();
        this.checkGroundState(movX, movY, movZ, dx, dy, dz);
        this.updateFallState(this.onGround);

        if (movX != dx) {
            this.motionX = 0;
        }

        if (movY != dy) {
            this.motionY = 0;
        }

        if (movZ != dz) {
            this.motionZ = 0;
        }

        // TODO: vehicle collision events (first we need to spawn them!)
        return true;
    }

    public boolean isMoving() {
        return getDataFlag(ActorFlags.MOVING);
    }

    private Vec3 applyCollisionOffsets(double dx, double dy, double dz, AxisAlignedBB box, List<AxisAlignedBB> list) {
        for (AxisAlignedBB bb : list) {
            dy = bb.calculateYOffset(box, dy);
        }
        box.offset(0, dy, 0);

        for (AxisAlignedBB bb : list) {
            dx = bb.calculateXOffset(box, dx);
        }
        box.offset(dx, 0, 0);

        for (AxisAlignedBB bb : list) {
            dz = bb.calculateZOffset(box, dz);
        }
        box.offset(0, 0, dz);

        return new Vec3(dx, dy, dz);
    }

    private static class Vec3 {
        public double x;
        public double y;
        public double z;

        public Vec3(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    protected void checkGroundState(double movX, double movY, double movZ, double dx, double dy, double dz) {
        if (this.noClip) {
            this.isCollidedVertically = false;
            this.isCollidedHorizontally = false;
            this.isCollided = false;
            this.onGround = false;
            return;
        }

        this.isCollidedVertically = movY != dy;
        this.isCollidedHorizontally = (movX != dx || movZ != dz);
        this.isCollided = (this.isCollidedHorizontally || this.isCollidedVertically);

        boolean onGroundByCollision = (movY < 0 && movY != dy);

        boolean onGroundBySupport = false;
        if (!onGroundByCollision && movY <= 0.0d && dy == movY) {
            onGroundBySupport = hasSolidSupportBelow();
        }

        this.onGround = onGroundByCollision || onGroundBySupport;
    }

    private boolean hasSolidSupportBelow() {
        if (this.noClip || this.boundingBox == null || this.level == null) return false;

        AxisAlignedBB bb = this.boundingBox;
        double feetY = bb.getMinY();

        AxisAlignedBB below = new SimpleAxisAlignedBB(
                bb.getMinX(), feetY - GROUND_PROBE_DEPTH, bb.getMinZ(),
                bb.getMaxX(), feetY + GROUND_EPS, bb.getMaxZ()
        );

        var cubes = this.level.fastCollisionCubes(this, below, false);
        if (cubes.isEmpty()) return false;

        for (AxisAlignedBB c : cubes) {
            double top = c.getMaxY();
            double d = feetY - top;
            if (d >= -GROUND_EPS && d <= GROUND_PROBE_DEPTH) return true;
        }
        return false;
    }

    public List<Block> getBlocksAround() {
        if (this.blocksAround == null) {
            int minX = NukkitMath.floorDouble(this.boundingBox.getMinX());
            int minY = NukkitMath.floorDouble(this.boundingBox.getMinY());
            int minZ = NukkitMath.floorDouble(this.boundingBox.getMinZ());
            int maxX = NukkitMath.floorDouble(this.boundingBox.getMaxX());
            int maxY = NukkitMath.floorDouble(this.boundingBox.getMaxY());
            int maxZ = NukkitMath.floorDouble(this.boundingBox.getMaxZ());

            this.blocksAround = new ArrayList<>((maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1));

            for (int z = minZ; z <= maxZ; ++z) {
                for (int x = minX; x <= maxX; ++x) {
                    for (int y = minY; y <= maxY; ++y) {
                        Block block = this.level.getBlock(this.temporalVector.setComponents(x, y, z));
                        this.blocksAround.add(block);
                    }
                }
            }
        }

        return this.blocksAround;
    }


    public List<Block> getTickCachedBlocksAround() {
        if (this.blocksAround == null) {
            int minX = NukkitMath.floorDouble(this.boundingBox.getMinX());
            int minY = NukkitMath.floorDouble(this.boundingBox.getMinY());
            int minZ = NukkitMath.floorDouble(this.boundingBox.getMinZ());
            int maxX = NukkitMath.floorDouble(this.boundingBox.getMaxX());
            int maxY = NukkitMath.floorDouble(this.boundingBox.getMaxY());
            int maxZ = NukkitMath.floorDouble(this.boundingBox.getMaxZ());

            this.blocksAround = new ArrayList<>((maxX - minX + 1) * (maxY - minY + 1) * (maxZ - minZ + 1));

            for (int z = minZ; z <= maxZ; ++z) {
                for (int x = minX; x <= maxX; ++x) {
                    for (int y = minY; y <= maxY; ++y) {
                        this.blocksAround.add(this.level.getTickCachedBlock(this.temporalVector.setComponents(x, y, z)));
                    }
                }
            }
        }

        return this.blocksAround;
    }

    public List<Block> getCollisionBlocks() {
        if (this.collisionBlocks == null) {
            this.collisionBlocks = new ArrayList<>();

            for (Block b : getBlocksAround()) {
                if (b.collidesWithBB(this.getBoundingBox(), true)) {
                    this.collisionBlocks.add(b);
                }
            }
        }

        return this.collisionBlocks;
    }


    public List<Block> getTickCachedCollisionBlocks() {
        if (this.collisionBlocks == null) {
            this.collisionBlocks = new ArrayList<>();

            for (Block b : getTickCachedBlocksAround()) {
                if (b.collidesWithBB(this.getBoundingBox(), true)) {
                    this.collisionBlocks.add(b);
                }
            }
        }

        return this.collisionBlocks;
    }

    /**
     * Finds overlapping step sensors in the block layer immediately below the entity's feet.
     * Airborne entities activate no sensors.
     *
     * @return the step sensors ordered by descending horizontal overlap with the entity's
     * bounding box, with equal overlaps in scan order
     */
    protected List<Block> getBlocksUnderEntity() {
        List<Block> blocks = new ArrayList<>();
        if (!this.isOnGround()) {
            return blocks;
        }

        AxisAlignedBB box = this.boundingBox;
        double feetY = box.getMinY();
        int blockY = NukkitMath.floorDouble(feetY - AxisAlignedBB.collisionEpsilon(feetY));
        int minX = NukkitMath.floorDouble(box.getMinX());
        int minZ = NukkitMath.floorDouble(box.getMinZ());
        int endX = NukkitMath.ceilDouble(box.getMaxX());
        int endZ = NukkitMath.ceilDouble(box.getMaxZ());
        for (int x = minX; x < endX; ++x) {
            for (int z = minZ; z < endZ; ++z) {
                Block blockBelow = this.level.getBlock(x, blockY, z);
                if (blockBelow.hasEntityStepSensor()) {
                    blocks.add(blockBelow);
                }
            }
        }

        if (blocks.size() > 1) {
            blocks.sort((first, second) -> Double.compare(horizontalOverlap(box, second), horizontalOverlap(box, first)));
        }
        return blocks;
    }

    private static double horizontalOverlap(AxisAlignedBB box, Block block) {
        int x = block.getFloorX();
        int z = block.getFloorZ();
        double overlapX = Math.min(box.getMaxX(), x + 1.0) - Math.max(box.getMinX(), x);
        double overlapZ = Math.min(box.getMaxZ(), z + 1.0) - Math.max(box.getMinZ(), z);
        return overlapX * overlapZ;
    }

    public List<Block> getTickCachedStepOnBlocks() {
        if (this.stepOnBlocks == null) {
            this.stepOnBlocks = this.getBlocksUnderEntity();
        }
        return this.stepOnBlocks;
    }

    protected void checkBlockStepOn() {
        List<Block> currentStepOnBlocks = this.getTickCachedStepOnBlocks();
        LongOpenHashSet currentPositions = new LongOpenHashSet(currentStepOnBlocks.size());

        // On Step ON
        for (Block block : currentStepOnBlocks) {
            long pos = Hash.hashBlock(block.getFloorX(), block.getFloorY(), block.getFloorZ());
            currentPositions.add(pos);

            if (!lastStepOnBlocks.contains(pos)) {
                block.onEntityStepOn(this);
            }
        }
        // On Step OFF
        var oldIter = lastStepOnBlocks.longIterator();
        while (oldIter.hasNext()) {
            long oldPos = oldIter.nextLong();
            if (!currentPositions.contains(oldPos)) {
                Block oldBlock = this.level.getBlock(Hash.hashBlockX(oldPos), Hash.hashBlockY(oldPos), Hash.hashBlockZ(oldPos));
                oldBlock.onEntityStepOff(this);
            }
        }

        lastStepOnBlocks = currentPositions;
    }

    /**
     * Returns whether this entity can be moved by currents in liquids.
     *
     * @return boolean
     */
    public boolean canBeMovedByCurrents() {
        return true;
    }

    protected void checkBlockCollision() {
        if (this.noClip) {
            return;
        }

        this.inBubbleColumn = false;

        boolean needsRecalcCurrent = true;
        if (this instanceof EntityPhysical entityPhysical) {
            needsRecalcCurrent = entityPhysical.needsRecalcMovement;
        }

        Vector3 vector = new Vector3(0, 0, 0);
        boolean portal = false;
        boolean scaffolding = false;
        boolean endPortal = false;

        // Scanned directly rather than through getTickCachedCollisionBlocks(). Block.getBoundingBox
        // defaults to the full cube and BlockAir does not override it, so the collision list holds
        // an air Block for nearly every position in the box - each one built through the registry's
        // reflective constructor only to have every callback below do nothing. Reading the state
        // first costs no allocation and skips them.
        int minX = NukkitMath.floorDouble(this.boundingBox.getMinX());
        int minY = NukkitMath.floorDouble(this.boundingBox.getMinY());
        int minZ = NukkitMath.floorDouble(this.boundingBox.getMinZ());
        int maxX = NukkitMath.floorDouble(this.boundingBox.getMaxX());
        int maxY = NukkitMath.floorDouble(this.boundingBox.getMaxY());
        int maxZ = NukkitMath.floorDouble(this.boundingBox.getMaxZ());

        for (int z = minZ; z <= maxZ; ++z) {
            for (int x = minX; x <= maxX; ++x) {
                for (int y = minY; y <= maxY; ++y) {
                    boolean layer0Air = this.level.getBlockState(x, y, z, 0, false) == BlockAir.STATE;
                    boolean layer1Air = this.level.getBlockState(x, y, z, 1, false) == BlockAir.STATE;
                    if (layer0Air && layer1Air) continue;

                    if (!layer0Air) {
                        Block block = this.level.getTickCachedBlock(x, y, z, 0, false);
                        if (block != null && block.collidesWithBB(this.boundingBox, true)) {
                            switch (block.getId()) {
                                case Block.PORTAL -> portal = true;
                                case BlockID.SCAFFOLDING -> scaffolding = true;
                                case BlockID.END_PORTAL -> endPortal = true;
                            }

                            block.onEntityCollide(this);
                            if (needsRecalcCurrent)
                                block.addVelocityToEntity(this, vector);
                        }
                    }

                    if (!layer1Air) {
                        Block layer1 = this.level.getTickCachedBlock(x, y, z, 1, false);
                        if (layer1 != null && layer1.collidesWithBB(this.boundingBox, true)) {
                            layer1.onEntityCollide(this);
                        }
                    }
                }
            }
        }

        setDataFlag(ActorFlags.IN_SCAFFOLDING, scaffolding);

        if (Math.abs(this.y % 1) > 0.125) {
            int Y = (int) y;

            outerScaffolding:
            for (int i = minX; i <= maxX; i++) {
                for (int j = minZ; j <= maxZ; j++) {
                    if (BlockID.SCAFFOLDING.equals(level.getBlock(i, Y, j, false).getId())) {
                        setDataFlag(ActorFlags.OVER_SCAFFOLDING, true);
                        break outerScaffolding;
                    }
                }
            }
        }

        if (endPortal && !isDimensionBound()) { // Handle End portal teleport
            if (!inEndPortal) {
                inEndPortal = true;
                if (this.getRiding() == null && this.getPassengers().isEmpty() && !(this instanceof EntityEnderDragon)) {
                    EntityPortalEnterEvent ev = new EntityPortalEnterEvent(this, PortalType.END);
                    getServer().getPluginManager().callEvent(ev);

                    if (!ev.isCancelled() && (level.getDimension() == Level.DIMENSION_OVERWORLD || level.getDimension() == Level.DIMENSION_THE_END)) {
                        final Position newPos = PortalHelper.convertPosBetweenEndAndOverworld(this, ev.getDestinationLevel());
                        if (newPos != null) {
                            if (newPos.getLevel().getDimension() == Level.DIMENSION_THE_END) {
                                if (teleport(newPos.add(0.5, 1, 0.5), PlayerTeleportEvent.TeleportCause.END_PORTAL)) {
                                    newPos.getLevel().getScheduler().scheduleDelayedTask(new Task() {
                                        @Override
                                        public void onRun(int currentTick) {
                                            // Ensure chunks are loaded and generated before spawning player
                                            teleport(newPos.add(0.5, 1, 0.5), PlayerTeleportEvent.TeleportCause.END_PORTAL);
                                            BlockEndPortal.spawnObsidianPlatform(newPos);
                                        }
                                    }, 5);
                                }
                            } else {
                                if (teleport(newPos, PlayerTeleportEvent.TeleportCause.END_PORTAL)) {
                                    newPos.getLevel().getScheduler().scheduleDelayedTask(new Task() {
                                        @Override
                                        public void onRun(int currentTick) {
                                            // Ensure chunks are loaded and generated before spawning player
                                            teleport(newPos, PlayerTeleportEvent.TeleportCause.END_PORTAL);
                                        }
                                    }, 5);
                                }
                            }
                        } else {
                            getServer().getLogger().warning("Failed to convert position between End and Overworld for portal teleport.");
                        }
                    }
                }
            }
        } else {
            inEndPortal = false;
        }

        if (portal) {
            if (this.inPortalTicks <= 80) {
                // 81 means the server won't try to teleport
                this.inPortalTicks++;
            }
        } else {
            this.inPortalTicks = 0;
        }

        if (needsRecalcCurrent)
            if (vector.lengthSquared() > 0) {
                vector = vector.normalize();
                double d = 0.018d;
                var dx = vector.x * d;
                var dy = vector.y * d;
                var dz = vector.z * d;
                this.motionX += dx;
                this.motionY += dy;
                this.motionZ += dz;
                if (this instanceof EntityPhysical entityPhysical) {
                    entityPhysical.ensurePhysicalMotionState();

                    entityPhysical.previousCurrentMotion.x = dx;
                    entityPhysical.previousCurrentMotion.y = dy;
                    entityPhysical.previousCurrentMotion.z = dz;
                }
            } else {
                if (this instanceof EntityPhysical entityPhysical) {
                    entityPhysical.ensurePhysicalMotionState();

                    entityPhysical.previousCurrentMotion.x = 0;
                    entityPhysical.previousCurrentMotion.y = 0;
                    entityPhysical.previousCurrentMotion.z = 0;
                }
            }
        else ((EntityPhysical) this).addPreviousLiquidMovement();
    }

    public boolean setPositionAndRotation(Vector3 pos, double yaw, double pitch) {
        this.setRotation(yaw, pitch);
        return this.setPosition(pos);
    }

    /**
     * Sets position and rotation.
     *
     * @param pos     the pos
     * @param yaw     the yaw
     * @param pitch   the pitch
     * @param headYaw the head yaw
     * @return false if switching the map fails
     */
    public boolean setPositionAndRotation(Vector3 pos, double yaw, double pitch, double headYaw) {
        this.setRotation(yaw, pitch, headYaw);
        return this.setPosition(pos);
    }

    public void setRotation(double yaw, double pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.scheduleUpdate();
    }


    public void setRotation(double yaw, double pitch, double headYaw) {
        this.yaw = yaw;
        this.pitch = pitch;
        this.headYaw = headYaw;
        this.scheduleUpdate();
    }

    /**
     * Whether the entity can activate pressure plates.
     * Used for {@link org.powernukkitx.entity.passive.EntityBat}s only.
     *
     * @return triggers pressure plate
     */
    public boolean doesTriggerPressurePlate() {
        return true;
    }

    public boolean canPassThrough() {
        return true;
    }

    /**
     * Returns whether this entity is bound to its current dimension.
     *
     * @return whether the entity is dimension-bound
     */
    public boolean isDimensionBound() {
        return false;
    }

    protected void checkChunks() {
        if (this.justCreated) {
            return;
        }

        int chunkX = (int) Math.floor((float) this.x) >> 4;
        int chunkZ = (int) Math.floor((float) this.z) >> 4;
        if (this.chunk == null || this.chunk.getX() != chunkX || this.chunk.getZ() != chunkZ) {
            if (this.chunk != null && this.level.updateEntities.get(this.runtimeId()) != this && this.chunk.getProvider().deferEntityChunkMove(this, chunkX, chunkZ)) {
                this.close(false);
                return;
            }

            if (this.chunk != null) {
                this.chunk.removeEntity(this);
            }
            this.chunk = this.level.getChunk(chunkX, chunkZ, true);

            if (!this.justCreated) {
                Map<Integer, Player> newChunk = this.level.getChunkPlayers(chunkX, chunkZ);
                for (Player player : this.hasSpawned.values()) {
                    if (!newChunk.containsKey(player.getLoaderId())) {
                        this.despawnFrom(player);
                    } else {
                        newChunk.remove(player.getLoaderId());
                    }
                }

                for (Player player : newChunk.values()) {
                    this.spawnTo(player);
                }
            }

            if (this.chunk == null) {
                return;
            }

            this.chunk.addEntity(this);
            return;
        }

        updateChunkSection();
    }

    /**
     * Keeps this entity in the right 16-block Y bucket of its chunk. Called from the two
     * {@code checkChunks} implementations - {@link Entity} and {@link org.powernukkitx.Player} -
     * which between them are reached by every path that moves an entity, since each of the three
     * places that assign {@code y} calls {@code checkChunks} immediately afterwards.
     */
    protected final void updateChunkSection() {
        if (this.chunk instanceof org.powernukkitx.level.format.Chunk concreteChunk) {
            concreteChunk.updateEntitySection(this);
        }
    }

    public boolean setPosition(Vector3 pos) {
        if (this.closed) {
            return false;
        }

        if (pos instanceof Position && ((Position) pos).level != null && ((Position) pos).level != this.level) {
            if (!this.switchLevel(((Position) pos).getLevel())) {
                return false;
            }
        }

        this.x = pos.x;
        this.y = pos.y;
        this.z = pos.z;

        this.recalculateBoundingBox(false); // Don't need to send BB height/width to client on position change

        this.checkChunks();

        return true;
    }

    public Vector3 getMotion() {
        return new Vector3(this.motionX, this.motionY, this.motionZ);
    }

    /**
     * Set a motion vector (will make the entity move the distance of this vector, not move precisely)
     *
     * @param motion a motion vector
     * @return boolean
     */
    public boolean setMotion(Vector3 motion) {
        if (!this.justCreated && !EntityMotionEvent.getHandlers().isEmpty()) {
            EntityMotionEvent ev = new EntityMotionEvent(this, motion);
            this.server.getPluginManager().callEvent(ev);
            if (ev.isCancelled()) {
                return false;
            }
        }

        this.motionX = motion.x;
        this.motionY = motion.y;
        this.motionZ = motion.z;

        if (!this.justCreated && !this.isImmobile()) {
            this.updateMovement();
        }

        return true;
    }

    public boolean isOnGround() {
        return onGround;
    }

    public void kill() {
        this.health = 0;
        this.scheduleUpdate();

        this.unleash(true);

        for (Entity passenger : new ArrayList<>(this.passengers)) {
            dismountEntity(passenger, true, false);
        }
    }

    public boolean teleport(Vector3 pos) {
        return this.teleport(pos, PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    public boolean teleport(Vector3 pos, PlayerTeleportEvent.TeleportCause cause) {
        return this.teleport(Location.fromObject(pos, this.level, this.yaw, this.pitch, this.headYaw), cause);
    }

    public boolean teleport(Position pos) {
        return this.teleport(pos, PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    public boolean teleport(Position pos, PlayerTeleportEvent.TeleportCause cause) {
        return this.teleport(Location.fromObject(pos, pos.level, this.yaw, this.pitch, this.headYaw), cause);
    }

    public boolean teleport(Location location) {
        return this.teleport(location, PlayerTeleportEvent.TeleportCause.PLUGIN);
    }

    /**
     * Teleport the entity to another location
     *
     * @param location the another location
     * @param cause    the teleported cause
     * @return the boolean
     */
    public boolean teleport(Location location, PlayerTeleportEvent.TeleportCause cause) {
        Location from = this.getLocation();
        Location to = location;
        if (cause != null) {
            EntityTeleportEvent ev = new EntityTeleportEvent(this, from, to, cause);
            this.server.getPluginManager().callEvent(ev);
            if (ev.isCancelled()) {
                return false;
            }
            to = ev.getTo();
        }

        double yaw = to.yaw;
        double pitch = to.pitch;
        double headYaw = to.headYaw;

        final Entity currentRide = getRiding();
        if (currentRide != null && !currentRide.dismountEntity(this, true, false)) {
            return false;
        }

        this.positionChanged = true;
        this.ySize = 0;

        this.setMotion(this.temporalVector.setComponents(0, 0, 0));

        if (this.setPositionAndRotation(to, yaw, pitch, headYaw)) {
            this.resetFallDistance();
            this.onGround = !this.noClip;

            if (!enableHeadYaw()) {
                this.headYaw = this.yaw;
            }
            this.broadcastMovement(true);

            this.lastX = this.x;
            this.lastY = this.y;
            this.lastZ = this.z;
            this.lastYaw = this.yaw;
            this.lastPitch = this.pitch;
            this.lastHeadYaw = this.headYaw;

            this.updateMovement();
            this.positionChanged = true;
            return true;
        }

        return false;
    }

    public void respawnToAll() {
        Player[] players = this.hasSpawned.values().toArray(Player.EMPTY_ARRAY);
        this.hasSpawned.clear();

        for (Player player : players) {
            this.spawnTo(player);
        }
    }

    public void spawnToAll() {
        if (this.chunk == null || this.closed) {
            return;
        }

        for (Player player : this.level.getChunkPlayers(this.chunk.getX(), this.chunk.getZ()).values()) {
            if (player.isOnline()) {
                this.spawnTo(player);
            }
        }
    }

    public void despawnFromAll() {
        for (Player player : this.hasSpawned.values()) {
            this.despawnFrom(player);
        }
    }

    /**
     * Permanently removes this entity and queues deletion of its persisted actor data when applicable.
     */
    public void remove() {
        if (this.closed) return;

        if (!(this instanceof Player) && this.level != null && this.level.getProvider() instanceof LevelDBProvider provider) {
            provider.getStorage().queueActorDeletion(this.uniqueIdLong());
        }

        this.close();
    }

    public void close() {
        close(true);
    }

    /**
     * @param despawn whether to call {@link EntityDespawnEvent}, which can keep the entity in the level
     */
    protected void close(boolean despawn) {
        if (!this.closed) {
            this.closed = true;

            if (despawn) {
                try {
                    EntityDespawnEvent event = new EntityDespawnEvent(this);

                    this.server.getPluginManager().callEvent(event);

                    if (event.isCancelled()) {
                        this.closed = false;
                        return;
                    }
                } catch (Throwable e) {
                    this.closed = false;
                    throw e;
                }
            }

            try {
                this.despawnFromAll();
            } finally {
                try {
                    if (this.chunk != null) {
                        this.chunk.removeEntity(this);
                    }
                } finally {
                    if (this.level != null) {
                        this.level.removeEntity(this);
                    }
                }
            }
        }
    }

    public void setDataProperties(Map<ActorDataType<?>, Object> maps) {
        setDataProperties(maps, true);
    }

    public void setDataProperties(Map<ActorDataType<?>, Object> maps, boolean send) {
        ActorDataMap sendMap = new ActorDataMap();
        for (var e : maps.entrySet()) {
            ActorDataType<?> key = e.getKey();
            Object value = e.getValue();
            if (this.getActorDataMap().containsKey(key) && this.getActorDataMap().get(key).equals(value)) {
                continue;
            }
            this.getActorDataMap().put(key, value);
            sendMap.put(key, value);
        }
        if (send) {
            this.sendData(this.hasSpawned.values().toArray(Player.EMPTY_ARRAY), sendMap);
        }
    }

    public boolean setDataProperty(ActorDataType<?> key, Object value) {
        return setDataProperty(key, value, true);
    }

    public boolean setDataProperty(ActorDataType<?> key, Object value, boolean send) {
        if (this.getActorDataMap().containsKey(key) && this.getActorDataMap().get(key).equals(value)) {
            return false;
        }

        this.getActorDataMap().put(key, value);
        if (send) {
            ActorDataMap map = new ActorDataMap();
            map.put(key, value);
            this.sendData(this.hasSpawned.values().toArray(Player.EMPTY_ARRAY), map);
        }
        return true;
    }

    public ActorDataMap getActorDataMap() {
        return this.actorDataMap;
    }

    /**
     * A copy of this entity's data for a packet. Packets are encoded on the network thread after
     * they are sent, while the entity keeps changing its data on its level thread, so a packet that
     * holds the live {@link #getActorDataMap() map} can see it change halfway through encoding and
     * fail to encode.
     *
     * @return a copy, flags included, that no longer changes with the entity
     */
    public ActorDataMap snapshotActorDataMap() {
        final ActorDataMap copy = new ActorDataMap();
        copy.putAll(this.actorDataMap);
        final EnumSet<ActorFlags> flags = this.actorDataMap.getFlags();
        if (flags != null) {
            copy.putFlags(EnumSet.copyOf(flags));
        }
        return copy;
    }

    @Nullable
    public <T> T getDataProperty(ActorDataType<T> key) {
        return !this.getActorDataMap().containsKey(key) ? null : this.getActorDataMap().get(key);
    }

    @NotNull
    public <T> T getDataProperty(ActorDataType<T> key, T d) {
        return (T) this.getActorDataMap().getOrDefault(key, d);
    }

    public void setDataFlag(ActorFlags entityFlag) {
        this.setDataFlag(entityFlag, true);
    }

    public void setDataFlag(ActorFlags entityFlag, boolean value) {
        setDataFlag(entityFlag, value, true);
    }

    public void setDataFlag(ActorFlags entityFlag, boolean value, boolean send) {
        if (this.getActorDataMap().getOrCreateFlags().contains(entityFlag) ^ value) {
            this.getActorDataMap().setFlag(entityFlag, value);
            if (send) {
                sendData(this.hasSpawned.values().toArray(Player.EMPTY_ARRAY), this.snapshotFlags());
            }
        }
    }

    /**
     * Replaces this entity's entire actor flag set with the given flags.
     * <p>
     * Any flag not present in {@code entityFlags} is cleared, including flags applied
     * elsewhere. If you only want to enable the given flags while keeping the existing ones,
     * use {@link #addDataFlags(EnumSet)} instead.
     *
     * @param entityFlags the complete set of flags the entity should have
     */
    public void setDataFlags(EnumSet<ActorFlags> entityFlags) {
        this.getActorDataMap().putFlags(entityFlags);
        sendData(this.hasSpawned.values().toArray(Player.EMPTY_ARRAY), this.snapshotFlags());
    }

    /**
     * Enables the given actor flags without disturbing the flags already set on this entity.
     *
     * @param entityFlags the flags to enable
     */
    public void addDataFlags(EnumSet<ActorFlags> entityFlags) {
        this.getActorDataMap().getOrCreateFlags().addAll(entityFlags);
        sendData(this.hasSpawned.values().toArray(Player.EMPTY_ARRAY), this.snapshotFlags());
    }

    /**
     * A copy of only this entity's flags, for telling viewers that its flags changed. The client
     * applies a data packet as an update, so the rest of the data it already has stays as it is.
     */
    private ActorDataMap snapshotFlags() {
        final ActorDataMap flags = new ActorDataMap();
        flags.putFlags(EnumSet.copyOf(this.getActorDataMap().getOrCreateFlags()));
        return flags;
    }

    public boolean getDataFlag(ActorFlags id) {
        return this.getActorDataMap().getOrCreateFlags().contains(id);
    }

    @Override
    public void setMetadata(String metadataKey, MetadataValue newMetadataValue) {
        this.server.getEntityMetadata().setMetadata(this, metadataKey, newMetadataValue);
    }

    @Override
    public List<MetadataValue> getMetadata(String metadataKey) {
        return this.server.getEntityMetadata().getMetadata(this, metadataKey);
    }

    @Override
    public MetadataValue getMetadata(String metadataKey, Plugin plugin) {
        return this.server.getEntityMetadata().getMetadata(this, metadataKey, plugin);
    }

    @Override
    public boolean hasMetadata(String metadataKey) {
        return this.server.getEntityMetadata().hasMetadata(this, metadataKey);
    }

    @Override
    public boolean hasMetadata(String metadataKey, Plugin plugin) {
        return this.server.getEntityMetadata().hasMetadata(this, metadataKey, plugin);
    }

    @Override
    public void removeMetadata(String metadataKey, Plugin owningPlugin) {
        this.server.getEntityMetadata().removeMetadata(this, metadataKey, owningPlugin);
    }

    public Server getServer() {
        return server;
    }

    public boolean isUndead() {
        return false;
    }

    public boolean isInEndPortal() {
        return inEndPortal;
    }

    public boolean isPreventingSleep(Player player) {
        return false;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null) {
            return false;
        }
        if (getClass() != obj.getClass()) {
            return false;
        }
        Entity other = (Entity) obj;
        return this.runtimeId() == other.runtimeId();
    }

    @Override
    public int hashCode() {
        int hash = 7;
        hash = (int) (29 * hash + this.runtimeId());
        return hash;
    }

    public boolean isSpinAttacking() {
        return this.getDataFlag(ActorFlags.DAMAGE_NEARBY_MOBS);
    }

    public void setSpinAttacking(boolean value) {
        this.setDataFlag(ActorFlags.DAMAGE_NEARBY_MOBS, value);
    }

    public void setSpinAttacking() {
        this.setSpinAttacking(true);
    }

    public boolean isNoClip() {
        return noClip;
    }

    public void setNoClip(boolean noClip) {
        this.noClip = noClip;
        this.setDataFlag(ActorFlags.HAS_COLLISION, noClip);
    }

    public boolean isBoss() {
        return this instanceof EntityBoss;
    }

    /**
     * Add a tag to the entity
     */
    public void addTag(String tag) {
        this.nbt.putList("Tags", this.nbt.getList("Tags", StringTag.class).add(new StringTag(tag)));
    }

    /**
     * Remove tag from entity if exist
     */
    public void removeTag(String tag) {
        ListTag<StringTag> tags = this.nbt.getList("Tags", StringTag.class);
        tags.remove(new StringTag(tag));
        this.nbt.putList("Tags", tags);
    }

    /**
     * @deprecated Use {@link #hasTag(String)} instead.
     */
    @Deprecated
    public boolean containTag(String tag) {
        return hasTag(tag);
    }

    /**
     * @return true if entity has a string tag
     */
    public boolean hasTag(String tag) {
        for (StringTag t : this.getNbt().getList("Tags", StringTag.class).getAll()) {
            if (t.data.equals(tag)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return List of tags for the entity
     */
    public List<StringTag> getAllTags() {
        return this.getNbt().getList("Tags", StringTag.class).getAll();
    }

    public float getFreezingEffectStrength() {
        return this.getDataProperty(ActorDataTypes.FREEZING_EFFECT_STRENGTH);
    }

    public void setFreezingEffectStrength(float strength) {
        if (strength < 0 || strength > 1)
            throw new IllegalArgumentException("Freezing Effect Strength must be between 0 and 1");
        this.setDataProperty(ActorDataTypes.FREEZING_EFFECT_STRENGTH, strength);
    }

    /**
     * Whether the freezing effect can touch this entity at all. Powder snow doesn't ask.
     */
    public boolean isImmuneToFreezingEffect() {
        return this.isUndead();
    }

    protected boolean isFrozenByEffect() {
        return this.hasEffect(EffectType.FREEZING) && !this.isOnFire() && !this.isImmuneToFreezingEffect();
    }

    public int getFreezingTicks() {
        return this.freezingTicks;
    }

    public void setFreezingTicks(int ticks) {
        this.freezingTicks = Math.max(0, Math.min(ticks, 140));
        setFreezingEffectStrength(ticks / 140f);
    }

    public void addFreezingTicks(int increments) {
        if (freezingTicks + increments < 0) this.freezingTicks = 0;
        else if (freezingTicks + increments > 140) this.freezingTicks = 140;
        else this.freezingTicks += increments;
        setFreezingEffectStrength(this.freezingTicks / 140f);
    }

    public void setAmbientSoundInterval(float interval) {
        this.setDataProperty(ActorDataTypes.AMBIENT_SOUND_INTERVAL, interval);
    }

    public void setAmbientSoundIntervalRange(float range) {
        this.setDataProperty(ActorDataTypes.AMBIENT_SOUND_INTERVAL, range);
    }

    public void setAmbientSoundEvent(Sound sound) {
        this.setAmbientSoundEventName(sound.getSound());
    }

    public void setAmbientSoundEventName(String eventName) {
        this.setDataProperty(ActorDataTypes.AMBIENT_SOUND_EVENT_NAME, eventName);
    }

    public void playAnimation(EntityAnimation animation) {
        var viewers = new HashSet<>(this.getViewers().values());
        if (this.isPlayer) viewers.add((Player) this);
        playAnimation(animation, viewers);
    }

    /**
     * Play the animation of this entity to a specified group of players
     *
     * @param animation Animation objects
     * @param players   Visible Player
     */
    public void playAnimation(EntityAnimation animation, Collection<Player> players) {
        var pk = animation.toNetwork();
        pk.getRuntimeIds().add(this.runtimeId());
        Server.broadcastPacket(players, pk);
    }

    public void playActionAnimation(AnimatePacket.Action action, ActorSwingSource swingSource) {
        var viewers = new HashSet<>(this.getViewers().values());
        if (this.isPlayer) viewers.add((Player) this);
        playActionAnimation(action, swingSource, viewers);
    }

    /**
     * Play the action animation of this entity to a specified group of players
     *
     * @param action      the action
     * @param swingSource the swing source
     * @param players     Visible Player
     */
    public void playActionAnimation(AnimatePacket.Action action, ActorSwingSource swingSource, Collection<Player> players) {
        var pk = new AnimatePacket();
        pk.setAction(action);
        pk.setTargetRuntimeID(this.runtimeId());
        pk.setSwingSource(swingSource);
        Server.broadcastPacket(players, pk);
    }

    public double getLookingAngleAt(Vector3 location) {
        double anglePosition = Math.abs(Math.toDegrees(Math.atan2(location.x - this.x, location.z - this.z)));
        double angleVector = Math.abs(Math.toDegrees(Math.atan2(this.getDirectionVector().x, this.getDirectionVector().z)));
        return Math.abs(anglePosition - angleVector);
    }

    public double getLookingAngleAtPitch(Vector3 location) {
        double anglePosition = Math.abs(Math.toDegrees(Math.atan2(location.y - (this.y + getEyeHeight()), 0)));
        double angleVector = Math.abs(getPitch());
        return Math.abs(Math.abs(anglePosition - angleVector) - 90);
    }

    public boolean isLookingAt(Vector3 location, double tolerance, boolean checkRaycast) {
        return getLookingAngleAt(location) <= tolerance && getLookingAngleAtPitch(location) <= tolerance && (!checkRaycast || getLevel().raycastBlocks(location, this.add(0, getEyeHeight(), 0)).isEmpty());
    }

    private boolean validateAndSetIntProperty(String identifier, int value) {
        if (!intProperties.containsKey(identifier)) return false;

        IntEntityProperty intProperty = getTypedEntityProperty(identifier, IntEntityProperty.class);
        if (intProperty == null) return false;

        if (value < intProperty.getMinValue() || value > intProperty.getMaxValue()) {
            return false;
        }

        intProperties.put(identifier, value);
        this.clientSyncPropertiesCache = null;
        return true;
    }

    private boolean validateAndSetBooleanProperty(String identifier, boolean value) {
        if (!intProperties.containsKey(identifier)) return false;

        BooleanEntityProperty booleanProperty = getTypedEntityProperty(identifier, BooleanEntityProperty.class);
        if (booleanProperty == null) return false;

        intProperties.put(identifier, value ? 1 : 0);
        this.clientSyncPropertiesCache = null;
        return true;
    }

    private boolean validateAndSetFloatProperty(String identifier, float value) {
        if (!floatProperties.containsKey(identifier)) return false;

        FloatEntityProperty floatProperty = getTypedEntityProperty(identifier, FloatEntityProperty.class);
        if (floatProperty == null) return false;

        if (value < floatProperty.getMinValue() || value > floatProperty.getMaxValue()) {
            return false;
        }

        floatProperties.put(identifier, value);
        this.clientSyncPropertiesCache = null;
        return true;
    }

    public final boolean setIntEntityProperty(String identifier, int value) {
        boolean change = validateAndSetIntProperty(identifier, value);

        if (change) {
            IntEntityProperty prop = getTypedEntityProperty(identifier, IntEntityProperty.class);
            if (prop != null && prop.isClientSync()) {
                this.sendData(this.getViewers().values().toArray(Player.EMPTY_ARRAY));
            }
        }
        return change;
    }

    public final boolean setBooleanEntityProperty(String identifier, boolean value) {
        boolean change = validateAndSetBooleanProperty(identifier, value);

        if (change) {
            BooleanEntityProperty property = getTypedEntityProperty(identifier, BooleanEntityProperty.class);
            if (property != null && property.isClientSync()) {
                this.sendData(this.getViewers().values().toArray(Player.EMPTY_ARRAY));
            }
        }
        return change;
    }

    public final boolean setFloatEntityProperty(String identifier, float value) {
        boolean change = validateAndSetFloatProperty(identifier, value);

        if (change) {
            FloatEntityProperty property = getTypedEntityProperty(identifier, FloatEntityProperty.class);
            if (property != null && property.isClientSync()) {
                this.sendData(this.getViewers().values().toArray(Player.EMPTY_ARRAY));
            }
        }

        return change;
    }

    public final boolean setEnumEntityProperty(String identifier, String value) {
        if (!intProperties.containsKey(identifier)) return false;

        EnumEntityProperty property = getTypedEntityProperty(identifier, EnumEntityProperty.class);
        if (property != null) {
            int index = property.findIndex(value);
            if (index >= 0) {
                intProperties.put(identifier, index);
                this.clientSyncPropertiesCache = null;
                if (property.isClientSync()) {
                    this.sendData(this.getViewers().values().toArray(Player.EMPTY_ARRAY));
                }
                return true;
            }
            return false;
        }
        return false;
    }

    public PropertySyncData getClientSyncProperties() {
        PropertySyncData cached = this.clientSyncPropertiesCache;
        if (cached != null) {
            return cached;
        }
        List<EntityProperty> propertyDefs = EntityProperty.getEntityProperty(this.getIdentifier());

        PropertySyncData syncData = new PropertySyncData();

        int schemaIndex = 0;
        for (EntityProperty prop : propertyDefs) {
            if (!prop.isClientSync()) {
                continue;
            }

            if (shouldSyncIntProperty(prop)) {
                Integer value = getIntPropertyValue(prop);
                if (value != null) {
                    syncData.getIntProperties().add(new org.cloudburstmc.protocol.bedrock.data.actor.IntEntityProperty(schemaIndex, value));
                }

                schemaIndex++;
                continue;
            }

            if (shouldSyncFloatProperty(prop)) {
                Float value = getFloatPropertyValue(prop);
                if (value != null) {
                    syncData.getFloatProperties().add(new org.cloudburstmc.protocol.bedrock.data.actor.FloatEntityProperty(schemaIndex, value));
                }
            }

            schemaIndex++;
        }

        this.clientSyncPropertiesCache = syncData;
        return syncData;
    }

    private boolean shouldSyncIntProperty(EntityProperty prop) {
        if (!prop.isClientSync()) return false;
        return (prop instanceof IntEntityProperty)
                || (prop instanceof BooleanEntityProperty)
                || (prop instanceof EnumEntityProperty);
    }

    private Integer getIntPropertyValue(EntityProperty prop) {
        Integer val = this.intProperties.get(prop.getIdentifier());
        if (prop instanceof BooleanEntityProperty && val == null) return 0;
        return val;
    }

    private boolean shouldSyncFloatProperty(EntityProperty prop) {
        return prop.isClientSync() && (prop instanceof FloatEntityProperty);
    }

    private Float getFloatPropertyValue(EntityProperty prop) {
        return this.floatProperties.get(prop.getIdentifier());
    }

    @SuppressWarnings("unchecked")
    protected <T extends EntityProperty> T getTypedEntityProperty(String identifier, Class<T> type) {
        List<EntityProperty> propertyList = EntityProperty.getEntityProperty(this.getIdentifier());
        if (propertyList == null) return null;

        for (EntityProperty property : propertyList) {
            if (identifier.equals(property.getIdentifier()) && type.isInstance(property)) {
                return (T) property;
            }
        }

        return null;
    }

    public final int getIntEntityProperty(String identifier) {
        return intProperties.get(identifier);
    }

    public final boolean getBooleanEntityProperty(String identifier) {
        return intProperties.get(identifier) == 1;
    }

    public final float getFloatEntityProperty(String identifier) {
        return floatProperties.get(identifier);
    }

    public final String getEnumEntityProperty(String identifier) {
        List<EntityProperty> entityPropertyList = EntityProperty.getEntityProperty(this.getIdentifier());

        for (EntityProperty property : entityPropertyList) {
            if (!identifier.equals(property.getIdentifier()) ||
                    !(property instanceof EnumEntityProperty enumProperty)) {
                continue;
            }
            return enumProperty.getEnums()[intProperties.get(identifier)];
        }
        return null;
    }

    private void initEntityProperties(String entityIdentifier) {
        List<EntityProperty> entityPropertyList = EntityProperty.getEntityProperty(entityIdentifier);
        if (entityPropertyList.isEmpty()) return;

        for (EntityProperty property : entityPropertyList) {
            final String identifier = property.getIdentifier();

            switch (property) {
                case FloatEntityProperty floatProperty -> {
                    if (!floatProperties.containsKey(identifier)) {
                        floatProperties.put(identifier, floatProperty.getDefaultValue());
                    }
                }
                case IntEntityProperty intProperty -> {
                    if (!intProperties.containsKey(identifier)) {
                        intProperties.put(identifier, intProperty.getDefaultValue());
                    }
                }
                case BooleanEntityProperty booleanProperty -> {
                    if (!intProperties.containsKey(identifier)) {
                        intProperties.put(identifier, booleanProperty.getDefaultValue() ? 1 : 0);
                    }
                }
                case EnumEntityProperty enumProperty -> {
                    if (!intProperties.containsKey(identifier)) {
                        intProperties.put(identifier, enumProperty.findIndex(enumProperty.getDefaultValue()));
                    }
                }
                default -> { }
            }
        }
        this.clientSyncPropertiesCache = null;
    }

    private PropertySyncData propertySyncData() {
        return getClientSyncProperties();
    }

    public Map<Integer, Attribute> getAttributes() {
        return attributes;
    }

    public boolean isInitialized() {
        return initialized;
    }

    public boolean isCustomEntity() {
        return this instanceof CustomEntity;
    }

    @Nullable
    public CustomEntityDefinition getCustomEntityDefinition() {
        if (!isCustomEntity()) return null;
        return EntityRegistry.getCustomEntityDefinitionById(getIdentifier());
    }

    @NotNull
    protected CustomEntityDefinition.Meta meta() {
        CustomEntityDefinition def = getCustomEntityDefinition();
        return def == null ? new CustomEntityDefinition.Meta() : CustomEntityDefinition.metaOf(def.id());
    }

    public boolean hasJumpStrength() {
        Attribute existing = this.attributes.get(Attribute.HORSE_JUMP_STRENGTH);
        return existing != null;
    }

    public boolean hasDashAction() {
        return getComponentDashAction() != null;
    }

    private CompoundTag getUuidCustomData() {
        if (this.nbt == null || !this.nbt.containsCompound(NBT_PNX_CUSTOM)) return new CompoundTag();
        return this.nbt.getCompound(NBT_PNX_CUSTOM).copy();
    }

    private void setUuidCustomData(CompoundTag customData) {
        if (this.nbt == null) {
            throw new IllegalStateException("Entity NBT is not initialized");
        }

        if (customData == null || customData.isEmpty()) {
            this.nbt.remove(NBT_PNX_CUSTOM);
            return;
        }

        this.nbt.putCompound(NBT_PNX_CUSTOM, customData.copy());
    }

    private @Nullable UUID readCustomUUID() {
        CompoundTag customData = this.getUuidCustomData();
        String value = customData.getString(PNX_CUSTOM_UUID);

        if (value.isBlank()) return null;

        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            log.warn("Invalid custom UUID '{}' on entity {}", value, this.getIdentifier());
            return null;
        }
    }

    protected DynamicProperties getDynamicProperties() {
        return new DynamicProperties(
                () -> this.nbt != null && this.nbt.containsCompound(DynamicProperties.ROOT)
                        ? this.nbt.getCompound(DynamicProperties.ROOT) : new CompoundTag(),
                dynamicProperties -> {
                    if (this.nbt == null) this.nbt = new CompoundTag();
                    this.nbt.putCompound(DynamicProperties.ROOT, dynamicProperties);
                    if (!this.isPlayer && this.chunk != null) this.chunk.setChanged();
                });
    }

    /**
     * Remove a DynamicProperty by key id.
     *
     * @param key the key id of the DynamicProperty
     */
    public Entity removeDynamicProperty(String key) {
        getDynamicProperties().remove(Server.getDefaultDynamicPropertiesGroupUUID(), key);
        return this;
    }

    /**
     * Remove all DynamicProperties on the entity.
     */
    public Entity clearDynamicProperties() {
        getDynamicProperties().clear(Server.getDefaultDynamicPropertiesGroupUUID());
        return this;
    }

    /**
     * Set a double int DynamicProperty.
     *
     * @param key   the key id of the DynamicProperty
     * @param value the double int value of the DynamicProperty
     */
    public Entity setDynamicProperty(String key, Double value) {
        getDynamicProperties().set(Server.getDefaultDynamicPropertiesGroupUUID(), key, value);
        return this;
    }

    /**
     * Set an int DynamicProperty.
     *
     * @param key   the key id of the DynamicProperty
     * @param value the int value of the DynamicProperty
     */
    public Entity setDynamicProperty(String key, Integer value) {
        return setDynamicProperty(key, value == null ? null : value.doubleValue());
    }

    /**
     * Set a float DynamicProperty.
     *
     * @param key   the key id of the DynamicProperty
     * @param value the float value of the DynamicProperty
     */
    public Entity setDynamicProperty(String key, Float value) {
        return setDynamicProperty(key, value == null ? null : value.doubleValue());
    }

    /**
     * Set a boolean DynamicProperty.
     *
     * @param key   the key id of the DynamicProperty
     * @param value the boolean value of the DynamicProperty
     */
    public Entity setDynamicProperty(String key, Boolean value) {
        getDynamicProperties().set(Server.getDefaultDynamicPropertiesGroupUUID(), key, value);
        return this;
    }

    /**
     * Set a string DynamicProperty.
     *
     * @param key   the key id of the DynamicProperty
     * @param value the string value of the DynamicProperty
     */
    public Entity setDynamicProperty(String key, String value) {
        getDynamicProperties().set(Server.getDefaultDynamicPropertiesGroupUUID(), key, value);
        return this;
    }

    /**
     * Set a Vec3 DynamicProperty.
     *
     * @param key   the key id of the DynamicProperty
     * @param value the vec3 value of the DynamicProperty
     */
    public Entity setVec3DynamicProperty(String key, Vector3 value) {
        getDynamicProperties().setVec3(Server.getDefaultDynamicPropertiesGroupUUID(), key, value);
        return this;
    }

    /**
     * Set a Vec3 DynamicProperty.
     *
     * @param key the key id of the DynamicProperty
     * @param xyz a map with keys "x","y","z" and numeric values
     */
    public Entity setVec3DynamicProperty(String key, Map<String, Number> xyz) {
        if (xyz == null) return removeDynamicProperty(key);

        Number nx = xyz.get("x"), ny = xyz.get("y"), nz = xyz.get("z");
        if (nx == null || ny == null || nz == null) {
            log.warn("DynamicProperty '{}' rejected: vec3 map must contain numeric keys 'x','y','z'", key);
            return this;
        }

        return setVec3DynamicProperty(key, new Vector3(nx.doubleValue(), ny.doubleValue(), nz.doubleValue()));
    }

    /**
     * Get a double DynamicProperty.
     */
    public Double getDoubleDynamicProperty(String key) {
        return getDynamicProperties().getDouble(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    /**
     * Returns a double DynamicProperty or the supplied default when absent.
     *
     * @param key DynamicProperty key
     * @param defaultValue value returned when the property is absent
     * @return stored value or the default value
     */
    public Double getDoubleDynamicProperty(String key, double defaultValue) {
        Double value = getDoubleDynamicProperty(key);
        return value != null ? value : defaultValue;
    }

    /**
     * Get an int DynamicProperty.
     */
    public Integer getIntDynamicProperty(String key) {
        return getDynamicProperties().getInt(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    /**
     * Returns an integer DynamicProperty or the supplied default when absent.
     *
     * @param key DynamicProperty key
     * @param defaultValue value returned when the property is absent
     * @return stored value or the default value
     */
    public int getIntDynamicProperty(String key, int defaultValue) {
        Integer value = getIntDynamicProperty(key);
        return value != null ? value : defaultValue;
    }

    /**
     * Get a float DynamicProperty.
     */
    public Float getFloatDynamicProperty(String key) {
        return getDynamicProperties().getFloat(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    /**
     * Returns a float DynamicProperty or the supplied default when absent.
     *
     * @param key DynamicProperty key
     * @param defaultValue value returned when the property is absent
     * @return stored value or the default value
     */
    public float getFloatDynamicProperty(String key, float defaultValue) {
        Float value = getFloatDynamicProperty(key);
        return value != null ? value : defaultValue;
    }

    /**
     * Get a boolean DynamicProperty.
     */
    public Boolean getBoolDynamicProperty(String key) {
        return getDynamicProperties().getBoolean(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    /**
     * Returns a boolean DynamicProperty or the supplied default when absent.
     *
     * @param key DynamicProperty key
     * @param defaultValue value returned when the property is absent
     * @return stored value or the default value
     */
    public boolean getBoolDynamicProperty(String key, boolean defaultValue) {
        Boolean value = getBoolDynamicProperty(key);
        return value != null ? value : defaultValue;
    }

    /**
     * Get a string DynamicProperty.
     */
    public String getStringDynamicProperty(String key) {
        return getDynamicProperties().getString(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    /**
     * Returns a string DynamicProperty or the supplied default when absent.
     *
     * @param key DynamicProperty key
     * @param defaultValue value returned when the property is absent
     * @return stored value or the default value
     */
    public String getStringDynamicProperty(String key, String defaultValue) {
        String value = getStringDynamicProperty(key);
        return value != null ? value : defaultValue;
    }

    /**
     * Get a Vec3 DynamicProperty.
     */
    public Vector3 getVec3DynamicProperty(String key) {
        return getDynamicProperties().getVec3(Server.getDefaultDynamicPropertiesGroupUUID(), key);
    }

    public void setNbt(CompoundTag compoundTag) {
        this.nbt = compoundTag;
    }

    public CompoundTag getNbt() {
        return this.nbt;
    }

}
