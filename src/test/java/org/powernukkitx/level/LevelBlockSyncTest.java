package org.powernukkitx.level;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.BlockChangeEntry;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateBlockPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateSubChunkBlocksPacket;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.powernukkitx.GameMockExtension;
import org.powernukkitx.Player;
import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.math.AxisAlignedBB;
import org.powernukkitx.math.SimpleAxisAlignedBB;
import org.powernukkitx.math.Vector3;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Verifies changed blocks are grouped per subchunk with the right coordinates, and collision cubes
 * contain the blocks a box touches.
 */
@ExtendWith(GameMockExtension.class)
public class LevelBlockSyncTest {

    private static final int CHUNK_X = 211;
    private static final int CHUNK_Z = -173;

    @Test
    void changedBlocksAreGroupedPerSubChunk(Level level) throws Exception {
        level.getChunk(CHUNK_X, CHUNK_Z, true);
        int baseX = CHUNK_X << 4;
        int baseZ = CHUNK_Z << 4;
        Vector3i[] grouped = {Vector3i.from(baseX + 1, 70, baseZ + 2), Vector3i.from(baseX + 15, 79, baseZ)};
        Vector3i single = Vector3i.from(baseX + 5, 100, baseZ + 14);

        Int2ObjectOpenHashMap<Object> changes = new Int2ObjectOpenHashMap<>();
        for (Vector3i pos : List.of(grouped[0], grouped[1], single)) {
            level.setBlock(new Vector3(pos.getX(), pos.getY(), pos.getZ()), Block.get(BlockID.STONE));
            changes.put(Level.localBlockHash(pos.getX(), pos.getY(), pos.getZ(), 0, level), Boolean.TRUE);
        }

        Player player = Mockito.mock(Player.class);
        Method send = Level.class.getDeclaredMethod("sendChangedBlocks", long.class, Player[].class, Int2ObjectOpenHashMap.class);
        send.setAccessible(true);
        send.invoke(level, Level.chunkHash(CHUNK_X, CHUNK_Z), new Player[]{player}, changes);

        ArgumentCaptor<BedrockPacket> sent = ArgumentCaptor.forClass(BedrockPacket.class);
        Mockito.verify(player, Mockito.atLeastOnce()).sendPacket(sent.capture());
        int stone = Block.get(BlockID.STONE).getRuntimeId();

        List<UpdateSubChunkBlocksPacket> subChunkPackets = sent.getAllValues().stream()
                .filter(UpdateSubChunkBlocksPacket.class::isInstance).map(UpdateSubChunkBlocksPacket.class::cast).toList();
        Assertions.assertEquals(1, subChunkPackets.size());
        UpdateSubChunkBlocksPacket packet = subChunkPackets.getFirst();
        Assertions.assertEquals(Vector3i.from(baseX, 64, baseZ), packet.getSubChunkBlockPosition());
        Assertions.assertEquals(Set.of(grouped), packet.getStandardBlocks().stream()
                .map(BlockChangeEntry::getPos).collect(Collectors.toSet()));
        Assertions.assertTrue(packet.getStandardBlocks().stream().allMatch(entry -> entry.getDefinition().getRuntimeId() == stone));
        Assertions.assertTrue(packet.getExtraBlocks().isEmpty());

        List<UpdateBlockPacket> blockPackets = sent.getAllValues().stream()
                .filter(UpdateBlockPacket.class::isInstance).map(UpdateBlockPacket.class::cast).toList();
        Assertions.assertEquals(1, blockPackets.size());
        Assertions.assertEquals(single, blockPackets.getFirst().getBlockPosition());
        Assertions.assertEquals(stone, blockPackets.getFirst().getDefinition().getRuntimeId());
    }

    @Test
    void collisionCubesContainTouchedBlocks(Level level) {
        level.getChunk(CHUNK_X, CHUNK_Z + 1, true);
        int x = (CHUNK_X << 4) + 4;
        int z = ((CHUNK_Z + 1) << 4) + 4;
        level.setBlock(new Vector3(x, 90, z), Block.get(BlockID.STONE));
        level.setBlock(new Vector3(x + 1, 90, z), Block.get(BlockID.AIR));

        AxisAlignedBB box = new SimpleAxisAlignedBB(x + 0.2, 90.2, z + 0.2, x + 1.8, 90.8, z + 0.8);
        AxisAlignedBB[] cubes = level.getCollisionCubes(null, box, true, true);

        Assertions.assertEquals(1, cubes.length);
        Assertions.assertEquals(x, cubes[0].getMinX());
        Assertions.assertEquals(91, cubes[0].getMaxY());
    }
}
