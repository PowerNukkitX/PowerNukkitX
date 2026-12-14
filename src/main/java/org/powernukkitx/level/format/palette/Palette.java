package org.powernukkitx.level.format.palette;

import org.powernukkitx.Server;
import org.powernukkitx.block.BlockID;
import org.powernukkitx.block.BlockState;
import org.powernukkitx.block.BlockUnknown;
import org.powernukkitx.level.format.ChunkSection;
import org.powernukkitx.level.format.bitarray.BitArray;
import org.powernukkitx.level.format.bitarray.BitArrayVersion;
import org.powernukkitx.level.format.bitarray.ZeroBitArray;
import org.powernukkitx.level.updater.block.BlockStateUpdaters;
import org.powernukkitx.level.updater.util.tagupdater.CompoundTagUpdaterContext;
import org.powernukkitx.network.NetworkConstants;
import org.powernukkitx.utils.HashUtils;
import org.powernukkitx.utils.SemVersion;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.ByteBufOutputStream;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.nbt.NBTInputStream;
import org.cloudburstmc.nbt.NBTOutputStream;
import org.cloudburstmc.nbt.NbtMap;
import org.cloudburstmc.nbt.NbtMapBuilder;
import org.cloudburstmc.nbt.NbtUtils;
import org.cloudburstmc.protocol.common.util.VarInts;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.function.Supplier;

@Slf4j
public class Palette<V> {
    public static final byte COPY_LAST_FLAG_HEADER = (byte) (0x7F << 1) | 1;
    private static final int INDEX_MAP_THRESHOLD = 16;
    protected static final int MAX_VARINT_BYTES = 5;

    private static final int EMPTY_UNKNOWN = -1;
    private static final int EMPTY_NO = 0;
    private static final int EMPTY_YES = 1;

    protected final List<V> palette;
    protected Object2IntOpenHashMap<V> paletteIndex;
    protected BitArray bitArray;
    /**
     * Cached result of {@link #isEmpty()}. The scan walks every word of the bit array and runs once
     * per section per tick from the chunk ticker, so the answer is remembered until a write can
     * change it.
     */
    private int emptyState = EMPTY_UNKNOWN;
    private V lastPaletteValue;
    private int lastPaletteIndex = -1;
    /**
     * Set while reading a palette holding an entry older than the current block state version. Any
     * state added to a block since that entry was written was defaulted by the updater, which is
     * wrong for the states a block derives from its surroundings.
     */
    private boolean legacyStates;

    public Palette(V first) {
        this(first, BitArrayVersion.V2);
    }

    public Palette(V first, BitArrayVersion version) {
        this.bitArray = createZeroArray(version);
        this.palette = new ArrayList<>(16);
        this.addToPalette(first);
        this.lastPaletteValue = first;
        this.lastPaletteIndex = 0;
    }

    public Palette(V first, List<V> palette, BitArrayVersion version) {
        this.bitArray = createZeroArray(version);
        this.palette = palette;
        this.addToPalette(first);
        this.lastPaletteValue = first;
        this.lastPaletteIndex = 0;
    }

    protected void addToPalette(V value) {
        this.emptyState = EMPTY_UNKNOWN;
        if (this.paletteIndex != null) {
            if (!this.paletteIndex.containsKey(value)) {
                this.paletteIndex.put(value, this.palette.size());
            }
            this.palette.add(value);
        } else {
            this.palette.add(value);
            if (this.palette.size() > INDEX_MAP_THRESHOLD) {
                buildPaletteIndex();
            }
        }
    }

    protected void clearPalette() {
        this.emptyState = EMPTY_UNKNOWN;
        this.palette.clear();
        this.paletteIndex = null;
        this.lastPaletteValue = null;
        this.lastPaletteIndex = -1;
    }

