package org.powernukkitx.network.process.handler;

import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.protocol.bedrock.data.payload.skin.SerializedSkin;
import org.cloudburstmc.protocol.bedrock.packet.PlayerSkinPacket;
import org.powernukkitx.Player;
import org.powernukkitx.PlayerHandle;
import org.powernukkitx.Server;
import org.powernukkitx.entity.data.human.Skin;
import org.powernukkitx.event.player.PlayerChangeSkinEvent;
import org.powernukkitx.network.process.PacketHandler;
import org.powernukkitx.network.process.PlayerSessionHolder;
import org.powernukkitx.utils.SkinConverter;
import org.powernukkitx.utils.SkinUtils;

import java.util.concurrent.TimeUnit;

/**
 * @author Kaooot
 */
@Slf4j
public class PlayerSkinHandler implements PacketHandler<PlayerSkinPacket> {

    @Override
    public void handle(PlayerSkinPacket packet, PlayerSessionHolder holder, Server server) {
        PlayerHandle playerHandle = holder.getPlayerHandle();
        Player player = playerHandle.player;

        if (!player.spawned || !player.isAlive()) {
            log.debug("Player {} tried to update skin while not spawned or dead", playerHandle.getUsername());
            return;
        }

        if (!playerHandle.packetRateLimiter.trySkin()) {
            log.debug("Player {} exceeded the skin packet rate limit", playerHandle.getUsername());
            return;
        }

        long cooldown = TimeUnit.SECONDS.toMillis(player.getServer().getSettings().playerSettings().skinChangeCooldown());
        if (cooldown > System.currentTimeMillis() - player.lastSkinChange) {
            log.debug("Player {} changed skin too quick!", playerHandle.getUsername());
            return;
        }

        SerializedSkin serialized = packet.getSerializedSkin();
        if (!SkinUtils.hasValidImages(serialized)) {
            log.debug("{}: PlayerSkinPacket with invalid image data", playerHandle.getUsername());
            return;
        }

        boolean trusted = player.getServer().getSettings().playerSettings().forceSkinTrusted()
                || SkinConverter.isTrusted(serialized);
        Skin skin = new Skin(SkinConverter.fromSerializedSkin(serialized), trusted);

        if (!SkinUtils.isValid(skin.getSkin())) {
            log.debug("{}: PlayerSkinPacket with invalid skin", playerHandle.getUsername());
            return;
        }

        PlayerChangeSkinEvent playerChangeSkinEvent = new PlayerChangeSkinEvent(player, skin);
        player.getServer().getPluginManager().callEvent(playerChangeSkinEvent);
        if (!playerChangeSkinEvent.isCancelled()) {
            player.lastSkinChange = System.currentTimeMillis();
            player.setSkin(skin);
        }
    }
}
