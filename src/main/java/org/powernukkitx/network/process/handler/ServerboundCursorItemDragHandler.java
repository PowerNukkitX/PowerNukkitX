package org.powernukkitx.network.process.handler;

import org.cloudburstmc.protocol.bedrock.packet.ServerboundCursorItemDragPacket;
import org.powernukkitx.Player;
import org.powernukkitx.Server;
import org.powernukkitx.event.player.PlayerCursorItemDragEvent;
import org.powernukkitx.network.process.PacketHandler;
import org.powernukkitx.network.process.PlayerSessionHolder;

public class ServerboundCursorItemDragHandler implements PacketHandler<ServerboundCursorItemDragPacket> {

    @Override
    public void handle(ServerboundCursorItemDragPacket packet, PlayerSessionHolder holder, Server server) {
        Player player = holder.getPlayerHandle().player;
        if (!player.spawned || !player.isAlive()) {
            return;
        }
        server.getPluginManager().callEvent(new PlayerCursorItemDragEvent(player, packet.getState()));
    }
}
