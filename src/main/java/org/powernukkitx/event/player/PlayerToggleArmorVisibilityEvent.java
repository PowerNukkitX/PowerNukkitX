package org.powernukkitx.event.player;

import org.jetbrains.annotations.NotNull;
import org.powernukkitx.Player;
import org.powernukkitx.event.Cancellable;
import org.powernukkitx.event.HandlerList;

/**
 * Called when a player asks to hide or show their armor. When cancelled the other players keep seeing the
 * armor as before.
 */
public class PlayerToggleArmorVisibilityEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList handlers = new HandlerList();

    public static HandlerList getHandlers() {
        return handlers;
    }

    private final boolean hidden;

    public PlayerToggleArmorVisibilityEvent(@NotNull Player player, boolean hidden) {
        this.player = player;
        this.hidden = hidden;
    }

    /**
     * @return {@code true} if the player wants their armor hidden
     */
    public boolean isHidden() {
        return hidden;
    }
}
