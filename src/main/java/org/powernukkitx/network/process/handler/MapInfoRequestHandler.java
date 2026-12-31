package org.powernukkitx.network.process.handler;

import org.powernukkitx.Player;
import org.powernukkitx.Server;
import org.powernukkitx.blockentity.BlockEntity;
import org.powernukkitx.blockentity.BlockEntityItemFrame;
import org.powernukkitx.event.player.PlayerMapInfoRequestEvent;
import org.powernukkitx.item.Item;
import org.powernukkitx.item.ItemFilledMap;
import org.powernukkitx.level.Level;
import org.powernukkitx.network.process.PacketHandler;
import org.powernukkitx.network.process.PlayerSessionHolder;
import org.powernukkitx.plugin.InternalPlugin;
import org.powernukkitx.scheduler.AsyncTask;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.protocol.bedrock.packet.MapInfoRequestPacket;

/**
 * @author Kaooot
 */
@Slf4j
public class MapInfoRequestHandler implements PacketHandler<MapInfoRequestPacket> {

    @Override
    public void handle(MapInfoRequestPacket packet, PlayerSessionHolder holder, Server server) {
        Player player = holder.getPlayer();

        if (!holder.getPlayerHandle().packetRateLimiter.tryWorldInteraction()) {
            return;
        }

        if (packet.getMapUniqueID() <= 0) {
            log.debug("Player {} sent an invalid map id {}", player.getName(), packet.getMapUniqueID());
            return;
        }

        if (!player.isAlive() || player.level == null) {
            log.debug("Player {} tried to request map info while dead or without a level loaded", player.getName());
            return;
        }

        Item mapItem = null;
        int index = 0;
        var offhand = false;

        for (var entry : player.getOffhandInventory().getContents().entrySet()) {
            var item1 = entry.getValue();
            if (checkMapItemValid(item1, packet)) {
                mapItem = item1;
                index = entry.getKey();
                offhand = true;
            }
        }

        if (mapItem == null) {
            for (var entry : player.getInventory().getContents().entrySet()) {
                var item1 = entry.getValue();
                if (checkMapItemValid(item1, packet)) {
                    mapItem = item1;
                    index = entry.getKey();
                }
            }
        }

        if (mapItem == null) {
            int radius = player.getViewDistance() << 4;
            long radiusSquared = (long) radius * radius;
            for (BlockEntity be : player.level.getBlockEntities().values()) {
                if (!(be instanceof BlockEntityItemFrame itemFrame)) {
                    continue;
                }
                if (itemFrame.distanceSquared(player) > radiusSquared) {
                    continue;
                }
                if (checkMapItemValid(itemFrame.getItem(), packet)) {
                    ((ItemFilledMap) itemFrame.getItem()).sendImage(player);
                    break;
                }
            }
        }

        if (mapItem != null) {
            PlayerMapInfoRequestEvent event;
            player.getServer().getPluginManager().callEvent(event = new PlayerMapInfoRequestEvent(player, mapItem));

            if (!event.isCancelled()) {
                ItemFilledMap map = (ItemFilledMap) mapItem;
                if (map.trySendImage(player)) {
                    return;
                }

                final int finalIndex = index;
                final boolean finalOffhand = offhand;
                final Level level = player.getLevel();
                level.getScheduler().scheduleAsyncTask(InternalPlugin.INSTANCE, new AsyncTask() {
                    @Override
                    public void onRun() {
                        int zoom = Math.max(1, map.getMapScale());
                        int mapSize = 128 * zoom;
                        int halfMapSize = mapSize >> 1;
                        int startX = Math.floorDiv(player.getFloorX() + halfMapSize, mapSize) * mapSize - halfMapSize;
                        int startZ = Math.floorDiv(player.getFloorZ() + halfMapSize, mapSize) * mapSize - halfMapSize;
                        map.renderMap(level, startX, startZ, zoom);
                        level.getScheduler().scheduleTask(InternalPlugin.INSTANCE, () -> {
                            if (!player.isConnected() || player.getLevel() != level) {
                                return;
                            }
                            if (finalOffhand) {
                                if (checkMapItemValid(player.getOffhandInventory().getUnclonedItem(finalIndex), packet))
                                    player.getOffhandInventory().setItem(finalIndex, map);
                            } else {
                                if (checkMapItemValid(player.getInventory().getUnclonedItem(finalIndex), packet))
                                    player.getInventory().setItem(finalIndex, map);
                            }
                            map.sendImage(player);
                        });
                    }
                });
            }
        }
    }

    protected boolean checkMapItemValid(Item item, MapInfoRequestPacket pk) {
        return item instanceof ItemFilledMap itemMap && itemMap.getMapId() == pk.getMapUniqueID();
    }
}