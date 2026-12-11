package org.powernukkitx.network.compression;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.util.ReferenceCountUtil;
import org.cloudburstmc.netty.channel.nethernet.NetherNetPacket;

/** NetherNet identifies each message's delivery channel in the event immediately preceding it. */
final class ZstdNetherNetGuard extends ChannelInboundHandlerAdapter {
    static final String NAME = "zstd-nethernet-guard";
    private boolean reliable = true;

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object event) throws Exception {
        if (event instanceof NetherNetPacket.Delivery delivery) {
            this.reliable = delivery.reliable();
        }
        ctx.fireUserEventTriggered(event);
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
        if (!this.reliable) {
            ReferenceCountUtil.release(msg);
            ctx.close();
            return;
        }
        ctx.fireChannelRead(msg);
    }
}
