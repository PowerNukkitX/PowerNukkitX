package org.powernukkitx.ddui;

import org.powernukkitx.Player;
import org.powernukkitx.ddui.properties.DataDrivenProperty;
import org.cloudburstmc.protocol.bedrock.data.ddui.DataStorePropertyType;
import org.cloudburstmc.protocol.bedrock.data.ddui.DataStoreUpdate;
import org.cloudburstmc.protocol.bedrock.packet.ClientboundDataStorePacket;

import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * A reactive value holder.  Subscribers are called whenever {@link #setValue}
 * is invoked, and may return a {@link DataDrivenProperty} to trigger a
 * live DataStore update for connected clients.
 *
 * @param <T> Value type — typically {@link String}, {@link Boolean}, or {@link Long}.
 * @author xRookieFight
 * @since 06/03/2026
 */
public class Observable<T> {

    /**
     * Listener contract. Return the property that changed so that a
     * {@code DataStoreUpdate} packet can be dispatched; return {@code null} when no packet is needed
     */
    @FunctionalInterface
    public interface Listener<T> {
        DataDrivenProperty<?, ?> onValue(T value);
    }

    private final Set<Listener<T>> listeners = new LinkedHashSet<>();
    private T value;
    private static final ScopedValue<Boolean> OUTBOUND_SUPPRESSED = ScopedValue.newInstance();
    private static final ScopedValue<InboundUpdate> INBOUND_UPDATE = ScopedValue.newInstance();

    private record InboundUpdate(Player player, DataDrivenScreen screen, String path, Object value) {}

    public Observable(T value) {
        this.value = value;
    }

    public T getValue() {
        return value;
    }

    /**
     * Updates the held value and notifies all subscribers.
     * For each subscriber that returns a non-null {@link DataDrivenProperty},
     * a {@code DataStoreUpdate} packet is dispatched to every viewer of the
     * owning screen.
     */
    public void setValue(T value) {
        this.value = value;

        for (Listener<T> listener : listeners) {
            DataDrivenProperty<?, ?> element = listener.onValue(value);

            if (element == null) continue;

            DataDrivenScreen screen = element.getRootScreen();
            if (screen == null) continue;

            if (OUTBOUND_SUPPRESSED.isBound()) continue;

            String path = element.getPath();
            InboundUpdate inbound = INBOUND_UPDATE.isBound() ? INBOUND_UPDATE.get() : null;

            for (Player viewer : screen.getAllViewers()) {
                if (inbound != null && inbound.player() == viewer && inbound.screen() == screen && inbound.path().equals(path) && Objects.equals(inbound.value(), value)) {
                    continue;
                }

                int pathCount = screen.nextPathUpdateCount(viewer, path);
                if (pathCount < 0) continue;

                final DataStoreUpdate update = new DataStoreUpdate();

                update.setDataStoreName(screen.getIdentifier().split(":")[0]);
                update.setProperty(screen.getClientProperty(viewer));
                update.setPath(path);
                update.setType(
                        switch (value) {
                            case Boolean n -> DataStorePropertyType.BOOLEAN;
                            case Number n -> DataStorePropertyType.DOUBLE;
                            case String n -> DataStorePropertyType.STRING;
                            default -> throw new IllegalStateException("Unexpected value: " + value);
                        }
                );
                update.setData(value instanceof Number n ? n.doubleValue() : value);
                update.setPropertyUpdateCount(1);
                update.setPathUpdateCount(pathCount);

                ClientboundDataStorePacket cbDataStore = new ClientboundDataStorePacket();
                cbDataStore.getUpdates().add(update);
                viewer.sendPacket(cbDataStore);
            }
        }
    }

    /**
     * Processes a client update without echoing unchanged input to its originating viewer.
     */
    public static void withInboundUpdate(Player player, DataDrivenScreen screen, String path, Object value, Runnable runnable) {
        ScopedValue.where(INBOUND_UPDATE, new InboundUpdate(player, screen, path, value)).run(runnable);
    }

    public static void withOutboundSuppressed(Runnable runnable) {
        ScopedValue.where(OUTBOUND_SUPPRESSED, Boolean.TRUE).run(runnable);
    }

    public void subscribe(Listener<T> listener) {
        listeners.add(listener);
    }

    public void unsubscribe(Listener<T> listener) {
        listeners.remove(listener);
    }
}
