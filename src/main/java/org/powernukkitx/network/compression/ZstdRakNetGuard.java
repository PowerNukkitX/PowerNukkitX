package org.powernukkitx.network.compression;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.util.ReferenceCountUtil;
import org.cloudburstmc.netty.channel.raknet.RakReliability;
import org.cloudburstmc.netty.channel.raknet.packet.RakMessage;

/** Stream history is meaningful only on the single ordered Bedrock transport channel. */
final class ZstdRakNetGuard extends ChannelInboundHandlerAdapter {
    static final String NAME = "zstd-raknet-guard";

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (msg instanceof RakMessage message && (message.channel() != 0
            || message.reliability() != RakReliability.RELIABLE_ORDERED)) {
            ReferenceCountUtil.release(msg);
            ctx.close();
            return;
        }
        ctx.fireChannelRead(msg);
    }
}
