package org.powernukkitx.network.compression;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelPromise;
import io.netty.handler.codec.DecoderException;
import org.cloudburstmc.protocol.bedrock.data.CompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.data.PacketCompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.netty.BedrockBatchWrapper;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.CompressionCodec;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.CompressionStrategy;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.BatchCompression;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.NoopCompression;

import java.util.List;

/** Owns both stream contexts for one peer, including all its sub-clients. Never sharable. */
final class ZstdCompressionCodec extends CompressionCodec {
    private final ZstdCompression compression;
    private final int maxDecompressedBytes;
    private final int threshold;
    private ChannelFutureListener writeListener;

    ZstdCompressionCodec(ZstdCompression compression, int threshold, int maxDecompressedBytes) {
        super(strategy(compression, threshold), true);
        this.compression = compression;
        this.threshold = threshold;
        this.maxDecompressedBytes = maxDecompressedBytes;
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) throws Exception {
        this.writeListener = future -> {
            if (!future.isSuccess()) this.fail(ctx);
        };
        super.handlerAdded(ctx);
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        ChannelPromise tracked = promise.unvoid();
        tracked.addListener(this.writeListener);
        super.write(ctx, msg, tracked);
    }

    private static CompressionStrategy strategy(ZstdCompression compression, int threshold) {
        return new CompressionStrategy() {
            private final NoopCompression none = new NoopCompression();

            @Override
            public BatchCompression getCompression(BedrockBatchWrapper wrapper) {
                return wrapper.getUncompressed().readableBytes() < threshold ? this.none : compression;
            }

            @Override
            public BatchCompression getCompression(CompressionAlgorithm algorithm) {
                if (algorithm == ZstdCompression.ALGORITHM) return compression;
                if (algorithm == PacketCompressionAlgorithm.NONE) return this.none;
                throw new DecoderException("Compression algorithm does not match the negotiated Zstandard stream");
            }

            @Override
            public BatchCompression getDefaultCompression() {
                return compression;
            }
        };
    }

    @Override
    protected void encode(ChannelHandlerContext ctx, BedrockBatchWrapper msg, List<Object> out) throws Exception {
        try {
            if (msg.getUncompressed() == null) {
                throw new IllegalArgumentException("Zstandard batches require uncompressed bytes; stream output cannot be reused");
            }
            BedrockBatchWrapper batch = BedrockBatchWrapper.newInstance(null, msg.getUncompressed().retain());
            try {
                batch.getFlags().addAll(msg.getFlags());
                for (var packet : msg.getPackets()) batch.addPacket(packet.retain());
                ByteBuf raw = batch.getUncompressed();
                ByteBuf compressed;
                if (raw.readableBytes() < this.threshold) {
                    compressed = ctx.alloc().ioBuffer(1 + raw.readableBytes());
                    batch.setCompressed(compressed, PacketCompressionAlgorithm.NONE);
                    compressed.writeByte(0xff).writeBytes(raw, raw.readerIndex(), raw.readableBytes());
                } else {
                    compressed = this.compression.encode(ctx, raw, true);
                    batch.setCompressed(compressed, ZstdCompression.ALGORITHM);
                    MeasuredCompression.record(raw.readableBytes(), compressed.readableBytes() - 1);
                }
                out.add(batch.retain());
            } finally {
                batch.release();
            }
        } catch (Exception | Error e) {
            this.fail(ctx);
            throw e;
        }
    }

    @Override
    protected void decode(ChannelHandlerContext ctx, BedrockBatchWrapper msg, List<Object> out) throws Exception {
        try {
            ByteBuf compressed = msg.getCompressed();
            if (compressed == null || compressed.readableBytes() < 2) throw new DecoderException("Empty compressed batch");
            int header = compressed.getUnsignedByte(compressed.readerIndex());
            if (header != ZstdCompression.HEADER && header != 0xff) {
                throw new DecoderException("Compression algorithm does not match the negotiated Zstandard stream");
            }
            if (header == 0xff && compressed.readableBytes() - 1 > this.maxDecompressedBytes) {
                throw new DecoderException("Uncompressed batch exceeds the decompression limit");
            }
            super.decode(ctx, msg, out);
        } catch (Exception | Error e) {
            this.fail(ctx);
            throw e;
        }
    }

    @Override
    protected byte getCompressionHeader0(CompressionAlgorithm algorithm) {
        return algorithm == ZstdCompression.ALGORITHM ? (byte) ZstdCompression.HEADER : -1;
    }

    @Override
    protected CompressionAlgorithm getCompressionAlgorithm0(byte header) {
        return header == ZstdCompression.HEADER ? ZstdCompression.ALGORITHM : null;
    }

    private void fail(ChannelHandlerContext ctx) {
        try {
            this.compression.close();
        } finally {
            ctx.close();
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) throws Exception {
        this.fail(ctx);
        ctx.fireExceptionCaught(cause);
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) throws Exception {
        try {
            this.compression.close();
        } finally {
            super.channelInactive(ctx);
        }
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) throws Exception {
        try {
            this.compression.close();
        } finally {
            super.handlerRemoved(ctx);
        }
    }
}
