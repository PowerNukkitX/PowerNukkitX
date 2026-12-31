package org.powernukkitx.level;

import org.powernukkitx.GameMockExtension;
import org.powernukkitx.TestPlayer;
import org.powernukkitx.block.BlockDiamondBlock;
import org.powernukkitx.block.BlockDirt;
import org.powernukkitx.block.BlockOakWood;
import org.powernukkitx.block.BlockObserver;
import org.powernukkitx.block.BlockRedstoneWire;
import org.powernukkitx.block.BlockTarget;
import org.powernukkitx.block.property.CommonBlockProperties;
import org.powernukkitx.level.format.IChunk;
import org.powernukkitx.math.BlockFace;
import org.powernukkitx.math.Vector3;
import org.powernukkitx.utils.GameLoop;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.powernukkitx.TestUtils.gameLoop0;
import static org.powernukkitx.TestUtils.resetPlayerStatus;

@ExtendWith(GameMockExtension.class)
public class LevelTest {

    @Test
    void concurrentChunkLoaderHandoff(Level level) throws Exception {
        ChunkLoader first = mock(ChunkLoader.class);
        ChunkLoader second = mock(ChunkLoader.class);
        when(first.getLoaderId()).thenReturn(10001);
        when(second.getLoaderId()).thenReturn(10002);
        int x = 128;
        int z = 128;
        level.registerChunkLoader(first, x, z, false);
        try (var executor = Executors.newSingleThreadExecutor()) {
            ChunkLoader current = first;
            for (int i = 0; i < 200; i++) {
                ChunkLoader next = current == first ? second : first;
                CountDownLatch start = new CountDownLatch(1);
                var registration = executor.submit(() -> {
                    start.await();
                    level.registerChunkLoader(next, x, z, false);
                    return null;
                });
                start.countDown();
                level.unregisterChunkLoader(current, x, z, true);
                registration.get(5, TimeUnit.SECONDS);

                Assertions.assertArrayEquals(new ChunkLoader[]{next}, level.getChunkLoaders(x, z));
                Assertions.assertSame(next, level.getLoaders().get(next.getLoaderId()));
                Assertions.assertFalse(level.getLoaders().containsKey(current.getLoaderId()));
                current = next;
            }
        } finally {
            level.unregisterChunkLoader(first, x, z, true);
            level.unregisterChunkLoader(second, x, z, true);
            level.cancelUnloadChunkRequest(x, z);
        }
    }

    @Test
    void test_getRedstonePower(Level level) {
        level.setBlockStateAt(0, 0, 0, BlockObserver.PROPERTIES.getBlockState(
                        CommonBlockProperties.POWERED_BIT.createValue(true),
                        CommonBlockProperties.MINECRAFT_FACING_DIRECTION.createValue(BlockFace.WEST)//West is the direction of the observer's face, and the opposite side of the observer's direction can output power
                )
        );
        //For example, when a redstone is in the east of the observer
        level.setBlockStateAt(1, 0, 0, BlockRedstoneWire.PROPERTIES.getDefaultState());
        //judge if there is a redstone power source in the west of the block
        Assertions.assertEquals(15, level.getRedstonePower(new Vector3(1, 0, 0).getSide(BlockFace.WEST), BlockFace.WEST));
        Assertions.assertEquals(0, level.getRedstonePower(new Vector3(1, 0, 0).getSide(BlockFace.EAST), BlockFace.EAST));//observer cant output on east

        level.setBlockStateAt(1, 0, 0, BlockOakWood.PROPERTIES.getDefaultState());
        Assertions.assertEquals(15, level.getRedstonePower(new Vector3(1, 0, 0), BlockFace.WEST));//wood be strong power with observer
    }

    @Test
    void test_getRedstonePower_targetConducts(Level level) {
        level.setBlockStateAt(1, 0, 2, BlockTarget.PROPERTIES.getDefaultState());
        Assertions.assertEquals(0, level.getRedstonePower(new Vector3(1, 0, 2), BlockFace.WEST));

        level.setBlockStateAt(0, 0, 2, BlockObserver.PROPERTIES.getBlockState(
                        CommonBlockProperties.POWERED_BIT.createValue(true),
                        CommonBlockProperties.MINECRAFT_FACING_DIRECTION.createValue(BlockFace.WEST)
                )
        );
        //a torch hanging on the target has to see the power going into it, not just projectile hits
        Assertions.assertEquals(15, level.getRedstonePower(new Vector3(1, 0, 2), BlockFace.WEST));
    }

}
