package org.powernukkitx.level;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntIterator;
import it.unimi.dsi.fastutil.ints.IntSet;

/**
 * Groups changed blocks of one chunk by sub-chunk before they are sent to players.
 * Runs every tick for every chunk with block changes, so it works on primitive ints only.
 */
final class SubChunkChanges {
    private SubChunkChanges() {
    }

    /**
     * @param blockHashes local block hashes as produced by {@link Level#localBlockHash(int, int, int, int, Level)}
     * @param minHeight   lowest block Y of the dimension, used to clamp like {@link Level#ensureY(int)}
     * @param maxHeight   highest block Y of the dimension, used to clamp like {@link Level#ensureY(int)}
     * @return the block hashes keyed by sub-chunk Y, each list in the iteration order of {@code blockHashes}
     */
    static Int2ObjectOpenHashMap<IntArrayList> groupBySubChunk(IntSet blockHashes, int minHeight, int maxHeight) {
        Int2ObjectOpenHashMap<IntArrayList> bySubChunk = new Int2ObjectOpenHashMap<>();
        IntIterator iterator = blockHashes.iterator();
        while (iterator.hasNext()) {
            int blockHash = iterator.nextInt();
            // Same Y decoding as Level#getBlockXYZ, without allocating a Vector3
            int y = Math.max(Math.min((short) blockHash - 64, maxHeight), minHeight);
            int subChunkY = y >> 4;
            IntArrayList hashes = bySubChunk.get(subChunkY);
            if (hashes == null) {
                hashes = new IntArrayList();
                bySubChunk.put(subChunkY, hashes);
            }
            hashes.add(blockHash);
        }
        return bySubChunk;
    }
}
