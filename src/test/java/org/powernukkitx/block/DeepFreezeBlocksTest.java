package org.powernukkitx.block;

import org.cloudburstmc.nbt.NbtMap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.block.property.enums.DripstoneThickness;
import org.powernukkitx.entity.Entity;
import org.powernukkitx.entity.EntityID;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.Position;
import org.powernukkitx.level.updater.block.BlockStateUpdaters;
import org.powernukkitx.level.updater.block.LegacyBlockStateHashes;
import org.powernukkitx.math.BlockFace;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.utils.HashUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The 1.26.70 blocks that do more than sit there, and the states older worlds saved without its new properties.
 */
class DeepFreezeBlocksTest {

    static Level level;

    @BeforeAll
    static void boot() {
        ServerMockFixture.boot();
        level = ServerMockFixture.level;
    }

    @Test
    void brittleIceBreaksAfterThreeCracksAndCracksItsNeighbour() {
        Vector3 pos = new Vector3(4, 90, 4);
        level.setBlock(pos, new BlockBrittleIce());
        level.setBlock(pos.east(), new BlockBrittleIce());
        Entity zombie = Entity.createEntity(EntityID.ZOMBIE, new Position(pos.x + 0.9, pos.y + 1, pos.z + 0.5, level));
        assertNotNull(zombie);
        try {
            zombie.onGround = true;
            // These callbacks run without an entity tick to invalidate the initial cache.
            zombie.stepOnBlocks = null;
            assertEquals(List.of(level.getBlock(pos), level.getBlock(pos.east())), zombie.getTickCachedStepOnBlocks());
            level.getBlock(pos.east()).onEntityStepOn(zombie);
            assertEquals(0, ((BlockBrittleIce) level.getBlock(pos.east())).getAge());

            for (int age = 1; age <= 3; age++) {
                level.getBlock(pos).onEntityStepOn(zombie);
                assertEquals(age, ((BlockBrittleIce) level.getBlock(pos)).getAge());
            }
            level.getBlock(pos).onEntityStepOn(zombie);
            assertTrue(level.getBlock(pos).isAir());
            assertEquals(1, ((BlockBrittleIce) level.getBlock(pos.east())).getAge());
        } finally {
            zombie.close();
        }
    }

    @Test
    void straysLeaveBrittleIceAlone() {
        Vector3 pos = new Vector3(8, 90, 8);
        level.setBlock(pos, new BlockBrittleIce());
        Entity stray = Entity.createEntity(EntityID.STRAY, new Position(pos.x + 0.5, pos.y + 1, pos.z + 0.5, level));
        assertNotNull(stray);
        try {
            stray.onGround = true;
            stray.stepOnBlocks = null;
            assertEquals(List.of(level.getBlock(pos)), stray.getTickCachedStepOnBlocks());
            level.getBlock(pos).onEntityStepOn(stray);
            assertEquals(0, ((BlockBrittleIce) level.getBlock(pos)).getAge());
        } finally {
            stray.close();
        }
    }

    @Test
    void iciclesShapeLikeDripstone() {
        Vector3 ceiling = new Vector3(12, 95, 12);
        level.setBlock(ceiling, Block.get(BlockID.PACKED_ICE));
        for (int i = 1; i <= 2; i++) {
            Block at = level.getBlock(ceiling.down(i));
            BlockIcicle icicle = new BlockIcicle();
            icicle.position(at);
            assertTrue(icicle.place(icicle.toItem(), at, at.up(), BlockFace.DOWN, 0, 0, 0, null));
        }
        BlockIcicle tip = (BlockIcicle) level.getBlock(ceiling.down(2));
        assertTrue(tip.isHanging());
        assertEquals(DripstoneThickness.TIP, tip.getThickness());
        assertEquals(DripstoneThickness.FRUSTUM, ((BlockIcicle) level.getBlock(ceiling.down())).getThickness());
    }

    @Test
    void olderStatesGetTheNewProperties() {
        int before = (1 << 24) | (26 << 16) | (60 << 8);
        NbtMap scaffolding = update("minecraft:scaffolding", before, NbtMap.builder()
                .putInt("stability", 3).putByte("stability_check", (byte) 0).build());
        assertEquals((byte) 0, scaffolding.getByte("bottom", (byte) -1));
        assertEquals(3, scaffolding.getInt("stability"));

        for (String id : List.of("minecraft:powered_repeater", "minecraft:unpowered_repeater")) {
            NbtMap repeater = update(id, before, NbtMap.builder()
                    .putString("minecraft:cardinal_direction", "north").putInt("repeater_delay", 2).build());
            assertEquals((byte) 0, repeater.getByte("locked", (byte) -1), id);
        }
    }

    @Test
    void olderHashesStillResolve() {
        int legacy = HashUtils.computeBlockStateHash(BlockID.SCAFFOLDING, List.of(
                CommonBlockProperties.STABILITY.createValue(3), CommonBlockProperties.STABILITY_CHECK.createValue(false)));
        BlockState state = LegacyBlockStateHashes.get(legacy);
        assertNotNull(state);
        assertEquals(3, state.getPropertyValue(CommonBlockProperties.STABILITY));
        assertFalse(state.getPropertyValue(CommonBlockProperties.BOTTOM));
    }

    private static NbtMap update(String id, int version, NbtMap states) {
        return BlockStateUpdaters.updateBlockState(NbtMap.builder()
                .putString("name", id).putCompound("states", states).putInt("version", version).build(), version).getCompound("states");
    }
}
