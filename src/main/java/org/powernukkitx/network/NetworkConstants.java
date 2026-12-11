package org.powernukkitx.network;

import org.cloudburstmc.protocol.bedrock.codec.v2259.Bedrock_v2259;
import org.powernukkitx.utils.SemVersion;
import lombok.experimental.UtilityClass;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.packet.ClientboundDataStorePacket;
import org.powernukkitx.network.codec.ClientboundDataStoreSerializer;
import org.jetbrains.annotations.Nullable;

/**
 * @author Kaooot
 */
@UtilityClass
public class NetworkConstants {

    public final BedrockCodec CODEC = Bedrock_v2259.CODEC.toBuilder()
            .updateSerializer(ClientboundDataStorePacket.class, ClientboundDataStoreSerializer.INSTANCE)
            .build();

    public final String DATA_FORMAT_VERSION = CODEC.getMinecraftVersion();

    public int BLOCK_STATE_VERSION_NO_REVISION;

    static {
        final SemVersion semVer = SemVersion.fromString(DATA_FORMAT_VERSION);
        BLOCK_STATE_VERSION_NO_REVISION = (semVer.major() << 24) | (semVer.minor() << 16) | (semVer.patch() << 8);
    }
}
