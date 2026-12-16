package org.powertodium.protocol;
import java.util.Map;
/** Bedrock stable protocol baseline selected for PowerTodiumX. */
public final class BedrockProtocolProfile {
    public static final String GAME_VERSION = "1.26.70";
    public static final String COMPATIBLE_GAME_VERSION = "1.26.71";
    public static final int PROTOCOL_VERSION = 2259;
    private BedrockProtocolProfile() {}
    public static boolean supports(int protocol) { return protocol == PROTOCOL_VERSION; }
    public static final class PacketIds {
        public static final int LOGIN=1, PLAY_STATUS=2, SERVER_TO_CLIENT_HANDSHAKE=3,
                CLIENT_TO_SERVER_HANDSHAKE=4, DISCONNECT=5, RESOURCE_PACKS_INFO=6,
                RESOURCE_PACK_STACK=7, RESOURCE_PACK_CLIENT_RESPONSE=8, TEXT=9,
                START_GAME=11, NETWORK_SETTINGS=143;
        public static final Map<Integer,String> CORE_NAMES=Map.ofEntries(
                Map.entry(LOGIN,"LoginPacket"), Map.entry(PLAY_STATUS,"PlayStatusPacket"),
                Map.entry(SERVER_TO_CLIENT_HANDSHAKE,"ServerToClientHandshakePacket"),
                Map.entry(CLIENT_TO_SERVER_HANDSHAKE,"ClientToServerHandshakePacket"),
                Map.entry(DISCONNECT,"DisconnectPacket"), Map.entry(RESOURCE_PACKS_INFO,"ResourcePacksInfoPacket"),
                Map.entry(RESOURCE_PACK_STACK,"ResourcePackStackPacket"),
                Map.entry(RESOURCE_PACK_CLIENT_RESPONSE,"ResourcePackClientResponsePacket"),
                Map.entry(TEXT,"TextPacket"), Map.entry(START_GAME,"StartGamePacket"),
                Map.entry(NETWORK_SETTINGS,"NetworkSettingsPacket"));
        private PacketIds() {}
    }
}
