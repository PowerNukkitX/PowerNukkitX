package org.powernukkitx.block;

import org.cloudburstmc.nbt.NbtMap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.block.property.enums.DripstoneThickness;
import org.powernukkitx.entity.mob.EntityStray;
import org.powernukkitx.entity.mob.EntityZombie;
import org.powernukkitx.level.Level;
import org.powernukkitx.level.updater.block.BlockStateUpdaters;
import org.powernukkitx.level.updater.block.LegacyBlockStateHashes;
import org.powernukkitx.math.BlockFace;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.utils.HashUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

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
        EntityZombie zombie = mock(EntityZombie.class);

        for (int age = 1; age <= 3; age++) {
            level.getBlock(pos).onEntityStepOn(zombie);
            assertEquals(age, ((BlockBrittleIce) level.getBlock(pos)).getAge());
        }
        level.getBlock(pos).onEntityStepOn(zombie);
        assertTrue(level.getBlock(pos).isAir());
        assertEquals(1, ((BlockBrittleIce) level.getBlock(pos.east())).getAge());
    }

    @Test
    void straysLeaveBrittleIceAlone() {
        Vector3 pos = new Vector3(8, 90, 8);
        level.setBlock(pos, new BlockBrittleIce());
        level.getBlock(pos).onEntityStepOn(mock(EntityStray.class));
        assertEquals(0, ((BlockBrittleIce) level.getBlock(pos)).getAge());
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
    void iciclesUseTheClientBox() {
        Vector3 ceiling = new Vector3(14, 95, 14);
        level.setBlock(ceiling, Block.get(BlockID.PACKED_ICE));
        for (int i = 1; i <= 2; i++) {
            Block at = level.getBlock(ceiling.down(i));
            BlockIcicle icicle = new BlockIcicle();
            icicle.position(at);
            assertTrue(icicle.place(icicle.toItem(), at, at.up(), BlockFace.DOWN, 0, 0, 0, null));
        }
        // Boxes from Bedrock 1.26.70: frustum 4..12 (sixteenths) full height, hanging tip 5..11 from 5/16 up.
        var frustum = level.getBlock(ceiling.down()).getCollisionBoundingBox();
        assertEquals(14 + 4 / 16d, frustum.getMinX(), 1e-9);
        assertEquals(14 + 12 / 16d, frustum.getMaxZ(), 1e-9);
        assertEquals(94, frustum.getMinY(), 1e-9);
        assertEquals(95, frustum.getMaxY(), 1e-9);
        var tip = level.getBlock(ceiling.down(2)).getCollisionBoundingBox();
        assertEquals(14 + 5 / 16d, tip.getMinX(), 1e-9);
        assertEquals(14 + 11 / 16d, tip.getMaxX(), 1e-9);
        assertEquals(93 + 5 / 16d, tip.getMinY(), 1e-9);
        assertEquals(94, tip.getMaxY(), 1e-9);
        // A player brushing past the side no longer counts as inside the ice.
        assertFalse(tip.isVectorInside(14.2, 93.9, 14.5));
        assertTrue(tip.isVectorInside(14.5, 93.9, 14.5));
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
