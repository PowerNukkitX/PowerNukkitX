package org.powertodium.protocol;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class BedrockProtocolProfileTest {
    @Test void selectedStableProtocolIs2259() {
        assertEquals(2259,BedrockProtocolProfile.PROTOCOL_VERSION);
        assertTrue(BedrockProtocolProfile.supports(2259));
        assertFalse(BedrockProtocolProfile.supports(2225));
    }
    @Test void corePacketIdsAreRegistered() {
        assertEquals("LoginPacket",BedrockProtocolProfile.PacketIds.CORE_NAMES.get(1));
        assertEquals("NetworkSettingsPacket",BedrockProtocolProfile.PacketIds.CORE_NAMES.get(143));
    }
}