    private void buildPaletteIndex() {
        final Object2IntOpenHashMap<V> map = new Object2IntOpenHashMap<>(this.palette.size() * 2);
        map.defaultReturnValue(-1);
        for (int i = 0; i < this.palette.size(); i++) {
            final V v = this.palette.get(i);
            if (!map.containsKey(v)) {
                map.put(v, i);
            }
        }
        this.paletteIndex = map;
    }

    protected void rebuildPaletteIndex() {
        if (this.palette.size() > INDEX_MAP_THRESHOLD) {
            buildPaletteIndex();
        } else {
            this.paletteIndex = null;
        }
    }

    public boolean hasLegacyStates() {
        return this.legacyStates;
    }

    /**
     * Runs the predicate over the palette entries rather than over every block, so a section holding
     * none of the wanted blocks is skipped without reading any of them.
     */
    public boolean anyInPalette(Predicate<V> predicate) {
        for (V value : this.palette) {
            if (predicate.test(value)) {
                return true;
            }
        }
        return false;
    }

    public V get(int index) {
        final int i = this.bitArray.get(index);
        return i >= palette.size() ? this.palette.getFirst() : this.palette.get(i);
    }

    public void set(int index, V value) {
        final int paletteIndex;
        if (this.lastPaletteIndex >= 0 && this.lastPaletteValue == value) {
            paletteIndex = this.lastPaletteIndex;
        } else {
            paletteIndex = this.paletteIndexFor(value);
            this.lastPaletteValue = value;
            this.lastPaletteIndex = paletteIndex;
        }

        if (this.bitArray.version() == BitArrayVersion.V0) return;
        if (this.bitArray instanceof ZeroBitArray zeroBitArray){
            if (paletteIndex == 0){
                return;
            }

            this.bitArray = zeroBitArray.version().createArray(zeroBitArray.size());
        }
        this.bitArray.set(index, paletteIndex);
        // Writing entry 0 can only ever leave the section empty or not depending on the other
        // entries, so that case falls back to a rescan; anything else makes it definitely not empty.
        this.emptyState = paletteIndex == 0 ? EMPTY_UNKNOWN : EMPTY_NO;
    }

    /**
     * A palette starts out holding its first value everywhere which needs no words
     */
    private static BitArray createZeroArray(BitArrayVersion version) {
        if (version == BitArrayVersion.V0){
            return version.createArray(ChunkSection.SIZE);
        }
        return new ZeroBitArray(version, ChunkSection.SIZE);
    }

    /**
     * Write the words of the bit array as a loop over {@code words()} calling {@code writeIntLE} would
     */
    protected void writeBitArrayWords(ByteBuf byteBuf) {
        if (this.bitArray instanceof ZeroBitArray zeroBitArray){
            byteBuf.writeZero(zeroBitArray.wordCount() * Integer.BYTES);
            return;
        }
        for (int word : this.bitArray.words()) byteBuf.writeIntLE(word);
    }
    /**
     * Write the Palette data to the network buffer
     *
     * @param byteBuf    the byte buf
     * @param serializer the serializer
     */
    public void writeToNetwork(ByteBuf byteBuf, RuntimeDataSerializer<V> serializer) {
        if (this.bitArray.version() == BitArrayVersion.V0) {
            byteBuf.writeByte(getPaletteHeader(BitArrayVersion.V0, true));
            VarInts.writeInt(byteBuf, serializer.serialize(this.palette.getFirst()));
            return;
        }
        writeWords(byteBuf, serializer);
    }

    /**
     * Writes the palette to the network, copying the previous palette when identical.
     *
     * @param byteBuf byte buffer
     * @param serializer value serializer
     * @param last previous palette
     */
    public void writeToNetwork(ByteBuf byteBuf, RuntimeDataSerializer<V> serializer, Palette<V> last) {
        if (writeLast(byteBuf, last)) return;
        writeToNetwork(byteBuf, serializer);
    }

    public void readFromNetwork(ByteBuf byteBuf, RuntimeDataDeserializer<V> deserializer) {
        readWords(byteBuf, readBitArrayVersion(byteBuf));
        final int size = this.bitArray.readSizeFromNetwork(byteBuf);
        for (int i = 0; i < size; i++) this.addToPalette(deserializer.deserialize(VarInts.readInt(byteBuf)));
    }

