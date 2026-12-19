package org.powernukkitx.level;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class SubChunkChangesTest {

    private static final int MIN_HEIGHT = -64;
    private static final int MAX_HEIGHT = 319;

    /** Same layout as Level#localBlockHash(int, int, int, int, Level), with the Y clamp of the overworld. */
    private static int hash(int x, int y, int z, int layer) {
        byte hi = (byte) ((x & 15) + ((z & 15) << 4));
        short lo = (short) (Math.max(Math.min(y, MAX_HEIGHT), MIN_HEIGHT) + 64);
        return ((layer & 127) << 24) | (hi & 0xFF) << 16 | lo;
    }

    @Test
    void groupsBlocksBySubChunkIncludingNegativeY() {
        IntLinkedOpenHashSet hashes = new IntLinkedOpenHashSet();
        int low = hash(1, -64, 2, 0);
        int lowSameSection = hash(15, -49, 15, 1);
        int zero = hash(0, 0, 0, 0);
        int top = hash(3, 319, 4, 0);
        hashes.add(low);
        hashes.add(zero);
        hashes.add(lowSameSection);
        hashes.add(top);

        Int2ObjectOpenHashMap<IntArrayList> groups = SubChunkChanges.groupBySubChunk(hashes, MIN_HEIGHT, MAX_HEIGHT);

        Assertions.assertEquals(3, groups.size());
        Assertions.assertEquals(IntArrayList.of(low, lowSameSection), groups.get(-4));
        Assertions.assertEquals(IntArrayList.of(zero), groups.get(0));
        Assertions.assertEquals(IntArrayList.of(top), groups.get(19));
    }

    @Test
    void emptyInputGivesNoGroups() {
        Assertions.assertTrue(SubChunkChanges.groupBySubChunk(new IntLinkedOpenHashSet(), MIN_HEIGHT, MAX_HEIGHT).isEmpty());
    }
}
