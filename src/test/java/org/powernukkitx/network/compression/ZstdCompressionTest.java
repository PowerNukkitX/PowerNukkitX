package org.powernukkitx.network.compression;

import com.github.luben.zstd.EndDirective;
import com.github.luben.zstd.Zstd;
import com.github.luben.zstd.ZstdCompressCtx;
import com.github.luben.zstd.ZstdDecompressCtx;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.DecoderException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class ZstdCompressionTest {
    private final EmbeddedChannel channel = new EmbeddedChannel(new ChannelInboundHandlerAdapter());
    private final ChannelHandlerContext context = this.channel.pipeline().firstContext();
    private final List<ZstdCompression> streams = new ArrayList<>();

    private ZstdCompression stream(int limit) {
        ZstdCompression compression = new ZstdCompression(limit);
        this.streams.add(compression);
        return compression;
    }

    @AfterEach
    void close() {
        this.streams.forEach(ZstdCompression::close);
        this.channel.finishAndReleaseAll();
    }

    static byte[] random(int size) {
        byte[] bytes = new byte[size];
        new Random(9182 + size).nextBytes(bytes);
        return bytes;
    }

    private byte[] encode(ZstdCompression encoder, ByteBuf input) {
        try {
            ByteBuf output = encoder.encode(this.context, input);
            try {
                return ByteBufUtil.getBytes(output);
            } finally {
                output.release();
            }
        } finally {
            input.release();
        }
    }

    private void decode(ZstdCompression decoder, byte[] input, byte[] expected) {
        ByteBuf buffer = Unpooled.wrappedBuffer(input);
        try {
            ByteBuf output = decoder.decode(this.context, buffer);
            try {
                assertArrayEquals(expected, ByteBufUtil.getBytes(output));
                assertEquals(0, buffer.readerIndex(), "decoding must not consume the caller's buffer");
            } finally {
                output.release();
            }
        } finally {
            buffer.release();
        }
    }

    static byte[] referenceEncode(ZstdCompressCtx encoder, byte[] input, EndDirective directive) {
        ByteBuffer source = ByteBuffer.allocateDirect(input.length).put(input).flip();
        ByteBuffer target = ByteBuffer.allocateDirect((int) Zstd.compressBound(input.length) + 128);
        assertTrue(encoder.compressDirectByteBufferStream(target, source, directive));
        assertFalse(source.hasRemaining());
        byte[] result = new byte[target.position()];
        target.flip().get(result);
        return result;
    }

    @Test
    void encoderInteroperatesWithNativeContinuousDecoderAndRetainsHistory() {
        ZstdCompression encoder = this.stream(1 << 20);
        byte[] data = random(16_384);
        try (ZstdDecompressCtx decoder = new ZstdDecompressCtx().setLongMax(15)) {
            int previousSize = Integer.MAX_VALUE;
            for (int batch = 0; batch < 4; batch++) {
                byte[] compressed = this.encode(encoder, Unpooled.wrappedBuffer(data));
                if (batch == 1) assertTrue(compressed.length < previousSize / 8, "the second batch refers to the first");
                previousSize = compressed.length;
                ByteBuffer source = ByteBuffer.allocateDirect(compressed.length).put(compressed).flip();
                ByteBuffer target = ByteBuffer.allocateDirect(data.length + 1);
                assertFalse(decoder.decompressDirectByteBufferStream(target, source), "the frame must remain open");
                assertFalse(source.hasRemaining());
                assertEquals(data.length, target.position());
                byte[] decoded = new byte[data.length];
                target.flip().get(decoded);
                assertArrayEquals(data, decoded);
            }
        }
    }

    @Test
    void decoderInteroperatesWithNativeFlushesAcrossLargeBatches() {
        ZstdCompression decoder = this.stream(500_000);
        try (ZstdCompressCtx encoder = new ZstdCompressCtx().setWindowLog(15).setContentSize(false)) {
            for (int size : new int[]{1, 8192, 32_768, 65_536, 400_000, 32_768}) {
                byte[] data = random(size);
                this.decode(decoder, referenceEncode(encoder, data, EndDirective.FLUSH), data);
            }
        }
    }

    @Test
    void supportsHeapDirectReadOnlyCompositeAndSlicedInput() {
        ZstdCompression encoder = this.stream(100_000);
        ZstdCompression decoder = this.stream(100_000);
        byte[] data = random(20_000);
        List<ByteBuf> buffers = List.of(
            Unpooled.wrappedBuffer(data),
            Unpooled.directBuffer(data.length).writeBytes(data),
            Unpooled.wrappedBuffer(data).asReadOnly(),
            Unpooled.wrappedBuffer(Unpooled.wrappedBuffer(Arrays.copyOfRange(data, 0, 1000)),
                Unpooled.wrappedBuffer(Arrays.copyOfRange(data, 1000, data.length))),
            Unpooled.buffer(data.length + 16).writeLong(0).writeBytes(data).skipBytes(8)
        );
        for (ByteBuf buffer : buffers) this.decode(decoder, this.encode(encoder, buffer), data);
    }

    @Test
    void exactDecompressionLimitSucceedsAndResetsForEachBatch() {
        ZstdCompression encoder = this.stream(10_000);
        ZstdCompression decoder = this.stream(1024);
        byte[] data = new byte[1024];
        for (int i = 0; i < 10; i++) this.decode(decoder, this.encode(encoder, Unpooled.wrappedBuffer(data)), data);
    }

    @Test
    void rejectsExpansionPastLimit() {
        ZstdCompression encoder = this.stream(10_000);
        ZstdCompression decoder = this.stream(1024);
        byte[] compressed = this.encode(encoder, Unpooled.wrappedBuffer(new byte[1025]));
        assertThrows(DecoderException.class, () -> this.decode(decoder, compressed, new byte[0]));
    }

    @Test
    void rejectsOversizedWindowBeforeCreatingNativeDecoder() throws Exception {
        ZstdCompression decoder = this.stream(100_000);
        try (ZstdCompressCtx encoder = new ZstdCompressCtx().setWindowLog(16).setContentSize(false)) {
            byte[] compressed = referenceEncode(encoder, random(80_000), EndDirective.FLUSH);
            DecoderException error = assertThrows(DecoderException.class, () -> this.decode(decoder, compressed, new byte[0]));
            assertTrue(error.getMessage().contains("32 KiB"));
            var field = ZstdCompression.class.getDeclaredField("decoder");
            field.setAccessible(true);
            assertNull(field.get(decoder), "reject a large window before native memory allocation");
        }
    }

    @Test
    void rejectsTruncatedFlushesAndEndedFrames() {
        byte[] data = random(10_000);
        try (ZstdCompressCtx encoder = new ZstdCompressCtx().setWindowLog(15).setContentSize(false)) {
            byte[] compressed = referenceEncode(encoder, data, EndDirective.FLUSH);
            for (int length : new int[]{0, 1, 4, 5, 6, 8, compressed.length - 1}) {
                byte[] truncated = Arrays.copyOf(compressed, length);
                assertThrows(DecoderException.class, () -> this.decode(this.stream(100_000), truncated, new byte[0]));
            }
        }
        try (ZstdCompressCtx encoder = new ZstdCompressCtx().setWindowLog(15).setContentSize(false)) {
            byte[] ended = referenceEncode(encoder, data, EndDirective.END);
            assertThrows(DecoderException.class, () -> this.decode(this.stream(100_000), ended, new byte[0]));
        }
    }

    @Test
    void rejectsResetFramesAndMissingHistory() {
        ZstdCompression encoder = this.stream(100_000);
        ZstdCompression decoder = this.stream(100_000);
        byte[] data = random(16_384);
        this.decode(decoder, this.encode(encoder, Unpooled.wrappedBuffer(data)), data);
        byte[] next = this.encode(encoder, Unpooled.wrappedBuffer(data));
        assertThrows(RuntimeException.class, () -> this.decode(this.stream(100_000), next, data));
        try (ZstdCompressCtx reset = new ZstdCompressCtx().setWindowLog(15).setContentSize(false)) {
            byte[] firstAgain = referenceEncode(reset, data, EndDirective.FLUSH);
            assertThrows(RuntimeException.class, () -> this.decode(decoder, firstAgain, data));
        }
    }

    @Test
    void closeIsIdempotentAndStreamsCannotBeReused() throws Exception {
        ZstdCompression compression = this.stream(100_000);
        byte[] data = random(100);
        this.decode(compression, this.encode(compression, Unpooled.wrappedBuffer(data)), data);
        var encoderField = ZstdCompression.class.getDeclaredField("encoder");
        var decoderField = ZstdCompression.class.getDeclaredField("decoder");
        encoderField.setAccessible(true);
        decoderField.setAccessible(true);
        ZstdCompressCtx nativeEncoder = (ZstdCompressCtx) encoderField.get(compression);
        ZstdDecompressCtx nativeDecoder = (ZstdDecompressCtx) decoderField.get(compression);
        compression.close();
        compression.close();
        assertThrows(IllegalStateException.class, () -> nativeEncoder.compressDirectByteBufferStream(
            ByteBuffer.allocateDirect(64), ByteBuffer.allocateDirect(0), EndDirective.FLUSH));
        assertThrows(IllegalStateException.class, () -> nativeDecoder.decompressDirectByteBufferStream(
            ByteBuffer.allocateDirect(64), ByteBuffer.allocateDirect(0)));
        ByteBuf input = Unpooled.wrappedBuffer(data);
        try {
            assertThrows(IllegalStateException.class, () -> compression.encode(this.context, input));
            assertThrows(IllegalStateException.class, () -> compression.decode(this.context, input));
        } finally {
            input.release();
        }
    }

    @Test
    void singleSegmentContentSizeCannotBypassTheWindowLimit() {
        ByteBuf frame = Unpooled.buffer();
        try {
            frame.writeIntLE(0xfd2fb528).writeByte(0xe0).writeLongLE(65_536).writeMediumLE(8).writeByte(0);
            DecoderException error = assertThrows(DecoderException.class,
                () -> this.stream(100_000).decode(this.context, frame));
            assertTrue(error.getMessage().contains("32 KiB"));
        } finally {
            frame.release();
        }
    }

    @Test
    void largeCompressedInputIsRejectedBeforeAllocation() throws Exception {
        ZstdCompression decoder = this.stream(128);
        ByteBuf input = Unpooled.wrappedBuffer(random(1200));
        try {
            assertThrows(DecoderException.class, () -> decoder.decode(this.context, input));
            var field = ZstdCompression.class.getDeclaredField("decoder");
            field.setAccessible(true);
            assertNull(field.get(decoder));
        } finally {
            input.release();
        }
    }

    @Test
    void ignoresTheUnusedFrameFlagAsRequiredByTheZstdFormat() {
        byte[] data = random(100);
        try (ZstdCompressCtx encoder = new ZstdCompressCtx().setWindowLog(15).setContentSize(false)) {
            byte[] compressed = referenceEncode(encoder, data, EndDirective.FLUSH);
            compressed[4] |= 0x10;
            this.decode(this.stream(1000), compressed, data);
        }
    }
}