    protected boolean writeEmpty(ByteBuf byteBuf, RuntimeDataSerializer<V> serializer) {
        if (this.isEmpty()) {
            byteBuf.writeByte(Palette.getPaletteHeader(BitArrayVersion.V0, true));
            byteBuf.writeIntLE(serializer.serialize(this.palette.getFirst()));
            return true;
        }
        return false;
    }

    protected boolean writeLast(ByteBuf byteBuf, Palette<V> last) {
        if (last != null && last.equals(this)) {
            byteBuf.writeByte(COPY_LAST_FLAG_HEADER);
            return true;
        }
        return false;
    }

    /**
     * Grows {@code byteBuf} once to fit this palette instead of letting the per-value writes grow it.
     * <p>
     * A section palette is written as a few thousand individual {@code writeIntLE} calls. Every one
     * that does not fit reallocates the buffer and copies everything written so far, making
     * serialisation quadratic in its own size: writing 8192 ints measured 8.2 us against a default
     * sized buffer and 2.2 us against a presized one.
     *
     * @param bytesPerEntry upper bound on the encoded size of one palette entry
     */
    protected void ensureWordCapacity(ByteBuf byteBuf, int bytesPerEntry) {
        final int wordCount = this.bitArray instanceof ZeroBitArray zeroBitArray ? zeroBitArray.wordCount() : this.bitArray.words().length;
        byteBuf.ensureWritable(1 + wordCount * Integer.BYTES
                + MAX_VARINT_BYTES + this.palette.size() * bytesPerEntry);
    }

    protected void writeWords(ByteBuf byteBuf, RuntimeDataSerializer<V> serializer) {
        ensureWordCapacity(byteBuf, MAX_VARINT_BYTES);
        byteBuf.writeByte(getPaletteHeader(this.bitArray.version(), true));
        this.writeBitArrayWords(byteBuf);
        this.bitArray.writeSizeToNetwork(byteBuf, this.palette.size());
        for (V value : this.palette) {
            VarInts.writeInt(byteBuf, serializer.serialize(value));
        }
    }

    public void writeToStoragePersistent(ByteBuf byteBuf, PersistentDataSerializer<V> serializer) {
        ensureWordCapacity(byteBuf, Integer.BYTES);
        byteBuf.writeByte(Palette.getPaletteHeader(this.bitArray.version(), false));
        this.writeBitArrayWords(byteBuf);
        byteBuf.writeIntLE(this.palette.size());
        try (final ByteBufOutputStream bufOutputStream = new ByteBufOutputStream(byteBuf);
             final NBTOutputStream nbtOutputStream = NbtUtils.createWriterLE(bufOutputStream)) {
            for (V value : this.palette) {
                if (value == null) {
                    continue;
                }

                if (value instanceof BlockState blockState && blockState.getIdentifier().equals(BlockID.UNKNOWN)) {
                    nbtOutputStream.writeTag(blockState.getBlockStateTag().getCompound("Block"));
                } else {
                    nbtOutputStream.writeTag(serializer.serialize(value));
                }
            }
        } catch (IOException e) {
            log.error("Failed to write palette to storage", e);
        }
    }

    public void readFromStoragePersistent(ByteBuf byteBuf, RuntimeDataDeserializer<V> deserializer) {
        readFromStoragePersistent(byteBuf, deserializer, null);
    }

