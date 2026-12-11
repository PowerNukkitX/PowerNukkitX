package org.powernukkitx.network.compression;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.util.ReferenceCountUtil;
import org.cloudburstmc.protocol.bedrock.netty.BedrockPacketWrapper;
import org.cloudburstmc.protocol.bedrock.netty.codec.packet.BedrockPacketCodec;
import org.cloudburstmc.protocol.bedrock.packet.NetworkSettingsPacket;

/**
 * Adapts the one settings announcement until the protocol library exposes the Zstd enum value.
 * Uses the session's real serializer and header encoder; only the little-endian algorithm field
 * changes. Removes itself after the announcement, without replacing the codec or its helper.
 */
final class ZstdNetworkSettingsEncoder extends ChannelOutboundHandlerAdapter {
    static final String NAME = "zstd-network-settings-encoder";

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        if (!(msg instanceof BedrockPacketWrapper wrapper) || !(wrapper.getPacket() instanceof NetworkSettingsPacket packet)) {
            ctx.write(msg, promise);
            return;
        }
        ByteBuf buffer = null;
        try {
            buffer = ctx.alloc().ioBuffer(16);
            if (wrapper.getPacketBuffer() != null) {
                throw new IllegalStateException("Network settings must be encoded for this connection");
            }
            BedrockPacketCodec codec = ctx.pipeline().get(BedrockPacketCodec.class);
            wrapper.setPacketId(codec.getPacketId(packet));
            codec.encodeHeader(buffer, wrapper);
            int payloadStart = buffer.writerIndex();
            codec.getCodec().tryEncode(codec.getHelper(), buffer, packet);
            buffer.setShortLE(payloadStart + 2, ZstdCompression.HEADER);
            wrapper.setPacketBuffer(buffer.retain());
        } catch (Exception | Error e) {
            ReferenceCountUtil.release(msg);
            promise.tryFailure(e);
            ctx.close();
            return;
        } finally {
            if (buffer != null) buffer.release();
        }
        ctx.write(msg, promise);
        ctx.pipeline().remove(this);
    }
}
