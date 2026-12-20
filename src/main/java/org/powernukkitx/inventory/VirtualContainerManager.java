package org.powernukkitx.inventory;

import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.protocol.bedrock.data.inventory.ItemData;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.VirtualContainerCloseCause;
import org.cloudburstmc.protocol.bedrock.data.payload.inventory.VirtualContainerCloseKind;
import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerClosePacket;
import org.cloudburstmc.protocol.bedrock.packet.VirtualContainerOpenPacket;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;
import org.powernukkitx.Player;
import org.powernukkitx.event.inventory.VirtualInventoryOpenFailEvent;
import org.powernukkitx.item.Item;

/**
 * Keeps track of the virtual container session of one player. The client wants every session closed
 * with a handshake, and won't take a new screen before the old one went through it.
 *
 * @author xRookieFight
 * @since 06/12/2026
 */
@Slf4j
@ApiStatus.Internal
public class VirtualContainerManager {

    // zero never is a valid session id, so it doubles as "none" below
    private static final long NO_SESSION = 0;

    private final Player player;
    private long lastSessionId = NO_SESSION;
    private long currentSessionId = NO_SESSION;
    private long closingSessionId = NO_SESSION;
    private VirtualInventory current;

    public VirtualContainerManager(Player player) {
        this.player = player;
    }

    /**
     * Whether the client still has to answer a close request. Opening any other container has to wait for that.
     */
    public boolean isClosing() {
        return this.closingSessionId != NO_SESSION;
    }

    /**
     * Shows the inventory, or keeps it for later while the previous session is still closing.
     */
    void open(VirtualInventory inventory) {
        this.current = inventory;
        if (!isClosing()) {
            sendOpen();
        }
    }

    /**
     * Asks the client to close the inventory, unless it already did or never got to see it.
     */
    void close(VirtualInventory inventory) {
        if (this.current != inventory) {
            return;
        }
        this.current = null;
        if (this.currentSessionId != NO_SESSION) {
            this.closingSessionId = this.currentSessionId;
            this.currentSessionId = NO_SESSION;
            sendClose(this.closingSessionId, VirtualContainerCloseKind.REQUEST, VirtualContainerCloseCause.SERVER_REQUESTED);
        }
    }

    /**
     * Handles the client's side of the handshake. It sends CLOSED when the open failed, when the user
     * closed the screen and when it answers our own close request.
     */
    public void handleClose(VirtualContainerClosePacket packet) {
        long sessionId = packet.getSessionId();
        if (packet.getKind() != VirtualContainerCloseKind.CLOSED) {
            log.debug("Ignoring virtual container close of kind {} from {}, only the server sends those", packet.getKind(), this.player.getName());
            return;
        }

        VirtualInventory closed = null;
        if (sessionId == this.currentSessionId) {
            closed = this.current;
            this.current = null;
            this.currentSessionId = NO_SESSION;
        }

        // confirm before any event fires, a plugin opening the next window must not beat it. Stale sessions
        // get one too, the client sits there waiting otherwise
        sendClose(sessionId, VirtualContainerCloseKind.CONFIRMED, VirtualContainerCloseCause.UNKNOWN);

        if (sessionId == this.closingSessionId) {
            this.closingSessionId = NO_SESSION;
            if (this.current != null) {
                sendOpen();
            }
        } else if (closed != null) {
            finishClosed(closed, toFailReason(packet.getCause()));
        }
    }

    private void finishClosed(VirtualInventory inventory, @Nullable VirtualInventoryOpenFailReason failReason) {
        if (failReason != null) {
            log.debug("{} could not open a virtual container: {}", this.player.getName(), failReason);
            this.player.getServer().getPluginManager().callEvent(new VirtualInventoryOpenFailEvent(inventory, this.player, failReason));
        }
        // the event handler may have removed the window on its own
        if (this.player.getWindowId(inventory) != -1) {
            this.player.removeWindow(inventory);
        }
    }

    @Nullable
    private static VirtualInventoryOpenFailReason toFailReason(VirtualContainerCloseCause cause) {
        return switch (cause) {
            case USER_BUSY -> VirtualInventoryOpenFailReason.PLAYER_BUSY;
            case CLIENT_NOT_READY -> VirtualInventoryOpenFailReason.CLIENT_NOT_READY;
            case INVALID_CONTENTS -> VirtualInventoryOpenFailReason.INVALID_CONTENTS;
            case UI_CREATION_FAILED -> VirtualInventoryOpenFailReason.UI_CREATION_FAILED;
            case UI_CANCELLED -> VirtualInventoryOpenFailReason.UI_CANCELLED;
            case UNKNOWN, USER_CLOSED, SERVER_REQUESTED -> null;
        };
    }

    private void sendOpen() {
        this.currentSessionId = ++this.lastSessionId;

        // ok so there is no ContainerOpenPacket for these, this one brings the contents along by itself
        VirtualContainerOpenPacket packet = new VirtualContainerOpenPacket();
        packet.setWindowId(this.player.getWindowId(this.current));
        packet.setSessionId(this.currentSessionId);
        packet.setTitle(this.current.getTitle());
        for (int slot = 0; slot < this.current.getSize(); slot++) {
            Item item = this.current.getUnclonedItem(slot);
            packet.getSlots().add(item.isNull() ? ItemData.AIR : item.toNetwork());
        }
        this.player.sendPacket(packet);
    }

    private void sendClose(long sessionId, VirtualContainerCloseKind kind, VirtualContainerCloseCause cause) {
        VirtualContainerClosePacket packet = new VirtualContainerClosePacket();
        packet.setSessionId(sessionId);
        packet.setKind(kind);
        packet.setCause(cause);
        this.player.sendPacket(packet);
    }
}
