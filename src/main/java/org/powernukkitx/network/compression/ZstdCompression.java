package org.powernukkitx.network.compression;

import com.github.luben.zstd.EndDirective;
import com.github.luben.zstd.Zstd;
import com.github.luben.zstd.ZstdCompressCtx;
import com.github.luben.zstd.ZstdDecompressCtx;
import com.github.luben.zstd.util.Native;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.DecoderException;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.protocol.bedrock.data.CompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.BatchCompression;

import java.nio.ByteBuffer;

/**
 * One never-ended frame per direction, confined to its channel's event loop. Contexts are created
 * lazily and owned by {@link ZstdCompressionCodec}, never shared between peers or put in a cache.
 */
@Slf4j
final class ZstdCompression implements BatchCompression, AutoCloseable {
    static final int WINDOW_LOG = 15;
    static final int HEADER = 2;
    static final CompressionAlgorithm ALGORITHM = Algorithm.ZSTD;
    private static final int BUFFER_CHUNK = 8192;
    private static final boolean AVAILABLE = checkAvailable();

    private enum Algorithm implements CompressionAlgorithm { ZSTD }

    private final int maxDecompressedBytes;
    private ZstdCompressCtx encoder;
    private ZstdDecompressCtx decoder;
    private boolean frameStarted;
    private boolean closed;
    private int level = 3;

    ZstdCompression(int maxDecompressedBytes) {
        if (maxDecompressedBytes <= 0 || maxDecompressedBytes == Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Zstandard decompression limit must be between 1 and 2147483646");
        }
        this.maxDecompressedBytes = maxDecompressedBytes;
    }

    static boolean isAvailable() {
        return AVAILABLE;
    }

    private static boolean checkAvailable() {
        try {
            Native.load();
            return true;
        } catch (LinkageError | SecurityException e) {
            log.warn("Zstandard is unavailable on this platform; using the configured legacy compression", e);
            return false;
        }
    }

    @Override
    public ByteBuf encode(ChannelHandlerContext ctx, ByteBuf msg) {
        return this.encode(ctx, msg, false);
    }

    ByteBuf encode(ChannelHandlerContext ctx, ByteBuf msg, boolean prefixed) {
        this.ensureOpen();
        if (this.encoder == null) {
            this.encoder = new ZstdCompressCtx();
            this.encoder.setLevel(this.level).setWindowLog(WINDOW_LOG).setContentSize(false).setWorkers(0);
        }
        int bound = Math.toIntExact(Zstd.compressBound(msg.readableBytes()) + 65);
        ByteBuf output = ctx.alloc().directBuffer(Math.min(bound, BUFFER_CHUNK), bound);
        ByteBuf copy = null;
        try {
            if (prefixed) output.writeByte(HEADER);
            ByteBuffer input;
            if (canUseNioBuffer(msg)) {
                input = msg.nioBuffer();
            } else {
                copy = ctx.alloc().directBuffer(msg.readableBytes());
                copy.writeBytes(msg, msg.readerIndex(), msg.readableBytes());
                input = copy.nioBuffer();
            }
            boolean flushed;
            do {
                if (!output.isWritable()) {
                    output.ensureWritable(Math.min(BUFFER_CHUNK, bound - output.writerIndex()));
                }
                ByteBuffer target = output.nioBuffer(output.writerIndex(), output.writableBytes());
                int previous = input.position();
                flushed = this.encoder.compressByteBufferStream(target, input, EndDirective.FLUSH);
                output.writerIndex(output.writerIndex() + target.position());
                if (!flushed && previous == input.position() && target.position() == 0) {
                    throw new IllegalStateException("Zstandard encoder made no progress");
                }
            } while (!flushed);
            return output.retain();
        } finally {
            if (copy != null) copy.release();
            output.release();
        }
    }

