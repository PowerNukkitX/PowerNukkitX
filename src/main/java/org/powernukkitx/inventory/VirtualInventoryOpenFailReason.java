package org.powernukkitx.inventory;

/**
 * Why a client refused to show a {@link VirtualInventory}.
 *
 * @author xRookieFight
 * @since 06/12/2026
 */
public enum VirtualInventoryOpenFailReason {
    /**
     * Another screen was already open, chat or the pause menu for example. Trying again later usually works.
     */
    PLAYER_BUSY,
    /**
     * The client can't show screens yet, most likely because it is still loading in.
     */
    CLIENT_NOT_READY,
    /**
     * The client didn't accept the contents it was sent.
     */
    INVALID_CONTENTS,
    /**
     * The client failed to build the screen.
     */
    UI_CREATION_FAILED,
    /**
     * The screen was cancelled before it finished opening.
     */
    UI_CANCELLED
}