    public void readFromStoragePersistent(ByteBuf byteBuf, RuntimeDataDeserializer<V> deserializer, Supplier<String> locationHint) {
        try (final ByteBufInputStream bufInputStream = new ByteBufInputStream(byteBuf)) {
            final BitArrayVersion bversion = readBitArrayVersion(byteBuf);
            if (bversion == BitArrayVersion.V0) {
                this.bitArray = bversion.createArray(ChunkSection.SIZE, null);
                this.clearPalette();
                addBlockPalette(byteBuf, deserializer, locationHint);
                this.onResize(BitArrayVersion.V2);
                return;
            }
            readWords(byteBuf, bversion);
            final int paletteSize = byteBuf.readIntLE();
            for (int i = 0; i < paletteSize; i++) {
                addBlockPalette(byteBuf, deserializer, locationHint);
            }
        } catch (IOException e) {
            log.error("Failed to read palette from storage", e);
        }
    }

    public void writeToStorageRuntime(ByteBuf byteBuf, RuntimeDataSerializer<V> serializer, Palette<V> last) {
        if (writeLast(byteBuf, last)) return;
        if (writeEmpty(byteBuf, serializer)) return;

        ensureWordCapacity(byteBuf, Integer.BYTES);
        byteBuf.writeByte(Palette.getPaletteHeader(this.bitArray.version(), true));
        this.writeBitArrayWords(byteBuf);
        byteBuf.writeIntLE(this.palette.size());
        for (V value : this.palette) byteBuf.writeIntLE(serializer.serialize(value));
    }

    public void readFromStorageRuntime(ByteBuf byteBuf, RuntimeDataDeserializer<V> deserializer, Palette<V> last) {
        final short header = byteBuf.readUnsignedByte();

        if (hasCopyLastFlag(header)) {
            last.copyTo(this);
            return;
        }

        final BitArrayVersion version = Palette.getVersionFromPaletteHeader(header);
        if (version == BitArrayVersion.V0) {
            this.bitArray = version.createArray(ChunkSection.SIZE, null);
            this.clearPalette();
            this.addToPalette(deserializer.deserialize(byteBuf.readIntLE()));
            return;
        }

        readWords(byteBuf, version);

        final int paletteSize = byteBuf.readIntLE();
        for (int i = 0; i < paletteSize; i++) this.addToPalette(deserializer.deserialize(byteBuf.readIntLE()));
    }

    /**
     * Palette entries below {@link #INDEX_MAP_THRESHOLD} are searched linearly. Every value that
     * reaches a palette comes from the registry as a canonical instance, so a reference compare
     * settles nearly all of them without touching equals; the equals call is kept as a fallback for
     * anything built outside the registry.
     */
    @SuppressWarnings("PMD.CompareObjectsWithEquals")
    private int indexOf(V value) {
        final List<V> entries = this.palette;
        final int size = entries.size();
        for (int i = 0; i < size; i++) {
            final V entry = entries.get(i);
            if (entry == value || value.equals(entry)) return i;
        }
        return -1;
    }

    public int paletteIndexFor(V value) {
        int index = this.paletteIndex != null ? this.paletteIndex.getInt(value) : indexOf(value);
        if (index != -1) return index;

        index = this.palette.size();
        this.palette.add(value);
        if (this.paletteIndex != null) {
            this.paletteIndex.put(value, index);
        } else if (this.palette.size() > INDEX_MAP_THRESHOLD) {
            buildPaletteIndex();
        }

        final BitArrayVersion version = this.bitArray.version();
        if (index > version.maxEntryValue) {
            final BitArrayVersion next = version.next;
            if (next != null) this.onResize(next);
        }

        return index;
    }

    public boolean isEmpty() {
        if (this.emptyState != EMPTY_UNKNOWN) {
            return this.emptyState == EMPTY_YES;
        }
        boolean empty = false;
        if (this.palette.size() == 1) {
            empty = true;
            if (!(this.bitArray instanceof ZeroBitArray)) {
                for (int word : this.bitArray.words())
                    if (word != 0L) {
                        empty = false;
                        break;
                    }
            }
        }
        this.emptyState = empty ? EMPTY_YES : EMPTY_NO;
        return empty;
    }