    @Override
    public ByteBuf decode(ChannelHandlerContext ctx, ByteBuf msg) {
        this.ensureOpen();
        long maxCompressedBytes = (long) this.maxDecompressedBytes + this.maxDecompressedBytes / 128 + 1024;
        if (msg.readableBytes() > maxCompressedBytes) {
            throw new DecoderException("Zstandard compressed batch exceeds the limit");
        }
        this.validateBlocks(msg);
        if (this.decoder == null) {
            this.decoder = new ZstdDecompressCtx();
            this.decoder.setLongMax(WINDOW_LOG);
        }
        int capacityLimit = this.maxDecompressedBytes + 1;
        ByteBuf output = ctx.alloc().directBuffer(Math.min(BUFFER_CHUNK, capacityLimit), capacityLimit);
        ByteBuf copy = null;
        try {
            ByteBuffer input;
            if (canUseNioBuffer(msg)) {
                input = msg.nioBuffer();
            } else {
                copy = ctx.alloc().directBuffer(msg.readableBytes());
                copy.writeBytes(msg, msg.readerIndex(), msg.readableBytes());
                input = copy.nioBuffer();
            }
            boolean full;
            do {
                if (!output.isWritable()) {
                    output.ensureWritable(Math.min(BUFFER_CHUNK, capacityLimit - output.writerIndex()));
                }
                ByteBuffer target = output.nioBuffer(output.writerIndex(), output.writableBytes());
                int previous = input.position();
                boolean ended = this.decoder.decompressByteBufferStream(target, input);
                output.writerIndex(output.writerIndex() + target.position());
                if (ended) throw new DecoderException("Bedrock Zstandard frames must never end");
                if (output.readableBytes() > this.maxDecompressedBytes) {
                    throw new DecoderException("Zstandard decompressed batch exceeds the limit");
                }
                full = !target.hasRemaining();
                if (previous == input.position() && target.position() == 0) {
                    if (input.hasRemaining()) throw new DecoderException("Zstandard decoder made no progress");
                    break;
                }
            } while (input.hasRemaining() || full);
            if (!output.isReadable()) throw new DecoderException("Empty Zstandard batch");
            this.frameStarted = true;
            return output.retain();
        } finally {
            if (copy != null) copy.release();
            output.release();
        }
    }

    private static boolean canUseNioBuffer(ByteBuf buffer) {
        return buffer.nioBufferCount() == 1 && (buffer.isDirect() || buffer.hasArray());
    }

    /**
     * The streaming native API accepts partial blocks. Bedrock requires each batch to finish a
     * flush, so reject truncated blocks here instead of carrying their output into the next batch.
     * Only the first batch has a frame header; later batches can refer to the preceding window.
     */
    private void validateBlocks(ByteBuf input) {
        int index = input.readerIndex();
        int end = input.writerIndex();
        if (!this.frameStarted) {
            if (end - index < 6 || input.getIntLE(index) != 0xfd2fb528) {
                throw new DecoderException("Missing Zstandard stream header");
            }
            int descriptor = input.getUnsignedByte(index + 4);
            if ((descriptor & 0x08) != 0) throw new DecoderException("Reserved Zstandard frame flag");
            boolean singleSegment = (descriptor & 0x20) != 0;
            int sizeFlag = descriptor >>> 6;
            int dictionaryFlag = descriptor & 3;
            int dictionaryBytes = dictionaryFlag == 0 ? 0 : 1 << (dictionaryFlag - 1);
            int sizeBytes = sizeFlag == 0 ? (singleSegment ? 1 : 0) : 1 << sizeFlag;
            int headerSize = 5 + (singleSegment ? 0 : 1) + dictionaryBytes + sizeBytes;
            if (end - index < headerSize) throw new DecoderException("Truncated Zstandard frame header");
            long window;
            if (singleSegment) {
                int offset = index + headerSize - sizeBytes;
                window = switch (sizeBytes) {
                    case 1 -> input.getUnsignedByte(offset);
                    case 2 -> input.getUnsignedShortLE(offset) + 256L;
                    case 4 -> input.getUnsignedIntLE(offset);
                    default -> input.getLongLE(offset);
                };
            } else {
                int windowDescriptor = input.getUnsignedByte(index + 5);
                long base = 1L << (10 + (windowDescriptor >>> 3));
                window = base + (base >>> 3) * (windowDescriptor & 7);
            }
            if (window < 0 || window > (1 << WINDOW_LOG)) {
                throw new DecoderException("Zstandard window exceeds 32 KiB");
            }
            index += headerSize;
            if (index == end) throw new DecoderException("Zstandard batch must end at a flushed block");
        }
        while (index < end) {
            if (end - index < 3) throw new DecoderException("Truncated Zstandard block header");
            int header = input.getUnsignedMediumLE(index);
            if ((header & 1) != 0) throw new DecoderException("Bedrock Zstandard frames must never end");
            int type = (header >>> 1) & 3;
            if (type == 3) throw new DecoderException("Reserved Zstandard block type");
            int length = type == 1 ? 1 : header >>> 3;
            index += 3;
            if (length > end - index) throw new DecoderException("Truncated Zstandard block");
            index += length;
        }
        if (!input.isReadable()) throw new DecoderException("Empty Zstandard batch");
    }

    @Override
    public CompressionAlgorithm getAlgorithm() {
        return ALGORITHM;
    }

    @Override
    public void setLevel(int level) {
        if (this.encoder != null) throw new IllegalStateException("Zstandard stream has already started");
        this.level = Math.clamp(level, -5, 22);
    }

    @Override
    public int getLevel() {
        return this.level;
    }

    private void ensureOpen() {
        if (this.closed) throw new IllegalStateException("Zstandard stream is closed");
    }

    @Override
    public void close() {
        if (this.closed) return;
        this.closed = true;
        try {
            if (this.encoder != null) this.encoder.close();
        } finally {
            if (this.decoder != null) this.decoder.close();
        }
    }
}
