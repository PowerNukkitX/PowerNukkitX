package org.powernukkitx.network.process.handler;

import org.cloudburstmc.protocol.bedrock.packet.PlayerToggleArmorVisibilityRequestPacket;
import org.powernukkitx.Player;
import org.powernukkitx.Server;
import org.powernukkitx.event.player.PlayerToggleArmorVisibilityEvent;
import org.powernukkitx.network.process.PacketHandler;
import org.powernukkitx.network.process.PlayerSessionHolder;

public class PlayerToggleArmorVisibilityRequestHandler implements PacketHandler<PlayerToggleArmorVisibilityRequestPacket> {

    @Override
    public void handle(PlayerToggleArmorVisibilityRequestPacket packet, PlayerSessionHolder holder, Server server) {
        Player player = holder.getPlayerHandle().player;
        if (!player.spawned || player.isArmorHidden() == packet.isHideArmor()) {
            return;
        }
        if (!holder.getPlayerHandle().packetRateLimiter.tryWorldInteraction()) {
            return;
        }
        PlayerToggleArmorVisibilityEvent event = new PlayerToggleArmorVisibilityEvent(player, packet.isHideArmor());
        server.getPluginManager().callEvent(event);
        // A listener may have closed the player without cancelling the event
        if (!event.isCancelled() && player.spawned) {
            player.setArmorHidden(packet.isHideArmor());
        }
    }
}
