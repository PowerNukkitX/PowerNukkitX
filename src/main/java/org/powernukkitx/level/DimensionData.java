package org.powernukkitx.level;

import lombok.EqualsAndHashCode;
import lombok.ToString;
import org.cloudburstmc.protocol.bedrock.data.GeneratorType;
import org.cloudburstmc.protocol.bedrock.data.definitions.DimensionDefinition;
import org.cloudburstmc.protocol.bedrock.data.payload.common.DimensionType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

@ToString
@EqualsAndHashCode
public class DimensionData {
    private static final UUID NO_PACK = new UUID(0, 0);

    private final String dimensionName;
    private final int dimensionId;
    private final int minHeight;
    private final int maxHeight;
    private final int height;
    private final int chunkSectionCount;
    private final @Nullable UUID packId;
    private final @Nullable String defaultBiome;
    private final @Nullable Integer cloudHeight;
    private final boolean renderClouds;
    private final @Nullable GeneratorType generatorType;

    public DimensionData(int dimensionId, int minHeight, int maxHeight) {
        this(dimensionId, minHeight, maxHeight, null);
    }

    public DimensionData(int dimensionId, int minHeight, int maxHeight, @Nullable Integer chunkSectionCount) {
        this(switch (dimensionId) {
            case 1 -> "minecraft:nether";
            case 2 -> "minecraft:the_end";
            default -> "minecraft:overworld";
        }, dimensionId, minHeight, maxHeight, chunkSectionCount);
    }

    public DimensionData(String dimensionName, int dimensionId, int minHeight, int maxHeight) {
        this(dimensionName, dimensionId, minHeight, maxHeight, null);
    }

    public DimensionData(String dimensionName, int dimensionId, int minHeight, int maxHeight, @Nullable Integer chunkSectionCount) {
        this(dimensionName, dimensionId, minHeight, maxHeight, chunkSectionCount, null, null, null, false, null);
    }

    /**
     * Defines the storage bounds and optional Bedrock presentation for a dimension.
     * @param dimensionName namespaced identifier advertised to the client
     * @param dimensionId persistent numeric identifier
     * @param minHeight lowest block Y, inclusive
     * @param maxHeight highest block Y, inclusive
     * @param chunkSectionCount explicit section count, or null to derive it from the block bounds
     * @param packId pack UUID, or null for server-defined dimensions
     * @param defaultBiome Bedrock biome identifier, or null for plains
     * @param cloudHeight cloud layer Y, or null for the default height of 128
     * @param renderClouds whether the client should render clouds
     * @param generatorType Bedrock generator type, or null for the default for this dimension
     */
    public DimensionData(String dimensionName, int dimensionId, int minHeight, int maxHeight,
                         @Nullable Integer chunkSectionCount, @Nullable UUID packId, @Nullable String defaultBiome,
                         @Nullable Integer cloudHeight, boolean renderClouds, @Nullable GeneratorType generatorType) {
        this.dimensionName = dimensionName;
        this.dimensionId = dimensionId;
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;

        this.height = maxHeight - minHeight + 1;
        this.chunkSectionCount = Objects.requireNonNullElseGet(chunkSectionCount, () -> getMaxSectionY() - getMinSectionY() + 1);
        this.packId = packId;
        this.defaultBiome = defaultBiome;
        this.cloudHeight = cloudHeight;
        this.renderClouds = renderClouds;
        this.generatorType = generatorType;
    }

    /**
     * Uses the full Bedrock vertical range, from Y=-512 through Y=511.
     *
     * @param dimensionName namespaced identifier advertised to the client
     * @param dimensionId persistent numeric identifier
     * @return a dimension with 64 vertical chunk sections and the default client settings for its ID
     */
    public static @NotNull DimensionData max(@NotNull String dimensionName, int dimensionId) {
        return new DimensionData(dimensionName, dimensionId, -512, 511);
    }

    /**
     * Uses the vanilla Overworld height range, from Y=-64 through Y=319.
     *
     * @param dimensionName namespaced identifier advertised to the client
     * @param dimensionId persistent numeric identifier
     * @return a dimension with Overworld storage bounds and the default client settings for its ID
     */
    public static @NotNull DimensionData overworld(@NotNull String dimensionName, int dimensionId) {
        return new DimensionData(dimensionName, dimensionId, -64, 319);
    }

    /**
     * Uses the vanilla Nether height range, from Y=0 through Y=127.
     *
     * @param dimensionName namespaced identifier advertised to the client
     * @param dimensionId persistent numeric identifier
     * @return a dimension with Nether storage bounds and the default client settings for its ID
     */
    public static @NotNull DimensionData nether(@NotNull String dimensionName, int dimensionId) {
        return new DimensionData(dimensionName, dimensionId, 0, 127);
    }

    /**
     * Uses the vanilla End height range, from Y=0 through Y=255.
     *
     * @param dimensionName namespaced identifier advertised to the client
     * @param dimensionId persistent numeric identifier
     * @return a dimension with End storage bounds and the default client settings for its ID
     */
    public static @NotNull DimensionData theEnd(@NotNull String dimensionName, int dimensionId) {
        return new DimensionData(dimensionName, dimensionId, 0, 255);
    }

    /**
     * Converts the inclusive storage bounds to Bedrock's exclusive upper bound.
     *
     * @return the dimension definition advertised to Bedrock clients
     */
    public @NotNull DimensionDefinition toNetwork() {
        GeneratorType generator = generatorType != null
                ? generatorType
                : switch (dimensionId) {
                    case Level.DIMENSION_OVERWORLD -> GeneratorType.OVERWORLD;
                    case Level.DIMENSION_NETHER -> GeneratorType.NETHER;
                    case Level.DIMENSION_THE_END -> GeneratorType.THE_END;
                    default -> GeneratorType.VOID;
                };
        return new DimensionDefinition(dimensionName, maxHeight + 1, minHeight, generator, DimensionType.from(dimensionId),
                Objects.requireNonNullElse(packId, NO_PACK), Objects.requireNonNullElse(defaultBiome, "minecraft:plains"),
                Objects.requireNonNullElse(cloudHeight, 128), renderClouds);
    }

    public String getDimensionName() {
        return this.dimensionName;
    }

    public String getSuffix() {
        return switch (dimensionId) {
            case 0 -> "";
            case 1 -> "_the_nether";
            case 2 -> "_the_end";
            default ->  "_the_" + this.dimensionName.replace(":", "_");
        };
    }

    public int getDimensionId() {
        return this.dimensionId;
    }

    public int getMinHeight() {
        return this.minHeight;
    }

    public int getMaxHeight() {
        return this.maxHeight;
    }

    public int getMinSectionY() {
        return this.minHeight >> 4;
    }

    public int getMaxSectionY() {
        return this.maxHeight >> 4;
    }

    public int getHeight() {
        return this.height;
    }

    public int getChunkSectionCount() {
        return this.chunkSectionCount;
    }
}
