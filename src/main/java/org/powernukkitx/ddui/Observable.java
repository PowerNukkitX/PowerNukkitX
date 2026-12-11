package org.powernukkitx.ddui;

import org.powernukkitx.Player;
import org.powernukkitx.ddui.properties.DataDrivenProperty;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.Objects;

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
    private static final ThreadLocal<Integer> SUPPRESS_OUTBOUND = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<InboundUpdate> INBOUND_UPDATE = new ThreadLocal<>();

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

            if (SUPPRESS_OUTBOUND.get() > 0) {
                continue;
            }

            for (Player viewer : screen.getAllViewers()) {
                InboundUpdate inbound = INBOUND_UPDATE.get();
                if (inbound != null && inbound.player == viewer && inbound.screen == screen
                        && inbound.path.equals(element.getPath()) && Objects.equals(inbound.value, value)) continue;
                screen.sendPropertyUpdate(viewer, element, value);
            }
        }
    }

    /**
     * Avoids echoing the accepted value to its source while retaining updates to
     * other viewers and changes made by listeners. Nested calls restore the prior context.
     */
    public static void withInboundUpdate(Player player, DataDrivenScreen screen, String path, Object value, Runnable runnable) {
        InboundUpdate previous = INBOUND_UPDATE.get();
        INBOUND_UPDATE.set(new InboundUpdate(player, screen, path, value));
        try {
            runnable.run();
        } finally {
            if (previous == null) INBOUND_UPDATE.remove();
            else INBOUND_UPDATE.set(previous);
        }
    }

    public static void withOutboundSuppressed(Runnable runnable) {
        int depth = SUPPRESS_OUTBOUND.get();
        SUPPRESS_OUTBOUND.set(depth + 1);
        try {
            runnable.run();
        } finally {
            if (depth == 0) {
                SUPPRESS_OUTBOUND.remove();
            } else {
                SUPPRESS_OUTBOUND.set(depth);
            }
        }
    }

    public void subscribe(Listener<T> listener) {
        listeners.add(listener);
    }

    public void unsubscribe(Listener<T> listener) {
        listeners.remove(listener);
    }
}
