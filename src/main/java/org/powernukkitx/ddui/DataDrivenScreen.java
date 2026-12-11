package org.powernukkitx.ddui;

import org.powernukkitx.Player;
import org.powernukkitx.ddui.element.LayoutElement;
import org.powernukkitx.ddui.properties.DataDrivenProperty;
import org.powernukkitx.ddui.properties.ObjectProperty;
import org.powernukkitx.network.NetworkConstants;
import lombok.extern.slf4j.Slf4j;
import org.cloudburstmc.protocol.bedrock.data.ddui.DataStoreUpdate;
import org.cloudburstmc.protocol.bedrock.packet.ClientboundDataDrivenUICloseScreenPacket;
import org.cloudburstmc.protocol.bedrock.packet.ClientboundDataDrivenUIShowScreenPacket;
import org.cloudburstmc.protocol.bedrock.packet.ClientboundDataStorePacket;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Abstract base for all data-driven UI screens.
 *
 * @author xRookieFight
 * @since 06/03/2026
 */
@Slf4j
public abstract class DataDrivenScreen extends ObjectProperty<Object> {

    private static final AtomicInteger FORM_ID_COUNTER = new AtomicInteger(0);

    private static final Map<Player, Map<Integer, DataDrivenScreen>> PLAYER_DDUI_SCREENS =
            new ConcurrentHashMap<>();

    /**
     * Whether screens can be sent with the current protocol.
     */
    public static boolean isSupported() {
        return NetworkConstants.CODEC.getProtocolVersion() <= 2259;
    }

    public abstract String getIdentifier();

    public abstract String getProperty();

    /**
     * Returns the per-player property name, with formId suffix
     */
    public String getClientProperty(Player player) {
        Integer formId = playerFormIds.get(player);
        if (formId == null) {
            return getProperty();
        }
        return getProperty() + "_" + formId;
    }

    private final Set<Player> viewers = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<Player, Integer> playerFormIds = new ConcurrentHashMap<>();
    private final Map<Player, DataDrivenStore> playerStores = new ConcurrentHashMap<>();

    protected final LayoutElement layout;

    protected DataDrivenScreen() {
        super("");
        this.layout = new LayoutElement(this);
        this.setProperty(layout);
    }

    /**
     * Shows the screen to a player. Does nothing but log a warning while {@link #isSupported()} is false.
     */
    public void show(Player player) {
        if (!isSupported()) {
            log.warn("Not showing {} to {}, data driven screens are not supported on Bedrock {} yet",
                    getIdentifier(), player.getName(), NetworkConstants.CODEC.getMinecraftVersion());
            return;
        }

        int formId = FORM_ID_COUNTER.updateAndGet(v -> v == Integer.MAX_VALUE ? 0 : v + 1);
        DataDrivenStore store = new DataDrivenStore(this, formId, NetworkConstants.CODEC.getProtocolVersion() >= 2259);
        ClientboundDataStorePacket data = store.initialize(this);

        Map<Integer, DataDrivenScreen> existing = PLAYER_DDUI_SCREENS.get(player);
        if (existing != null) {
            for (DataDrivenScreen old : new ArrayList<>(existing.values())) old.close(player);
        }

        final ClientboundDataDrivenUIShowScreenPacket show = new ClientboundDataDrivenUIShowScreenPacket();
        show.setScreenId(getIdentifier());
        show.setFormId(formId);
        show.setDataInstanceId(formId);

        viewers.add(player);
        playerFormIds.put(player, formId);
        playerStores.put(player, store);
        PLAYER_DDUI_SCREENS.computeIfAbsent(player, k -> new ConcurrentHashMap<>()).put(formId, this);
        try {
            player.sendPackets(data, show);
        } catch (RuntimeException | Error failure) {
            removeViewer(player, false);
            throw failure;
        }
    }

