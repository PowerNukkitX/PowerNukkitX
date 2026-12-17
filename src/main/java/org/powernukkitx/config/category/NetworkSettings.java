package org.powernukkitx.config.category;

import org.powernukkitx.config.category.network.BotnetSettings;
import org.powernukkitx.config.category.network.NetherNetSettings;
import org.powernukkitx.config.category.network.RateLimitSettings;
import eu.okaeri.configs.OkaeriConfig;
import eu.okaeri.configs.annotation.Comment;
import eu.okaeri.configs.annotation.CustomKey;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;
import org.cloudburstmc.protocol.bedrock.data.PacketCompressionAlgorithm;
import org.jetbrains.annotations.NotNull;

import java.util.Locale;

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(fluent = true)
public class NetworkSettings extends OkaeriConfig {
    @Comment("pnx.settings.network.queryplugins")
    boolean queryPlugins = true;
    @Comment("pnx.settings.network.compressionlevel")
    int compressionLevel = 4;
    @Comment("pnx.settings.network.zlibprovider")
    int zlibProvider = 3;
    @Comment("pnx.settings.network.compression")
    String compression = "zlib";
    @Comment("pnx.settings.network.dynamiccompression")
    boolean dynamicCompression = false;
    @Comment("pnx.settings.network.compressionbuffersize")
    int compressionBufferSize = 1048576;
    @Comment("pnx.settings.network.maxdecompresssize")
    int maxDecompressSize = 268435456;
    @Comment("pnx.settings.network.query")
    boolean enableQuery = true;
    @Comment("pnx.settings.network.logintime")
    boolean checkLoginTime = false;

    @Comment("pnx.settings.network.nethernet")
    @CustomKey("nethernet")
    private NetherNetSettings netherNetSettings = new NetherNetSettings();

    @Comment("pnx.settings.network.ratelimit")
    @CustomKey("rate-limit")
    private RateLimitSettings rateLimitSettings = new RateLimitSettings();

    @Comment("pnx.settings.network.ratelimit")
    @CustomKey("botnet")
    private BotnetSettings botnetSettings = new BotnetSettings();

    /**
     * Parses {@code compression} as a {@link PacketCompressionAlgorithm}, case insensitive.
     * An unknown value falls back to {@link PacketCompressionAlgorithm#ZLIB}.
     */
    public @NotNull PacketCompressionAlgorithm resolvedCompression() {
        try {
            return PacketCompressionAlgorithm.valueOf(this.compression.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException invalid) {
            return PacketCompressionAlgorithm.ZLIB;
        }
    }

    /**
     * @deprecated use {@link #resolvedCompression()}
     */
    @Deprecated
    public boolean snappy() {
        return this.resolvedCompression() == PacketCompressionAlgorithm.SNAPPY;
    }

    /**
     * @deprecated use {@link #compression(String)}
     */
    @Deprecated
    public NetworkSettings snappy(boolean snappy) {
        this.compression = snappy ? "snappy" : "zlib";
        return this;
    }
}
