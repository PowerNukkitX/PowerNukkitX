package org.powernukkitx.network.compression;

import com.github.luben.zstd.Zstd;
import com.github.luben.zstd.ZstdCompressCtx;
import com.github.luben.zstd.ZstdDecompressCtx;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.CompositeByteBuf;
import io.netty.channel.ChannelHandlerContext;
import org.cloudburstmc.protocol.bedrock.data.CompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.data.PacketCompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.BatchCompression;

import java.nio.ByteBuffer;
import java.util.zip.DataFormatException;

/**
 * Zstandard batch compression backed by zstd-jni. Contexts are kept per thread, so an instance is
 * safe to share between channels.
 *
 * @author xRookieFight
 * @since 17/12/2026
 */
public class ZstdCompression implements BatchCompression {

    // same knob the protocol library uses for zlib and snappy
    private static final int MAX_DECOMPRESSED_BYTES = Integer.getInteger("bedrock.maxDecompressedBytes", 1024 * 1024 * 10);
    private static final int MIN_CHUNK = 8192;

    private static final ThreadLocal<ZstdCompressCtx> COMPRESS = ThreadLocal.withInitial(ZstdCompressCtx::new);
    private static final ThreadLocal<ZstdDecompressCtx> DECOMPRESS = ThreadLocal.withInitial(ZstdDecompressCtx::new);

    private int level;

    public ZstdCompression(int level) {
        this.level = level;
    }

    @Override
    public ByteBuf encode(ChannelHandlerContext ctx, ByteBuf msg) throws Exception {
        ByteBuf direct = toDirect(ctx, msg);
        ByteBuf output = ctx.alloc().directBuffer();
        try {
            int length = direct.readableBytes();
            output.ensureWritable((int) Zstd.compressBound(length));

            ZstdCompressCtx compressor = COMPRESS.get();
            compressor.setLevel(this.level);
            // pooled buffers hand back a view of the whole chunk, so the offsets have to come from position
            ByteBuffer dst = output.internalNioBuffer(output.writerIndex(), output.writableBytes());
            ByteBuffer src = direct.internalNioBuffer(direct.readerIndex(), length);
            int written = compressor.compressDirectByteBuffer(dst, dst.position(), dst.remaining(), src, src.position(), length);
            output.writerIndex(output.writerIndex() + written);
            return output.retain();
        } finally {
            output.release();
            if (direct != msg) {
                direct.release();
            }
        }
    }

    @Override
    public ByteBuf decode(ChannelHandlerContext ctx, ByteBuf msg) throws Exception {
        ByteBuf direct = toDirect(ctx, msg);
        ByteBuffer input = direct.internalNioBuffer(direct.readerIndex(), direct.readableBytes());

        long contentSize = Zstd.getFrameContentSize(input);
        if (contentSize > MAX_DECOMPRESSED_BYTES) {
            if (direct != msg) {
                direct.release();
            }
            throw new DataFormatException("Inflated data exceeds maximum size");
        }

        // the frame header may leave the size out, in which case the output grows as it fills
        int initial = contentSize > 0 ? (int) contentSize : Math.max(MIN_CHUNK, direct.readableBytes() * 4);
        ByteBuf output = ctx.alloc().directBuffer(Math.min(initial, MAX_DECOMPRESSED_BYTES), MAX_DECOMPRESSED_BYTES);
        try {
            ZstdDecompressCtx decompressor = DECOMPRESS.get();
            decompressor.reset();
            while (true) {
                if (!output.isWritable()) {
                    if (output.capacity() >= MAX_DECOMPRESSED_BYTES) {
                        throw new DataFormatException("Inflated data exceeds maximum size");
                    }
                    output.ensureWritable(Math.min(output.capacity(), MAX_DECOMPRESSED_BYTES - output.capacity()));
                }

                ByteBuffer dst = output.internalNioBuffer(output.writerIndex(), output.writableBytes());
                int start = dst.position();
                boolean finished = decompressor.decompressDirectByteBufferStream(dst, input);
                output.writerIndex(output.writerIndex() + dst.position() - start);

                if (finished) {
                    return output.retain();
                }
                if (!input.hasRemaining() && output.isWritable()) {
                    throw new DataFormatException("Truncated zstd frame");
                }
            }
        } finally {
            output.release();
            if (direct != msg) {
                direct.release();
            }
        }
    }

    @Override
    public CompressionAlgorithm getAlgorithm() {
        return PacketCompressionAlgorithm.ZSTD;
    }

    @Override
    public void setLevel(int level) {
        this.level = level;
    }

    @Override
    public int getLevel() {
        return this.level;
    }

    private static ByteBuf toDirect(ChannelHandlerContext ctx, ByteBuf msg) {
        if (msg.isDirect() && !(msg instanceof CompositeByteBuf)) {
            return msg;
        }
        ByteBuf direct = ctx.alloc().ioBuffer(msg.readableBytes());
        direct.writeBytes(msg);
        return direct;
    }
}