    public void close(Player player) {
        Integer formId = playerFormIds.get(player);
        try {
            if (formId != null) {
                final ClientboundDataDrivenUICloseScreenPacket packet = new ClientboundDataDrivenUICloseScreenPacket();
                packet.setFormId(formId);
                player.sendPacket(packet);
            }
        } finally {
            removeViewer(player);
        }
    }

    public void removeViewer(Player player) {
        removeViewer(player, true);
    }

    private void removeViewer(Player player, boolean notifyClient) {
        Integer formId = playerFormIds.remove(player);
        viewers.remove(player);
        DataDrivenStore store = playerStores.remove(player);
        if (formId != null) {
            Map<Integer, DataDrivenScreen> screens = PLAYER_DDUI_SCREENS.get(player);
            if (screens != null) {
                screens.remove(formId);
                if (screens.isEmpty()) {
                    PLAYER_DDUI_SCREENS.remove(player);
                }
            }
        }
        if (store != null) {
            ClientboundDataStorePacket removals = store.remove();
            if (notifyClient && !removals.getUpdates().isEmpty()) player.sendPacket(removals);
        }
    }

    /**
     * Releases a disconnected player's screens without sending further packets.
     */
    public static void removePlayer(Player player) {
        Map<Integer, DataDrivenScreen> screens = PLAYER_DDUI_SCREENS.remove(player);
        if (screens != null) {
            for (DataDrivenScreen screen : screens.values()) screen.removeViewer(player, false);
        }
    }

    /**
     * Sends a live property change using this viewer's DataStore version.
     * Properties added after showing the screen are ignored.
     */
    public void sendPropertyUpdate(Player player, DataDrivenProperty<?, ?> property, Object value) {
        DataDrivenStore store = playerStores.get(player);
        if (store == null || property.getRootScreen() != this) return;
        ClientboundDataStorePacket packet = store.update(property, value);
        if (packet != null) player.sendPacket(packet);
    }

    /**
     * Applies a typed, sequential update to a writable property in this player's screen.
     */
    public void handleClientUpdate(Player player, DataStoreUpdate update) {
        DataDrivenStore store = playerStores.get(player);
        if (store != null && update != null) store.receive(this, player, update);
    }

    public List<Player> getAllViewers() {
        return new ArrayList<>(viewers);
    }

    public static DataDrivenScreen getActiveScreen(Player player) {
        Map<Integer, DataDrivenScreen> screens = PLAYER_DDUI_SCREENS.get(player);
        if (screens == null || screens.isEmpty()) return null;
        return screens.entrySet().stream()
                .max(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .orElse(null);
    }

    public static DataDrivenScreen getScreenByFormId(Player player, int formId) {
        Map<Integer, DataDrivenScreen> screens = PLAYER_DDUI_SCREENS.get(player);
        return screens != null ? screens.get(formId) : null;
    }

    public static void removeActiveScreen(Player player) {
        DataDrivenScreen screen = getActiveScreen(player);
        if (screen != null) {
            screen.close(player);
        }
    }

    public DataDrivenProperty<?, ?> resolvePath(String path) {
        if (path == null || path.isEmpty()) {
            return this;
        }

        DataDrivenProperty<?, ?> current = this;
        int i = 0;
        while (i < path.length()) {
            char c = path.charAt(i);
            if (c == '.') {
                i++;
                continue;
            }
            String token;
            if (c == '[') {
                int end = path.indexOf(']', i + 1);
                if (end < 0) {
                    return null;
                }
                token = path.substring(i + 1, end);
                i = end + 1;
            } else {
                int end = i;
                while (end < path.length() && path.charAt(end) != '.' && path.charAt(end) != '[') {
                    end++;
                }
                token = path.substring(i, end);
                i = end;
            }

            if (!(current instanceof ObjectProperty<?> obj)) {
                return null;
            }
            current = obj.getProperty(token);
            if (current == null) {
                return null;
            }
        }

        return current;
    }

    @Override
    public DataDrivenScreen getRootScreen() {
        return this;
    }
}
