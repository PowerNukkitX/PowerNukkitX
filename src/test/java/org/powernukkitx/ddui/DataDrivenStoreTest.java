package org.powernukkitx.ddui;

import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.cloudburstmc.protocol.bedrock.codec.BedrockCodec;
import org.cloudburstmc.protocol.bedrock.codec.v944.Bedrock_v944;
import org.cloudburstmc.protocol.bedrock.data.ddui.*;
import org.cloudburstmc.protocol.bedrock.packet.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.powernukkitx.Player;
import org.powernukkitx.ddui.element.DropdownElement;
import org.powernukkitx.ddui.element.options.ButtonOptions;
import org.powernukkitx.ddui.element.options.ToggleOptions;
import org.powernukkitx.network.NetworkConstants;
import org.powernukkitx.network.process.PlayerSessionHolder;
import org.powernukkitx.network.process.PacketHandlerRegistry;
import org.powernukkitx.network.process.handler.ServerboundDataStoreHandler;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DataDrivenStoreTest {

    private final List<Player> players = new ArrayList<>();

    private Player player() {
        Player player = mock(Player.class);
        doCallRealMethod().when(player).sendPackets(any(BedrockPacket[].class));
        players.add(player);
        return player;
    }

    @AfterEach
    void disconnectPlayers() {
        players.forEach(DataDrivenScreen::removePlayer);
    }

    private List<BedrockPacket> sent(Player player) {
        return mockingDetails(player).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals("sendPacket"))
                .map(call -> (BedrockPacket) call.getArgument(0)).toList();
    }

    private DataStoreChange lastChange(Player player) {
        List<BedrockPacket> packets = sent(player);
        ClientboundDataStorePacket packet = (ClientboundDataStorePacket) packets.getLast();
        return (DataStoreChange) packet.getUpdates().getFirst();
    }

    private DataStoreUpdate update(CustomForm form, Player player, String path, Object value, int version) {
        DataStoreUpdate update = new DataStoreUpdate();
        update.setVariableName("minecraft." + form.getClientProperty(player) + "." + path);
        update.setPropertyUpdateCount(version);
        update.setData(value);
        update.setType(value instanceof Boolean ? DataStorePropertyType.BOOLEAN
                : value instanceof String ? DataStorePropertyType.STRING : DataStorePropertyType.DOUBLE);
        return update;
    }

    private ClientboundDataStorePacket roundTrip(BedrockCodec codec, ClientboundDataStorePacket packet) {
        ByteBuf buffer = Unpooled.buffer();
        try {
            codec.tryEncode(codec.createHelper(), buffer, packet);
            ClientboundDataStorePacket decoded = (ClientboundDataStorePacket) codec.tryDecode(codec.createHelper(), buffer, 330);
            assertFalse(buffer.isReadable());
            return decoded;
        } finally {
            assertTrue(buffer.release());
        }
    }

    @Test
    void openingFormSendsVariablesBeforeScreenWithMatchingInstance() {
        Player player = player();
        CustomForm form = new CustomForm("Test").label("Hello").closeButton();
        assertTrue(DataDrivenScreen.isSupported());
        form.show(player);
        List<BedrockPacket> packets = sent(player);
        assertEquals(2, packets.size());
        ClientboundDataStorePacket data = (ClientboundDataStorePacket) packets.getFirst();
        ClientboundDataDrivenUIShowScreenPacket show = (ClientboundDataDrivenUIShowScreenPacket) packets.getLast();
        assertEquals("minecraft:custom_form", show.getScreenId());
        assertEquals(show.getFormId(), show.getDataInstanceId());
        assertEquals("custom_form_data_" + show.getDataInstanceId(), form.getClientProperty(player));
        ClientboundDataStorePacket decoded = roundTrip(NetworkConstants.CODEC, data);
        assertFalse(decoded.getUpdates().isEmpty());
        for (DataStoreChangeInfo info : decoded.getUpdates()) {
            DataStoreChange change = assertInstanceOf(DataStoreChange.class, info);
            assertTrue(change.getVariableName().startsWith("minecraft." + form.getClientProperty(player) + "."));
            assertEquals(1, change.getUpdateCount());
            assertNotNull(change.getType());
        }
    }

    @Test
    void initialVariablesMatchOfficialServerCapture() throws Exception {
        CustomForm form = new CustomForm("DDUI reference").closeButton().label("Reference label")
                .textField("Name", new Observable<>("initial")).toggle("Enabled", new Observable<>(false))
                .slider("Count", 0, 10, new Observable<>(2L)).button("Apply", ignored -> {});
        ClientboundDataStorePacket data = roundTrip(NetworkConstants.CODEC, new DataDrivenStore(form, 7, true).initialize(form));
        var changes = data.getUpdates().stream().map(DataStoreChange.class::cast)
                .collect(Collectors.toMap(c -> c.getVariableName().substring("minecraft.custom_form_data_7.".length()), c -> c));
        try (var input = getClass().getResourceAsStream("/ddui/bds-2259.json")) {
            assertNotNull(input);
            var reference = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var entry : reference.getAsJsonArray("variables")) {
                var variable = entry.getAsJsonObject();
                String path = variable.get("path").getAsString();
                DataStoreChange change = changes.get(path);
                assertNotNull(change, path);
                assertEquals(variable.get("type").getAsInt(), change.getType().ordinal(), path);
                Object value = switch (change.getType()) {
                    case DOUBLE -> variable.get("value").getAsDouble();
                    case BOOLEAN -> variable.get("value").getAsBoolean();
                    case STRING -> variable.get("value").getAsString(); default -> throw new AssertionError(path);
                };
                assertEquals(value, change.getNewValue(), path);
                assertEquals(1, change.getUpdateCount());
            }
        }
    }

    @Test
    void serverUpdatesAdvanceOnlyTheirVariable() {
        Player player = player();
        Observable<String> title = new Observable<>("one");
        Observable<Boolean> toggle = new Observable<>(false);
        CustomForm form = new CustomForm(title).toggle("Enabled", toggle);
        form.show(player);
        title.setValue("two");
        assertEquals(2, lastChange(player).getUpdateCount());
        title.setValue("three");
        assertEquals(3, lastChange(player).getUpdateCount());
        toggle.setValue(true);
        assertEquals(2, lastChange(player).getUpdateCount());
        assertEquals(true, lastChange(player).getNewValue());
    }

    @Test
    void inboundUpdatesReachOtherViewersWithoutEchoingTheSource() {
        Player first = player();
        Player second = player();
        Observable<String> text = new Observable<>("before");
        CustomForm form = new CustomForm("Shared").textField("Name", text);
        form.show(first);
        form.show(second);
        clearInvocations(first, second);
        form.handleClientUpdate(first, update(form, first, "layout[0].text", "after", 2));
        assertEquals("after", text.getValue());
        assertTrue(sent(first).isEmpty());
        assertEquals("after", lastChange(second).getNewValue());
        assertEquals(2, lastChange(second).getUpdateCount());
        text.setValue("server");
        assertEquals(3, lastChange(first).getUpdateCount());
        assertEquals(3, lastChange(second).getUpdateCount());
    }

    @Test
    void staleUpdateResynchronizesWithoutRepeatingCallback() {
        Player player = player();
        Observable<String> text = new Observable<>("before");
        AtomicInteger calls = new AtomicInteger();
        text.subscribe(value -> { calls.incrementAndGet(); return null; });
        CustomForm form = new CustomForm("Test").textField("Name", text);
        form.show(player);
        form.handleClientUpdate(player, update(form, player, "layout[0].text", "after", 2));
        form.handleClientUpdate(player, update(form, player, "layout[0].text", "replay", 2));
        assertEquals(1, calls.get());
        assertEquals("after", text.getValue());
        ClientboundDataStorePacket packet = (ClientboundDataStorePacket) sent(player).getLast();
        DataStoreUpdate correction = assertInstanceOf(DataStoreUpdate.class, packet.getUpdates().getFirst());
        assertEquals(3, correction.getPropertyUpdateCount());
        assertEquals("after", correction.getData());
        roundTrip(NetworkConstants.CODEC, packet);
        form.handleClientUpdate(player, update(form, player, "layout[0].text", "next", 4));
        assertEquals("next", text.getValue());
    }

    @Test
    void forgedNamesReadonlyPathsAndWrongTypesAreIgnored() {
        Player player = player();
        Observable<Boolean> toggle = new Observable<>(false);
        CustomForm form = new CustomForm("Test").toggle("Enabled", toggle);
        form.show(player);
        clearInvocations(player);
        for (String path : List.of("title", "layout[0].label", "layout[0].disabled", "layout[0].missing", "layout.[0].toggled")) {
            form.handleClientUpdate(player, update(form, player, path, "forged", 2));
        }
        DataStoreUpdate forged = update(form, player, "layout[0].toggled", true, 2);
        forged.setVariableName(forged.getVariableName().replace("minecraft.", "other."));
        form.handleClientUpdate(player, forged);
        form.handleClientUpdate(player, update(form, player, "layout[0].toggled", "true", 2));
        assertFalse(toggle.getValue());
        assertTrue(sent(player).isEmpty());
        form.handleClientUpdate(player, update(form, player, "layout[0].toggled", true, 2));
        assertTrue(toggle.getValue());
    }

    @Test
    void disabledHiddenAndOutOfRangeControlsCannotBeWritten() {
        Player player = player();
        Observable<Boolean> disabled = new Observable<>(false);
        Observable<Boolean> hidden = new Observable<>(false);
        Observable<Long> number = new Observable<>(2L);
        Observable<Long> selected = new Observable<>(0L);
        CustomForm form = new CustomForm("Test")
                .toggle("Disabled", disabled, ToggleOptions.builder().disabled(true).build())
                .toggle("Hidden", hidden, ToggleOptions.builder().visible(false).build())
                .slider("Count", 0, 10, number)
                .dropdown("Choice", List.of(DropdownElement.Item.builder().label("Only").build()), selected);
        form.show(player);
        clearInvocations(player);
        form.handleClientUpdate(player, update(form, player, "layout[0].toggled", true, 2));
        form.handleClientUpdate(player, update(form, player, "layout[1].toggled", true, 2));
        for (double value : new double[]{Double.NaN, Double.POSITIVE_INFINITY, 1.5, -1, 11, 9_007_199_254_740_992d}) {
            form.handleClientUpdate(player, update(form, player, "layout[2].value", value, 2));
        }
        form.handleClientUpdate(player, update(form, player, "layout[3].value", 1d, 2));
        assertFalse(disabled.getValue());
        assertFalse(hidden.getValue());
        assertEquals(2L, number.getValue());
        assertEquals(0L, selected.getValue());
        assertTrue(sent(player).isEmpty());
        form.handleClientUpdate(player, update(form, player, "layout[2].value", 5d, 2));
        assertEquals(5L, number.getValue());
    }

    @Test
    void buttonUsesIntegerPayloadAndCannotMutateItsLabel() {
        Player player = player();
        AtomicInteger clicks = new AtomicInteger();
        CustomForm form = new CustomForm("Test").button("Apply", p -> clicks.incrementAndGet())
                .button("Disabled", p -> clicks.incrementAndGet(), ButtonOptions.builder().disabled(true).build());
        form.show(player);
        form.handleClientUpdate(player, update(form, player, "layout[0].onClick", 1d, 2));
        form.handleClientUpdate(player, update(form, player, "layout[1].onClick", 1d, 2));
        form.handleClientUpdate(player, update(form, player, "layout[0].onClick", -1d, 3));
        assertEquals(1, clicks.get());
    }

    @Test
    void replacingAndClosingFormsRemoveEveryOldVariable() {
        Player player = player();
        Observable<String> title = new Observable<>("Old");
        CustomForm first = new CustomForm(title).closeButton();
        first.show(player);
        String oldProperty = first.getClientProperty(player);
        CustomForm next = new CustomForm("New");
        next.show(player);
        assertTrue(first.getAllViewers().isEmpty());
        assertSame(next, DataDrivenScreen.getActiveScreen(player));
        var removalPackets = sent(player).stream().filter(ClientboundDataStorePacket.class::isInstance)
                .map(ClientboundDataStorePacket.class::cast)
                .filter(p -> p.getUpdates().stream().anyMatch(DataStoreRemoval.class::isInstance)).toList();
        assertEquals(1, removalPackets.size());
        for (var info : roundTrip(NetworkConstants.CODEC, removalPackets.getFirst()).getUpdates()) {
            assertTrue(((DataStoreRemoval) info).getDataStoreName().startsWith("minecraft." + oldProperty + "."));
        }
        clearInvocations(player);
        title.setValue("Gone");
        assertTrue(sent(player).isEmpty());
        next.close(player);
        assertNull(DataDrivenScreen.getActiveScreen(player));
        assertTrue(next.getAllViewers().isEmpty());
    }

    @Test
    void disconnectReleasesStateWithoutSendingPackets() {
        Player player = player();
        Observable<String> title = new Observable<>("Test");
        CustomForm form = new CustomForm(title);
        form.show(player);
        clearInvocations(player);
        DataDrivenScreen.removePlayer(player);
        assertNull(DataDrivenScreen.getActiveScreen(player));
        assertTrue(form.getAllViewers().isEmpty());
        title.setValue("Disconnected");
        assertTrue(sent(player).isEmpty());
    }

    @Test
    void networkHandlerDecodesAndDispatches2259Update() {
        Player player = player();
        Observable<Boolean> toggle = new Observable<>(false);
        CustomForm form = new CustomForm("Test").toggle("Enabled", toggle);
        form.show(player);
        ServerboundDataStorePacket packet = new ServerboundDataStorePacket();
        packet.setUpdate(update(form, player, "layout[0].toggled", true, 2));
        ByteBuf buffer = Unpooled.buffer();
        try {
            var codec = NetworkConstants.CODEC;
            codec.tryEncode(codec.createHelper(), buffer, packet);
            ServerboundDataStorePacket decoded = (ServerboundDataStorePacket) codec.tryDecode(codec.createHelper(), buffer, 332);
            PlayerSessionHolder holder = mock(PlayerSessionHolder.class);
            when(holder.getPlayer()).thenReturn(player);
            var handler = PacketHandlerRegistry.getPacketHandler(decoded.getClass());
            assertInstanceOf(ServerboundDataStoreHandler.class, handler);
            handler.handle(decoded, holder, null);
            assertTrue(toggle.getValue());
        } finally {
            buffer.release();
        }
    }

    @Test
    void legacyCodecStillUsesObjectAndSeparatePathFields() {
        Player player = player();
        Observable<String> text = new Observable<>("before");
        CustomForm form = new CustomForm("Legacy").textField("Name", text);
        DataDrivenStore store = new DataDrivenStore(form, 9, false);
        ClientboundDataStorePacket initial = roundTrip(Bedrock_v944.CODEC, store.initialize(form));
        DataStoreChange change = (DataStoreChange) initial.getUpdates().getFirst();
        assertEquals("minecraft", change.getDataStoreName());
        assertEquals("custom_form_data_9", change.getProperty());
        assertNotNull(change.getTheNewPropertyValue());
        var packet = roundTrip(Bedrock_v944.CODEC, store.update(form.resolvePath("layout[0].text"), "server"));
        DataStoreUpdate outgoing = (DataStoreUpdate) packet.getUpdates().getFirst();
        assertEquals("layout[0].text", outgoing.getPath());
        assertEquals(1, outgoing.getPropertyUpdateCount());
        assertEquals(1, outgoing.getPathUpdateCount());
        DataStoreUpdate incoming = new DataStoreUpdate();
        incoming.setDataStoreName("minecraft");
        incoming.setProperty("custom_form_data_9");
        incoming.setPath("layout[0].text");
        incoming.setData("client");
        incoming.setPropertyUpdateCount(1);
        incoming.setPathUpdateCount(2);
        store.receive(form, player, incoming);
        assertEquals("client", text.getValue());
    }

    @Test
    void oneObservableUpdatesAnotherControlInTheSameScreen() {
        Player player = player();
        Observable<String> text = new Observable<>("before");
        CustomForm form = new CustomForm("Test").textField("Name", text).label(text);
        form.show(player);
        clearInvocations(player);
        form.handleClientUpdate(player, update(form, player, "layout[0].text", "after", 2));
        assertEquals(1, sent(player).size());
        assertTrue(lastChange(player).getVariableName().endsWith(".layout[1].text"));
        assertEquals("after", lastChange(player).getNewValue());
    }

    @Test
    void oldInstanceUpdatesCannotAffectReopenedForm() {
        Player player = player();
        Observable<Boolean> value = new Observable<>(false);
        CustomForm form = new CustomForm("Test").toggle("Enabled", value);
        form.show(player);
        DataStoreUpdate old = update(form, player, "layout[0].toggled", true, 2);
        form.show(player);
        clearInvocations(player);
        form.handleClientUpdate(player, old);
        assertFalse(value.getValue());
        assertTrue(sent(player).isEmpty());
    }

    @Test
    void failedOpenDoesNotRetainPlayerState() {
        Player player = player();
        CustomForm form = new CustomForm("Test");
        doThrow(new IllegalStateException("closed transport")).when(player).sendPacket(any(ClientboundDataDrivenUIShowScreenPacket.class));
        assertThrows(IllegalStateException.class, () -> form.show(player));
        assertNull(DataDrivenScreen.getActiveScreen(player));
        assertTrue(form.getAllViewers().isEmpty());
    }

    @Test
    void oversizedVariableIsRejectedBeforeReplacingActiveScreen() {
        Player player = player();
        CustomForm active = new CustomForm("Active");
        active.show(player);
        CustomForm oversized = new CustomForm("Too long") {
            @Override
            public String getProperty() { return "x".repeat(2000); }
        };
        assertThrows(IllegalArgumentException.class, () -> oversized.show(player));
        assertSame(active, DataDrivenScreen.getActiveScreen(player));
        assertTrue(oversized.getAllViewers().isEmpty());
    }

    @Test
    void variableNamesWithinTheNativeCodecLimitRoundTrip() {
        CustomForm form = new CustomForm("Long variable") {
            @Override
            public String getProperty() { return "x".repeat(1500); }
        };
        var packet = new DataDrivenStore(form, 7, true).initialize(form);
        var decoded = roundTrip(NetworkConstants.CODEC, packet);
        assertEquals(packet.getUpdates().size(), decoded.getUpdates().size());
        for (var entry : decoded.getUpdates()) {
            String name = ((DataStoreChange) entry).getVariableName();
            assertTrue(name.length() > 1000 && name.length() <= 2000);
        }
    }

    @Test
    void officialServerPacketsDecodeAndReencodeByteForByte() throws Exception {
        try (var input = getClass().getResourceAsStream("/ddui/bds-2259-wire.json")) {
            assertNotNull(input);
            var reference = JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject();
            for (var entry : reference.getAsJsonArray("packets")) {
                byte[] expected = HexFormat.of().parseHex(entry.getAsString());
                ByteBuf source = Unpooled.wrappedBuffer(expected);
                ByteBuf encoded = Unpooled.buffer();
                try {
                    var codec = NetworkConstants.CODEC;
                    var packet = codec.tryDecode(codec.createHelper(), source, 330);
                    assertFalse(source.isReadable());
                    codec.tryEncode(codec.createHelper(), encoded, packet);
                    byte[] actual = new byte[encoded.readableBytes()];
                    encoded.readBytes(actual);
                    assertArrayEquals(expected, actual);
                } finally {
                    source.release();
                    encoded.release();
                }
            }
        }
    }

    @Test
    void clientCloseIsRoutedToTheRegisteredScreenHandler() {
        Player player = player();
        CustomForm form = new CustomForm("Test");
        form.show(player);
        ClientboundDataDrivenUIShowScreenPacket show = (ClientboundDataDrivenUIShowScreenPacket) sent(player).getLast();
        ServerboundDataDrivenScreenClosedPacket closed = new ServerboundDataDrivenScreenClosedPacket();
        closed.setFormId(show.getFormId());
        PlayerSessionHolder holder = mock(PlayerSessionHolder.class);
        when(holder.getPlayer()).thenReturn(player);
        var handler = PacketHandlerRegistry.getPacketHandler(closed.getClass());
        assertNotNull(handler);
        handler.handle(closed, holder, null);
        assertNull(DataDrivenScreen.getActiveScreen(player));
        assertTrue(form.getAllViewers().isEmpty());
    }

    @Test
    void dduiPacketsBeforePlayerCreationAreIgnored() {
        PlayerSessionHolder holder = mock(PlayerSessionHolder.class);
        for (BedrockPacket packet : List.of(new ServerboundDataStorePacket(), new ServerboundDataDrivenScreenClosedPacket())) {
            var handler = PacketHandlerRegistry.getPacketHandler(packet.getClass());
            assertNotNull(handler);
            assertDoesNotThrow(() -> handler.handle(packet, holder, null));
        }
    }
}
