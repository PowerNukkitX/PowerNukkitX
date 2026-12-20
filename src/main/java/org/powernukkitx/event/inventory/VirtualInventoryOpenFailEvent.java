package org.powernukkitx.event.inventory;

import org.powernukkitx.Player;
import org.powernukkitx.event.HandlerList;
import org.powernukkitx.inventory.VirtualInventory;
import org.powernukkitx.inventory.VirtualInventoryOpenFailReason;

/**
 * Called when a client refuses to show a virtual inventory, because another screen was open for example.
 * The window is removed right after, so {@link InventoryCloseEvent} still follows as usual.
 *
 * @author xRookieFight
 * @since 06/12/2026
 */
public class VirtualInventoryOpenFailEvent extends InventoryEvent {

    private static final HandlerList handlers = new HandlerList();

    public static HandlerList getHandlers() {
        return handlers;
    }

    private final Player player;
    private final VirtualInventoryOpenFailReason reason;

    public VirtualInventoryOpenFailEvent(VirtualInventory inventory, Player player, VirtualInventoryOpenFailReason reason) {
        super(inventory);
        this.player = player;
        this.reason = reason;
    }

    @Override
    public VirtualInventory getInventory() {
        return (VirtualInventory) super.getInventory();
    }

    public Player getPlayer() {
        return this.player;
    }

    public VirtualInventoryOpenFailReason getReason() {
        return this.reason;
    }
}
