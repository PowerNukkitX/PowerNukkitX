package org.powernukkitx.level;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import org.cloudburstmc.math.vector.Vector3i;
import org.cloudburstmc.protocol.bedrock.data.BlockChangeEntry;
import org.cloudburstmc.protocol.bedrock.packet.BedrockPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateBlockPacket;
import org.cloudburstmc.protocol.bedrock.packet.UpdateSubChunkBlocksPacket;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.powernukkitx.Player;
import org.powernukkitx.ServerMockFixture;
import org.powernukkitx.block.Block;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.level.format.IChunk;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SubChunkChangesTest {

    private static final int CHUNK_X = 1;
    private static final int CHUNK_Z = -1;

    private static Level level;
    private static int minHeight;
    private static int maxHeight;

    @BeforeAll
    static void boot() {
        ServerMockFixture.boot();
        level = ServerMockFixture.level;
        minHeight = level.getDimensionData().getMinHeight();
        maxHeight = level.getDimensionData().getMaxHeight();
    }

    private static int hash(int x, int y, int z, int layer) {
        return Level.localBlockHash(x, y, z, layer, level);
    }

    @Test
    void groupsBlocksBySubChunkIncludingNegativeY() {
        IntLinkedOpenHashSet hashes = new IntLinkedOpenHashSet();
        int low = hash(1, minHeight, 2, 0);
        int lowSameSection = hash(15, minHeight + 15, 15, 1);
        int zero = hash(0, 0, 0, 0);
        int top = hash(3, maxHeight, 4, 0);
        hashes.add(low);
        hashes.add(zero);
        hashes.add(lowSameSection);
        hashes.add(top);

        Int2ObjectOpenHashMap<IntArrayList> groups = SubChunkChanges.groupBySubChunk(hashes, minHeight, maxHeight);

        Assertions.assertEquals(3, groups.size());
        Assertions.assertEquals(IntArrayList.of(low, lowSameSection), groups.get(minHeight >> 4));
        Assertions.assertEquals(IntArrayList.of(zero), groups.get(0));
        Assertions.assertEquals(IntArrayList.of(top), groups.get(maxHeight >> 4));
    }

    @Test
    void emptyInputGivesNoGroups() {
        Assertions.assertTrue(SubChunkChanges.groupBySubChunk(new IntLinkedOpenHashSet(), minHeight, maxHeight).isEmpty());
    }

    private static int setBlock(int x, int y, int z, int layer, String id) {
        IChunk chunk = level.getChunk(CHUNK_X, CHUNK_Z, true);
        Block block = Block.get(id);
        chunk.setBlockState(x, y, z, block.getBlockState(), layer);
        return block.getBlockState().blockStateHash();
    }

    private static BedrockPacket sendChanges(int... hashes) {
        Int2ObjectOpenHashMap<Object> blocks = new Int2ObjectOpenHashMap<>();
        for (int hash : hashes) {
            blocks.put(hash, new Object());
        }
        Player viewer = mock(Player.class);
        level.sendChangedBlocks(Level.chunkHash(CHUNK_X, CHUNK_Z), new Player[]{viewer}, blocks);
        ArgumentCaptor<BedrockPacket> sent = ArgumentCaptor.forClass(BedrockPacket.class);
        verify(viewer).sendPacket(sent.capture());
        return sent.getValue();
    }

    @Test
    void singleChangeIsSentAtTheRealPosition() {
        int gold = setBlock(3, -20, 5, 0, BlockID.GOLD_BLOCK);

        UpdateBlockPacket packet = Assertions.assertInstanceOf(UpdateBlockPacket.class, sendChanges(hash(3, -20, 5, 0)));

        Assertions.assertEquals(Vector3i.from(19, -20, -11), packet.getBlockPosition());
        Assertions.assertEquals(gold, packet.getDefinition().getRuntimeId());
        Assertions.assertEquals(0, packet.getLayer());
    }

    @Test
    void severalChangesOfBothLayersAreSentAtTheRealPosition() {
        int gold = setBlock(3, 70, 5, 0, BlockID.GOLD_BLOCK);
        int water = setBlock(4, 71, 6, 1, BlockID.WATER);

        UpdateSubChunkBlocksPacket packet = Assertions.assertInstanceOf(UpdateSubChunkBlocksPacket.class,
                sendChanges(hash(3, 70, 5, 0), hash(4, 71, 6, 1)));

        Assertions.assertEquals(Vector3i.from(16, 64, -16), packet.getSubChunkBlockPosition());
        Assertions.assertEquals(1, packet.getStandardBlocks().size());
        assertChange(packet.getStandardBlocks().get(0), Vector3i.from(19, 70, -11), gold);
        Assertions.assertEquals(1, packet.getExtraBlocks().size());
        assertChange(packet.getExtraBlocks().get(0), Vector3i.from(20, 71, -10), water);
    }

    private static void assertChange(BlockChangeEntry change, Vector3i position, int runtimeId) {
        Assertions.assertEquals(position, change.getPos());
        Assertions.assertEquals(runtimeId, change.getDefinition().getRuntimeId());
    }
}
