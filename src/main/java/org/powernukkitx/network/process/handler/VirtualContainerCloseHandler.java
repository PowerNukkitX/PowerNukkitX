package org.powernukkitx.network.process.handler;

import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerClosePacket;
import org.powernukkitx.Server;
import org.powernukkitx.network.process.PacketHandler;
import org.powernukkitx.network.process.PlayerSessionHolder;

/**
 * @author xRookieFight
 * @since 06/12/2026
 */
public class VirtualContainerCloseHandler implements PacketHandler<VirtualContainerClosePacket> {

    @Override
    public void handle(VirtualContainerClosePacket packet, PlayerSessionHolder holder, Server server) {
        holder.getPlayer().getVirtualContainerManager().handleClose(packet);
    }
}
