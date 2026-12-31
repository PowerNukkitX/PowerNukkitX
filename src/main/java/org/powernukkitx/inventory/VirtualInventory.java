package org.powernukkitx.inventory;

import com.google.common.base.Preconditions;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerEnumName;
import org.cloudburstmc.protocol.bedrock.data.inventory.ContainerType;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.ItemStackRequestSlotInfo;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.ConsumeAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.DestroyAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.DropAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.SwapAction;
import org.cloudburstmc.protocol.bedrock.data.inventory.itemstack.request.action.TransferItemStackRequestAction;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.powernukkitx.Player;
import org.powernukkitx.event.inventory.ItemStackRequestActionEvent;
import org.powernukkitx.inventory.request.NetworkMapping;
import org.powernukkitx.item.Item;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A container screen that isn't backed by any block or entity, so it can be shown anywhere with
 * {@link Player#addWindow(Inventory)}. Several players can view the same instance at once, like a chest.
 * <p>
 * Items move freely by default. For a read only menu, cancel the event in the default handler:
 * <pre>{@code inventory.setDefaultItemHandler((inv, slot, oldItem, newItem, event) -> event.setCancelled());}</pre>
 *
 * @author xRookieFight
 * @since 06/12/2026
 */
public class VirtualInventory extends BaseInventory {

    public static final int MIN_SIZE = 1;
    public static final int MAX_SIZE = 54;
    /**
     * Counted in UTF-8 bytes, that's how the client measures it.
     */
    public static final int MAX_TITLE_LENGTH = 256;

    private final Map<Integer, SlotHandler> handlers = new HashMap<>();
    private SlotHandler defaultItemHandler = (inventory, slot, oldItem, newItem, event) -> {
    };
    private Consumer<Player> onCloseHandler;
    private String title;

    /**
     * @param size  slot count, from {@value #MIN_SIZE} to {@value #MAX_SIZE}
     * @param title shown as the heading, the client translates it if it's a localization key
     */
    public VirtualInventory(int size, @NotNull String title) {
        super(null, ContainerType.VIRTUAL_CONTAINER, checkSize(size));
        this.setTitle(title);
        for (int slot = 0; slot < size; slot++) {
            this.slotTypeMap.put(slot, ContainerEnumName.VIRTUAL_CONTAINER);
        }
    }

    private static int checkSize(int size) {
        Preconditions.checkArgument(size >= MIN_SIZE && size <= MAX_SIZE,
                "Virtual inventory size must be between %s and %s, got %s", MIN_SIZE, MAX_SIZE, size);
        return size;
    }

    public String getTitle() {
        return this.title;
    }

    /**
     * The title is only sent when the screen opens, so current viewers keep the old one until they reopen it.
     */
    public void setTitle(@NotNull String title) {
        int length = title.getBytes(StandardCharsets.UTF_8).length;
        Preconditions.checkArgument(length <= MAX_TITLE_LENGTH,
                "Virtual inventory title must be at most %s bytes, got %s", MAX_TITLE_LENGTH, length);
        this.title = title;
    }

    /**
     * Handles one slot instead of the default handler.
     */
    public void setItemHandler(int slot, @NotNull SlotHandler handler) {
        this.handlers.put(slot, handler);
    }

    public void setDefaultItemHandler(@NotNull SlotHandler defaultItemHandler) {
        this.defaultItemHandler = defaultItemHandler;
    }

    public void setOnCloseHandler(@Nullable Consumer<Player> onCloseHandler) {
        this.onCloseHandler = onCloseHandler;
    }

    @Override
    public void onOpen(Player who) {
        super.onOpen(who);
        who.getVirtualContainerManager().open(this);
    }

    @Override
    public void onClose(Player who) {
        // cancelling the open event ends up here as well, and nobody saw that window
        boolean viewed = this.viewers.contains(who);
        super.onClose(who);
        who.getVirtualContainerManager().close(this);
        if (viewed && this.onCloseHandler != null) {
            this.onCloseHandler.accept(who);
        }
    }

    /**
     * Runs the handler of every slot of this inventory the action touches. Moving an item within the
     * inventory touches two, so either one can refuse it.
     */
    @ApiStatus.Internal
    public void handle(ItemStackRequestActionEvent event) {
        switch (event.getAction()) {
            case TransferItemStackRequestAction transfer -> handle(event, transfer.getSource(), transfer.getDestination());
            case SwapAction swap -> handle(event, swap.getSource(), swap.getDestination());
            case DropAction drop -> handle(event, drop.getSource(), null);
            case DestroyAction destroy -> handle(event, destroy.getSource(), null);
            case ConsumeAction consume -> handle(event, consume.getSource(), null);
            default -> {
            }
        }
    }

    private void handle(ItemStackRequestActionEvent event, ItemStackRequestSlotInfo source, @Nullable ItemStackRequestSlotInfo destination) {
        Player player = event.getPlayer();
        Item sourceItem = itemAt(player, source);
        Item destinationItem = destination == null ? Item.AIR : itemAt(player, destination);

        if (isOwnSlot(source)) {
            Item replacement = event.getAction() instanceof SwapAction ? destinationItem : Item.AIR;
            callHandler(source.getSlot(), sourceItem, replacement, event);
        }
        if (destination != null && isOwnSlot(destination)) {
            callHandler(destination.getSlot(), destinationItem, sourceItem, event);
        }
    }

    private void callHandler(int slot, Item oldItem, Item newItem, ItemStackRequestActionEvent event) {
        this.handlers.getOrDefault(slot, this.defaultItemHandler).handle(this, slot, oldItem, newItem, event);
    }

    private static boolean isOwnSlot(ItemStackRequestSlotInfo slot) {
        // only one virtual container can be open at a time, so the container name is enough
        return slot.getFullContainerName().getContainerName() == ContainerEnumName.VIRTUAL_CONTAINER;
    }

    private static Item itemAt(Player player, ItemStackRequestSlotInfo slot) {
        Inventory inventory = NetworkMapping.getInventory(player,
                slot.getFullContainerName().getContainerName(), slot.getFullContainerName().getDynamicID());
        return inventory.getItem(inventory.fromNetworkSlot(slot.getSlot()));
    }

    /**
     * Gets a say before an item moves in or out of a slot. Cancel the event to refuse the move.
     */
    @FunctionalInterface
    public interface SlotHandler {
        void handle(VirtualInventory inventory, int slot, Item oldItem, Item newItem, ItemStackRequestActionEvent event);
    }
}
