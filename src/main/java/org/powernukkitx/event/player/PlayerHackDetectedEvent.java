package org.powernukkitx.event.player;

import org.powernukkitx.Player;
import org.powernukkitx.event.HandlerList;

public class PlayerHackDetectedEvent extends PlayerEvent {
    private static final HandlerList handlers = new HandlerList();

    public static HandlerList getHandlers() {
        return handlers;
    }

    protected boolean kick = true;
    protected HackType type;

    public PlayerHackDetectedEvent(Player player, HackType type) {
        this.player = player;
        this.type = type;
    }

    public boolean isKick() {
        return kick;
    }

    public void setKick(boolean kick) {
        this.kick = kick;
    }

    public enum HackType {
        FLIGHT,
        COMMAND_SPAM,
        MODAL_SPAM,
        PACKET_FLOOD,
        PERMISSION_REQUEST,
        INVALID_PVP,
        INVALID_PVE,
        BAD_PACKET,
        MOVEMENT,
        FAST_BREAK
    }
}
