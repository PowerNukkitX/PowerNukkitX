package org.powernukkitx.network.compression;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.cloudburstmc.protocol.bedrock.BedrockPeer;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.data.PacketCompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.netty.BedrockBatchWrapper;
import org.cloudburstmc.protocol.bedrock.netty.BedrockPacketWrapper;
import org.cloudburstmc.protocol.bedrock.netty.codec.batch.BedrockBatchEncoder;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.CompressionCodec;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.NoopCompression;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.SimpleCompressionStrategy;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.BedrockPacketCodec;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.BedrockPacketCodec_v3;
import org.cloudburstmc.protocol.bedrock.packet.NetworkSettingsPacket;
import org.cloudburstmc.protocol.bedrock.packet.PlayStatusPacket;
import org.cloudburstmc.protocol.common.util.VarInts;
import org.junit.jupiter.api.Test;
import org.powernukkitx.config.category.NetworkSettings;
import org.powernukkitx.network.FlatBatchEncoder;
import org.powernukkitx.network.NetworkConstants;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ZstdNegotiationTest {
    private static BedrockServerSession session(EmbeddedChannel channel, int protocol) {
        BedrockCodec codec = NetworkConstants.CODEC.toBuilder().protocolVersion(protocol).build();
        BedrockPacketCodec packetCodec = new BedrockPacketCodec_v3();
        packetCodec.setCodec(codec);
        channel.pipeline()
            .addLast(CompressionCodec.NAME, new CompressionCodec(new SimpleCompressionStrategy(new NoopCompression()), false))
            .addLast(BedrockBatchEncoder.NAME, new FlatBatchEncoder())
            .addLast(BedrockPacketCodec.NAME, packetCodec);
        BedrockPeer peer = mock(BedrockPeer.class);
        when(peer.getChannel()).thenReturn(channel);
        when(peer.getCodec()).thenReturn(codec);
        doAnswer(call -> {
            channel.pipeline().replace(CompressionCodec.NAME, CompressionCodec.NAME,
                new CompressionCodec(call.getArgument(0), protocol >= 649));
            return null;
        }).when(peer).setCompression(any(org.cloudburstmc.protocol.bedrock.netty.codec.compression.CompressionStrategy.class));
        BedrockServerSession session = mock(BedrockServerSession.class);
        when(session.getPeer()).thenReturn(peer);
        doAnswer(call -> {
            channel.writeAndFlush(BedrockPacketWrapper.create(0, 0, 0, call.getArgument(0), null));
            return null;
        }).when(session).sendPacketImmediately(any());
        return session;
    }

    @Test
    void settingsAreUncompressedAndAdvertiseTwoBeforeTheStreamStarts() {
        EmbeddedChannel channel = new EmbeddedChannel();
        BedrockServerSession session = session(channel, 2272);
        NetworkSettings settings = new NetworkSettings().compressionThreshold(512);
        try {
            var helper = channel.pipeline().get(BedrockPacketCodec.class).getHelper();
            NetworkCompression.configure(session, settings);
            assertInstanceOf(ZstdCompressionCodec.class, channel.pipeline().get(CompressionCodec.NAME));
            assertSame(helper, channel.pipeline().get(BedrockPacketCodec.class).getHelper(), "keep session-specific codec helper state");
            assertNull(channel.pipeline().get(ZstdNetworkSettingsEncoder.NAME));
            BedrockBatchWrapper announcement = channel.readOutbound();
            try {
                ByteBuf payload = announcement.getCompressed().duplicate();
                int length = VarInts.readUnsignedInt(payload);
                int packetId = VarInts.readUnsignedInt(payload);
                assertEquals(NetworkConstants.CODEC.getPacketDefinition(NetworkSettingsPacket.class).getId(), packetId);
                assertEquals(512, payload.readUnsignedShortLE());
                assertEquals(2, payload.readUnsignedShortLE());
                assertEquals(length, announcement.getCompressed().readableBytes() - 1);
            } finally {
                announcement.release();
            }
            PlayStatusPacket packet = new PlayStatusPacket();
            packet.setStatus(org.cloudburstmc.protocol.bedrock.data.PlayStatus.LOGIN_SUCCESS);
            channel.writeAndFlush(BedrockPacketWrapper.create(0, 0, 0, packet, null));
            BedrockBatchWrapper next = channel.readOutbound();
            try {
                assertEquals(0xff, next.getCompressed().getUnsignedByte(0), "small batches do not enter the stream");
            } finally {
                next.release();
            }
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    @Test
    void olderProtocolsKeepTheirConfiguredAlgorithm() {
        for (int protocol : new int[]{648, 649, 2259, 2269, 2271}) {
            EmbeddedChannel channel = new EmbeddedChannel();
            BedrockServerSession session = session(channel, protocol);
            try {
                NetworkCompression.configure(session, new NetworkSettings().snappy(true).compressionThreshold(1));
                assertFalse(channel.pipeline().get(CompressionCodec.NAME) instanceof ZstdCompressionCodec);
                var argument = org.mockito.ArgumentCaptor.forClass(NetworkSettingsPacket.class);
                verify(session).sendPacketImmediately(argument.capture());
                assertEquals(PacketCompressionAlgorithm.SNAPPY, argument.getValue().getCompressionAlgorithm());
                assertEquals(1, argument.getValue().getCompressionThreshold());
            } finally {
                channel.finishAndReleaseAll();
            }
        }
    }

    @Test
    void disabledZstdUsesTheLegacySettingOnNewProtocols() {
        EmbeddedChannel channel = new EmbeddedChannel();
        BedrockServerSession session = session(channel, 2272);
        try {
            NetworkCompression.configure(session, new NetworkSettings().zstd(false).snappy(true));
            assertFalse(channel.pipeline().get(CompressionCodec.NAME) instanceof ZstdCompressionCodec);
            var argument = org.mockito.ArgumentCaptor.forClass(NetworkSettingsPacket.class);
            verify(session).sendPacketImmediately(argument.capture());
            assertEquals(PacketCompressionAlgorithm.SNAPPY, argument.getValue().getCompressionAlgorithm());
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    @Test
    void thresholdIsClampedToTheWireRangeAndRenegotiationIsRejected() {
        for (int threshold : new int[]{-1, 0, 1, 65535, 100_000}) {
            EmbeddedChannel channel = new EmbeddedChannel();
            BedrockServerSession session = session(channel, 2272);
            try {
                NetworkSettings settings = new NetworkSettings().compressionThreshold(threshold);
                NetworkCompression.configure(session, settings);
                var argument = org.mockito.ArgumentCaptor.forClass(NetworkSettingsPacket.class);
                verify(session).sendPacketImmediately(argument.capture());
                assertEquals(Math.clamp(threshold, 1, 65535), argument.getValue().getCompressionThreshold());
                assertThrows(IllegalStateException.class, () -> NetworkCompression.configure(session, settings));
            } finally {
                channel.finishAndReleaseAll();
            }
        }
    }

    @Test
    void byteAdapterPreservesTheExistingSettingsLayout() {
        EmbeddedChannel channel = new EmbeddedChannel();
        BedrockPacketCodec packetCodec = new BedrockPacketCodec_v3();
        packetCodec.setCodec(NetworkConstants.CODEC);
        channel.pipeline().addLast(BedrockPacketCodec.NAME, packetCodec)
            .addLast(ZstdNetworkSettingsEncoder.NAME, new ZstdNetworkSettingsEncoder());
        NetworkSettingsPacket settings = new NetworkSettingsPacket();
        settings.setCompressionAlgorithm(PacketCompressionAlgorithm.ZLIB);
        settings.setCompressionThreshold(0x1234);
        settings.setClientThrottleEnabled(true);
        settings.setClientThrottleThreshold(7);
        settings.setClientThrottleScalar(0.75f);
        ByteBuf expected = Unpooled.buffer();
        try {
            NetworkConstants.CODEC.tryEncode(packetCodec.getHelper(), expected, settings);
            expected.setShortLE(2, 2);
            assertTrue(channel.writeOutbound(BedrockPacketWrapper.create(0, 0, 0, settings, null)));
            BedrockPacketWrapper encoded = channel.readOutbound();
            try {
                ByteBuf actual = encoded.getPacketBuffer().duplicate();
                VarInts.readUnsignedInt(actual);
                assertEquals(expected, actual);
            } finally {
                encoded.release();
            }
        } finally {
            expected.release();
            channel.finishAndReleaseAll();
        }
    }

    @Test
    void unavailableNativeLibraryFallsBackBeforeAdvertisingZstd() {
        EmbeddedChannel channel = new EmbeddedChannel();
        BedrockServerSession session = session(channel, 2272);
        try (var nativeLibrary = mockStatic(ZstdCompression.class)) {
            nativeLibrary.when(ZstdCompression::isAvailable).thenReturn(false);
            NetworkCompression.configure(session, new NetworkSettings().snappy(true));
            assertFalse(channel.pipeline().get(CompressionCodec.NAME) instanceof ZstdCompressionCodec);
            var argument = org.mockito.ArgumentCaptor.forClass(NetworkSettingsPacket.class);
            verify(session).sendPacketImmediately(argument.capture());
            assertEquals(PacketCompressionAlgorithm.SNAPPY, argument.getValue().getCompressionAlgorithm());
            assertNull(channel.pipeline().get(ZstdNetworkSettingsEncoder.NAME));
        } finally {
            channel.finishAndReleaseAll();
        }
    }
}
