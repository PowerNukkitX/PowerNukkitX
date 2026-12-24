package org.powernukkitx.event.player;

import org.cloudburstmc.protocol.bedrock.data.payload.inventory.CursorItemDragState;
import org.jetbrains.annotations.NotNull;
import org.powernukkitx.Player;
import org.powernukkitx.event.HandlerList;

/**
 * Called when a player starts or stops dragging the item held by the cursor across the slots of an open
 * screen. The client does not say which slots are involved. The items that end up moving arrive
 * separately and go through the usual inventory events, which are the ones to cancel.
 */
public class PlayerCursorItemDragEvent extends PlayerEvent {
    private static final HandlerList handlers = new HandlerList();

    public static HandlerList getHandlers() {
        return handlers;
    }

    private final CursorItemDragState state;

    public PlayerCursorItemDragEvent(@NotNull Player player, @NotNull CursorItemDragState state) {
        this.player = player;
        this.state = state;
    }

    /**
     * @return whether the drag starts or stops. A client may send the same state twice in a row
     */
    public @NotNull CursorItemDragState getState() {
        return state;
    }
}