    @SuppressWarnings("unchecked")
    protected void addBlockPalette(ByteBuf byteBuf, RuntimeDataDeserializer<V> deserializer, Supplier<String> locationHint) throws IOException {
        byteBuf.markReaderIndex();
        try (final ByteBufInputStream inputStream = new ByteBufInputStream(byteBuf);
             final NBTInputStream nbtInputStream = NbtUtils.createReaderLE(inputStream)) {
            NbtMap blockTag = (NbtMap) nbtInputStream.readTag();
            final int storedVersion = blockTag.getInt("version");
            if (storedVersion != 0 && storedVersion < NetworkConstants.BLOCK_STATE_VERSION_NO_REVISION) {
                this.legacyStates = true;
            }
            final NbtMapBuilder builder = blockTag.toBuilder();
            builder.remove("version");
            blockTag = builder.build();
            final int blockRuntimeId = HashUtils.fnv1a_32_nbt(blockTag);

            final V unknownState = (V) BlockUnknown.PROPERTIES.getDefaultState();

            V resultingBlockState = unknownState;

            int version;
            if (storedVersion != 0) {
                version = storedVersion;
            } else {
                SemVersion semVersion = SemVersion.fromString(NetworkConstants.DATA_FORMAT_VERSION);
                version = CompoundTagUpdaterContext.makeVersion(semVersion.major(), semVersion.minor(), semVersion.patch());
            }

            boolean isBlockOutdated = false;

            V currentState = deserializer.deserialize(blockRuntimeId);
            if (blockRuntimeId != -2 && Objects.equals(currentState, unknownState)) {
                byteBuf.resetReaderIndex();
                isBlockOutdated = true;
            } else {
                resultingBlockState = currentState;
            }

            if (isBlockOutdated) {
                try (final ByteBufInputStream bufInputStream = new ByteBufInputStream(byteBuf);
                     final NBTInputStream input = NbtUtils.createReaderLE(bufInputStream)) {
                    NbtMap oldBlockNbt = (NbtMap) input.readTag();
                    NbtMap newNbtMap = BlockStateUpdaters.updateBlockState(oldBlockNbt, version);
                    final TreeMap<String, Object> states = new TreeMap<>(newNbtMap.getCompound("states"));
                    final NbtMap newBlockNbt = NbtMap.builder()
                            .putString("name", newNbtMap.getString("name"))
                            .putCompound("states", NbtMap.fromMap(states))
                            .build();

                    int hash = HashUtils.fnv1a_32_nbt(newBlockNbt);

                    resultingBlockState = deserializer.deserialize(hash);

                    if (resultingBlockState == null || Objects.equals(resultingBlockState, unknownState)) {
                        final NbtMap preservedTag = newBlockNbt.toBuilder()
                                .putInt("version", version)
                                .build();
                        resultingBlockState = (V) BlockState.makeUnknownBlockState(hash, preservedTag);

                        if (log.isDebugEnabled()) {
                            final String name = newBlockNbt.getString("name");
                            if (!name.isEmpty()) {
                                final String location = locationHint != null ? locationHint.get() : "<unknown>";
                                log.debug("Block state did not resolve after updating; preserved as unknown. name: '{}', hash: {}, location: {}, originalState: {}, updatedState: {}",
                                    name, hash, location, oldBlockNbt, newBlockNbt);
                            }
                        }
                    }
                }
            }

            if (resultingBlockState instanceof BlockState bs && bs.getIdentifier().equals(BlockID.UNKNOWN)) {
                boolean replaceWithUnknown = Server.getInstance().getSettings().baseSettings().saveUnknownBlock();
                if (replaceWithUnknown) {
                    this.addToPalette(resultingBlockState);
                }
            } else if (resultingBlockState != null) {
                this.addToPalette(resultingBlockState);
            }
        }
    }


    protected BitArrayVersion readBitArrayVersion(ByteBuf byteBuf) {
        short header = byteBuf.readUnsignedByte();
        return Palette.getVersionFromPaletteHeader(header);
    }

