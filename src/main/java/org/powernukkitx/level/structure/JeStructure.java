package org.powernukkitx.level.structure;

import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.protocol.bedrock.data.payload.structure.Mirror;
import org.cloudburstmc.protocol.bedrock.data.payload.structure.Rotation;
import org.powernukkitx.block.BlockState;
import org.powernukkitx.level.Position;
import org.powernukkitx.level.generator.object.BlockManager;
import org.powernukkitx.nbt.tag.CompoundTag;
import org.powernukkitx.nbt.tag.IntTag;
import org.powernukkitx.nbt.tag.ListTag;
import org.powernukkitx.nbt.tag.Tag;
import org.powernukkitx.registry.mappings.JeBlockState;
import org.powernukkitx.registry.mappings.MappingRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@Getter
@Setter
@Slf4j
//TODO: blockentities, entities
public class JeStructure extends AbstractStructure {

    private int sizeX;
    private int sizeY;
    private int sizeZ;

    // store block positions and reference the same StructureBlock instance for identical block states
    private List<StructureBlockInstance> blockInstances;

    private JeStructure(int sizeX, int sizeY, int sizeZ) {
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.blockInstances = new ArrayList<>();
    }

    private JeStructure(int sizeX, int sizeY, int sizeZ, List<StructureBlockInstance> blocks) {
        this.sizeX = sizeX;
        this.sizeY = sizeY;
        this.sizeZ = sizeZ;
        this.blockInstances = new ArrayList<>(blocks.size());
        this.blockInstances.addAll(blocks);
    }

    public static JeStructure fromNbt(CompoundTag nbt) {
        ListTag<IntTag> sizeNbt = nbt.getList("size", IntTag.class);
        int sizeX = 0, sizeY = 0, sizeZ = 0;
        if (sizeNbt.size() == 3) {
            sizeX = sizeNbt.get(0).getData();
            sizeY = sizeNbt.get(1).getData();
            sizeZ = sizeNbt.get(2).getData();
        }

        ListTag<CompoundTag> blocksNbt = nbt.getList("blocks", CompoundTag.class);
        List<StructureBlockInstance> blockInstances = new ArrayList<>(blocksNbt.size());

        Map<String, StructureBlocks> blockCache = new HashMap<>();
        List<BlockState> palette = new ArrayList<>();
        List<CompoundTag> paletteNbt = nbt.getList("palette", CompoundTag.class).getAll();
        if (paletteNbt.size() == 0) {
            ListTag<ListTag> palettesNbt = nbt.getList("palettes", ListTag.class);
            if (palettesNbt.size() > 0) {
                ListTag<?> listTag = palettesNbt.get(0);
                boolean allCompound = true;
                for (Tag tag : listTag.getAll()) {
                    if (!(tag instanceof CompoundTag)) {
                        allCompound = false;
                        break;
                    }
                }
                if (allCompound) {
                    List<CompoundTag> compounds = new ArrayList<>();
                    for (Tag tag : listTag.getAll()) {
                        compounds.add((CompoundTag) tag);
                    }
                    if (!compounds.isEmpty()) {
                        paletteNbt = compounds;
                    }
                }
            }
        }
        if (paletteNbt.size() != 0) {
            for (CompoundTag blockStateNbt : paletteNbt) {
                String jeName = blockStateNbt.getString("Name");
                CompoundTag properties = blockStateNbt.getCompound("Properties");

                StringBuilder sb = new StringBuilder();
                if (!properties.isEmpty()) {
                    List<String> keys = new ArrayList<>(properties.getTags().keySet());
                    sb.append("[");
                    for (int i = keys.size() - 1; i >= 0; i--) {
                        String key = keys.get(i);
                        sb.append(key).append("=").append(properties.getString(key));
                        if (i != 0) sb.append(",");
                    }
                    sb.append("]");
                }
                String fullIdentifier = jeName + sb;

                BlockState state = blockCache.computeIfAbsent(fullIdentifier, id -> {
                    BlockState b = MappingRegistries.blocks().getPNXBlock(new JeBlockState(id));
                    if (b == null) log.warn("Unknown block state in structure palette: {}", id);
                    return new StructureBlocks(b != null ? b : STATE_UNKNOWN);
                }).state;
                palette.add(state);
            }
        }

        for (CompoundTag blockNbt : blocksNbt.getAll()) {
            ListTag<IntTag> pos = blockNbt.getList("pos", IntTag.class);
            int x = pos.get(0).getData();
            int y = pos.get(1).getData();
            int z = pos.get(2).getData();
            int stateIndex = blockNbt.getInt("state");
            CompoundTag nbtData = blockNbt.getCompound("nbt");
            BlockState state = stateIndex < palette.size() ? palette.get(stateIndex) : STATE_AIR;

            StructureBlocks cached = blockCache.computeIfAbsent(state + nbtData.toSNBT(), k -> new StructureBlocks(state, nbtData));
            blockInstances.add(new StructureBlockInstance(x, y, z, cached));
        }

        return new JeStructure(sizeX, sizeY, sizeZ, blockInstances);
    }

