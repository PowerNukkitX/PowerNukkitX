package org.powernukkitx.network.compression;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import org.cloudburstmc.netty.channel.raknet.RakReliability;
import org.cloudburstmc.netty.channel.raknet.packet.RakMessage;
import org.cloudburstmc.netty.channel.nethernet.NetherNetPacket;
import org.cloudburstmc.protocol.bedrock.netty.BedrockBatchWrapper;
import org.cloudburstmc.protocol.bedrock.netty.codec.FrameIdCodec;
import org.cloudburstmc.protocol.bedrock.netty.codec.encryption.BedrockEncryptionEncoder;
import org.cloudburstmc.protocol.bedrock.netty.codec.encryption.BedrockEncryptionDecoder;
import org.cloudburstmc.protocol.bedrock.util.EncryptionUtils;
import org.junit.jupiter.api.Test;
import org.powernukkitx.network.nethernet.NetherNetFrameCodec;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class ZstdCompressionCodecTest {
    private static EmbeddedChannel channel(int threshold, int limit) {
        return new EmbeddedChannel(new ZstdCompressionCodec(new ZstdCompression(limit), threshold, limit));
    }

    private static BedrockBatchWrapper batch(byte[] input) {
        return BedrockBatchWrapper.newInstance(null, Unpooled.wrappedBuffer(input));
    }

    private static byte[] transfer(EmbeddedChannel sender, EmbeddedChannel receiver, byte[] input, int header) {
        assertTrue(sender.writeOutbound(batch(input)));
        BedrockBatchWrapper encoded = sender.readOutbound();
        byte[] wire;
        try {
            ByteBuf payload = encoded.getCompressed();
            assertEquals(header, payload.getUnsignedByte(payload.readerIndex()));
            wire = ByteBufUtil.getBytes(payload);
            assertTrue(receiver.writeInbound(BedrockBatchWrapper.newInstance(payload.retainedSlice(), null)));
        } finally {
            encoded.release();
        }
        BedrockBatchWrapper decoded = receiver.readInbound();
        try {
            assertArrayEquals(input, ByteBufUtil.getBytes(decoded.getUncompressed()));
        } finally {
            decoded.release();
        }
        return wire;
    }

    @Test
    void thresholdDoesNotAdvanceTheStreamAndBothDirectionsAreIndependent() {
        EmbeddedChannel first = channel(64, 100_000);
        EmbeddedChannel second = channel(64, 100_000);
        try {
            byte[] data = ZstdCompressionTest.random(16_384);
            transfer(first, second, new byte[63], 0xff);
            transfer(first, second, new byte[64], 2);
            transfer(first, second, data, 2);
            transfer(second, first, ZstdCompressionTest.random(7000), 2);
            transfer(first, second, new byte[]{1, 2, 3}, 0xff);
            byte[] next = transfer(first, second, data, 2);
            assertTrue(next.length < 100, "history survives an uncompressed batch");
            transfer(second, first, ZstdCompressionTest.random(7000), 2);
        } finally {
            first.finishAndReleaseAll();
            second.finishAndReleaseAll();
        }
    }

    @Test
    void cachedCompressedBytesAreNeverSharedAcrossPeers() {
        EmbeddedChannel first = channel(1, 100_000);
        EmbeddedChannel second = channel(1, 100_000);
        EmbeddedChannel firstReceiver = channel(1, 100_000);
        EmbeddedChannel secondReceiver = channel(1, 100_000);
        byte[] data = ZstdCompressionTest.random(16_384);
        BedrockBatchWrapper shared = batch(data);
        ByteBuf cached = Unpooled.wrappedBuffer(new byte[]{2, 99, 99});
        shared.setCompressed(cached, ZstdCompression.ALGORITHM);
        try {
            transfer(first, firstReceiver, data, 2);
            assertTrue(first.writeOutbound(shared.retain()));
            assertTrue(second.writeOutbound(shared.retain()));
            for (EmbeddedChannel[] pair : new EmbeddedChannel[][]{{first, firstReceiver}, {second, secondReceiver}}) {
                BedrockBatchWrapper encoded = pair[0].readOutbound();
                try {
                    assertTrue(pair[1].writeInbound(BedrockBatchWrapper.newInstance(encoded.getCompressed().retainedSlice(), null)));
                } finally {
                    encoded.release();
                }
                BedrockBatchWrapper decoded = pair[1].readInbound();
                try {
                    assertArrayEquals(data, ByteBufUtil.getBytes(decoded.getUncompressed()));
                } finally {
                    decoded.release();
                }
            }
            assertSame(cached, shared.getCompressed());
        } finally {
            shared.release();
            first.finishAndReleaseAll();
            second.finishAndReleaseAll();
            firstReceiver.finishAndReleaseAll();
            secondReceiver.finishAndReleaseAll();
        }
        assertEquals(0, cached.refCnt());
    }

    @Test
    void rejectsCompressedOnlyOutboundBatchesAndReleasesThem() {
        EmbeddedChannel channel = channel(1, 100_000);
        ByteBuf payload = Unpooled.wrappedBuffer(new byte[]{2, 1, 2, 3});
        try {
            assertThrows(RuntimeException.class, () -> channel.writeOutbound(BedrockBatchWrapper.newInstance(payload, null)));
            assertFalse(channel.isActive());
            assertNull(channel.readOutbound());
            assertEquals(0, payload.refCnt());
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    @Test
    void rejectsUnknownOrUnnegotiatedAlgorithmsAndMalformedStreams() {
        for (byte[] bytes : new byte[][]{{}, {0}, {1}, {3}, {2}, {2, 42, 42}, {(byte) 0xff, 1, 2, 3, 4, 5}}) {
            EmbeddedChannel channel = channel(1, 4);
            ByteBuf payload = Unpooled.wrappedBuffer(bytes);
            try {
                assertThrows(RuntimeException.class, () -> channel.writeInbound(BedrockBatchWrapper.newInstance(payload, null)));
                assertFalse(channel.isActive());
                assertNull(channel.readInbound());
                assertEquals(bytes.length == 0 ? 1 : 0, payload.refCnt());
            } finally {
                channel.finishAndReleaseAll();
            }
        }
    }

    @Test
    void decompressionFailureClosesBothContexts() {
        EmbeddedChannel sender = channel(1, 100_000);
        EmbeddedChannel receiver = channel(1, 128);
        ZstdCompression compression = (ZstdCompression) receiver.pipeline().get(ZstdCompressionCodec.class).getStrategy().getDefaultCompression();
        try {
            transfer(receiver, sender, new byte[10], 2);
            assertTrue(sender.writeOutbound(batch(new byte[129])));
            BedrockBatchWrapper output = sender.readOutbound();
            try {
                assertThrows(RuntimeException.class, () -> receiver.writeInbound(
                    BedrockBatchWrapper.newInstance(output.getCompressed().retainedSlice(), null)));
            } finally {
                output.release();
            }
            assertFalse(receiver.isActive());
            assertTrue(compressionClosed(compression));
        } finally {
            sender.finishAndReleaseAll();
            receiver.finishAndReleaseAll();
        }
    }

    private static boolean compressionClosed(ZstdCompression compression) {
        ByteBuf input = Unpooled.wrappedBuffer(new byte[]{1});
        EmbeddedChannel contextChannel = new EmbeddedChannel(new ChannelInboundHandlerAdapter());
        try {
            assertThrows(IllegalStateException.class, () -> compression.encode(contextChannel.pipeline().firstContext(), input));
            return true;
        } finally {
            input.release();
            contextChannel.finishAndReleaseAll();
        }
    }

    @Test
    void handlerRemovalClosesNativeContexts() {
        EmbeddedChannel sender = channel(1, 100_000);
        EmbeddedChannel receiver = channel(1, 100_000);
        ZstdCompressionCodec codec = sender.pipeline().get(ZstdCompressionCodec.class);
        try {
            transfer(sender, receiver, new byte[1000], 2);
            transfer(receiver, sender, new byte[1000], 2);
            sender.pipeline().remove(codec);
            assertTrue(compressionClosed((ZstdCompression) codec.getStrategy().getDefaultCompression()));
        } finally {
            sender.finishAndReleaseAll();
            receiver.finishAndReleaseAll();
        }
    }

    @Test
    void worksAboveNetherNetFramingWithoutRakNetHeader() {
        EmbeddedChannel sender = new EmbeddedChannel(NetherNetFrameCodec.INSTANCE,
            new ZstdCompressionCodec(new ZstdCompression(100_000), 32, 100_000));
        EmbeddedChannel receiver = new EmbeddedChannel(NetherNetFrameCodec.INSTANCE,
            new ZstdCompressionCodec(new ZstdCompression(100_000), 32, 100_000));
        try {
            for (int size : new int[]{31, 32, 1000, 31, 1000}) {
                byte[] input = ZstdCompressionTest.random(size);
                assertTrue(sender.writeOutbound(batch(input)));
                ByteBuf payload = sender.readOutbound();
                assertEquals(size < 32 ? 255 : 2, payload.getUnsignedByte(payload.readerIndex()));
                assertTrue(receiver.writeInbound(payload));
                BedrockBatchWrapper decoded = receiver.readInbound();
                try {
                    assertArrayEquals(input, ByteBufUtil.getBytes(decoded.getUncompressed()));
                } finally {
                    decoded.release();
                }
            }
        } finally {
            sender.finishAndReleaseAll();
            receiver.finishAndReleaseAll();
        }
    }

    @Test
    void rakNetGuardRejectsUnorderedMessagesAndReleasesThem() {
        for (RakReliability reliability : new RakReliability[]{RakReliability.UNRELIABLE, RakReliability.RELIABLE}) {
            EmbeddedChannel channel = new EmbeddedChannel(new ZstdRakNetGuard());
            ByteBuf payload = Unpooled.wrappedBuffer(new byte[]{(byte) 0xfe, 2});
            try {
                assertFalse(channel.writeInbound(new RakMessage(payload, reliability)));
                assertFalse(channel.isActive());
                assertEquals(0, payload.refCnt());
            } finally {
                channel.finishAndReleaseAll();
            }
        }
    }

    @Test
    void rawBatchesShareTheDecompressionLimitAndDoNotCreateContexts() {
        EmbeddedChannel sender = channel(1000, 100_000);
        EmbeddedChannel receiver = channel(1000, 16);
        try {
            transfer(sender, receiver, new byte[16], 255);
            assertTrue(sender.writeOutbound(batch(new byte[17])));
            BedrockBatchWrapper encoded = sender.readOutbound();
            try {
                assertThrows(RuntimeException.class, () -> receiver.writeInbound(
                    BedrockBatchWrapper.newInstance(encoded.getCompressed().retainedSlice(), null)));
                assertFalse(receiver.isActive());
            } finally {
                encoded.release();
            }
        } finally {
            sender.finishAndReleaseAll();
            receiver.finishAndReleaseAll();
        }
    }

    @Test
    void zstdStillContributesToTheSharedBandwidthMeasurement() {
        EmbeddedChannel sender = channel(64, 100_000);
        EmbeddedChannel receiver = channel(64, 100_000);
        try {
            MeasuredCompression.sampleRatio();
            byte[] compressed = transfer(sender, receiver, new byte[10_000], 2);
            transfer(sender, receiver, new byte[63], 255);
            assertEquals((compressed.length - 1) / 10_000d, MeasuredCompression.sampleRatio(), 1e-9);
        } finally {
            sender.finishAndReleaseAll();
            receiver.finishAndReleaseAll();
        }
    }

    @Test
    void asynchronousTransportFailureClosesTheStreamEvenForVoidPromises() {
        ChannelPromise[] pending = new ChannelPromise[1];
        ZstdCompression compression = new ZstdCompression(100_000);
        EmbeddedChannel channel = new EmbeddedChannel(new ChannelOutboundHandlerAdapter() {
            @Override
            public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
                ReferenceCountUtil.release(msg);
                pending[0] = promise;
            }
        }, new ZstdCompressionCodec(compression, 1, 100_000));
        try {
            channel.writeAndFlush(batch(new byte[100]), channel.voidPromise());
            assertNotNull(pending[0]);
            assertFalse(pending[0].isVoid());
            pending[0].setFailure(new IOException("Simulated transport failure"));
            channel.runPendingTasks();
            assertThrows(IOException.class, channel::checkException);
            assertFalse(channel.isActive());
            assertTrue(compressionClosed(compression));
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    @Test
    void continuousCompressionWorksWithRakNetFramingAndEncryption() {
        SecretKey key = new SecretKeySpec(ZstdCompressionTest.random(32), "AES");
        EmbeddedChannel sender = encryptedChannel(key);
        EmbeddedChannel receiver = encryptedChannel(key);
        try {
            for (int size : new int[]{16_384, 10, 16_384, 10, 16_384}) {
                byte[] input = ZstdCompressionTest.random(size);
                assertTrue(sender.writeOutbound(batch(input)));
                ByteBuf payload = sender.readOutbound();
                assertEquals(0xfe, payload.getUnsignedByte(payload.readerIndex()));
                assertTrue(receiver.writeInbound(new RakMessage(payload, RakReliability.RELIABLE_ORDERED)));
                BedrockBatchWrapper decoded = receiver.readInbound();
                try {
                    assertArrayEquals(input, ByteBufUtil.getBytes(decoded.getUncompressed()));
                } finally {
                    decoded.release();
                }
            }
        } finally {
            sender.finishAndReleaseAll();
            receiver.finishAndReleaseAll();
        }
    }

    private static EmbeddedChannel encryptedChannel(SecretKey key) {
        return new EmbeddedChannel(new ZstdRakNetGuard(),
            new FrameIdCodec(0xfe),
            new BedrockEncryptionEncoder(key, EncryptionUtils.createCipher(true, true, key)),
            new BedrockEncryptionDecoder(key, EncryptionUtils.createCipher(true, false, key)),
            new ZstdCompressionCodec(new ZstdCompression(100_000), 64, 100_000));
    }

    @Test
    void netherNetRejectsUnreliableDeliveryBeforeItCanChangeTheStream() {
        EmbeddedChannel sender = channel(1, 100_000);
        EmbeddedChannel receiver = new EmbeddedChannel(new ZstdNetherNetGuard(), NetherNetFrameCodec.INSTANCE,
            new ZstdCompressionCodec(new ZstdCompression(100_000), 1, 100_000));
        try {
            for (boolean reliable : new boolean[]{true, false}) {
                assertTrue(sender.writeOutbound(batch(new byte[100])));
                BedrockBatchWrapper encoded = sender.readOutbound();
                ByteBuf payload = encoded.getCompressed().retainedSlice();
                encoded.release();
                receiver.pipeline().fireUserEventTriggered(reliable ? NetherNetPacket.Delivery.RELIABLE : NetherNetPacket.Delivery.UNRELIABLE);
                assertEquals(reliable, receiver.writeInbound(payload));
                if (reliable) {
                    BedrockBatchWrapper decoded = receiver.readInbound();
                    decoded.release();
                } else {
                    assertFalse(receiver.isActive());
                    assertEquals(0, payload.refCnt());
                }
            }
        } finally {
            sender.finishAndReleaseAll();
            receiver.finishAndReleaseAll();
        }
    }
}