    protected void readWords(ByteBuf byteBuf, BitArrayVersion version) {
        final int wordCount = version.getWordsForSize(ChunkSection.SIZE);
        final int[] words = new int[wordCount];
        for (int i = 0; i < wordCount; i++) words[i] = byteBuf.readIntLE();

        this.bitArray = isAllZero(words) && version != BitArrayVersion.V0 ? new ZeroBitArray(version, ChunkSection.SIZE) : version.createArray(ChunkSection.SIZE, words);
        this.clearPalette();
    }

    protected void onResize(BitArrayVersion version) {
        final BitArray source = this.bitArray;
        final BitArrayVersion sourceVersion = source.version();
        if (sourceVersion == BitArrayVersion.V0 || source instanceof ZeroBitArray) {
            this.bitArray = createZeroArray(version);
            return;
        }

        final int[] sourceWords = source.words();
        final int[] targetWords = new int[version.getWordsForSize(ChunkSection.SIZE)];
        final int sourceEntriesPerWord = sourceVersion.entriesPerWord;
        final int sourceBits = sourceVersion.bits;
        final int sourceMask = sourceVersion.maxEntryValue;
        final int targetEntriesPerWord = version.entriesPerWord;
        final int targetBits = version.bits;

        int sourceIndex = 0;
        int targetWordIndex = 0;
        int targetEntryIndex = 0;

        for (int sourceWord : sourceWords) {
            int entries = Math.min(sourceEntriesPerWord, ChunkSection.SIZE - sourceIndex);
            for (int sourceEntryIndex = 0; sourceEntryIndex < entries; sourceEntryIndex++, sourceIndex++) {
                int value = sourceWord >>> (sourceEntryIndex * sourceBits) & sourceMask;
                targetWords[targetWordIndex] |= value << (targetEntryIndex * targetBits);

                if (++targetEntryIndex == targetEntriesPerWord) {
                    targetEntryIndex = 0;
                    targetWordIndex++;
                }
            }
        }

        this.bitArray = version.createArray(ChunkSection.SIZE, targetWords);
    }

    public void copyTo(Palette<V> palette) {
        palette.emptyState = this.emptyState;
        palette.bitArray = this.bitArray.copy();
        palette.palette.clear();
        palette.palette.addAll(this.palette);
        palette.rebuildPaletteIndex();
        palette.lastPaletteValue = null;
        palette.lastPaletteIndex = -1;
    }

    protected static boolean hasCopyLastFlag(short header) {
        return (header >> 1) == 0x7F;
    }

    protected static boolean isPersistent(short header) {
        return (header & 1) == 0;
    }

    protected static int getPaletteHeader(BitArrayVersion version, boolean runtime) {
        return (version.bits << 1) | (runtime ? 1 : 0);
    }

    protected static BitArrayVersion getVersionFromPaletteHeader(short header) {
        return BitArrayVersion.get(header >> 1, true);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Palette<?> palette1)) return false;
        return Objects.equals(palette, palette1.palette) && sameEntries(bitArray, palette1.bitArray);
    }

    @Override
    public int hashCode() {
        int wordsHash = 0;
        if (!(bitArray instanceof ZeroBitArray)) {
            for (int word : bitArray.words()) {
                wordsHash = 31 * wordsHash + word;
            }
        }
        int hash = 31 * palette.hashCode() + bitArray.version().hashCode();
        hash = 31 * hash + bitArray.size();
        return 31 * hash + wordsHash;
    }

    private static boolean sameEntries(BitArray first, BitArray second) {
        if (first == second) return true;
        if (first == null || second == null) return false;
        if (first.version() != second.version() || first.size() != second.size()) return false;
        if (first instanceof ZeroBitArray) {
            return second instanceof ZeroBitArray || isAllZero(second.words());
        }
        if (second instanceof ZeroBitArray) return isAllZero(first.words());
        return first.equals(second);
    }

    private static boolean isAllZero(int[] words) {
        for (int word : words) {
            if (word != 0) {
                return false;
            }
        }
        return true;
    }
}
