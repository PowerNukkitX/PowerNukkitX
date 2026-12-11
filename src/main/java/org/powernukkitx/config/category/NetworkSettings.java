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

@EqualsAndHashCode(callSuper = true)
@Data
@Accessors(fluent = true)
public class NetworkSettings extends OkaeriConfig {
    @Comment("pnx.settings.network.upstreambandwidth")
    @CustomKey("upstream-bandwidth")
    int upstreamBandwidth = 1000;
    @Comment("pnx.settings.network.queryplugins")
    boolean queryPlugins = true;
    @Comment("pnx.settings.network.compressionlevel")
    int compressionLevel = 4;
    @Comment("pnx.settings.network.compressionthreshold")
    int compressionThreshold = 1;
    @Comment("pnx.settings.network.zlibprovider")
    int zlibProvider = 3;
    @Comment("pnx.settings.network.snappy")
    boolean snappy = false;
    @Comment("pnx.settings.network.zstd")
    boolean zstd = true;
    @Comment("pnx.settings.network.zstdlevel")
    int zstdLevel = 3;
    @Comment("pnx.settings.network.compressionbuffersize")
    int compressionBufferSize = 1048576;
    @Comment("pnx.settings.network.maxdecompresssize")
    int maxDecompressSize = 268435456;
    @Comment("pnx.settings.network.query")
    boolean enableQuery = true;
    @Comment("pnx.settings.network.logintime")
    boolean checkLoginTime = false;
    @Comment("pnx.settings.network.logintimeout")
    int loginTimeoutSeconds = 30;
    @Comment("pnx.settings.network.maxpendinglogins")
    int maxPendingLogins = 0;
    @Comment("pnx.settings.network.maxpendingloginsperaddress")
    int maxPendingLoginsPerAddress = 4;
    @Comment("pnx.settings.network.maxqueuedlogins")
    int maxQueuedLogins = 0;
    @Comment("pnx.settings.network.loginthreads")
    int loginThreads = 0;

    @Comment("pnx.settings.network.nethernet")
    @CustomKey("nethernet")
    private NetherNetSettings netherNetSettings = new NetherNetSettings();

    @Comment("pnx.settings.network.ratelimit")
    @CustomKey("rate-limit")
    private RateLimitSettings rateLimitSettings = new RateLimitSettings();

    @Comment("pnx.settings.network.ratelimit")
    @CustomKey("botnet")
    private BotnetSettings botnetSettings = new BotnetSettings();

}