    public static CompletableFuture<JeStructure> fromNbtAsync(CompoundTag nbt) {
        return CompletableFuture.supplyAsync(() -> fromNbt(nbt));
    }

    @Override
    public void preparePlace(Position position, BlockManager blockManager) {
        placeBlocks(position, blockManager, blockInstances, new BlockAccessor<>() {
            @Override
            public int x(StructureBlockInstance block) {
                return block.x;
            }

            @Override
            public int y(StructureBlockInstance block) {
                return block.y;
            }

            @Override
            public int z(StructureBlockInstance block) {
                return block.z;
            }

            @Override
            public BlockState state(StructureBlockInstance block) {
                return block.block.state;
            }
        });
    }

    public void place(Position position, boolean includeEntities, BlockManager blockManager) {
        preparePlace(position, blockManager);
        blockManager.applySubChunkUpdate();
    }

    public JeStructure rotate(Rotation rotation) {
        if (rotation == Rotation.NONE) return this;

        int newSizeX = rotatedSizeX(sizeX, sizeZ, rotation);
        int newSizeZ = rotatedSizeZ(sizeX, sizeZ, rotation);

        List<StructureBlockInstance> rotated = new ArrayList<>(blockInstances.size());
        for (StructureBlockInstance b : blockInstances) {
            int rx = rotateX(sizeX, sizeZ, b.x, b.z, rotation);
            int rz = rotateZ(sizeX, sizeZ, b.x, b.z, rotation);
            rotated.add(new StructureBlockInstance(rx, b.y, rz, b.block));
        }

        return new JeStructure(newSizeX, sizeY, newSizeZ, rotated);
    }

    public JeStructure mirror(Mirror mirror) {
        if (mirror == Mirror.NONE) return this;

        List<StructureBlockInstance> mirrored = new ArrayList<>(blockInstances.size());
        for (StructureBlockInstance b : blockInstances) {
            int mx = b.x, mz = b.z;
            switch (mirror) {
                case X -> mx = sizeX - 1 - b.x;
                case Z -> mz = sizeZ - 1 - b.z;
                case XZ -> {
                    mx = sizeX - 1 - b.x;
                    mz = sizeZ - 1 - b.z;
                }
            }
            mirrored.add(new StructureBlockInstance(mx, b.y, mz, b.block));
        }

        return new JeStructure(sizeX, sizeY, sizeZ, mirrored);
    }

    @Override
    public CompoundTag toNBT() {
        return null;
    }

    /**
     * Reusable block instance for memory efficiency
     */
    public static class StructureBlocks {
        public final BlockState state;
        public final CompoundTag compoundTag;

        public StructureBlocks(BlockState state) {
            this(state, null);
        }

        public StructureBlocks(BlockState state, CompoundTag compoundTag) {
            this.state = state;
            this.compoundTag = compoundTag;
        }
    }

    /**
     * A single position instance pointing to a shared StructureBlocks object
     */
    public static class StructureBlockInstance {
        public final int x, y, z;
        public final StructureBlocks block;

        public StructureBlockInstance(int x, int y, int z, StructureBlocks block) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.block = block;
        }
    }
}
