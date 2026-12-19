package org.powernukkitx.network.security;

import org.powernukkitx.config.category.network.RateLimitSettings;
import com.google.common.util.concurrent.RateLimiter;

/**
 * Per-player inbound packet rate limiters.
 * <p>
 * One instance lives on {@link org.powernukkitx.PlayerHandle} for the lifetime of the player's session.
 * All limiters use {@link RateLimiter#tryAcquire()} (non-blocking)
 * <p>
 * A denied packet is dropped immediately rather than stalling the processing thread.
 */
public final class PacketRateLimiter {
    private final RateLimiter command;
    private final RateLimiter chat;
    private final RateLimiter formResponse;
    private final RateLimiter movement;
    private final RateLimiter worldInteraction;
    private final RateLimiter skin;

    public PacketRateLimiter(RateLimitSettings settings) {
        this.command = create(settings.maxCommandsPerSecondPerPlayer());
        this.chat = create(settings.maxChatPerSecondPerPlayer());
        this.formResponse = create(settings.maxFormResponsesPerSecondPerPlayer());
        this.movement = create(settings.maxMovementPacketsPerSecondPerPlayer());
        this.worldInteraction = create(settings.maxWorldInteractionPacketsPerSecondPerPlayer());
        this.skin = create(settings.maxSkinPacketsPerSecondPerPlayer());
    }

    /**
     * Builds one category's limiter.
     *
     * @param permitsPerSecond the configured limit, where zero or less means no limit at all. Guava
     *                         rejects a rate of zero, so an unreachable rate stands in for it.
     * @return the limiter for that category
     */
    private static RateLimiter create(int permitsPerSecond) {
        return RateLimiter.create(permitsPerSecond > 0 ? permitsPerSecond : Double.MAX_VALUE);
    }

    /** @return true if the command packet should be processed, false if it should be dropped. */
    public boolean tryCommand() {
        return command.tryAcquire();
    }

    /** @return true if the chat packet should be processed, false if it should be dropped. */
    public boolean tryChat() {
        return chat.tryAcquire();
    }

    /** @return true if the form response should be processed, false if it should be dropped. */
    public boolean tryFormResponse() {
        return formResponse.tryAcquire();
    }

    /** @return true if the movement packet should be processed, false if it should be dropped. */
    public boolean tryMovement() {
        return movement.tryAcquire();
    }

    /** @return true if the skin packet should be processed, false if it should be dropped. */
    public boolean trySkin() {
        return skin.tryAcquire();
    }

    public boolean tryWorldInteraction() {
        return worldInteraction.tryAcquire();
    }
}
