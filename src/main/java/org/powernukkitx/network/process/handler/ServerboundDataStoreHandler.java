package org.powernukkitx.network.process.handler;

import org.powernukkitx.Player;
import org.powernukkitx.Server;
import org.powernukkitx.ddui.DataDrivenScreen;
import org.powernukkitx.network.process.PacketHandler;
import org.powernukkitx.network.process.PlayerSessionHolder;
import org.cloudburstmc.protocol.bedrock.packet.ServerboundDataStorePacket;

/**
 * @author Kaooot
 */
public class ServerboundDataStoreHandler implements PacketHandler<ServerboundDataStorePacket> {

    @Override
    public void handle(ServerboundDataStorePacket packet, PlayerSessionHolder holder, Server server) {
        Player player = holder.getPlayer();

        if (player == null) return;
        DataDrivenScreen screen = DataDrivenScreen.getActiveScreen(player);
        if (screen != null) screen.handleClientUpdate(player, packet.getUpdate());
    }
}
