package org.powernukkitx.registry;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.cloudburstmc.protocol.bedrock.packet.DimensionDataPacket;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.powernukkitx.Server;
import org.powernukkitx.level.DimensionData;
import org.powernukkitx.level.DimensionEnum;
import org.powernukkitx.level.Level;

import java.util.Comparator;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Server-wide dimension definitions. Custom dimensions are registered before worlds load.
 */
public final class DimensionRegistry implements IRegistry<Integer, DimensionData, DimensionData> {
    private final Int2ObjectOpenHashMap<DimensionData> REGISTRY = new Int2ObjectOpenHashMap<>();
    private volatile DimensionDataPacket packet;

    /**
     * Initializes the three vanilla dimensions. Repeated calls preserve custom definitions.
     */
    @Override
    public synchronized void init() {
        try {
            for (DimensionEnum dimension : DimensionEnum.values()) {
                DimensionData data = dimension.getDimensionData();
                register0(data.getDimensionId(), data);
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Registers a custom dimension during plugin STARTUP. An identical registration
     * is accepted during plugin reload.
     *
     * @param dimension namespaced identifier, storage bounds and client settings
     * @throws RegisterException if the height bounds are invalid or the definition cannot be registered
     */
    public synchronized void register(@NotNull DimensionData dimension) throws RegisterException {
        this.register(dimension.getDimensionId(), dimension);
    }

    /**
     * Registers a custom dimension during plugin STARTUP. An identical registration
     * is accepted during plugin reload.
     *
     * @param id persistent ID, which must match the dimension's own ID
     * @param dimension namespaced identifier, storage bounds and client settings. The minimum Y must
     *                  be at least -512 and the height must be between 16 and 1024. Both must be
     *                  multiples of 16, and the exclusive upper Y bound must be at most 512.
     * @throws RegisterException if the ID differs, the height bounds are invalid, or the definition cannot be registered
     */
    @Override
    public synchronized void register(@NotNull Integer id, @NotNull DimensionData dimension) throws RegisterException {
        if (Server.getInstance().getNetwork() != null) {
            throw new RegisterException("You cannot register dimensions after startup.");
        }
        if(id != dimension.getDimensionId()) {
            throw new RegisterException("Key and dimensionId do not match.");
        }
        if (id < Level.DIMENSION_MIN_CUSTOM) {
            throw new RegisterException("The dimensions Id has to be greater than " + Level.DIMENSION_MIN_CUSTOM);
        }
        if (getByName(dimension.getDimensionName()) != null) {
            throw new RegisterException("This dimension has already been registered with the key: " + dimension.getDimensionId());
        }
        int minY = dimension.getMinHeight();
        long maxYExclusive = (long) dimension.getMaxHeight() + 1;
        long height = maxYExclusive - minY;
        if (minY < -512 || minY % 16 != 0) {
            throw new RegisterException("Dimension minimum Y must be a multiple of 16 and at least -512: " + minY);
        }
        if (height < 16 || height > 1024 || height % 16 != 0) {
            throw new RegisterException("Dimension height must be a multiple of 16 between 16 and 1024: " + height);
        }
        if (maxYExclusive > 512) {
            throw new RegisterException("Dimension exclusive upper Y bound must be at most 512: " + maxYExclusive);
        }
        register0(id, dimension);
    }

    private void register0(Integer id, DimensionData dimension) throws RegisterException {
        if (REGISTRY.putIfAbsent(id, dimension) != null) {
            throw new RegisterException("This dimension has already been registered with the name: " + dimension.getDimensionName());
        }
    }

    /**
     * Looks up a vanilla or custom definition by its persistent numeric ID.
     *
     * @param id numeric dimension ID
     * @return the registered storage geometry and presentation settings, or null if unknown
     */
    @Override
    public synchronized @Nullable DimensionData get(@NotNull Integer id) {
        return REGISTRY.get(id.intValue());
    }

    /**
     * Looks up a dimension by its case-sensitive namespaced identifier.
     *
     * @param name registry identifier
     * @return the dimension data, or null if the name is unregistered
     */
    public synchronized @Nullable DimensionData getByName(@NotNull String name) {
        for (DimensionData dimension : REGISTRY.values()) {
            if (name.equals(dimension.getDimensionName())) return dimension;
        }
        return null;
    }

    /**
     * Compacts the dimension lookup table after registration.
     */
    @Override
    public synchronized void trim() {
        REGISTRY.trim();
    }

    /**
     * Reloads the vanilla entries and retains custom definitions used by loaded worlds and clients.
     */
    @Override
    public void reload() {
        REGISTRY.clear();
        init();
        rebuildPacket();
    }

    /**
     * @return an immutable snapshot of the custom definitions to send at login, sorted by numeric ID
     */
    public @NotNull Set<DimensionData> getCustomDefinitions() {
        return REGISTRY.values().stream().filter(dimension -> dimension.getDimensionId() >= Level.DIMENSION_MIN_CUSTOM).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Rebuilds the dimension data packet with a snapshot of the registered custom dimensions.
     */
    public synchronized void rebuildPacket() {
        DimensionDataPacket updated = new DimensionDataPacket();
        getCustomDefinitions().stream()
                .sorted(Comparator.comparingInt(DimensionData::getDimensionId))
                .map(DimensionData::toNetwork)
                .forEachOrdered(updated.getDefinitions()::add);
        packet = updated.getDefinitions().isEmpty() ? null : updated;
    }

    /**
     * @return the shared, read-only login packet, or null when there are no custom dimensions
     */
    @ApiStatus.Internal
    public @Nullable DimensionDataPacket getPacket() {
        return packet;
    }
}
