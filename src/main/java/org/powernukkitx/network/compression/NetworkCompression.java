package org.powernukkitx.network.compression;

import org.powernukkitx.Server;
import org.powernukkitx.config.category.NetworkSettings;
import org.powernukkitx.math.NukkitMath;
import org.powernukkitx.network.nethernet.NetherNetFrameCodec;
import org.cloudburstmc.protocol.bedrock.BedrockServerSession;
import org.cloudburstmc.protocol.bedrock.data.PacketCompressionAlgorithm;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.BatchCompression;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.SimpleCompressionStrategy;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.SnappyCompression;
import org.cloudburstmc.protocol.bedrock.netty.codec.compression.CompressionCodec;
import org.cloudburstmc.protocol.bedrock.netty.codec.FrameIdCodec;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.BedrockPacketCodec;
import org.cloudburstmc.protocol.bedrock.packet.NetworkSettingsPacket;
import org.cloudburstmc.protocol.common.util.Zlib;

/**
 * Builds the outbound compression setup for a session from {@code network-settings}.
 * <p>
 * The login handler used to hand the session a bare algorithm, which left the connection on the
 * protocol library's default deflate level and compressed every batch no matter how small. Going
 * through here applies the configured level and threshold instead.
 */
public final class NetworkCompression {

    /**
     * First protocol version that prefixes each batch with its compression algorithm. Below it the
     * algorithm is fixed for the whole connection, so a per-batch threshold cannot be used.
     */
    private static final int PREFIXED_COMPRESSION_PROTOCOL = 649;

    static final int ZSTD_PROTOCOL = 2272;

    /**
     * The {@code zlibProvider} value documented as the hardware-accelerated algorithm.
     */
    private static final int HARDWARE_ACCELERATED_PROVIDER = 3;

    private NetworkCompression() {
    }

    /**
     * The zlib compression {@code network-settings.zlibProvider} selects: libdeflate for
     * {@value #HARDWARE_ACCELERATED_PROVIDER} when it is available on this platform, zlib otherwise.
     */
    static BatchCompression newZlibCompression() {
        final int provider = Server.getInstance().getSettings().networkSettings().zlibProvider();
        return provider == HARDWARE_ACCELERATED_PROVIDER && LibdeflateZlibCompression.isAvailable()
                ? new LibdeflateZlibCompression(Zlib.RAW)
                : new SizedZlibCompression(Zlib.RAW);
    }

    /**
     * Tells the client which algorithm and threshold to use, then switches the session over to the
     * same setup. The settings packet has to go out under the previous compression, so the order of
     * the two halves matters.
     * Configuration and stream access run on the peer's event loop. Earlier protocols retain
     * their configured Zlib/Snappy compression; Zstandard is only selected from protocol 2272.
     *
     * @param session primary session whose peer owns the compression state
     */
    public static void configure(BedrockServerSession session) {
        configure(session, Server.getInstance().getSettings().networkSettings());
    }

    static void configure(BedrockServerSession session, NetworkSettings settings) {
        var channel = session.getPeer().getChannel();
        if (!channel.eventLoop().inEventLoop()) {
            channel.eventLoop().execute(() -> configure(session, settings));
            return;
        }
        if (!channel.isActive()) return;
        if (settings.zstd() && session.getPeer().getCodec().getProtocolVersion() >= ZSTD_PROTOCOL
            && ZstdCompression.isAvailable()) {
            configureZstd(session, settings);
            return;
        }
        boolean snappy = settings.snappy();
        PacketCompressionAlgorithm algorithm = snappy
                ? PacketCompressionAlgorithm.SNAPPY
                : PacketCompressionAlgorithm.ZLIB;

        BatchCompression compression = new MeasuredCompression(snappy ? new SnappyCompression() : newZlibCompression());
        compression.setLevel(NukkitMath.clamp(settings.compressionLevel(), 0, 9));

        int threshold = settings.compressionThreshold();
        if (threshold > 1 && session.getPeer().getCodec().getProtocolVersion() < PREFIXED_COMPRESSION_PROTOCOL) {
            threshold = 1;
        }

        NetworkSettingsPacket packet = new NetworkSettingsPacket();
        packet.setCompressionAlgorithm(algorithm);
        packet.setCompressionThreshold(threshold);
        session.sendPacketImmediately(packet);

        session.getPeer().setCompression(threshold > 1
                ? new ThresholdCompressionStrategy(compression, threshold)
                : new SimpleCompressionStrategy(compression));
    }

    private static void configureZstd(BedrockServerSession session, NetworkSettings settings) {
        var pipeline = session.getPeer().getChannel().pipeline();
        if (pipeline.get(ZstdCompressionCodec.class) != null) {
            throw new IllegalStateException("Zstandard compression has already been negotiated");
        }
        int threshold = NukkitMath.clamp(settings.compressionThreshold(), 1, 65535);
        int maxDecompressedBytes = Math.min(settings.maxDecompressSize(),
            Integer.getInteger("bedrock.maxDecompressedBytes", 10 * 1024 * 1024));
        ZstdCompression compression = new ZstdCompression(maxDecompressedBytes);
        compression.setLevel(settings.zstdLevel());
        ZstdCompressionCodec codec = new ZstdCompressionCodec(compression, threshold, maxDecompressedBytes);
        try {
            pipeline.addAfter(BedrockPacketCodec.NAME, ZstdNetworkSettingsEncoder.NAME, new ZstdNetworkSettingsEncoder());
            NetworkSettingsPacket packet = new NetworkSettingsPacket();
            packet.setCompressionThreshold(threshold);
            packet.setCompressionAlgorithm(PacketCompressionAlgorithm.ZLIB);
            session.sendPacketImmediately(packet);
            pipeline.replace(CompressionCodec.NAME, CompressionCodec.NAME, codec);
            if (pipeline.get(FrameIdCodec.NAME) != null) {
                pipeline.addBefore(FrameIdCodec.NAME, ZstdRakNetGuard.NAME, new ZstdRakNetGuard());
            } else if (pipeline.get(NetherNetFrameCodec.NAME) != null) {
                pipeline.addBefore(NetherNetFrameCodec.NAME, ZstdNetherNetGuard.NAME, new ZstdNetherNetGuard());
            }
        } catch (Exception | Error e) {
            compression.close();
            session.getPeer().getChannel().close();
            throw e;
        }
    }
}
